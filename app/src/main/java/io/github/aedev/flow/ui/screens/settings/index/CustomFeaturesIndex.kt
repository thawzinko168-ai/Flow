package io.github.aedev.flow.ui.screens.settings.index

import io.github.aedev.flow.R
import io.github.aedev.flow.ui.components.settings.SettingEntry
import io.github.aedev.flow.ui.components.settings.SettingsDestination

internal object CustomFeaturesIndex {
    private val page = SettingsDestination.CUSTOM_FEATURES

    private fun entry(
        key: String,
        title: Int,
        section: Int,
        summary: Int? = null,
        keywords: Int? = null,
    ) = SettingEntry(
        key = "customfeatures.$key",
        title = title,
        summary = summary,
        section = section,
        keywords = keywords,
        destination = page,
    )

    val apiKey =
        entry(
            "api_key",
            R.string.custom_features_api_key_title,
            R.string.custom_features_ai_title,
            R.string.custom_features_api_key_summary,
        )
    val model = entry("model", R.string.custom_features_model_title, R.string.custom_features_ai_title)
    val refresh = entry("refresh", R.string.custom_features_refresh_models, R.string.custom_features_ai_title)
    val transcription =
        entry(
            "transcription",
            R.string.custom_features_transcription_title,
            R.string.custom_features_player_title,
            R.string.custom_features_transcription_summary,
        )

    val all = listOf(apiKey, model, refresh, transcription)
}
