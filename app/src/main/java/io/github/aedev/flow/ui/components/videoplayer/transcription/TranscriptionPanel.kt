package io.github.aedev.flow.ui.components.videoplayer.transcription

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import io.github.aedev.flow.R
import io.github.aedev.flow.data.transcript.TranscriptCue
import io.github.aedev.flow.data.transcript.live.FollowController
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionEngine
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionError
import io.github.aedev.flow.utils.formatDurationMillis

private val RowHorizontalPadding = 16.dp
private val RowVerticalPadding = 12.dp
private val TimestampShape = RoundedCornerShape(50)
private val TimestampHorizontalPadding = 8.dp
private val TimestampVerticalPadding = 3.dp

/** Space between a timestamp badge and the line it stamps. */
private val BadgeGap = 10.dp

/**
 * The live transcription sheet: every cue of the running video as a timestamp badge and text, the
 * line being spoken highlighted, and the list following the playback on its own until the reader
 * scrolls away.
 */
@Composable
fun TranscriptionPanel(
    state: LiveTranscriptionEngine.State,
    follow: FollowController,
    modifier: Modifier = Modifier,
) {
    if (!state.enabled) return

    val message =
        when (state.error) {
            LiveTranscriptionError.NoCaptions -> stringResource(R.string.transcription_no_captions)
            LiveTranscriptionError.LoadFailed -> stringResource(R.string.transcription_load_failed)
            null -> null
        }
    if (message != null) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }

    val listState = rememberLazyListState()
    val followState by follow.followState.collectAsState()

    // While Following, the list chases the line being spoken; once the reader scrolls away the
    // controller pauses it, and the next position update decides when to resume.
    LaunchedEffect(followState, state.activeIndex) {
        if (followState is FollowController.FollowState.Following && state.activeIndex >= 0) {
            listState.animateScrollToItem(state.activeIndex)
        }
    }

    // Every scroll, whoever caused it, is reported so the controller can pause or resume.
    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }.collect {
            follow.onUserScrolledToList(it)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
    ) {
        itemsIndexed(items = state.cues, key = { index, _ -> index }) { index, cue ->
            TranscriptionRow(cue = cue, isActive = index == state.activeIndex)
        }
    }
}

/**
 * One spoken line: a timestamp badge and the cue text, the active line in full-strength ink.
 */
@Composable
private fun TranscriptionRow(
    cue: TranscriptCue,
    isActive: Boolean,
) {
    val label = remember(cue.startMs) { formatDurationMillis(cue.startMs) }
    val badgeStyle = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium)
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = RowHorizontalPadding, vertical = RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier =
                Modifier
                    .clip(TimestampShape)
                    .background(
                        if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                    )
                    .padding(horizontal = TimestampHorizontalPadding, vertical = TimestampVerticalPadding),
        ) {
            Text(
                text = label,
                style = badgeStyle,
                color = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Spacer(modifier = Modifier.width(BadgeGap))
        Text(
            text = cue.text,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal,
            color = if (isActive) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}