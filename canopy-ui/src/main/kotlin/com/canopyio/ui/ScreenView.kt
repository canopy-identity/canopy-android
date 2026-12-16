package com.canopyio.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.canopyio.DirectAuthTheme
import com.canopyio.DirectAuthThemeLogo
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * One screen, in the Environment's look: the background, the card with the brand, the head, the
 * alert and the screen's parts, and the footer under the card, scrolling, above the keyboard.
 *
 * @param focusRequest raised each time the screen is drawn anew or an action ends: focus moves to
 *   the screen's target then, and only then, so typing never moves it.
 */
@Composable
internal fun ScreenView(
    content: ScreenContent,
    theme: DirectAuthTheme,
    appearance: CanopyFormAppearance,
    fields: FormFields,
    focusRequest: Int,
    edit: (FieldKey, String) -> Unit,
    perform: (FormAction) -> Unit,
) {
    val systemDark = isSystemInDarkTheme()

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val resolved = ResolvedTheme(theme, systemDark, maxWidth.value, appearance)
        val android = LocalContext.current
        val focus = remember { FocusRequesters() }
        val summaryFocus = remember { FocusRequester() }
        val next = remember(content) { nextFields(content.drawnSections.flatten()) }
        val current by rememberUpdatedState(content)
        var onEmail by remember { mutableStateOf(false) }
        val context =
            BlockContext(
                theme = resolved,
                fields = fields,
                edit = edit,
                focus = focus,
                summaryFocus = summaryFocus,
                next = next,
                focusChanged = { key, focused ->
                    // Leaving the email field asks for its address to be looked up, as the
                    // field's `change` does on the web.
                    if (key == FieldKey.EMAIL) {
                        if (onEmail && !focused) {
                            perform(FormAction.LeftEmail)
                        }

                        onEmail = focused
                    }
                },
                perform = { action ->
                    // A refusal in the error summary moves focus to its field.
                    when (action) {
                        is FormAction.Focus -> runCatching { focus[action.key].requestFocus() }
                        is FormAction.Copy -> SystemHandOffs.copy(android, action.text)
                        is FormAction.Share -> SystemHandOffs.share(android, action.text)
                        else -> perform(action)
                    }
                },
            )

        // On each request, once the frame that drew the screen is done: a field it has only just
        // drawn, or only just enabled again after a request, takes focus a moment later.
        LaunchedEffect(focusRequest) {
            val target =
                when (val wanted = current.focus) {
                    is FocusTarget.Field -> focus[wanted.key]
                    FocusTarget.ErrorSummary -> summaryFocus
                    else -> return@LaunchedEffect
                }

            repeat(Stylesheet.FOCUS_ATTEMPTS) {
                if (runCatching { target.requestFocus() }.isSuccess) {
                    return@LaunchedEffect
                }

                delay(Stylesheet.FOCUS_STEP_MILLIS)
            }
        }

        Page(resolved, content, context)
    }
}

/**
 * Each drawn field's next field, which its keyboard's return key moves to: the next field drawn
 * that submits the same way, as the web form's Enter stays within one form. A field with none
 * submits instead.
 */
internal fun nextFields(blocks: List<Block>): Map<FieldBlock, FieldKey?> {
    val drawn = drawnFields(blocks)

    return drawn.withIndex().associate { (index, field) ->
        field to drawn.drop(index + 1).firstOrNull { it.submit == field.submit }?.key
    }
}

private fun drawnFields(blocks: List<Block>): List<FieldBlock> = blocks.flatMap { block ->
    when (block) {
        is Block.Field -> if (block.field.readOnly) emptyList() else listOf(block.field)
        is Block.CodeField -> listOf(block.field)
        is Block.SignupField -> listOfNotNull(block.field.takeIf { it.typed }?.asField)
        is Block.Pair -> listOf(block.start, block.end).filter { it.typed }.map { it.asField }
        is Block.Disclosure ->
            if (block.disclosure.isOpen) drawnFields(block.disclosure.blocks) else emptyList()
        is Block.Group -> drawnFields(block.group.blocks)
        is Block.Section -> drawnFields(block.section.blocks)
        is Block.Fieldset -> drawnFields(block.fieldset.blocks)
        is Block.Body -> drawnFields(block.blocks)
        else -> emptyList()
    }
}

