package io.github.aedev.flow.data.transcript.live

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FollowControllerTest {
    @Test
    fun `starts Following`() {
        val controller = FollowController()

        assertThat(controller.followState.value).isEqualTo(FollowController.FollowState.Following)
    }

    @Test
    fun `scrolling far from the active cue pauses`() {
        val controller = FollowController()
        controller.onActiveCue(5)

        controller.onUserScrolledToList(0)

        assertThat(controller.followState.value).isEqualTo(FollowController.FollowState.Paused(0))
    }

    @Test
    fun `scrolling near the active cue while Following stays Following`() {
        val controller = FollowController()
        controller.onActiveCue(5)

        controller.onUserScrolledToList(4)

        assertThat(controller.followState.value).isEqualTo(FollowController.FollowState.Following)
    }

    @Test
    fun `scrolling near the active cue while Paused resumes`() {
        val controller = FollowController()
        controller.onActiveCue(5)
        controller.onUserScrolledToList(0)

        controller.onUserScrolledToList(4)

        assertThat(controller.followState.value).isEqualTo(FollowController.FollowState.Following)
    }

    @Test
    fun `staying far from the active cue while Paused stays Paused`() {
        val controller = FollowController()
        controller.onActiveCue(5)
        controller.onUserScrolledToList(0)

        controller.onUserScrolledToList(2)

        assertThat(controller.followState.value).isEqualTo(FollowController.FollowState.Paused(2))
    }

    @Test
    fun `video change resets to Following`() {
        val controller = FollowController()
        controller.onActiveCue(5)
        controller.onUserScrolledToList(0)

        controller.onVideoChanged()

        assertThat(controller.followState.value).isEqualTo(FollowController.FollowState.Following)
    }
}
