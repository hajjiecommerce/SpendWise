package com.example.domain.repository

import com.example.domain.model.Budget
import com.example.domain.model.Expense
import com.example.domain.model.UserPreferences
import kotlinx.coroutines.flow.Flow

/** Repository contract for user-scoped expense transactions. */
interface ExpenseRepository {
    fun observeExpenses(userId: String): Flow<List<Expense>>
    suspend fun addExpense(expense: Expense): Result<String>
    suspend fun updateExpense(expense: Expense): Result<Unit>
    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit>
    suspend fun restoreExpense(expense: Expense): Result<Unit>
    suspend fun clearAllExpenses(userId: String): Result<Unit>
    suspend fun importExpenses(userId: String, expenses: List<Expense>): Result<Int>
}

/** Repository contract for monthly overall and category budgets. */
interface BudgetRepository {
    fun observeBudgets(userId: String): Flow<List<Budget>>
    suspend fun upsertBudget(budget: Budget): Result<Unit>
    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit>
    suspend fun clearAllBudgets(userId: String): Result<Unit>
    suspend fun importBudgets(userId: String, budgets: List<Budget>): Result<Int>
}

/** Repository contract for local DataStore user preferences. */
interface PreferencesRepository {
    val preferencesFlow: Flow<UserPreferences>
    suspend fun updateCurrency(currencyCode: String)
    suspend fun updateThemeMode(themeMode: ThemeModeProxy)
    suspend fun updateDynamicColor(enabled: Boolean)
    suspend fun updateLanguage(languageCode: String)
    suspend fun updateNotifications(enabled: Boolean, hour: Int, minute: Int)
    suspend fun updatePinLock(enabled: Boolean, pinCode: String)
    suspend fun updateBiometricLock(enabled: Boolean)
    suspend fun updateLastBudgetAlertMonthKey(monthKey: String)
    suspend fun updateWidgetTodayTotal(formattedTodayTotal: String, currencyCode: String)
    suspend fun updateApiConfig(
        mode: ApiProviderModeProxy,
        apiKey: String,
        baseUrl: String,
        model: String
    )
    suspend fun clearPreferences()
}

typealias ThemeModeProxy = com.example.domain.model.ThemeMode
typealias ApiProviderModeProxy = com.example.domain.model.ApiProviderMode

/** Repository contract for AI-powered spending insights. */
interface InsightsRepository {
    suspend fun generateSpendingInsights(
        summaryPrompt: String,
        isArabic: Boolean
    ): Result<List<String>>
}
