package com.canopyio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/**
 * How an actions row lays out (`.hp-actions{display:flex;gap:8px}`, `.hp-actions
 * .hp-button{flex:1}`): the row never wraps, so the buttons stand side by side in equal shares of
 * the width with their words wrapping inside them. They stack one under the other only where a
 * button cannot hold its longest word in its share, as iOS's `ViewThatFits` decides between its row
 * and its column.
 */
internal data class ActionsLayout(
    /** The buttons stand side by side. */
    val inRow: Boolean,
    /** Each button's width, in pixels: an equal share of the row, or the whole width stacked. */
    val width: Int,
) {
    companion object {
        /**
         * The layout for buttons that are at least `narrowest` pixels wide each (their longest word
         * and their padding), in `available` pixels.
         */
        fun of(narrowest: List<Int>, available: Int, gap: Int): ActionsLayout {
            val count = narrowest.size.coerceAtLeast(1)
            val share = (available - gap * (count - 1)).coerceAtLeast(0) / count

            return if (narrowest.all { it <= share }) {
                ActionsLayout(inRow = true, width = share)
            } else {
                ActionsLayout(inRow = false, width = available)
            }
        }
    }
}

/**
 * Buttons of equal weight side by side (`.hp-actions .hp-button{flex:1}`): each an equal share of
 * the width, its words wrapping inside it, and all of them the height of the tallest; one under the
 * other only when a button's longest word does not fit its share.
 */
@Composable
internal fun ActionsView(buttons: List<ButtonBlock>, context: BlockContext) {
    val theme = context.theme
    val gap = Stylesheet.Actions.GAP.dp

    Layout(
        content = {
            for (button in buttons) {
                ButtonView(theme, button, context.perform, Modifier.fillMaxHeight())
            }
        },
        modifier = Modifier.fillMaxWidth(),
    ) { measurables, constraints ->
        val space = gap.roundToPx()
        val layout =
            ActionsLayout.of(
                measurables.map { it.minIntrinsicWidth(Constraints.Infinity) },
                constraints.maxWidth,
                space,
            )

        if (layout.inRow) {
            // The row takes the height of its tallest button, and each button fills it.
            val height = measurables.maxOf { it.minIntrinsicHeight(layout.width) }
            val placeables = measurables.map { it.measure(Constraints.fixed(layout.width, height)) }

            layout(constraints.maxWidth, height) {
                placeables.forEachIndexed { index, placeable ->
                    placeable.placeRelative(index * (layout.width + space), 0)
                }
            }
        } else {
            val placeables = measurables.map {
                it.measure(Constraints(minWidth = layout.width, maxWidth = layout.width))
            }
            val height = placeables.sumOf { it.height } + space * (placeables.size - 1)

            layout(constraints.maxWidth, height.coerceAtLeast(0)) {
                var y = 0

                for (placeable in placeables) {
                    placeable.placeRelative(0, y)
                    y += placeable.height + space
                }
            }
        }
    }
}

/**
 * The ways to answer a challenge or set up a factor, one row each, as `.hp-methods` lists them: an
 * icon tile, the way's name and a line about it, the chosen one ringed in the link color. A screen
 * reader hears each row as a button that is selected when chosen.
 */
@Composable
internal fun MethodRowsView(block: MethodRowsBlock, context: BlockContext) {
    val theme = context.theme

    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = block.accessibilityLabel },
        verticalArrangement = Arrangement.spacedBy(theme.metrics.methodRows.gap.dp),
    ) {
        for (row in block.rows) {
            MethodRowView(theme, row, context.perform)
        }
    }
}