/** The page: the card, then the footer under it (`.hp-col`), centred on a wide screen. */
@Composable
private fun Page(theme: ResolvedTheme, content: ScreenContent, context: BlockContext) {
    val card = theme.card
    // The system bars, the display cutout and the keyboard, less whatever an ancestor already
    // kept the form clear of: the background fills the space given, the content stays clear,
    // and an inset is never taken twice.
    val clear = WindowInsets.safeDrawing

    ResizeForKeyboard()

    Box(Modifier.fillMaxSize().background(theme.colors.background)) {
        // On a phone the card runs from the top edge, as the hosted page's does, so the strip
        // under the status bar wears the card's surface.
        if (theme.isCompact) {
            Box(
                Modifier.fillMaxWidth()
                    .background(theme.colors.surface)
                    .windowInsetsPadding(clear.only(WindowInsetsSides.Top))
            )
        }

        // What the page shows above the keyboard, and where its alert stands, for a focused field
        // to
        // fit the most of itself in.
        val scroll = rememberScrollState()
        val page = remember { RevealPage() }

        page.scroll = scroll

        Box(
            Modifier.fillMaxSize()
                .windowInsetsPadding(clear)
                .onSizeChanged { page.room = it.height }
                .onGloballyPositioned { page.viewport = it }
                .verticalScroll(scroll),
            contentAlignment = if (theme.isCompact) Alignment.TopCenter else Alignment.Center,
        ) {
            CompositionLocalProvider(LocalRevealPage provides page) {
                Column(
                    Modifier.then(
                            if (theme.isCompact) Modifier.fillMaxWidth()
                            else
                                Modifier.widthIn(
                                    max =
                                        (if (content.wide) card.wideMaxWidth else card.maxWidth).dp
                                )
                        )
                        .padding(top = card.pagePaddingTop.dp, bottom = card.pagePaddingBottom.dp)
                        .padding(horizontal = card.pagePaddingInline.dp),
                    verticalArrangement = Arrangement.spacedBy(card.columnGap.dp),
                ) {
                    CardView(theme) { CardBody(theme, content, context) }
                    content.footer?.let { FooterView(theme, it) }
                }
            }
        }
    }
}

/** The card: its fill, border, the shadow's first layer, and the padding the theme sets. */
@Composable
internal fun CardView(theme: ResolvedTheme, body: @Composable () -> Unit) {
    val card = theme.card
    val shape = RoundedCornerShape(theme.radius.card.dp)
    val edge = if (card.bordered) theme.colors.line else theme.colors.surface
    val shadow = card.shadow.firstOrNull()

    Box(
        Modifier.fillMaxWidth()
            .then(
                if (shadow != null) {
                    Modifier.shadow(
                        (shadow.blur / 2).dp,
                        shape,
                        ambientColor = shadow.color,
                        spotColor = shadow.color,
                    )
                } else {
                    Modifier
                }
            )
            .background(theme.colors.surface, shape)
            .then(
                if (card.borderWidth > 0) Modifier.border(card.borderWidth.dp, edge, shape)
                else Modifier
            )
            .drawBehind {
                // The compact card's bottom edge is heavier than its sides (`border-bottom-width`).
                if (card.borderBottomWidth > card.borderWidth) {
                    val height = card.borderBottomWidth.dp.toPx()

                    drawRect(edge, Offset(0f, size.height - height), size.copy(height = height))
                }
            }
            .padding(top = card.paddingTop.dp, bottom = card.paddingBottom.dp)
            .padding(horizontal = card.paddingInline.dp)
    ) {
        body()
    }
}

