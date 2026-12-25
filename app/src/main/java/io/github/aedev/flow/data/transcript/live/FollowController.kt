package io.github.aedev.flow.data.transcript.live

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Follow mode for the transcription list.
 *
 * The list follows the active cue until the user scrolls the list away from it; it stays put until
 * the user scrolls back within [RESUME_THRESHOLD_INDEX] cues of the active one.
 */
@Singleton
class FollowController
    @Inject
    constructor() {
        sealed interface FollowState {
            data object Following : FollowState

            data class Paused(
                val listTopIndex: Int,
            ) : FollowState
        }

        private val _followState = MutableStateFlow<FollowState>(FollowState.Following)

        /** Current follow mode; starts [FollowState.Following]. */
        val followState: StateFlow<FollowState> = _followState.asStateFlow()

        private var lastActiveIndex = -1

        fun onActiveCue(index: Int) {
            lastActiveIndex = index
        }

        fun onUserScrolledToList(topIndex: Int) {
            when (_followState.value) {
                is FollowState.Following -> {
                    if (lastActiveIndex >= 0 && Math.abs(topIndex - lastActiveIndex) > RESUME_THRESHOLD_INDEX) {
                        _followState.value = FollowState.Paused(topIndex)
                    }
                }

                is FollowState.Paused -> {
                    if (lastActiveIndex >= 0 && Math.abs(topIndex - lastActiveIndex) <= RESUME_THRESHOLD_INDEX) {
                        _followState.value = FollowState.Following
                    } else {
                        _followState.value = FollowState.Paused(topIndex)
                    }
                }
            }
        }

        fun onVideoChanged() {
            lastActiveIndex = -1
            _followState.value = FollowState.Following
        }

        private companion object {
            const val RESUME_THRESHOLD_INDEX = 2
        }
    }
