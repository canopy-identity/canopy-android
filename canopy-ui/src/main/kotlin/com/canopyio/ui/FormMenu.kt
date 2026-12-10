package com.canopyio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.popup
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/**
 * The form's own menu, as the kit draws `.hp-menu__list`: a panel in the card's surface with a
 * border, the panel radius and a soft shadow, its items padded with the control radius, a pressed
 * item on the second surface, an item that ends or removes something in the error color. It opens
 * under what opened it and flips above it where there is no room below, stays inside the window,
 * and closes on a tap outside it, on Back and after a choice. A row's menu lines its end edge up
 * with the toggle's; a select's list starts at its field and is as wide as it.
 */
internal object FormMenu {
    /** One item: one that ends or removes something is drawn in the theme's error color. */
    data class Item(val label: String, val danger: Boolean = false, val enabled: Boolean = true)

    /** Which edge of what opened it the menu lines up with. */
    enum class Edge {
        /** The end edge, as `.hp-menu__list{inset-inline-end:0}` sets a row's menu. */
        END,
        /** The start edge, as a select's list opens under its field. */
        START,
    }

    /**
     * Where the menu stands, in the window's pixels: lined up with `anchor`'s `edge` (the start
     * edge is the left in a left-to-right language and the right in a right-to-left one), `gap`
     * below it, or `gap` above it when it does not fit below, and moved inside `bounds` (the window
     * less the system bars, the cutout and the keyboard) where it would cross an edge.
     */
    fun place(
        anchor: IntRect,
        bounds: IntRect,
        menu: IntSize,
        gap: Int,
        edge: Edge,
        direction: LayoutDirection,
    ): IntOffset {
        val alignsLeft = (edge == Edge.START) == (direction == LayoutDirection.Ltr)
        val x = if (alignsLeft) anchor.left else anchor.right - menu.width
        val below = anchor.bottom + gap
        val above = anchor.top - gap - menu.height
        val y = if (below + menu.height <= bounds.bottom || above < bounds.top) below else above

        return IntOffset(
            x.coerceIn(bounds.left, (bounds.right - menu.width).coerceAtLeast(bounds.left)),
            y.coerceIn(bounds.top, (bounds.bottom - menu.height).coerceAtLeast(bounds.top)),
        )
    }

    /** What a screen reader hears of the menu: its title, then each item with its place in it. */
    data class Spoken(val title: String, val items: List<SpokenItem>)

    /** One item as a screen reader hears it: its words, its place, and whether it can be chosen. */
    data class SpokenItem(val label: String, val index: Int, val count: Int, val enabled: Boolean)

    fun spoken(title: String, items: List<Item>): Spoken =
        Spoken(
            title,
            items.mapIndexed { index, item ->
                SpokenItem(item.label, index, items.size, item.enabled)
            },
        )

    /**
     * The menu, while `open`: `items` in a panel placed against what opened it. `safe` is how far
     * the window's edges are covered (the system bars, the cutout and the keyboard), in pixels.
     * `width` is the field's width for a select's list; a row's menu is as wide as its words, at
     * least the kit's minimum.
     */
    @Composable
    fun Panel(
        theme: ResolvedTheme,
        title: String,
        items: List<Item>,
        edge: Edge,
        safe: IntRect,
        width: Dp?,
        dismiss: () -> Unit,
        chosen: (Int) -> Unit,
    ) {
        val gap = with(LocalDensity.current) { Stylesheet.Menu.GAP.dp.roundToPx() }
        val placement = remember(edge, safe, gap) { Placement(edge, safe, gap) }
        val spoken = spoken(title, items)
        val colors = theme.colors
        val shape = RoundedCornerShape(theme.radius.panel.dp)
        val shadow = Color.Black.copy(alpha = Stylesheet.Menu.SHADOW_OPACITY)

        Popup(
            popupPositionProvider = placement,
            onDismissRequest = dismiss,
            properties = PopupProperties(focusable = true),
        ) {
            Column(
                Modifier.then(
                        if (width != null) Modifier.width(width)
                        else
                            Modifier.widthIn(min = Stylesheet.Menu.MIN_WIDTH.dp)
                                .width(IntrinsicSize.Max)
                    )
                    .padding(bottom = Stylesheet.Menu.SHADOW_Y.dp / 2)
                    .shadow(
                        (Stylesheet.Menu.SHADOW_BLUR / 2).dp,
                        shape,
                        ambientColor = shadow,
                        spotColor = shadow,
                    )
                    .background(colors.surface, shape)
                    .border(Stylesheet.Menu.BORDER_WIDTH.dp, colors.line, shape)
                    .padding(Stylesheet.Menu.PADDING.dp)
                    .verticalScroll(rememberScrollState())
                    .semantics {
                        paneTitle = spoken.title
                        popup()
                        collectionInfo = CollectionInfo(rowCount = items.size, columnCount = 1)
                    }
            ) {
                items.forEachIndexed { index, item ->
                    ItemView(theme, item, spoken.items[index]) {
                        dismiss()
                        chosen(index)
                    }
                }
            }
        }
    }

