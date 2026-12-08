package com.example.data.model

import androidx.annotation.Keep
import com.example.domain.model.Budget
import com.example.domain.model.Expense
import com.example.domain.model.PaymentMethod
import com.example.domain.model.RecurrenceInterval
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

/**
 * Firestore document DTO for `/users/{userId}/expenses/{expenseId}`.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreExpenseDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val currencyCode: String = "USD",
    val categoryId: String = "other",
    val note: String? = null,
    val paymentMethod: String = PaymentMethod.CARD.name,
    val recurrence: String = RecurrenceInterval.NONE.name,
    val dateEpochMillis: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toDomain(): Expense = Expense(
        id = id,
        userId = userId,
        amount = amount,
        currencyCode = currencyCode,
        categoryId = categoryId,
        note = note,
        paymentMethod = PaymentMethod.fromRaw(paymentMethod),
        recurrence = RecurrenceInterval.fromRaw(recurrence),
        dateEpochMillis = dateEpochMillis,
        createdAtMillis = createdAt?.toDate()?.time ?: dateEpochMillis,
        updatedAtMillis = updatedAt?.toDate()?.time ?: dateEpochMillis
    )

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun toCreateMap(userId: String, expense: Expense): Map<String, Any> =
            mapOf(
                "userId" to userId,
                "amount" to expense.amount.coerceIn(0.01, 100_000_000.0),
                "currencyCode" to expense.currencyCode.take(5),
                "categoryId" to expense.categoryId.take(50),
                "note" to expense.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                "paymentMethod" to expense.paymentMethod.name,
                "recurrence" to expense.recurrence.name,
                "dateEpochMillis" to expense.dateEpochMillis.coerceAtLeast(0L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

        fun toUpdateMap(expense: Expense): Map<String, Any> =
            mapOf(
                "amount" to expense.amount.coerceIn(0.01, 100_000_000.0),
                "currencyCode" to expense.currencyCode.take(5),
                "categoryId" to expense.categoryId.take(50),
                "note" to (expense.note?.trim()?.take(300) ?: ""),
                "paymentMethod" to expense.paymentMethod.name,
                "recurrence" to expense.recurrence.name,
                "dateEpochMillis" to expense.dateEpochMillis.coerceAtLeast(0L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
    }
}

/**
 * Firestore document DTO for `/users/{userId}/budgets/{budgetId}`.
 */
@Keep
@IgnoreExtraProperties
data class FirestoreBudgetDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val categoryId: String = Budget.OVERALL_BUDGET_ID,
    val limitAmount: Double = 0.0,
    val currencyCode: String = "USD",
    val autoResetMonthly: Boolean = true,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toDomain(): Budget = Budget(
        id = id,
        userId = userId,
        categoryId = categoryId,
        limitAmount = limitAmount,
        currencyCode = currencyCode,
        autoResetMonthly = autoResetMonthly
    )

    companion object {
        fun toCreateMap(userId: String, budget: Budget): Map<String, Any> = mapOf(
            "userId" to userId,
            "categoryId" to budget.categoryId.take(50),
            "limitAmount" to budget.limitAmount.coerceIn(0.0, 100_000_000.0),
            "currencyCode" to budget.currencyCode.take(5),
            "autoResetMonthly" to budget.autoResetMonthly,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )

        fun toUpdateMap(budget: Budget): Map<String, Any> = mapOf(
            "limitAmount" to budget.limitAmount.coerceIn(0.0, 100_000_000.0),
            "currencyCode" to budget.currencyCode.take(5),
            "autoResetMonthly" to budget.autoResetMonthly,
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }
}
