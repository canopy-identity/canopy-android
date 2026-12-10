package com.canopyio.ui

/**
 * One screen as the views draw it: what the describers make of the state, the configuration, the
 * words and what has been typed. Pure data, so a test reads a screen without drawing it.
 */
internal data class ScreenContent(
    val heading: String?,
    val subtitle: String? = null,
    /** The line above the heading, such as what an invitation is to. */
    val context: String? = null,
    val mark: ScreenMark? = null,
    val alert: FormMessage? = null,
    /** The step indicator above the heading. */
    val progress: StepProgress? = null,
    /** What takes focus when the screen is drawn. */
    val focus: FocusTarget? = null,
    /** The screen's parts, each a column of blocks, with the theme's body gap between them. */
    val sections: List<List<Block>> = emptyList(),
    /** The Cancel control, when the app asked for one. */
    val cancel: LinkBlock? = null,
    val footer: FormFooter? = null,
    /** The way back above the heading, such as "Back to Security settings". */
    val back: LinkBlock? = null,
    /** What stands between the heading and the alert: the tabs between sibling screens. */
    val tabs: TabsBlock? = null,
    /** Drawn in the wider column, its head set at the start, as a settings screen is. */
    val wide: Boolean = false,
    /**
     * The sections stand on the card as the settings screens' do, a section's top margin apart,
     * rather than spaced as one form's body.
     */
    val sectionsOnCard: Boolean = false,
) {
    /** The parts drawn, with Cancel as a part of its own under them. */
    val drawnSections: List<List<Block>>
        get() =
            sections.filter { it.isNotEmpty() } +
                listOfNotNull(cancel?.let { listOf(Block.Links(listOf(it))) })

    /** Every block on the screen, those inside a disclosure and both halves of a pair included. */
    val blocks: List<Block>
        get() = flattened(sections.flatten())

    /**
     * What the screen's way back runs, the link drawn with the back arrow: the one above the
     * heading, else one among the blocks. `null` when the screen has none; Cancel is never one.
     */
    val backAction: FormAction?
        get() =
            (back
                    ?: blocks
                        .filterIsInstance<Block.Links>()
                        .flatMap { it.links }
                        .firstOrNull { it.back })
                ?.action

    companion object {
        fun flattened(blocks: List<Block>): List<Block> = blocks.flatMap { block ->
            when (block) {
                is Block.Disclosure -> listOf(block) + flattened(block.blocks)
                // A group only spaces what it holds.
                is Block.Group -> flattened(block.group.blocks)
                is Block.Section -> flattened(block.section.blocks)
                is Block.Fieldset -> flattened(block.fieldset.blocks)
                is Block.Body -> flattened(block.blocks)
                is Block.Pair ->
                    listOf(Block.SignupField(block.start), Block.SignupField(block.end))
                else -> listOf(block)
            }
        }
    }
}

/** An icon the form draws, from the web form's set. */
internal enum class FormIcon {
    ERROR,
    SUCCESS,
    WARNING,
    KEY,
    BACK,
    MAIL,
    LOCK,
    CLOCK,
    USER,
    /** Single sign-on. */
    SSO,
    SIGN_OUT,
    /** The authenticator app on a phone. */
    PHONE,
    COPY,
    /** Saving or sharing, as the system's share control shows it. */
    SHARE,
    SHIELD,
    /** No longer trusted. */
    SHIELD_OFF,
    LAPTOP,
    /** A device nothing is known about. */
    QUESTION,
    /** Recovery codes. */
    CODES,
    PLUS,
    /** A row's menu. */
    MORE,
}

/** The mark above a heading. */
internal data class ScreenMark(val icon: FormIcon, val tone: Tone? = null) {
    enum class Tone {
        QUIET,
        SUCCESS,
    }
}

/** Where the person is in a run of steps. */
internal data class StepProgress(
    val steps: List<Step>,
    /** The count shown beside the bar ("Step 2 of 3"). */
    val count: String,
    /** What a screen reader calls the indicator ("Progress"). */
    val accessibilityLabel: String,
) {
    /** One step's name and where it stands. */
    data class Step(
        val title: String,
        val status: Status,
        /** The name a screen reader hears: a finished step says it is done. */
        val accessibilityLabel: String,
    ) {
        enum class Status {
            DONE,
            CURRENT,
            UPCOMING,
        }
    }
}

/** What takes focus when a screen is drawn. */
internal sealed class FocusTarget {
    data class Field(val key: FieldKey) : FocusTarget()

