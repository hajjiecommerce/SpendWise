package com.example.presentation.settings

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.fragment.app.FragmentActivity
import com.example.R
import com.example.domain.model.ApiProviderMode
import com.example.domain.model.AppLanguage
import com.example.domain.model.CurrencyCatalog
import com.example.domain.model.ThemeMode
import com.example.presentation.components.ApiConfigBottomSheet
import com.example.presentation.components.CurrencyPickerSheet
import com.example.presentation.components.LanguageSwitcherSelector
import com.example.util.ApiSecurityValidator
import com.example.util.BiometricAvailability
import com.example.util.BiometricLockHelper
import com.example.util.NotificationHelper
import kotlinx.coroutines.launch
import java.util.Locale

/**
 * Screen 6 — Settings: Currency selector with search, notifications + time picker,
 * Theme selector, Dynamic Color, Arabic/English language switcher, PIN & Biometric/Pattern lock,
 * standard JSON Backup/Share/Restore, and Clear All Data.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    userEmail: String,
    userName: String,
    isGuestMode: Boolean,
    isArabic: Boolean,
    onSignOutClick: () -> Unit,
    onGoogleSignInClick: () -> Unit,
    onExitGuestClick: () -> Unit,
    onLockNow: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showCurrencySheet by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var showEnrollPromptDialog by remember { mutableStateOf(false) }
    var showApiConfigSheet by remember { mutableStateOf(false) }

    val exportSuccessMsg = stringResource(R.string.export_success)
    val exportErrorMsg = stringResource(R.string.export_error)
    val dataClearedMsg = stringResource(R.string.data_cleared_msg)
    val shareChooserTitle = stringResource(R.string.share_backup_chooser_title)
    val biometricConfirmTitle = stringResource(R.string.settings_biometric)
    val biometricConfirmSubtitle = stringResource(R.string.settings_biometric_confirm)
    val biometricUnavailableMsg = stringResource(R.string.lock_biometric_unavailable)
    val apiSavedMsg = stringResource(R.string.api_saved_msg)
    val apiClearedMsg = stringResource(R.string.api_cleared_msg)

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        viewModel.setNotifications(granted, prefs.reminderHour, prefs.reminderMinute)
        if (granted) {
            NotificationHelper.scheduleDailyReminder(context, prefs.reminderHour, prefs.reminderMinute)
        }
    }

    val backupLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.exportBackupJson(context, uri)
                Toast.makeText(
                    context,
                    if (res.isSuccess) exportSuccessMsg else exportErrorMsg,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = viewModel.importBackupJson(context, uri)
                res.fold(
                    onSuccess = { count ->
                        Toast.makeText(
                            context,
                            context.getString(R.string.backup_restored_count, count),
                            Toast.LENGTH_SHORT
                        ).show()
                    },
                    onFailure = {
                        Toast.makeText(context, exportErrorMsg, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }

    if (showCurrencySheet) {
        CurrencyPickerSheet(
            selectedCode = prefs.currencyCode,
            isArabic = isArabic,
            onSelect = { code ->
                viewModel.setCurrency(code)
                showCurrencySheet = false
            },
            onDismiss = { showCurrencySheet = false }
        )
    }

    if (showApiConfigSheet) {
        ApiConfigBottomSheet(
            currentMode = prefs.apiProviderMode,
            currentApiKey = prefs.customApiKey,
            currentBaseUrl = prefs.customApiBaseUrl,
            currentModel = prefs.customApiModel,
            onSave = { mode, key, baseUrl, model ->
                viewModel.saveApiConfig(mode, key, baseUrl, model)
                Toast.makeText(context, apiSavedMsg, Toast.LENGTH_SHORT).show()
            },
            onClear = {
                viewModel.clearApiConfig()
                Toast.makeText(context, apiClearedMsg, Toast.LENGTH_SHORT).show()
            },
            onTestConnection = { mode, key, baseUrl, model ->
                viewModel.testApiConnection(mode, key, baseUrl, model)
            },
            onDismiss = { showApiConfigSheet = false }
        )
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(
            initialHour = prefs.reminderHour,
            initialMinute = prefs.reminderMinute
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text(stringResource(R.string.settings_reminder_time)) },
            text = { TimePicker(state = timeState) },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.setNotifications(true, timeState.hour, timeState.minute)
                        NotificationHelper.scheduleDailyReminder(context, timeState.hour, timeState.minute)
                        showTimePicker = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showPinDialog) {
        var pinInput by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(stringResource(R.string.settings_set_pin)) },
            text = {
                OutlinedTextField(
                    value = pinInput,
                    onValueChange = { raw ->
                        val digits = raw.filter { it.isDigit() }
                        if (digits.length <= 4) pinInput = digits
                    },
                    label = { Text(stringResource(R.string.settings_enter_pin)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    enabled = pinInput.length == 4,
                    onClick = {
                        viewModel.setPinLock(true, pinInput)
                        showPinDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(stringResource(R.string.settings_clear_confirm_title)) },
            text = { Text(stringResource(R.string.settings_clear_confirm_body)) },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        showClearConfirm = false
                        scope.launch {
                            viewModel.clearAllUserData()
                            Toast.makeText(context, dataClearedMsg, Toast.LENGTH_SHORT).show()
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showEnrollPromptDialog) {
        AlertDialog(
            onDismissRequest = { showEnrollPromptDialog = false },
            title = { Text(stringResource(R.string.settings_biometric)) },
            text = { Text(stringResource(R.string.lock_biometric_none_enrolled)) },
            confirmButton = {
                Button(
                    onClick = {
                        showEnrollPromptDialog = false
                        BiometricLockHelper.openSecuritySettings(context)
                    }
                ) {
                    Text(stringResource(R.string.lock_open_device_settings))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEnrollPromptDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp)
                .testTag("settings_list"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            // Account Card (Authenticated vs Guest Trial Mode)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    if (isGuestMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.trial_account_title),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = stringResource(R.string.trial_account_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Button(
                                    onClick = onGoogleSignInClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("guest_sign_in_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Login,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(stringResource(R.string.auth_sign_in_google))
                                }
                                OutlinedButton(
                                    onClick = onExitGuestClick,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("exit_trial_button")
                                ) {
                                    Text(stringResource(R.string.trial_exit_button))
                                }
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userName.ifBlank { stringResource(R.string.settings_account) },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = onSignOutClick,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Logout,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.settings_sign_out))
                            }
                        }
                    }
                }
            }

            // Currency & Language
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        val currInfo = CurrencyCatalog.find(prefs.currencyCode)
                        val rateText = if (currInfo.code == CurrencyCatalog.BASE_CURRENCY_CODE) {
                            stringResource(R.string.currency_base_unit_label)
                        } else {
                            CurrencyCatalog.rateAgainstUsdLabel(currInfo.code)
                        }
                        SettingsRowItem(
                            icon = Icons.Rounded.CurrencyExchange,
                            title = stringResource(R.string.settings_currency),
                            subtitle = "${currInfo.flag} ${currInfo.code} (${currInfo.symbol}) • ${currInfo.localizedName(isArabic)}\n$rateText",
                            onClick = { showCurrencySheet = true },
                            modifier = Modifier.testTag("currency_setting_row")
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(12.dp))
                                Text(
                                    text = stringResource(R.string.settings_language),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            LanguageSwitcherSelector(
                                currentLanguage = prefs.language,
                                onLanguageSelected = { lang -> viewModel.setLanguage(lang.code) },
                                includeSystemOption = true
                            )
                        }
                    }
                }
            }

            // Appearance (Theme & Dynamic Color)
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.settings_theme),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            val themes = listOf(
                                ThemeMode.SYSTEM to R.string.theme_system,
                                ThemeMode.LIGHT to R.string.theme_light,
                                ThemeMode.DARK to R.string.theme_dark
                            )
                            themes.forEachIndexed { idx, (mode, resId) ->
                                SegmentedButton(
                                    selected = prefs.themeMode == mode,
                                    onClick = { viewModel.setThemeMode(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, themes.size)
                                ) {
                                    Text(stringResource(resId))
                                }
                            }
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Spacer(Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(R.string.settings_dynamic_color),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Switch(
                                    checked = prefs.dynamicColor,
                                    onCheckedChange = viewModel::setDynamicColor
                                )
                            }
                        }
                    }
                }
            }

            // Notifications & Time Picker
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.settings_notifications),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prefs.notificationsEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (!granted) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                            return@Switch
                                        }
                                    }
                                    viewModel.setNotifications(enabled, prefs.reminderHour, prefs.reminderMinute)
                                    if (enabled) {
                                        NotificationHelper.scheduleDailyReminder(context, prefs.reminderHour, prefs.reminderMinute)
                                    } else {
                                        NotificationHelper.cancelDailyReminder(context)
                                    }
                                }
                            )
                        }
                        if (prefs.notificationsEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Rounded.Schedule,
                                title = stringResource(R.string.settings_reminder_time),
                                subtitle = "%02d:%02d".format(Locale.US, prefs.reminderHour, prefs.reminderMinute),
                                onClick = { showTimePicker = true }
                            )
                        }
                    }
                }
            }

            // Security (PIN & Biometrics)
            item {
                Text(
                    text = stringResource(R.string.settings_security),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = stringResource(R.string.settings_pin_lock),
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = prefs.pinLockEnabled,
                                onCheckedChange = { enabled ->
                                    if (enabled) {
                                        showPinDialog = true
                                    } else {
                                        viewModel.setPinLock(false, "")
                                    }
                                }
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fingerprint,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_biometric),
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = stringResource(R.string.settings_biometric_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = prefs.biometricEnabled,
                                onCheckedChange = { enabled ->
                                    if (!enabled) {
                                        viewModel.setBiometricLock(false)
                                    } else {
                                        when (BiometricLockHelper.checkAvailability(context)) {
                                            BiometricAvailability.Available -> {
                                                val activity = context as? FragmentActivity
                                                if (activity != null) {
                                                    BiometricLockHelper.authenticate(
                                                        activity = activity,
                                                        title = biometricConfirmTitle,
                                                        subtitle = biometricConfirmSubtitle,
                                                        onSuccess = {
                                                            viewModel.setBiometricLock(true)
                                                        },
                                                        onError = { _, msg ->
                                                            if (msg.isNotBlank()) {
                                                                Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                                                            }
                                                        }
                                                    )
                                                } else {
                                                    viewModel.setBiometricLock(true)
                                                }
                                            }
                                            BiometricAvailability.NoneEnrolled -> {
                                                showEnrollPromptDialog = true
                                            }
                                            BiometricAvailability.Unavailable -> {
                                                Toast.makeText(context, biometricUnavailableMsg, Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.testTag("biometric_lock_switch")
                            )
                        }
                        if (prefs.pinLockEnabled || prefs.biometricEnabled) {
                            HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                            SettingsRowItem(
                                icon = Icons.Rounded.Lock,
                                title = stringResource(R.string.settings_lock_now),
                                subtitle = "",
                                onClick = onLockNow,
                                modifier = Modifier.testTag("lock_now_row")
                            )
                        }
                    }
                }
            }

            // API & Integrations
            item {
                Text(
                    text = stringResource(R.string.settings_api_section),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    val providerLabel = when (prefs.apiProviderMode) {
                        ApiProviderMode.BUILT_IN_AI -> stringResource(R.string.api_mode_builtin)
                        ApiProviderMode.CUSTOM_GEMINI -> stringResource(R.string.api_mode_gemini)
                        ApiProviderMode.CUSTOM_OPENAI -> stringResource(R.string.api_mode_openai)
                    }
                    val apiSubtitle = if (
                        prefs.apiProviderMode == ApiProviderMode.BUILT_IN_AI ||
                        prefs.customApiKey.isBlank()
                    ) {
                        stringResource(R.string.settings_api_builtin_desc)
                    } else {
                        stringResource(
                            R.string.settings_api_custom_desc,
                            providerLabel,
                            ApiSecurityValidator.maskApiKey(prefs.customApiKey)
                        )
                    }
                    SettingsRowItem(
                        icon = Icons.Rounded.Key,
                        title = stringResource(R.string.settings_api_title),
                        subtitle = apiSubtitle,
                        onClick = { showApiConfigSheet = true },
                        modifier = Modifier.testTag("api_config_setting_row")
                    )
                }
            }

            // Backup, Restore & Clear Data
            item {
                Text(
                    text = stringResource(R.string.settings_data),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
            }
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column {
                        SettingsRowItem(
                            icon = Icons.Rounded.Backup,
                            title = stringResource(R.string.settings_backup_json),
                            subtitle = stringResource(R.string.settings_backup_json_desc),
                            onClick = { backupLauncher.launch(viewModel.suggestedBackupFileName()) },
                            modifier = Modifier.testTag("backup_json_row")
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsRowItem(
                            icon = Icons.Rounded.Share,
                            title = stringResource(R.string.settings_share_backup_json),
                            subtitle = stringResource(R.string.settings_share_backup_desc),
                            onClick = {
                                scope.launch {
                                    viewModel.createShareBackupIntent(context, shareChooserTitle).fold(
                                        onSuccess = { intent -> context.startActivity(intent) },
                                        onFailure = {
                                            Toast.makeText(context, exportErrorMsg, Toast.LENGTH_SHORT).show()
                                        }
                                    )
                                }
                            },
                            modifier = Modifier.testTag("share_json_row")
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsRowItem(
                            icon = Icons.Rounded.Restore,
                            title = stringResource(R.string.settings_restore_json),
                            subtitle = stringResource(R.string.settings_restore_json_desc),
                            onClick = { restoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier.testTag("restore_json_row")
                        )
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                        SettingsRowItem(
                            icon = Icons.Rounded.DeleteForever,
                            title = stringResource(R.string.settings_clear_all),
                            subtitle = "",
                            isDestructive = true,
                            onClick = { showClearConfirm = true },
                            modifier = Modifier.testTag("clear_all_data_row")
                        )
                    }
                }
            }

            item {
                Text(
                    text = stringResource(R.string.developer_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                        .testTag("settings_developer_footer")
                )
            }
        }
    }
}

@Composable
private fun SettingsRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDestructive: Boolean = false
) {
    val tint = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = if (isDestructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

