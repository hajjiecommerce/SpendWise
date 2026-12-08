package com.example.presentation.budget

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Budget
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.PreferencesRepository
import com.example.domain.usecase.BudgetEvaluation
import com.example.domain.usecase.ExpenseAnalyticsUseCase
import com.example.presentation.components.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Combined UI data for Budget Management screen. */
data class BudgetScreenData(
    val evaluations: List<BudgetEvaluation>,
    val displayCurrency: String
)

/**
 * ViewModel for Screen 5 — Budget Management.
 */
class BudgetViewModel(
    expenseRepository: ExpenseRepository,
    private val budgetRepository: BudgetRepository,
    preferencesRepository: PreferencesRepository,
    private val currentUserId: String
) : ViewModel() {

    val uiState: StateFlow<UiState<BudgetScreenData>> = combine(
        expenseRepository.observeExpenses(currentUserId),
        budgetRepository.observeBudgets(currentUserId),
        preferencesRepository.preferencesFlow
    ) { expenses, budgets, prefs ->
        val evaluations = ExpenseAnalyticsUseCase.evaluateBudgets(
            expenses = expenses,
            budgets = budgets,
            displayCurrency = prefs.currencyCode
        )
        BudgetScreenData(
            evaluations = evaluations,
            displayCurrency = prefs.currencyCode
        )
    }
        .map<BudgetScreenData, UiState<BudgetScreenData>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing budgets", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load budgets"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    fun saveBudget(
        categoryId: String,
        limitAmount: Double,
        currencyCode: String,
        autoResetMonthly: Boolean
    ) {
        viewModelScope.launch {
            budgetRepository.upsertBudget(
                Budget(
                    id = categoryId,
                    userId = currentUserId,
                    categoryId = categoryId,
                    limitAmount = limitAmount,
                    currencyCode = currencyCode,
                    autoResetMonthly = autoResetMonthly
                )
            )
        }
    }

    fun deleteBudget(categoryId: String) {
        viewModelScope.launch {
            budgetRepository.deleteBudget(currentUserId, categoryId)
        }
    }

    private companion object {
        const val TAG = "BudgetVM"
    }
}
