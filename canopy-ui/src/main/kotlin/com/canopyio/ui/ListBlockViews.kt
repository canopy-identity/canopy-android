package com.canopyio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** A panel: `fill` inside a hairline `line`, rounded `radius`. */
internal fun Modifier.formPanel(fill: Color, line: Color, radius: Float): Modifier {
    val shape = RoundedCornerShape(radius.dp)

    return background(fill, shape).border(Stylesheet.HAIRLINE.dp, line, shape)
}

/**
 * Whether the reader's text size is one of the largest, where a row's action goes under its words
 * and a list's footer and the save bar stack, as iOS lays them out at its accessibility sizes.
 */
@Composable
internal fun largeText(): Boolean = LocalDensity.current.fontScale >= Stylesheet.LARGE_TEXT_SCALE

/**
 * The way back above a change screen's heading (`.hp-back`): the back arrow and the words in the
 * link color, on the start side.
 */
@Composable
internal fun BackLinkView(
    theme: ResolvedTheme,
    link: LinkBlock,
    perform: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val color = theme.colors.link

    Row(modifier.fillMaxWidth()) {
        Row(
            Modifier.clickable(role = Role.Button) { perform(link.action) }
                .clearAndSetSemantics {
                    contentDescription = link.accessibilityLabel
                    role = Role.Button
                },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Stylesheet.Back.GAP.dp),
        ) {
            StrokedMark(
                FormIcons.shapes(FormIcon.BACK),
                scaled(Stylesheet.Back.ICON_SIZE),
                color,
                mirrored = FormIcons.mirrors(FormIcon.BACK),
            )
            BasicText(
                link.label,
                style =
                    theme.body(
                        Stylesheet.Back.FONT_SIZE.toDouble(),
                        color,
                        Stylesheet.Weight.SEMIBOLD,
                    ),
            )
        }
    }
}

/**
 * The tabs between sibling screens (`.hp-tabs`): equal tabs in a panel, the current one raised on
 * the card's surface.
 */
@Composable
internal fun TabsBlockView(
    theme: ResolvedTheme,
    block: TabsBlock,
    perform: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = theme.metrics.tabs

    Row(
        modifier
            .fillMaxWidth()
            .formPanel(theme.colors.surface2, theme.colors.line, theme.radius.panel)
            .semantics { contentDescription = block.accessibilityLabel }
            .padding(tabs.padding.dp),
        horizontalArrangement = Arrangement.spacedBy(tabs.gap.dp),
    ) {
        for (tab in block.tabs) {
            Box(Modifier.weight(1f)) { TabView(theme, tab, perform) }
        }
    }
}

