package com.example.domain.usecase

import com.example.domain.model.Budget
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.Expense
import com.example.domain.model.PaymentMethod
import com.example.domain.model.PredefinedCategories
import com.example.domain.model.RecurrenceInterval
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@Serializable
data class BackupExpenseDto(
    val amount: Double,
    val currencyCode: String,
    val amountInUsd: Double? = null,
    val categoryId: String,
    val note: String? = null,
    val paymentMethod: String,
    val recurrence: String,
    val dateEpochMillis: Long,
    val dateIso: String? = null
)

@Serializable
data class BackupBudgetDto(
    val categoryId: String,
    val limitAmount: Double,
    val currencyCode: String,
    val autoResetMonthly: Boolean
)

@Serializable
data class BackupSummaryDto(
    val totalExpensesCount: Int = 0,
    val totalBudgetsCount: Int = 0,
    val totalAmountUsd: Double = 0.0
)

@Serializable
data class BackupPayloadDto(
    val version: Int = 2,
    val schemaVersion: Int = 2,
    val appName: String = "SpendWise",
    val baseCurrency: String = CurrencyCatalog.BASE_CURRENCY_CODE,
    val primaryCurrency: String = CurrencyCatalog.BASE_CURRENCY_CODE,
    val exportedAtMillis: Long,
    val exportedAtIso: String = "",
    val summary: BackupSummaryDto? = null,
    val expenses: List<BackupExpenseDto>,
    val budgets: List<BackupBudgetDto>
)

/** Detailed result returned when importing a standard JSON backup. */
data class BackupImportDetails(
    val expenses: List<Expense>,
    val budgets: List<Budget>,
    val primaryCurrency: String?
)

/**
 * Pure Kotlin serialization for standard JSON Backup/Restore and CSV Statistics Export.
 */
object ExportBackupSerializer {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun formatIsoUtc(epochMillis: Long): String {
        val isoFormat = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return isoFormat.format(Date(epochMillis))
    }

    private fun roundTwoDecimals(value: Double): Double = (value * 100.0).roundToInt() / 100.0

    /** Exports expenses and budgets to a standard, self-describing JSON backup string. */
    fun exportToJson(
        expenses: List<Expense>,
        budgets: List<Budget>,
        nowMillis: Long = System.currentTimeMillis(),
        primaryCurrency: String = CurrencyCatalog.BASE_CURRENCY_CODE
    ): String {
        val totalUsd = expenses.sumOf { CurrencyCatalog.toUsd(it.amount, it.currencyCode) }
        val payload = BackupPayloadDto(
            version = 2,
            schemaVersion = 2,
            appName = "SpendWise",
            baseCurrency = CurrencyCatalog.BASE_CURRENCY_CODE,
            primaryCurrency = CurrencyCatalog.find(primaryCurrency).code,
            exportedAtMillis = nowMillis,
            exportedAtIso = formatIsoUtc(nowMillis),
            summary = BackupSummaryDto(
                totalExpensesCount = expenses.size,
                totalBudgetsCount = budgets.size,
                totalAmountUsd = roundTwoDecimals(totalUsd)
            ),
            expenses = expenses.map {
                BackupExpenseDto(
                    amount = it.amount,
                    currencyCode = it.currencyCode,
                    amountInUsd = roundTwoDecimals(CurrencyCatalog.toUsd(it.amount, it.currencyCode)),
                    categoryId = it.categoryId,
                    note = it.note,
                    paymentMethod = it.paymentMethod.name,
                    recurrence = it.recurrence.name,
                    dateEpochMillis = it.dateEpochMillis,
                    dateIso = formatIsoUtc(it.dateEpochMillis)
                )
            },
            budgets = budgets.map {
                BackupBudgetDto(
                    categoryId = it.categoryId,
                    limitAmount = it.limitAmount,
                    currencyCode = it.currencyCode,
                    autoResetMonthly = it.autoResetMonthly
                )
            }
        )
        return json.encodeToString(payload)
    }

    /** Parses a JSON backup string (v1 or v2) back into domain Expense and Budget lists. */
    fun importFromJson(rawJson: String, userId: String): Result<Pair<List<Expense>, List<Budget>>> =
        importDetailedFromJson(rawJson, userId).map { it.expenses to it.budgets }

    /** Parses a JSON backup string (v1 or v2) with optional primary currency metadata. */
    fun importDetailedFromJson(rawJson: String, userId: String): Result<BackupImportDetails> =
        runCatching {
            val payload = json.decodeFromString<BackupPayloadDto>(rawJson)
            val expenses = payload.expenses.mapNotNull { dto ->
                if (dto.amount <= 0.0 || dto.amount > 100_000_000.0) null
                else Expense(
                    userId = userId,
                    amount = dto.amount,
                    currencyCode = CurrencyCatalog.find(dto.currencyCode).code,
                    categoryId = PredefinedCategories.findById(dto.categoryId).id,
                    note = dto.note?.take(300)?.takeIf { it.isNotBlank() },
                    paymentMethod = PaymentMethod.fromRaw(dto.paymentMethod),
                    recurrence = RecurrenceInterval.fromRaw(dto.recurrence),
                    dateEpochMillis = dto.dateEpochMillis.coerceAtLeast(0L)
                )
            }
            val budgets = payload.budgets.mapNotNull { dto ->
                if (dto.limitAmount < 0.0 || dto.limitAmount > 100_000_000.0) null
                else Budget(
                    id = dto.categoryId,
                    userId = userId,
                    categoryId = dto.categoryId,
                    limitAmount = dto.limitAmount,
                    currencyCode = CurrencyCatalog.find(dto.currencyCode).code,
                    autoResetMonthly = dto.autoResetMonthly
                )
            }
            BackupImportDetails(
                expenses = expenses,
                budgets = budgets,
                primaryCurrency = payload.primaryCurrency.takeIf { it.isNotBlank() }
            )
        }

    /** Formats expenses as an RFC-4180 CSV spreadsheet string. */
    fun exportToCsv(expenses: List<Expense>, displayCurrency: String): String {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("Date,Category,Amount,Currency,Converted ($displayCurrency),Payment Method,Recurrence,Note")
        for (expense in expenses.sortedByDescending { it.dateEpochMillis }) {
            val catName = PredefinedCategories.findById(expense.categoryId).nameEn
            val dateStr = dateFormat.format(Date(expense.dateEpochMillis))
            val converted = CurrencyCatalog.convert(expense.amount, expense.currencyCode, displayCurrency)
            val escapedNote = (expense.note ?: "").replace("\"", "\"\"")
            sb.appendLine(
                "\"$dateStr\",\"$catName\",${"%.2f".format(Locale.US, expense.amount)},${expense.currencyCode},${"%.2f".format(Locale.US, converted)},${expense.paymentMethod.name},${expense.recurrence.name},\"$escapedNote\""
            )
        }
        return sb.toString()
    }
}
