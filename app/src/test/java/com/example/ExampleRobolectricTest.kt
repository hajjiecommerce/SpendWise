package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("SpendWise", appName)
    }

    @Test
    fun `read provisioned firestore database id from resources`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbId = context.getString(R.string.firestore_database_id)
        assertEquals("ai-studio-android-spendwis-3d86349c-1374-4e96-9489-7419fea890bb", dbId)
    }

    @Test
    fun `local trial store seeds sample data and tracks user created expenses`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.repository.LocalTrialStore(context)
        assertEquals(0, store.getUserCreatedExpenses().size)

        val addedId = store.addExpense(
            com.example.domain.model.Expense(
                amount = 25.0,
                currencyCode = "USD",
                categoryId = "food",
                note = "Trial lunch"
            )
        )
        assertEquals(true, addedId.startsWith("trial_"))
        assertEquals(1, store.getUserCreatedExpenses().size)
    }

    @Test
    fun `financial backup service saves locally, shares via FileProvider, and restores`() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val store = com.example.data.repository.LocalTrialStore(context)
        val expRepo = com.example.data.repository.LocalTrialExpenseRepository(store)
        val budRepo = com.example.data.repository.LocalTrialBudgetRepository(store)
        val prefsRepo = com.example.data.repository.DataStorePreferencesRepository(context)
        val service = com.example.data.service.FinancialBackupService(expRepo, budRepo, prefsRepo)

        val artifact = service.buildStandardJsonExport(com.example.data.repository.LocalTrialStore.GUEST_USER_ID).getOrThrow()
        assertEquals(true, artifact.fileName.endsWith(".json"))
        assertEquals(true, artifact.expensesCount > 0)
        assertEquals(true, artifact.jsonContent.contains("\"baseCurrency\": \"USD\""))

        // Save locally to a file URI and restore it
        val localFile = java.io.File(context.cacheDir, "local_backup_test.json")
        val localUri = android.net.Uri.fromFile(localFile)
        service.saveBackupLocally(context, com.example.data.repository.LocalTrialStore.GUEST_USER_ID, localUri).getOrThrow()
        assertEquals(true, localFile.exists() && localFile.length() > 0)

        val restored = service.restoreBackupFromUri(context, com.example.data.repository.LocalTrialStore.GUEST_USER_ID, localUri).getOrThrow()
        assertEquals(true, restored.totalRestored > 0)

        // Share chooser Intent with FileProvider URI
        val shareChooser = service.createShareBackupIntent(
            context,
            com.example.data.repository.LocalTrialStore.GUEST_USER_ID,
            "Share"
        ).getOrThrow()
        assertEquals(android.content.Intent.ACTION_CHOOSER, shareChooser.action)
        val innerIntent = androidx.core.content.IntentCompat.getParcelableExtra(
            shareChooser,
            android.content.Intent.EXTRA_INTENT,
            android.content.Intent::class.java
        )
        assertEquals(android.content.Intent.ACTION_SEND, innerIntent?.action)
        assertEquals("application/json", innerIntent?.type)
        val streamUri = innerIntent?.let {
            androidx.core.content.IntentCompat.getParcelableExtra(
                it,
                android.content.Intent.EXTRA_STREAM,
                android.net.Uri::class.java
            )
        }
        assertEquals("content", streamUri?.scheme)
    }

    @Test
    fun `biometric lock helper evaluates availability and security intent cleanly`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val availability = com.example.util.BiometricLockHelper.checkAvailability(context)
        assertEquals(
            true,
            availability is com.example.util.BiometricAvailability.Available ||
                availability is com.example.util.BiometricAvailability.NoneEnrolled ||
                availability is com.example.util.BiometricAvailability.Unavailable
        )
        val enrollIntent = com.example.util.BiometricLockHelper.createEnrollSecurityIntent(context)
        assertEquals(true, enrollIntent.action != null)
    }

    @Test
    fun `pin security helper hashes pin with salt and verifies without storing plaintext`() {
        val rawPin = "4829"
        val hashed = com.example.util.PinSecurityHelper.hashPin(rawPin)
        assertEquals(true, hashed.startsWith("v1:"))
        assertEquals(false, hashed.contains(rawPin))
        assertEquals(true, com.example.util.PinSecurityHelper.hasConfiguredPin(hashed))
        assertEquals(true, com.example.util.PinSecurityHelper.verifyPin(rawPin, hashed))
        assertEquals(false, com.example.util.PinSecurityHelper.verifyPin("0000", hashed))
    }
}
