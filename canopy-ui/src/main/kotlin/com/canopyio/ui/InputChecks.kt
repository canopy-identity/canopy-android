package com.canopyio.ui

/** Why an input stops an action before anything is sent. */
internal enum class InputProblem {
    REQUIRED,
    FORMAT,
}

/** An input that stopped an action, as the browser's own checks stop a form. */
internal data class InvalidInput(
    val key: FieldKey,
    val problem: InputProblem,
    val action: FormAction,
)

/**
 * What one field must hold before its action is sent: something, and an address where it takes one.
 */
internal data class InputRule(
    val key: FieldKey,
    val value: String,
    val required: Boolean = true,
    val email: Boolean = false,
) {
    /**
     * What is wrong with the value, as the browser's `required` and `type=email` checks find it, or
     * `null`.
     */
    val problem: InputProblem?
        get() {
            val checked = if (email) value.trim() else value

            if (checked.isEmpty()) {
                return if (required) InputProblem.REQUIRED else null
            }

            if (!email) {
                return null
            }

            val parts = checked.split("@")
            val spaced = checked.any { it.isWhitespace() }

            return if (
                parts.size >= 2 &&
                    parts.first().isNotEmpty() &&
                    parts.last().isNotEmpty() &&
                    !spaced
            ) {
                null
            } else {
                InputProblem.FORMAT
            }
        }

    companion object {
        /** The inputs among `rules` that stop `action`. */
        fun check(rules: List<InputRule>, action: FormAction): List<InvalidInput> =
            rules.mapNotNull { rule ->
                rule.problem?.let { InvalidInput(rule.key, it, action) }
            }
    }
}

/**
 * The checks the fields drawn for `action` ask for, in the order drawn, those inside a disclosure
 * or a pair included: each one the action submits, required unless it is optional or read-only, and
 * an address where it takes one. A box counts as filled only when ticked.
 */
internal fun ScreenContent.rules(action: FormAction, fields: FormFields): List<InputRule> =
    blocks.mapNotNull {
        when (it) {
            is Block.Field -> it.field.rule(action, fields)
            is Block.CodeField -> it.field.rule(action, fields)
            is Block.SignupField -> it.field.rule(action, fields)
            else -> null
        }
    }

private fun FieldBlock.rule(action: FormAction, fields: FormFields): InputRule? =
    if (submit != action) null
    else
        InputRule(
            key,
            fields[key],
            required = optional == null && !readOnly,
            email = role.isAddress,
        )

private fun SignupFieldBlock.rule(action: FormAction, fields: FormFields): InputRule? {
    if (submit != action) {
        return null
    }

    val value =
        if (control == SignupFieldBlock.Control.Checkbox) {
            if (fields.checked(key)) FormFields.TICKED else ""
        } else {
            fields[key]
        }

    return InputRule(key, value, required = required && !readOnly)
}

/** `content` with each field `invalid` names showing why, and focus on the first. */
internal fun Screens.marked(content: ScreenContent, invalid: List<InvalidInput>): ScreenContent =
    words.marked(content, invalid)

/**
 * `content` with each field `invalid` names showing why, in these words, and focus on the first.
 */
internal fun Words.marked(content: ScreenContent, invalid: List<InvalidInput>): ScreenContent {
    val first = invalid.firstOrNull() ?: return content

    return content.copy(
        sections = content.sections.map { section -> section.map { mark(it, invalid) } },
        focus = FocusTarget.Field(first.key),
    )
}

private fun Words.mark(block: Block, invalid: List<InvalidInput>): Block =
    when (block) {
        is Block.Field -> Block.Field(mark(block.field, invalid))
        is Block.CodeField -> Block.CodeField(mark(block.field, invalid))
        is Block.SignupField -> Block.SignupField(mark(block.field, invalid))
        is Block.Pair -> Block.Pair(mark(block.start, invalid), mark(block.end, invalid))
        is Block.Disclosure ->
            Block.Disclosure(
                block.disclosure.copy(blocks = block.disclosure.blocks.map { mark(it, invalid) })
            )
        is Block.Group ->
            Block.Group(block.group.copy(blocks = block.group.blocks.map { mark(it, invalid) }))
        is Block.Fieldset ->
            Block.Fieldset(
                block.fieldset.copy(blocks = block.fieldset.blocks.map { mark(it, invalid) })
            )
        is Block.Body -> Block.Body(block.blocks.map { mark(it, invalid) })
        is Block.Section ->
            Block.Section(
                block.section.copy(blocks = block.section.blocks.map { mark(it, invalid) })
            )
        else -> block
    }

private fun Words.mark(field: FieldBlock, invalid: List<InvalidInput>): FieldBlock {
    if (field.error != null || field.readOnly) {
        return field
    }

    val found =
        invalid
            .firstOrNull {
                it.key == field.key && (field.submit == null || field.submit == it.action)
            }
            ?.problem ?: return field
    val error =
        get(
            if (found == InputProblem.FORMAT) WordingKey.FIELDS_FORMAT
            else WordingKey.FIELDS_REQUIRED
        )

    return field.copy(
        error = error,
        accessibilityHint = Screens.described(error, field.hint, field.note),
    )
}

private fun Words.mark(field: SignupFieldBlock, invalid: List<InvalidInput>): SignupFieldBlock {
    if (field.error != null || field.readOnly) {
        return field
    }

    val found = invalid.firstOrNull { it.key == field.key }?.problem ?: return field
    val error =
        get(
            when {
                found == InputProblem.FORMAT -> WordingKey.FIELDS_FORMAT
                field.control == SignupFieldBlock.Control.Checkbox ->
                    WordingKey.FIELDS_REQUIRED_CHECK
                field.control is SignupFieldBlock.Control.Dropdown ->
                    WordingKey.FIELDS_REQUIRED_CHOICE
                else -> WordingKey.FIELDS_REQUIRED
            }
        )
    // The range is what an error stands beside, so it is not said under the field too.
    val note = if (field.control == SignupFieldBlock.Control.Number) null else field.note

    return field.copy(
        error = error,
        note = note,
        accessibilityHint = Screens.described(error, field.hint, note),
    )
}
