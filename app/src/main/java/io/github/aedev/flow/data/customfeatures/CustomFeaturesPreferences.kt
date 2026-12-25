package io.github.aedev.flow.data.customfeatures

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.aedev.flow.data.local.safePreferencesDataStore
import io.github.aedev.flow.data.profile.StoreScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** PROFILE_PRIVATE: the key is a secret and must never be cloud-backed-up. */
internal val Context.customFeaturesDataStore: DataStore<Preferences> by safePreferencesDataStore(
    name = "custom_features",
    scope = StoreScope.PROFILE_PRIVATE,
)

/**
 * BYOK state for Custom Features: the user-supplied NVIDIA key, the selected model and whether
 * live transcription is on. Never mirrored to cloud backup.
 */
@Singleton
class CustomFeaturesStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        val apiKey: Flow<String> =
            context.customFeaturesDataStore.data
                .map { preferences -> preferences[Keys.API_KEY] ?: "" }
                .distinctUntilChanged()
                .flowOn(Dispatchers.IO)

        val selectedModel: Flow<String> =
            context.customFeaturesDataStore.data
                .map { preferences -> preferences[Keys.SELECTED_MODEL] ?: DEFAULT_SELECTED_MODEL }
                .distinctUntilChanged()
                .flowOn(Dispatchers.IO)

        val transcriptionEnabled: Flow<Boolean> =
            context.customFeaturesDataStore.data
                .map { preferences -> preferences[Keys.TRANSCRIPTION_ENABLED] ?: false }
                .distinctUntilChanged()
                .flowOn(Dispatchers.IO)

        suspend fun setApiKey(key: String) {
            context.customFeaturesDataStore.edit { preferences ->
                preferences[Keys.API_KEY] = key
            }
        }

        suspend fun setSelectedModel(model: String) {
            context.customFeaturesDataStore.edit { preferences ->
                preferences[Keys.SELECTED_MODEL] = model
            }
        }

        suspend fun setTranscriptionEnabled(enabled: Boolean) {
            context.customFeaturesDataStore.edit { preferences ->
                preferences[Keys.TRANSCRIPTION_ENABLED] = enabled
            }
        }

        private object Keys {
            val API_KEY = stringPreferencesKey("api_key")
            val SELECTED_MODEL = stringPreferencesKey("selected_model")
            val TRANSCRIPTION_ENABLED = booleanPreferencesKey("transcription_enabled")
        }
    }

/** Verified working default (see pack §2.2); the user can override it. */
const val DEFAULT_SELECTED_MODEL = "nvidia/nemotron-3.5-lightning-30b-a3b"
