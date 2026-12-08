package com.example.domain.usecase

import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.Expense
import com.example.domain.model.PredefinedCategories
import com.example.domain.model.RecurrenceInterval
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Filter modes for the Expenses List screen. */
enum class ExpenseDateFilter {
    ALL,
    THIS_WEEK,
    THIS_MONTH,
    CUSTOM_RANGE
}

/** Category spending aggregate for Donut / Pie charts and top-category cards. */
data class CategorySpend(
    val category: Category,
    val amount: Double,
    val percentage: Float
)

/** Daily spending bar data for the 7-day trend Bar Chart. */
data class DailySpend(
    val dayLabel: String,
    val epochDayStart: Long,
    val amount: Double
)

/** Aggregated summary shown on Dashboard. */
data class DashboardSummary(
    val totalSpentThisMonth: Double,
    val totalBudgetThisMonth: Double,
    val remainingBudget: Double,
    val budgetProgress: Float,
    val todaySpent: Double,
    val categoryBreakdown: List<CategorySpend>,
    val recentTransactions: List<Expense>,
    val isOver80Percent: Boolean
)

/** Aggregated analytics shown on Statistics & Reports. */
data class StatisticsSummary(
    val last7Days: List<DailySpend>,
    val categoryDistribution: List<CategorySpend>,
    val thisMonthTotal: Double,
    val lastMonthTotal: Double,
    val monthDeltaPercent: Double,
    val topCategory: CategorySpend?,
    val weekendAverageSpend: Double,
    val weekdayAverageSpend: Double
)

/** Grouped section for sticky-header Expenses List. */
data class ExpenseDateGroup(
    val headerKey: String,
    val headerMillis: Long,
    val expenses: List<Expense>,
    val dailyTotal: Double
)

/** Budget status card item for Budget Management screen. */
data class BudgetEvaluation(
    val category: Category?,
    val isOverall: Boolean,
    val budget: Budget?,
    val spentAmount: Double,
    val limitAmount: Double,
    val progress: Float,
    val isWarning: Boolean,
    val isExceeded: Boolean
)

/**
 * Pure Kotlin analytics and calculation engine for expenses, budgets, and recurrences.
 */
object ExpenseAnalyticsUseCase {

    /** Converts an expense amount into [displayCurrency]. */
    fun amountInCurrency(expense: Expense, displayCurrency: String): Double =
        CurrencyCatalog.convert(expense.amount, expense.currencyCode, displayCurrency)

