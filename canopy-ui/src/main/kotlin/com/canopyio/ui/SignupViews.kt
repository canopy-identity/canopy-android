package com.canopyio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * One of the Environment's sign-up fields, drawn as its control: a line or a number as a text
 * field, several lines, a dropdown or a checkbox.
 */
@Composable
internal fun SignupFieldView(block: SignupFieldBlock, context: BlockContext) {
    when (val control = block.control) {
        SignupFieldBlock.Control.Text,
        SignupFieldBlock.Control.Number ->
            FieldView(
                block.asField,
                code = false,
                context,
                count = block.count,
                shown = shown(block),
            )
        SignupFieldBlock.Control.LongText ->
            FieldView(
                block.asField,
                code = false,
                context,
                count = block.count,
                longText = true,
                shown = shown(block),
            )
        is SignupFieldBlock.Control.Dropdown -> ChoiceView(block, control, context)
        SignupFieldBlock.Control.Checkbox -> CheckboxView(block, context)
    }
}

/** What a read-only field shows: its answer, never what is typed. */
private fun shown(block: SignupFieldBlock): String? =
    if (block.readOnly) block.shown ?: "" else null

/** The field a line, a number or several lines are drawn as. */
internal val SignupFieldBlock.asField: FieldBlock
    get() =
        FieldBlock(
            key = key,
            role = role,
            label = label,
            hint = hint,
            note = note,
            error = error,
            optional = optional,
            readOnly = readOnly,
            disabled = disabled,
            maxLength = maxLength,
            locked = locked,
            submit = submit,
            accessibilityLabel = accessibilityLabel,
            accessibilityHint = accessibilityHint,
        )

/** Whether a sign-up field is typed into on one line, where Return moves on. */
internal val SignupFieldBlock.typed: Boolean
    get() = control == SignupFieldBlock.Control.Text || control == SignupFieldBlock.Control.Number

/**
 * Two fields side by side (`.hp-pair`), one under the other where the theme's compact layout draws
 * them in one column.
 */
@Composable
internal fun PairView(block: Block.Pair, context: BlockContext) {
    val theme = context.theme

    if (theme.fieldPairColumns < Stylesheet.Pair.COLUMNS) {
        Column(
            Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(theme.metrics.spacing.fieldGap.dp),
        ) {
            SignupFieldView(block.start, context)
            SignupFieldView(block.end, context)
        }
    } else {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(theme.metrics.fields.pairGap.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(Modifier.weight(1f)) { SignupFieldView(block.start, context) }
            Box(Modifier.weight(1f)) { SignupFieldView(block.end, context) }
        }
    }
}

/**
 * A dropdown in a field's frame (`selectField`): the choice made, or the placeholder in the muted
 * color, with the chevron on the end side. Pressing it lists the choices in the form's own menu.
 */
