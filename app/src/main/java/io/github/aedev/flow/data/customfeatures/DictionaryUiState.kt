package io.github.aedev.flow.data.customfeatures

/**
 * Everything the dictionary popup renders at once.
 *
 * Pinned contract: the ViewModel produces it, the popup composable renders it. [currentSentence]
 * is the sentence the current word was tapped from (rendered with clickable words); [canGoBack]
 * turns the close icon into a back-to-previous-word action once the reader has chained into a
 * word inside the sentence.
 */
data class DictionaryUiState(
    val visible: Boolean = false,
    val isLoading: Boolean = false,
    val current: WordDefinition? = null,
    val currentSentence: String = "",
    val error: String? = null,
    val canGoBack: Boolean = false,
)
