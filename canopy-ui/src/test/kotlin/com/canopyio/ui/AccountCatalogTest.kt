package com.canopyio.ui

import com.canopyio.DirectAuthText
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The account form's catalog states: each named as the iOS catalog names it, in the iOS groups, and
 * each screen described as values (its head, alert, focus and every block with the words that
 * matter), held in `account-catalog.txt` so a change to any state's screen, or a state with no
 * description, fails here.
 */
class AccountCatalogTest {
    private val entries = AccountCatalogStates(JSONObject(FormFixtures.configJson()), WORDS).build()

    @Test
    fun theGroupsAreTheIosGroupsInOrder() {
        assertEquals(
            AccountCatalogStates.GROUPS,
            entries.map { it.id.substringBefore('/') }.distinct(),
        )
    }

    @Test
    fun everyStateIsNamedAsTheIosCatalogNamesIt() {
        for (entry in entries) {
            val name = accountStateName(entry.state)

            assertTrue(
                "${entry.id} is not $name",
                entry.id == name || entry.id.startsWith("$name~"),
            )
        }
    }

    @Test
    fun noTwoStatesShareAName() {
        val ids = entries.map { it.id }

        assertEquals(
            ids.groupBy { it }.filter { it.value.size > 1 }.keys.toString(),
            ids.size,
            ids.toSet().size,
        )
    }

    @Test
    fun everyStateHasAHeadingInTheAccountWords() {
        for (entry in entries) {
            val content = entry.content()

            assertNotNull(entry.id, content.heading)
            assertFalse(entry.id, content.heading.orEmpty().startsWith("authHosted."))
            assertFalse(entry.id, content.toString().contains("authHosted.mfaManage."))
        }
    }

    @Test
    fun noSentenceKeepsAPlaceholder() {
        for (entry in entries) {
            assertFalse(entry.id, entry.state.alert?.text.orEmpty().contains("{{"))
            assertFalse(entry.id, entry.content().toString().contains("{{"))
        }
    }

    @Test
    fun theStatesTheIosCatalogListsAreHere() {
        val ids = entries.map { it.id }.toSet()

        for (id in
            listOf(
                "account-security/two-step-off",
                "account-security/two-step-off~no-passkeys",
                "account-security/two-step-on-trusted~busy",
                "account-profile/open",
                "account-profile/managed-open~read-only",
                "account-profile/refused~stray",
                "account-ended/signed-out",
                "account-password/open~set-email-code",
                "account-email/sso-managed-code-sent",
                "account-linked/unlink~unlinking",
                "account-step-up/regenerate~codes-only",
                "account-first-proof/remove-passkey~no-proof",
                "account-add-method/open~totp-only",
                "account-add-totp/no-app",
                "account-add-key/passkey~unsupported",
                "account-codes/unticked",
                "account-confirm/sign-out-everywhere~this-device",
            )) {
            assertTrue(id, id in ids)
        }
    }

    @Test
    fun everyStateIsDescribedAsItDraws() {
        val described = entries.associate { it.id to describe(it.content()) }
        val held = expected()
        val actual = described.entries.joinToString("\n") { (id, text) -> "== $id\n$text" } + "\n"

        File("build/account-catalog-actual.txt").writeText(actual)

        assertEquals(
            "states with no description: ${described.keys - held.keys}",
            emptySet<String>(),
            described.keys - held.keys,
        )
        assertEquals(
            "descriptions of no state: ${held.keys - described.keys}",
            emptySet<String>(),
            held.keys - described.keys,
        )

        for ((id, text) in described) {
            assertEquals(id, held[id], text)
        }
    }

    private fun expected(): Map<String, String> {
        val stream =
            javaClass.classLoader?.getResourceAsStream("account-catalog.txt") ?: return emptyMap()
        val lines = stream.bufferedReader().use { it.readText() }
        val held = linkedMapOf<String, String>()

        for (chunk in lines.split("\n== ").map { it.removePrefix("== ") }) {
            if (chunk.isBlank()) {
                continue
            }

            val id = chunk.substringBefore('\n')

            held[id] = chunk.substringAfter('\n').trimEnd('\n')
        }

        return held
    }

