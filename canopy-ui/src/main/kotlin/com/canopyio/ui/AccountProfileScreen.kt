package com.canopyio.ui

import com.canopyio.AccountProfile
import com.canopyio.DirectAuthConfig
import com.canopyio.SignupAnswer
import com.canopyio.SignupField

/**
 * What the profile shows and edits, from the Environment's fields and the profile read: the
 * Environment's own fields the person may see, and of those and the names, the ones they may
 * change.
 */
internal class ProfileForm(config: DirectAuthConfig, words: Words, val profile: AccountProfile) {
    /** The names are managed elsewhere and shown read-only. */
    val managed: Boolean = profile.nameManaged

    /** The Environment's own fields the person sees, in the form's language. */
    val shown: List<LocalizedField> =
        config.signupFields
            .map { LocalizedField.of(it, words) }
            .filter { !it.isBuiltIn && it.personCanSee }

    /** The names as the profile asks them. */
    val names: List<LocalizedField> = NAME_KEYS.map { LocalizedField.name(it, config.signupFields) }

    /** The keys of the fields the person may change. */
    val editable: Set<String> =
        ((if (managed) emptyList() else NAME_KEYS) +
                shown.filter { it.personCanEdit }.map { it.key })
            .toSet()

    /** The answers as saved, as the controls hold them. */
    val saved: Map<String, String> = formValues(profile.profile)

    /** The fields as the profile opens: the names and the answers as saved. */
    val fields: FormFields
        get() =
            FormFields(firstName = profile.firstName, lastName = profile.lastName, profile = saved)

    /**
     * How many of the fields the person may change hold something other than what is saved, as the
     * save bar counts them.
     */
    fun changed(typed: FormFields): Int {
        var count = 0

        if (!managed) {
            count += if (typed.firstName == profile.firstName) 0 else 1
            count += if (typed.lastName == profile.lastName) 0 else 1
        }

        for (asked in shown.filter { it.personCanEdit }) {
            val now = typed.profile[asked.key] ?: ""
            val was = saved[asked.key] ?: ""

            count +=
                if (asked.type == SignupField.Type.CHECKBOX) {
                    if ((now == FormFields.TICKED) == (was == FormFields.TICKED)) 0 else 1
                } else {
                    if (now == was) 0 else 1
                }
        }

        return count
    }

    /**
     * The inputs the save sends, checked first: each name and each answer the person may change,
     * required where the field is.
     */
    fun rules(typed: FormFields): List<InputRule> {
        val rules = mutableListOf<InputRule>()

        if (!managed) {
            rules += InputRule(FieldKey.FIRST_NAME, typed.firstName, required = names[0].required)
            rules += InputRule(FieldKey.LAST_NAME, typed.lastName, required = names[1].required)
        }

        for (asked in shown.filter { it.personCanEdit }) {
            val value = typed.profile[asked.key] ?: ""

            rules +=
                InputRule(
                    FieldKey.Profile(asked.key),
                    if (asked.type == SignupField.Type.CHECKBOX) {
                        if (value == FormFields.TICKED) value else ""
                    } else {
                        value
                    },
                    required = asked.required,
                )
        }

        return rules
    }

    /**
     * The form read as a change to the answers: every field the person may change, by its type. A
     * box left unticked is sent as unticked unless it is optional and was never answered; text left
     * empty takes away the answer given; a number is sent as one where the text reads as one, and
     * otherwise as the text, for the API to refuse with the field named.
     */
    fun change(typed: FormFields): Map<String, SignupAnswer?> {
        val change = linkedMapOf<String, SignupAnswer?>()
        val answered = profile.profile

        for (asked in shown.filter { it.personCanEdit }) {
            val raw = typed.profile[asked.key] ?: ""

            if (asked.type == SignupField.Type.CHECKBOX) {
                val ticked = raw == FormFields.TICKED

                if (ticked || asked.required || answered[asked.key] != null) {
                    change[asked.key] = SignupAnswer.Flag(ticked)
                }

                continue
            }

            val text = raw.trim()

            // Empty takes an answer away; with none given, there is nothing to send.
            if (text.isEmpty()) {
                if (answered[asked.key] != null) {
                    change[asked.key] = null
                }

                continue
            }

            val number = if (NUMBER.matches(text)) text.toDoubleOrNull() else null

            change[asked.key] =
                if (asked.type == SignupField.Type.NUMBER && number != null) {
                    SignupAnswer.Number(number)
                } else {
                    SignupAnswer.Text(text.replace("\r\n", "\n"))
                }
        }

        return change
    }

    companion object {
        /** The most characters a name takes. */
        const val NAME_MAX_LENGTH: Int = 100

        val NAME_KEYS: List<String> = listOf("first_name", "last_name")

        private val NUMBER = Regex("""^-?\d+(\.\d+)?$""")

        /**
         * Saved answers as the controls hold them: text, a number as written, and a ticked box as
         * [FormFields.TICKED]; an unticked box holds nothing.
         */
        fun formValues(answers: Map<String, SignupAnswer>): Map<String, String> {
            val values = linkedMapOf<String, String>()

            for ((key, answer) in answers) {
                when (answer) {
                    is SignupAnswer.Flag ->
                        if (answer.value) {
                            values[key] = FormFields.TICKED
                        }
                    is SignupAnswer.Text -> values[key] = answer.value
                    is SignupAnswer.Number -> values[key] = WordValue.written(answer.value)
                }
            }

            return values
        }
    }
}

/**
 * The profile: the names, then the Environment's own fields the person sees, each they may not
 * change read-only with who may; and, while there is anything to change, the save bar.
 */
