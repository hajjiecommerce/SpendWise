package com.example.presentation.lock

import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.util.BiometricAvailability
import com.example.util.BiometricLockHelper
import com.example.util.PinSecurityHelper

/**
 * BiometricPrompt (fingerprint / device pattern / PIN) and app PIN lock overlay
 * protecting user financial data when enabled.
 */
@Composable
fun LockScreen(
    pinLockEnabled: Boolean,
    expectedPin: String,
    biometricEnabled: Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    var enteredPin by remember { mutableStateOf("") }
    var wrongPinError by remember { mutableStateOf(false) }
    var biometricStatusMessage by remember { mutableStateOf<String?>(null) }
    var showEnrollSettingsAction by remember { mutableStateOf(false) }

    val failedMsg = stringResource(R.string.lock_biometric_failed)
    val noneEnrolledMsg = stringResource(R.string.lock_biometric_none_enrolled)
    val unavailableMsg = stringResource(R.string.lock_biometric_unavailable)
    val promptTitle = stringResource(R.string.lock_title)
    val promptSubtitle = stringResource(R.string.lock_biometric_prompt_subtitle)

    val launchBiometric = remember(context, promptTitle, promptSubtitle, failedMsg, noneEnrolledMsg, unavailableMsg) {
        {
            biometricStatusMessage = null
            showEnrollSettingsAction = false
            val activity = context as? FragmentActivity
            if (activity != null) {
                when (BiometricLockHelper.checkAvailability(activity)) {
                    BiometricAvailability.Available -> {
                        BiometricLockHelper.authenticate(
                            activity = activity,
                            title = promptTitle,
                            subtitle = promptSubtitle,
                            onSuccess = onUnlocked,
                            onFailedAttempt = {
                                biometricStatusMessage = failedMsg
                            },
                            onError = { errorCode, message ->
                                val isCancel = errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                                    errorCode == BiometricPrompt.ERROR_CANCELED
                                if (!isCancel && message.isNotBlank()) {
                                    biometricStatusMessage = message
                                }
                            }
                        )
                    }
                    BiometricAvailability.NoneEnrolled -> {
                        biometricStatusMessage = noneEnrolledMsg
                        showEnrollSettingsAction = true
                    }
                    BiometricAvailability.Unavailable -> {
                        biometricStatusMessage = unavailableMsg
                    }
                }
            }
        }
    }

    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled) {
            launchBiometric()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .testTag("lock_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.lock_title),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.lock_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            if (biometricStatusMessage != null) {
                Spacer(Modifier.height(12.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = biometricStatusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (pinLockEnabled && PinSecurityHelper.hasConfiguredPin(expectedPin)) {
                Spacer(Modifier.height(24.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    repeat(4) { idx ->
                        val filled = idx < enteredPin.length
                        Box(
                            modifier = Modifier
                                .size(16.dp)
                                .clip(CircleShape)
                                .background(
                                    if (filled) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                if (wrongPinError) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.lock_wrong_pin),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                Spacer(Modifier.height(24.dp))

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("BIO", "0", "DEL")
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { key ->
                                when (key) {
                                    "BIO" -> {
                                        if (biometricEnabled) {
                                            FilledTonalButton(
                                                onClick = launchBiometric,
                                                shape = CircleShape,
                                                modifier = Modifier
                                                    .size(68.dp)
                                                    .testTag("lock_biometric_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Fingerprint,
                                                    contentDescription = stringResource(R.string.lock_use_biometric)
                                                )
                                            }
                                        } else {
                                            Spacer(Modifier.size(68.dp))
                                        }
                                    }
                                    "DEL" -> {
                                        FilledTonalButton(
                                            onClick = {
                                                if (enteredPin.isNotEmpty()) {
                                                    enteredPin = enteredPin.dropLast(1)
                                                    wrongPinError = false
                                                }
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.size(68.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Backspace,
                                                contentDescription = stringResource(R.string.action_delete)
                                            )
                                        }
                                    }
                                    else -> {
                                        FilledTonalButton(
                                            onClick = {
                                                if (enteredPin.length < 4) {
                                                    val next = enteredPin + key
                                                    enteredPin = next
                                                    wrongPinError = false
                                                    if (next.length == 4) {
                                                        if (PinSecurityHelper.verifyPin(next, expectedPin)) {
                                                            onUnlocked()
                                                        } else {
                                                            wrongPinError = true
                                                            enteredPin = ""
                                                        }
                                                    }
                                                }
                                            },
                                            shape = CircleShape,
                                            modifier = Modifier.size(68.dp)
                                        ) {
                                            Text(
                                                text = key,
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else if (biometricEnabled) {
                Spacer(Modifier.height(28.dp))
                FilledTonalButton(
                    onClick = launchBiometric,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("lock_biometric_button")
                ) {
                    Icon(Icons.Rounded.Fingerprint, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.lock_use_biometric))
                }
                if (showEnrollSettingsAction) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = {
                            BiometricLockHelper.openSecuritySettings(context)
                        },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.Settings, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.lock_open_device_settings))
                    }
                }
            } else {
                TextButton(onClick = onUnlocked) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    }
}