/** One way to answer a challenge (`.hp-method`). */
@Composable
private fun MethodRowView(theme: ResolvedTheme, row: MethodRow, perform: (FormAction) -> Unit) {
    val rows = theme.metrics.methodRows
    val colors = theme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lit = row.selected || pressed
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    // The chosen row's edge and its inner ring, drawn as one line their width together.
    val edge = Stylesheet.HAIRLINE + if (row.selected) Stylesheet.Method.SELECTED_RING else 0f
    val tile = scaled(rows.iconSize)

    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = scaled(rows.minHeight))
            .background(if (lit) colors.tint else colors.surface, shape)
            .border(edge.dp, if (lit) colors.link else colors.fieldBorder, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                perform(row.action)
            }
            .clearAndSetSemantics {
                contentDescription = "${row.title}, ${row.detail}"
                role = Role.Button
                selected = row.selected
            }
            .padding(horizontal = rows.paddingInline.dp, vertical = rows.paddingBlock.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(rows.contentGap.dp),
    ) {
        val tileShape = RoundedCornerShape(theme.radius.icon.dp)

        Box(
            Modifier.size(tile)
                .background(if (row.selected) colors.surface else colors.tint, tileShape)
                .border(Stylesheet.HAIRLINE.dp, colors.tintStrong, tileShape),
            contentAlignment = Alignment.Center,
        ) {
            StrokedMark(
                FormIcons.shapes(row.icon),
                scaled(rows.iconGlyphSize),
                colors.link,
                mirrored = FormIcons.mirrors(row.icon),
            )
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement =
                Arrangement.spacedBy(
                    Stylesheet.Method.DETAIL_GAP.dp +
                        lineSpacing(
                            rows.titleFontSize,
                            rows.detailFontSize,
                            theme.metrics.text.lineHeight,
                        )
                ),
        ) {
            WholeWordsText(
                row.title,
                theme.body(rows.titleFontSize, colors.text, rows.titleFontWeight),
            )
            WholeWordsText(row.detail, theme.body(rows.detailFontSize, colors.textMuted))
        }
    }
}

/**
 * A value shown in full with its Copy control, as `.hp-copy` draws it: the value in the monospaced
 * face on the second surface, and the control on the end side, which says the value was copied for
 * as long as the web form's does. The value reads left to right in every language (`.hp-copy
 * code{direction:ltr}`).
 */
@Composable
internal fun CopyBoxView(block: CopyBoxBlock, context: BlockContext) {
    val theme = context.theme

    HiddenFromRecents()

    Column(Modifier.fillMaxWidth()) {
        block.label?.let {
            FieldLabelLine(theme, it)
            CopyBox(theme, block, context.perform, Modifier.padding(top = Stylesheet.Copy.LEAD.dp))
        } ?: CopyBox(theme, block, context.perform, Modifier)
    }
}

@Composable
private fun CopyBox(
    theme: ResolvedTheme,
    block: CopyBoxBlock,
    perform: (FormAction) -> Unit,
    modifier: Modifier,
) {
    val codes = theme.metrics.codes
    val colors = theme.colors
    val shape = RoundedCornerShape(theme.radius.control.dp)
    val start = LocalLayoutDirection.current
    var copied by remember(block.value) { mutableStateOf(false) }
    val said = if (copied) block.copied else block.copy

    LaunchedEffect(copied) {
        if (copied) {
            delay(Stylesheet.Copy.COPIED_FOR_MILLIS)
            copied = false
        }
    }

    Row(
        modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .background(colors.surface, shape)
            .border(Stylesheet.HAIRLINE.dp, colors.fieldBorder, shape)
    ) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            BasicText(
                block.value,
                Modifier.weight(1f)
                    .fillMaxHeight()
                    .background(
                        colors.surface2,
                        RoundedCornerShape(
                            topStart = theme.radius.control.dp,
                            bottomStart = theme.radius.control.dp,
                        ),
                    )
                    .padding(
                        horizontal = codes.keyPaddingInline.dp,
                        vertical = codes.keyPaddingBlock.dp,
                    ),
                style =
                    theme
                        .body(codes.keyFontSize, colors.text, family = FontFamily.Monospace)
                        .copy(letterSpacing = codes.keyLetterSpacing.em),
            )
        }
        CompositionLocalProvider(LocalLayoutDirection provides start) {
            Row(
                Modifier.fillMaxHeight()
                    .drawBehind {
                        // The rule between the value and the control.
                        drawLine(
                            colors.fieldBorder,
                            Offset(0f, 0f),
                            Offset(0f, size.height),
                            Stylesheet.HAIRLINE.dp.toPx(),
                        )
                    }
                    .clickable(role = Role.Button) {
                        perform(FormAction.Copy(block.value))
                        copied = true
                    }
                    .semantics {
                        contentDescription = said
                        liveRegion = LiveRegionMode.Polite
                    }
                    .padding(horizontal = Stylesheet.Copy.BUTTON_PADDING_INLINE.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Stylesheet.Copy.BUTTON_GAP.dp),
            ) {
                StrokedMark(
                    if (copied) FormIcons.TICK else FormIcons.shapes(FormIcon.COPY),
                    scaled(Stylesheet.Copy.ICON_SIZE),
                    colors.link,
                )
                BasicText(
                    said,
                    style =
                        theme.body(
                            Stylesheet.Copy.BUTTON_FONT_SIZE.toDouble(),
                            colors.link,
                            Stylesheet.Weight.SEMIBOLD,
                        ),
                )
            }
        }
    }
}