    data class Button(val action: FormAction) : FocusTarget()

    /** The list of refused fields. */
    data object ErrorSummary : FocusTarget()
}

/** A field, by what it holds. */
internal sealed class FieldKey {
    data object Email : FieldKey()

    data object Password : FieldKey()

    data object ConfirmPassword : FieldKey()

    data object Code : FieldKey()

    data object FirstName : FieldKey()

    data object LastName : FieldKey()

    /** The name a second factor being set up is given. */
    data object FactorLabel : FieldKey()

    /** The box that says the recovery codes were saved. */
    data object Acknowledgement : FieldKey()

    /** "Remember this device". */
    data object RememberDevice : FieldKey()

    /** The password the person has now, which proves a change. */
    data object CurrentPassword : FieldKey()

    /** "Include this device", on signing out everywhere. */
    data object IncludeThisDevice : FieldKey()

    /** One of the Environment's own sign-up fields, by key. */
    data class Profile(val key: String) : FieldKey()

    companion object {
        val EMAIL: FieldKey = Email
        val PASSWORD: FieldKey = Password
        val CONFIRM_PASSWORD: FieldKey = ConfirmPassword
        val CODE: FieldKey = Code
        val FIRST_NAME: FieldKey = FirstName
        val LAST_NAME: FieldKey = LastName
        val FACTOR_LABEL: FieldKey = FactorLabel
        val ACKNOWLEDGEMENT: FieldKey = Acknowledgement
        val REMEMBER_DEVICE: FieldKey = RememberDevice
        val CURRENT_PASSWORD: FieldKey = CurrentPassword
        val INCLUDE_THIS_DEVICE: FieldKey = IncludeThisDevice
    }
}

/** What a field takes: its keyboard, the autofill it asks for, and whether it is hidden. */
internal enum class FieldRole {
    /** The address that names the account: autofill's username. */
    USERNAME,
    EMAIL,
    CURRENT_PASSWORD,
    NEW_PASSWORD,
    ONE_TIME_CODE,
    RECOVERY_CODE,
    GIVEN_NAME,
    FAMILY_NAME,
    /** One line of text. */
    TEXT,
    /** Several lines of text. */
    LONG_TEXT,
    NUMBER,
    /** One of a list of choices. */
    CHOICE,
    /** A box to tick. */
    CHECK;

    /** Hidden as typed, with a control that shows it. */
    val secure: Boolean
        get() = this == CURRENT_PASSWORD || this == NEW_PASSWORD

    /** Checked as an address before anything is sent. */
    val isAddress: Boolean
        get() = this == USERNAME || this == EMAIL
}

/** The most characters a field takes: the line stating it, which the field turns into a count. */
internal data class CharacterCount(val max: Int, val limit: String)

/** The Show and Hide control of a hidden field. */
internal data class RevealControl(val show: String, val hide: String)

/** A text field. */
internal data class FieldBlock(
    val key: FieldKey,
    val role: FieldRole,
    val label: String,
    val placeholder: String? = null,
    val hint: String? = null,
    val note: String? = null,
    val error: String? = null,
    val optional: String? = null,
    val readOnly: Boolean = false,
    val disabled: Boolean = false,
    val maxLength: Int? = null,
    val reveal: RevealControl? = null,
    /** The line under a field the person may not change, saying who may. */
    val locked: String? = null,
    /** The link drawn under the field, such as "Forgot password?". */
    val under: LinkBlock? = null,
    /** The action the keyboard's return key runs, and whose checks this field takes part in. */
    val submit: FormAction? = null,
    val accessibilityLabel: String,
    val accessibilityHint: String? = null,
)

/** How a button is drawn. */
internal enum class ButtonStyle {
    PRIMARY,
    SECONDARY,
    SOCIAL,
    /** One that ends or removes something, filled in the danger color. */
    DANGER,
    /** One that ends or removes something inside a list's footer: outlined in red. */
    DANGER_OUTLINE,
}

/** The mark a passkey or provider button leads with. */
internal enum class ProviderMark {
    PASSKEY,
    GOOGLE,
    GITHUB,
    MICROSOFT,
    APPLE,
    GENERIC,
}

