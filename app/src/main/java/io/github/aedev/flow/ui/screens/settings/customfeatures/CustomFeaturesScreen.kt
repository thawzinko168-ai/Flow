package io.github.aedev.flow.ui.screens.settings.customfeatures

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Subtitles
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.aedev.flow.R
import io.github.aedev.flow.data.customfeatures.NvidiaModel
import io.github.aedev.flow.ui.components.settings.SettingEntry
import io.github.aedev.flow.ui.components.settings.SettingsGroupScope
import io.github.aedev.flow.ui.components.settings.SettingsPage
import io.github.aedev.flow.ui.components.settings.nav
import io.github.aedev.flow.ui.components.settings.switch
import io.github.aedev.flow.ui.components.shared.FlowChoice
import io.github.aedev.flow.ui.components.shared.FlowChoiceDialog
import io.github.aedev.flow.ui.screens.settings.index.CustomFeaturesIndex
import kotlinx.coroutines.launch

private val FieldPadding = 12.dp

/** The BYOK NVIDIA settings: the API key, the model definitions use, and live transcription. */
@Composable
internal fun CustomFeaturesScreen(
    onBack: (() -> Unit)?,
    highlight: String?,
    viewModel: CustomFeaturesViewModel = hiltViewModel(),
) {
    val keyDraft by viewModel.keyDraft.collectAsStateWithLifecycle()
    val savedKey by viewModel.savedKey.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val isRefreshing by viewModel.isRefreshing.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val transcriptionEnabled by viewModel.transcriptionEnabled.collectAsStateWithLifecycle()
    var pickingModel by rememberSaveable { mutableStateOf(false) }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val savedMessage = stringResource(R.string.custom_features_saved)
    val modelsNoneMessage = stringResource(R.string.custom_features_models_none)
    val refreshingLabel = stringResource(R.string.custom_features_refreshing)
    val passwordToggle = stringResource(if (passwordVisible) R.string.settings_hide_password else R.string.settings_show_password)

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(context.getString(it)) }
    }

    SettingsPage(
        title = stringResource(R.string.settings_custom_features_title),
        onBack = onBack,
        highlight = highlight,
        snackbarHostState = snackbarHostState,
        actions = {
            TextButton(
                enabled = keyDraft != null && keyDraft != savedKey,
                onClick = {
                    if (viewModel.save()) scope.launch { snackbarHostState.showSnackbar(savedMessage) }
                },
            ) { Text(stringResource(R.string.save)) }
        },
    ) {
        group(key = "customfeatures.ai", header = R.string.custom_features_ai_title) {
            apiKeyField(
                CustomFeaturesIndex.apiKey,
                keyDraft.orEmpty(),
                viewModel::setKey,
                passwordVisible,
                { passwordVisible = !passwordVisible },
                passwordToggle,
            )
            nav(
                CustomFeaturesIndex.model,
                onClick = {
                    if (models.isEmpty()) {
                        scope.launch { snackbarHostState.showSnackbar(modelsNoneMessage) }
                    } else {
                        pickingModel = true
                    }
                },
                value = selectedModel.takeIf { it.isNotBlank() },
                showChevron = false,
            )
            nav(
                CustomFeaturesIndex.refresh,
                onClick = { viewModel.refreshModels() },
                value = if (isRefreshing) refreshingLabel else null,
                showChevron = false,
            )
        }
        group(key = "customfeatures.player", header = R.string.custom_features_player_title) {
            switch(
                CustomFeaturesIndex.transcription,
                transcriptionEnabled,
                viewModel::setTranscriptionEnabled,
                icon = Icons.Outlined.Subtitles,
            )
        }
    }

    if (pickingModel) {
        ModelPickerDialog(
            models = models,
            selected = selectedModel,
            onSelect = viewModel::selectModel,
            onDismiss = { pickingModel = false },
        )
    }
}

/** The key row, typed like a password and revealed on demand, as on the proxy sign-in page. */
private fun SettingsGroupScope.apiKeyField(
    entry: SettingEntry,
    value: String,
    onValueChange: (String) -> Unit,
    passwordVisible: Boolean,
    onToggleVisibility: () -> Unit,
    toggleLabel: String,
) {
    row(entry.key) { shape ->
        Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = Modifier.fillMaxWidth().padding(FieldPadding),
                label = { Text(stringResource(entry.title)) },
                leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = onToggleVisibility) {
                        Icon(
                            if (passwordVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                            contentDescription = toggleLabel,
                        )
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            )
        }
    }
}

/** Picks the model definitions are answered by, from the list the last refresh brought back. */
@Composable
private fun ModelPickerDialog(
    models: List<NvidiaModel>,
    selected: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    FlowChoiceDialog(
        title = stringResource(R.string.custom_features_model_title),
        options = models.map { FlowChoice(it.id, it.id, it.ownedBy) },
        selected = selected,
        onSelect = onSelect,
        onDismiss = onDismiss,
    )
}