/**
 * Codes in a grid, such as the recovery codes, as `.hp-codes` lists them: the theme's columns, each
 * code centred on one line in the monospaced face, in a panel on the second surface. The codes read
 * left to right in every language (`.hp-codes{direction:ltr}`).
 */
@Composable
internal fun CodeGridView(block: CodeGridBlock, context: BlockContext) {
    val theme = context.theme

    HiddenFromRecents()

    val codes = theme.metrics.codes
    val columns = theme.codesColumns.coerceAtLeast(Stylesheet.Codes.LEAST_COLUMNS)
    val size = theme.codesFontSize
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    val style =
        theme
            .body(size, theme.colors.text, family = FontFamily.Monospace)
            .copy(
                letterSpacing = theme.codesLetterSpacing.em,
                textAlign = TextAlign.Center,
                fontFeatureSettings = "tnum",
            )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Column(
            Modifier.fillMaxWidth()
                .background(theme.colors.surface2, shape)
                .border(Stylesheet.HAIRLINE.dp, theme.colors.line, shape)
                .semantics { contentDescription = block.accessibilityLabel }
                .padding(
                    horizontal = theme.codesPaddingInline.dp,
                    vertical = theme.codesPaddingBlock.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(codes.rowGap.dp),
        ) {
            for (line in block.codes.chunked(columns)) {
                Row(horizontalArrangement = Arrangement.spacedBy(codes.columnGap.dp)) {
                    for (code in line) {
                        BasicText(
                            code,
                            Modifier.weight(1f),
                            style = style,
                            maxLines = Stylesheet.Codes.LINES,
                            softWrap = false,
                            autoSize =
                                TextAutoSize.StepBased(
                                    minFontSize = (size * Stylesheet.Codes.LEAST_SCALE).sp,
                                    maxFontSize = size.sp,
                                ),
                        )
                    }

                    // A short last line keeps its codes in their columns.
                    repeat(columns - line.size) { Box(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Blocks that belong together inside a form (`.hp-group`), below a rule after another group. */
@Composable
internal fun GroupView(block: GroupBlock, context: BlockContext) {
    val line = context.theme.colors.line

    Column(
        Modifier.fillMaxWidth()
            .drawBehind {
                if (block.ruled) {
                    drawLine(
                        line,
                        Offset(0f, 0f),
                        Offset(size.width, 0f),
                        Stylesheet.HAIRLINE.dp.toPx(),
                    )
                }
            }
            .padding(top = if (block.ruled) Stylesheet.Group.RULE_GAP.dp else 0.dp),
        verticalArrangement = Arrangement.spacedBy(Stylesheet.Group.GAP.dp),
    ) {
        for (inner in block.blocks) {
            BlockView(inner, context)
        }
    }
}

/** A numbered step's heading (`.hp-step`): the number in a tinted ring, then the title. */
@Composable
internal fun StepView(number: Int, title: String, context: BlockContext) {
    val theme = context.theme
    val colors = theme.colors

    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.Step.GAP.dp),
    ) {
        Box(
            Modifier.size(scaled(Stylesheet.Step.BADGE_SIZE))
                .background(colors.tint, CircleShape)
                .border(Stylesheet.HAIRLINE.dp, colors.tintStrong, CircleShape)
                .clearAndSetSemantics {},
            contentAlignment = Alignment.Center,
        ) {
            BasicText(
                number.toString(),
                style =
                    theme.body(
                        Stylesheet.Step.BADGE_FONT_SIZE.toDouble(),
                        colors.link,
                        Stylesheet.Weight.BOLD,
                    ),
            )
        }
        WholeWordsText(
            title,
            modifier = Modifier.weight(1f).semantics { heading() },
            style =
                theme.body(
                    Stylesheet.Step.FONT_SIZE.toDouble(),
                    colors.text,
                    Stylesheet.Weight.STRONG,
                ),
        )
    }
}

/** A message inside the form rather than in the screen's alert slot, drawn as an alert. */
@Composable
internal fun NoticeView(message: FormMessage, context: BlockContext) {
    AlertView(context.theme, message)
}
