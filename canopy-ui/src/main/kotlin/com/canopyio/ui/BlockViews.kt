package com.canopyio.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.maxLength
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collapse
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.editableText
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.expand
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

/** What every block reads: the look, what has been typed, focus, and the form's actions. */
internal class BlockContext(
    val theme: ResolvedTheme,
    val fields: FormFields,
    val edit: (FieldKey, String) -> Unit,
    val focus: FocusRequesters,
    /** The error summary's, which takes focus when a screen is drawn with one. */
    val summaryFocus: FocusRequester,
    /** Each field's next field, which its keyboard's return key moves to, by the drawn order. */
    val next: Map<FieldBlock, FieldKey?>,
    val focusChanged: (FieldKey, Boolean) -> Unit,
    val perform: (FormAction) -> Unit,
)

/** Each field's focus, made the first time it is asked for. */
internal class FocusRequesters {
    private val made = mutableMapOf<FieldKey, FocusRequester>()

    operator fun get(key: FieldKey): FocusRequester = made.getOrPut(key) { FocusRequester() }
}

/**
 * A CSS size at the reader's text size: what Dynamic Type and Android's font scale both enlarge.
 */
@Composable
internal fun scaled(size: Double): Dp = with(LocalDensity.current) { size.toFloat().sp.toDp() }

@Composable internal fun scaled(size: Float): Dp = with(LocalDensity.current) { size.sp.toDp() }

/**
 * The space between a text of size [above] and the one of size [below] under it, for the CSS
 * [lineHeight] both have: half of what each one's line height adds, which a text takes only between
 * its own lines.
 */
@Composable
internal fun lineSpacing(above: Double, below: Double, lineHeight: Double): Dp =
    scaled((above + below) / 2 * (lineHeight - Stylesheet.NATURAL_LINE_HEIGHT).coerceAtLeast(0.0))

/** Body text at `size`, in `weight`, at the theme's line height unless another is given. */
internal fun ResolvedTheme.body(
    size: Double,
    color: Color,
    weight: Int = Stylesheet.Weight.REGULAR,
    lineHeight: Double = metrics.text.lineHeight,
    family: FontFamily = bodyFont,
): TextStyle =
    TextStyle(
        color = color,
        fontSize = size.sp,
        fontWeight = ResolvedTheme.weight(weight),
        fontFamily = family,
        lineHeight = (size * lineHeight).sp,
    )

/** One block, as its kind draws it. */
@Composable
internal fun BlockView(block: Block, context: BlockContext) {
    when (block) {
        is Block.Field -> FieldView(block.field, code = false, context)
        is Block.CodeField -> FieldView(block.field, code = true, context)
        is Block.Button -> ButtonView(context.theme, block.button, context.perform)
        is Block.Links -> LinksView(context.theme, block.links, context.perform)
        is Block.Divider -> DividerView(context.theme, block.text)
        is Block.Providers -> ProvidersView(context.theme, block.providers, context.perform)
        is Block.Footnote -> FootnoteView(context.theme, block.footnote, context.perform)
        is Block.Paragraph -> ParagraphView(context.theme, block.text)
        is Block.Disclosure -> DisclosureView(block.disclosure, context)
        is Block.SignupField -> SignupFieldView(block.field, context)
        is Block.Pair -> PairView(block, context)
        is Block.ErrorSummary -> ErrorSummaryView(block.summary, context)
        is Block.Summary -> SummaryView(context.theme, block.summary)
        is Block.WhoLine -> WhoLineView(context.theme, block.who, context.perform)
        is Block.Consent -> ConsentView(context.theme, block.text)
        is Block.Actions -> ActionsView(block.buttons, context)
        is Block.MethodRows -> MethodRowsView(block.rows, context)
        is Block.CopyBox -> CopyBoxView(block.box, context)
        is Block.CodeGrid -> CodeGridView(block.grid, context)
        is Block.Group -> GroupView(block.group, context)
        is Block.Step -> StepView(block.number, block.title, context)
        is Block.Notice -> NoticeView(block.message, context)
        is Block.Section -> SectionBlockView(block.section, context)
        is Block.Rows -> RowsBlockView(context.theme, block.rows, context.perform)
        is Block.EmptyState -> EmptyStateBlockView(context.theme, block.empty, context.perform)
        is Block.SaveBar -> SaveBarBlockView(context.theme, block.bar, context.perform)
        is Block.Detail -> DetailLineView(context.theme, block.text)
        is Block.Fieldset -> FieldsetBlockView(block.fieldset, context)
        is Block.Radios -> RadioChoicesBlockView(context.theme, block.radios, context.perform)
        is Block.Choice -> ChoiceCardView(context.theme, block.choice, context.perform)
        is Block.Hint -> HintText(context.theme, block.text)
        is Block.Body -> BlockColumn(block.blocks, context)
    }
}

