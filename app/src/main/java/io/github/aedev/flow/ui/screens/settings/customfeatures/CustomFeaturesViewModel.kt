package io.github.aedev.flow.ui.screens.settings.customfeatures

import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.aedev.flow.R
import io.github.aedev.flow.data.customfeatures.CustomFeaturesStore
import io.github.aedev.flow.data.customfeatures.DEFAULT_SELECTED_MODEL
import io.github.aedev.flow.data.customfeatures.NvidiaApi
import io.github.aedev.flow.data.customfeatures.NvidiaModel
import io.github.aedev.flow.ui.screens.settings.SettingsViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Holds the BYOK NVIDIA key as a draft until it is saved, so a half-pasted key never reaches the
 * API. The model list is only ever refreshed with the saved key; the model and transcription picks
 * write straight through to the store.
 */
@HiltViewModel
class CustomFeaturesViewModel
    @Inject
    constructor(
        private val store: CustomFeaturesStore,
        private val api: NvidiaApi,
    ) : SettingsViewModel() {
        private val _keyDraft = MutableStateFlow<String?>(null)
        private val _savedKey = MutableStateFlow("")
        private val _models = MutableStateFlow<List<NvidiaModel>>(emptyList())
        private val _isRefreshing = MutableStateFlow(false)
        private val _messages = MutableSharedFlow<Int>(extraBufferCapacity = MESSAGES_BUFFER)

        val keyDraft: StateFlow<String?> = _keyDraft.asStateFlow()
        val savedKey: StateFlow<String> = _savedKey.asStateFlow()
        val models: StateFlow<List<NvidiaModel>> = _models.asStateFlow()
        val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()
        val selectedModel: StateFlow<String> = store.selectedModel.asState(DEFAULT_SELECTED_MODEL)
        val transcriptionEnabled: StateFlow<Boolean> = store.transcriptionEnabled.asState(false)
        val messages: SharedFlow<Int> = _messages.asSharedFlow()

        init {
            viewModelScope.launch {
                val key = store.apiKey.first()
                _savedKey.value = key
                _keyDraft.value = key
            }
        }

        fun setKey(value: String) {
            _keyDraft.value = value
        }

        /** Saves the typed key; reports whether there was a draft to save. */
        fun save(): Boolean {
            val draft = _keyDraft.value ?: return false
            _savedKey.value = draft
            _keyDraft.value = draft
            write { store.setApiKey(draft) }
            return true
        }

        fun refreshModels() {
            if (_isRefreshing.value) return
            val key = savedKey.value
            if (key.isBlank()) {
                _messages.tryEmit(R.string.custom_features_key_missing)
                return
            }
            _isRefreshing.value = true
            viewModelScope.launch {
                try {
                    val result = api.listModels(key)
                    _models.value = result
                    if (result.isEmpty()) _messages.tryEmit(R.string.custom_features_models_none)
                } finally {
                    _isRefreshing.value = false
                }
            }
        }

        fun selectModel(model: String) {
            write { store.setSelectedModel(model) }
        }

        fun setTranscriptionEnabled(enabled: Boolean) {
            write { store.setTranscriptionEnabled(enabled) }
        }

        private companion object {
            const val MESSAGES_BUFFER = 4
        }
    }
