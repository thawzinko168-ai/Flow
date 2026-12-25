package io.github.aedev.flow.ui.components.videoplayer.transcription

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionEngine

/**
 * The live transcription cue floating over the video, in the house caption aesthetic: white text
 * over a bottom scrim, at most two lines, and nothing drawn when nothing is being spoken.
 *
 * Presentational only — no engine calls, no taps. Phase 3 hook: word taps are added here, mapping
 * a tapped word to its timestamp for seeking.
 */
@Composable
fun LiveTranscriptionOverlay(
    state: LiveTranscriptionEngine.State,
    modifier: Modifier = Modifier,
) {
    val cue = state.activeCue
    if (!state.enabled || cue == null || cue.text.isBlank()) return

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // A gradient strip, transparent above and house caption black below, so the text stays
        // readable over any frame.
        Box(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, ScrimColor),
                        ),
                    ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = cue.text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .padding(
                            start = SideInset,
                            end = SideInset,
                            top = ScrimTopPadding,
                            bottom = BottomPadding,
                        )
                        .shadow(elevation = TextShadow),
            )
        }
    }
}

private val SideInset = 16.dp
private val ScrimTopPadding = 20.dp
private val BottomPadding = 48.dp
private val ScrimColor = Color.Black.copy(alpha = 0.6f)
private val TextShadow = 3.dp