internal fun AccountScreens.profile(page: ProfilePage, alert: FormMessage?): ScreenContent {
    val form = ProfileForm(config, words, page.profile)
    val app = mapOf("app" to WordValue.of(config.productDisplayName))
    // A refusal for a field this page does not ask (one that changed since the page was drawn)
    // has no field to sit on.
    val problems = page.problems.filter { it.key in form.editable }
    val stray = page.problems.any { it.key !in form.editable }
    val first = m(AccountWordingKey.PROFILE_FIRST_LABEL)
    val last = m(AccountWordingKey.PROFILE_LAST_LABEL)
    val nameBlocks: List<Block>
    val refused = mutableListOf<ErrorSummaryBlock.Item>()

    if (form.managed) {
        nameBlocks =
            listOf(
                Block.Pair(
                    readOnlyName(FieldKey.FIRST_NAME, first, page.profile.firstName),
                    readOnlyName(FieldKey.LAST_NAME, last, page.profile.lastName),
                ),
                Block.Detail(m(AccountWordingKey.PROFILE_MANAGED)),
            )
    } else {
        val names =
            askFields(
                localized = form.names,
                problems = problems,
                first = first,
                last = last,
                nameMaxLength = ProfileForm.NAME_MAX_LENGTH,
            )

        nameBlocks = names.blocks
        refused += names.refusedItems
    }

    val sections =
        mutableListOf(
            SectionBlock(
                title = m(AccountWordingKey.PROFILE_SECTION_TITLE),
                detail = m(AccountWordingKey.PROFILE_SECTION_DETAIL),
                icon = FormIcon.USER,
                blocks = nameBlocks,
            )
        )

    if (form.shown.isNotEmpty()) {
        val answers =
            askFields(
                localized = form.shown,
                problems = problems,
                first = first,
                last = last,
                locked = m(AccountWordingKey.PROFILE_LOCKED, app),
                values = form.saved,
            )

        refused += answers.refusedItems
        sections +=
            SectionBlock(
                title = m(AccountWordingKey.PROFILE_DETAILS_TITLE),
                detail = m(AccountWordingKey.PROFILE_DETAILS_DETAIL, app),
                icon = FormIcon.CODES,
                blocks = answers.blocks,
            )
    }

    val content =
        ScreenContent(
            heading = m(AccountWordingKey.TITLE),
            subtitle = m(AccountWordingKey.SUBTITLE),
            alert =
                alert
                    ?: if (stray) {
                        FormMessage(
                            FormMessage.Tone.ERROR,
                            m(AccountWordingKey.PROFILE_FIELDS_CHANGED),
                        )
                    } else {
                        null
                    },
            tabs = tabs(CanopyAccountStart.PROFILE),
            wide = true,
        )

    // With nothing the person may change there is nothing to save.
    if (form.editable.isEmpty()) {
        return content.copy(sections = listOf(sections.map { Block.Section(it) }))
    }

    val summary =
        if (refused.size > 1) ErrorSummaryBlock(t(WordingKey.FIELDS_SUMMARY), refused) else null

    return content.copy(
        sections =
            listOf(
                listOfNotNull<Block>(summary?.let { Block.ErrorSummary(it) }) +
                    sections.map { Block.Section(it) } +
                    Block.SaveBar(saveBar(page, form, problems.size))
            ),
        focus =
            if (summary != null) FocusTarget.ErrorSummary
            else refused.firstOrNull()?.let { FocusTarget.Field(it.field) },
    )
}

/**
 * The save bar: where the changes stand, kept as the person types, and Discard and Save while there
 * is something to save.
 */
private fun AccountScreens.saveBar(
    page: ProfilePage,
    form: ProfileForm,
    refusedCount: Int,
): SaveBarBlock {
    val count = form.changed(fields)
    val drawn =
        when {
            refusedCount > 0 -> SaveBarBlock.State.REFUSED
            page.saved -> SaveBarBlock.State.SAVED
            else -> SaveBarBlock.State.CLEAN
        }
    val state: SaveBarBlock.State
    val note: String

    // As drawn, the bar says what was last done; a form drawn again with changes still in it
    // (kept from a save refused for a field it does not draw) says so from the start. Once the
    // person edits, it says where the changes stand.
    if ((page.edited || drawn == SaveBarBlock.State.CLEAN) && count > 0) {
        state = SaveBarBlock.State.UNSAVED
        note = m(AccountWordingKey.PROFILE_FOOTER_UNSAVED, mapOf("count" to WordValue.of(count)))
    } else if (page.edited) {
        state = SaveBarBlock.State.CLEAN
        note = m(AccountWordingKey.PROFILE_FOOTER_CLEAN)
    } else {
        state = drawn
        note =
            when (drawn) {
                SaveBarBlock.State.REFUSED ->
                    m(
                        AccountWordingKey.PROFILE_FOOTER_REFUSED,
                        mapOf("count" to WordValue.of(refusedCount)),
                    )
                SaveBarBlock.State.SAVED -> m(AccountWordingKey.PROFILE_FOOTER_SAVED)
                else -> m(AccountWordingKey.PROFILE_FOOTER_PLAIN)
            }
    }

    val offers = state == SaveBarBlock.State.UNSAVED || state == SaveBarBlock.State.REFUSED

    return SaveBarBlock(
        state = state,
        saving = activity?.action == FormAction.SaveProfile,
        note = note,
        discard =
            if (offers) {
                button(
                    m(AccountWordingKey.PROFILE_DISCARD),
                    FormAction.DiscardProfile,
                    style = ButtonStyle.SECONDARY,
                    isMain = false,
                )
            } else {
                null
            },
        save =
            if (offers) button(m(AccountWordingKey.PROFILE_SAVE), FormAction.SaveProfile) else null,
    )
}
