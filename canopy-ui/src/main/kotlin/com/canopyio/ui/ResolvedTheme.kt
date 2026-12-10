package com.canopyio.ui

import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectAuthThemeColors
import com.canopyio.DirectAuthThemeFont
import com.canopyio.DirectAuthThemeLogo
import com.canopyio.DirectAuthThemeMetrics
import com.canopyio.DirectAuthThemeShadowLayer
import com.canopyio.DirectAuthThemeStatus
import kotlin.math.pow
import kotlin.math.roundToInt

/** A theme color read from its hex, or the text color where the hex is unreadable. */
internal fun hexColor(hex: String, opacity: Double? = null): Color? {
    val trimmed = hex.trim()

    if (!trimmed.startsWith("#")) {
        return null
    }

    var digits = trimmed.drop(1)

    if (
        digits.length !in listOf(3, 6, 8) ||
            !digits.all { it.isDigit() || it.lowercaseChar() in 'a'..'f' }
    ) {
        return null
    }

    if (digits.length == 3) {
        digits = digits.map { "$it$it" }.joinToString("")
    }

    val value = digits.toLong(16)
    val hasOpacity = digits.length == 8
    val rgb = if (hasOpacity) value shr 8 else value
    val alpha = opacity ?: if (hasOpacity) (value and 0xFF) / 255.0 else 1.0

    return Color(
        red = ((rgb shr 16) and 0xFF) / 255f,
        green = ((rgb shr 8) and 0xFF) / 255f,
        blue = (rgb and 0xFF) / 255f,
        alpha = alpha.toFloat(),
    )
}

/**
 * The shades the hosted pages' palette derives from a button color, as Canopy derives the
 * Environment's own (`brandPalette`): each channel mixed in sRGB and rounded to a whole step, as
 * the palette's hex mixing does.
 */
internal object AccentShades {
    /**
     * The pressed fill (the theme's hover): a dark color lightened 16% toward white, any other
     * darkened 12% toward black.
     */
    fun pressed(accent: Color): Color =
        if (luminance(accent) < DARK_LUMINANCE) mix(accent, Color.White, LIGHTEN)
        else mix(accent, Color.Black, DARKEN)

    /** Hover and selected backgrounds: the link color 93% of the way to the card. */
    fun tint(link: Color, card: Color): Color = mix(link, card, TINT)

    /** Tinted borders: the link color 80% of the way to the card. */
    fun tintStrong(link: Color, card: Color): Color = mix(link, card, TINT_STRONG)

    /** `from` moved `amount` (0 to 1) of the way toward `to`, opaque, in sRGB. */
    fun mix(from: Color, to: Color, amount: Float): Color {
        val a = from.convert(ColorSpaces.Srgb)
        val b = to.convert(ColorSpaces.Srgb)
        val channel = { a: Float, b: Float ->
            val step = (a * 255f + (b * 255f - a * 255f) * amount).roundToInt().coerceIn(0, 255)

            step / 255f
        }

        return Color(
            red = channel(a.red, b.red),
            green = channel(a.green, b.green),
            blue = channel(a.blue, b.blue),
        )
    }

    /** WCAG relative luminance, from 0 to 1. */
    fun luminance(color: Color): Double {
        val srgb = color.convert(ColorSpaces.Srgb)
        val linear = { c: Float ->
            val s = (c * 255f).roundToInt() / 255.0

            if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }

        return 0.2126 * linear(srgb.red) + 0.7152 * linear(srgb.green) + 0.0722 * linear(srgb.blue)
    }

    private const val DARK_LUMINANCE = 0.18
    private const val LIGHTEN = 0.16f
    private const val DARKEN = 0.12f
    private const val TINT = 0.93f
    private const val TINT_STRONG = 0.8f
}

/** A red, green or amber status's colors. */
internal data class ResolvedStatus(
    val accent: Color,
    val tint: Color,
    val line: Color,
    val ink: Color,
)

