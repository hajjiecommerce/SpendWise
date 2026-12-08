package com.example

import com.example.domain.model.Budget
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.Expense
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PredefinedCategories
import com.example.domain.model.RecurrenceInterval
import com.example.domain.usecase.ExpenseAnalyticsUseCase
import com.example.domain.usecase.ExpenseDateFilter
import com.example.domain.usecase.ExportBackupSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Locale

class SpendWiseDomainUnitTest {

    private fun fixedTime(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance().apply {
            set(year, monthZeroBased, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun `currency conversion and formatting work deterministically`() {
        assertEquals("USD", CurrencyCatalog.BASE_CURRENCY_CODE)
        assertTrue(CurrencyCatalog.supported.size >= 100)

        val usdToSar = CurrencyCatalog.convert(100.0, "USD", "SAR")
        assertEquals(375.0, usdToSar, 0.01)

        val usdToJpy = CurrencyCatalog.convert(10.0, "USD", "JPY")
        assertEquals(1540.0, usdToJpy, 0.01)

        val same = CurrencyCatalog.convert(50.0, "EUR", "EUR")
        assertEquals(50.0, same, 0.0001)

        val formatted = CurrencyCatalog.format(125.5, "USD")
        assertEquals("$125.50", formatted)

        assertTrue(CurrencyCatalog.rateAgainstUsdLabel("SAR").startsWith("1 USD ="))
        assertTrue(CurrencyCatalog.search("مصر").any { it.code == "EGP" })
        assertTrue(CurrencyCatalog.search("Japan").any { it.code == "JPY" })
    }

    @Test
    fun `dashboard summary computes spent, remaining, warning, and breakdown accurately`() {
        val now = fixedTime(2026, Calendar.DECEMBER, 7)
        val expenses = listOf(
            Expense(
                id = "1",
                userId = "u1",
                amount = 500.0,
                currencyCode = "USD",
                categoryId = "housing",
                dateEpochMillis = fixedTime(2026, Calendar.DECEMBER, 2)
            ),
            Expense(
                id = "2",
                userId = "u1",
                amount = 350.0,
                currencyCode = "USD",
                categoryId = "food",
                dateEpochMillis = now
            ),
            Expense(
                id = "3",
                userId = "u1",
                amount = 200.0,
                currencyCode = "USD",
                categoryId = "food",
                dateEpochMillis = fixedTime(2026, Calendar.NOVEMBER, 15)
            )
        )
        val budgets = listOf(
            Budget(id = "overall", userId = "u1", categoryId = Budget.OVERALL_BUDGET_ID, limitAmount = 1000.0, currencyCode = "USD")
        )

        val summary = ExpenseAnalyticsUseCase.computeDashboardSummary(expenses, budgets, "USD", now)

        assertEquals(850.0, summary.totalSpentThisMonth, 0.01)
        assertEquals(1000.0, summary.totalBudgetThisMonth, 0.01)
        assertEquals(150.0, summary.remainingBudget, 0.01)
        assertEquals(0.85f, summary.budgetProgress, 0.001f)
        assertTrue(summary.isOver80Percent)
        assertEquals(350.0, summary.todaySpent, 0.01)
        assertEquals(2, summary.categoryBreakdown.size)
        assertEquals("housing", summary.categoryBreakdown.first().category.id)
    }

    @Test
    fun `filterExpenses handles date range and bilingual search queries`() {
        val now = fixedTime(2026, Calendar.DECEMBER, 7)
        val expenses = listOf(
            Expense(id = "1", amount = 25.0, categoryId = "food", note = "Coffee latte", dateEpochMillis = now),
            Expense(id = "2", amount = 80.0, categoryId = "transport", note = "Uber airport", dateEpochMillis = fixedTime(2026, Calendar.DECEMBER, 1)),
            Expense(id = "3", amount = 120.0, categoryId = "shopping", note = "Jacket", dateEpochMillis = fixedTime(2026, Calendar.NOVEMBER, 10))
        )

        val monthOnly = ExpenseAnalyticsUseCase.filterExpenses(
            expenses, ExpenseDateFilter.THIS_MONTH, "", null, null, now
        )
        assertEquals(2, monthOnly.size)

        val searchCoffee = ExpenseAnalyticsUseCase.filterExpenses(
            expenses, ExpenseDateFilter.ALL, "coffee", null, null, now
        )
        assertEquals(listOf("1"), searchCoffee.map { it.id })

        val searchArabicCategory = ExpenseAnalyticsUseCase.filterExpenses(
            expenses, ExpenseDateFilter.ALL, "مواصلات", null, null, now
        )
        assertEquals(listOf("2"), searchArabicCategory.map { it.id })

        val customRange = ExpenseAnalyticsUseCase.filterExpenses(
            expenses,
            ExpenseDateFilter.CUSTOM_RANGE,
            "",
            fixedTime(2026, Calendar.NOVEMBER, 1),
            fixedTime(2026, Calendar.NOVEMBER, 30),
            now
        )
        assertEquals(listOf("3"), customRange.map { it.id })
    }

    @Test
    fun `statistics computes 7 day bars, monthly delta, and top category`() {
        val now = fixedTime(2026, Calendar.DECEMBER, 7)
        val expenses = listOf(
            Expense(id = "1", amount = 150.0, categoryId = "food", dateEpochMillis = now),
            Expense(id = "2", amount = 50.0, categoryId = "transport", dateEpochMillis = now - 86_400_000L),
            Expense(id = "3", amount = 100.0, categoryId = "food", dateEpochMillis = fixedTime(2026, Calendar.NOVEMBER, 20))
        )

        val stats = ExpenseAnalyticsUseCase.computeStatistics(expenses, "USD", now, Locale.ENGLISH)

        assertEquals(7, stats.last7Days.size)
        assertEquals(150.0, stats.last7Days.last().amount, 0.01)
        assertEquals(200.0, stats.thisMonthTotal, 0.01)
        assertEquals(100.0, stats.lastMonthTotal, 0.01)
        assertEquals(100.0, stats.monthDeltaPercent, 0.01)
        assertEquals("food", stats.topCategory?.category?.id)
    }

    @Test
    fun `budget evaluation detects 80 percent warning and exceeded states`() {
        val now = fixedTime(2026, Calendar.DECEMBER, 7)
        val expenses = listOf(
            Expense(id = "1", amount = 85.0, categoryId = "food", dateEpochMillis = now),
            Expense(id = "2", amount = 120.0, categoryId = "transport", dateEpochMillis = now)
        )
        val budgets = listOf(
            Budget(id = "food", categoryId = "food", limitAmount = 100.0, currencyCode = "USD"),
            Budget(id = "transport", categoryId = "transport", limitAmount = 100.0, currencyCode = "USD")
        )

        val evals = ExpenseAnalyticsUseCase.evaluateBudgets(expenses, budgets, "USD", now)
        val foodEval = evals.first { it.category?.id == "food" }
        val transportEval = evals.first { it.category?.id == "transport" }

        assertTrue(foodEval.isWarning)
        assertFalse(foodEval.isExceeded)
        assertFalse(transportEval.isWarning)
        assertTrue(transportEval.isExceeded)
    }

    @Test
    fun `recurring expense calculator advances daily weekly and monthly`() {
        val base = fixedTime(2026, Calendar.DECEMBER, 7)
        assertNull(ExpenseAnalyticsUseCase.nextOccurrenceMillis(base, RecurrenceInterval.NONE))

        val nextDaily = ExpenseAnalyticsUseCase.nextOccurrenceMillis(base, RecurrenceInterval.DAILY)
        assertNotNull(nextDaily)
        assertEquals(fixedTime(2026, Calendar.DECEMBER, 8), nextDaily)

        val nextWeekly = ExpenseAnalyticsUseCase.nextOccurrenceMillis(base, RecurrenceInterval.WEEKLY)
        assertEquals(fixedTime(2026, Calendar.DECEMBER, 14), nextWeekly)

        val nextMonthly = ExpenseAnalyticsUseCase.nextOccurrenceMillis(base, RecurrenceInterval.MONTHLY)
        assertEquals(fixedTime(2027, Calendar.JANUARY, 7), nextMonthly)
    }

    @Test
    fun `json backup roundtrip and csv export preserve expense and budget records`() {
        val expenses = listOf(
            Expense(
                id = "e1",
                userId = "u1",
                amount = 42.5,
                currencyCode = "SAR",
                categoryId = "utilities",
                note = "Electricity bill",
                paymentMethod = PaymentMethod.WALLET,
                recurrence = RecurrenceInterval.MONTHLY,
                dateEpochMillis = 1765123200000L
            )
        )
        val budgets = listOf(
            Budget(
                id = "utilities",
                userId = "u1",
                categoryId = "utilities",
                limitAmount = 500.0,
                currencyCode = "SAR",
                autoResetMonthly = true
            )
        )

        val json = ExportBackupSerializer.exportToJson(expenses, budgets, primaryCurrency = "SAR")
        assertTrue(json.contains("\"schemaVersion\": 2"))
        assertTrue(json.contains("\"baseCurrency\": \"USD\""))
        assertTrue(json.contains("\"primaryCurrency\": \"SAR\""))
        assertTrue(json.contains("\"amountInUsd\":"))
        assertTrue(json.contains("\"totalExpensesCount\": 1"))

        val details = ExportBackupSerializer.importDetailedFromJson(json, "u2").getOrThrow()
        assertEquals("SAR", details.primaryCurrency)
        assertEquals(1, details.expenses.size)
        assertEquals(42.5, details.expenses.first().amount, 0.001)
        assertEquals("SAR", details.expenses.first().currencyCode)
        assertEquals("u2", details.expenses.first().userId)
        assertEquals(1, details.budgets.size)
        assertEquals(500.0, details.budgets.first().limitAmount, 0.001)

        // Verify backwards compatibility with minimal v1 JSON payloads
        val legacyJson = """
            {
              "version": 1,
              "exportedAtMillis": 1765123200000,
              "expenses": [
                {
                  "amount": 15.0,
                  "currencyCode": "USD",
                  "categoryId": "food",
                  "paymentMethod": "CASH",
                  "recurrence": "NONE",
                  "dateEpochMillis": 1765123200000
                }
              ],
              "budgets": []
            }
        """.trimIndent()
        val legacyImported = ExportBackupSerializer.importFromJson(legacyJson, "u3").getOrThrow()
        assertEquals(1, legacyImported.first.size)
        assertEquals("u3", legacyImported.first.first().userId)

        val csv = ExportBackupSerializer.exportToCsv(expenses, "USD")
        assertTrue(csv.contains("Utilities"))
        assertTrue(csv.contains("Electricity bill"))
    }

    @Test
    fun `predefined categories contain all 10 expected categories`() {
        assertEquals(10, PredefinedCategories.all.size)
        assertEquals("food", PredefinedCategories.findById("food").id)
        assertEquals("other", PredefinedCategories.findById("unknown_id").id)
    }
}
