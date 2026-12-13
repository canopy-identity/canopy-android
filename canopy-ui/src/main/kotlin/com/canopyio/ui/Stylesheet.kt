package com.canopyio.ui

/**
 * The measures the hosted pages' stylesheet fixes and the theme does not send, copied from the rule
 * each mirrors, so the form's views hold no number of their own. Everything the theme sends
 * (`DirectAuthThemeMetrics`) is read from it instead. Sizes are in CSS pixels, drawn as dp, and
 * text sizes as sp, which the reader's font scale enlarges.
 */
internal object Stylesheet {
    /** Drawn in full, not faded. */
    const val OPAQUE: Float = 1f

    /**
     * The one-pixel edges: `border:1px solid` on alerts, panels and the mark, the divider's rules
     * (`.hp-divider::before{height:1px}`) and the footnote's rule (`.hp-sep{border-top:1px}`).
     */
    const val HAIRLINE: Float = 1f

    /**
     * The font scale from which a row's action goes under its words and a list's footer and the
     * save bar stack: where iOS's accessibility text sizes begin (its body text at 28 points over
     * the default 17). The web form has no rule for it; its rows wrap as the window narrows.
     */
    const val LARGE_TEXT_SCALE: Float = 1.65f

    /** The line height of a control's own text (`line-height:normal`). */
    const val NATURAL_LINE_HEIGHT: Double = 1.2

    /** A glyph turned around: `.hp-mirror:dir(rtl){transform:scaleX(-1)}`. */
    const val MIRRORED: Float = -1f

    /** How long focus is retried for a field only just drawn: five times, 50 ms apart. */
    const val FOCUS_ATTEMPTS: Int = 5
    const val FOCUS_STEP_MILLIS: Long = 50

    /** The CSS weights the stylesheet sets text in. */
    object Weight {
        /** `.hp-optional{font-weight:400}` */
        const val REGULAR: Int = 400

        /** `.hp-field-error{font-weight:500}` */
        const val MEDIUM: Int = 500

        /** `.hp-show{font-weight:600}` */
        const val SEMIBOLD: Int = 600

        /** `.hp-other-factor summary`, `h2{font-weight:650}` */
        const val STRONG: Int = 650

        /** `.hp-errors__title{font-weight:700}` */
        const val BOLD: Int = 700
    }

    /** The line above the heading. `.hp-context{padding:3px 12px}` */
    object Context {
        const val PADDING_BLOCK: Float = 3f
        const val PADDING_INLINE: Float = 12f
    }

    /** The step indicator above the heading. `.hp-progress`, `.hp-progress__*` */
    object Progress {
        /** `.hp-progress{gap:9px}` */
        const val GAP: Float = 9f

        /** `.hp-progress{margin:-6px 0 24px}`: drawn into the card's top padding. */
        const val LIFT: Float = -6f
        const val MARGIN_BOTTOM: Float = 24f

        /** `.hp-progress__top{min-height:22px;font-size:13.5px}` */
        const val TOP_MIN_HEIGHT: Float = 22f
        const val COUNT_FONT_SIZE: Float = 13.5f

        /** `.hp-progress__bar{gap:4px}` */
        const val SEGMENT_GAP: Float = 4f

        /** `.hp-progress__segment{height:4px;border-radius:2px}` */
        const val SEGMENT_HEIGHT: Float = 4f
        const val SEGMENT_RADIUS: Float = 2f

        /** `.hp-progress__segment--done{opacity:.45}` */
        const val DONE_OPACITY: Float = 0.45f

        /** `.hp-progress__labels{gap:8px;font-size:12.5px}` */
        const val LABEL_GAP: Float = 8f
        const val LABEL_FONT_SIZE: Float = 12.5f

        /** `.hp-progress__label{gap:4px}`, `.hp-progress__label svg{width:13px}` */
        const val LABEL_ICON_GAP: Float = 4f
        const val LABEL_ICON_SIZE: Float = 13f
    }

    /** A field's parts the theme does not size. */
    object Field {
        /** `.hp-show{font-size:14px;padding:0 14px}` */
        const val REVEAL_FONT_SIZE: Float = 14f
        const val REVEAL_PADDING_INLINE: Float = 14f

        /** `.hp-under{margin-top:8px;font-size:14px}` */
        const val UNDER_GAP: Float = 8f
        const val UNDER_FONT_SIZE: Float = 14f