/** The theme's colors for the scheme drawn, with what the app laid over them. */
internal data class ResolvedColors(
    val background: Color,
    val footer: Color,
    val surface: Color,
    val surface2: Color,
    val surface3: Color,
    val fieldBackground: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val line: Color,
    val fieldBorder: Color,
    val button: Color,
    val buttonText: Color,
    /** The primary button while pressed: the theme's hover color. */
    val buttonPressed: Color,
    val link: Color,
    /** A button that ends or removes something. */
    val dangerButton: Color,
    val dangerButtonText: Color,
    val focus: Color,
    val tint: Color,
    val tintStrong: Color,
    val error: Color,
    val red: ResolvedStatus,
    val green: ResolvedStatus,
    val amber: ResolvedStatus,
) {
    companion object {
        fun of(colors: DirectAuthThemeColors): ResolvedColors {
            val text = hexColor(colors.text) ?: Color.Black
            val read = { hex: String -> hexColor(hex) ?: text }
            val status = { status: DirectAuthThemeStatus ->
                ResolvedStatus(
                    read(status.accent),
                    read(status.tint),
                    read(status.line),
                    read(status.ink),
                )
            }

            return ResolvedColors(
                background = read(colors.background),
                footer = read(colors.footer),
                surface = read(colors.surface),
                surface2 = read(colors.surface2),
                surface3 = read(colors.surface3),
                fieldBackground = read(colors.fieldBackground),
                text = text,
                textSecondary = read(colors.textSecondary),
                textMuted = read(colors.textMuted),
                line = read(colors.line),
                fieldBorder = read(colors.fieldBorder),
                button = read(colors.button),
                buttonText = read(colors.buttonText),
                buttonPressed = read(colors.buttonHover),
                link = read(colors.link),
                dangerButton = read(colors.dangerButton),
                dangerButtonText = read(colors.dangerButtonText),
                focus = read(colors.focus),
                tint = read(colors.tint),
                tintStrong = read(colors.tintStrong),
                error = read(colors.error),
                red = status(colors.status.red),
                green = status(colors.status.green),
                amber = status(colors.status.amber),
            )
        }
    }
}

/** The theme's corner radii, in dp. */
internal data class ResolvedRadius(
    val control: Float,
    val card: Float,
    val panel: Float,
    val mark: Float,
    /** A method row's icon tile. */
    val icon: Float,
)

/** One layer of the card's shadow. */
internal data class ResolvedShadow(
    val color: Color,
    val blur: Float,
    val x: Float,
    val y: Float,
    val spread: Float,
) {
    companion object {
        fun of(layer: DirectAuthThemeShadowLayer): ResolvedShadow? =
            hexColor(layer.color, layer.opacity)?.let {
                ResolvedShadow(
                    it,
                    layer.blur.toFloat(),
                    layer.x.toFloat(),
                    layer.y.toFloat(),
                    layer.spread.toFloat(),
                )
            }
    }
}

/** The card as drawn at this width. */
internal data class ResolvedCard(
    val bordered: Boolean,
    val borderWidth: Float,
    val borderBottomWidth: Float,
    val shadow: List<ResolvedShadow>,
    val paddingTop: Float,
    val paddingInline: Float,
    val paddingBottom: Float,
    val maxWidth: Float,
    /** The wider column a settings screen is drawn in (`.hp-col--wide`). */
    val wideMaxWidth: Float,
    val columnGap: Float,
    val pagePaddingTop: Float,
    val pagePaddingBottom: Float,
    val pagePaddingInline: Float,
)

/** The logo the theme names, in the scheme drawn. */
internal data class ResolvedLogo(
    val kind: DirectAuthThemeLogo.Kind,
    val url: String,
    val alt: String,
)

/**
 * The theme as the views draw it: the scheme picked, the compact card below the breakpoint, and
 * what the app's [CanopyFormAppearance] lays over it.
 */
