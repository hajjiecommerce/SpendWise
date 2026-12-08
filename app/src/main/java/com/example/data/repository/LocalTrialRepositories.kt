package com.example.data.repository

import android.content.Context
import androidx.core.content.edit
import com.example.domain.model.Budget
import com.example.domain.model.Expense
import com.example.domain.model.PaymentMethod
import com.example.domain.model.RecurrenceInterval
import com.example.domain.repository.BudgetRepository
import com.example.domain.repository.ExpenseRepository
import com.example.domain.usecase.ExportBackupSerializer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Local device-only storage backing Guest / Trial Mode before the user signs in with Google.
 * Never touches Firebase Firestore or anonymous authentication.
 */
class LocalTrialStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Any()

    private val _expenses = MutableStateFlow<List<Expense>>(emptyList())
    private val _budgets = MutableStateFlow<List<Budget>>(emptyList())

    val expensesFlow: Flow<List<Expense>> = _expenses.asStateFlow()
    val budgetsFlow: Flow<List<Budget>> = _budgets.asStateFlow()

    init {
        loadOrSeedInitialData()
    }

    private fun loadOrSeedInitialData() {
        synchronized(lock) {
            val initialized = prefs.getBoolean(KEY_INITIALIZED, false)
            if (!initialized) {
                val now = System.currentTimeMillis()
                val dayMs = 86_400_000L
                val seededExpenses = listOf(
                    Expense(
                        id = "${SAMPLE_ID_PREFIX}1",
                        userId = GUEST_USER_ID,
                        amount = 18.50,
                        currencyCode = "USD",
                        categoryId = "food",
                        note = "Morning coffee & breakfast",
                        paymentMethod = PaymentMethod.CARD,
                        recurrence = RecurrenceInterval.NONE,
                        dateEpochMillis = now - 2 * 3_600_000L
                    ),
                    Expense(
                        id = "${SAMPLE_ID_PREFIX}2",
                        userId = GUEST_USER_ID,
                        amount = 34.00,
                        currencyCode = "USD",
                        categoryId = "transport",
                        note = "Fuel & city ride",
                        paymentMethod = PaymentMethod.WALLET,
                        recurrence = RecurrenceInterval.NONE,
                        dateEpochMillis = now - dayMs
                    ),
                    Expense(
                        id = "${SAMPLE_ID_PREFIX}3",
                        userId = GUEST_USER_ID,
                        amount = 112.00,
                        currencyCode = "USD",
                        categoryId = "shopping",
                        note = "Weekly groceries",
                        paymentMethod = PaymentMethod.CARD,
                        recurrence = RecurrenceInterval.WEEKLY,
                        dateEpochMillis = now - 2 * dayMs
                    ),
                    Expense(
                        id = "${SAMPLE_ID_PREFIX}4",
                        userId = GUEST_USER_ID,
                        amount = 65.00,
                        currencyCode = "USD",
                        categoryId = "utilities",
                        note = "Fiber internet plan",
                        paymentMethod = PaymentMethod.CARD,
                        recurrence = RecurrenceInterval.MONTHLY,
                        dateEpochMillis = now - 4 * dayMs
                    ),
                    Expense(
                        id = "${SAMPLE_ID_PREFIX}5",
                        userId = GUEST_USER_ID,
                        amount = 29.99,
                        currencyCode = "USD",
                        categoryId = "entertainment",
                        note = "Cinema & streaming",
                        paymentMethod = PaymentMethod.CASH,
                        recurrence = RecurrenceInterval.NONE,
                        dateEpochMillis = now - 5 * dayMs
                    )
                )
                val seededBudgets = listOf(
                    Budget(
                        id = Budget.OVERALL_BUDGET_ID,
                        userId = GUEST_USER_ID,
                        categoryId = Budget.OVERALL_BUDGET_ID,
                        limitAmount = 1500.0,
                        currencyCode = "USD",
                        autoResetMonthly = true
                    ),
                    Budget(
                        id = "food",
                        userId = GUEST_USER_ID,
                        categoryId = "food",
                        limitAmount = 400.0,
                        currencyCode = "USD",
                        autoResetMonthly = true
                    ),
                    Budget(
                        id = "transport",
                        userId = GUEST_USER_ID,
                        categoryId = "transport",
                        limitAmount = 200.0,
                        currencyCode = "USD",
                        autoResetMonthly = true
                    )
                )
                _expenses.value = seededExpenses
                _budgets.value = seededBudgets
                persistLocked(markInitialized = true)
            } else {
                val raw = prefs.getString(KEY_JSON_DATA, null)
                if (raw.isNullOrBlank()) {
                    _expenses.value = emptyList()
                    _budgets.value = emptyList()
                } else {
                    val parsed = ExportBackupSerializer.importFromJson(raw, GUEST_USER_ID).getOrNull()
                    if (parsed != null) {
                        val savedIds = prefs.getString(KEY_EXPENSE_IDS, "")
                            .orEmpty()
                            .split(",")
                            .filter { it.isNotBlank() }
                        _expenses.value = parsed.first.mapIndexed { idx, exp ->
                            exp.copy(id = savedIds.getOrNull(idx) ?: "trial_${UUID.randomUUID()}")
                        }.sortedByDescending { it.dateEpochMillis }
                        _budgets.value = parsed.second
                    }
                }
            }
        }
    }

    private fun persistLocked(markInitialized: Boolean = true) {
        val json = ExportBackupSerializer.exportToJson(_expenses.value, _budgets.value)
        val ids = _expenses.value.joinToString(",") { it.id }
        prefs.edit {
            putBoolean(KEY_INITIALIZED, markInitialized)
            putString(KEY_JSON_DATA, json)
            putString(KEY_EXPENSE_IDS, ids)
        }
    }

    fun addExpense(expense: Expense): String {
        synchronized(lock) {
            val newId = "trial_${UUID.randomUUID()}"
            val created = expense.copy(id = newId, userId = GUEST_USER_ID)
            _expenses.value = (listOf(created) + _expenses.value).sortedByDescending { it.dateEpochMillis }
            persistLocked()
            return newId
        }
    }

    fun updateExpense(expense: Expense) {
        synchronized(lock) {
            _expenses.value = _expenses.value.map {
                if (it.id == expense.id) expense.copy(userId = GUEST_USER_ID) else it
            }.sortedByDescending { it.dateEpochMillis }
            persistLocked()
        }
    }

    fun deleteExpense(expenseId: String) {
        synchronized(lock) {
            _expenses.value = _expenses.value.filterNot { it.id == expenseId }
            persistLocked()
        }
    }

    fun restoreExpense(expense: Expense) {
        synchronized(lock) {
            val id = expense.id.ifBlank { "trial_${UUID.randomUUID()}" }
            val restored = expense.copy(id = id, userId = GUEST_USER_ID)
            _expenses.value = (_expenses.value.filterNot { it.id == id } + restored)
                .sortedByDescending { it.dateEpochMillis }
            persistLocked()
        }
    }

    fun clearAllExpenses() {
        synchronized(lock) {
            _expenses.value = emptyList()
            persistLocked()
        }
    }

    fun importExpenses(expenses: List<Expense>): Int {
        synchronized(lock) {
            val imported = expenses.map {
                it.copy(
                    id = "trial_${UUID.randomUUID()}",
                    userId = GUEST_USER_ID
                )
            }
            _expenses.value = (_expenses.value + imported).sortedByDescending { it.dateEpochMillis }
            persistLocked()
            return imported.size
        }
    }

    fun upsertBudget(budget: Budget) {
        synchronized(lock) {
            val docId = budget.categoryId.ifBlank { Budget.OVERALL_BUDGET_ID }
            val clean = budget.copy(id = docId, userId = GUEST_USER_ID, categoryId = docId)
            _budgets.value = _budgets.value.filterNot { it.id == docId } + clean
            persistLocked()
        }
    }

    fun deleteBudget(budgetId: String) {
        synchronized(lock) {
            _budgets.value = _budgets.value.filterNot { it.id == budgetId }
            persistLocked()
        }
    }

    fun clearAllBudgets() {
        synchronized(lock) {
            _budgets.value = emptyList()
            persistLocked()
        }
    }

    fun importBudgets(budgets: List<Budget>): Int {
        synchronized(lock) {
            val currentMap = _budgets.value.associateBy { it.id }.toMutableMap()
            budgets.forEach { b ->
                val docId = b.categoryId.ifBlank { Budget.OVERALL_BUDGET_ID }
                currentMap[docId] = b.copy(id = docId, userId = GUEST_USER_ID, categoryId = docId)
            }
            _budgets.value = currentMap.values.toList()
            persistLocked()
            return budgets.size
        }
    }

    /** Returns user-created (non-sample) trial expenses for optional migration upon Google Sign-In. */
    fun getUserCreatedExpenses(): List<Expense> =
        _expenses.value.filterNot { it.id.startsWith(SAMPLE_ID_PREFIX) }

    fun clearTrialUserCreatedFlag() {
        synchronized(lock) {
            _expenses.value = _expenses.value.filter { it.id.startsWith(SAMPLE_ID_PREFIX) }
            persistLocked()
        }
    }

    companion object {
        const val GUEST_USER_ID = "guest_trial_user"
        private const val PREFS_NAME = "spendwise_trial_store"
        private const val KEY_INITIALIZED = "trial_initialized"
        private const val KEY_JSON_DATA = "trial_json_data"
        private const val KEY_EXPENSE_IDS = "trial_expense_ids"
        private const val SAMPLE_ID_PREFIX = "sample_trial_"
    }
}