        /** `.hp-field-error{gap:6px}`, `.hp-field-error svg{margin-top:2px}` */
        const val ERROR_ICON_GAP: Float = 6f
        const val ERROR_ICON_LIFT: Float = 2f

        /** `.hp-count{font-size:12.5px}`, `.hp-count-row{margin-top:5px}` */
        const val COUNT_FONT_SIZE: Float = 12.5f
        const val COUNT_GAP: Float = 5f

        /** `.hp-input textarea{min-height:100px;line-height:1.5}` */
        const val LONG_TEXT_MIN_HEIGHT: Float = 100f
        const val LONG_TEXT_LINE_HEIGHT: Double = 1.5

        /** `.hp-input__chevron{width:18px}` */
        const val CHEVRON_SIZE: Float = 18f

        /** `.hp-input select` shows the chosen option on one line. */
        const val CHOICE_LINES: Int = 1

        /**
         * The share of the most characters past which an input's count shows while it is not
         * focused: the web form's counter (`length > max * 0.8`).
         */
        const val COUNT_SHOWN_FROM: Double = 0.8
    }

    /** A button's parts the theme does not size. */
    object Button {
        /** `.hp-spinner{width:16px;border:2px solid;animation:hp-spin .8s}` */
        const val SPINNER_SIZE: Float = 16f
        const val SPINNER_LINE_WIDTH: Float = 2f
        const val SPINNER_TURN_MILLIS: Int = 800

        /** One turn, in degrees (`@keyframes hp-spin{to{transform:rotate(360deg)}}`). */
        const val FULL_TURN: Float = 360f

        /**
         * The part of the spinner's ring drawn, in degrees: all but its end side
         * (`border-inline-end-color:transparent`).
         */
        const val SPINNER_ARC: Float = 270f

        /** `.hp-button[disabled]{opacity:.5}`: every button while a request is out. */
        const val DISABLED_OPACITY: Float = 0.5f

        /** `.hp-button--social{line-height:1.3}` */
        const val SOCIAL_LINE_HEIGHT: Double = 1.3

        /**
         * How far a button's, a link's or a method row's words shrink so that none of its words is
         * broken across lines at the largest text sizes, as far as a code shrinks to stay on its
         * line; the stylesheet has no rule for it.
         */
        const val LEAST_SCALE: Float = 0.5f
    }

    /** Links and the lines between the parts of a screen. */
    object Link {
        /** `.hp-link svg{width:16px}`, `.hp-link{gap:6px}` */
        const val ICON_SIZE: Float = 16f
        const val ICON_GAP: Float = 6f

        /** `.hp-sep{padding-top:20px;font-size:14.5px}` */
        const val FOOTNOTE_PADDING_TOP: Float = 20f
        const val FOOTNOTE_FONT_SIZE: Float = 14.5f
    }

    /** A message's parts the theme does not size. */
    object Alert {
        /** `.hp-alert svg{margin-top:1px}` */
        const val ICON_LIFT: Float = 1f

        /**
         * `.hp-errors ul{margin:6px 0 0;padding-inline-start:18px}`, `.hp-errors
         * li{margin-top:2px}`
         */
        const val LIST_GAP: Float = 6f
        const val LIST_INDENT: Float = 18f
        const val ITEM_GAP: Float = 2f
    }

    /** A checkbox's parts the theme does not size. */
    object Checkbox {
        /** `.hp-check input{margin-top:2px}` */
        const val LIFT: Float = 2f

        /** `.hp-check__hint{margin-top:2px}` */
        const val HINT_GAP: Float = 2f

        /** `.hp-check-wrap--error{padding:12px}` */
        const val ERROR_PADDING: Float = 12f

        /**
         * The box the browser draws for `.hp-check input{accent-color}`: its corner and its edge
         * while not ticked.
         */
        const val RADIUS: Float = 3f
        const val EDGE: Float = 1.5f
    }

    /** What an invitation offers. `.hp-sum` */
    object Summary {
        /** `.hp-sum{padding:4px 14px}` */
        const val PADDING_BLOCK: Float = 4f
        const val PADDING_INLINE: Float = 14f

        /**
         * `.hp-sum>div{grid-template-columns:104px minmax(0,1fr);gap:12px;padding:9px 0;
         * font-size:14.5px}`
         */
        const val TERM_WIDTH: Float = 104f
        const val COLUMN_GAP: Float = 12f
        const val ROW_PADDING: Float = 9f
        const val FONT_SIZE: Float = 14.5f

