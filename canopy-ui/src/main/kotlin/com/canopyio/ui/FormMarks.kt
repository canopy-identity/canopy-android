package com.canopyio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection

/** One part of a drawing: a path or a circle, stroked or filled, at an opacity. */
internal sealed class MarkShape {
    abstract val opacity: Float

    data class Line(val d: String, override val opacity: Float = 1f) : MarkShape()

    data class Ring(val cx: Float, val cy: Float, val r: Float, override val opacity: Float = 1f) :
        MarkShape()

    data class Dot(val cx: Float, val cy: Float, val r: Float, override val opacity: Float = 1f) :
        MarkShape()
}

/** A filled path in its own color, or in the text color where `color` is `null`. */
internal data class MarkPath(val color: Long?, val d: String)

/** A provider's mark, as the web form's icon draws it on its view box. */
internal data class MarkDrawing(val viewBox: Float, val paths: List<MarkPath>)

/** The web form's stroked icons, the same drawings: `viewBox="0 0 20 20"`, `stroke-width="1.7"`. */
internal object FormIcons {
    const val VIEW_BOX: Float = 20f
    const val STROKE_WIDTH: Float = 1.7f

    fun shapes(icon: FormIcon): List<MarkShape> =
        when (icon) {
            FormIcon.ERROR ->
                listOf(MarkShape.Ring(10f, 10f, 7.6f), MarkShape.Line("M10 6.2v4.6M10 13.7v.1"))
            FormIcon.SUCCESS ->
                listOf(MarkShape.Ring(10f, 10f, 7.6f), MarkShape.Line("M6.8 10.3l2.2 2.2 4.3-4.7"))
            FormIcon.WARNING ->
                listOf(
                    MarkShape.Line("M10 3.2l7.6 13.1H2.4z"),
                    MarkShape.Line("M10 8.3v3.6M10 14.1v.1"),
                )
            FormIcon.KEY ->
                listOf(
                    MarkShape.Ring(7f, 12.5f, 3.6f),
                    MarkShape.Line("M9.6 10l6-6M13.4 6.2l2 2M11.8 7.8l1.6 1.6"),
                )
            FormIcon.BACK -> listOf(MarkShape.Line("M12 5l-5 5 5 5"))
            FormIcon.MAIL ->
                listOf(
                    MarkShape.Line(rect(2.8f, 4.5f, 14.4f, 11f, 2f)),
                    MarkShape.Line("M3.5 5.5l6.5 5 6.5-5"),
                )
            FormIcon.CLOCK ->
                listOf(MarkShape.Ring(10f, 10f, 7.6f), MarkShape.Line("M10 6v4.2l2.8 1.8"))
            FormIcon.LOCK ->
                listOf(
                    MarkShape.Line(rect(4f, 8.5f, 12f, 9f, 2f)),
                    MarkShape.Line("M6.8 8.5V6.3a3.2 3.2 0 016.4 0v2.2"),
                )
            FormIcon.USER ->
                listOf(
                    MarkShape.Ring(10f, 7f, 3.2f),
                    MarkShape.Line("M3.8 17c.6-3 3.2-4.8 6.2-4.8s5.6 1.8 6.2 4.8"),
                )
            FormIcon.SSO ->
                listOf(
                    MarkShape.Line(rect(3f, 3.5f, 14f, 13f, 2f)),
                    MarkShape.Line("M6.5 7.5h3M6.5 10.5h7M6.5 13.5h5"),
                )
            FormIcon.PHONE ->
                listOf(MarkShape.Line(rect(5.5f, 2.5f, 9f, 15f, 2f)), MarkShape.Line("M9 14.8h2"))
            FormIcon.COPY ->
                listOf(
                    MarkShape.Line(rect(7f, 7f, 9.5f, 9.5f, 1.8f)),
                    MarkShape.Line(
                        "M13 7V5.3A1.8 1.8 0 0011.2 3.5H5.3A1.8 1.8 0 003.5 5.3v5.9A1.8 1.8 0 005.3 13H7"
                    ),
                )
            // The web form downloads instead; the phone offers the system's share sheet, drawn as
            // an arrow leaving a tray, the mark Android and iOS give sharing.
            FormIcon.SHARE ->
                listOf(
                    MarkShape.Line("M10 12.5V3.5M6.7 6.8L10 3.5l3.3 3.3"),
                    MarkShape.Line("M5 10.5v4.5A1.5 1.5 0 006.5 16.5h7A1.5 1.5 0 0015 15v-4.5"),
                )
            FormIcon.SHIELD ->
                listOf(MarkShape.Line(SHIELD_OUTLINE), MarkShape.Line("M7.3 10l1.9 1.9 3.6-3.8"))
            FormIcon.SHIELD_OFF ->
                listOf(MarkShape.Line(SHIELD_OUTLINE), MarkShape.Line("M8 8l4 4M12 8l-4 4"))
            FormIcon.LAPTOP ->
                listOf(
                    MarkShape.Line(rect(4f, 4.5f, 12f, 8.5f, 1.5f)),
                    MarkShape.Line("M2.5 15.5h15"),
                )
            FormIcon.QUESTION ->
                listOf(
                    MarkShape.Ring(10f, 10f, 7.6f),
                    MarkShape.Line("M7.9 7.8a2.2 2.2 0 014.2.9c0 1.5-2.1 1.8-2.1 3M10 14.1v.1"),
                )
            FormIcon.CODES ->
                listOf(
                    MarkShape.Line(rect(3f, 4f, 14f, 12f, 2f)),
                    MarkShape.Line("M6.5 8h7M6.5 12h4"),
                )
            FormIcon.PLUS -> listOf(MarkShape.Line("M10 4.5v11M4.5 10h11"))
            // The web form fills these three dots rather than stroking them.
            FormIcon.MORE ->
                listOf(
                    MarkShape.Dot(5f, 10f, 1.5f),
                    MarkShape.Dot(10f, 10f, 1.5f),
                    MarkShape.Dot(15f, 10f, 1.5f),
                )
            FormIcon.SIGN_OUT ->
                listOf(
                    MarkShape.Line(
                        "M8 3.5H5a1.5 1.5 0 00-1.5 1.5v10A1.5 1.5 0 005 16.5h3M12.5 13.5L16 10l-3.5-3.5M16 10H8"
                    )
                )
        }

