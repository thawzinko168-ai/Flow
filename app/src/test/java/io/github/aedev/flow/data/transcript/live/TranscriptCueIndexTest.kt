package io.github.aedev.flow.data.transcript.live

import com.google.common.truth.Truth.assertThat
import io.github.aedev.flow.data.transcript.TranscriptCue
import org.junit.Test

class TranscriptCueIndexTest {
    private val cues =
        listOf(
            TranscriptCue(1_000L, "First"),
            TranscriptCue(2_000L, "Second"),
            TranscriptCue(3_500L, "Third"),
            TranscriptCue(5_000L, "Fourth"),
        )

    @Test
    fun `before the first cue returns -1`() {
        val index = TranscriptCueIndex(cues)

        assertThat(index.indexAt(0L)).isEqualTo(-1)
        assertThat(index.indexAt(999L)).isEqualTo(-1)
        assertThat(index.activeCueAt(0L)).isNull()
    }

    @Test
    fun `exact boundaries return the cue starting there`() {
        val index = TranscriptCueIndex(cues)

        assertThat(index.indexAt(1_000L)).isEqualTo(0)
        assertThat(index.indexAt(2_000L)).isEqualTo(1)
        assertThat(index.indexAt(3_500L)).isEqualTo(2)
        assertThat(index.indexAt(5_000L)).isEqualTo(3)
    }

    @Test
    fun `gaps resolve to the last cue before the position`() {
        val index = TranscriptCueIndex(cues)

        assertThat(index.indexAt(1_500L)).isEqualTo(0)
        assertThat(index.indexAt(2_500L)).isEqualTo(1)
        assertThat(index.indexAt(3_900L)).isEqualTo(2)
        assertThat(index.indexAt(9_999L)).isEqualTo(3)
    }

    @Test
    fun `activeCueAt returns the cue at the position`() {
        val index = TranscriptCueIndex(cues)

        assertThat(index.activeCueAt(1_000L)).isEqualTo(TranscriptCue(1_000L, "First"))
        assertThat(index.activeCueAt(4_999L)).isEqualTo(TranscriptCue(3_500L, "Third"))
    }

    @Test
    fun `empty list returns -1 and null`() {
        val index = TranscriptCueIndex(emptyList<TranscriptCue>())

        assertThat(index.indexAt(0L)).isEqualTo(-1)
        assertThat(index.activeCueAt(0L)).isNull()
    }

    @Test
    fun `unsorted input is sorted defensively`() {
        val unsorted =
            listOf(
                TranscriptCue(3_500L, "Third"),
                TranscriptCue(1_000L, "First"),
                TranscriptCue(2_000L, "Second"),
            )
        val index = TranscriptCueIndex(unsorted)

        assertThat(index.indexAt(999L)).isEqualTo(-1)
        assertThat(index.indexAt(1_500L)).isEqualTo(0)
        assertThat(index.indexAt(2_500L)).isEqualTo(1)
        assertThat(index.indexAt(5_000L)).isEqualTo(2)
        assertThat(index.activeCueAt(2_500L)).isEqualTo(TranscriptCue(2_000L, "Second"))
    }
}
