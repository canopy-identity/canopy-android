package com.canopyio.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * Controls under a legend in a bordered panel, as `.hp-fieldset` draws "Verify it's you": the
 * legend stands in the top border, which breaks for it, the panel's ground begins at the legend's
 * middle, and what it holds stands `padding` inside, `gap` apart.
 */
@Composable
internal fun FieldsetBlockView(block: FieldsetBlock, context: BlockContext) {
    val theme = context.theme
    val inset = Stylesheet.Fieldset.PADDING
    val legendPadding = Stylesheet.Fieldset.LEGEND_PADDING
    var legend by remember { mutableStateOf(IntSize.Zero) }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val fill = theme.colors.surface3
    val line = theme.colors.line
    val radius = theme.radius.panel

    Column(
        Modifier.fillMaxWidth().drawBehind {
            val top = legend.height / 2f
            val box = Rect(0f, top, size.width, size.height)
            val corner = minOf(radius.dp.toPx(), box.width / 2, box.height / 2).coerceAtLeast(0f)
            val hairline = Stylesheet.HAIRLINE.dp.toPx()

            drawRoundRect(fill, box.topLeft, box.size, CornerRadius(corner))

            // The border, broken along the top edge where the legend stands, in reading order.
            val gapStart = (inset - legendPadding).dp.toPx()
            val start = gapStart.coerceAtLeast(corner)
            val end = (gapStart + legend.width).coerceAtMost(box.width - corner)
            val inner =
                Rect(
                    hairline / 2,
                    top + hairline / 2,
                    size.width - hairline / 2,
                    size.height - hairline / 2,
                )
            val outline =
                Path().apply {
                    addRoundRect(RoundRect(inner, CornerRadius(corner)))
                }

            drawPath(outline, line, style = Stroke(hairline))

            if (legend.width > 0) {
                val from = if (rtl) size.width - end else start
                val to = if (rtl) size.width - start else end

                // The legend's gap: the panel's ground over the border's top edge.
                drawRect(
                    fill,
                    Offset(from, top),
                    Size((to - from).coerceAtLeast(0f), hairline),
                )
            }
        }
    ) {
        BasicText(
            block.legend,
            Modifier.padding(start = (inset - legendPadding).dp)
                .onSizeChanged { legend = it }
                .padding(horizontal = legendPadding.dp)
                .semantics { heading() },
            style =
                theme.body(
                    Stylesheet.Fieldset.LEGEND_FONT_SIZE.toDouble(),
                    theme.colors.text,
                    Stylesheet.Weight.STRONG,
                ),
        )

        FieldsetColumn(block.blocks, context, Modifier.padding(inset.dp))
    }
}

/**
 * What a fieldset holds, `gap` apart, each hint its own margin further (`.hp-hint{margin-top}`).
 */
@Composable
private fun FieldsetColumn(blocks: List<Block>, context: BlockContext, modifier: Modifier) {
    val hintGap = context.theme.metrics.fields.hintGap.toFloat()

    Column(modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            val lead = if (block is Block.Hint) hintGap else 0f
            val top = (if (index == 0) 0f else Stylesheet.Fieldset.GAP) + lead

            Box(Modifier.fillMaxWidth().padding(top = top.dp)) { BlockView(block, context) }
        }
    }
}

/**
 * Several choices under one name, one chosen, as `.hp-choices` lists radio buttons: each the
 * button, then its words. A screen reader hears the group's name, then each choice as a radio
 * button that is selected when chosen.
 */
@Composable
internal fun RadioChoicesBlockView(
    theme: ResolvedTheme,
    block: RadioChoicesBlock,
    perform: (FormAction) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth()
            .alpha(if (block.disabled) Stylesheet.Button.DISABLED_OPACITY else Stylesheet.OPAQUE)
            .semantics { contentDescription = block.accessibilityLabel },
        verticalArrangement = Arrangement.spacedBy(Stylesheet.Radios.GAP.dp),
    ) {
        for (item in block.items) {
            Row(
                Modifier.fillMaxWidth()
                    .clickable(enabled = !block.disabled, role = Role.RadioButton) {
                        if (!item.selected) {
                            perform(item.action)
                        }
                    }
                    .clearAndSetSemantics {
                        contentDescription = item.text
                        role = Role.RadioButton
                        selected = item.selected

                        if (block.disabled) {
                            disabled()
                        }
                    },
                horizontalArrangement = Arrangement.spacedBy(Stylesheet.Radios.ITEM_GAP.dp),
            ) {
                RadioMark(theme, item.selected, Modifier.padding(top = Stylesheet.Radios.LIFT.dp))
                BasicText(
                    item.text,
                    Modifier.weight(1f),
                    style = theme.body(Stylesheet.Radios.FONT_SIZE.toDouble(), theme.colors.text),
                )
            }
        }
    }
}

/** The radio button itself: a ring, with a dot in the link color while chosen. */
@Composable
private fun RadioMark(theme: ResolvedTheme, chosen: Boolean, modifier: Modifier) {
    val colors = theme.colors
    val ring = if (chosen) colors.link else colors.fieldBorder

    Canvas(modifier.size(scaled(Stylesheet.Radios.SIZE))) {
        val edge = Stylesheet.Checkbox.EDGE.dp.toPx()
        val radius = size.minDimension / 2

        drawCircle(colors.fieldBackground, radius)
        drawCircle(ring, radius - edge / 2, style = Stroke(edge))

        if (chosen) {
            drawCircle(colors.link, radius * Stylesheet.Radios.DOT_SHARE)
        }
    }
}

/**
 * A large choice that leads onward, as `.hp-choice` draws it: the icon in its tile, the title and a
 * line about it, and the chevron, on a bordered panel that takes the link color's tint while
 * pressed (`.hp-choice:hover`).
 */
@Composable
internal fun ChoiceCardView(
    theme: ResolvedTheme,
    block: ChoiceBlock,
    perform: (FormAction) -> Unit,
) {
    val colors = theme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    val choice = Stylesheet.Choice

    Row(
        Modifier.fillMaxWidth()
            .background(if (pressed) colors.tint else colors.surface, shape)
            .border(Stylesheet.HAIRLINE.dp, if (pressed) colors.link else colors.fieldBorder, shape)
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                perform(block.action)
            }
            .clearAndSetSemantics {
                contentDescription = "${block.title}, ${block.detail}"
                role = Role.Button
            }
            .padding(choice.PADDING.dp),
        horizontalArrangement = Arrangement.spacedBy(choice.GAP.dp),
    ) {
        Box(
            Modifier.size(scaled(choice.ICON_SIZE))
                .formPanel(colors.tint, colors.tintStrong, theme.radius.panel),
            contentAlignment = Alignment.Center,
        ) {
            StrokedMark(
                FormIcons.shapes(block.icon),
                scaled(choice.ICON_GLYPH),
                colors.link,
                mirrored = FormIcons.mirrors(block.icon),
            )
        }

        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(choice.DETAIL_GAP.dp),
        ) {
            BasicText(
                block.title,
                style =
                    theme.body(theme.metrics.text.fontSize, colors.text, Stylesheet.Weight.STRONG),
            )
            BasicText(
                block.detail,
                style = theme.body(choice.DETAIL_FONT_SIZE.toDouble(), colors.textMuted),
            )
        }

        StrokedMark(
            FormIcons.CHEVRON_FORWARD,
            scaled(choice.CHEVRON_SIZE),
            colors.textMuted,
            Modifier.padding(top = choice.CHEVRON_LIFT.dp),
            mirrored = true,
        )
    }
}