    /** Returns the epoch millis for the start of the day containing [timeMillis]. */
    fun startOfDay(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = timeMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    /** Returns the epoch millis for the start of the current calendar week. */
    fun startOfWeek(timeMillis: Long): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(timeMillis)
            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
        }
        return cal.timeInMillis
    }

    /** Returns the epoch millis for the start of the month containing [timeMillis]. */
    fun startOfMonth(timeMillis: Long, monthOffset: Int = 0): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfDay(timeMillis)
            add(Calendar.MONTH, monthOffset)
            set(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    /** Returns a stable `YYYY-MM` key for monthly alert deduplication. */
    fun monthKey(timeMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        return "%04d-%02d".format(Locale.US, year, month)
    }

    /** Computes the Dashboard metrics for the current month and today. */
    fun computeDashboardSummary(
        expenses: List<Expense>,
        budgets: List<Budget>,
        displayCurrency: String,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardSummary {
        val monthStart = startOfMonth(nowMillis, 0)
        val nextMonthStart = startOfMonth(nowMillis, 1)
        val todayStart = startOfDay(nowMillis)
        val tomorrowStart = todayStart + 86_400_000L

        val monthExpenses = expenses.filter {
            it.dateEpochMillis in monthStart until nextMonthStart
        }

        val totalSpent = monthExpenses.sumOf { amountInCurrency(it, displayCurrency) }
        val todaySpent = expenses
            .filter { it.dateEpochMillis in todayStart until tomorrowStart }
            .sumOf { amountInCurrency(it, displayCurrency) }

        val overallBudget = budgets.firstOrNull { it.categoryId == Budget.OVERALL_BUDGET_ID }
        val categoryBudgetsSum = budgets
            .filter { it.categoryId != Budget.OVERALL_BUDGET_ID && it.limitAmount > 0.0 }
            .sumOf { CurrencyCatalog.convert(it.limitAmount, it.currencyCode, displayCurrency) }

        val totalBudget = when {
            overallBudget != null && overallBudget.limitAmount > 0.0 ->
                CurrencyCatalog.convert(overallBudget.limitAmount, overallBudget.currencyCode, displayCurrency)
            categoryBudgetsSum > 0.0 -> categoryBudgetsSum
            else -> 0.0
        }

        val remaining = (totalBudget - totalSpent)
        val progress = if (totalBudget > 0.0) (totalSpent / totalBudget).toFloat() else 0f

        val breakdown = computeCategoryBreakdown(monthExpenses, displayCurrency)
        val recent = expenses.sortedByDescending { it.dateEpochMillis }.take(5)

        return DashboardSummary(
            totalSpentThisMonth = totalSpent,
            totalBudgetThisMonth = totalBudget,
            remainingBudget = remaining,
            budgetProgress = progress,
            todaySpent = todaySpent,
            categoryBreakdown = breakdown,
            recentTransactions = recent,
            isOver80Percent = totalBudget > 0.0 && progress >= 0.80f
        )
    }

    /** Computes category breakdown sorted descending by spent amount. */
    fun computeCategoryBreakdown(
        expenses: List<Expense>,
        displayCurrency: String
    ): List<CategorySpend> {
        if (expenses.isEmpty()) return emptyList()
        val totalsByCat = mutableMapOf<String, Double>()
        for (expense in expenses) {
            val converted = amountInCurrency(expense, displayCurrency)
            totalsByCat[expense.categoryId] = (totalsByCat[expense.categoryId] ?: 0.0) + converted
        }
        val grandTotal = totalsByCat.values.sum().coerceAtLeast(0.0001)
        return totalsByCat.entries
            .map { (catId, amount) ->
                CategorySpend(
                    category = PredefinedCategories.findById(catId),
                    amount = amount,
                    percentage = (amount / grandTotal).toFloat()
                )
            }
            .sortedByDescending { it.amount }
    }

    /** Filters expenses by date range and search query (note or category name). */
    fun filterExpenses(
        expenses: List<Expense>,
        filter: ExpenseDateFilter,
        query: String,
        customStartMillis: Long?,
        customEndMillis: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): List<Expense> {
        val dateFiltered = when (filter) {
            ExpenseDateFilter.ALL -> expenses
            ExpenseDateFilter.THIS_WEEK -> {
                val start = startOfWeek(nowMillis)
                expenses.filter { it.dateEpochMillis >= start }
            }
            ExpenseDateFilter.THIS_MONTH -> {
                val start = startOfMonth(nowMillis, 0)
                val end = startOfMonth(nowMillis, 1)
                expenses.filter { it.dateEpochMillis in start until end }
            }
            ExpenseDateFilter.CUSTOM_RANGE -> {
                val start = customStartMillis?.let { startOfDay(it) } ?: Long.MIN_VALUE
                val end = customEndMillis?.let { startOfDay(it) + 86_400_000L - 1L } ?: Long.MAX_VALUE
                expenses.filter { it.dateEpochMillis in start..end }
            }
        }

        val trimmed = query.trim().lowercase(Locale.getDefault())
        if (trimmed.isEmpty()) {
            return dateFiltered.sortedByDescending { it.dateEpochMillis }
        }

        return dateFiltered.filter { expense ->
            val cat = PredefinedCategories.findById(expense.categoryId)
            val noteMatch = expense.note?.lowercase(Locale.getDefault())?.contains(trimmed) == true
            val catEnMatch = cat.nameEn.lowercase(Locale.getDefault()).contains(trimmed)
            val catArMatch = cat.nameAr.contains(trimmed)
            val amountMatch = expense.amount.toString().contains(trimmed)
            noteMatch || catEnMatch || catArMatch || amountMatch
        }.sortedByDescending { it.dateEpochMillis }
    }

    /** Groups a sorted list of expenses by calendar day for sticky headers. */
    fun groupExpensesByDate(
        expenses: List<Expense>,
        displayCurrency: String,
        locale: Locale = Locale.getDefault()
    ): List<ExpenseDateGroup> {
        if (expenses.isEmpty()) return emptyList()
        val dayFormat = SimpleDateFormat("EEE, dd MMM yyyy", locale)
        return expenses
            .sortedByDescending { it.dateEpochMillis }
            .groupBy { startOfDay(it.dateEpochMillis) }
            .entries
            .sortedByDescending { it.key }
            .map { (dayStart, dayExpenses) ->
                ExpenseDateGroup(
                    headerKey = dayFormat.format(Date(dayStart)),
                    headerMillis = dayStart,
                    expenses = dayExpenses,
                    dailyTotal = dayExpenses.sumOf { amountInCurrency(it, displayCurrency) }
                )
            }
    }

    /** Computes statistics for the Statistics & Reports screen. */
    fun computeStatistics(
        expenses: List<Expense>,
        displayCurrency: String,
        nowMillis: Long = System.currentTimeMillis(),
        locale: Locale = Locale.getDefault()
    ): StatisticsSummary {
        val todayStart = startOfDay(nowMillis)
        val dayLabelFormat = SimpleDateFormat("EEE", locale)

        val last7Days = (6 downTo 0).map { daysAgo ->
            val dayStart = todayStart - daysAgo * 86_400_000L
            val dayEnd = dayStart + 86_400_000L
            val dayTotal = expenses
                .filter { it.dateEpochMillis in dayStart until dayEnd }
                .sumOf { amountInCurrency(it, displayCurrency) }
            DailySpend(
                dayLabel = dayLabelFormat.format(Date(dayStart)),
                epochDayStart = dayStart,
                amount = dayTotal
            )
        }

        val thisMonthStart = startOfMonth(nowMillis, 0)
        val nextMonthStart = startOfMonth(nowMillis, 1)
        val lastMonthStart = startOfMonth(nowMillis, -1)

        val thisMonthExpenses = expenses.filter {
            it.dateEpochMillis in thisMonthStart until nextMonthStart
        }
        val lastMonthExpenses = expenses.filter {
            it.dateEpochMillis in lastMonthStart until thisMonthStart
        }

        val thisMonthTotal = thisMonthExpenses.sumOf { amountInCurrency(it, displayCurrency) }
        val lastMonthTotal = lastMonthExpenses.sumOf { amountInCurrency(it, displayCurrency) }
        val deltaPercent = if (lastMonthTotal > 0.0) {
            ((thisMonthTotal - lastMonthTotal) / lastMonthTotal) * 100.0
        } else if (thisMonthTotal > 0.0) {
            100.0
        } else {
            0.0
        }

        val distribution = computeCategoryBreakdown(thisMonthExpenses, displayCurrency)
        val topCategory = distribution.firstOrNull()

        var weekendSum = 0.0
        var weekendCount = 0
        var weekdaySum = 0.0
        var weekdayCount = 0
        val cal = Calendar.getInstance()
        for (expense in expenses) {
            cal.timeInMillis = expense.dateEpochMillis
            val dow = cal.get(Calendar.DAY_OF_WEEK)
            val amt = amountInCurrency(expense, displayCurrency)
            if (dow == Calendar.FRIDAY || dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) {
                weekendSum += amt
                weekendCount++
            } else {
                weekdaySum += amt
                weekdayCount++
            }
        }

        return StatisticsSummary(
            last7Days = last7Days,
            categoryDistribution = distribution,
            thisMonthTotal = thisMonthTotal,
            lastMonthTotal = lastMonthTotal,
            monthDeltaPercent = deltaPercent,
            topCategory = topCategory,
            weekendAverageSpend = if (weekendCount > 0) weekendSum / weekendCount else 0.0,
            weekdayAverageSpend = if (weekdayCount > 0) weekdaySum / weekdayCount else 0.0
        )
    }

    /** Evaluates monthly overall and per-category budgets against this month's spend. */
    fun evaluateBudgets(
        expenses: List<Expense>,
        budgets: List<Budget>,
        displayCurrency: String,
        nowMillis: Long = System.currentTimeMillis()
    ): List<BudgetEvaluation> {
        val monthStart = startOfMonth(nowMillis, 0)
        val nextMonthStart = startOfMonth(nowMillis, 1)
        val monthExpenses = expenses.filter {
            it.dateEpochMillis in monthStart until nextMonthStart
        }

        val totalSpent = monthExpenses.sumOf { amountInCurrency(it, displayCurrency) }
        val overallBudget = budgets.firstOrNull { it.categoryId == Budget.OVERALL_BUDGET_ID }
        val overallLimit = overallBudget?.let {
            CurrencyCatalog.convert(it.limitAmount, it.currencyCode, displayCurrency)
        } ?: 0.0
        val overallProgress = if (overallLimit > 0.0) (totalSpent / overallLimit).toFloat() else 0f

        val overallEval = BudgetEvaluation(
            category = null,
            isOverall = true,
            budget = overallBudget,
            spentAmount = totalSpent,
            limitAmount = overallLimit,
            progress = overallProgress,
            isWarning = overallLimit > 0.0 && overallProgress >= 0.80f && overallProgress < 1.0f,
            isExceeded = overallLimit > 0.0 && overallProgress >= 1.0f
        )

        val categoryEvals = PredefinedCategories.all.map { category ->
            val budget = budgets.firstOrNull { it.categoryId == category.id }
            val spent = monthExpenses
                .filter { it.categoryId == category.id }
                .sumOf { amountInCurrency(it, displayCurrency) }
            val limit = budget?.let {
                CurrencyCatalog.convert(it.limitAmount, it.currencyCode, displayCurrency)
            } ?: 0.0
            val progress = if (limit > 0.0) (spent / limit).toFloat() else 0f
            BudgetEvaluation(
                category = category,
                isOverall = false,
                budget = budget,
                spentAmount = spent,
                limitAmount = limit,
                progress = progress,
                isWarning = limit > 0.0 && progress >= 0.80f && progress < 1.0f,
                isExceeded = limit > 0.0 && progress >= 1.0f
            )
        }

        return listOf(overallEval) + categoryEvals
    }

    /** Computes the next occurrence timestamp for a recurring expense. */
    fun nextOccurrenceMillis(currentMillis: Long, interval: RecurrenceInterval): Long? {
        if (interval == RecurrenceInterval.NONE) return null
        val cal = Calendar.getInstance().apply { timeInMillis = currentMillis }
        when (interval) {
            RecurrenceInterval.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurrenceInterval.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurrenceInterval.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurrenceInterval.NONE -> return null
        }
        return cal.timeInMillis
    }

    /** Builds a structured prompt summary for Firebase AI Logic spending insights. */
    fun buildInsightsPrompt(
        expenses: List<Expense>,
        budgets: List<Budget>,
        displayCurrency: String,
        isArabic: Boolean,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val dashboard = computeDashboardSummary(expenses, budgets, displayCurrency, nowMillis)
        val stats = computeStatistics(expenses, displayCurrency, nowMillis)
        val topCategories = stats.categoryDistribution.take(4).joinToString(", ") {
            "${it.category.nameEn}: ${CurrencyCatalog.format(it.amount, displayCurrency)} (${(it.percentage * 100).toInt()}%)"
        }
        val languageInstruction = if (isArabic) {
            "Respond strictly in natural, concise Arabic."
        } else {
            "Respond strictly in natural, concise English."
        }
        return """
            You are a personal finance coach. Analyze this user's real expense telemetry and return 3 short, actionable, specific spending tips (1-2 sentences each, citing concrete numbers or categories).
            $languageInstruction
            Currency: $displayCurrency
            This month total spent: ${CurrencyCatalog.format(dashboard.totalSpentThisMonth, displayCurrency)}
            Monthly budget limit: ${if (dashboard.totalBudgetThisMonth > 0) CurrencyCatalog.format(dashboard.totalBudgetThisMonth, displayCurrency) else "Not set"}
            Last month total spent: ${CurrencyCatalog.format(stats.lastMonthTotal, displayCurrency)}
            Month-over-month change: ${"%.1f".format(Locale.US, stats.monthDeltaPercent)}%
            Top categories this month: ${topCategories.ifEmpty { "None yet" }}
            Weekend average transaction: ${CurrencyCatalog.format(stats.weekendAverageSpend, displayCurrency)}
            Weekday average transaction: ${CurrencyCatalog.format(stats.weekdayAverageSpend, displayCurrency)}
            Recurring expenses count: ${expenses.count { it.recurrence != RecurrenceInterval.NONE }}
            Total transactions logged: ${expenses.size}
        """.trimIndent()
    }
}