        /** `.hp-sum dt{font-size:13.5px;padding-top:1px}` */
        const val TERM_FONT_SIZE: Float = 13.5f
        const val TERM_LIFT: Float = 1f

        /** `@media(max-width:420px){.hp-sum>div{grid-template-columns:1fr;gap:1px}}` */
        const val STACK_BELOW: Float = 421f
        const val STACKED_GAP: Float = 1f
    }

    /**
     * A statement agreed to by acting.
     * `.hp-consent{font-size:14px;line-height:1.55;padding-inline-start:12px;border-inline-start:2px}`
     */
    object Consent {
        const val FONT_SIZE: Float = 14f
        const val LINE_HEIGHT: Double = 1.55
        const val INDENT: Float = 12f
        const val RULE_WIDTH: Float = 2f
    }

    /** Who is signed in. `.hp-who{gap:10px;padding:11px 13px;font-size:14.5px;line-height:1.5}` */
    object Who {
        const val GAP: Float = 10f
        const val PADDING_BLOCK: Float = 11f
        const val PADDING_INLINE: Float = 13f
        const val FONT_SIZE: Float = 14.5f
        const val LINE_HEIGHT: Double = 1.5

        /** `.hp-who svg{width:18px;margin-top:2px}` */
        const val ICON_SIZE: Float = 18f
        const val ICON_LIFT: Float = 2f
    }

    /**
     * Fields side by side. `.hp-pair{grid-template-columns:minmax(0,1fr) minmax(0,1fr)}`: the
     * columns of a pair drawn side by side.
     */
    object Pair {
        const val COLUMNS: Int = 2
    }

    /** A part that opens and closes. `.hp-other-factor` */
    /** One way to answer a challenge. `.hp-method` */
    object Method {
        /** `.hp-method__detail{margin-top:1px}` */
        const val DETAIL_GAP: Float = 1f

        /**
         * The chosen row's inner ring: `.hp-method[aria-selected="true"]{box-shadow:inset 0 0 0
         * 1px}`
         */
        const val SELECTED_RING: Float = 1f
    }

    /** A numbered step's heading. `.hp-step` */
    object Step {
        /** `.hp-step{gap:9px;font-size:14.5px}` */
        const val GAP: Float = 9f
        const val FONT_SIZE: Float = 14.5f

        /** `.hp-step i{width:24px;font-size:12.5px}` */
        const val BADGE_SIZE: Float = 24f
        const val BADGE_FONT_SIZE: Float = 12.5f
    }

    /** Blocks that belong together inside a form, such as one numbered step. `.hp-group` */
    object Group {
        /** `.hp-group{gap:14px}` */
        const val GAP: Float = 14f

        /** `.hp-group+.hp-group{padding-top:18px;border-top:1px solid}` */
        const val RULE_GAP: Float = 18f
    }

    /** A value with a Copy control. `.hp-copy` */
    object Copy {
        /** `.hp-copy{margin-top:6px}` */
        const val LEAD: Float = 6f

        /**
         * `.hp-copy button{font-size:14px;padding:0 14px;gap:6px}`, `.hp-copy button
         * svg{width:16px}`
         */
        const val BUTTON_FONT_SIZE: Float = 14f
        const val BUTTON_PADDING_INLINE: Float = 14f
        const val BUTTON_GAP: Float = 6f
        const val ICON_SIZE: Float = 16f

        /** How long the button says the value was copied: the web form's `setTimeout(…, 2000)`. */
        const val COPIED_FOR_MILLIS: Long = 2_000L
    }

    /** Buttons of equal weight side by side. `.hp-actions` */
    object Actions {
        /** `.hp-actions{gap:8px}`, `.hp-actions .hp-button{flex:1}` */
        const val GAP: Float = 8f
    }

    /** Codes in a grid. `.hp-codes` */
    object Codes {
        /** `.hp-codes li{white-space:nowrap}`: a code stays on one line. */
        const val LINES: Int = 1

        /** `grid-template-columns:repeat(n,…)` lays out one column at least. */
        const val LEAST_COLUMNS: Int = 1

        /**
         * How far a code shrinks to stay on its line at the largest text sizes, where the web
         * form's would run past its column; the stylesheet has no rule for it.
         */
        const val LEAST_SCALE: Float = 0.5f
    }

    object Disclosure {
        /**
         * `.hp-other-factor{padding-top:12px}`, `.hp-other-factor[open] summary{margin-bottom:4px}`
         */
        const val PADDING_TOP: Float = 12f
        const val OPEN_GAP: Float = 4f
    }

