package com.example.util

import android.app.KeyguardManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/** Device capability state for BiometricPrompt (fingerprint / face / device pattern or PIN). */
sealed interface BiometricAvailability {
    data object Available : BiometricAvailability
    data object NoneEnrolled : BiometricAvailability
    data object Unavailable : BiometricAvailability
}

/**
 * Helper encapsulating AndroidX [BiometricPrompt] authentication with support for
 * biometric sensors (fingerprint/face) and device credentials (pattern/PIN/password).
 */
object BiometricLockHelper {

    fun checkAvailability(context: Context): BiometricAvailability {
        val biometricManager = BiometricManager.from(context)
        val keyguardManager = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val hasDeviceCredential = keyguardManager?.isDeviceSecure == true

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return when (
                biometricManager.canAuthenticate(
                    Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL
                )
            ) {
                BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    if (hasDeviceCredential) BiometricAvailability.Available
                    else BiometricAvailability.NoneEnrolled
                }
                else -> {
                    if (hasDeviceCredential) BiometricAvailability.Available
                    else BiometricAvailability.Unavailable
                }
            }
        }

        return when (biometricManager.canAuthenticate(Authenticators.BIOMETRIC_WEAK)) {
            BiometricManager.BIOMETRIC_SUCCESS -> BiometricAvailability.Available
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                if (hasDeviceCredential) BiometricAvailability.Available
                else BiometricAvailability.NoneEnrolled
            }
            else -> {
                if (hasDeviceCredential) BiometricAvailability.Available
                else BiometricAvailability.Unavailable
            }
        }
    }

    /**
     * Launches the system [BiometricPrompt] allowing fingerprint/biometrics or device pattern/PIN/password.
     */
    fun authenticate(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onFailedAttempt: () -> Unit = {},
        onError: (errorCode: Int, message: String) -> Unit = { _, _ -> }
    ) {
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    onSuccess()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    onFailedAttempt()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    onError(errorCode, errString.toString())
                }
            }
        )

        val infoBuilder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(subtitle)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            infoBuilder.setAllowedAuthenticators(
                Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            infoBuilder.setDeviceCredentialAllowed(true)
        }

        prompt.authenticate(infoBuilder.build())
    }

    /**
     * Builds an Intent to open system security / biometric enrollment settings when no credential is set.
     */
    @Suppress("UNUSED_PARAMETER")
    fun createEnrollSecurityIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            return Intent(Settings.ACTION_BIOMETRIC_ENROLL).apply {
                putExtra(
                    Settings.EXTRA_BIOMETRIC_AUTHENTICATORS_ALLOWED,
                    Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL
                )
            }
        }
        return Intent(Settings.ACTION_SECURITY_SETTINGS)
    }

    /**
     * Opens biometric enrollment settings on Android 11+, falling back to general security settings.
     */
    fun openSecuritySettings(context: Context) {
        val enrollIntent = createEnrollSecurityIntent(context)
        try {
            context.startActivity(enrollIntent)
        } catch (_: ActivityNotFoundException) {
            context.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
        }
    }
}
