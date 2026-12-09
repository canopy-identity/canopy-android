package com.canopyio.ui

import com.canopyio.SignupAnswer
import com.canopyio.SignupField
import com.canopyio.SignupFieldProblem
import java.net.URI

/**
 * A sign-up field as the form's language reads it: a field of the Environment's own with the
 * wording its text holds for that language (`signupFields.<key>.*`), and the field's own where it
 * holds none.
 */
internal data class LocalizedField(
    val key: String,
    val type: SignupField.Type,
    val required: Boolean,
    val personCanSee: Boolean,
    val personCanEdit: Boolean,
    val maxLength: Int?,
    val min: Double?,
    val max: Double?,
    val label: String,
    val helpText: String?,
    val patternMessage: String?,
    val choices: List<ChoiceOption>,
) {
    val isBuiltIn: Boolean
        get() = type == SignupField.Type.BUILT_IN

    /** Whether the person sees the field: every name, and an own field the Environment shows. */
    val visible: Boolean
        get() = isBuiltIn || personCanSee

    companion object {
        /**
         * A name as the profile asks it: required only where the Environment's list holds it so.
         */
        fun name(key: String, list: List<SignupField>): LocalizedField =
            LocalizedField(
                key = key,
                type = SignupField.Type.BUILT_IN,
                required = list.any { it.key == key && it.required },
                personCanSee = true,
                personCanEdit = true,
                maxLength = null,
                min = null,
                max = null,
                label = "",
                helpText = null,
                patternMessage = null,
                choices = emptyList(),
            )

        fun of(field: SignupField, words: Words): LocalizedField {
            val prefix = "signupFields.${field.key}"
            val own = { key: String, fallback: String ->
                words.text.texts["$prefix.$key"] ?: fallback
            }
            val builtIn = field.type == SignupField.Type.BUILT_IN

            return LocalizedField(
                key = field.key,
                type = field.type,
                required = field.required,
                personCanSee = field.personCanSee == true,
                personCanEdit = field.personCanEdit == true,
                maxLength = field.maxLength,
                min = field.min,
                max = field.max,
                label = if (builtIn) field.label ?: "" else own("label", field.label ?: field.key),
                helpText =
                    if (builtIn) field.helpText else field.helpText?.let { own("helpText", it) },
                patternMessage =
                    if (builtIn) field.patternMessage
                    else field.patternMessage?.let { own("patternMessage", it) },
                choices =
                    if (builtIn) emptyList()
                    else
                        field.choices.orEmpty().map {
                            ChoiceOption(it.value, own("choices.${it.value}", it.label))
                        },
            )
        }
    }
}

/**
 * The fields a form asks, described: each block in the list's order, the list of refused fields
 * when more than one was refused, and what takes focus.
 */
internal data class AskedFields(
    /**
     * The fields, the page's own email and password where the list places them, and the two names
     * side by side where one follows the other.
     */
    val blocks: List<Block>,
    /** The list of refused fields, which goes first in the form. */
    val summary: ErrorSummaryBlock?,
    /** The refused fields, in the list's order. */
    val refused: List<FieldKey>,
    /** The refused fields as the list of them names each. */
    val refusedItems: List<ErrorSummaryBlock.Item> = emptyList(),
    /** A refusal named a field this form does not draw. */
    val stray: Boolean,
    /** The first field that takes typing, which the form opens on. */
    val opening: FieldKey?,
) {
    /** What takes focus: the list of refused fields, else the first refused, else the opening. */
    val focus: FocusTarget?
        get() =
            if (summary != null) FocusTarget.ErrorSummary
            else (refused.firstOrNull() ?: opening)?.let { FocusTarget.Field(it) }
}

/**
 * The sign-up fields a form asks, in the form's language, with each refused field's error beside
 * it.
 *
 * @param first what the form calls the first name.
 * @param last what the form calls the last name.
 * @param email the page's own email field, drawn where the list places it.
 * @param password the page's own password field, drawn where the list places it.
 * @param confirm the page's field that takes the password again, drawn after it.
 * @param submit the action of the form the fields are in, which checks them.
 */
internal fun Describing.askFields(
    list: List<SignupField>,
    problems: List<SignupFieldProblem>,
    first: String,
    last: String,
    email: FieldBlock?,
    password: FieldBlock?,
    confirm: FieldBlock? = null,
    submit: FormAction,
): AskedFields =
    askFields(
        localized = list.map { LocalizedField.of(it, words) },
        problems = problems,
        first = first,
        last = last,
        email = email,
        password = password,
        confirm = confirm,
        submit = submit,
    )