/**
 * Blocks in a column, the theme's field gap between them, with the margins the stylesheet adds to a
 * kind: a section's (`.hp-section{margin-top:24px}`) and the save bar's
 * (`.hp-save-bar{margin-top:24px}`) even as the first block, and a section detail's
 * (`.hp-section__detail{margin-top:4px}`) after another.
 *
 * @param onCard the column is a section standing straight on the card, whose own margin the part's
 *   gap already is.
 */
@Composable
internal fun BlockColumn(blocks: List<Block>, context: BlockContext, onCard: Boolean = false) {
    val gap = context.theme.metrics.spacing.fieldGap.toFloat()

    Column(Modifier.fillMaxWidth()) {
        blocks.forEachIndexed { index, block ->
            val top =
                when {
                    index == 0 -> if (onCard) 0f else lead(block)
                    block is Block.Detail -> gap + Stylesheet.Section.DETAIL_GAP
                    else -> gap + lead(block)
                }

            Box(Modifier.fillMaxWidth().padding(top = top.dp)) { BlockView(block, context) }
        }
    }
}

/** The margin a block's kind keeps above it even as a column's first block. */
private fun lead(block: Block): Float =
    when (block) {
        is Block.Section -> Stylesheet.Section.MARGIN_TOP
        is Block.SaveBar -> Stylesheet.SaveBar.MARGIN_TOP
        else -> 0f
    }

// Fields

/** The keyboard, autofill and hiding a field's role asks for. */
private data class FieldInput(
    val keyboard: KeyboardType,
    val autofill: ContentType?,
    val capitalization: KeyboardCapitalization = KeyboardCapitalization.None,
    val corrects: Boolean = false,
)

private fun input(role: FieldRole): FieldInput =
    when (role) {
        FieldRole.USERNAME -> FieldInput(KeyboardType.Email, ContentType.Username)
        FieldRole.EMAIL -> FieldInput(KeyboardType.Email, ContentType.EmailAddress)
        FieldRole.CURRENT_PASSWORD -> FieldInput(KeyboardType.Password, ContentType.Password)
        FieldRole.NEW_PASSWORD -> FieldInput(KeyboardType.Password, ContentType.NewPassword)
        // A code is not a secret (`autocomplete="one-time-code"`, `inputmode="numeric"`): the
        // number
        // pad, without the password variation that hides it from the keyboard and accessibility.
        FieldRole.ONE_TIME_CODE -> FieldInput(KeyboardType.Number, ContentType.SmsOtpCode)
        FieldRole.RECOVERY_CODE -> FieldInput(KeyboardType.Ascii, null)
        FieldRole.GIVEN_NAME ->
            FieldInput(
                KeyboardType.Text,
                ContentType.PersonFirstName,
                KeyboardCapitalization.Words,
            )
        FieldRole.FAMILY_NAME ->
            FieldInput(KeyboardType.Text, ContentType.PersonLastName, KeyboardCapitalization.Words)
        FieldRole.TEXT,
        FieldRole.LONG_TEXT,
        FieldRole.CHOICE,
        FieldRole.CHECK ->
            FieldInput(KeyboardType.Text, null, KeyboardCapitalization.Sentences, corrects = true)
        FieldRole.NUMBER -> FieldInput(KeyboardType.Decimal, null)
    }

/**
 * A field, as `.hp-field` draws it: the label, the hint, the box, the error, the note and the link
 * under it. Addresses and codes are written left to right in every language. A field that takes a
 * most shows its [count] in the box while focused or near the most, or, for [longText], always
 * under the box.
 */