@Composable
private fun TabView(theme: ResolvedTheme, tab: TabsBlock.Tab, perform: (FormAction) -> Unit) {
    val tabs = theme.metrics.tabs
    val shape = RoundedCornerShape(theme.radius.control.dp)
    val color = if (tab.current) theme.colors.text else theme.colors.textMuted

    Row(
        Modifier.fillMaxWidth()
            .heightIn(min = scaled(tabs.minHeight))
            .then(
                if (tab.current) {
                    Modifier.shadow(
                            (Stylesheet.Tabs.SHADOW_BLUR / 2).dp,
                            shape,
                            ambientColor = Color.Black.copy(alpha = Stylesheet.Tabs.SHADOW_OPACITY),
                            spotColor = Color.Black.copy(alpha = Stylesheet.Tabs.SHADOW_OPACITY),
                        )
                        .background(theme.colors.surface, shape)
                } else {
                    Modifier
                }
            )
            .clickable(role = Role.Tab) { perform(tab.action) }
            .clearAndSetSemantics {
                contentDescription = tab.label
                role = Role.Tab
                selected = tab.current
            }
            .padding(
                horizontal = Stylesheet.Tabs.PADDING_INLINE.dp,
                vertical = Stylesheet.Tabs.PADDING_BLOCK.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement =
            Arrangement.spacedBy(Stylesheet.Tabs.ICON_GAP.dp, Alignment.CenterHorizontally),
    ) {
        StrokedMark(FormIcons.shapes(tab.icon), scaled(Stylesheet.Tabs.ICON_SIZE), color)
        WholeWordsText(
            tab.label,
            theme.body(tabs.fontSize, color, tabs.fontWeight),
            Modifier.weight(1f, fill = false),
            oneLine = true,
        )
    }
}

/** A pill beside a title (`.hp-badge`): in the link color on its tint, or amber for a warning. */
@Composable
internal fun BadgeView(theme: ResolvedTheme, badge: BadgeBlock) {
    val colors = theme.colors
    val (fill, ink, edge) =
        if (badge.tone == BadgeBlock.Tone.WARNING) {
            Triple(colors.amber.tint, colors.amber.ink, colors.amber.line)
        } else {
            Triple(colors.tint, colors.link, colors.tintStrong)
        }

    BasicText(
        badge.text,
        Modifier.background(fill, CircleShape)
            .border(Stylesheet.HAIRLINE.dp, edge, CircleShape)
            .padding(
                horizontal = Stylesheet.Badge.PADDING_INLINE.dp,
                vertical = Stylesheet.Badge.PADDING_BLOCK.dp,
            ),
        style = theme.body(Stylesheet.Badge.FONT_SIZE.toDouble(), ink, Stylesheet.Weight.SEMIBOLD),
        maxLines = 1,
    )
}

/**
 * A title and the badges after it, as a wrapping flex line lays them out
 * (`.hp-row__title{display:flex;gap:8px;flex-wrap:wrap}`): on one line while they fit, else the
 * badges under the title, `gap` apart either way.
 */
@Composable
private fun TitleWithBadges(
    theme: ResolvedTheme,
    badges: List<BadgeBlock>,
    gap: Float,
    title: @Composable () -> Unit,
) {
    if (badges.isEmpty()) {
        title()

        return
    }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(gap.dp),
        verticalArrangement = Arrangement.spacedBy(gap.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        title()

        for (badge in badges) {
            BadgeView(theme, badge)
        }
    }
}

/**
 * A titled section of a settings screen (`.hp-section`): the icon, the title and its badge, the
 * line saying what it holds set in line with the title, then its blocks.
 */
@Composable
internal fun SectionBlockView(block: SectionBlock, context: BlockContext) {
    val theme = context.theme

    Column(
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Stylesheet.Section.GAP.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Stylesheet.Section.DETAIL_GAP.dp)) {
            TitleWithBadges(theme, listOfNotNull(block.badge), Stylesheet.Section.TITLE_GAP) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Stylesheet.Section.TITLE_GAP.dp),
                ) {
                    block.icon?.let {
                        StrokedMark(
                            FormIcons.shapes(it),
                            scaled(Stylesheet.Section.ICON_SIZE),
                            theme.colors.link,
                            mirrored = FormIcons.mirrors(it),
                        )
                    }

                    WholeWordsText(
                        block.title,
                        modifier = Modifier.weight(1f, fill = false).semantics { heading() },
                        style =
                            theme.body(
                                Stylesheet.Section.TITLE_FONT_SIZE.toDouble(),
                                theme.colors.text,
                                Stylesheet.Weight.BOLD,
                                family = theme.headingFont,
                            ),
                    )
                }
            }

            block.detail?.let {
                DetailLineView(
                    theme,
                    it,
                    Modifier.padding(
                        start = if (block.icon == null) 0.dp else Stylesheet.Section.DETAIL_INSET.dp
                    ),
                )
            }
        }

        BlockColumn(block.blocks, context)
    }
}

/** A muted line under what a section holds (`.hp-section__detail`). */
@Composable
internal fun DetailLineView(theme: ResolvedTheme, text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier,
        style =
            theme.body(
                Stylesheet.Section.DETAIL_FONT_SIZE.toDouble(),
                theme.colors.textMuted,
                lineHeight = Stylesheet.Section.DETAIL_LINE_HEIGHT,
            ),
    )
}

/**
 * A section's own button, drawn small (`sectionButton`): inside a list's footer a danger button is
 * outlined rather than filled.
 */
