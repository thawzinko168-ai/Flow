package io.github.aedev.flow.data.transcript.live

import com.google.common.truth.Truth.assertThat
import io.github.aedev.flow.data.transcript.TranscriptCue
import org.junit.Test

class LiveTranscriptionEngineTest {
    private val cues =
        listOf(
            TranscriptCue(1_000L, "First"),
            TranscriptCue(2_000L, "Second"),
            TranscriptCue(3_500L, "Third"),
        )

    private fun engine(follow: FollowController = FollowController()): LiveTranscriptionEngine =
        LiveTranscriptionEngine(follow)

    @Test
    fun `onVideoChanged sets videoId and clears state`() {
        val engine = engine()

        engine.onVideoChanged("v1")

        assertThat(engine.state.value.videoId).isEqualTo("v1")
        assertThat(engine.state.value.cues).isEmpty()
        assertThat(engine.state.value.activeCue).isNull()
        assertThat(engine.state.value.activeIndex).isEqualTo(-1)
        assertThat(engine.state.value.error).isNull()
    }

    @Test
    fun `onCuesLoaded builds the index for the current video`() {
        val engine = engine()
        engine.onVideoChanged("v1")

        engine.onCuesLoaded("v1", cues)

        assertThat(engine.state.value.cues).isEqualTo(cues)
        assertThat(engine.state.value.error).isNull()
    }

    @Test
    fun `onCuesLoaded with empty cues reports NoCaptions`() {
        val engine = engine()
        engine.onVideoChanged("v1")

        engine.onCuesLoaded("v1", emptyList())

        assertThat(engine.state.value.cues).isEmpty()
        assertThat(engine.state.value.error).isEqualTo(LiveTranscriptionError.NoCaptions)
        assertThat(engine.state.value.activeIndex).isEqualTo(-1)
    }

    @Test
    fun `stale onCuesLoaded is dropped`() {
        val engine = engine()
        engine.onVideoChanged("v1")

        engine.onCuesLoaded("v2", cues)

        assertThat(engine.state.value.cues).isEmpty()
        assertThat(engine.state.value.error).isNull()
    }

    @Test
    fun `stale onError is dropped`() {
        val engine = engine()
        engine.onVideoChanged("v1")

        engine.onError("v2", LiveTranscriptionError.LoadFailed)

        assertThat(engine.state.value.error).isNull()

        engine.onError("v1", LiveTranscriptionError.LoadFailed)

        assertThat(engine.state.value.error).isEqualTo(LiveTranscriptionError.LoadFailed)
    }

    @Test
    fun `onPosition updates the active cue and index`() {
        val engine = engine()
        engine.onVideoChanged("v1")
        engine.onCuesLoaded("v1", cues)
        engine.setEnabled(true)

        engine.onPosition(1_500L)

        assertThat(engine.state.value.activeIndex).isEqualTo(0)
        assertThat(engine.state.value.activeCue).isEqualTo(TranscriptCue(1_000L, "First"))

        engine.onPosition(2_100L)

        assertThat(engine.state.value.activeIndex).isEqualTo(1)
        assertThat(engine.state.value.activeCue).isEqualTo(TranscriptCue(2_000L, "Second"))
    }

    @Test
    fun `onPosition before the first cue clears the active cue`() {
        val engine = engine()
        engine.onVideoChanged("v1")
        engine.onCuesLoaded("v1", cues)
        engine.setEnabled(true)
        engine.onPosition(1_500L)

        engine.onPosition(500L)

        assertThat(engine.state.value.activeIndex).isEqualTo(-1)
        assertThat(engine.state.value.activeCue).isNull()
    }

    @Test
    fun `onPosition while disabled is a no-op`() {
        val engine = engine()
        engine.onVideoChanged("v1")
        engine.onCuesLoaded("v1", cues)

        engine.onPosition(1_500L)

        assertThat(engine.state.value.activeIndex).isEqualTo(-1)
        assertThat(engine.state.value.activeCue).isNull()
    }

    @Test
    fun `disabling clears the active cue and index`() {
        val engine = engine()
        engine.onVideoChanged("v1")
        engine.onCuesLoaded("v1", cues)
        engine.setEnabled(true)
        engine.onPosition(1_500L)

        engine.setEnabled(false)

        assertThat(engine.state.value.enabled).isFalse()
        assertThat(engine.state.value.activeCue).isNull()
        assertThat(engine.state.value.activeIndex).isEqualTo(-1)
    }

    @Test
    fun `video change resets and re-follows`() {
        val follow = FollowController()
        val engine = engine(follow)
        engine.onVideoChanged("v1")
        engine.onCuesLoaded("v1", cues)
        engine.setEnabled(true)
        engine.onPosition(1_500L)

        engine.onVideoChanged("v2")

        assertThat(engine.state.value.videoId).isEqualTo("v2")
        assertThat(engine.state.value.cues).isEmpty()
        assertThat(engine.state.value.activeCue).isNull()
        assertThat(engine.state.value.activeIndex).isEqualTo(-1)
        assertThat(engine.followState.value).isEqualTo(FollowController.FollowState.Following)
    }

    @Test
    fun `drive test engine positions with follow transitions`() {
        val follow = FollowController()
        val engine = engine(follow)
        engine.onVideoChanged("v1")
        engine.onCuesLoaded("v1", cues)
        engine.setEnabled(true)

        engine.onPosition(500L)
        assertThat(engine.state.value.activeIndex).isEqualTo(-1)

        engine.onPosition(1_500L)
        assertThat(engine.state.value.activeIndex).isEqualTo(0)

        follow.onUserScrolledToList(4)
        assertThat(engine.followState.value).isEqualTo(FollowController.FollowState.Paused(4))

        engine.onPosition(2_100L)
        assertThat(engine.state.value.activeIndex).isEqualTo(1)

        follow.onUserScrolledToList(0)
        assertThat(engine.followState.value).isEqualTo(FollowController.FollowState.Following)
    }
}
