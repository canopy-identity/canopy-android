package com.canopyio.ui

import com.canopyio.AccountFactor
import com.canopyio.AccountProfile
import com.canopyio.AccountSecurity
import com.canopyio.AccountSession
import com.canopyio.LinkedAccount
import com.canopyio.SignupFieldProblem
import com.canopyio.TotpEnrollmentStart
import com.canopyio.TrustedDevice

/** A second factor a step-up can be given with, in the order the hosted page offers them. */
internal enum class SecondProof(val rawValue: String) {
    WEBAUTHN("webauthn"),
    TOTP("totp"),
    RECOVERY_CODE("recovery_code"),
}

/** How the person proves it's them before a change, from `step_up_proofs`. */
internal sealed class AccountProof {
    data class Factors(val factors: List<SecondProof>) : AccountProof()

    data object Password : AccountProof()

    data object EmailCode : AccountProof()

    data object None : AccountProof()
}

/** What a "Verify it's you" is in front of. */
internal sealed class AccountPurpose {
    data object Add : AccountPurpose()

    data object AddPasskey : AccountPurpose()

    data class Remove(val id: String, val label: String, val passkey: Boolean) : AccountPurpose()

    data object Regenerate : AccountPurpose()
}

/** The field a refusal belongs to, so its message sits under it. */
internal enum class AccountField(val rawValue: String) {
    CURRENT_PASSWORD("current_password"),
    NEW_PASSWORD("new_password"),
    CONFIRM_PASSWORD("confirm_password"),
    NEW_EMAIL("new_email"),
    CODE("code"),
}

/** What a change form remembers between drawings of itself. */
internal data class ChangeForm(
    val errorField: AccountField? = null,
    val selected: SecondProof? = null,
    val codeSent: Boolean = false,
    val webauthnFailed: Boolean = false,
)

/** Everything the security settings show, as last read. */
internal data class AccountOverview(
    val security: AccountSecurity,
    val profile: AccountProfile,
    val factors: List<AccountFactor>,
    val devices: List<TrustedDevice>,
    /** The sessions on the first page. */
    val sessions: List<AccountSession>,
    /** How many sessions there are in all. */
    val sessionsTotal: Int,
    val links: List<LinkedAccount>,
)

/** The profile, as read, with what a refused save left in it. */
internal data class ProfilePage(
    val profile: AccountProfile,
    /** The fields the refused save was refused for. */
    val problems: List<SignupFieldProblem> = emptyList(),
    /** The changes were just saved. */
    val saved: Boolean = false,
    /**
     * The person has edited a field since the page was drawn, so the save bar says where the
     * changes stand now rather than what was last done.
     */
    val edited: Boolean = false,
)

/** Changing the address. */
internal data class EmailPage(
    val form: ChangeForm = ChangeForm(),
    val newEmail: String? = null,
    val ssoManaged: Boolean = false,
)

/** Linking or unlinking a social account. */
internal data class LinkedPage(
    val action: Action,
    /** The provider's slug to link, or the linked account's id to unlink. */
    val id: String,
    val name: String,
    val form: ChangeForm = ChangeForm(),
) {
    enum class Action {
        LINK,
        UNLINK,
    }
}

/** "Verify it's you" with a second factor, in front of `purpose`. */
internal data class StepUpPage(
    val purpose: AccountPurpose,
    val active: SecondProof? = null,
    val fieldError: Boolean = false,
    val webauthnFailed: Boolean = false,
)

/** The first proof of a person with no second factor, in front of `purpose`. */
internal data class FirstProofPage(
    val purpose: AccountPurpose,
    val codeSent: Boolean = false,
    val errorField: AccountField? = null,
)

/** Setting up an authenticator app. */
internal data class TotpSetupPage(
    val enrollment: TotpEnrollmentStart,
    val label: String? = null,
    val codeRejected: Boolean = false,
    val expired: Boolean = false,
    /** Open authenticator app was pressed and no app opened. */
    val appNotOpened: Boolean = false,
)

