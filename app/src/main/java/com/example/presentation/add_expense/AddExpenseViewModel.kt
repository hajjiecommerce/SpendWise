package com.example.presentation.add_expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Expense
import com.example.domain.model.PaymentMethod
import com.example.domain.model.RecurrenceInterval
import com.example.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Save status for Add/Edit Expense bottom sheet. */
sealed interface SaveExpenseStatus {
    data object Idle : SaveExpenseStatus
    data object Saving : SaveExpenseStatus
    data object Saved : SaveExpenseStatus
    data class Error(val message: String) : SaveExpenseStatus
}

/**
 * ViewModel handling Add/Edit Expense bottom sheet mutations.
 */
class AddExpenseViewModel(
    private val expenseRepository: ExpenseRepository,
    private val currentUserId: String,
    private val onDataMutated: () -> Unit
) : ViewModel() {

    private val _saveStatus = MutableStateFlow<SaveExpenseStatus>(SaveExpenseStatus.Idle)
    val saveStatus: StateFlow<SaveExpenseStatus> = _saveStatus.asStateFlow()

    fun resetStatus() {
        _saveStatus.value = SaveExpenseStatus.Idle
    }

    fun saveExpense(
        editingId: String?,
        amountText: String,
        currencyCode: String,
        categoryId: String,
        dateMillis: Long,
        note: String,
        paymentMethod: PaymentMethod,
        recurrence: RecurrenceInterval
    ) {
        val parsedAmount = amountText.replace(",", ".").toDoubleOrNull()
        if (parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > 100_000_000.0) {
            _saveStatus.value = SaveExpenseStatus.Error("INVALID_AMOUNT")
            return
        }

        viewModelScope.launch {
            _saveStatus.value = SaveExpenseStatus.Saving
            val expense = Expense(
                id = editingId ?: "",
                userId = currentUserId,
                amount = parsedAmount,
                currencyCode = currencyCode,
                categoryId = categoryId,
                note = note.trim().take(300).takeIf { it.isNotEmpty() },
                paymentMethod = paymentMethod,
                recurrence = recurrence,
                dateEpochMillis = dateMillis
            )
            val result = if (editingId.isNullOrBlank()) {
                expenseRepository.addExpense(expense).map { Unit }
            } else {
                expenseRepository.updateExpense(expense)
            }
            result.fold(
                onSuccess = {
                    _saveStatus.value = SaveExpenseStatus.Saved
                    onDataMutated()
                },
                onFailure = { err ->
                    _saveStatus.value = SaveExpenseStatus.Error(
                        err.localizedMessage ?: "Failed to save expense"
                    )
                }
            )
        }
    }
}