@Composable
internal fun SectionButtonView(
    theme: ResolvedTheme,
    button: SectionButton,
    perform: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
    inFooter: Boolean = false,
    stretched: Boolean = false,
) {
    val style =
        when (button.style) {
            SectionButtonStyle.PRIMARY -> ButtonStyle.PRIMARY
            SectionButtonStyle.SECONDARY -> ButtonStyle.SECONDARY
            SectionButtonStyle.DANGER ->
                if (inFooter) ButtonStyle.DANGER_OUTLINE else ButtonStyle.DANGER
        }

    ButtonView(
        theme,
        ButtonBlock(
            label = button.label,
            action = button.action,
            style = style,
            isMain = false,
            icon = button.icon,
            accessibilityLabel = button.label,
        ),
        perform,
        modifier,
        small = true,
        stretched = stretched,
    )
}

/**
 * Rows in one bordered list (`.hp-rows`), a line between each two, ending in the footer when there
 * is one.
 */
@Composable
internal fun RowsBlockView(theme: ResolvedTheme, block: RowsBlock, perform: (FormAction) -> Unit) {
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    val line = theme.colors.line

    Column(
        Modifier.fillMaxWidth()
            .background(theme.colors.surface, shape)
            .border(Stylesheet.HAIRLINE.dp, line, shape)
            .clip(shape)
    ) {
        block.rows.forEachIndexed { index, row ->
            ListRowView(theme, row, perform, Modifier.topRule(index > 0, line))
        }

        block.footer
            ?.takeIf { RowsFooterLayout.drawn(it, theme.width) }
            ?.let { RowsFooterView(theme, it, perform, Modifier.topRule(true, line)) }
    }
}

/** A hairline along the top edge, between two rows. */
private fun Modifier.topRule(drawn: Boolean, color: Color): Modifier =
    if (!drawn) this
    else
        drawBehind {
            drawLine(color, Offset.Zero, Offset(size.width, 0f), Stylesheet.HAIRLINE.dp.toPx())
        }

/**
 * One row (`.hp-row`): the icon tile, the title with its badges and the detail under it, and the
 * row's action at the end. At the largest text sizes the action goes under the words.
 */
@Composable
internal fun ListRowView(
    theme: ResolvedTheme,
    row: ListRow,
    perform: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val padded =
        modifier
            .fillMaxWidth()
            .padding(
                start = Stylesheet.Rows.PADDING_LEADING.dp,
                end = Stylesheet.Rows.PADDING_TRAILING.dp,
                top = Stylesheet.Rows.PADDING_BLOCK.dp,
                bottom = Stylesheet.Rows.PADDING_BLOCK.dp,
            )

    if (largeText()) {
        Column(padded, verticalArrangement = Arrangement.spacedBy(Stylesheet.Rows.ROW_GAP.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Stylesheet.Rows.COLUMN_GAP.dp),
            ) {
                RowMarkView(theme, row.mark)
                RowWords(theme, row, Modifier.weight(1f))
            }

            RowActionView(theme, row.action, perform)
        }
    } else {
        Row(
            padded,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Stylesheet.Rows.COLUMN_GAP.dp),
        ) {
            RowMarkView(theme, row.mark)
            RowWords(theme, row, Modifier.weight(1f))
            RowActionView(theme, row.action, perform)
        }
    }
}

/** The tile at a row's start (`.hp-row__icon`): an icon, or a provider's mark. */
@Composable
private fun RowMarkView(theme: ResolvedTheme, mark: RowMark?) {
    mark ?: return

    val glyph = scaled(Stylesheet.Rows.ICON_GLYPH)

    Box(
        Modifier.size(scaled(Stylesheet.Rows.ICON_SIZE))
            .formPanel(theme.colors.surface3, theme.colors.line, theme.radius.icon)
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        when (mark) {
            is RowMark.Icon ->
                StrokedMark(
                    FormIcons.shapes(mark.icon),
                    glyph,
                    theme.colors.textMuted,
                    mirrored = FormIcons.mirrors(mark.icon),
                )
            is RowMark.Provider -> ProviderMarkView(mark.mark, glyph, theme.colors.text)
        }
    }
}