internal class ResolvedTheme(
    theme: DirectAuthTheme,
    systemDark: Boolean,
    /** The width the form is drawn in, in dp. */
    val width: Float,
    appearance: CanopyFormAppearance,
) {
    val dark: Boolean =
        when (appearance.colorScheme) {
            CanopyColorScheme.DARK -> true
            CanopyColorScheme.LIGHT -> false
            null -> scheme(theme.colorScheme, systemDark)
        }

    /**
     * Below the theme's breakpoint, the card runs edge to edge, as the hosted pages draw it on a
     * phone.
     */
    val isCompact: Boolean = isCompact(width, theme)

    /**
     * The recovery codes' columns, size, spacing and padding: the compact card's below its width.
     */
    val codesColumns: Int =
        if (isCompact) theme.metrics.compact.codesColumns else theme.metrics.codes.columns
    val codesFontSize: Double =
        if (isCompact) theme.metrics.compact.codesFontSize else theme.metrics.codes.fontSize
    val codesLetterSpacing: Double =
        if (isCompact) theme.metrics.compact.codesLetterSpacing else 0.0
    val codesPaddingBlock: Double =
        if (isCompact) theme.metrics.compact.codesPadding else theme.metrics.codes.paddingBlock
    val codesPaddingInline: Double =
        if (isCompact) theme.metrics.compact.codesPadding else theme.metrics.codes.paddingInline

    /** How many columns a pair of fields is drawn in: one in the compact layout. */
    val fieldPairColumns: Int =
        if (isCompact) theme.metrics.compact.fieldPairColumns else Stylesheet.Pair.COLUMNS

    val metrics: DirectAuthThemeMetrics = theme.metrics

    val colors: ResolvedColors

    /**
     * The fields' selection handles and highlight, in the focus color the cursor is drawn in: the
     * highlight at the opacity Compose gives its own.
     */
    val selectionColors: TextSelectionColors

    val radius: ResolvedRadius

    val card: ResolvedCard

    val headingFont: FontFamily = appearance.headingFontFamily ?: family(theme.fonts.heading)

    val bodyFont: FontFamily = appearance.bodyFontFamily ?: family(theme.fonts.body)

    val headingFontSize: Float

    val logo: ResolvedLogo?

    val brandName: String?

    val appLogo: Painter? = appearance.logo

    init {
        val small = metrics.compact
        val full = metrics.card
        var colors = ResolvedColors.of(if (dark) theme.dark else theme.light)

        appearance.buttonText?.color(dark)?.let { colors = colors.copy(buttonText = it) }
        appearance.background?.color(dark)?.let { colors = colors.copy(background = it) }
        appearance.surface?.color(dark)?.let { colors = colors.copy(surface = it) }
        appearance.text?.color(dark)?.let { colors = colors.copy(text = it) }
        // The shades the theme derives from its own button color are derived again from the
        // app's, on the card in use, so no state keeps the Environment's color.
        appearance.accent?.color(dark)?.let {
            colors =
                colors.copy(
                    button = it,
                    buttonPressed = AccentShades.pressed(it),
                    focus = it,
                    link = it,
                    tint = AccentShades.tint(it, colors.surface),
                    tintStrong = AccentShades.tintStrong(it, colors.surface),
                )
        }

        this.colors = colors
        selectionColors =
            TextSelectionColors(
                handleColor = colors.focus,
                backgroundColor = colors.focus.copy(alpha = SELECTION_OPACITY),
            )
        radius =
            ResolvedRadius(
                control = appearance.controlRadius ?: theme.radius.control.toFloat(),
                card =
                    appearance.cardRadius
                        ?: (if (isCompact) small.cardRadius else theme.radius.card).toFloat(),
                panel = theme.radius.panel.toFloat(),
                mark = theme.radius.mark.toFloat(),
                icon = theme.radius.icon.toFloat(),
            )
        card =
            ResolvedCard(
                bordered = if (isCompact) true else theme.card.bordered,
                borderWidth =
                    (if (isCompact) small.cardBorderWidth else theme.card.borderWidth).toFloat(),
                borderBottomWidth =
                    (if (isCompact) small.cardBorderBottomWidth else theme.card.borderWidth)
                        .toFloat(),
                shadow =
                    (if (isCompact) small.cardShadow else theme.card.shadow).mapNotNull {
                        ResolvedShadow.of(it)
                    },
                paddingTop = (if (isCompact) small.cardPaddingTop else full.paddingTop).toFloat(),
                paddingInline =
                    (if (isCompact) small.cardPaddingInline else full.paddingInline).toFloat(),
                paddingBottom =
                    (if (isCompact) small.cardPaddingBottom else full.paddingBottom).toFloat(),
                maxWidth = full.maxWidth.toFloat(),
                wideMaxWidth = full.wideMaxWidth.toFloat(),
                columnGap = (if (isCompact) small.columnGap else full.columnGap).toFloat(),
                // The compact card runs from edge to edge with nothing above it, as the hosted
                // pages draw it: the theme names only the space under it.
                pagePaddingTop = if (isCompact) 0f else full.pagePaddingBlock.toFloat(),
                pagePaddingBottom =
                    (if (isCompact) small.pagePaddingBottom else full.pagePaddingBlock).toFloat(),
                pagePaddingInline = if (isCompact) 0f else full.pagePaddingInline.toFloat(),
            )
        headingFontSize =
            (if (isCompact) small.headingFontSize else metrics.heading.fontSize).toFloat()
        logo =
            theme.brand?.logo?.let {
                ResolvedLogo(it.kind, if (dark) it.darkUrl else it.url, it.alt)
            }
        brandName = theme.brand?.name
    }

    companion object {
        /** The selection highlight's opacity over the focus color: Compose's default. */
        const val SELECTION_OPACITY: Float = 0.4f

        fun isCompact(width: Float, theme: DirectAuthTheme): Boolean =
            width < theme.metrics.compact.breakpoint

        /** The scheme the theme asks for: its own, or the device's for `system`. */
        fun scheme(scheme: DirectAuthTheme.ColorScheme, systemDark: Boolean): Boolean =
            when (scheme) {
                DirectAuthTheme.ColorScheme.DARK -> true
                DirectAuthTheme.ColorScheme.SYSTEM -> systemDark
                else -> false
            }

        /**
         * The system family of the theme's font kind. The theme's own family is a web font, which
         * the app supplies through [CanopyFormAppearance] when it bundles one.
         */
        fun family(font: DirectAuthThemeFont?): FontFamily =
            when (font?.kind) {
                DirectAuthThemeFont.Kind.SERIF -> FontFamily.Serif
                DirectAuthThemeFont.Kind.MONOSPACE -> FontFamily.Monospace
                else -> FontFamily.SansSerif
            }

        /** A CSS weight, which Compose takes as it is (100 to 900). */
        fun weight(css: Int): FontWeight = FontWeight(css.coerceIn(1, 1000))
    }
}