@Composable
internal fun FieldView(
    block: FieldBlock,
    code: Boolean,
    context: BlockContext,
    count: CharacterCount? = null,
    longText: Boolean = false,
    /** What a read-only field shows in place of what is typed. */
    shown: String? = null,
) {
    val theme = context.theme
    val fields = theme.metrics.fields
    var focused by remember { mutableStateOf(false) }
    var revealed by rememberSaveable(block.key) { mutableStateOf(false) }
    val input = input(block.role)
    val requester = context.focus[block.key]
    val next = context.next[block]
    val value = shown ?: context.fields[block.key]
    // The field's own text, kept in step with the model both ways: what the person types is
    // edited into the model, and only what the model changes for a reason of its own (a screen
    // drawn anew forgets a password) is set into the field, never an echo of what it sent.
    val state = remember(block.key) { TextFieldState(value) }
    val echo = remember(block.key) { FieldEcho() }
    val edit by rememberUpdatedState(context.edit)

    LaunchedEffect(value) {
        if (echo.modelHolds(value, state.text.toString())) {
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }

    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }
            .collect {
                echo.sent(it)

                // A read-only field shows a value and takes nothing.
                if (!block.readOnly) {
                    edit(block.key, it)
                }
            }
    }
    val enabled = !block.disabled && !block.readOnly
    val hidden = block.reveal != null && !revealed
    // What accessibility is told the text is: bullets while a password is hidden.
    val spoken = spokenFieldText(state.text, hidden)
    val leftToRight = block.role.isAddress || code
    val size = fields.fontSize
    val style =
        theme
            .body(
                size,
                if (block.readOnly) theme.colors.textSecondary else theme.colors.text,
                family = if (code) FontFamily.Monospace else theme.bodyFont,
                lineHeight = Stylesheet.NATURAL_LINE_HEIGHT,
            )
            .copy(
                letterSpacing =
                    if (code) fields.codeLetterSpacing.em else TextStyle.Default.letterSpacing
            )

    // While the field has focus, the most of it that fits (all of it, the box with its error, or
    // the box, with its focus halo) is kept in view above the keyboard as the keyboard opens and
    // the error appears.
    val reveal = remember { FieldReveal() }
    val page = LocalRevealPage.current
    val banner = page.banner
    val halo = with(LocalDensity.current) { fields.focusHaloWidth.toFloat().dp.toPx() }

    LaunchedEffect(focused, block.error, page.room, banner, page.pinned) {
        if (focused) {
            reveal.reveal(page, halo)
        }
    }

    val length = value.length
    val countShown =
        !longText && (focused || length > (count?.max ?: 0) * Stylesheet.Field.COUNT_SHOWN_FROM)

    Column(Modifier.fillMaxWidth().then(reveal.whole)) {
        FieldLabelLine(theme, block.label, block.optional)

        block.hint?.let {
            BasicText(
                it,
                Modifier.padding(top = fields.hintGap.dp).clearAndSetSemantics {},
                style = theme.body(fields.hintFontSize, theme.colors.textMuted),
            )
        }

        FieldBox(
            theme,
            focused = focused,
            refused = block.error != null,
            readOnly = block.readOnly,
            modifier = Modifier.padding(top = fields.labelGap.dp).then(reveal.box),
            minHeight =
                if (longText) Stylesheet.Field.LONG_TEXT_MIN_HEIGHT.toDouble() else fields.height,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val direction =
                    if (leftToRight) LayoutDirection.Ltr else LocalLayoutDirection.current

                CompositionLocalProvider(LocalLayoutDirection provides direction) {
                    val fieldModifier =
                        Modifier.weight(1f)
                            .padding(
                                horizontal = fields.paddingInline.dp,
                                vertical = fields.paddingBlock.dp,
                            )
                            .focusRequester(requester)
                            .onFocusChanged {
                                focused = it.isFocused
                                context.focusChanged(block.key, it.isFocused)
                            }
                            .semantics {
                                spoken?.let { editableText = AnnotatedString(it) }
                                contentDescription = block.accessibilityLabel
                                input.autofill?.let { contentType = it }
                                block.error?.let { error(it) }
                                block.accessibilityHint
                                    ?.takeIf { block.error == null }
                                    ?.let { stateDescription = it }
                            }
                    val keyboard =
                        KeyboardOptions(
                            capitalization = input.capitalization,
                            autoCorrectEnabled = input.corrects,
                            keyboardType = input.keyboard,
                            imeAction =
                                when {
                                    longText -> ImeAction.Default
                                    next != null -> ImeAction.Next
                                    else -> ImeAction.Done
                                },
                        )
                    val onKeyboardAction = KeyboardActionHandler {
                        if (next != null) {
                            context.focus[next].requestFocus()
                        } else {
                            block.submit?.let { context.perform(it) }
                        }
                    }
                    val decorator = TextFieldDecorator { inner ->
                        Box(
                            contentAlignment =
                                if (longText) Alignment.TopStart else Alignment.CenterStart
                        ) {
                            if (value.isEmpty() && block.placeholder != null) {
                                BasicText(
                                    block.placeholder,
                                    Modifier.clearAndSetSemantics {},
                                    style = style.copy(color = theme.colors.textMuted),
                                )
                            }

                            inner()
                        }
                    }

                    CompositionLocalProvider(
                        LocalTextSelectionColors provides theme.selectionColors
                    ) {
                        if (block.reveal != null) {
                            BasicSecureTextField(
                                state = state,
                                modifier = fieldModifier,
                                enabled = enabled,
                                textStyle = style,
                                keyboardOptions = keyboard,
                                onKeyboardAction = onKeyboardAction,
                                cursorBrush = SolidColor(theme.colors.focus),
                                decorator = decorator,
                                textObfuscationMode =
                                    if (hidden) TextObfuscationMode.RevealLastTyped
                                    else TextObfuscationMode.Visible,
                            )
                        } else {
                            BasicTextField(
                                state = state,
                                modifier = fieldModifier,
                                enabled = enabled,
                                readOnly = block.readOnly,
                                inputTransformation =
                                    block.maxLength?.let { InputTransformation.maxLength(it) },
                                textStyle = style,
                                keyboardOptions = keyboard,
                                onKeyboardAction = onKeyboardAction,
                                lineLimits =
                                    if (longText) {
                                        TextFieldLineLimits.MultiLine(
                                            minHeightInLines = 1,
                                            maxHeightInLines = Int.MAX_VALUE,
                                        )
                                    } else {
                                        TextFieldLineLimits.SingleLine
                                    },
                                cursorBrush = SolidColor(theme.colors.focus),
                                decorator = decorator,
                            )
                        }
                    }
                }

                count
                    ?.takeIf { countShown }
                    ?.let {
                        CharacterCountView(
                            theme,
                            it,
                            length,
                            Modifier.padding(end = fields.paddingInline.dp),
                        )
                    }

                block.reveal?.let { reveal ->
                    RevealButton(theme, reveal, revealed, enabled) { revealed = !revealed }
                }
            }
        }

        block.error?.let { FieldErrorLine(theme, it, reveal.error) }

        if (longText && count != null) {
            Row(
                Modifier.fillMaxWidth().padding(top = Stylesheet.Field.COUNT_GAP.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                CharacterCountView(theme, count, length)
            }
        }

        block.note?.let {
            BasicText(
                it,
                Modifier.padding(top = fields.hintGap.dp).clearAndSetSemantics {},
                style = theme.body(fields.hintFontSize, theme.colors.textMuted),
            )
        }

        block.locked?.let { LockedLine(theme, it, Modifier.padding(top = fields.hintGap.dp)) }

        block.under?.let {
            Row(
                Modifier.fillMaxWidth().padding(top = Stylesheet.Field.UNDER_GAP.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                LinkView(theme, it, Stylesheet.Field.UNDER_FONT_SIZE.toDouble(), context.perform)
            }
        }
    }
}

