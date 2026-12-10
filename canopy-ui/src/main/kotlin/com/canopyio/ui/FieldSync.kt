package com.canopyio.ui

/**
 * Keeps a field's own text and the model's value in step without losing what is being typed. The
 * field's text is the truth while the person types: each text it sends the model is noted, and when
 * the model's value comes back it is written into the field only if the field never sent it, which
 * means the model changed it for a reason of its own (a screen drawn anew, a password forgotten
 * after a refusal, a value restored). A value the field did send is an echo, perhaps of a keystroke
 * the field has already moved past, and is never written back.
 */
internal class FieldEcho {
    /** What the field sent that the model has not yet been seen to hold, oldest first. */
    private val pending = ArrayDeque<String>()

    /** The field sent `text` to the model. */
    fun sent(text: String) {
        pending.addLast(text)
    }

    /**
     * The model now holds `value` while the field shows `fieldText`: whether to write `value` into
     * the field.
     */
    fun modelHolds(value: String, fieldText: String): Boolean {
        val at = pending.lastIndexOf(value)

        if (at >= 0) {
            // The model caught up with the field this far; anything older is answered too.
            repeat(at + 1) { pending.removeFirst() }

            return false
        }

        pending.clear()

        return value != fieldText
    }
}

/** The bullet a hidden password shows each character as, the platform's password mask. */
internal const val PASSWORD_MASK: Char = '•'

/**
 * What a field tells accessibility its text is: a hidden password as one bullet per character, as a
 * platform password field does, so no service reads the password while it is hidden; else `null`,
 * the text itself.
 */
internal fun spokenFieldText(text: CharSequence, hidden: Boolean): String? =
    if (hidden) PASSWORD_MASK.toString().repeat(text.length) else null