@Composable
private fun CardBody(theme: ResolvedTheme, content: ScreenContent, context: BlockContext) {
    val spacing = theme.metrics.spacing
    val brand = shows(theme)
    val hasHead =
        content.heading != null ||
            content.subtitle != null ||
            content.mark != null ||
            content.context != null ||
            content.progress != null ||
            content.back != null ||
            brand
    val sections = content.drawnSections

    Column(Modifier.fillMaxWidth()) {
        if (brand) {
            BrandMark(
                theme,
                Modifier.fillMaxWidth().padding(bottom = theme.metrics.brand.marginBottom.dp),
            )
        }

        content.progress?.let {
            // `.hp-progress{margin:-6px 0 24px}`: drawn into the card's top padding.
            StepProgressView(
                theme,
                it,
                Modifier.offset(y = Stylesheet.Progress.LIFT.dp)
                    .padding(
                        bottom = (Stylesheet.Progress.MARGIN_BOTTOM + Stylesheet.Progress.LIFT).dp
                    ),
            )
        }

        content.back?.let {
            BackLinkView(
                theme,
                it,
                context.perform,
                Modifier.padding(bottom = Stylesheet.Back.MARGIN_BOTTOM.dp),
            )
        }

        ScreenHead(theme, content)

        content.tabs?.let {
            TabsBlockView(
                theme,
                it,
                context.perform,
                Modifier.padding(top = if (hasHead) theme.metrics.tabs.marginTop.dp else 0.dp),
            )
        }

        content.alert?.let {
            // Under the tabs (`.hp-tabs+.hp-slot{margin-top:24px}`), or under the head.
            val gap =
                when {
                    content.tabs != null -> Stylesheet.Tabs.ALERT_GAP
                    hasHead -> spacing.alertGap.toFloat()
                    else -> 0f
                }

            val page = LocalRevealPage.current

            DisposableEffect(page) { onDispose { page.banner = null } }

            AlertView(theme, it, Modifier.padding(top = gap.dp).then(page.bannerMarker))
        }

        if (sections.isNotEmpty()) {
            // A section standing on the card keeps its own margin; a form stands under the alert,
            // or under the head or the tabs.
            val gap =
                when {
                    content.sectionsOnCard -> Stylesheet.Section.MARGIN_TOP.toDouble()
                    content.alert != null -> spacing.alertBodyGap
                    hasHead || content.tabs != null -> spacing.bodyGap
                    else -> 0.0
                }
            val between =
                if (content.sectionsOnCard) Stylesheet.Section.MARGIN_TOP.toDouble()
                else spacing.bodyGap

            Column(
                Modifier.fillMaxWidth().padding(top = gap.dp),
                verticalArrangement = Arrangement.spacedBy(between.dp),
            ) {
                for (section in sections) {
                    BlockColumn(section, context, onCard = content.sectionsOnCard)
                }
            }
        }
    }
}

/**
 * The mark, the heading and the subtitle, centred; a wide screen's head stands at the start, but an
 * outcome's, with its mark, stays centred (`.hp-col--wide .hp-head{align-items:flex-start}`,
 * `.hp-col--wide .hp-head--outcome`).
 */
@Composable
private fun ScreenHead(theme: ResolvedTheme, content: ScreenContent) {
    val heading = theme.metrics.heading
    val leading = content.wide && content.mark == null
    val align = if (leading) TextAlign.Start else TextAlign.Center

    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = if (leading) Alignment.Start else Alignment.CenterHorizontally,
    ) {
        content.mark?.let {
            ScreenMarkView(theme, it, Modifier.padding(bottom = heading.markGap.dp))
        }

        content.context?.let {
            ContextLine(theme, it, Modifier.padding(bottom = heading.contextGap.dp))
        }

        content.heading?.let { title ->
            val size = theme.headingFontSize.toDouble()

            WholeWordsText(
                title,
                modifier = Modifier.semantics { heading() },
                style =
                    theme
                        .body(
                            size,
                            theme.colors.text,
                            heading.fontWeight,
                            heading.lineHeight,
                            theme.headingFont,
                        )
                        .copy(
                            letterSpacing = heading.letterSpacing.em,
                            textAlign = align,
                        ),
            )
        }

        content.subtitle?.let {
            BasicText(
                it,
                Modifier.padding(
                    top = if (content.heading == null) 0.dp else heading.subtitleGap.dp
                ),
                style =
                    theme
                        .body(theme.metrics.text.fontSize, theme.colors.textMuted)
                        .copy(textAlign = align),
            )
        }
    }
}