    /** The shield the security icons share. */
    private const val SHIELD_OUTLINE: String =
        "M10 2.8l6 2.3v4.4c0 3.8-2.6 6.4-6 7.7-3.4-1.3-6-3.9-6-7.7V5.1z"

    /**
     * The chevron that points onward along the line, turned around in a right-to-left language
     * (`chevron`).
     */
    val CHEVRON_FORWARD: List<MarkShape> = listOf(MarkShape.Line("M8 5l5 5-5 5"))

    /** The chevron that ends a dropdown (`chevronDown`). */
    val CHEVRON_DOWN: List<MarkShape> = listOf(MarkShape.Line("M5.5 8l4.5 4.5L14.5 8"))

    /** The tick in a ticked box and beside a finished step (`tick`). */
    val TICK: List<MarkShape> = listOf(MarkShape.Line("M4.8 10.4l3.4 3.4 7-7.4"))

    /** An SVG `<rect x y width height rx>` as a path. */
    private fun rect(x: Float, y: Float, width: Float, height: Float, r: Float): String =
        "M${x + r} ${y}h${width - 2 * r}a$r $r 0 01$r ${r}v${height - 2 * r}" +
            "a$r $r 0 01-$r ${r}h-${width - 2 * r}a$r $r 0 01-$r -${r}v-${height - 2 * r}" +
            "a$r $r 0 01$r -${r}z"

    /** Whether the icon is turned around in a right-to-left language (`.hp-mirror`). */
    fun mirrors(icon: FormIcon): Boolean = icon == FormIcon.BACK

    /** The custom provider's mark, mirrored in a right-to-left language. */
    val GENERIC: List<MarkShape> =
        listOf(
            MarkShape.Line(
                "M8 4H5.5A1.5 1.5 0 0 0 4 5.5v9A1.5 1.5 0 0 0 5.5 16H8M11 6.5l3.5 3.5-3.5 3.5M14.5 10H8"
            )
        )

