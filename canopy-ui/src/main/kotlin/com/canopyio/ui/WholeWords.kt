package com.canopyio.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.modifiers.TextAutoSizeLayoutScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.Paragraph
import androidx.compose.ui.text.ParagraphIntrinsics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.resolveDefaults
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import kotlin.math.ceil
import kotlin.math.max

/**
 * [text]'s words wrapping only between words: where its longest word is wider than the space, all
 * of them are set smaller, down to [Stylesheet.Button.LEAST_SCALE] of their size, so that word
 * stays whole, never broken as "Contin" over "ue". Words that fit are set at their size.
 *
 * Its least width is its longest word at full size, so a row of buttons stacks where a word would
 * not fit at its full size.
 *
 * With [oneLine], the words never wrap: all of them are kept whole together, set as much smaller as
 * they must be to fit on one line, with no least scale, and never cut short. A tab's label.
 */
@Composable
internal fun WholeWordsText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
    oneLine: Boolean = false,
) {
    val density = LocalDensity.current
    val fonts = LocalFontFamilyResolver.current
    val direction = LocalLayoutDirection.current
    val fit =
        remember(text, style, density, fonts, direction, oneLine) {
            WholeWordsFit(text, style, density, fonts, direction, oneLine)
        }

    Layout(
        {
            if (oneLine) {
                BasicText(
                    text,
                    style = fit.style,
                    overflow = TextOverflow.Clip,
                    softWrap = false,
                    maxLines = 1,
                    autoSize = fit,
                )
            } else {
                BasicText(text, style = fit.style, autoSize = fit)
            }
        },
        modifier,
        fit,
    )
}

/** How far words shrink to keep their longest word whole. */
internal object WholeWords {
    /**
     * How much smaller a step is when the words set at a scale are still a fraction of a pixel
     * wider than the space, as rounding can leave them.
     */
    private const val STEP: Float = 0.01f

    /**
     * The least scale words are set at: [Stylesheet.Button.LEAST_SCALE] for words that wrap, and
     * for words kept on [oneLine] only a step above nothing, so they shrink as far as they must.
     */
    fun least(oneLine: Boolean): Float = if (oneLine) STEP else Stylesheet.Button.LEAST_SCALE

    /**
     * The scale words whose longest word (with [oneLine], all of them) is [longest] wide at full
     * size are set at in [width].
     */
    fun scale(longest: Float, width: Float, oneLine: Boolean = false): Float =
        if (longest <= width || longest <= 0f) 1f
        else (width / longest).coerceIn(least(oneLine), 1f)

    /**
     * The scale words are set at in [width], where [longestAt] measures their longest word (with
     * [oneLine], all of them) at a scale: the scale that fits it, made smaller while the words set
     * at it are still wider than [width].
     */
    fun scale(width: Float, oneLine: Boolean = false, longestAt: (Float) -> Float): Float {
        val least = least(oneLine)
        var scale = scale(longestAt(1f), width, oneLine)

        while (scale > least && longestAt(scale) > width) {
            scale = max(least, scale - STEP)
        }

        return scale
    }
}

/** The size [text] is set at in each width, and the space it takes there. */
private class WholeWordsFit(
    private val text: String,
    style: TextStyle,
    private val density: Density,
    private val fonts: FontFamily.Resolver,
    direction: LayoutDirection,
    private val oneLine: Boolean,
) : TextAutoSize, MeasurePolicy {
    /** [style] with its line height a share of its size, so the lines close up as it shrinks. */
    val style: TextStyle =
        if (style.lineHeight.isSp && style.fontSize.isSp) {
            style.copy(lineHeight = (style.lineHeight.value / style.fontSize.value).em)
        } else {
            style
        }

    private val resolved = resolveDefaults(this.style, direction)

    /** The words' measurements set at [scale] of their size. */
    private fun intrinsicsAt(scale: Float): ParagraphIntrinsics =
        ParagraphIntrinsics(
            text = text,
            style =
                if (scale == 1f) resolved else resolved.copy(fontSize = resolved.fontSize * scale),
            annotations = emptyList(),
            density = density,
            fontFamilyResolver = fonts,
        )

    /** The scale the words are set at in [width] pixels. */
    private fun scaleFor(width: Int): Float =
        if (width == Constraints.Infinity) 1f
        else
            WholeWords.scale(width.toFloat(), oneLine) {
                intrinsicsAt(it).let { words ->
                    if (oneLine) words.maxIntrinsicWidth else words.minIntrinsicWidth
                }
            }

    override fun TextAutoSizeLayoutScope.getFontSize(
        constraints: Constraints,
        text: AnnotatedString,
    ): TextUnit = style.fontSize * scaleFor(constraints.maxWidth)

    /** Each fit is its own: the view remembers one for each text and style. */
    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = System.identityHashCode(this)

    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val words = measurables.single().measure(constraints)

        return layout(words.width, words.height) { words.place(0, 0) }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int = ceil(intrinsicsAt(1f).minIntrinsicWidth).toInt()

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int = ceil(intrinsicsAt(1f).maxIntrinsicWidth).toInt()

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int = heightFor(width)

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int = heightFor(width)

    /** The words' height laid out [width] pixels wide, at the scale they are set at there. */
    private fun heightFor(width: Int): Int {
        val intrinsics = intrinsicsAt(scaleFor(width))
        val wide =
            if (width == Constraints.Infinity) ceil(intrinsics.maxIntrinsicWidth).toInt() else width

        return ceil(
                Paragraph(
                        intrinsics,
                        Constraints(maxWidth = wide),
                        maxLines = if (oneLine) 1 else Int.MAX_VALUE,
                    )
                    .height
            )
            .toInt()
    }
}
