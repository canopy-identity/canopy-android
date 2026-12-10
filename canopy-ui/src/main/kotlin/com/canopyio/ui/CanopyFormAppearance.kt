package com.canopyio.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontFamily

/** Whether the form is drawn light or dark. */
public enum class CanopyColorScheme {
    /** Light, whatever the device's setting. */
    LIGHT,

    /** Dark, whatever the device's setting. */
    DARK,
}

/** A color for the light form and one for the dark form. */
public class CanopyColorPair(
    /** The color in the light form. */
    public val light: Color,
    /** The color in the dark form. */
    public val dark: Color,
) {
    /** The same color in both. */
    public constructor(both: Color) : this(both, both)

    internal fun color(dark: Boolean): Color = if (dark) this.dark else light
}

/**
 * What the app lays over the Environment's look. Every value left `null` is the Environment's own,
 * as its theme sets it in the Console. To match the app's Material theme, pass its colors:
 * ```kotlin
 * CanopyFormAppearance(
 *     accent = CanopyColorPair(MaterialTheme.colorScheme.primary),
 *     buttonText = CanopyColorPair(MaterialTheme.colorScheme.onPrimary),
 *     background = CanopyColorPair(MaterialTheme.colorScheme.background),
 *     surface = CanopyColorPair(MaterialTheme.colorScheme.surface),
 *     text = CanopyColorPair(MaterialTheme.colorScheme.onSurface),
 * )
 * ```
 */
public class CanopyFormAppearance(
    /** Light or dark whatever the device's setting; `null` follows the theme, then the device. */
    public val colorScheme: CanopyColorScheme? = null,
    /** The main button's fill, the links and the focus ring. */
    public val accent: CanopyColorPair? = null,
    /** The main button's text. */
    public val buttonText: CanopyColorPair? = null,
    /** Behind the card. */
    public val background: CanopyColorPair? = null,
    /** The card. */
    public val surface: CanopyColorPair? = null,
    /** The headings and body text. */
    public val text: CanopyColorPair? = null,
    /** The corner radius of fields and buttons, in dp. */
    public val controlRadius: Float? = null,
    /** The corner radius of the card, in dp. */
    public val cardRadius: Float? = null,
    /** The headings' font; the theme's font kind (sans serif, serif, monospace) otherwise. */
    public val headingFontFamily: FontFamily? = null,
    /** The body text's font; the theme's font kind (sans serif, serif, monospace) otherwise. */
    public val bodyFontFamily: FontFamily? = null,
    /** The logo above the heading, in place of the one the theme names. */
    public val logo: Painter? = null,
)