/**
 * The fields of `localized` a form asks, as [askFields] draws them.
 *
 * @param locked the line under a field the person sees and may not change; with one, such a field
 *   is drawn read-only, showing its answer in `values`.
 * @param values the answers a read-only field shows, by key, as the controls hold them.
 * @param nameMaxLength the most characters a name takes.
 */
internal fun Describing.askFields(
    localized: List<LocalizedField>,
    problems: List<SignupFieldProblem>,
    first: String,
    last: String,
    email: FieldBlock? = null,
    password: FieldBlock? = null,
    confirm: FieldBlock? = null,
    submit: FormAction? = null,
    locked: String? = null,
    values: Map<String, String> = emptyMap(),
    nameMaxLength: Int? = null,
): AskedFields {
    val errors = mutableMapOf<String, String>()

    for (problem in problems) {
        val asked =
            localized.firstOrNull {
                it.key == problem.key && it.key != "email" && it.key != "password" && it.visible
            } ?: continue

        if (asked.key !in errors) {
            errors[asked.key] = signupProblemText(asked, problem)
        }
    }

    val drawn = mutableListOf<Pair<String, Block>>()
    val refused = mutableListOf<ErrorSummaryBlock.Item>()
    var opening: FieldKey? = null

    for (asked in localized) {
        if (asked.key == "email" || asked.key == "password") {
            val own = if (asked.key == "email") email else password

            if (own != null) {
                drawn += asked.key to Block.Field(own)

                if (!own.readOnly) {
                    opening = opening ?: own.key
                }
            }

            if (asked.key == "password" && password != null && confirm != null) {
                drawn += "confirm_password" to Block.Field(confirm)
            }

            continue
        }

        if (!asked.visible) {
            continue
        }

        var made = control(asked, errors[asked.key], first, last, submit)

        if (asked.isBuiltIn) {
            made = made.copy(maxLength = nameMaxLength)
        } else if (locked != null && !asked.personCanEdit) {
            made = lockedControl(made, asked, values[asked.key] ?: "", locked)
        }

        drawn += asked.key to Block.SignupField(made)

        if (made.control != SignupFieldBlock.Control.Checkbox && !made.readOnly) {
            opening = opening ?: made.key
        }

        if (asked.key in errors) {
            refused +=
                ErrorSummaryBlock.Item(
                    if (made.control == SignupFieldBlock.Control.Checkbox) labelText(made.label)
                    else made.label,
                    made.key,
                )
        }
    }

    return AskedFields(
        blocks = paired(drawn),
        summary =
            if (refused.size > 1) ErrorSummaryBlock(t(WordingKey.FIELDS_SUMMARY), refused)
            else null,
        refused = refused.map { it.field },
        refusedItems = refused,
        stray = problems.any { it.key !in errors },
        opening = opening,
    )
}

/** One field as the control its type takes; a name as a text field. */
private fun Describing.control(
    asked: LocalizedField,
    error: String?,
    first: String,
    last: String,
    submit: FormAction?,
): SignupFieldBlock {
    val optional = if (asked.required) null else t(WordingKey.COMMON_OPTIONAL)

    if (asked.isBuiltIn) {
        val isFirst = asked.key == "first_name"
        val label = if (isFirst) first else last

        return SignupFieldBlock(
            key = if (isFirst) FieldKey.FIRST_NAME else FieldKey.LAST_NAME,
            role = if (isFirst) FieldRole.GIVEN_NAME else FieldRole.FAMILY_NAME,
            control = SignupFieldBlock.Control.Text,
            label = label,
            error = error,
            optional = optional,
            required = asked.required,
            disabled = activity != null,
            submit = submit,
            accessibilityLabel = Screens.spoken(label, optional),
            accessibilityHint = Screens.described(error),
        )
    }

    val hint = asked.helpText
    val count =
        asked.maxLength?.let {
            CharacterCount(it, t(WordingKey.FIELDS_LIMIT, mapOf("max" to WordValue.of(it))))
        }
    val made =
        SignupFieldBlock(
            key = FieldKey.Profile(asked.key),
            role = FieldRole.TEXT,
            control = SignupFieldBlock.Control.Text,
            label = asked.label,
            hint = hint,
            error = error,
            optional = optional,
            required = asked.required,
            disabled = activity != null,
            submit = submit,
            accessibilityLabel = Screens.spoken(asked.label, optional),
            accessibilityHint = Screens.described(error, hint),
        )

    return when (asked.type) {
        SignupField.Type.CHECKBOX ->
            made.copy(
                role = FieldRole.CHECK,
                control = SignupFieldBlock.Control.Checkbox,
                accessibilityLabel = Screens.spoken(labelText(asked.label), optional),
            )
        SignupField.Type.DROPDOWN ->
            made.copy(
                role = FieldRole.CHOICE,
                control =
                    SignupFieldBlock.Control.Dropdown(asked.choices, t(WordingKey.FIELDS_CHOOSE)),
            )
        SignupField.Type.LONG_TEXT ->
            made.copy(
                role = FieldRole.LONG_TEXT,
                control = SignupFieldBlock.Control.LongText,
                count = count,
            )
        SignupField.Type.NUMBER -> {
            // The range is what the error says, so it is not said twice.
            val note = if (error == null) signupRangeText(asked) else null

            made.copy(
                role = FieldRole.NUMBER,
                control = SignupFieldBlock.Control.Number,
                note = note,
                accessibilityHint = Screens.described(error, hint, note),
            )
        }
        else -> made.copy(count = count)
    }
}

