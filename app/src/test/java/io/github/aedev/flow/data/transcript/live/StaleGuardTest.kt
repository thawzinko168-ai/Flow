package io.github.aedev.flow.data.transcript.live

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/** Pins the generation semantics: each begin bumps, only the newest is current. */
class StaleGuardTest {
    @Test
    fun `begin returns an increasing generation`() {
        val guard = StaleGuard()
        val first = guard.begin()
        val second = guard.begin()
        assertThat(second).isGreaterThan(first)
    }

    @Test
    fun `isCurrent accepts only the latest generation`() {
        val guard = StaleGuard()
        val first = guard.begin()
        val second = guard.begin()
        assertThat(guard.isCurrent(second)).isTrue()
        assertThat(guard.isCurrent(first)).isFalse()
    }

    @Test
    fun `isCurrent rejects a superseded generation`() {
        val guard = StaleGuard()
        val stale = guard.begin()
        guard.begin()
        assertThat(guard.isCurrent(stale)).isFalse()
    }
}