/** The line above the heading, such as what an invitation is to (`.hp-context`). */
@Composable
private fun ContextLine(theme: ResolvedTheme, text: String, modifier: Modifier) {
    val shape = RoundedCornerShape(percent = 50)

    BasicText(
        text,
        modifier
            .background(theme.colors.surface2, shape)
            .border(Stylesheet.HAIRLINE.dp, theme.colors.line, shape)
            .padding(
                horizontal = Stylesheet.Context.PADDING_INLINE.dp,
                vertical = Stylesheet.Context.PADDING_BLOCK.dp,
            ),
        style =
            theme
                .body(theme.metrics.heading.contextFontSize, theme.colors.textSecondary)
                .copy(textAlign = TextAlign.Center),
    )
}

/**
 * Where the person is in the steps of signing in (`.hp-progress`): the count on the end side, a
 * segment per step, done ones faded, and on a wide card each step's name under its segment.
 */
@Composable
private fun StepProgressView(theme: ResolvedTheme, progress: StepProgress, modifier: Modifier) {
    val colors = theme.colors
    val spoken = (progress.steps.map { it.accessibilityLabel } + progress.count).joinToString(", ")

    Column(
        modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = progress.accessibilityLabel
            stateDescription = spoken
        },
        verticalArrangement = Arrangement.spacedBy(Stylesheet.Progress.GAP.dp),
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = scaled(Stylesheet.Progress.TOP_MIN_HEIGHT)),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BasicText(
                progress.count,
                style =
                    theme
                        .body(
                            Stylesheet.Progress.COUNT_FONT_SIZE.toDouble(),
                            colors.textMuted,
                            Stylesheet.Weight.SEMIBOLD,
                        )
                        .copy(fontFeatureSettings = "tnum"),
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Stylesheet.Progress.SEGMENT_GAP.dp),
        ) {
            for (step in progress.steps) {
                val upcoming = step.status == StepProgress.Step.Status.UPCOMING
                val done = step.status == StepProgress.Step.Status.DONE

                Box(
                    Modifier.weight(1f)
                        .height(Stylesheet.Progress.SEGMENT_HEIGHT.dp)
                        .alpha(if (done) Stylesheet.Progress.DONE_OPACITY else Stylesheet.OPAQUE)
                        .background(
                            if (upcoming) colors.line else colors.link,
                            RoundedCornerShape(Stylesheet.Progress.SEGMENT_RADIUS.dp),
                        )
                )
            }
        }

        if (!theme.isCompact) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Stylesheet.Progress.LABEL_GAP.dp),
            ) {
                val last = progress.steps.size - 1

                progress.steps.forEachIndexed { index, step ->
                    // The first name stands on the start side, the last on the end side, any
                    // between in the middle; a lone one on the start side.
                    val side =
                        when {
                            index == 0 || last == 0 -> Arrangement.Start
                            index == last -> Arrangement.End
                            else -> Arrangement.Center
                        }

                    Row(
                        Modifier.weight(1f),
                        horizontalArrangement = side,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        StepLabel(theme, step)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepLabel(theme: ResolvedTheme, step: StepProgress.Step) {
    val current = step.status == StepProgress.Step.Status.CURRENT

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Stylesheet.Progress.LABEL_ICON_GAP.dp),
    ) {
        if (step.status == StepProgress.Step.Status.DONE) {
            StrokedMark(
                FormIcons.TICK,
                scaled(Stylesheet.Progress.LABEL_ICON_SIZE),
                theme.colors.link,
            )
        }

        BasicText(
            step.title,
            style =
                theme.body(
                    Stylesheet.Progress.LABEL_FONT_SIZE.toDouble(),
                    if (current) theme.colors.text else theme.colors.textMuted,
                    if (current) Stylesheet.Weight.SEMIBOLD else Stylesheet.Weight.REGULAR,
                ),
        )
    }
}

/** The mark above a heading, in a panel of its tone. */
@Composable
private fun ScreenMarkView(theme: ResolvedTheme, mark: ScreenMark, modifier: Modifier) {
    val heading = theme.metrics.heading
    val colors = theme.colors
    val (fill, ink, edge) =
        when (mark.tone) {
            ScreenMark.Tone.SUCCESS ->
                Triple(colors.green.tint, colors.green.accent, colors.green.line)
            ScreenMark.Tone.QUIET -> Triple(colors.surface2, colors.textSecondary, colors.line)
            null -> Triple(colors.tint, colors.link, colors.tintStrong)
        }
    val shape = RoundedCornerShape(theme.radius.mark.dp)

    Box(
        modifier
            .size(scaled(heading.markSize))
            .background(fill, shape)
            .border(Stylesheet.HAIRLINE.dp, edge, shape),
        contentAlignment = Alignment.Center,
    ) {
        StrokedMark(FormIcons.shapes(mark.icon), scaled(heading.markIconSize), ink)
    }
}

/** A message in the alert slot, read out when it appears or changes. */
@Composable
internal fun AlertView(theme: ResolvedTheme, message: FormMessage, modifier: Modifier = Modifier) {
    val alerts = theme.metrics.alerts
    val (status, markColor, icon) =
        when (message.tone) {
            FormMessage.Tone.ERROR -> Triple(theme.colors.red, theme.colors.error, FormIcon.ERROR)
            FormMessage.Tone.SUCCESS ->
                Triple(theme.colors.green, theme.colors.green.accent, FormIcon.SUCCESS)
            FormMessage.Tone.WARNING ->
                Triple(theme.colors.amber, theme.colors.amber.accent, FormIcon.WARNING)
        }
    val shape = RoundedCornerShape(theme.radius.panel.dp)
    val spoken = listOfNotNull(message.title, message.text).joinToString(". ")

    Row(
        modifier
            .fillMaxWidth()
            .background(status.tint, shape)
            .border(Stylesheet.HAIRLINE.dp, status.line, shape)
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = alerts.paddingInline.dp, vertical = alerts.paddingBlock.dp)
    ) {
        StrokedMark(
            FormIcons.shapes(icon),
            scaled(alerts.iconSize),
            markColor,
            modifier = Modifier.padding(top = Stylesheet.Alert.ICON_LIFT.dp),
        )
        Spacer(Modifier.width(alerts.gap.dp))
        Column(
            verticalArrangement =
                Arrangement.spacedBy(
                    lineSpacing(alerts.fontSize, alerts.fontSize, alerts.lineHeight)
                )
        ) {
            message.title?.let {
                BasicText(
                    it,
                    style =
                        theme.body(
                            alerts.fontSize,
                            status.ink,
                            alerts.titleFontWeight,
                            alerts.lineHeight,
                        ),
                )
            }
            BasicText(
                message.text,
                style = theme.body(alerts.fontSize, status.ink, lineHeight = alerts.lineHeight),
            )
        }
    }
}

