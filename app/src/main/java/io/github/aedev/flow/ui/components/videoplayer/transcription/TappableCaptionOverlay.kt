package io.github.aedev.flow.ui.components.videoplayer.transcription

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.aedev.flow.data.customfeatures.WordTap
import io.github.aedev.flow.data.transcript.live.LiveTranscriptionEngine
import io.github.aedev.flow.ui.components.videoplayer.subtitle.SubtitleBoxShape
import io.github.aedev.flow.ui.components.videoplayer.subtitle.SubtitleEdgeType
import io.github.aedev.flow.ui.components.videoplayer.subtitle.SubtitleFont
import io.github.aedev.flow.ui.components.videoplayer.subtitle.SubtitlePosition
import io.github.aedev.flow.ui.components.videoplayer.subtitle.SubtitleStyle
import io.github.aedev.flow.ui.components.videoplayer.subtitle.rememberImportedFont
import io.github.aedev.flow.ui.components.videoplayer.subtitle.subtitleArea

/**
 * The built-in caption look, redrawn in Compose so every word is tappable.
 *
 * Laid out over the picture exactly like the Media3 subtitle overlay — same subtitle area, same
 * bottom inset, same side margins — but the cue is drawn as Compose text in the user's [SubtitleStyle],
 * with each word carrying a tap annotation that reports a [WordTap] upward.
 *
 * @param bottomPadding the gap, in dp, between the bottom of the picture and the lowest line, or
 *   [SubtitlePosition.TOP] to hang the captions from the picture's top edge.
 * @param resizeMode the player's mode: 0 fit, 1 fill, 2 zoom.
 */
@Composable
fun TappableCaptionOverlay(
    state: LiveTranscriptionEngine.State,
    style: SubtitleStyle,
    bottomPadding: Float,
    videoAspectRatio: Float?,
    resizeMode: Int,
    onWordTapped: (WordTap) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!state.enabled) return
    val cue = state.activeCue ?: return
    val text = cue.text
    if (text.isBlank()) return

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val area = subtitleArea(maxWidth.value, maxHeight.value, videoAspectRatio, resizeMode)
        val atTop = SubtitlePosition.isTop(bottomPadding)
        // The same inset the built-in overlay uses: kept short of the picture's top by room for two
        // lines, so the text never leaves it.
        val inset =
            if (atTop) {
                0f
            } else {
                bottomPadding.coerceIn(0f, (area.height - style.fontSize * LINES_KEPT_IN_VIEW).coerceAtLeast(0f))
            }
        Box(
            modifier =
                Modifier
                    .offset(area.left.dp, area.top.dp)
                    .size(area.width.dp, area.height.dp)
                    .padding(
                        start = SideInset,
                        end = SideInset,
                        top = if (atTop) SideInset else 0.dp,
                        bottom = inset.dp,
                    ),
            contentAlignment = if (atTop) Alignment.TopCenter else Alignment.BottomCenter,
        ) {
            CaptionText(
                text = text,
                style = style,
                onWordTapped = onWordTapped,
            )
        }
    }
}

/** The cue text in [style], every word tappable; the background and edge follow the style. */
@Composable
private fun CaptionText(
    text: String,
    style: SubtitleStyle,
    onWordTapped: (WordTap) -> Unit,
) {
    val words = remember(text) { text.split(" ") }
    val annotation = remember(words) { wordAnnotation(words) }
    val shape = RoundedCornerShape(style.cornerRadius.dp)
    val boxShape =
        when (style.boxShape) {
            SubtitleBoxShape.BOX -> {
                Modifier
                    .clip(shape)
                    .background(style.backgroundColor)
                    .border(style.borderWidth.dp, style.borderColor, shape)
            }

            SubtitleBoxShape.LINES -> {
                Modifier.background(style.backgroundColor)
            }
        }
    val shadow =
        if (style.edgeType == SubtitleEdgeType.DROP_SHADOW) {
            Modifier.shadow(CaptionShadowElevation)
        } else {
            Modifier
        }
    val contentPadding =
        if (style.boxShape == SubtitleBoxShape.BOX) {
            BoxContentPadding
        } else {
            LineContentPadding
        }
    Box(
        modifier = shadow.then(boxShape).padding(contentPadding),
    ) {
        ClickableText(
            text = annotation,
            onClick = { offset ->
                tappedWord(annotation, words, offset)?.let { word ->
                    onWordTapped(WordTap(word = word, sentence = text))
                }
            },
            style =
                MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = rememberCaptionFontFamily(style.font),
                    fontSize = style.fontSize.sp,
                    color = style.textColor,
                    fontWeight = if (style.isBold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                ),
        )
    }
}

/**
 * The caption font at the setting's choice: the app font by default, the system font for platform
 * defaults, and the imported font once it has loaded.
 */
@Composable
private fun rememberCaptionFontFamily(font: SubtitleFont): FontFamily {
    val appFamily = MaterialTheme.typography.bodyLarge.fontFamily ?: FontFamily.Default
    val imported = if (font == SubtitleFont.IMPORTED) rememberImportedFont()?.family else null
    return when (font) {
        SubtitleFont.APP -> appFamily
        SubtitleFont.SYSTEM -> FontFamily.Default
        SubtitleFont.IMPORTED -> imported ?: appFamily
    }
}

/**
 * One word of [words] with a `WORD` annotation carrying its index, so a tap can resolve back to
 * the word; joining the words with spaces reproduces the original text exactly.
 */
private fun wordAnnotation(words: List<String>): AnnotatedString =
    buildAnnotatedString {
        words.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            pushStringAnnotation(WORD_ANNOTATION_TAG, index.toString())
            append(word)
            pop()
        }
    }

/** The word the tap at [offset] landed on, or null when it landed between words. */
private fun tappedWord(
    annotation: AnnotatedString,
    words: List<String>,
    offset: Int,
): String? {
    val index =
        annotation
            .getStringAnnotations(WORD_ANNOTATION_TAG, offset, offset)
            .firstOrNull()
            ?.item
            ?.toIntOrNull()
            ?: return null
    val word = words.getOrNull(index) ?: return null
    return word.ifBlank { null }
}

private const val WORD_ANNOTATION_TAG = "WORD"

/** Room for two caption lines, the built-in overlay's guard against captions leaving the picture. */
private const val LINES_KEPT_IN_VIEW = 2.5f

private val CaptionShadowElevation = 4.dp

private val SideInset = 16.dp

private val BoxContentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)

private val LineContentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
