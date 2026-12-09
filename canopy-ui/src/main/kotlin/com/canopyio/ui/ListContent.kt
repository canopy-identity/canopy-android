package com.canopyio.ui

/** The tabs between sibling screens, the current one marked. */
internal data class TabsBlock(
    val tabs: List<Tab>,
    /** What a screen reader calls the tabs. */
    val accessibilityLabel: String,
) {
    data class Tab(
        val label: String,
        val icon: FormIcon,
        val current: Boolean,
        val action: FormAction,
    )
}

/** A pill beside a title: in the link color, or a warning in amber. */
internal data class BadgeBlock(val text: String, val tone: Tone = Tone.PLAIN) {
    enum class Tone {
        PLAIN,
        WARNING,
    }
}

/**
 * A titled section of a settings screen: an icon and a title with its badge, a line saying what it
 * holds, set in line with the title, and its blocks.
 */
internal data class SectionBlock(
    val title: String,
    val detail: String? = null,
    val icon: FormIcon? = null,
    val badge: BadgeBlock? = null,
    val blocks: List<Block>,
)

/** The tile at a row's start: an icon, or a provider's mark. */
internal sealed class RowMark {
    data class Icon(val icon: FormIcon) : RowMark()

    data class Provider(val mark: ProviderMark) : RowMark()
}

/** One item of a row's menu: one that opens a screen, or one that acts at once. */
internal data class MenuItem(
    val label: String,
    val action: FormAction,
    /**
     * Acts at once rather than opening a screen: like every button, it cannot be pressed while a
     * request is out.
     */
    val acts: Boolean = false,
    /** Ends or removes something, drawn in red. */
    val danger: Boolean = false,
    /** A request is out and the item acts. */
    val disabled: Boolean = false,
)

/** What stands at a row's end. */
internal sealed class RowAction {
    /** A small button that opens a screen. */
    data class Button(val label: String, val action: FormAction) : RowAction()

    /** A quiet text action. */
    data class Link(val label: String, val action: FormAction) : RowAction()

    /** The "⋯" menu, named for a screen reader ("Pixel actions"). */
    data class Menu(val label: String, val items: List<MenuItem>) : RowAction()
}

/** A row in a list, such as a method, a session or a device. */
internal data class ListRow(
    val mark: RowMark? = null,
    val title: String,
    val badges: List<BadgeBlock> = emptyList(),
    val detail: String? = null,
    val action: RowAction? = null,
)

/** A run of a footer's note: words, or a count drawn bold. */
internal data class NoteRun(val text: String, val bold: Boolean)

/** How a section's own button is drawn. */
internal enum class SectionButtonStyle {
    PRIMARY,
    SECONDARY,
    /** One that ends or removes something: outlined in red inside a list's footer. */
    DANGER,
}

/**
 * A section's own action, a small button in a list's footer or an empty list's placeholder. It
 * opens a screen, so it stays live while a request is out.
 */
internal data class SectionButton(
    val label: String,
    val action: FormAction,
    val style: SectionButtonStyle,
    val icon: FormIcon? = null,
)

/** The foot of a list: a note, and the section's actions. */
internal data class RowsFooter(val note: List<NoteRun>, val actions: List<SectionButton>) {
    /** The note's words, as a screen reader reads them. */
    val noteText: String
        get() = note.joinToString("") { it.text }
}

/** Rows in one bordered list, ending in a footer when it has one. */
internal data class RowsBlock(val rows: List<ListRow>, val footer: RowsFooter? = null)

/** An empty list's placeholder. */
internal data class EmptyStateBlock(
    val icon: FormIcon? = null,
    val title: String,
    val detail: String? = null,
    val action: SectionButton? = null,
)

/**
 * The foot of a form that saves several fields at once: a line saying where the changes stand, and
 * Discard and Save while there is something to save.
 */
internal data class SaveBarBlock(
    val state: State,
    /** The save is out. */
    val saving: Boolean,
    val note: String,
    /** Discard and Save, while there is something to save. */
    val discard: ButtonBlock? = null,
    val save: ButtonBlock? = null,
) {
    /** Where the changes stand, which decides the bar's colors and its mark. */
    enum class State {
        /** Nothing changed since the form was drawn, or every change undone. */
        CLEAN,
        /** The changes were just saved. */
        SAVED,
        /** The save was refused for a field. */
        REFUSED,
        /** Something is changed and not saved. */
        UNSAVED,
    }
}

/** Controls under a legend, in a bordered panel, as the step-up's "Verify it's you" is held. */
internal data class FieldsetBlock(val legend: String, val blocks: List<Block>)

/** Several choices under one name, one of them chosen, as radio buttons. */
internal data class RadioChoicesBlock(
    val items: List<Item>,
    /** What a screen reader calls the group. */
    val accessibilityLabel: String,
    /** A request is out: nothing can be chosen. */
    val disabled: Boolean = false,
) {
    data class Item(val text: String, val selected: Boolean, val action: FormAction)
}

/** A large choice that leads onward: its icon, title and detail. */
internal data class ChoiceBlock(
    val icon: FormIcon,
    val title: String,
    val detail: String,
    val action: FormAction,
)
