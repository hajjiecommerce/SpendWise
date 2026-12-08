package com.example.presentation.expenses

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Expense
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PreferencesRepository
import com.example.domain.usecase.ExpenseAnalyticsUseCase
import com.example.domain.usecase.ExpenseDateFilter
import com.example.domain.usecase.ExpenseDateGroup
import com.example.presentation.components.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Filter state for Expenses List. */
data class ExpensesFilterState(
    val filter: ExpenseDateFilter = ExpenseDateFilter.ALL,
    val searchQuery: String = "",
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null
)

/** Combined UI data for Expenses List. */
data class ExpensesListData(
    val groups: List<ExpenseDateGroup>,
    val displayCurrency: String,
    val filterState: ExpensesFilterState
)

/**
 * ViewModel for Screen 3 — Expenses List supporting search, date range filtering,
 * swipe-to-delete with undo, and recurring expense duplication.
 */
class ExpensesViewModel(
    private val expenseRepository: ExpenseRepository,
    preferencesRepository: PreferencesRepository,
    private val currentUserId: String,
    private val onDataMutated: () -> Unit
) : ViewModel() {

    private val _filterState = MutableStateFlow(ExpensesFilterState())
    val filterState: StateFlow<ExpensesFilterState> = _filterState.asStateFlow()

    private val _lastDeleted = MutableStateFlow<Expense?>(null)

    val uiState: StateFlow<UiState<ExpensesListData>> = combine(
        expenseRepository.observeExpenses(currentUserId),
        preferencesRepository.preferencesFlow,
        _filterState
    ) { expenses, prefs, filters ->
        val filtered = ExpenseAnalyticsUseCase.filterExpenses(
            expenses = expenses,
            filter = filters.filter,
            query = filters.searchQuery,
            customStartMillis = filters.customStartMillis,
            customEndMillis = filters.customEndMillis
        )
        val groups = ExpenseAnalyticsUseCase.groupExpensesByDate(
            expenses = filtered,
            displayCurrency = prefs.currencyCode
        )
        ExpensesListData(
            groups = groups,
            displayCurrency = prefs.currencyCode,
            filterState = filters
        )
    }
        .map<ExpensesListData, UiState<ExpensesListData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing expenses", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load expenses"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun setFilter(filter: ExpenseDateFilter) {
        _filterState.value = _filterState.value.copy(filter = filter)
    }

    fun setCustomRange(startMillis: Long?, endMillis: Long?) {
        _filterState.value = _filterState.value.copy(
            filter = ExpenseDateFilter.CUSTOM_RANGE,
            customStartMillis = startMillis,
            customEndMillis = endMillis
        )
    }

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun deleteExpense(expense: Expense, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _lastDeleted.value = expense
            val res = expenseRepository.deleteExpense(currentUserId, expense.id)
            if (res.isSuccess) {
                onDataMutated()
                onDeleted()
            }
        }
    }

    fun undoDelete() {
        val toRestore = _lastDeleted.value ?: return
        _lastDeleted.value = null
        viewModelScope.launch {
            val res = expenseRepository.restoreExpense(toRestore)
            if (res.isSuccess) onDataMutated()
        }
    }

    fun logNextRecurring(expense: Expense) {
        val nextMillis = ExpenseAnalyticsUseCase.nextOccurrenceMillis(
            expense.dateEpochMillis,
            expense.recurrence
        ) ?: return
        viewModelScope.launch {
            val res = expenseRepository.addExpense(
                expense.copy(id = "", dateEpochMillis = nextMillis)
            )
            if (res.isSuccess) onDataMutated()
        }
    }

    private companion object {
        const val TAG = "ExpensesVM"
    }
}