@Composable
private fun ChoiceView(
    block: SignupFieldBlock,
    control: SignupFieldBlock.Control.Dropdown,
    context: BlockContext,
) {
    val theme = context.theme
    val fields = theme.metrics.fields
    val value = context.fields[block.key]
    val chosen = control.choices.firstOrNull { it.value == value }
    val shown = chosen?.label ?: control.placeholder
    var focused by remember { mutableStateOf(false) }
    var listed by remember { mutableStateOf(false) }
    var boxWidth by remember { mutableStateOf(0) }
    val safe = FormMenu.safeArea()
    val density = LocalDensity.current
    val open = { listed = true }
    val reveal = remember { FieldReveal() }
    val page = LocalRevealPage.current
    val banner = page.banner
    val halo = with(density) { fields.focusHaloWidth.toFloat().dp.toPx() }

    LaunchedEffect(focused, block.error, page.room, banner) {
        if (focused) {
            reveal.reveal(page.room, banner, halo)
        }
    }

    Column(Modifier.fillMaxWidth().then(reveal.whole)) {
        FieldLabelLine(theme, block.label, block.optional)

        block.hint?.let { HintText(theme, it, Modifier.padding(top = fields.hintGap.dp)) }

        FieldBox(
            theme,
            focused = focused,
            refused = block.error != null,
            readOnly = false,
            modifier =
                Modifier.padding(top = fields.labelGap.dp)
                    .then(reveal.box)
                    .focusRequester(context.focus[block.key])
                    .onFocusChanged { focused = it.isFocused }
                    .onSizeChanged { boxWidth = it.width }
                    .clickable(enabled = !block.disabled, role = Role.DropdownList) { open() }
                    .clearAndSetSemantics {
                        contentDescription = block.accessibilityLabel
                        stateDescription = shown
                        role = Role.DropdownList
                        block.error?.let { error(it) }
                        onClick {
                            open()
                            true
                        }

                        if (block.disabled) {
                            disabled()
                        }
                    },
        ) {
            // The list opens under the box, from its start edge and as wide as it.
            if (listed) {
                FormMenu.Panel(
                    theme,
                    block.label,
                    control.choices.map { FormMenu.Item(it.label) },
                    FormMenu.Edge.START,
                    safe,
                    width = with(density) { boxWidth.toDp() },
                    dismiss = { listed = false },
                ) {
                    context.edit(block.key, control.choices[it].value)
                }
            }

            Row(
                Modifier.fillMaxWidth()
                    .padding(
                        horizontal = fields.paddingInline.dp,
                        vertical = fields.paddingBlock.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(fields.paddingInline.dp),
            ) {
                BasicText(
                    shown,
                    Modifier.weight(1f),
                    style =
                        theme.body(
                            fields.fontSize,
                            if (chosen == null) theme.colors.textMuted else theme.colors.text,
                            lineHeight = Stylesheet.NATURAL_LINE_HEIGHT,
                        ),
                    maxLines = Stylesheet.Field.CHOICE_LINES,
                )
                StrokedMark(
                    FormIcons.CHEVRON_DOWN,
                    scaled(Stylesheet.Field.CHEVRON_SIZE),
                    theme.colors.textMuted,
                )
            }
        }

        block.error?.let { FieldErrorLine(theme, it, reveal.error) }

        block.note?.let { HintText(theme, it, Modifier.padding(top = fields.hintGap.dp)) }
    }
}

/**
 * A box to tick and its label, as the web form's `checkbox` draws it: the box on the start side,
 * the label beside it with `[words](https://address)` drawn as links, the word that says it may be
 * left unticked, the hint under the label, and the refusal in a red panel around it all
 * (`.hp-check-wrap--error`).
 */
@Composable
private fun CheckboxView(block: SignupFieldBlock, context: BlockContext) {
    val theme = context.theme
    val checkbox = theme.metrics.checkbox
    val colors = theme.colors
    val checked =
        if (block.readOnly) block.shown == FormFields.TICKED else context.fields.checked(block.key)
    val refused = block.error != null
    val inactive = block.disabled || block.readOnly
    val toggle = {
        if (!inactive) {
            context.edit(block.key, if (checked) "" else FormFields.TICKED)
        }
    }
    val box = scaled(checkbox.size)
    val shape = RoundedCornerShape(theme.radius.control.dp)
    val relocation = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }

    LaunchedEffect(focused, block.error) {
        if (focused) {
            relocation.bringIntoView()
        }
    }

    Column(
        Modifier.fillMaxWidth()
            .bringIntoViewRequester(relocation)
            .then(
                if (refused) {
                    Modifier.background(colors.red.tint, shape)
                        .border(Stylesheet.HAIRLINE.dp, colors.error, shape)
                        .padding(Stylesheet.Checkbox.ERROR_PADDING.dp)
                } else {
                    Modifier
                }
            )
            .alpha(
                if (block.disabled && block.locked == null) Stylesheet.Button.DISABLED_OPACITY
                else Stylesheet.OPAQUE
            )
    ) {
        Row(
            Modifier.fillMaxWidth()
                .focusRequester(context.focus[block.key])
                .onFocusChanged { focused = it.isFocused }
                .clickable(enabled = !inactive, role = Role.Checkbox) { toggle() }
                .semantics(mergeDescendants = true) {
                    contentDescription = block.accessibilityLabel
                    toggleableState = ToggleableState(checked)
                    role = Role.Checkbox

                    if (inactive) {
                        disabled()
                    }

                    block.error?.let { error(it) }
                    block.accessibilityHint
                        ?.takeIf { block.error == null }
                        ?.let { stateDescription = it }
                },
            horizontalArrangement = Arrangement.spacedBy(checkbox.gap.dp),
        ) {
            CheckBoxMark(theme, checked, Modifier.padding(top = Stylesheet.Checkbox.LIFT.dp))
            CheckboxLabel(theme, block.label, block.optional)
        }

        block.hint?.let {
            HintText(
                theme,
                it,
                Modifier.padding(top = Stylesheet.Checkbox.HINT_GAP.dp)
                    .padding(start = box + checkbox.gap.dp),
            )
        }

        block.error?.let { FieldErrorLine(theme, it) }

        block.locked?.let {
            LockedLine(
                theme,
                it,
                Modifier.padding(top = theme.metrics.fields.hintGap.dp)
                    .padding(start = Stylesheet.Locked.CHECKBOX_INSET.dp),
            )
        }
    }
}

