package io.github.aedev.flow.data.customfeatures

/**
 * One structured dictionary entry for a tapped word, exactly as the model returns it.
 *
 * Pinned contract: the dictionary ViewModel produces it, the popup composable renders it. Both
 * sides code against this exact shape — do not add, remove or rename fields without the manager
 * re-pinning every consumer.
 */
data class WordDefinition(
    val word: String,
    val frequency: String,
    val partOfSpeech: String,
    val wordMeaning: String,
    val sentenceMeaning: String,
)