/**
 * A field the person sees and may not change: its answer read-only, with the line saying who may
 * change it, required of nobody; a choice shows as the words it is offered under.
 */
private fun lockedControl(
    made: SignupFieldBlock,
    asked: LocalizedField,
    value: String,
    locked: String,
): SignupFieldBlock {
    val dropdown = made.control is SignupFieldBlock.Control.Dropdown
    val held =
        made.copy(
            readOnly = true,
            locked = locked,
            optional = null,
            required = false,
            error = null,
            count = null,
            note = null,
            shown =
                if (dropdown) asked.choices.firstOrNull { it.value == value }?.label ?: value
                else value,
            accessibilityLabel =
                if (asked.type == SignupField.Type.CHECKBOX) labelText(asked.label)
                else asked.label,
            accessibilityHint = Screens.described(asked.helpText, locked),
        )

    // A choice shows as words in a field, as the web form draws it read-only.
    return if (dropdown) {
        held.copy(control = SignupFieldBlock.Control.Text, role = FieldRole.TEXT)
    } else {
        held
    }
}

/** A name read-only, as the profile shows a name the person may not change. */
internal fun readOnlyName(key: FieldKey, label: String, value: String): SignupFieldBlock =
    SignupFieldBlock(
        key = key,
        role = if (key == FieldKey.FIRST_NAME) FieldRole.GIVEN_NAME else FieldRole.FAMILY_NAME,
        control = SignupFieldBlock.Control.Text,
        label = label,
        required = false,
        readOnly = true,
        shown = value,
        accessibilityLabel = label,
    )

/** The drawn fields, the two names sharing a row where one follows the other. */
private fun paired(drawn: List<Pair<String, Block>>): List<Block> {
    val names = setOf("first_name", "last_name")
    val blocks = mutableListOf<Block>()
    var index = 0

    while (index < drawn.size) {
        val current = drawn[index]
        val next = drawn.getOrNull(index + 1)
        val start = current.second as? Block.SignupField
        val end = next?.second as? Block.SignupField

        if (current.first in names && next?.first in names && start != null && end != null) {
            blocks += Block.Pair(start.field, end.field)
            index += 2

            continue
        }

        blocks += current.second
        index += 1
    }

    return blocks
}

/**
 * What a refused field says beside it, each refusal code in its own words. A pattern the customer
 * wrote a sentence for says theirs.
 */
