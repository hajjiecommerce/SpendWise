package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FirestoreExpenseDto
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.Expense
import com.example.domain.repository.ExpenseRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed implementation of [ExpenseRepository] scoped strictly to the signed-in user.
 */
class FirestoreExpenseRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : ExpenseRepository {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user mismatch; refusing cross-user operation.")
        }
        return uid
    }

    override fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val uid = requireUserId(userId)
        val path = "users/$uid/expenses"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("expenses")
                .orderBy("dateEpochMillis", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreExpenseDto::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).map { it.toDomain() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun addExpense(expense: Expense): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            require(expense.amount > 0.0 && expense.amount <= 100_000_000.0) {
                "Expense amount must be between 0.01 and 100,000,000"
            }
            val docRef = db.collection("users").document(uid).collection("expenses").document()
            docPath = docRef.path
            docRef.set(FirestoreExpenseDto.toCreateMap(uid, expense)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun updateExpense(expense: Expense): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            require(expense.id.isNotBlank()) { "Expense ID must not be blank for update" }
            require(expense.amount > 0.0 && expense.amount <= 100_000_000.0) {
                "Expense amount must be between 0.01 and 100,000,000"
            }
            val docRef = db.collection("users").document(uid).collection("expenses").document(expense.id)
            docPath = docRef.path
            docRef.update(FirestoreExpenseDto.toUpdateMap(expense)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "Expense ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("expenses").document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun restoreExpense(expense: Expense): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/${expense.id}"
        return try {
            val uid = requireUserId()
            val targetId = expense.id.takeIf { it.isNotBlank() && it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) }
            val docRef = if (targetId != null) {
                db.collection("users").document(uid).collection("expenses").document(targetId)
            } else {
                db.collection("users").document(uid).collection("expenses").document()
            }
            docPath = docRef.path
            docRef.set(FirestoreExpenseDto.toCreateMap(uid, expense)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun clearAllExpenses(userId: String): Result<Unit> {
        val colPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val snapshot = db.collection("users").document(uid).collection("expenses").get().await()
            val batches = snapshot.documents.chunked(400)
            for (chunk in batches) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, colPath)
            Result.failure(e)
        }
    }

    override suspend fun importExpenses(userId: String, expenses: List<Expense>): Result<Int> {
        val colPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val col = db.collection("users").document(uid).collection("expenses")
            var imported = 0
            for (chunk in expenses.chunked(400)) {
                val batch = db.batch()
                chunk.forEach { expense ->
                    val docRef = col.document()
                    batch.set(docRef, FirestoreExpenseDto.toCreateMap(uid, expense))
                    imported++
                }
                batch.commit().await()
            }
            Result.success(imported)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }
}