/**
 * A field's label and, after it, the word that says it may be left empty (`.hp-label`,
 * `.hp-optional`). The field itself is read by it.
 */
@Composable
internal fun FieldLabelLine(theme: ResolvedTheme, label: String, optional: String? = null) {
    val fields = theme.metrics.fields
    val words = buildAnnotatedString {
        append(label)

        if (optional != null) {
            append(" ")
            withStyle(
                SpanStyle(
                    color = theme.colors.textMuted,
                    fontWeight = ResolvedTheme.weight(Stylesheet.Weight.REGULAR),
                )
            ) {
                append(optional)
            }
        }
    }

    BasicText(
        words,
        Modifier.clearAndSetSemantics {},
        style = theme.body(fields.labelFontSize, theme.colors.text, fields.labelFontWeight),
    )
}

/**
 * How many characters are typed of the most a field takes (`.hp-count`), in the refusal's color
 * past it.
 */
@Composable
internal fun CharacterCountView(
    theme: ResolvedTheme,
    count: CharacterCount,
    length: Int,
    modifier: Modifier = Modifier,
) {
    val over = length > count.max

    BasicText(
        "$length/${count.max}",
        modifier.clearAndSetSemantics {},
        style =
            theme
                .body(
                    Stylesheet.Field.COUNT_FONT_SIZE.toDouble(),
                    if (over) theme.colors.error else theme.colors.textMuted,
                    if (over) Stylesheet.Weight.SEMIBOLD else Stylesheet.Weight.REGULAR,
                )
                .copy(fontFeatureSettings = "tnum"),
    )
}