/** A button. */
internal data class ButtonBlock(
    val label: String,
    val action: FormAction,
    val style: ButtonStyle,
    /** The screen's main action, which fills the card's width. */
    val isMain: Boolean,
    val mark: ProviderMark? = null,
    /** The icon before the label, such as on Sign out. */
    val icon: FormIcon? = null,
    val busy: Boolean = false,
    /** What the button says while it is busy, beyond its spinner. */
    val busyLabel: String? = null,
    val disabled: Boolean = false,
    /** What the button says for a moment after it did its work, such as Copied. */
    val doneLabel: String? = null,
    val accessibilityLabel: String,
)

/** A link that runs an action in the form. */
internal data class LinkBlock(
    val label: String,
    val action: FormAction,
    val back: Boolean = false,
    val accessibilityLabel: String,
)

/** A line of text with a link at its end. */
internal data class FootnoteBlock(val text: String, val link: LinkBlock)

/** The passkey and provider buttons, read as one group. */
internal data class ProvidersBlock(val buttons: List<ButtonBlock>, val accessibilityLabel: String)

/** Read-only label and value rows, such as what an invitation offers. */
internal data class SummaryBlock(val items: List<Item>, val accessibilityLabel: String) {
    data class Item(val term: String, val value: String)
}

/** Who is signed in, as a boxed line. */
internal data class WhoLineBlock(
    val text: String,
    val icon: FormIcon,
    /** The right person, in the success tone. */
    val ok: Boolean,
    /** The link at the end of the line, such as Sign out. */
    val link: LinkBlock? = null,
)

/**
 * The list of refused fields above a form, when more than one is: each moves focus to its field.
 */
internal data class ErrorSummaryBlock(val title: String, val items: List<Item>) {
    data class Item(val text: String, val field: FieldKey)
}

/** A choice in a dropdown. */
internal data class ChoiceOption(val value: String, val label: String)

/** One of the Environment's sign-up fields, or a name it asks for. */
internal data class SignupFieldBlock(
    val key: FieldKey,
    val role: FieldRole,
    val control: Control,
    /** The label; a checkbox's may hold `[words](https://address)` links. */
    val label: String,
    val hint: String? = null,
    /** The line under the field, such as a number's range. */
    val note: String? = null,
    val error: String? = null,
    val optional: String? = null,
    val required: Boolean,
    val disabled: Boolean = false,
    val count: CharacterCount? = null,
    /** What Return does on this field: the action of the form it is in. */
    val submit: FormAction? = null,
    val accessibilityLabel: String,
    val accessibilityHint: String? = null,
    /** The most characters it takes, such as a name the profile saves. */
    val maxLength: Int? = null,
    /** Shown and not changed: the field draws [shown] rather than what is typed. */
    val readOnly: Boolean = false,
    /** What a read-only field shows. */
    val shown: String? = null,
    /** The line under a field the person may not change, saying who may. */
    val locked: String? = null,
) {
    /** The control the field is drawn as. */
    sealed class Control {
        data object Text : Control()

        data object LongText : Control()

        data object Number : Control()

        data class Dropdown(val choices: List<ChoiceOption>, val placeholder: String) : Control()

        data object Checkbox : Control()
    }
}

/** One way to answer a challenge or set up a factor, among several. */
internal data class MethodRow(
    val title: String,
    val detail: String,
    val icon: FormIcon,
    val selected: Boolean,
    val action: FormAction,
)

/** The ways to answer a challenge or set up a factor, as one group. */
internal data class MethodRowsBlock(val rows: List<MethodRow>, val accessibilityLabel: String)

/** A value shown in full with a Copy control. */
internal data class CopyBoxBlock(
    val value: String,
    val copy: String,
    val copied: String,
    /** The line that names the value above it (`.hp-label`), if any. */
    val label: String? = null,
)

/** Codes shown in a grid, such as recovery codes. */
internal data class CodeGridBlock(val codes: List<String>, val accessibilityLabel: String)

/**
 * Blocks that belong together inside a form, as `.hp-group` holds one numbered step: closer to each
 * other than to the blocks around them, and below a rule when another group comes before.
 */
internal data class GroupBlock(
    val blocks: List<Block>,
    /** Another group stands right before this one. */
    val ruled: Boolean,
)

/** A part that opens and closes. */
internal data class DisclosureBlock(
    val title: String,
    val isOpen: Boolean,
    val toggle: FormAction,
    val blocks: List<Block>,
)

/** One thing a screen draws. */
internal sealed class Block {
    data class Field(val field: FieldBlock) : Block()

    /** A field that takes a code, set in the code font. */
    data class CodeField(val field: FieldBlock) : Block()

    data class Button(val button: ButtonBlock) : Block()