/**
 * The line under a field the person may not change, saying who may, after the lock
 * (`.hp-hint.hp-locked`).
 */
@Composable
internal fun LockedLine(theme: ResolvedTheme, text: String, modifier: Modifier = Modifier) {
    val color = theme.colors.textMuted

    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.Locked.GAP.dp),
    ) {
        StrokedMark(
            FormIcons.shapes(FormIcon.LOCK),
            scaled(Stylesheet.Locked.ICON_SIZE),
            color,
            Modifier.padding(top = Stylesheet.Locked.ICON_LIFT.dp),
        )
        BasicText(text, style = theme.body(theme.metrics.fields.hintFontSize, color))
    }
}

/**
 * The box itself, as the browser draws a checkbox the stylesheet colours (`.hp-check
 * input{accent-color}`): an edge in the field border's color, filled in the link color with a tick
 * while ticked.
 */
@Composable
private fun CheckBoxMark(theme: ResolvedTheme, checked: Boolean, modifier: Modifier) {
    val colors = theme.colors
    val size = scaled(theme.metrics.checkbox.size)
    val shape = RoundedCornerShape(Stylesheet.Checkbox.RADIUS.dp)

    Box(
        modifier
            .size(size)
            .then(
                if (checked) Modifier.background(colors.link, shape)
                else
                    Modifier.background(colors.fieldBackground, shape)
                        .border(Stylesheet.Checkbox.EDGE.dp, colors.fieldBorder, shape)
            )
            .clearAndSetSemantics {},
        contentAlignment = Alignment.Center,
    ) {
        if (checked) {
            StrokedMark(FormIcons.TICK, size, colors.buttonText)
        }
    }
}

/**
 * A checkbox's label: its words, any `[words](https://address)` as a link that opens in the
 * browser, and the word that says it may be left unticked.
 */
@Composable
private fun CheckboxLabel(theme: ResolvedTheme, label: String, optional: String?) {
    val checkbox = theme.metrics.checkbox
    val colors = theme.colors
    val links =
        TextLinkStyles(
            SpanStyle(
                color = colors.link,
                fontWeight = ResolvedTheme.weight(Stylesheet.Weight.SEMIBOLD),
                textDecoration = TextDecoration.Underline,
            )
        )
    val words = buildAnnotatedString {
        var from = 0

        for (match in LABEL_LINK.findAll(label)) {
            append(label.substring(from, match.range.first))

            val address = match.groupValues[2]

            if (opensLink(address)) {
                withLink(LinkAnnotation.Url(address, links)) { append(match.groupValues[1]) }
            } else {
                append(match.value)
            }

            from = match.range.last + 1
        }

        append(label.substring(from))

        if (optional != null) {
            append(" ")
            withStyle(SpanStyle(color = colors.textMuted)) { append(optional) }
        }
    }

    BasicText(words, style = theme.body(checkbox.fontSize, colors.text))
}