/** Why a field is refused, with the error mark: `.hp-field-error`. */
@Composable
internal fun FieldErrorLine(theme: ResolvedTheme, text: String, modifier: Modifier = Modifier) {
    val fields = theme.metrics.fields

    Row(modifier.padding(top = fields.errorGap.dp).clearAndSetSemantics {}) {
        StrokedMark(
            FormIcons.shapes(FormIcon.ERROR),
            scaled(fields.errorIconSize),
            theme.colors.error,
            modifier = Modifier.padding(top = Stylesheet.Field.ERROR_ICON_LIFT.dp),
        )
        Spacer(Modifier.width(Stylesheet.Field.ERROR_ICON_GAP.dp))
        BasicText(
            text,
            style = theme.body(fields.errorFontSize, theme.colors.error, fields.errorFontWeight),
        )
    }
}

/** The Show and Hide control of a hidden field: `.hp-show`. */
@Composable
private fun RevealButton(
    theme: ResolvedTheme,
    reveal: RevealControl,
    revealed: Boolean,
    enabled: Boolean,
    toggle: () -> Unit,
) {
    val label = if (revealed) reveal.hide else reveal.show

    BasicText(
        label,
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = toggle)
            .padding(horizontal = Stylesheet.Field.REVEAL_PADDING_INLINE.dp)
            .semantics { contentDescription = label },
        style =
            theme.body(
                Stylesheet.Field.REVEAL_FONT_SIZE.toDouble(),
                theme.colors.link,
                Stylesheet.Weight.SEMIBOLD,
            ),
    )
}

/**
 * A field's box: its fill and border, and while focused the ring and the halo outside it, red while
 * refused, as `.hp-input` and its `:focus-within` draw them.
 */
@Composable
internal fun FieldBox(
    theme: ResolvedTheme,
    focused: Boolean,
    refused: Boolean,
    readOnly: Boolean,
    modifier: Modifier = Modifier,
    minHeight: Double = theme.metrics.fields.height,
    content: @Composable BoxScope.() -> Unit,
) {
    val fields = theme.metrics.fields
    val colors = theme.colors
    val radius = theme.radius.control
    val edge =
        when {
            refused -> colors.error
            focused -> colors.focus
            readOnly -> colors.line
            else -> colors.fieldBorder
        }
    val ring = fields.focusRingWidth.toFloat()
    val halo = fields.focusHaloWidth.toFloat()
    val density = LocalDensity.current

    Box(
        modifier
            .fillMaxWidth()
            .heightIn(min = scaled(minHeight))
            .drawBehind {
                val px = { value: Float -> with(density) { value.dp.toPx() } }

                if (focused && !refused) {
                    val out = px(halo)

                    drawRoundRect(
                        colors.tintStrong,
                        Offset(-out, -out),
                        Size(size.width + out * 2, size.height + out * 2),
                        CornerRadius(px(radius + halo)),
                    )
                }

                drawRoundRect(
                    if (readOnly) colors.surface2 else colors.fieldBackground,
                    cornerRadius = CornerRadius(px(radius)),
                )

                if (focused || refused) {
                    val out = px(ring)

                    drawRoundRect(
                        edge,
                        Offset(-out / 2, -out / 2),
                        Size(size.width + out, size.height + out),
                        CornerRadius(px(radius + ring / 2)),
                        style = Stroke(out),
                    )
                }
            }
            .border(fields.borderWidth.dp, edge, RoundedCornerShape(radius.dp)),
        contentAlignment = Alignment.CenterStart,
    ) {
        content()
    }
}

// Buttons

/**
 * What a button shows and says: while its request is out, its busy words; for a moment after it did
 * its work, its done words beside a tick, as the web form's copy button says Copied; else its label
 * and icon.
 */