/** A row's title with its badges, and the detail under it, read as one. */
@Composable
private fun RowWords(theme: ResolvedTheme, row: ListRow, modifier: Modifier) {
    Column(
        modifier.semantics(mergeDescendants = true) {},
        verticalArrangement = Arrangement.spacedBy(Stylesheet.Rows.DETAIL_GAP.dp),
    ) {
        TitleWithBadges(theme, row.badges, Stylesheet.Rows.TITLE_GAP) {
            BasicText(
                row.title,
                style =
                    theme.body(
                        Stylesheet.Rows.TITLE_FONT_SIZE.toDouble(),
                        theme.colors.text,
                        Stylesheet.Weight.SEMIBOLD,
                    ),
            )
        }

        row.detail?.let {
            BasicText(
                it,
                style =
                    theme.body(
                        Stylesheet.Rows.DETAIL_FONT_SIZE.toDouble(),
                        theme.colors.textMuted,
                        lineHeight = Stylesheet.Rows.DETAIL_LINE_HEIGHT,
                    ),
            )
        }
    }
}

/** What stands at a row's end: a small button, a quiet text action, or the "⋯" menu. */
@Composable
private fun RowActionView(theme: ResolvedTheme, action: RowAction?, perform: (FormAction) -> Unit) {
    when (action) {
        is RowAction.Button ->
            ButtonView(
                theme,
                ButtonBlock(
                    label = action.label,
                    action = action.action,
                    style = ButtonStyle.SECONDARY,
                    isMain = false,
                    accessibilityLabel = action.label,
                ),
                perform,
                small = true,
            )
        is RowAction.Link ->
            BasicText(
                action.label,
                Modifier.clickable(role = Role.Button) { perform(action.action) }
                    .padding(
                        horizontal = Stylesheet.Rows.LINK_PADDING_INLINE.dp,
                        vertical = Stylesheet.Rows.LINK_PADDING_BLOCK.dp,
                    ),
                style =
                    theme.body(
                        Stylesheet.Rows.LINK_FONT_SIZE.toDouble(),
                        theme.colors.link,
                        Stylesheet.Weight.SEMIBOLD,
                    ),
            )
        is RowAction.Menu -> RowMenuView(theme, action.label, action.items, perform)
        null -> Unit
    }
}

/**
 * A row's "⋯" menu (`.hp-menu`), drawn with the form's own popup: an item that ends or removes
 * something is red, and one that acts cannot be chosen while a request is out.
 */
