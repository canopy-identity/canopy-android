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
}