internal data class ButtonFace(
    val label: String,
    val icon: FormIcon?,
    /** The tick in place of the icon, beside the done words. */
    val ticked: Boolean,
    /** What a screen reader says. */
    val spoken: String,
) {
    companion object {
        fun of(block: ButtonBlock, done: Boolean): ButtonFace {
            val doneLabel = block.doneLabel

            return when {
                block.busy ->
                    ButtonFace(
                        block.busyLabel ?: block.label,
                        null,
                        false,
                        block.busyLabel ?: block.accessibilityLabel,
                    )
                done && doneLabel != null -> ButtonFace(doneLabel, null, true, doneLabel)
                else -> ButtonFace(block.label, block.icon, false, block.accessibilityLabel)
            }
        }
    }
}

/**
 * A button, as `.hp-button` and its kinds draw it: busy with a spinner, faded while a request is
 * out.
 */
@Composable
internal fun ButtonView(
    theme: ResolvedTheme,
    block: ButtonBlock,
    perform: (FormAction) -> Unit,
    modifier: Modifier = Modifier,
    /** Drawn small, as wide as its words (`.hp-button--small`). */
    small: Boolean = false,
    /** A small button that runs the full width, as on a narrow screen. */
    stretched: Boolean = false,
) {
    val buttons = theme.metrics.buttons
    val colors = theme.colors
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val inactive = block.disabled || block.busy

    // The button did its work a moment ago, and says so.
    var done by remember(block.doneLabel) { mutableStateOf(false) }
    val face = ButtonFace.of(block, done)

    LaunchedEffect(done) {
        if (done) {
            delay(Stylesheet.Copy.COPIED_FOR_MILLIS)
            done = false
        }
    }

    val (fill, text, edge) =
        when (block.style) {
            ButtonStyle.PRIMARY ->
                Triple(
                    if (pressed) colors.buttonPressed else colors.button,
                    colors.buttonText,
                    null,
                )
            ButtonStyle.SECONDARY ->
                Triple(
                    if (pressed) colors.tint else colors.surface,
                    colors.text,
                    if (pressed) colors.link else colors.fieldBorder,
                )
            ButtonStyle.SOCIAL ->
                Triple(
                    if (pressed) colors.surface2 else colors.surface,
                    colors.text,
                    if (pressed) colors.textSecondary else colors.fieldBorder,
                )
            ButtonStyle.DANGER -> Triple(colors.dangerButton, colors.dangerButtonText, null)
            ButtonStyle.DANGER_OUTLINE ->
                Triple(
                    if (pressed) colors.red.tint else Color.Transparent,
                    colors.error,
                    colors.red.line,
                )
        }
    val fontSize = if (small) Stylesheet.SmallButton.FONT_SIZE.toDouble() else buttons.fontSize
    val shape = RoundedCornerShape(theme.radius.control.dp)

    Box(
        modifier
            .then(if (small && !stretched) Modifier else Modifier.fillMaxWidth())
            .heightIn(
                min =
                    if (small) scaled(Stylesheet.SmallButton.MIN_HEIGHT) else scaled(buttons.height)
            )
            .alpha(if (inactive) Stylesheet.Button.DISABLED_OPACITY else Stylesheet.OPAQUE)
            .background(fill, shape)
            .then(
                if (edge != null) Modifier.border(buttons.borderWidth.dp, edge, shape) else Modifier
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = !inactive,
                role = Role.Button,
            ) {
                perform(block.action)

                if (block.doneLabel != null) {
                    done = true
                }
            }
            .clearAndSetSemantics {
                contentDescription = face.spoken
                role = Role.Button

                // A button that says it did its work is read out when its words change.
                if (block.doneLabel != null) {
                    liveRegion = LiveRegionMode.Polite
                }

                if (inactive) {
                    disabled()
                }
            }
            .padding(
                horizontal =
                    if (small) Stylesheet.SmallButton.PADDING_INLINE.dp
                    else buttons.paddingInline.dp,
                vertical =
                    if (small) Stylesheet.SmallButton.PADDING_BLOCK.dp else buttons.paddingBlock.dp,
            ),
        contentAlignment = Alignment.Center,
    ) {
        val words = { label: String, lineHeight: Double ->
            @Composable {
                WholeWordsText(
                    label,
                    theme
                        .body(fontSize, text, buttons.fontWeight, lineHeight)
                        .copy(textAlign = TextAlign.Center),
                )
            }
        }

        when {
            block.busy ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(buttons.gap.dp),
                ) {
                    Spinner(scaled(Stylesheet.Button.SPINNER_SIZE), text)
                    words(face.label, theme.metrics.text.lineHeight)()
                }
            block.style == ButtonStyle.SOCIAL -> {
                // The mark, the words centred, and a column as wide as the mark on the end side.
                val mark = scaled(buttons.socialIconSize)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(buttons.socialIconGap.dp),
                ) {
                    ProviderMarkView(block.mark ?: ProviderMark.GENERIC, mark, colors.text)
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        words(block.label, Stylesheet.Button.SOCIAL_LINE_HEIGHT)()
                    }
                    Spacer(Modifier.size(mark))
                }
            }
            face.ticked ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(buttons.gap.dp),
                ) {
                    StrokedMark(FormIcons.TICK, scaled(Stylesheet.Link.ICON_SIZE), text)
                    words(face.label, theme.metrics.text.lineHeight)()
                }
            face.icon != null ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(buttons.gap.dp),
                ) {
                    StrokedMark(
                        FormIcons.shapes(face.icon),
                        scaled(Stylesheet.Link.ICON_SIZE),
                        text,
                        mirrored = FormIcons.mirrors(face.icon),
                    )
                    words(face.label, theme.metrics.text.lineHeight)()
                }
            else -> words(face.label, theme.metrics.text.lineHeight)()
        }
    }
}

