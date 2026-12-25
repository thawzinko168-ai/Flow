package io.github.aedev.flow.ui.components.videoplayer.transcription

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import io.github.aedev.flow.R
import io.github.aedev.flow.data.customfeatures.DictionaryUiState
import io.github.aedev.flow.data.customfeatures.WordDefinition
import io.github.aedev.flow.data.customfeatures.WordTap

/**
 * The AI dictionary card: the tapped word, how often it shows up, what part of speech it takes and
 * what it and the whole sentence mean in context, with every word of the sentence tappable for the
 * next lookup.
 *
 * A floating, draggable surface that sits above the player — drag it anywhere on screen, chain
 * into a word of the sentence with the back icon to step back through the lookups, and dismiss it
 * with the close icon.
 */
@Composable
fun WordDefinitionPopup(
    state: DictionaryUiState,
    onWordTapped: (WordTap) -> Unit,
    onGoBack: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.visible) return
    val current = state.current
    if (current == null && !state.isLoading && state.error == null) return

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        var offset by remember { mutableStateOf(Offset.Zero) }
        // maxWidth/maxHeight belong to BoxWithConstraintsScope; the offset lambda below has a
        // Density receiver, so capture the bounds as locals the lambda can close over.
        val leashWidth = maxWidth.value
        val leashHeight = maxHeight.value
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier =
                    Modifier
                        .offset {
                            // Loose leash: the card's centre stays over the player, so it can never
                            // be dragged out of reach of its own buttons.
                            IntOffset(
                                offset.x.coerceIn(-leashWidth / 2f, leashWidth / 2f).toInt(),
                                offset.y.coerceIn(-leashHeight / 2f, leashHeight / 2f).toInt(),
                            )
                        }.pointerInput(Unit) {
                            detectDragGestures { change, dragAmount ->
                                offset += dragAmount
                                change.consume()
                            }
                        }.widthIn(max = CardMaxWidth),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 3.dp,
                shadowElevation = 8.dp,
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    TitleRow(
                        state = state,
                        onGoBack = onGoBack,
                        onDismiss = onDismiss,
                    )
                    when {
                        state.error != null -> {
                            ErrorMessage(state.error)
                        }

                        current == null && state.isLoading -> {
                            LoadingRow()
                        }

                        current != null -> {
                            DefinitionBody(
                                definition = current,
                                sentence = state.currentSentence,
                                onWordTapped = onWordTapped,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The word as the card's title, with the chaining loader and the back-or-close action beside it. */
@Composable
private fun TitleRow(
    state: DictionaryUiState,
    onGoBack: () -> Unit,
    onDismiss: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val current = state.current
        if (current != null) {
            Text(
                text = current.word,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }
        if (state.isLoading && current != null) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        IconButton(
            onClick = if (state.canGoBack) onGoBack else onDismiss,
        ) {
            Icon(
                imageVector = if (state.canGoBack) Icons.Rounded.ArrowBack else Icons.Rounded.Close,
                contentDescription =
                    stringResource(
                        if (state.canGoBack) R.string.dictionary_back else R.string.dictionary_close,
                    ),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The lookup failed; the message is already localized by the ViewModel. */
@Composable
private fun ErrorMessage(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 12.dp),
    )
}

/** The first lookup is running: a small spinner and the loading line. */
@Composable
private fun LoadingRow() {
    Row(
        modifier = Modifier.padding(top = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(18.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = stringResource(R.string.dictionary_loading),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The labelled sections of one definition, ending with the tappable sentence. */
@Composable
private fun DefinitionBody(
    definition: WordDefinition,
    sentence: String,
    onWordTapped: (WordTap) -> Unit,
) {
    Column(
        modifier = Modifier.padding(top = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        DefinitionSection(R.string.dictionary_frequency, definition.frequency)
        DefinitionSection(R.string.dictionary_part_of_speech, definition.partOfSpeech)
        DefinitionSection(R.string.dictionary_word_meaning, definition.wordMeaning)
        DefinitionSection(R.string.dictionary_sentence_meaning, definition.sentenceMeaning)
        SentenceSection(
            sentence = sentence,
            highlightWord = definition.word,
            onWordTapped = onWordTapped,
        )
    }
}

/** One labelled field of the definition. */
@Composable
private fun DefinitionSection(
    label: Int,
    value: String,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(label),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** The sentence the word was tapped from, every word tappable, the defined word highlighted. */
@Composable
private fun SentenceSection(
    sentence: String,
    highlightWord: String,
    onWordTapped: (WordTap) -> Unit,
) {
    val words = remember(sentence) { sentence.split(" ") }
    val highlightColor = MaterialTheme.colorScheme.primary
    val annotation =
        remember(words, highlightWord, highlightColor) {
            sentenceAnnotation(words, highlightWord, highlightColor)
        }
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = stringResource(R.string.dictionary_sentence),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        ClickableText(
            text = annotation,
            onClick = { offset ->
                tappedWord(annotation, words, offset)?.let { word ->
                    onWordTapped(WordTap(word = word, sentence = sentence))
                }
            },
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
        )
    }
}

/**
 * The sentence as one word per `WORD`-annotated span, so a tap resolves back to the word; the word
 * being defined is picked out in the primary colour and bold.
 */
private fun sentenceAnnotation(
    words: List<String>,
    highlightWord: String,
    highlightColor: Color,
): AnnotatedString =
    buildAnnotatedString {
        val highlighted = highlightWord.trimmedWord().lowercase()
        words.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            pushStringAnnotation(WORD_ANNOTATION_TAG, index.toString())
            if (highlighted.isNotEmpty() && word.trimmedWord().lowercase() == highlighted) {
                pushStyle(SpanStyle(color = highlightColor, fontWeight = FontWeight.Bold))
                append(word)
                pop()
            } else {
                append(word)
            }
            pop()
        }
    }

/** The word the tap at [offset] landed on, or null when it landed between words. */
private fun tappedWord(
    annotation: AnnotatedString,
    words: List<String>,
    offset: Int,
): String? {
    val index =
        annotation
            .getStringAnnotations(WORD_ANNOTATION_TAG, offset, offset)
            .firstOrNull()
            ?.item
            ?.toIntOrNull()
            ?: return null
    val word = words.getOrNull(index) ?: return null
    return word.ifBlank { null }
}

/** The word without the punctuation glued to it, for comparing against the defined word. */
private fun String.trimmedWord(): String = trim(*PunctuationChars)

private const val WORD_ANNOTATION_TAG = "WORD"

private val CardMaxWidth = 360.dp

private val PunctuationChars = charArrayOf(',', '.', '!', '?', ':', ';', '"', '\'', '(', ')', '[', ']', '…')