    /** One item (`.hp-menu__item`), on the second surface while pressed. */
    @Composable
    private fun ItemView(theme: ResolvedTheme, item: Item, spoken: SpokenItem, choose: () -> Unit) {
        val interaction = remember { MutableInteractionSource() }
        val pressed by interaction.collectIsPressedAsState()
        val shape = RoundedCornerShape(theme.radius.control.dp)
        val color = if (item.danger) theme.colors.error else theme.colors.text

        BasicText(
            item.label,
            Modifier.fillMaxWidth()
                .background(if (pressed) theme.colors.surface2 else Color.Transparent, shape)
                .clickable(
                    interactionSource = interaction,
                    indication = null,
                    enabled = item.enabled,
                    role = Role.Button,
                    onClick = choose,
                )
                .padding(
                    horizontal = Stylesheet.Menu.ITEM_PADDING_INLINE.dp,
                    vertical = Stylesheet.Menu.ITEM_PADDING_BLOCK.dp,
                )
                .clearAndSetSemantics {
                    contentDescription = spoken.label
                    role = Role.Button
                    collectionItemInfo =
                        CollectionItemInfo(
                            rowIndex = spoken.index,
                            rowSpan = 1,
                            columnIndex = 0,
                            columnSpan = 1,
                        )

                    if (spoken.enabled) {
                        onClick {
                            choose()
                            true
                        }
                    } else {
                        disabled()
                    }
                },
            style =
                theme
                    .body(
                        Stylesheet.Menu.ITEM_FONT_SIZE,
                        if (item.enabled) color
                        else color.copy(alpha = Stylesheet.Button.DISABLED_OPACITY),
                    )
                    .copy(textAlign = TextAlign.Start),
        )
    }

    /** How far the system bars, the cutout and the keyboard cover the window's edges, in pixels. */
    @Composable
    fun safeArea(): IntRect {
        val density = LocalDensity.current
        val direction = LocalLayoutDirection.current
        val insets = WindowInsets.safeDrawing

        return IntRect(
            insets.getLeft(density, direction),
            insets.getTop(density),
            insets.getRight(density, direction),
            insets.getBottom(density),
        )
    }

    /** Places the panel with [place], inside the window less what covers its edges. */
    private class Placement(val edge: Edge, val safe: IntRect, val gap: Int) :
        PopupPositionProvider {
        override fun calculatePosition(
            anchorBounds: IntRect,
            windowSize: IntSize,
            layoutDirection: LayoutDirection,
            popupContentSize: IntSize,
        ): IntOffset =
            place(
                anchorBounds,
                IntRect(
                    safe.left,
                    safe.top,
                    windowSize.width - safe.right,
                    windowSize.height - safe.bottom,
                ),
                popupContentSize,
                gap,
                edge,
                layoutDirection,
            )
    }
}
