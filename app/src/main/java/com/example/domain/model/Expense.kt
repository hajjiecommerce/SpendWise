package com.example.domain.model

/** Supported payment methods for an expense. */
enum class PaymentMethod {
    CASH,
    CARD,
    WALLET;

    companion object {
        fun fromRaw(raw: String): PaymentMethod =
            entries.firstOrNull { it.name == raw } ?: CARD
    }
}

/** Recurring repeat schedule for an expense. */
enum class RecurrenceInterval {
    NONE,
    DAILY,
    WEEKLY,
    MONTHLY;

    companion object {
        fun fromRaw(raw: String): RecurrenceInterval =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

/**
 * Pure Kotlin domain model representing an expense transaction.
 */
data class Expense(
    val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val currencyCode: String = "USD",
    val categoryId: String = "other",
    val note: String? = null,
    val paymentMethod: PaymentMethod = PaymentMethod.CARD,
    val recurrence: RecurrenceInterval = RecurrenceInterval.NONE,
    val dateEpochMillis: Long = System.currentTimeMillis(),
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Pure Kotlin domain model representing an overall or per-category monthly budget.
 */
data class Budget(
    val id: String = "",
    val userId: String = "",
    val categoryId: String = OVERALL_BUDGET_ID,
    val limitAmount: Double = 0.0,
    val currencyCode: String = "USD",
    val autoResetMonthly: Boolean = true
) {
    companion object {
        const val OVERALL_BUDGET_ID = "overall"
    }
}