    /**
     * The attribution mark, as the web form's `canopy` icon draws it on `viewBox="0 0 28 28"`: the
     * leaves at `r="2.6"` and `r="2.2" opacity=".85"`, and the branches at `stroke-width="1.4"
     * opacity=".7"`.
     */
    val ATTRIBUTION: List<MarkShape> =
        listOf(
            MarkShape.Dot(14f, 8.5f, 2.6f),
            MarkShape.Dot(8.5f, 19f, 2.2f, Stylesheet.Attribution.LEAF_OPACITY),
            MarkShape.Dot(19.5f, 19f, 2.2f, Stylesheet.Attribution.LEAF_OPACITY),
            MarkShape.Line(
                "M14 11v3M14 14H8.5v2.6M14 14h5.5v2.6",
                Stylesheet.Attribution.BRANCH_OPACITY,
            ),
        )

    /** A known provider's own mark, from the web form's drawings. */
    fun provider(mark: ProviderMark): MarkDrawing? =
        when (mark) {
            ProviderMark.GOOGLE ->
                MarkDrawing(
                    48f,
                    listOf(
                        MarkPath(
                            0xFFFFC107,
                            "M43.611 20.083H42V20H24v8h11.303c-1.649 4.657-6.08 8-11.303 8-6.627 0-12-5.373-12-12s5.373-12 12-12c3.059 0 5.842 1.154 7.961 3.039l5.657-5.657C34.046 6.053 29.268 4 24 4 12.955 4 4 12.955 4 24s8.955 20 20 20 20-8.955 20-20c0-1.341-.138-2.65-.389-3.917z",
                        ),
                        MarkPath(
                            0xFFFF3D00,
                            "m6.306 14.691 6.571 4.819C14.655 15.108 18.961 12 24 12c3.059 0 5.842 1.154 7.961 3.039l5.657-5.657C34.046 6.053 29.268 4 24 4 16.318 4 9.656 8.337 6.306 14.691z",
                        ),
                        MarkPath(
                            0xFF4CAF50,
                            "M24 44c5.166 0 9.86-1.977 13.409-5.192l-6.19-5.238A11.91 11.91 0 0 1 24 36c-5.202 0-9.619-3.317-11.283-7.946l-6.522 5.025C9.505 39.556 16.227 44 24 44z",
                        ),
                        MarkPath(
                            0xFF1976D2,
                            "M43.611 20.083H42V20H24v8h11.303a12.04 12.04 0 0 1-4.087 5.571l.003-.002 6.19 5.238C36.971 39.205 44 34 44 24c0-1.341-.138-2.65-.389-3.917z",
                        ),
                    ),
                )
            ProviderMark.MICROSOFT ->
                MarkDrawing(
                    23f,
                    listOf(
                        MarkPath(0xFFF25022, "M1 1h10v10H1z"),
                        MarkPath(0xFF7FBA00, "M12 1h10v10H12z"),
                        MarkPath(0xFF00A4EF, "M1 12h10v10H1z"),
                        MarkPath(0xFFFFB900, "M12 12h10v10H12z"),
                    ),
                )
            ProviderMark.GITHUB ->
                MarkDrawing(
                    24f,
                    listOf(
                        MarkPath(
                            null,
                            "M12 .297c-6.63 0-12 5.373-12 12 0 5.303 3.438 9.8 8.205 11.385.6.113.82-.258.82-.577 0-.285-.01-1.04-.015-2.04-3.338.724-4.042-1.61-4.042-1.61C4.422 18.07 3.633 17.7 3.633 17.7c-1.087-.744.084-.729.084-.729 1.205.084 1.838 1.236 1.838 1.236 1.07 1.835 2.809 1.305 3.495.998.108-.776.417-1.305.76-1.605-2.665-.3-5.466-1.332-5.466-5.93 0-1.31.465-2.38 1.235-3.22-.135-.303-.54-1.523.105-3.176 0 0 1.005-.322 3.3 1.23.96-.267 1.98-.399 3-.405 1.02.006 2.04.138 3 .405 2.28-1.552 3.285-1.23 3.285-1.23.645 1.653.24 2.873.12 3.176.765.84 1.23 1.91 1.23 3.22 0 4.61-2.805 5.625-5.475 5.92.42.36.81 1.096.81 2.22 0 1.606-.015 2.896-.015 3.286 0 .315.21.69.825.57C20.565 22.092 24 17.592 24 12.297c0-6.627-5.373-12-12-12",
                        )
                    ),
                )
            ProviderMark.APPLE ->
                MarkDrawing(
                    24f,
                    listOf(
                        MarkPath(
                            null,
                            "M12.152 6.896c-.948 0-2.415-1.078-3.96-1.04-2.04.027-3.91 1.183-4.961 3.014-2.117 3.675-.546 9.103 1.519 12.09 1.013 1.454 2.208 3.09 3.792 3.039 1.52-.065 2.09-.987 3.935-.987 1.831 0 2.35.987 3.96.948 1.637-.026 2.676-1.48 3.676-2.948 1.156-1.688 1.636-3.325 1.662-3.415-.039-.013-3.182-1.221-3.22-4.857-.026-3.04 2.48-4.494 2.597-4.559-1.429-2.09-3.623-2.324-4.39-2.376-2-.156-3.675 1.09-4.61 1.09zM15.53 3.83c.843-1.012 1.4-2.427 1.245-3.83-1.207.052-2.662.805-3.532 1.818-.78.896-1.454 2.338-1.273 3.714 1.338.104 2.715-.688 3.559-1.701",
                        )
                    ),
                )
            else -> null
        }
}

