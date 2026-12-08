package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.FirestoreBudgetDto
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.domain.model.Budget
import com.example.domain.repository.BudgetRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

/**
 * Firestore-backed implementation of [BudgetRepository] scoped strictly to the signed-in user.
 */
class FirestoreBudgetRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : BudgetRepository {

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

    override fun observeBudgets(userId: String): Flow<List<Budget>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val uid = requireUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("budgets")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        FirestoreBudgetDto::class.java,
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

    override suspend fun upsertBudget(budget: Budget): Result<Unit> {
        val docId = budget.categoryId.ifBlank { Budget.OVERALL_BUDGET_ID }
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/budgets/$docId"
        return try {
            val uid = requireUserId()
            require(budget.limitAmount >= 0.0 && budget.limitAmount <= 100_000_000.0) {
                "Budget limit must be between 0 and 100,000,000"
            }
            require(docId.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "Invalid budget category ID"
            }
            val docRef = db.collection("users").document(uid).collection("budgets").document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(FirestoreBudgetDto.toUpdateMap(budget)).await()
            } else {
                docRef.set(FirestoreBudgetDto.toCreateMap(uid, budget.copy(categoryId = docId))).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        var docPath = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireUserId(userId)
            require(budgetId.isNotBlank()) { "Budget ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("budgets").document(budgetId)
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

    override suspend fun clearAllBudgets(userId: String): Result<Unit> {
        val colPath = "users/$userId/budgets"
        return try {
            val uid = requireUserId(userId)
            val snapshot = db.collection("users").document(uid).collection("budgets").get().await()
            for (chunk in snapshot.documents.chunked(400)) {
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

    override suspend fun importBudgets(userId: String, budgets: List<Budget>): Result<Int> {
        val colPath = "users/$userId/budgets"
        return try {
            val uid = requireUserId(userId)
            var count = 0
            for (budget in budgets) {
                val res = upsertBudget(budget.copy(userId = uid))
                if (res.isSuccess) count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }
}
