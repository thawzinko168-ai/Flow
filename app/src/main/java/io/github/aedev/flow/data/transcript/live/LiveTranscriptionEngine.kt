package io.github.aedev.flow.data.transcript.live

import io.github.aedev.flow.data.transcript.TranscriptCue
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** Caption-track loading failure for live transcription. */
enum class LiveTranscriptionError {
    NoCaptions,
    LoadFailed,
}

/**
 * Live transcription state machine.
 *
 * Resumes live transcription for the loaded cues and keeps the active cue in sync with playback;
 * cues and errors from a stale video are dropped instead of applied.
 */
@Singleton
class LiveTranscriptionEngine
    @Inject
    constructor(
        private val follow: FollowController,
    ) {
        data class State(
            val videoId: String? = null,
            val cues: List<TranscriptCue> = emptyList(),
            val activeCue: TranscriptCue? = null,
            val activeIndex: Int = -1,
            val enabled: Boolean = false,
            val error: LiveTranscriptionError? = null,
        )

        private val _state = MutableStateFlow(State())

        val state: StateFlow<State> = _state.asStateFlow()

        val followState: StateFlow<FollowController.FollowState> = follow.followState

        private var cueIndex: TranscriptCueIndex? = null

        fun onVideoChanged(videoId: String) {
            cueIndex = null
            _state.value =
                State(
                    videoId = videoId,
                    enabled = _state.value.enabled,
                )
            follow.onVideoChanged()
        }

        fun onCuesLoaded(
            videoId: String,
            cues: List<TranscriptCue>,
        ) {
            val current = _state.value
            if (current.videoId != videoId) return
            if (cues.isEmpty()) {
                cueIndex = null
                _state.value =
                    current.copy(
                        cues = emptyList(),
                        activeCue = null,
                        activeIndex = -1,
                        error = LiveTranscriptionError.NoCaptions,
                    )
                return
            }
            val sorted = cues.sortedBy { it.startMs }
            cueIndex = TranscriptCueIndex(sorted)
            _state.value =
                current.copy(
                    cues = sorted,
                    activeCue = null,
                    activeIndex = -1,
                    error = null,
                )
        }

        fun onError(
            videoId: String,
            error: LiveTranscriptionError,
        ) {
            val current = _state.value
            if (current.videoId != videoId) return
            _state.value = current.copy(error = error)
        }

        fun onPosition(positionMs: Long) {
            val current = _state.value
            if (!current.enabled || current.cues.isEmpty()) return
            val index = cueIndex?.indexAt(positionMs) ?: return
            if (index == current.activeIndex) return
            _state.value =
                current.copy(
                    activeIndex = index,
                    activeCue = if (index >= 0) current.cues[index] else null,
                )
            follow.onActiveCue(index)
        }

        fun setEnabled(enabled: Boolean) {
            val current = _state.value
            _state.value =
                if (enabled) {
                    current.copy(enabled = true)
                } else {
                    current.copy(
                        enabled = false,
                        activeCue = null,
                        activeIndex = -1,
                    )
                }
        }

        fun reset() {
            cueIndex = null
            _state.value = State()
            follow.onVideoChanged()
        }
    }
