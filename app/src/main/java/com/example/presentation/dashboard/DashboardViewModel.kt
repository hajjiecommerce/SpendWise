package com.example.presentation.dashboard

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.Budget
import com.example.domain.model.Expense
import com.example.domain.model.UserPreferences
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.repository.InsightsRepository
import com.example.domain.repository.PreferencesRepository
import com.example.domain.usecase.DashboardSummary
import com.example.domain.usecase.ExpenseAnalyticsUseCase
import com.example.presentation.components.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Combined UI data rendered by [DashboardScreen]. */
data class DashboardData(
    val summary: DashboardSummary,
    val preferences: UserPreferences,
    val expenses: List<Expense>,
    val budgets: List<Budget>
)

/** State of on-demand AI Spending Insights generated via Firebase AI Logic. */
sealed interface AiInsightsUiState {
    data object Idle : AiInsightsUiState
    data object Loading : AiInsightsUiState
    data class Success(val tips: List<String>) : AiInsightsUiState
    data class Error(val message: String) : AiInsightsUiState
}

/**
 * ViewModel for Screen 1 — Dashboard (Home), combining Firestore streams, DataStore preferences,
 * and Gemini AI spending insights.
 */
class DashboardViewModel(
    expenseRepository: ExpenseRepository,
    budgetRepository: BudgetRepository,
    preferencesRepository: PreferencesRepository,
    private val insightsRepository: InsightsRepository,
    private val currentUserId: String
) : ViewModel() {

    val uiState: StateFlow<UiState<DashboardData>> = combine(
        expenseRepository.observeExpenses(currentUserId),
        budgetRepository.observeBudgets(currentUserId),
        preferencesRepository.preferencesFlow
    ) { expenses, budgets, prefs ->
        val summary = ExpenseAnalyticsUseCase.computeDashboardSummary(
            expenses = expenses,
            budgets = budgets,
            displayCurrency = prefs.currencyCode
        )
        DashboardData(
            summary = summary,
            preferences = prefs,
            expenses = expenses,
            budgets = budgets
        )
    }
        .mapSuccess()
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing dashboard streams", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Failed to load dashboard"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    private val _insightsState = MutableStateFlow<AiInsightsUiState>(AiInsightsUiState.Idle)
    val insightsState: StateFlow<AiInsightsUiState> = _insightsState.asStateFlow()

    /** Requests personalized AI spending tips for the user's current transactions. */
    fun generateAiInsights(isArabic: Boolean) {
        val currentData = (uiState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _insightsState.value = AiInsightsUiState.Loading
            val prompt = ExpenseAnalyticsUseCase.buildInsightsPrompt(
                expenses = currentData.expenses,
                budgets = currentData.budgets,
                displayCurrency = currentData.preferences.currencyCode,
                isArabic = isArabic
            )
            val result = insightsRepository.generateSpendingInsights(prompt, isArabic)
            result.fold(
                onSuccess = { tips ->
                    _insightsState.value = AiInsightsUiState.Success(tips)
                },
                onFailure = { err ->
                    _insightsState.value = AiInsightsUiState.Error(
                        err.localizedMessage ?: "Failed to generate insights"
                    )
                }
            )
        }
    }

    private companion object {
        const val TAG = "DashboardVM"
    }
}

private fun <T> kotlinx.coroutines.flow.Flow<T>.mapSuccess(): kotlinx.coroutines.flow.Flow<UiState<T>> =
    kotlinx.coroutines.flow.flow {
        collect { value -> emit(UiState.Success(value)) }
    }