/** The recovery codes, shown once. */
internal data class CodesPage(
    val codes: List<String>,
    /** What the security settings say once the codes are put away. */
    val done: FormMessage? = null,
    val ackError: Boolean = false,
)

/** A change that asks to be confirmed. */
internal enum class ConfirmKind(val rawValue: String) {
    SIGN_OUT_EVERYWHERE("sign_out_everywhere"),
    REVOKE_ALL_DEVICES("revoke_all_devices"),
}

/** Each screen of the account form, as the web account form names them. */
internal sealed class AccountPage {
    data class Security(val overview: AccountOverview) : AccountPage()

    data class Profile(val page: ProfilePage) : AccountPage()

    data class Password(val form: ChangeForm) : AccountPage()

    data class Email(val page: EmailPage) : AccountPage()

    data class EmailCode(val email: String) : AccountPage()

    data class Linked(val page: LinkedPage) : AccountPage()

    data class StepUp(val page: StepUpPage) : AccountPage()

    data class FirstProof(val page: FirstProofPage) : AccountPage()

    data object AddMethod : AccountPage()

    data class AddTotp(val page: TotpSetupPage) : AccountPage()

    data class AddWebAuthn(val passkey: Boolean, val failed: Boolean = false) : AccountPage()

    data class Codes(val page: CodesPage) : AccountPage()

    data class Confirm(val kind: ConfirmKind) : AccountPage()

    data object Ended : AccountPage()

    data object SignedOut : AccountPage()
}

/** Where the account form stands: the screen, what it shows, and the message in its alert slot. */
internal data class AccountState(
    val page: AccountPage,
    val alert: FormMessage? = null,
    /** The inputs the form's own checks stopped the last action for, marked until edited. */
    val invalid: List<InvalidInput> = emptyList(),
) {
    /** The screen's name: a password screen sets one when the person has none. */
    fun screen(settingPassword: Boolean): CanopyAccountScreen =
        when (page) {
            is AccountPage.Security -> CanopyAccountScreen.SECURITY
            is AccountPage.Profile -> CanopyAccountScreen.PROFILE
            is AccountPage.Password ->
                if (settingPassword) CanopyAccountScreen.SET_PASSWORD
                else CanopyAccountScreen.CHANGE_PASSWORD
            is AccountPage.Email -> CanopyAccountScreen.CHANGE_EMAIL
            is AccountPage.EmailCode -> CanopyAccountScreen.CONFIRM_EMAIL
            is AccountPage.Linked ->
                if (page.page.action == LinkedPage.Action.LINK) CanopyAccountScreen.LINK_ACCOUNT
                else CanopyAccountScreen.UNLINK_ACCOUNT
            is AccountPage.StepUp -> screen(page.page.purpose)
            is AccountPage.FirstProof -> screen(page.page.purpose)
            AccountPage.AddMethod -> CanopyAccountScreen.ADD_METHOD
            is AccountPage.AddTotp -> CanopyAccountScreen.ADD_AUTHENTICATOR
            is AccountPage.AddWebAuthn ->
                if (page.passkey) CanopyAccountScreen.ADD_PASSKEY
                else CanopyAccountScreen.ADD_SECURITY_KEY
            is AccountPage.Codes -> CanopyAccountScreen.RECOVERY_CODES
            is AccountPage.Confirm ->
                if (page.kind == ConfirmKind.SIGN_OUT_EVERYWHERE)
                    CanopyAccountScreen.SIGN_OUT_EVERYWHERE
                else CanopyAccountScreen.STOP_TRUSTING_DEVICES
            AccountPage.Ended -> CanopyAccountScreen.SESSION_ENDED
            AccountPage.SignedOut -> CanopyAccountScreen.SIGNED_OUT_EVERYWHERE
        }

    private fun screen(purpose: AccountPurpose): CanopyAccountScreen =
        when (purpose) {
            is AccountPurpose.Remove -> CanopyAccountScreen.REMOVE_METHOD
            AccountPurpose.Regenerate -> CanopyAccountScreen.REGENERATE_CODES
            AccountPurpose.Add,
            AccountPurpose.AddPasskey -> CanopyAccountScreen.VERIFY
        }
}
