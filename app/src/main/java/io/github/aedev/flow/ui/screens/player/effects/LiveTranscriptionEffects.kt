package io.github.aedev.flow.ui.screens.player.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.os.ConfigurationCompat
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionEngine
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionError
import io.github.aedev.flow.player.EnhancedPlayerState
import io.github.aedev.flow.ui.screens.player.VideoPlayerViewModel
import io.github.aedev.flow.ui.screens.player.state.PlayerScreenState
import io.github.aedev.flow.ui.screens.player.state.VideoPlayerPreferencesState
import io.github.aedev.flow.ui.screens.player.state.transcriptTrackUrl
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val LIVE_POSITION_POLL_MS = 500L

/**
 * Drives the live transcription while the player screen is composed: every video change (or caption
 * track change) reloads the cues, the playback position advances the active cue, and the Custom
 * Features toggle gates what is shown. Loading suspends inside the repository, so this effect's
 * cancellation on key change is the staleness guard — a superseded load never lands.
 *
 * The track URL comes from the same [transcriptTrackUrl] helper the transcript sheet uses, so the
 * live caption respects the manual track pick and the remembered language exactly like the sheet.
 */
@Composable
internal fun LiveTranscriptionEffect(
    videoId: String,
    playerState: EnhancedPlayerState,
    screenState: PlayerScreenState,
    prefs: VideoPlayerPreferencesState,
    engine: LiveTranscriptionEngine,
    viewModel: VideoPlayerViewModel,
    enabled: Boolean,
) {
    val appLanguage = ConfigurationCompat.getLocales(LocalConfiguration.current)[0]?.toLanguageTag()
    val trackUrl = transcriptTrackUrl(playerState, screenState, prefs, appLanguage)

    LaunchedEffect(videoId, trackUrl) {
        engine.onVideoChanged(videoId)
        val url = trackUrl
        if (url.isNullOrBlank()) {
            engine.onError(videoId, LiveTranscriptionError.NoCaptions)
            return@LaunchedEffect
        }
        try {
            engine.onCuesLoaded(videoId, viewModel.liveTranscriptionCues(url))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            engine.onError(videoId, LiveTranscriptionError.LoadFailed)
        }
    }

    LaunchedEffect(enabled) { engine.setEnabled(enabled) }

    // Polling the screen state mirrors PositionTrackingEffect's own idiom: the position lives on a
    // plain state object, and the engine drops unchanged indexes, so a half-second tick is cheap.
    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        while (true) {
            engine.onPosition(screenState.currentPosition)
            delay(LIVE_POSITION_POLL_MS)
        }
    }
}
