package io.github.aedev.flow.data.transcript.live

import io.github.aedev.flow.data.transcript.TranscriptCue

/**
 * Binary search over a cue list.
 *
 * Cues are sorted by [TranscriptCue.startMs] on construction; positions that fall between two cues
 * resolve to the last cue that started at or before them.
 */
class TranscriptCueIndex(
    private val cues: List<TranscriptCue>,
) {
    private val sorted: List<TranscriptCue> = cues.sortedBy { it.startMs }

    /**
     * The index of the last cue whose start is at or before [positionMs].
     *
     * Returns -1 when [positionMs] precedes the first cue.
     */
    fun indexAt(positionMs: Long): Int {
        var low = 0
        var high = sorted.size - 1
        var result = -1
        while (low <= high) {
            val mid = low + (high - low) / 2
            if (sorted[mid].startMs <= positionMs) {
                result = mid
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return result
    }

    /**
     * The cue active at [positionMs], or null when [positionMs] precedes the first cue.
     */
    fun activeCueAt(positionMs: Long): TranscriptCue? {
        val index = indexAt(positionMs)
        return if (index >= 0) sorted[index] else null
    }
}