/** The passkey mark, a provider's own, or the generic one. */
@Composable
internal fun ProviderMarkView(mark: ProviderMark, size: Dp, color: Color) {
    val drawing = FormIcons.provider(mark)

    when {
        drawing != null -> FilledMark(drawing, size, color)
        mark == ProviderMark.PASSKEY -> StrokedMark(FormIcons.shapes(FormIcon.KEY), size, color)
        else -> StrokedMark(FormIcons.GENERIC, size, color, mirrored = true)
    }
}

/** The busy button's spinner: `.hp-spinner`, three quarters of a ring turning clockwise. */
@Composable
internal fun Spinner(size: Dp, color: Color) {
    val turning = rememberInfiniteTransition(label = "spinner")
    val angle by
        turning.animateFloat(
            0f,
            Stylesheet.Button.FULL_TURN,
            infiniteRepeatable(
                tween(Stylesheet.Button.SPINNER_TURN_MILLIS, easing = LinearEasing),
                RepeatMode.Restart,
            ),
            label = "turn",
        )
    val line = with(LocalDensity.current) { Stylesheet.Button.SPINNER_LINE_WIDTH.dp.toPx() }

    // It turns clockwise in every language, as the web form's does.
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Canvas(Modifier.size(size).rotate(angle).clearAndSetSemantics {}) {
            drawArc(
                color,
                0f,
                Stylesheet.Button.SPINNER_ARC,
                useCenter = false,
                topLeft = Offset(line / 2, line / 2),
                size = Size(this.size.width - line, this.size.height - line),
                style = Stroke(line),
            )
        }
    }
}

/** The passkey and provider buttons, one under the other, read as one group. */
@Composable
internal fun ProvidersView(
    theme: ResolvedTheme,
    block: ProvidersBlock,
    perform: (FormAction) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().semantics { contentDescription = block.accessibilityLabel },
        verticalArrangement = Arrangement.spacedBy(theme.metrics.buttons.socialGap.dp),
    ) {
        for (button in block.buttons) {
            ButtonView(theme, button, perform)
        }
    }
}

// Links and text

/** A link that runs an action in the form: `.hp-link`, underlined in the link color. */
@Composable
internal fun LinkView(
    theme: ResolvedTheme,
    link: LinkBlock,
    size: Double? = null,
    perform: (FormAction) -> Unit,
    centred: Boolean = true,
) {
    val links = theme.metrics.links
    val style =
        theme
            .body(size ?: links.fontSize, theme.colors.link, links.fontWeight)
            .copy(
                textDecoration = TextDecoration.Underline,
                textAlign = if (centred) TextAlign.Center else TextAlign.Start,
            )
    val tapped =
        Modifier.clickable(role = Role.Button) { perform(link.action) }
            .semantics(mergeDescendants = true) { contentDescription = link.accessibilityLabel }

    if (!link.back) {
        WholeWordsText(link.label, style, tapped)

        return
    }

    // `.hp-link` with the back arrow before the words, turned around in a right-to-left language.
    Row(
        tapped,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.Link.ICON_GAP.dp),
    ) {
        StrokedMark(
            FormIcons.shapes(FormIcon.BACK),
            scaled(Stylesheet.Link.ICON_SIZE),
            theme.colors.link,
            mirrored = FormIcons.mirrors(FormIcon.BACK),
        )
        WholeWordsText(link.label, style)
    }
}

