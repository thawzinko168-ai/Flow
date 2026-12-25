package io.github.aedev.flow.data.customfeatures

/**
 * A single tapped word plus the sentence it was tapped from — the unit the dictionary looks up.
 *
 * Pinned contract: the caption and drawer UI produce taps, the ViewModel consumes them. The
 * [sentence] is the whole cue text the word came from, so the model has its context and the popup
 * can render every word of it as clickable.
 */
data class WordTap(
    val word: String,
    val sentence: String,
)