/** A line of help in the muted color (`.hp-hint`), which the control it belongs to reads. */
@Composable
internal fun HintText(theme: ResolvedTheme, text: String, modifier: Modifier = Modifier) {
    BasicText(
        text,
        modifier.clearAndSetSemantics {},
        style = theme.body(theme.metrics.fields.hintFontSize, theme.colors.textMuted),
    )
}

/**
 * The refusals of a screen with several, as `.hp-errors` draws them: a red panel, its title, and
 * each refusal as a link that moves focus to its field. It takes focus itself when the screen is
 * drawn with it.
 */
@Composable
internal fun ErrorSummaryView(block: ErrorSummaryBlock, context: BlockContext) {
    val theme = context.theme
    val alerts = theme.metrics.alerts
    val status = theme.colors.red
    val shape = RoundedCornerShape(theme.radius.panel.dp)

    Row(
        Modifier.fillMaxWidth()
            .focusRequester(context.summaryFocus)
            .focusable()
            .background(status.tint, shape)
            .border(Stylesheet.HAIRLINE.dp, status.line, shape)
            .padding(horizontal = alerts.paddingInline.dp, vertical = alerts.paddingBlock.dp)
    ) {
        StrokedMark(
            FormIcons.shapes(FormIcon.ERROR),
            scaled(alerts.iconSize),
            theme.colors.error,
            modifier = Modifier.padding(top = Stylesheet.Alert.ICON_LIFT.dp),
        )
        Spacer(Modifier.width(alerts.gap.dp))
        Column {
            WholeWordsText(
                block.title,
                modifier = Modifier.semantics { heading() },
                style =
                    theme.body(
                        alerts.fontSize,
                        status.ink,
                        alerts.titleFontWeight,
                        alerts.lineHeight,
                    ),
            )
            Column(
                Modifier.padding(top = Stylesheet.Alert.LIST_GAP.dp),
                verticalArrangement = Arrangement.spacedBy(Stylesheet.Alert.ITEM_GAP.dp),
            ) {
                for (item in block.items) {
                    Row {
                        // The list's marker, in the indent (`.hp-errors ul`).
                        BasicText(
                            ERROR_MARKER,
                            Modifier.width(Stylesheet.Alert.LIST_INDENT.dp).clearAndSetSemantics {},
                            style = theme.body(alerts.fontSize, status.ink),
                        )
                        BasicText(
                            item.text,
                            Modifier.clickable(role = Role.Button) {
                                context.perform(FormAction.Focus(item.field))
                            },
                            style =
                                theme
                                    .body(
                                        alerts.fontSize,
                                        status.ink,
                                        Stylesheet.Weight.SEMIBOLD,
                                        alerts.lineHeight,
                                    )
                                    .copy(textDecoration = TextDecoration.Underline),
                        )
                    }
                }
            }
        }
    }
}

/** The marker a refusal in the list stands after. */
private const val ERROR_MARKER = "•"

/**
 * Read-only label and value rows, such as what an invitation offers, as `.hp-sum` draws them: a
 * panel on the second surface, a rule between rows, the term muted in a column of its own and the
 * value in the text color. On a narrow screen (`@media(max-width:420px)`) the value stands under
 * its term.
 */