    /**
     * The attribution mark, as the web form's `canopy` icon draws it: `<svg viewBox="0 0 28 28">`,
     * leaves at `opacity=".85"`, and branches `stroke-width="1.4" opacity=".7"`.
     */
    object Attribution {
        const val VIEW_BOX: Float = 28f
        const val LEAF_OPACITY: Float = 0.85f
        const val BRANCH_WIDTH: Float = 1.4f
        const val BRANCH_OPACITY: Float = 0.7f
    }

    /** The way back above a change screen's heading. `.hp-back` */
    object Back {
        /** `.hp-back{gap:6px;margin-bottom:18px;font-size:14px;font-weight:600}` */
        const val GAP: Float = 6f
        const val MARGIN_BOTTOM: Float = 18f
        const val FONT_SIZE: Float = 14f

        /** `.hp-back svg{width:16px}` */
        const val ICON_SIZE: Float = 16f
    }

    /**
     * The tabs between sibling screens, beyond what the theme's `tabs` sizes. `.hp-tabs`, `.hp-tab`
     */
    object Tabs {
        /** `.hp-tabs+.hp-slot{margin-top:24px}`: the alert under the tabs. */
        const val ALERT_GAP: Float = 24f

        /** `.hp-tab{gap:8px;padding:6px 12px}` */
        const val ICON_GAP: Float = 8f
        const val PADDING_BLOCK: Float = 6f
        const val PADDING_INLINE: Float = 12f

        /** `.hp-tab svg{width:16px}` */
        const val ICON_SIZE: Float = 16f

        /** `.hp-tab[aria-current="page"]{box-shadow:0 1px 2px rgba(0,0,0,.08)}` */
        const val SHADOW_Y: Float = 1f
        const val SHADOW_BLUR: Float = 2f
        const val SHADOW_OPACITY: Float = 0.08f
    }

    /** A titled section of a settings screen. `.hp-section` */
    object Section {
        /** `.hp-section{margin-top:24px;gap:8px}` */
        const val MARGIN_TOP: Float = 24f
        const val GAP: Float = 8f

        /** `.hp-section__head h2{gap:8px;font-size:13px;font-weight:700}` */
        const val TITLE_GAP: Float = 8f
        const val TITLE_FONT_SIZE: Float = 13f

        /** `.hp-section__head h2 svg{width:15px}` */
        const val ICON_SIZE: Float = 15f

        /** `.hp-section__detail{font-size:12px;line-height:1.5;margin-top:4px}` */
        const val DETAIL_FONT_SIZE: Float = 12f
        const val DETAIL_LINE_HEIGHT: Double = 1.5
        const val DETAIL_GAP: Float = 4f

        /**
         * `.hp-section__detail--inset{padding-inline-start:23px}`: in line with the title past its
         * icon.
         */
        const val DETAIL_INSET: Float = 23f
    }

    /** A pill beside a title. `.hp-badge` */
    object Badge {
        /** `.hp-badge{font-size:12px;font-weight:600;padding:1px 8px}` */
        const val FONT_SIZE: Float = 12f
        const val PADDING_BLOCK: Float = 1f
        const val PADDING_INLINE: Float = 8f
    }

    /** Rows in one bordered list. `.hp-rows`, `.hp-row`, `.hp-rows__foot` */
    object Rows {
        /** `.hp-row{gap:8px 13px;padding:12px 14px 12px 16px}` */
        const val ROW_GAP: Float = 8f
        const val COLUMN_GAP: Float = 13f
        const val PADDING_BLOCK: Float = 12f
        const val PADDING_TRAILING: Float = 14f
        const val PADDING_LEADING: Float = 16f

        /** `.hp-row__icon{width:34px;height:34px}`, `.hp-row__icon svg{width:17px}` */
        const val ICON_SIZE: Float = 34f
        const val ICON_GLYPH: Float = 17f

        /** `.hp-row__title{gap:8px;font-size:13.5px;font-weight:600}` */
        const val TITLE_GAP: Float = 8f
        const val TITLE_FONT_SIZE: Float = 13.5f

        /** `.hp-row__detail{margin-top:3px;font-size:11.5px;line-height:1.45}` */
        const val DETAIL_GAP: Float = 3f
        const val DETAIL_FONT_SIZE: Float = 11.5f
        const val DETAIL_LINE_HEIGHT: Double = 1.45

