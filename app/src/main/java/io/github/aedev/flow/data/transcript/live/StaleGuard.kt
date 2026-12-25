package io.github.aedev.flow.data.transcript.live

/**
 * A generation counter for stale async work: [begin] bumps the generation, and a later
 * [isCurrent] check tells a caller whether it is still the newest generation it started.
 */
class StaleGuard {
    private var generation = 0L

    /** Starts a new generation and returns it. */
    fun begin(): Long {
        generation += 1L
        return generation
    }

    /** True when [token] is the generation most recently returned by [begin]. */
    fun isCurrent(token: Long): Boolean = token == generation
}