    data class Links(val links: List<LinkBlock>) : Block()

    /** The "or" between two ways in. */
    data class Divider(val text: String) : Block()

    data class Providers(val providers: ProvidersBlock) : Block()

    data class Footnote(val footnote: FootnoteBlock) : Block()

    data class Paragraph(val text: String) : Block()

    data class Summary(val summary: SummaryBlock) : Block()

    data class WhoLine(val who: WhoLineBlock) : Block()

    /** A statement the reader agrees to by acting. */
    data class Consent(val text: String) : Block()

    data class ErrorSummary(val summary: ErrorSummaryBlock) : Block()

    data class SignupField(val field: SignupFieldBlock) : Block()

    /** Two fields side by side, such as first and last name. */
    data class Pair(val start: SignupFieldBlock, val end: SignupFieldBlock) : Block()

    /** Buttons of equal weight side by side, such as Copy and Save or share. */
    data class Actions(val buttons: List<ButtonBlock>) : Block()

    data class MethodRows(val rows: MethodRowsBlock) : Block()

    data class CopyBox(val box: CopyBoxBlock) : Block()

    data class CodeGrid(val grid: CodeGridBlock) : Block()

    data class Group(val group: GroupBlock) : Block()

    /** A numbered step's heading ("1 Add"). */
    data class Step(val number: Int, val title: String) : Block()

    /** A message inside the form rather than in the screen's alert slot. */
    data class Notice(val message: FormMessage) : Block()

    data class Disclosure(val disclosure: DisclosureBlock) : Block() {
        val blocks: List<Block>
            get() = disclosure.blocks
    }

    /** A titled section of a settings screen, and what it holds. */
    data class Section(val section: SectionBlock) : Block()

    /** Rows in one bordered list, ending in a footer when it has one. */
    data class Rows(val rows: RowsBlock) : Block()

    /** An empty list's placeholder. */
    data class EmptyState(val empty: EmptyStateBlock) : Block()

    /** The foot of a form that saves several fields at once. */
    data class SaveBar(val bar: SaveBarBlock) : Block()

    /** A muted line under what a section holds, such as why its names cannot be changed. */
    data class Detail(val text: String) : Block()

    /** Controls under a legend, in a bordered panel. */
    data class Fieldset(val fieldset: FieldsetBlock) : Block()

    data class Radios(val radios: RadioChoicesBlock) : Block()

    data class Choice(val choice: ChoiceBlock) : Block()

    /** A muted line that explains the controls around it. */
    data class Hint(val text: String) : Block()

    /** Blocks spaced as one form's body, inside another part. */
    data class Body(val blocks: List<Block>) : Block()
}

/** What a control does when pressed. */
internal sealed class FormAction {
    // Moving between screens
    data object OpenSignIn : FormAction()

    data object OpenSignUp : FormAction()

    data class ShowLogin(val view: LoginView) : FormAction()

    data object ShowForgotPassword : FormAction()

    data object UseDifferentEmail : FormAction()

    data object ChangeEmailForCode : FormAction()

    data object ToggleSsoRecovery : FormAction()

    /** Move to a field, from the list of refused fields. */
    data class Focus(val key: FieldKey) : FormAction()

    /** The email field lost focus: look up the ways its organization allows. */
    data object LeftEmail : FormAction()

    data object Cancel : FormAction()

    data object RetryLoad : FormAction()

    // Signing in
    data object SignInWithPassword : FormAction()

    data object RequestCode : FormAction()

    data object ResendCode : FormAction()

    data object SubmitCode : FormAction()

    data object ContinueWithSso : FormAction()

    data object SignInWithSsoRecoveryCode : FormAction()

    data object SignInWithPasskey : FormAction()

    data class SignInWithProvider(val slug: String) : FormAction()

    // Signing up and verifying an address
    data object SubmitSignUp : FormAction()

    data object VerifyEmailCode : FormAction()

    data object ResendVerificationCode : FormAction()

    data object VerifyEmailLink : FormAction()

    data object ResendVerificationLink : FormAction()

    // Resetting a password
    data object RequestPasswordReset : FormAction()

    data object ResendPasswordResetCode : FormAction()

    data object ResetPasswordWithCode : FormAction()

    data object ResetPasswordWithLink : FormAction()

    // The second factor
    /** Show another factor's panel on the challenge. */
    data class ChooseFactor(val factor: MfaFactor) : FormAction()

    data object VerifyMfaCode : FormAction()

    data object SendMfaEmailCode : FormAction()