@Composable
internal fun SummaryView(theme: ResolvedTheme, block: SummaryBlock) {
    val colors = theme.colors
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    val stacked = theme.width < Stylesheet.Summary.STACK_BELOW
    val density = LocalDensity.current

    Column(
        Modifier.fillMaxWidth()
            .background(colors.surface2, shape)
            .border(Stylesheet.HAIRLINE.dp, colors.line, shape)
            .semantics { contentDescription = block.accessibilityLabel }
            .padding(
                horizontal = Stylesheet.Summary.PADDING_INLINE.dp,
                vertical = Stylesheet.Summary.PADDING_BLOCK.dp,
            )
    ) {
        block.items.forEachIndexed { index, item ->
            val rule =
                if (index == 0) Modifier
                else
                    Modifier.drawBehind {
                        val line = with(density) { Stylesheet.HAIRLINE.dp.toPx() }

                        drawRect(colors.line, Offset.Zero, Size(size.width, line))
                    }
            val term = theme.body(Stylesheet.Summary.TERM_FONT_SIZE.toDouble(), colors.textMuted)
            val value =
                theme.body(
                    Stylesheet.Summary.FONT_SIZE.toDouble(),
                    colors.text,
                    Stylesheet.Weight.SEMIBOLD,
                )
            val row =
                Modifier.fillMaxWidth()
                    .then(rule)
                    .padding(vertical = Stylesheet.Summary.ROW_PADDING.dp)
                    .semantics(mergeDescendants = true) {}

            if (stacked) {
                Column(
                    row,
                    verticalArrangement = Arrangement.spacedBy(Stylesheet.Summary.STACKED_GAP.dp),
                ) {
                    BasicText(item.term, style = term)
                    BasicText(item.value, style = value)
                }
            } else {
                Row(
                    row,
                    horizontalArrangement = Arrangement.spacedBy(Stylesheet.Summary.COLUMN_GAP.dp),
                ) {
                    BasicText(
                        item.term,
                        Modifier.width(scaled(Stylesheet.Summary.TERM_WIDTH))
                            .padding(top = Stylesheet.Summary.TERM_LIFT.dp),
                        style = term,
                    )
                    BasicText(item.value, Modifier.weight(1f), style = value)
                }
            }
        }
    }
}

/**
 * Who is signed in, as `.hp-who` draws it: a boxed line with its icon, in the success tint when it
 * is the right person, and the link after it (such as Sign out) on the same line where it fits,
 * else under it.
 */
@Composable
internal fun WhoLineView(theme: ResolvedTheme, block: WhoLineBlock, perform: (FormAction) -> Unit) {
    val colors = theme.colors
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    val size = Stylesheet.Who.FONT_SIZE.toDouble()

    Row(
        Modifier.fillMaxWidth()
            .background(if (block.ok) colors.green.tint else colors.surface, shape)
            .border(Stylesheet.HAIRLINE.dp, if (block.ok) colors.green.line else colors.line, shape)
            .padding(
                horizontal = Stylesheet.Who.PADDING_INLINE.dp,
                vertical = Stylesheet.Who.PADDING_BLOCK.dp,
            ),
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.Who.GAP.dp),
    ) {
        StrokedMark(
            FormIcons.shapes(block.icon),
            scaled(Stylesheet.Who.ICON_SIZE),
            if (block.ok) colors.green.accent else colors.textMuted,
            modifier = Modifier.padding(top = Stylesheet.Who.ICON_LIFT.dp),
        )
        FlowRow(Modifier.weight(1f)) {
            BasicText(
                if (block.link != null) block.text + " " else block.text,
                style =
                    theme.body(size, colors.textSecondary, lineHeight = Stylesheet.Who.LINE_HEIGHT),
            )
            block.link?.let {
                LinkView(theme, it, size, perform, centred = false)
            }
        }
    }
}

/**
 * A statement the reader agrees to by acting, set apart from the form as `.hp-consent` draws it: a
 * rule on the start side and the words in the secondary text color.
 */
@Composable
internal fun ConsentView(theme: ResolvedTheme, text: String) {
    val density = LocalDensity.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val color = theme.colors.line

    BasicText(
        text,
        Modifier.fillMaxWidth()
            .drawBehind {
                val width = with(density) { Stylesheet.Consent.RULE_WIDTH.dp.toPx() }

                drawRect(
                    color,
                    Offset(if (rtl) size.width - width else 0f, 0f),
                    Size(width, size.height),
                )
            }
            .padding(start = Stylesheet.Consent.INDENT.dp),
        style =
            theme.body(
                Stylesheet.Consent.FONT_SIZE.toDouble(),
                theme.colors.textSecondary,
                lineHeight = Stylesheet.Consent.LINE_HEIGHT,
            ),
    )
}