internal fun Describing.signupProblemText(
    asked: LocalizedField,
    problem: SignupFieldProblem,
): String {
    val formats = ValueFormats(words.text.language)
    val custom = !asked.isBuiltIn

    return when (problem.code) {
        SignupFieldProblem.Code.REQUIRED ->
            when {
                asked.key == "first_name" -> t(WordingKey.FIELDS_FIRST_NAME_REQUIRED)
                asked.key == "last_name" -> t(WordingKey.FIELDS_LAST_NAME_REQUIRED)
                custom && asked.type == SignupField.Type.DROPDOWN ->
                    t(WordingKey.FIELDS_REQUIRED_CHOICE)
                custom && asked.type == SignupField.Type.CHECKBOX ->
                    t(WordingKey.FIELDS_REQUIRED_CHECK)
                else -> t(WordingKey.FIELDS_REQUIRED)
            }
        SignupFieldProblem.Code.TOO_LONG -> {
            val max = problem.maxLength ?: (if (custom) asked.maxLength else null) ?: 0

            t(
                WordingKey.FIELDS_TOO_LONG,
                mapOf("max" to formats.value(max.toDouble())),
            )
        }
        SignupFieldProblem.Code.NOT_A_NUMBER -> t(WordingKey.FIELDS_NOT_A_NUMBER)
        SignupFieldProblem.Code.TOO_LOW,
        SignupFieldProblem.Code.TOO_HIGH -> {
            val min = asked.min
            val max = asked.max

            if (custom && min != null && max != null) {
                t(
                    WordingKey.FIELDS_NUMBER_BETWEEN,
                    mapOf("min" to formats.value(min), "max" to formats.value(max)),
                )
            } else if (problem.code == SignupFieldProblem.Code.TOO_LOW) {
                t(
                    WordingKey.FIELDS_NUMBER_MIN,
                    mapOf("min" to formats.value(problem.min ?: min ?: 0.0)),
                )
            } else {
                t(
                    WordingKey.FIELDS_NUMBER_MAX,
                    mapOf("max" to formats.value(problem.max ?: max ?: 0.0)),
                )
            }
        }
        SignupFieldProblem.Code.NOT_A_CHOICE -> t(WordingKey.FIELDS_NOT_A_CHOICE)
        SignupFieldProblem.Code.NOT_ONE_LINE -> t(WordingKey.FIELDS_ONE_LINE)
        SignupFieldProblem.Code.PATTERN ->
            (if (custom) asked.patternMessage else null) ?: t(WordingKey.FIELDS_FORMAT)
        else -> t(WordingKey.FIELDS_FORMAT)
    }
}

/** The line under a number field that states its range, where it has one. */
internal fun Describing.signupRangeText(asked: LocalizedField): String? {
    val formats = ValueFormats(words.text.language)
    val min = asked.min
    val max = asked.max

    return when {
        min != null && max != null ->
            t(
                WordingKey.FIELDS_RANGE_BETWEEN,
                mapOf("min" to formats.value(min), "max" to formats.value(max)),
            )
        min != null -> t(WordingKey.FIELDS_RANGE_MIN, mapOf("min" to formats.value(min)))
        max != null -> t(WordingKey.FIELDS_RANGE_MAX, mapOf("max" to formats.value(max)))
        else -> null
    }
}

/** A number as the language writes it, as a word value. */
private fun ValueFormats.value(number: Double): WordValue = WordValue.of(number(number))

/** A `[words](https://address)` link in a checkbox's label. */
internal val LABEL_LINK: Regex = Regex("""\[([^\[\]]+)]\(([^()\s]+)\)""")

/** Whether a label link's address is one the form opens: an https one. */
internal fun opensLink(address: String): Boolean = runCatching {
    URI(address).scheme?.lowercase() == "https"
}
    .getOrDefault(false)

/**
 * A checkbox's label as words alone, for wherever it is named rather than drawn: each
 * `[words](https://address)` as its words.
 */
internal fun labelText(label: String): String =
    LABEL_LINK.replace(label) { match ->
        if (opensLink(match.groupValues[2])) match.groupValues[1] else match.value
    }

/**
 * The answers a form holds for the Environment's own fields the person sees, as the API takes them:
 * a box as ticked or not, text trimmed, a number where the text reads as one (otherwise the text,
 * for the API to refuse with the field named), and nothing for text left empty.
 */
internal fun signupAnswers(
    list: List<SignupField>,
    typed: Map<String, String>,
): Map<String, SignupAnswer> {
    val answers = linkedMapOf<String, SignupAnswer>()

    for (asked in list) {
        if (asked.type == SignupField.Type.BUILT_IN || asked.personCanSee != true) {
            continue
        }

        val value = typed[asked.key] ?: ""

        if (asked.type == SignupField.Type.CHECKBOX) {
            answers[asked.key] = SignupAnswer.Flag(value == FormFields.TICKED)

            continue
        }

        val text = value.trim()

        if (text.isEmpty()) {
            continue
        }

        val number = if (NUMBER.matches(text)) text.toDoubleOrNull() else null

        answers[asked.key] =
            if (asked.type == SignupField.Type.NUMBER && number != null) SignupAnswer.Number(number)
            else SignupAnswer.Text(text.replace("\r\n", "\n"))
    }

    return answers
}

private val NUMBER = Regex("""^-?\d+(\.\d+)?$""")
