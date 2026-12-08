package com.example

import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.widget.Toast
import androidx.credentials.CredentialManager
import com.example.data.remote.configureAppCheck
import com.example.data.repository.DataStorePreferencesRepository
import com.example.data.repository.FirestoreExpenseRepository
import com.example.data.repository.LocalTrialStore
import com.example.domain.model.AppLanguage
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.presentation.auth.AuthScreen
import com.example.presentation.auth.onGoogleSignInClicked
import com.example.presentation.navigation.SpendWiseAppShell
import com.example.ui.theme.SpendWiseTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Root Activity configuring App Check with launch intent, edge-to-edge insets,
 * dynamic RTL/LTR locale switching, theme mode, and Google Sign-In gating.
 */
class MainActivity : FragmentActivity() {

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure Firebase App Check with launch intent before any UI or ViewModels
        configureAppCheck(this, intent)

        enableEdgeToEdge()
        setContent {
            val widthSizeClass = calculateWindowSizeClass(this).widthSizeClass
            val baseContext = LocalContext.current
            val prefsRepo = remember(baseContext) {
                DataStorePreferencesRepository(baseContext.applicationContext)
            }
            val prefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val scope = rememberCoroutineScope()

            val systemDark = isSystemInDarkTheme()
            val darkTheme = when (prefs.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            val initialSystemLocale = remember { Locale.getDefault() }
            val isArabic = when (prefs.language) {
                AppLanguage.ARABIC -> true
                AppLanguage.ENGLISH -> false
                AppLanguage.SYSTEM -> initialSystemLocale.language == "ar"
            }

            val localizedContext = remember(baseContext, prefs.language, initialSystemLocale) {
                createLocalizedContext(baseContext, prefs.language, initialSystemLocale)
            }
            val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedContext.resources.configuration,
                LocalLayoutDirection provides layoutDirection
            ) {
                SpendWiseTheme(
                    darkTheme = darkTheme,
                    dynamicColor = prefs.dynamicColor
                ) {
                    AuthGatedRoot(
                        currentLanguage = prefs.language,
                        isArabic = isArabic,
                        widthSizeClass = widthSizeClass,
                        preferencesRepository = prefsRepo,
                        onLanguageChange = { code ->
                            scope.launch { prefsRepo.updateLanguage(code) }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthGatedRoot(
    currentLanguage: AppLanguage,
    isArabic: Boolean,
    widthSizeClass: androidx.compose.material3.windowsizeclass.WindowWidthSizeClass,
    preferencesRepository: DataStorePreferencesRepository,
    onLanguageChange: (String) -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isGuestMode by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
            if (auth.currentUser != null) {
                isGuestMode = false
            }
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null && !isGuestMode) {
        AuthScreen(
            currentLanguage = currentLanguage,
            onLanguageChange = onLanguageChange,
            onAuthSuccess = {
                isGuestMode = false
                currentUser = Firebase.auth.currentUser
            },
            onTryAsGuest = { isGuestMode = true }
        )
    } else {
        val effectiveUserId = user?.uid ?: LocalTrialStore.GUEST_USER_ID
        val guestActive = user == null
        key(effectiveUserId) {
            SpendWiseAppShell(
                currentUserId = effectiveUserId,
                userDisplayName = user?.displayName.orEmpty(),
                userEmail = user?.email.orEmpty(),
                isGuestMode = guestActive,
                isArabic = isArabic,
                widthSizeClass = widthSizeClass,
                preferencesRepository = preferencesRepository,
                onRequestGoogleSignIn = {
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            val signedInUser = Firebase.auth.currentUser
                            if (signedInUser != null) {
                                scope.launch {
                                    val trialStore = LocalTrialStore(context)
                                    val pending = trialStore.getUserCreatedExpenses()
                                    if (pending.isNotEmpty()) {
                                        val dbId = context.getString(R.string.firestore_database_id)
                                        val firestoreRepo = FirestoreExpenseRepository(
                                            FirebaseFirestore.getInstance(dbId)
                                        )
                                        val count = firestoreRepo.importExpenses(
                                            signedInUser.uid,
                                            pending
                                        ).getOrDefault(0)
                                        if (count > 0) {
                                            trialStore.clearTrialUserCreatedFlag()
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.trial_synced_msg, count),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    isGuestMode = false
                                    currentUser = signedInUser
                                }
                            }
                        },
                        onAuthError = { msg ->
                            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                        },
                        scope = scope
                    )
                },
                onExitGuestMode = { isGuestMode = false }
            )
        }
    }
}

private fun createLocalizedContext(
    base: Context,
    language: AppLanguage,
    systemFallbackLocale: Locale
): Context {
    val locale = when (language) {
        AppLanguage.SYSTEM -> systemFallbackLocale
        AppLanguage.ENGLISH, AppLanguage.ARABIC -> Locale.forLanguageTag(language.code)
    }
    Locale.setDefault(locale)
    val config = Configuration(base.resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return base.createConfigurationContext(config)
}
