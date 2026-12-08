package com.example.presentation.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.model.ApiProviderMode
import com.example.domain.model.UserPreferences
import com.example.util.ApiSecurityValidator
import kotlinx.coroutines.launch

/**
 * Dedicated bottom sheet for configuring, testing, and storing a user-supplied API key
 * (Gemini REST or OpenAI-compatible HTTPS endpoint) or switching back to built-in Firebase AI.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApiConfigBottomSheet(
    currentMode: ApiProviderMode,
    currentApiKey: String,
    currentBaseUrl: String,
    currentModel: String,
    onSave: (mode: ApiProviderMode, apiKey: String, baseUrl: String, model: String) -> Unit,
    onClear: () -> Unit,
    onTestConnection: suspend (mode: ApiProviderMode, apiKey: String, baseUrl: String, model: String) -> Result<String>,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var selectedMode by remember { mutableStateOf(currentMode) }
    var apiKey by remember { mutableStateOf(currentApiKey) }
    var baseUrl by remember {
        mutableStateOf(currentBaseUrl.ifBlank { UserPreferences.DEFAULT_OPENAI_BASE_URL })
    }
    var modelName by remember { mutableStateOf(currentModel) }
    var showKey by remember { mutableStateOf(false) }

    var isTesting by remember { mutableStateOf(false) }
    var testResultSuccess by remember { mutableStateOf<String?>(null) }
    var testResultError by remember { mutableStateOf<String?>(null) }

    val isBaseUrlValid = selectedMode != ApiProviderMode.CUSTOM_OPENAI ||
        ApiSecurityValidator.isSafeHttpsEndpoint(baseUrl)

    val canSave = when (selectedMode) {
        ApiProviderMode.BUILT_IN_AI -> true
        ApiProviderMode.CUSTOM_GEMINI -> apiKey.isNotBlank()
        ApiProviderMode.CUSTOM_OPENAI -> apiKey.isNotBlank() && isBaseUrlValid
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.api_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Text(
                text = stringResource(R.string.api_provider_label),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedMode == ApiProviderMode.BUILT_IN_AI,
                    onClick = {
                        selectedMode = ApiProviderMode.BUILT_IN_AI
                        testResultSuccess = null
                        testResultError = null
                    },
                    label = { Text(stringResource(R.string.api_mode_builtin)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("api_mode_builtin_chip")
                )
                FilterChip(
                    selected = selectedMode == ApiProviderMode.CUSTOM_GEMINI,
                    onClick = {
                        selectedMode = ApiProviderMode.CUSTOM_GEMINI
                        testResultSuccess = null
                        testResultError = null
                    },
                    label = { Text(stringResource(R.string.api_mode_gemini)) },
                    modifier = Modifier.testTag("api_mode_gemini_chip")
                )
                FilterChip(
                    selected = selectedMode == ApiProviderMode.CUSTOM_OPENAI,
                    onClick = {
                        selectedMode = ApiProviderMode.CUSTOM_OPENAI
                        testResultSuccess = null
                        testResultError = null
                    },
                    label = { Text(stringResource(R.string.api_mode_openai)) },
                    modifier = Modifier.testTag("api_mode_openai_chip")
                )
            }

            if (selectedMode == ApiProviderMode.BUILT_IN_AI) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = stringResource(R.string.api_builtin_info),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = {
                        apiKey = it
                        testResultSuccess = null
                        testResultError = null
                    },
                    label = { Text(stringResource(R.string.api_key_label)) },
                    placeholder = {
                        Text(
                            if (selectedMode == ApiProviderMode.CUSTOM_GEMINI) "AIza…"
                            else "sk-…"
                        )
                    },
                    singleLine = true,
                    visualTransformation = if (showKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showKey = !showKey }) {
                            Icon(
                                imageVector = if (showKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = stringResource(R.string.api_toggle_key_visibility)
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_key_input")
                )

                if (selectedMode == ApiProviderMode.CUSTOM_OPENAI) {
                    OutlinedTextField(
                        value = baseUrl,
                        onValueChange = {
                            baseUrl = it
                            testResultSuccess = null
                            testResultError = null
                        },
                        label = { Text(stringResource(R.string.api_base_url_label)) },
                        placeholder = { Text(UserPreferences.DEFAULT_OPENAI_BASE_URL) },
                        isError = !isBaseUrlValid,
                        supportingText = if (!isBaseUrlValid) {
                            { Text(stringResource(R.string.api_invalid_https_url)) }
                        } else {
                            null
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("api_base_url_input")
                    )
                }

                OutlinedTextField(
                    value = modelName,
                    onValueChange = { modelName = it },
                    label = { Text(stringResource(R.string.api_model_label)) },
                    placeholder = {
                        Text(
                            if (selectedMode == ApiProviderMode.CUSTOM_GEMINI) {
                                UserPreferences.DEFAULT_GEMINI_MODEL
                            } else {
                                UserPreferences.DEFAULT_OPENAI_MODEL
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("api_model_input")
                )

                Text(
                    text = stringResource(R.string.api_local_privacy_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (testResultSuccess != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = testResultSuccess!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                if (testResultError != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = testResultError!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp)
                        )
                    }
                }

                OutlinedButton(
                    enabled = apiKey.isNotBlank() && isBaseUrlValid && !isTesting,
                    onClick = {
                        testResultSuccess = null
                        testResultError = null
                        isTesting = true
                        scope.launch {
                            val res = onTestConnection(selectedMode, apiKey, baseUrl, modelName)
                            isTesting = false
                            res.fold(
                                onSuccess = { info -> testResultSuccess = info },
                                onFailure = { err ->
                                    testResultError = err.localizedMessage ?: "Connection failed"
                                }
                            )
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("api_test_connection_button")
                ) {
                    if (isTesting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.api_testing))
                    } else {
                        Text(stringResource(R.string.api_test_connection))
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (currentApiKey.isNotBlank() || currentMode != ApiProviderMode.BUILT_IN_AI) {
                    TextButton(
                        onClick = {
                            onClear()
                            onDismiss()
                        },
                        modifier = Modifier.testTag("api_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.api_remove_key))
                    }
                }
                Spacer(Modifier.weight(1f))
                Button(
                    enabled = canSave && !isTesting,
                    onClick = {
                        onSave(selectedMode, apiKey, baseUrl, modelName)
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("api_save_button")
                ) {
                    Text(stringResource(R.string.action_save))
                }
            }
        }
    }
}