/** Local device-only [ExpenseRepository] used during Trial Mode before Google Sign-In. */
class LocalTrialExpenseRepository(
    private val store: LocalTrialStore
) : ExpenseRepository {
    override fun observeExpenses(userId: String): Flow<List<Expense>> = store.expensesFlow

    override suspend fun addExpense(expense: Expense): Result<String> =
        runCatching { store.addExpense(expense) }

    override suspend fun updateExpense(expense: Expense): Result<Unit> =
        runCatching { store.updateExpense(expense) }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> =
        runCatching { store.deleteExpense(expenseId) }

    override suspend fun restoreExpense(expense: Expense): Result<Unit> =
        runCatching { store.restoreExpense(expense) }

    override suspend fun clearAllExpenses(userId: String): Result<Unit> =
        runCatching { store.clearAllExpenses() }

    override suspend fun importExpenses(userId: String, expenses: List<Expense>): Result<Int> =
        runCatching { store.importExpenses(expenses) }
}

/** Local device-only [BudgetRepository] used during Trial Mode before Google Sign-In. */
class LocalTrialBudgetRepository(
    private val store: LocalTrialStore
) : BudgetRepository {
    override fun observeBudgets(userId: String): Flow<List<Budget>> = store.budgetsFlow

    override suspend fun upsertBudget(budget: Budget): Result<Unit> =
        runCatching { store.upsertBudget(budget) }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> =
        runCatching { store.deleteBudget(budgetId) }

    override suspend fun clearAllBudgets(userId: String): Result<Unit> =
        runCatching { store.clearAllBudgets() }

    override suspend fun importBudgets(userId: String, budgets: List<Budget>): Result<Int> =
        runCatching { store.importBudgets(budgets) }
}