        /** `.hp-row__link{padding:6px 8px;font-size:13.5px;font-weight:600}` */
        const val LINK_PADDING_BLOCK: Float = 6f
        const val LINK_PADDING_INLINE: Float = 8f
        const val LINK_FONT_SIZE: Float = 13.5f

        /** `.hp-menu__toggle{width:32px;height:32px}`, `.hp-menu__toggle svg{width:18px}` */
        const val MENU_SIZE: Float = 32f
        const val MENU_GLYPH: Float = 18f

        /** `.hp-rows__foot{gap:8px 12px;min-height:52px;padding:9px 12px 9px 16px}` */
        const val FOOT_ROW_GAP: Float = 8f
        const val FOOT_COLUMN_GAP: Float = 12f
        const val FOOT_MIN_HEIGHT: Float = 52f
        const val FOOT_PADDING_BLOCK: Float = 9f
        const val FOOT_PADDING_TRAILING: Float = 12f
        const val FOOT_PADDING_LEADING: Float = 16f

        /** `@media (max-width:479px){.hp-rows__foot{padding:10px 12px}}` */
        const val NARROW_FOOT_PADDING_BLOCK: Float = 10f
        const val NARROW_FOOT_PADDING_INLINE: Float = 12f

        /**
         * `.hp-rows__foot{background:color-mix(in srgb,var(--_hp-surface-2)
         * 55%,var(--_hp-surface))}`
         */
        const val FOOT_PANEL_SHARE: Float = 0.55f

        /** `.hp-rows__note{font-size:12px;line-height:1.5}` */
        const val NOTE_FONT_SIZE: Float = 12f
        const val NOTE_LINE_HEIGHT: Double = 1.5

        /** `.hp-rows__actions{gap:8px}` */
        const val ACTIONS_GAP: Float = 8f

        /**
         * `@media (max-width:479px)`: under it the note hides and the actions run the full width.
         */
        const val NARROW_BELOW: Float = 480f
    }

    /** A small button: a row's, a section's, the save bar's. `.hp-button--small` */
    object SmallButton {
        /** `.hp-button--small{min-height:36px;padding:6px 13px;font-size:14px}` */
        const val MIN_HEIGHT: Float = 36f
        const val PADDING_BLOCK: Float = 6f
        const val PADDING_INLINE: Float = 13f
        const val FONT_SIZE: Float = 14f
    }

    /** An empty list's placeholder. `.hp-empty` */
    object EmptyState {
        /** `.hp-empty{gap:6px;padding:28px 16px}` */
        const val GAP: Float = 6f
        const val PADDING_BLOCK: Float = 28f
        const val PADDING_INLINE: Float = 16f

        /** `.hp-empty__icon{width:40px;height:40px;margin-bottom:4px}`, `svg{width:18px}` */
        const val ICON_SIZE: Float = 40f
        const val ICON_GLYPH: Float = 18f
        const val ICON_GAP: Float = 4f

        /** `.hp-empty__title{font-size:13.5px;font-weight:600}` */
        const val TITLE_FONT_SIZE: Float = 13.5f

        /** `.hp-empty__detail{max-width:24rem;font-size:12px;line-height:1.5}` */
        const val DETAIL_MAX_WIDTH: Float = 384f
        const val DETAIL_FONT_SIZE: Float = 12f
        const val DETAIL_LINE_HEIGHT: Double = 1.5

        /** `.hp-empty__actions{gap:8px;margin-top:8px}` */
        const val ACTIONS_GAP: Float = 8f
    }

    /** The foot of a form that saves several fields at once. `.hp-save-bar` */
    object SaveBar {
        /**
         * `.hp-save-bar{gap:8px 12px;margin-top:24px;min-height:54px;padding:9px 12px 9px
         * 16px;font-size:14px}`
         */
        const val ROW_GAP: Float = 8f
        const val COLUMN_GAP: Float = 12f
        const val MARGIN_TOP: Float = 24f
        const val MIN_HEIGHT: Float = 54f
        const val PADDING_BLOCK: Float = 9f
        const val PADDING_TRAILING: Float = 12f
        const val PADDING_LEADING: Float = 16f
        const val FONT_SIZE: Float = 14f

        /**
         * While there are changes to save, the bar is pinned this far above the foot of the room
         * the page shows, when its place in the form is below it.
         */
        const val PIN_GAP: Float = 8f

        /** The most of the room the pinned bar takes: on less, it stays in its place. */
        const val PIN_MAX_SHARE: Float = 0.5f