    companion object {
        /** The account form's words, as the text read naming the account form answers them. */
        internal val WORDS: Words by lazy {
            val case = FormFixtures.cases.first { it.getString("name") == "config-reads-account" }
            val data =
                case
                    .getJSONArray("steps")
                    .getJSONObject(0)
                    .getJSONArray("exchanges")
                    .getJSONObject(0)
                    .getJSONObject("response")
                    .getJSONObject("body")
                    .getJSONObject("data")

            Words(DirectAuthText.fromJson(data))
        }

        /** A screen as values: its head, alert, focus, then each block, one per line. */
        internal fun describe(content: ScreenContent): String {
            val lines = mutableListOf<String>()

            content.back?.let { lines += "back: ${it.label}" }
            lines += "heading: ${content.heading}"
            content.subtitle?.let { lines += "subtitle: $it" }
            content.mark?.let {
                lines += "mark: ${it.icon}${it.tone?.let { tone -> " $tone" } ?: ""}"
            }
            content.tabs?.let { tabs ->
                lines +=
                    "tabs: " +
                        tabs.tabs.joinToString(" | ") {
                            if (it.current) "[${it.label}]" else it.label
                        }
            }
            content.alert?.let { lines += "alert: ${it.tone.rawValue}: ${it.text}" }
            content.focus?.let { lines += "focus: ${focus(it)}" }

            if (content.wide) {
                lines += "wide"
            }

            if (content.cancel != null) {
                lines += "cancel: ${content.cancel.label}"
            }

            for (section in content.sections) {
                lines += "part"
                section.forEach { lines += block(it, "  ") }
            }

            return lines.joinToString("\n")
        }

        private fun focus(target: FocusTarget): String =
            when (target) {
                is FocusTarget.Field -> "field ${target.key}"
                is FocusTarget.Button -> "button ${target.action}"
                FocusTarget.ErrorSummary -> "error summary"
            }

        private fun field(field: FieldBlock): String =
            listOfNotNull(
                    "field ${field.key} ${field.role} \"${field.label}\"",
                    field.hint?.let { "hint \"$it\"" },
                    field.note?.let { "note \"$it\"" },
                    field.error?.let { "error \"$it\"" },
                    field.optional?.let { "optional" },
                    field.locked?.let { "locked \"$it\"" },
                    if (field.readOnly) "read-only" else null,
                    if (field.disabled) "disabled" else null,
                )
                .joinToString(" ")

        private fun signup(field: SignupFieldBlock): String =
            listOfNotNull(
                    "signup ${field.key} ${field.control::class.simpleName} \"${field.label}\"",
                    field.hint?.let { "hint \"$it\"" },
                    field.note?.let { "note \"$it\"" },
                    field.error?.let { "error \"$it\"" },
                    field.optional?.let { "optional" },
                    field.shown?.let { "shows \"$it\"" },
                    field.locked?.let { "locked \"$it\"" },
                    if (field.readOnly) "read-only" else null,
                    if (field.disabled) "disabled" else null,
                )
                .joinToString(" ")

        private fun button(button: ButtonBlock): String =
            listOfNotNull(
                    "button ${button.style} \"${button.label}\"",
                    button.icon?.let { "icon $it" },
                    if (button.busy) "busy \"${button.busyLabel ?: ""}\"" else null,
                    if (button.disabled) "disabled" else null,
                )
                .joinToString(" ")

        private fun action(action: RowAction): String =
            when (action) {
                is RowAction.Button -> "button \"${action.label}\""
                is RowAction.Link -> "link \"${action.label}\""
                is RowAction.Menu ->
                    "menu \"${action.label}\" (" +
                        action.items.joinToString(", ") {
                            it.label +
                                (if (it.danger) " danger" else "") +
                                (if (it.disabled) " disabled" else "")
                        } +
                        ")"
            }

        private fun sectionButton(button: SectionButton): String =
            "${button.style} \"${button.label}\"" + (button.icon?.let { " icon $it" } ?: "")

        private fun block(block: Block, indent: String): List<String> {
            val deeper = "$indent  "
            val children = { blocks: List<Block> -> blocks.flatMap { block(it, deeper) } }

            return when (block) {
                is Block.Field -> listOf(indent + field(block.field))
                is Block.CodeField -> listOf(indent + "code " + field(block.field))
                is Block.SignupField -> listOf(indent + signup(block.field))
                is Block.Pair ->
                    listOf(indent + "pair") +
                        listOf(deeper + signup(block.start), deeper + signup(block.end))
                is Block.Button -> listOf(indent + button(block.button))
                is Block.Actions ->
                    listOf(indent + "actions") + block.buttons.map { deeper + button(it) }
                is Block.Links ->
                    listOf(
                        indent +
                            "links " +
                            block.links.joinToString(" | ") {
                                (if (it.back) "< " else "") + "\"${it.label}\""
                            }
                    )
                is Block.Paragraph -> listOf(indent + "paragraph \"${block.text}\"")
                is Block.Detail -> listOf(indent + "detail \"${block.text}\"")
                is Block.Hint -> listOf(indent + "hint \"${block.text}\"")
                is Block.Notice ->
                    listOf(
                        indent + "notice ${block.message.tone.rawValue} \"${block.message.text}\""
                    )
                is Block.ErrorSummary ->
                    listOf(indent + "error summary \"${block.summary.title}\"") +
                        block.summary.items.map { "$deeper${it.field} \"${it.text}\"" }
                is Block.CopyBox ->
                    listOf(
                        indent +
                            "copy \"${block.box.value}\" \"${block.box.copy}\"" +
                            (block.box.label?.let { " label \"$it\"" } ?: "")
                    )
                is Block.CodeGrid -> listOf(indent + "codes ${block.grid.codes.joinToString(" ")}")
                is Block.Section -> {
                    val section = block.section

                    listOf(
                        indent +
                            listOfNotNull(
                                    "section \"${section.title}\"",
                                    section.icon?.let { "icon $it" },
                                    section.badge?.let { "badge ${it.tone} \"${it.text}\"" },
                                    section.detail?.let { "detail \"$it\"" },
                                )
                                .joinToString(" ")
                    ) + children(section.blocks)
                }
                is Block.Rows ->
                    listOf(indent + "rows") +
                        block.rows.rows.map { row ->
                            deeper +
                                listOfNotNull(
                                        "row \"${row.title}\"",
                                        row.mark?.let {
                                            when (it) {
                                                is RowMark.Icon -> "icon ${it.icon}"
                                                is RowMark.Provider -> "provider ${it.mark}"
                                            }
                                        },
                                        row.badges
                                            .takeIf { it.isNotEmpty() }
                                            ?.joinToString(", ", "badges ") {
                                                "${it.tone} \"${it.text}\""
                                            },
                                        row.detail?.let { "detail \"$it\"" },
                                        row.action?.let { action(it) },
                                    )
                                    .joinToString(" ")
                        } +
                        listOfNotNull(
                            block.rows.footer?.let { footer ->
                                deeper +
                                    "foot \"${footer.noteText}\"" +
                                    footer.note
                                        .filter { it.bold }
                                        .joinToString("") { " bold \"${it.text}\"" } +
                                    footer.actions.joinToString("") {
                                        " [${sectionButton(it)}]"
                                    }
                            }
                        )
                is Block.EmptyState -> {
                    val empty = block.empty

                    listOf(
                        indent +
                            listOfNotNull(
                                    "empty \"${empty.title}\"",
                                    empty.icon?.let { "icon $it" },
                                    empty.detail?.let { "detail \"$it\"" },
                                    empty.action?.let { "[${sectionButton(it)}]" },
                                )
                                .joinToString(" ")
                    )
                }
                is Block.SaveBar -> {
                    val bar = block.bar

                    listOf(
                        indent +
                            listOfNotNull(
                                    "save bar ${bar.state} \"${bar.note}\"",
                                    if (bar.saving) "saving" else null,
                                    bar.discard?.let { button(it) },
                                    bar.save?.let { button(it) },
                                )
                                .joinToString(" ")
                    )
                }
                is Block.Fieldset ->
                    listOf(indent + "fieldset \"${block.fieldset.legend}\"") +
                        children(block.fieldset.blocks)
                is Block.Radios ->
                    listOf(
                        indent +
                            "radios \"${block.radios.accessibilityLabel}\" " +
                            block.radios.items.joinToString(" | ") {
                                if (it.selected) "(*) ${it.text}" else "( ) ${it.text}"
                            } +
                            (if (block.radios.disabled) " disabled" else "")
                    )
                is Block.Choice ->
                    listOf(
                        indent +
                            "choice ${block.choice.icon} \"${block.choice.title}\" " +
                            "\"${block.choice.detail}\""
                    )
                is Block.Body -> listOf(indent + "body") + children(block.blocks)
                is Block.Group -> listOf(indent + "group") + children(block.group.blocks)
                is Block.Disclosure ->
                    listOf(indent + "disclosure \"${block.disclosure.title}\"") +
                        children(block.disclosure.blocks)
                is Block.MethodRows ->
                    listOf(indent + "methods") +
                        block.rows.rows.map { "$deeper${it.icon} \"${it.title}\" \"${it.detail}\"" }
                is Block.Step -> listOf(indent + "step ${block.number} \"${block.title}\"")
                else -> listOf(indent + block::class.simpleName)
            }
        }
    }
}