@Composable
internal fun RowMenuView(
    theme: ResolvedTheme,
    label: String,
    items: List<MenuItem>,
    perform: (FormAction) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val lit = open || pressed
    val safe = FormMenu.safeArea()

    Box(
        Modifier.size(scaled(Stylesheet.Rows.MENU_SIZE))
            // `.hp-menu__toggle:hover,.hp-menu[open]>.hp-menu__toggle{background:var(--_hp-surface-2)}`
            .background(
                if (lit) theme.colors.surface2 else Color.Transparent,
                RoundedCornerShape(theme.radius.control.dp),
            )
            .clickable(interactionSource = interaction, indication = null, role = Role.Button) {
                open = true
            }
            .clearAndSetSemantics {
                contentDescription = label
                role = Role.DropdownList

                if (open) {
                    collapse {
                        open = false
                        true
                    }
                } else {
                    expand {
                        open = true
                        true
                    }
                }

                onClick {
                    open = true
                    true
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (open) {
            FormMenu.Panel(
                theme,
                label,
                items.map { FormMenu.Item(it.label, it.danger, !it.disabled) },
                FormMenu.Edge.END,
                safe,
                width = null,
                dismiss = { open = false },
            ) {
                perform(items[it].action)
            }
        }

        StrokedMark(
            FormIcons.shapes(FormIcon.MORE),
            scaled(Stylesheet.Rows.MENU_GLYPH),
            if (lit) theme.colors.text else theme.colors.textMuted,
        )
    }
}

/**
 * A list's footer (`.hp-rows__foot`): the note with its counts bold, and the section's buttons at
 * the end; on a narrow screen the note hides and the buttons run the full width.
 */
@Composable
internal fun RowsFooterView(
    theme: ResolvedTheme,
    footer: RowsFooter,
    perform: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
) {
    val narrow = theme.width < Stylesheet.Rows.NARROW_BELOW
    val stacked = narrow || largeText()
    val padded =
        modifier
            .fillMaxWidth()
            .heightIn(min = Stylesheet.Rows.FOOT_MIN_HEIGHT.dp)
            .background(theme.colors.surface)
            .background(
                theme.colors.surface2.copy(
                    alpha = theme.colors.surface2.alpha * Stylesheet.Rows.FOOT_PANEL_SHARE
                )
            )
            .padding(
                start =
                    if (narrow) Stylesheet.Rows.NARROW_FOOT_PADDING_INLINE.dp
                    else Stylesheet.Rows.FOOT_PADDING_LEADING.dp,
                end =
                    if (narrow) Stylesheet.Rows.NARROW_FOOT_PADDING_INLINE.dp
                    else Stylesheet.Rows.FOOT_PADDING_TRAILING.dp,
                top =
                    if (narrow) Stylesheet.Rows.NARROW_FOOT_PADDING_BLOCK.dp
                    else Stylesheet.Rows.FOOT_PADDING_BLOCK.dp,
                bottom =
                    if (narrow) Stylesheet.Rows.NARROW_FOOT_PADDING_BLOCK.dp
                    else Stylesheet.Rows.FOOT_PADDING_BLOCK.dp,
            )

    if (stacked) {
        Column(
            padded,
            // `.hp-rows__foot{align-items:center}`: what it holds stands in the middle of its
            // height.
            verticalArrangement =
                Arrangement.spacedBy(Stylesheet.Rows.FOOT_ROW_GAP.dp, Alignment.CenterVertically),
        ) {
            if (!narrow) {
                FooterNote(theme, footer, Modifier.fillMaxWidth())
            }

            FooterActions(theme, footer, perform, stretched = narrow)
        }
    } else {
        Row(
            padded,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Stylesheet.Rows.FOOT_COLUMN_GAP.dp),
        ) {
            FooterNote(theme, footer, Modifier.weight(1f))
            FooterActions(theme, footer, perform, stretched = false)
        }
    }
}

/** A footer's note, each count bold in the second text color. */
@Composable
private fun FooterNote(theme: ResolvedTheme, footer: RowsFooter, modifier: Modifier) {
    val size = Stylesheet.Rows.NOTE_FONT_SIZE.toDouble()
    val plain =
        theme.body(size, theme.colors.textMuted, lineHeight = Stylesheet.Rows.NOTE_LINE_HEIGHT)
    val text = buildAnnotatedString {
        for (run in footer.note) {
            if (run.bold) {
                withStyle(
                    SpanStyle(
                        color = theme.colors.textSecondary,
                        fontWeight = ResolvedTheme.weight(Stylesheet.Weight.SEMIBOLD),
                    )
                ) {
                    append(run.text)
                }
            } else {
                append(run.text)
            }
        }
    }

    BasicText(text, modifier, style = plain)
}

@Composable
private fun FooterActions(
    theme: ResolvedTheme,
    footer: RowsFooter,
    perform: (FormAction) -> Unit,
    stretched: Boolean,
) {
    if (footer.actions.isEmpty()) {
        return
    }

    Row(
        if (stretched) Modifier.fillMaxWidth() else Modifier,
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.Rows.ACTIONS_GAP.dp),
    ) {
        for (button in footer.actions) {
            SectionButtonView(
                theme,
                button,
                perform,
                if (stretched) Modifier.weight(1f) else Modifier,
                inFooter = true,
                stretched = stretched,
            )
        }
    }
}

/**
 * An empty list's placeholder (`.hp-empty`): the icon in its tile, the title, the line, and its
 * action, centred on the quiet panel.
 */