        /** `.hp-save-bar__note{gap:8px}`, `.hp-save-bar__note svg{width:17px}` */
        const val NOTE_GAP: Float = 8f
        const val ICON_SIZE: Float = 17f

        /** `.hp-save-bar--unsaved .hp-save-bar__note::before{width:8px;height:8px}` */
        const val DOT_SIZE: Float = 8f

        /** `.hp-save-bar__actions{gap:8px}` */
        const val ACTIONS_GAP: Float = 8f

        /** `@media(max-width:420px){.hp-save-bar__actions{width:100%}}` */
        const val FULL_WIDTH_BELOW: Float = 421f
    }

    /** Controls under a legend, in a bordered panel. `.hp-fieldset` */
    object Fieldset {
        /** `.hp-fieldset{padding:16px;gap:14px}` */
        const val PADDING: Float = 16f
        const val GAP: Float = 14f

        /**
         * `.hp-fieldset legend{font-weight:650;font-size:14.5px;padding:0
         * 6px;margin-inline-start:-6px}`: the legend stands in the top border, which breaks for it.
         */
        const val LEGEND_FONT_SIZE: Float = 14.5f
        const val LEGEND_PADDING: Float = 6f
    }

    /** Several choices under one name. `.hp-choices`, `.hp-check` */
    object Radios {
        /** `.hp-choices{gap:10px}` */
        const val GAP: Float = 10f

        /** `.hp-check{gap:10px;font-size:14.5px}` */
        const val ITEM_GAP: Float = 10f
        const val FONT_SIZE: Float = 14.5f

        /** `.hp-check input{width:18px;height:18px;margin-top:2px}` */
        const val SIZE: Float = 18f
        const val LIFT: Float = 2f

        /**
         * The browser's own radio button, drawn as `accent-color` paints it: a ring, with a dot in
         * the link color when chosen. No rule sizes the dot; it is half the button, as the
         * platforms' own radio buttons draw it.
         */
        const val DOT_SHARE: Float = 0.5f
    }

    /** A large choice that leads onward. `.hp-choice` */
    object Choice {
        /** `.hp-choice{gap:14px;padding:16px}` */
        const val GAP: Float = 14f
        const val PADDING: Float = 16f

        /** `.hp-choice__icon{width:38px;height:38px}`, `.hp-choice__icon svg{width:19px}` */
        const val ICON_SIZE: Float = 38f
        const val ICON_GLYPH: Float = 19f

        /** `.hp-choice__detail{font-size:14px;margin-top:2px}` */
        const val DETAIL_FONT_SIZE: Float = 14f
        const val DETAIL_GAP: Float = 2f

        /** `.hp-choice__chevron{width:18px;height:18px;margin-top:10px}` */
        const val CHEVRON_SIZE: Float = 18f
        const val CHEVRON_LIFT: Float = 10f
    }

    /** The line under a field the person may not change. `.hp-locked` */
    object Locked {
        /** `.hp-locked{gap:6px}`, `.hp-locked svg{width:15px;margin-top:2px}` */
        const val GAP: Float = 6f
        const val ICON_SIZE: Float = 15f
        const val ICON_LIFT: Float = 2f

        /** `.hp-check-wrap .hp-locked{padding-inline-start:28px}` */
        const val CHECKBOX_INSET: Float = 28f
    }

    /** A row's menu and a select's list, as the kit draws `.hp-menu__list`. */
    object Menu {
        /** `.hp-menu__list{top:calc(100% + 4px)}`: the gap between the toggle and the list. */
        const val GAP: Float = 4f

        /** `.hp-menu__list{min-width:180px}` */
        const val MIN_WIDTH: Float = 180f

        /** `.hp-menu__list{padding:4px}` */
        const val PADDING: Float = 4f

        /** `.hp-menu__list{border:1px solid var(--_hp-border)}` */
        const val BORDER_WIDTH: Float = 1f

        /** `.hp-menu__list{box-shadow:0 10px 28px -12px rgba(0,0,0,.25)}` */
        const val SHADOW_Y: Float = 10f
        const val SHADOW_BLUR: Float = 28f
        const val SHADOW_OPACITY: Float = 0.25f

        /** `.hp-menu__item{padding:8px 10px}` */
        const val ITEM_PADDING_BLOCK: Float = 8f
        const val ITEM_PADDING_INLINE: Float = 10f

        /** `.hp-menu__item{font-size:14.5px}` */
        const val ITEM_FONT_SIZE: Double = 14.5
    }
}
