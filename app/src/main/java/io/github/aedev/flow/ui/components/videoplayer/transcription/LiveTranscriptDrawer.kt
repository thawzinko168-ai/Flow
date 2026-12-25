package io.github.aedev.flow.ui.components.videoplayer.transcription

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.aedev.flow.R
import io.github.aedev.flow.data.customfeatures.WordTap
import io.github.aedev.flow.data.transcript.TranscriptCue
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionEngine
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionError
import io.github.aedev.flow.utils.formatDurationMillis

/**
 * Our own expandable transcript drawer for the live captions: a slim handle strip sits at the
 * bottom of the player while the video plays, and tapping or dragging it up opens a list of every
 * cue that follows the playback until the reader scrolls away.
 *
 * Each row is a timestamp badge and the cue text with every word tappable; the line being spoken
 * is highlighted at full-strength ink. A small sync pill appears when the reader has scrolled away
 * and brings the list back to the line being spoken on demand.
 */
@Composable
fun LiveTranscriptDrawer(
    state: LiveTranscriptionEngine.State,
    onWordTapped: (WordTap) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.enabled) return

    var expanded by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    var following by remember { mutableStateOf(true) }
    var programmaticScroll by remember { mutableStateOf(false) }

    val height by animateFloatAsState(
        targetValue = if (expanded) ExpandedHeight.value else CollapsedHeight.value,
        label = "drawerHeight",
        animationSpec = tween(durationMillis = 300),
    )

    // While Following, the list chases the line being spoken; the flag keeps our own animated
    // scrolls from being mistaken for the reader taking over.
    LaunchedEffect(state.activeIndex, following) {
        if (following && state.activeIndex >= 0) {
            programmaticScroll = true
            listState.animateScrollToItem(state.activeIndex)
            programmaticScroll = false
        }
    }

    // Any scroll that is not ours pauses the following; the sync pill resumes it.
    LaunchedEffect(listState, state.activeIndex) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .collect { visibleIndex ->
                if (following && !programmaticScroll && state.activeIndex >= 0 && visibleIndex != state.activeIndex) {
                    following = false
                }
            }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .height(height.dp)
                    .clip(DrawerShape),
            shape = DrawerShape,
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                HandleStrip(
                    expanded = expanded,
                    activeLine = state.activeCue?.text?.takeIf { it.isNotBlank() } ?: stringResource(R.string.transcript),
                    onToggle = { expanded = !expanded },
                    onDrag = { dragUp ->
                        expanded = dragUp
                    },
                )
                if (expanded) {
                    HeaderRow(onCollapse = { expanded = false })
                    if (!following) {
                        SyncPill(onResume = { following = true })
                    }
                    DrawerBody(
                        state = state,
                        listState = listState,
                        onWordTapped = onWordTapped,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/**
 * The grab handle: a small bar over the line being spoken. Tap toggles the drawer; a drag past the
 * handle's slop expands it on an upward pull and collapses it on a downward one.
 */
@Composable
private fun HandleStrip(
    expanded: Boolean,
    activeLine: String,
    onToggle: () -> Unit,
    onDrag: (dragUp: Boolean) -> Unit,
) {
    val gestures =
        Modifier
            .clickable(onClick = onToggle)
            .pointerInput(expanded) {
                detectDragGestures { change, dragAmount ->
                    onDrag(dragAmount.y < 0f)
                    change.consume()
                }
            }
    Column(
        modifier = Modifier.fillMaxWidth().then(gestures),
    ) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier =
                    Modifier
                        .size(width = 32.dp, height = 4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)),
            )
        }
        if (!expanded) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowUp,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = activeLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/** The expanded header: the drawer's title and a button that folds it back to the handle. */
@Composable
private fun HeaderRow(onCollapse: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.transcript),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        IconButton(onClick = onCollapse) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.dictionary_close),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The pill that brings the list back to the line being spoken after the reader scrolled away. */
@Composable
private fun SyncPill(onResume: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
    ) {
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(MaterialTheme.colorScheme.secondaryContainer)
                    .clickable(onClick = onResume)
                    .padding(horizontal = 14.dp, vertical = 6.dp),
        ) {
            Text(
                text = stringResource(R.string.transcript_resync),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
    }
}

/** The expanded body: the error or empty message, or the list of every cue. */
@Composable
private fun DrawerBody(
    state: LiveTranscriptionEngine.State,
    listState: LazyListState,
    onWordTapped: (WordTap) -> Unit,
    modifier: Modifier = Modifier,
) {
    val message =
        when (state.error) {
            LiveTranscriptionError.NoCaptions -> stringResource(R.string.transcription_no_captions)
            LiveTranscriptionError.LoadFailed -> stringResource(R.string.transcription_load_failed)
            null -> if (state.cues.isEmpty()) stringResource(R.string.transcription_no_captions) else null
        }
    if (message != null) {
        Box(
            modifier =
                modifier
                    .fillMaxSize()
                    .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        itemsIndexed(items = state.cues, key = { index, _ -> index }) { index, cue ->
            TranscriptCueRow(
                cue = cue,
                isActive = index == state.activeIndex,
                onWordTapped = onWordTapped,
            )
        }
    }
}

/** One spoken line: a timestamp badge and the cue text, the active line in full-strength ink. */
@Composable
private fun TranscriptCueRow(
    cue: TranscriptCue,
    isActive: Boolean,
    onWordTapped: (WordTap) -> Unit,
) {
    val label = remember(cue.startMs) { formatDurationMillis(cue.startMs) }
    val words = remember(cue.text) { cue.text.split(" ") }
    val annotation = remember(words) { wordAnnotation(words) }
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    ).padding(horizontal = 8.dp, vertical = 3.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color =
                    if (isActive) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        ClickableText(
            text = annotation,
            onClick = { offset ->
                tappedWord(annotation, words, offset)?.let { word ->
                    onWordTapped(WordTap(word = word, sentence = cue.text))
                }
            },
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
                    color =
                        if (isActive) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                ),
            modifier = Modifier.weight(1f),
        )
    }
}

/**
 * One word of [words] with a `WORD` annotation carrying its index, so a tap can resolve back to
 * the word; joining the words with spaces reproduces the original text exactly.
 */
private fun wordAnnotation(words: List<String>): AnnotatedString =
    buildAnnotatedString {
        words.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            pushStringAnnotation(WORD_ANNOTATION_TAG, index.toString())
            append(word)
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

private const val WORD_ANNOTATION_TAG = "WORD"

private val DrawerShape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)

private val CollapsedHeight = 52.dp

private val ExpandedHeight = 280.dp