/** Whether the card leads with a brand: the app's logo, or the theme's logo or name. */
internal fun shows(theme: ResolvedTheme): Boolean =
    theme.appLogo != null || theme.logo != null || theme.brandName != null

/**
 * The brand above the heading: the app's logo, else the theme's (a full logo, or an icon beside the
 * name), else the name alone.
 */
@Composable
private fun BrandMark(theme: ResolvedTheme, modifier: Modifier) {
    val brand = theme.metrics.brand
    val logo = theme.logo
    val image = logo?.let { rememberRemoteImage(it.url) }

    Row(
        modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        when {
            theme.appLogo != null ->
                Image(
                    theme.appLogo,
                    null,
                    Modifier.sizeIn(
                        maxWidth = brand.logoMaxWidth.dp,
                        maxHeight = brand.logoMaxHeight.dp,
                    ),
                    contentScale = ContentScale.Fit,
                )
            logo != null && logo.kind == DirectAuthThemeLogo.Kind.FULL && image != null ->
                Image(
                    image,
                    logo.alt,
                    Modifier.sizeIn(
                        maxWidth = brand.logoMaxWidth.dp,
                        maxHeight = brand.logoMaxHeight.dp,
                    ),
                    contentScale = ContentScale.Fit,
                )
            else -> {
                if (logo != null && image != null) {
                    Image(
                        image,
                        logo.alt.takeIf { theme.brandName == null },
                        Modifier.size(brand.iconSize.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Spacer(Modifier.width(brand.iconGap.dp))
                }

                theme.brandName?.let {
                    BasicText(
                        it,
                        style =
                            theme
                                .body(
                                    brand.wordmarkFontSize,
                                    theme.colors.text,
                                    brand.wordmarkFontWeight,
                                    family = theme.headingFont,
                                )
                                .copy(letterSpacing = brand.wordmarkLetterSpacing.em),
                    )
                }
            }
        }
    }
}

/** An image read from `url`, or `null` until it is read or when it cannot be. */
@Composable
private fun rememberRemoteImage(url: String): ImageBitmap? {
    val image by
        produceState<ImageBitmap?>(null, url) {
            value =
                withContext(Dispatchers.IO) {
                    runCatching {
                        URL(url).openStream().use {
                            BitmapFactory.decodeStream(it)?.asImageBitmap()
                        }
                    }
                        .getOrNull()
                }
        }

    return image
}

/** The support, terms and privacy links and the attribution mark under the card. */
@Composable
internal fun FooterView(theme: ResolvedTheme, footer: FormFooter) {
    val metrics = theme.metrics.footer
    val opener = LocalUriHandler.current

    FlowRow(
        Modifier.fillMaxWidth().padding(horizontal = theme.card.paddingInline.dp),
        horizontalArrangement =
            Arrangement.spacedBy(metrics.columnGap.dp, Alignment.CenterHorizontally),
        verticalArrangement = Arrangement.spacedBy(metrics.rowGap.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        for (item in footer.items) {
            when (item) {
                is FormFooter.Item.Link ->
                    BasicText(
                        item.label,
                        Modifier.clickable(role = Role.Button) {
                            runCatching { opener.openUri(item.url) }
                        },
                        style =
                            theme
                                .body(metrics.fontSize, theme.colors.footer)
                                .copy(textDecoration = TextDecoration.Underline),
                    )
                is FormFooter.Item.Attribution ->
                    Box(Modifier.semantics { contentDescription = item.label }) {
                        StrokedMark(
                            FormIcons.ATTRIBUTION,
                            scaled(metrics.attributionSize),
                            theme.colors.footer,
                            viewBox = Stylesheet.Attribution.VIEW_BOX,
                            strokeWidth = Stylesheet.Attribution.BRANCH_WIDTH,
                        )
                    }
            }
        }
    }
}

/**
 * The form before it has a screen: a spinner while loading, or the failed-load screen, in the
 * theme's look once it is read and the system's otherwise.
 */
@Composable
internal fun FormStatusView(
    failure: LoadFailure?,
    showsCancel: Boolean,
    theme: DirectAuthTheme?,
    appearance: CanopyFormAppearance,
    perform: (FormAction) -> Unit,
) {
    if (theme != null && failure != null) {
        ScreenView(
            failure.content(showsCancel),
            theme,
            appearance,
            FormFields(),
            0,
            { _, _ -> },
            perform,
        )

        return
    }

    val dark = isSystemInDarkTheme()
    val ink =
        if (dark) androidx.compose.ui.graphics.Color.White
        else androidx.compose.ui.graphics.Color.Black
    val ground =
        if (dark) androidx.compose.ui.graphics.Color.Black
        else androidx.compose.ui.graphics.Color.White

    Box(
        Modifier.fillMaxSize().background(ground).safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        if (failure == null) {
            Spinner(scaled(Stylesheet.Button.SPINNER_SIZE * 2), ink)
        } else {
            PlainFailure(failure, showsCancel, ink, perform)
        }
    }
}

/** The failed load before any look was read: the sentence, Try again, and Cancel when asked. */
@Composable
private fun PlainFailure(
    failure: LoadFailure,
    showsCancel: Boolean,
    ink: androidx.compose.ui.graphics.Color,
    perform: (FormAction) -> Unit,
) {
    val style = androidx.compose.ui.text.TextStyle(color = ink, textAlign = TextAlign.Center)

    Column(
        Modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        BasicText(failure.message, style = style)
        BasicText(
            failure.retry,
            Modifier.clickable(role = Role.Button) { perform(FormAction.RetryLoad) }
                .border(1.dp, ink, RoundedCornerShape(8.dp))
                .heightIn(min = 44.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            style = style,
        )

        if (showsCancel) {
            BasicText(
                failure.cancel,
                Modifier.clickable(role = Role.Button) { perform(FormAction.Cancel) },
                style = style.copy(textDecoration = TextDecoration.Underline),
            )
        }
    }
}