/** Draws `shapes` on a `viewBox` square, stroked `strokeWidth` wide, in `color`. */
@Composable
internal fun StrokedMark(
    shapes: List<MarkShape>,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
    viewBox: Float = FormIcons.VIEW_BOX,
    strokeWidth: Float = FormIcons.STROKE_WIDTH,
    mirrored: Boolean = false,
) {
    val flip = mirrored && LocalLayoutDirection.current == LayoutDirection.Rtl
    val paths = shapes.map {
        (it as? MarkShape.Line)?.let { line -> PathParser().parsePathString(line.d).toPath() }
    }

    // A glyph turned around: `.hp-mirror:dir(rtl){transform:scaleX(-1)}`.
    val turned = if (flip) Modifier.graphicsLayer(scaleX = Stylesheet.MIRRORED) else Modifier

    Canvas(modifier.size(size).then(turned).clearAndSetSemantics {}) {
        val unit = this.size.width / viewBox

        scale(unit, unit, pivot = Offset.Zero) {
            shapes.forEachIndexed { index, shape ->
                drawShape(shape, paths[index], color, strokeWidth)
            }
        }
    }
}

private fun DrawScope.drawShape(
    shape: MarkShape,
    path: androidx.compose.ui.graphics.Path?,
    color: Color,
    strokeWidth: Float,
) {
    val stroke = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round)

    when (shape) {
        is MarkShape.Line -> drawPath(path ?: return, color, alpha = shape.opacity, style = stroke)
        is MarkShape.Ring ->
            drawCircle(
                color,
                shape.r,
                Offset(shape.cx, shape.cy),
                alpha = shape.opacity,
                style = stroke,
            )
        is MarkShape.Dot ->
            drawCircle(
                color,
                shape.r,
                Offset(shape.cx, shape.cy),
                alpha = shape.opacity,
                style = Fill,
            )
    }
}

/** A known provider's mark in its own colors, the text color where it has none. */
@Composable
internal fun FilledMark(
    drawing: MarkDrawing,
    size: Dp,
    color: Color,
    modifier: Modifier = Modifier,
) {
    val paths = drawing.paths.map { PathParser().parsePathString(it.d).toPath() to it.color }

    Canvas(modifier.size(size).clearAndSetSemantics {}) {
        val unit = this.size.width / drawing.viewBox

        scale(unit, unit, pivot = Offset.Zero) {
            for ((path, fill) in paths) {
                drawPath(path, fill?.let { Color(it) } ?: color)
            }
        }
    }
}