    data object ResendMfaEmailCode : FormAction()

    /** Answer the challenge with a security key or passkey, through Credential Manager. */
    data object VerifyMfaWebAuthn : FormAction()

    /** Show the other way to set up a factor. */
    data class ChooseEnrollFactor(val factor: MfaEnrollmentFactor) : FormAction()

    /** Open the authenticator app with the factor's `otpauth://` link. */
    data class OpenAuthenticator(val url: String) : FormAction()

    data object EnrollTotp : FormAction()

    data object EnrollWebAuthn : FormAction()

    /** Continue past the recovery codes, once the box says they were saved. */
    data object AcknowledgeRecoveryCodes : FormAction()

    /** Put `text` on the clipboard: the views do it. */
    data class Copy(val text: String) : FormAction()

    /** Offer `text` to the system's share sheet: the views do it. */
    data class Share(val text: String) : FormAction()

    // After signing in
    data object CompleteProfile : FormAction()

    /** Leave the held sign-in for signing in again. */
    data object SignOutOfProfile : FormAction()

    // Invitations
    /** Accept the invitation with what its screen holds. */
    data object AcceptInvitation : FormAction()

    /** "Use my password instead": the password form despite the session held. */
    data object UseInvitePassword : FormAction()

    /** End the session of someone other than the invited person, and read the invitation again. */
    data object SignOutForInvitation : FormAction()

    /** Signing in, with the invited address filled in. */
    data object SignInFromInvitation : FormAction()

    // The account form
    /** One of the tabs between the security settings and the profile, read afresh. */
    data class ShowAccountTab(val tab: CanopyAccountStart) : FormAction()

    /** "Back to Security settings", from a change screen. */
    data object BackToSecurity : FormAction()

    /** A change screen, from a row or a section's button. */
    data class OpenChange(val change: AccountChange) : FormAction()

    /** Sign out one of the other sessions, by its id. */
    data class SignOutSession(val id: String) : FormAction()

    /** Stop trusting one device, by its id. */
    data class StopTrustingDevice(val id: String) : FormAction()

    data object SaveProfile : FormAction()

    data object DiscardProfile : FormAction()

    /** Prove it's you with another second factor, on a change screen. */
    data class ChooseStepUpProof(val proof: SecondProof) : FormAction()

    /** "Email me a code", the proof of a person with no password and no second factor. */
    data object SendStepUpCode : FormAction()

    data object ResendStepUpCode : FormAction()

    /** Change the password, or set a first one. */
    data object SavePassword : FormAction()

    data object RequestEmailChange : FormAction()

    data object ConfirmEmailChange : FormAction()

    /** Link or unlink the social account the screen names. */
    data object SubmitLinked : FormAction()

    /** Prove it's you with the code typed for the factor shown. */
    data object ProveStepUp : FormAction()

    /** Prove it's you with a passkey or security key, through Credential Manager. */
    data object ProveWithPasskey : FormAction()

    /** Prove it's you with the password or the emailed code, for a person with no second factor. */
    data object SubmitFirstProof : FormAction()

    /** Start setting up an authenticator app. */
    data object StartAuthenticatorSetup : FormAction()

    /** Choose a security key or passkey as the method to add. */
    data object OpenSecurityKeySetup : FormAction()

    /** Save the authenticator app with the code it shows. */
    data object VerifyAuthenticator : FormAction()

    /** Add a security key, or a passkey to sign in with, through Credential Manager. */
    data class AddKey(val passkey: Boolean) : FormAction()

    /** Back to the security settings once the recovery codes are saved. */
    data object ContinueFromCodes : FormAction()

    /** Do what a confirmation screen asks to confirm. */
    data object ConfirmChange : FormAction()
}

/** A change the security settings open a screen for. */
internal sealed class AccountChange {
    data object ChangeEmail : AccountChange()

    /** Change the password, or set a first one. */
    data object Password : AccountChange()

    data object AddSignInPasskey : AccountChange()

    data object AddSecondFactor : AccountChange()

    /** Remove a passkey or a second factor, by its id. */
    data class RemoveFactor(val id: String) : AccountChange()

    data object RegenerateCodes : AccountChange()

    /** Link a social account, by the provider's slug. */
    data class Link(val slug: String) : AccountChange()

    /** Unlink a linked account, by its id. */
    data class Unlink(val id: String) : AccountChange()

    data object SignOutEverywhere : AccountChange()

    data object StopTrustingDevices : AccountChange()
}