/** Links one under the other, centred: `.hp-links`. */
@Composable
internal fun LinksView(
    theme: ResolvedTheme,
    links: List<LinkBlock>,
    perform: (FormAction) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(theme.metrics.links.gap.dp),
    ) {
        for (link in links) {
            LinkView(theme, link, perform = perform)
        }
    }
}

/** The "or" between two ways in: `.hp-divider`, a rule each side. */
@Composable
internal fun DividerView(theme: ResolvedTheme, text: String) {
    val links = theme.metrics.links

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(links.dividerGap.dp),
    ) {
        Rule(theme, Modifier.weight(1f))
        BasicText(text, style = theme.body(links.dividerFontSize, theme.colors.textMuted))
        Rule(theme, Modifier.weight(1f))
    }
}

@Composable
private fun Rule(theme: ResolvedTheme, modifier: Modifier) {
    Box(
        modifier
            .heightIn(min = Stylesheet.HAIRLINE.dp, max = Stylesheet.HAIRLINE.dp)
            .background(theme.colors.line)
            .clearAndSetSemantics {}
    )
}

/**
 * A sentence and its link under a rule: `.hp-sep`. The link wraps under the sentence when narrow.
 */
@Composable
internal fun FootnoteView(
    theme: ResolvedTheme,
    block: FootnoteBlock,
    perform: (FormAction) -> Unit,
) {
    val size = Stylesheet.Link.FOOTNOTE_FONT_SIZE.toDouble()

    Column(Modifier.fillMaxWidth()) {
        Box(
            Modifier.fillMaxWidth()
                .heightIn(min = Stylesheet.HAIRLINE.dp, max = Stylesheet.HAIRLINE.dp)
                .background(theme.colors.line)
        )
        FlowRow(
            Modifier.fillMaxWidth().padding(top = Stylesheet.Link.FOOTNOTE_PADDING_TOP.dp),
            horizontalArrangement = Arrangement.Center,
            verticalArrangement = Arrangement.Center,
        ) {
            BasicText(
                block.text + " ",
                style = theme.body(size, theme.colors.textMuted).copy(textAlign = TextAlign.Center),
            )
            LinkView(theme, block.link, size, perform)
        }
    }
}

/** A paragraph in the secondary text color: `.hp-p`. */
@Composable
internal fun ParagraphView(theme: ResolvedTheme, text: String) {
    BasicText(
        text,
        Modifier.fillMaxWidth(),
        style = theme.body(theme.metrics.text.fontSize, theme.colors.textSecondary),
    )
}

/** A part that opens and closes: `.hp-other-factor`, its title in the link color. */
@Composable
internal fun DisclosureView(block: DisclosureBlock, context: BlockContext) {
    val theme = context.theme

    Column(Modifier.fillMaxWidth().padding(top = Stylesheet.Disclosure.PADDING_TOP.dp)) {
        BasicText(
            block.title,
            Modifier.fillMaxWidth()
                .clickable(role = Role.Button) { context.perform(block.toggle) }
                .semantics {
                    contentDescription = block.title

                    // TalkBack says whether it is open, in the device's language.
                    if (block.isOpen) {
                        collapse {
                            context.perform(block.toggle)
                            true
                        }
                    } else {
                        expand {
                            context.perform(block.toggle)
                            true
                        }
                    }
                },
            style =
                theme.body(
                    theme.metrics.text.fontSize,
                    theme.colors.link,
                    Stylesheet.Weight.SEMIBOLD,
                ),
        )

        if (block.isOpen) {
            Box(Modifier.padding(top = Stylesheet.Disclosure.OPEN_GAP.dp)) {
                BlockColumn(block.blocks, context)
            }
        }
    }
}
