package com.canopyio

/**
 * An answer to one of the Environment's own sign-up fields: text for a short or long text field, a
 * choice's `value` for a dropdown, a number for a number field, and a Boolean for a checkbox.
 */
public sealed class SignupAnswer {
    /** A text answer, or a dropdown's chosen `value`. */
    public data class Text(
        /** The text. */
        val value: String
    ) : SignupAnswer()

    /** A number field's answer. */
    public data class Number(
        /** The number. */
        val value: Double
    ) : SignupAnswer()

    /** A checkbox's answer. */
    public data class Flag(
        /** Whether the box is ticked. */
        val value: Boolean
    ) : SignupAnswer()
}