@Composable
internal fun EmptyStateBlockView(
    theme: ResolvedTheme,
    block: EmptyStateBlock,
    perform: (FormAction) -> Unit,
) {
    val state = Stylesheet.EmptyState

    Column(
        Modifier.fillMaxWidth()
            .formPanel(theme.colors.surface3, theme.colors.line, theme.radius.panel)
            .padding(horizontal = state.PADDING_INLINE.dp, vertical = state.PADDING_BLOCK.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(state.GAP.dp),
    ) {
        block.icon?.let {
            Box(
                Modifier.padding(bottom = state.ICON_GAP.dp)
                    .size(scaled(state.ICON_SIZE))
                    .formPanel(theme.colors.surface, theme.colors.line, theme.radius.icon)
                    .clearAndSetSemantics {},
                contentAlignment = Alignment.Center,
            ) {
                StrokedMark(
                    FormIcons.shapes(it),
                    scaled(state.ICON_GLYPH),
                    theme.colors.textMuted,
                    mirrored = FormIcons.mirrors(it),
                )
            }
        }

        BasicText(
            block.title,
            style =
                theme
                    .body(
                        state.TITLE_FONT_SIZE.toDouble(),
                        theme.colors.text,
                        Stylesheet.Weight.SEMIBOLD,
                    )
                    .copy(textAlign = TextAlign.Center),
        )

        block.detail?.let {
            BasicText(
                it,
                Modifier.widthIn(max = state.DETAIL_MAX_WIDTH.dp),
                style =
                    theme
                        .body(
                            state.DETAIL_FONT_SIZE.toDouble(),
                            theme.colors.textMuted,
                            lineHeight = state.DETAIL_LINE_HEIGHT,
                        )
                        .copy(textAlign = TextAlign.Center),
            )
        }

        block.action?.let {
            SectionButtonView(theme, it, perform, Modifier.padding(top = state.ACTIONS_GAP.dp))
        }
    }
}

/**
 * The foot of a form that saves several fields at once (`.hp-save-bar`): where the changes stand,
 * in amber while something is unsaved or saving, green once saved and red when refused, and Discard
 * and Save while there is something to save.
 */
@Composable
internal fun SaveBarBlockView(
    theme: ResolvedTheme,
    block: SaveBarBlock,
    perform: (FormAction) -> Unit,
) {
    val bar = Stylesheet.SaveBar
    val colors = theme.colors
    val pending = block.state == SaveBarBlock.State.UNSAVED || block.saving
    val fullWidth = theme.width < bar.FULL_WIDTH_BELOW || largeText()
    val (fill, edge) =
        when {
            pending -> colors.amber.tint to colors.amber.line
            block.state == SaveBarBlock.State.REFUSED -> colors.red.tint to colors.red.line
            else -> colors.surface2 to colors.line
        }
    val padded =
        Modifier.fillMaxWidth()
            .pinnedToRoom(
                pins = block.discard != null || block.save != null || block.saving,
                surface = colors.surface,
            )
            .heightIn(min = scaled(bar.MIN_HEIGHT))
            .formPanel(fill, edge, theme.radius.panel)
            .padding(
                start = bar.PADDING_LEADING.dp,
                end = bar.PADDING_TRAILING.dp,
                top = bar.PADDING_BLOCK.dp,
                bottom = bar.PADDING_BLOCK.dp,
            )

    if (fullWidth) {
        // `.hp-save-bar{align-items:center;min-height:54px}`: the note, and the buttons on their
        // own
        // line under it, stand in the middle of the bar's height.
        Column(
            padded,
            verticalArrangement = Arrangement.spacedBy(bar.ROW_GAP.dp, Alignment.CenterVertically),
        ) {
            SaveBarNote(theme, block, pending, Modifier.fillMaxWidth())
            SaveBarActions(theme, block, perform, stretched = true)
        }
    } else {
        Row(
            padded,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(bar.COLUMN_GAP.dp),
        ) {
            SaveBarNote(theme, block, pending, Modifier.weight(1f))
            SaveBarActions(theme, block, perform, stretched = false)
        }
    }
}

/**
 * While [pins], keeps the save bar in reach as the person edits: where its place in the form is
 * below the room the page shows (above the keyboard while it is up), it is drawn at the foot of
 * that room, as a sticky footer is. It stays in its place where it would take more than
 * [Stylesheet.SaveBar.PIN_MAX_SHARE] of the room, which then belongs to the field being typed in.
 * The page keeps the focused field above it.
 */
@Composable
private fun Modifier.pinnedToRoom(pins: Boolean, surface: Color): Modifier {
    val page = LocalRevealPage.current
    val gap = with(LocalDensity.current) { Stylesheet.SaveBar.PIN_GAP.dp.toPx() }
    var height by remember { mutableIntStateOf(0) }
    // The bar's foot in the scrolled column, which scrolling does not move.
    var foot by remember { mutableFloatStateOf(0f) }
    val kept = if (pins) pinnedKept(height, gap, page.room) else 0
    val pinned = kept > 0

    SideEffect { page.pinned = kept }

    DisposableEffect(page) { onDispose { page.pinned = 0 } }

    return onGloballyPositioned { bar ->
        height = bar.size.height

        val viewport = page.viewport?.takeIf { it.isAttached }

        if (viewport != null) {
            foot = viewport.localBoundingBoxOf(bar, false).bottom + (page.scroll?.value ?: 0)
        }
    }
        .graphicsLayer {
            translationY =
                if (pinned) -pinnedLift(foot - (page.scroll?.value ?: 0), page.room, gap) else 0f
        }
        // Around the pinned bar's corners and in the gap under it, the card's surface, not the
        // form scrolling past.
        .drawBehind {
            if (pinned) {
                drawRect(surface, Offset.Zero, Size(size.width, size.height + gap))
            }
        }
}

/**
 * The height, in pixels, kept at the foot of [room] for a pinned save bar [height] tall with its
 * [gap] under it, or 0 where it would take more than [Stylesheet.SaveBar.PIN_MAX_SHARE] of the room
 * and stays in its place.
 */
internal fun pinnedKept(height: Int, gap: Float, room: Int): Int =
    if (height > 0 && height + gap <= room * Stylesheet.SaveBar.PIN_MAX_SHARE) {
        (height + gap).roundToInt()
    } else {
        0
    }

/**
 * How far, in pixels, a pinned save bar whose place ends [foot] down the room is drawn above that
 * place: none while its place is in the [room] above the [gap], else up to the foot of the room.
 */
internal fun pinnedLift(foot: Float, room: Int, gap: Float): Float =
    (foot - (room - gap)).coerceAtLeast(0f)

@Composable
private fun SaveBarNote(
    theme: ResolvedTheme,
    block: SaveBarBlock,
    pending: Boolean,
    modifier: Modifier,
) {
    val bar = Stylesheet.SaveBar
    val colors = theme.colors
    val ink =
        when {
            pending -> colors.amber.ink
            block.state == SaveBarBlock.State.SAVED -> colors.green.accent
            block.state == SaveBarBlock.State.REFUSED -> colors.error
            else -> colors.textMuted
        }
    val strong = pending || block.state != SaveBarBlock.State.CLEAN

    Row(
        modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(bar.NOTE_GAP.dp),
    ) {
        when {
            pending ->
                Box(
                    Modifier.size(bar.DOT_SIZE.dp)
                        .background(colors.amber.accent, CircleShape)
                        .clearAndSetSemantics {}
                )
            block.state == SaveBarBlock.State.SAVED ->
                StrokedMark(FormIcons.shapes(FormIcon.SUCCESS), scaled(bar.ICON_SIZE), ink)
            block.state == SaveBarBlock.State.REFUSED ->
                StrokedMark(FormIcons.shapes(FormIcon.ERROR), scaled(bar.ICON_SIZE), ink)
        }

        BasicText(
            block.note,
            style =
                theme.body(
                    bar.FONT_SIZE.toDouble(),
                    ink,
                    if (strong) Stylesheet.Weight.SEMIBOLD else Stylesheet.Weight.REGULAR,
                ),
        )
    }
}

@Composable
private fun SaveBarActions(
    theme: ResolvedTheme,
    block: SaveBarBlock,
    perform: (FormAction) -> Unit,
    stretched: Boolean,
) {
    val buttons = listOfNotNull(block.discard, block.save)

    if (buttons.isEmpty()) {
        return
    }

    Row(
        if (stretched) Modifier.fillMaxWidth() else Modifier,
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.SaveBar.ACTIONS_GAP.dp),
    ) {
        for (button in buttons) {
            ButtonView(
                theme,
                button,
                perform,
                if (stretched) Modifier.weight(1f) else Modifier,
                small = true,
                stretched = stretched,
            )
        }
    }
}

/** Whether a list's footer is drawn at all. */
internal object RowsFooterLayout {
    /**
     * Whether `footer` has anything to show at `width` dp: below the narrow breakpoint the note
     * hides (`@media (max-width:479px){.hp-rows__note{display:none}}`), so a footer with no actions
     * holds nothing there, and neither it nor its top border is drawn.
     */
    fun drawn(footer: RowsFooter, width: Float): Boolean =
        footer.actions.isNotEmpty() ||
            (width >= Stylesheet.Rows.NARROW_BELOW && footer.note.isNotEmpty())
}
