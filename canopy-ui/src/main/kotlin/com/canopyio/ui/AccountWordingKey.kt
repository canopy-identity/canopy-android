package com.canopyio.ui

/**
 * Every wording key the account form reads of its own, by the key the hosted security pages and the
 * web account form read it under, so no key is spelled anywhere else. The account form's text read
 * (`getText(language, EmbeddedForm.ACCOUNT)`) answers each one in the language shown. The keys it
 * shares with the sign-in form (the sign-up fields' words, `common.*`, the footer's) are
 * [WordingKey]'s.
 */
internal enum class AccountWordingKey(val key: String) {
    // The frame

    TITLE("authHosted.mfaManage.title"),
    SUBTITLE("authHosted.mfaManage.subtitle"),
    TABS_LABEL("authHosted.mfaManage.tabs.label"),
    TABS_SECURITY("authHosted.mfaManage.tabs.security"),
    TABS_PROFILE("authHosted.mfaManage.tabs.profile"),
    BACK_TO_SECURITY("authHosted.mfaManage.done.back_to_security"),
    EXPIRED_TITLE("authHosted.mfaManage.expired_title"),
    SESSION_EXPIRED("authHosted.mfaManage.session_expired"),
    DEVICE_NAME("authHosted.mfaManage.device_name"),
    CANCEL("authHosted.mfaManage.confirm.cancel"),

    // How you sign in

    SIGN_IN_SECTION_TITLE("authHosted.mfaManage.signIn.section_title"),
    SIGN_IN_SECTION_DETAIL("authHosted.mfaManage.signIn.section_detail"),
    SIGN_IN_EMAIL_LABEL("authHosted.mfaManage.signIn.email_label"),
    SIGN_IN_EMAIL_MANAGED("authHosted.mfaManage.signIn.email_managed"),
    SIGN_IN_CHANGE("authHosted.mfaManage.signIn.change"),
    SIGN_IN_PASSWORD_LABEL("authHosted.mfaManage.signIn.password_label"),
    SIGN_IN_NOT_SET_DETAIL("authHosted.mfaManage.signIn.not_set_detail"),
    SIGN_IN_PASSKEY_LABEL("authHosted.mfaManage.signIn.passkey_label"),
    SIGN_IN_PASSKEY_ADD_DETAIL("authHosted.mfaManage.signIn.passkey_add_detail"),
    SIGN_IN_PASSKEY_ADD_LINK("authHosted.mfaManage.signIn.passkey_add_link"),
    PASSWORD_SET("authHosted.mfaManage.password.set"),
    PASSWORD_NOT_SET("authHosted.mfaManage.password.not_set"),
    PASSWORD_SET_LINK("authHosted.mfaManage.password.set_link"),

    // Two-step verification

    TWO_STEP_SECTION_TITLE("authHosted.mfaManage.twoStep.section_title"),
    TWO_STEP_SECTION_DETAIL("authHosted.mfaManage.twoStep.section_detail"),
    TWO_STEP_OFF_DETAIL("authHosted.mfaManage.twoStep.off_detail"),
    TWO_STEP_STATE_ON("authHosted.mfaManage.twoStep.state_on"),
    TWO_STEP_STATE_OFF("authHosted.mfaManage.twoStep.state_off"),
    TWO_STEP_EMPTY_TITLE("authHosted.mfaManage.twoStep.empty_title"),
    TWO_STEP_EMPTY_DETAIL("authHosted.mfaManage.twoStep.empty_detail"),
    TWO_STEP_SET_UP_FIRST("authHosted.mfaManage.twoStep.set_up_first"),
    TWO_STEP_ADD_METHOD("authHosted.mfaManage.twoStep.add_method"),
    TWO_STEP_FOOTER_METHODS("authHosted.mfaManage.twoStep.footer_methods"),
    TWO_STEP_FOOTER_NOT_ALLOWED("authHosted.mfaManage.twoStep.footer_not_allowed"),
    TWO_STEP_CODES_TITLE("authHosted.mfaManage.twoStep.codes_title"),
    TWO_STEP_CODES_DETAIL("authHosted.mfaManage.twoStep.codes_detail"),
    TWO_STEP_NEW_CODES("authHosted.mfaManage.twoStep.new_codes"),
    TWO_STEP_ACTIONS("authHosted.mfaManage.twoStep.actions"),
    FACTORS_TYPE_TOTP("authHosted.mfaManage.factors.types.totp"),
    FACTORS_TYPE_WEBAUTHN("authHosted.mfaManage.factors.types.webauthn"),
    FACTORS_LAST_USED("authHosted.mfaManage.factors.last_used"),
    FACTORS_NEVER_USED("authHosted.mfaManage.factors.never_used"),
    FACTORS_NOT_ALLOWED("authHosted.mfaManage.factors.not_allowed"),
    FACTORS_REMOVE_LINK("authHosted.mfaManage.factors.remove_link"),

    // Where you're signed in, and trusted devices

    SIGNED_IN_SECTION_TITLE("authHosted.mfaManage.signedIn.section_title"),
    SIGNED_IN_SECTION_DETAIL("authHosted.mfaManage.signedIn.section_detail"),
    SIGNED_IN_TRUSTED_TITLE("authHosted.mfaManage.signedIn.trusted_title"),
    SIGNED_IN_TRUSTED_DETAIL("authHosted.mfaManage.signedIn.trusted_detail"),
    SIGNED_IN_STOP_TRUSTING("authHosted.mfaManage.signedIn.stop_trusting"),
    SIGNED_IN_STOP_TRUSTING_ALL("authHosted.mfaManage.signedIn.stop_trusting_all"),
    SIGNED_IN_FOOTER_TRUSTED("authHosted.mfaManage.signedIn.footer_trusted"),
    SIGNED_IN_SIGN_OUT_EVERYWHERE_ELSE("authHosted.mfaManage.signedIn.sign_out_everywhere_else"),
    SESSIONS_THIS_DEVICE("authHosted.mfaManage.sessions.this_device"),
    SESSIONS_SIGNED_IN("authHosted.mfaManage.sessions.signed_in"),
    SESSIONS_UNKNOWN_DEVICE("authHosted.mfaManage.sessions.unknown_device"),
    SESSIONS_SIGN_OUT_LINK("authHosted.mfaManage.sessions.sign_out_link"),
    SESSIONS_FOOTER_MORE("authHosted.mfaManage.sessions.footer_more"),
    SESSIONS_FOOTER_COUNT("authHosted.mfaManage.sessions.footer_count"),
    SESSIONS_SIGNED_OUT_TITLE("authHosted.mfaManage.sessions.signed_out_title"),
    SESSIONS_SIGNED_OUT_BODY("authHosted.mfaManage.sessions.signed_out_body"),
    TRUSTED_DEVICES_LAST_SEEN("authHosted.mfaManage.trustedDevices.last_seen"),
    TRUSTED_DEVICES_UNNAMED_DEVICE("authHosted.mfaManage.trustedDevices.unnamed_device"),

    // Linked sign-in accounts

    LINKED_ACCOUNTS_LINKED_ON("authHosted.mfaManage.linkedAccounts.linked_on"),
    LINKED_ACCOUNTS_NOT_LINKED("authHosted.mfaManage.linkedAccounts.not_linked"),
    LINKED_ACCOUNTS_UNLINK_LINK("authHosted.mfaManage.linkedAccounts.unlink_link"),
    LINKED_ACCOUNTS_LINK_LINK("authHosted.mfaManage.linkedAccounts.link_link"),

    // What an action did

    NOTICE_SESSION_SIGNED_OUT("authHosted.mfaManage.notices.session_signed_out"),
    NOTICE_DEVICE_REVOKED("authHosted.mfaManage.notices.device_revoked"),
    NOTICE_PASSWORD_SET("authHosted.mfaManage.notices.password_set"),
    NOTICE_PASSWORD_CHANGED("authHosted.mfaManage.notices.password_changed"),
    NOTICE_EMAIL_CHANGED("authHosted.mfaManage.notices.email_changed"),
    NOTICE_ACCOUNT_LINKED("authHosted.mfaManage.notices.account_linked"),
    NOTICE_ACCOUNT_UNLINKED("authHosted.mfaManage.notices.account_unlinked"),
    NOTICE_METHOD_ADDED("authHosted.mfaManage.notices.method_added"),
    NOTICE_METHOD_REMOVED("authHosted.mfaManage.notices.method_removed"),
    NOTICE_PASSKEY_ADDED("authHosted.mfaManage.notices.passkey_added"),
    NOTICE_CODES_REGENERATED("authHosted.mfaManage.notices.codes_regenerated"),
    NOTICE_DEVICES_REVOKED("authHosted.mfaManage.notices.devices_revoked"),
    NOTICE_OTHER_SESSIONS_SIGNED_OUT("authHosted.mfaManage.notices.other_sessions_signed_out"),

    // The profile

    PROFILE_SECTION_TITLE("authHosted.mfaManage.profile.section_title"),
    PROFILE_SECTION_DETAIL("authHosted.mfaManage.profile.section_detail"),
    PROFILE_FIRST_LABEL("authHosted.mfaManage.profile.first_label"),
    PROFILE_LAST_LABEL("authHosted.mfaManage.profile.last_label"),
    PROFILE_MANAGED("authHosted.mfaManage.profile.managed"),
    PROFILE_DETAILS_TITLE("authHosted.mfaManage.profile.details_title"),
    PROFILE_DETAILS_DETAIL("authHosted.mfaManage.profile.details_detail"),
    PROFILE_LOCKED("authHosted.mfaManage.profile.locked"),
    PROFILE_SAVE("authHosted.mfaManage.profile.save"),
    PROFILE_DISCARD("authHosted.mfaManage.profile.discard"),
    PROFILE_SAVING("authHosted.mfaManage.profile.saving"),
    PROFILE_FOOTER_PLAIN("authHosted.mfaManage.profile.footer_plain"),
    PROFILE_FOOTER_CLEAN("authHosted.mfaManage.profile.footer_clean"),
    PROFILE_FOOTER_UNSAVED("authHosted.mfaManage.profile.footer_unsaved"),
    PROFILE_FOOTER_SAVED("authHosted.mfaManage.profile.footer_saved"),
    PROFILE_FOOTER_REFUSED("authHosted.mfaManage.profile.footer_refused"),
    PROFILE_CONFLICT("authHosted.mfaManage.profile.conflict"),
    PROFILE_FIELDS_CHANGED("authHosted.mfaManage.profile.fields_changed"),

    // The password

    PASSWORD_PAGE_TITLE("authHosted.mfaManage.password.page_title"),
    PASSWORD_SUBTITLE("authHosted.mfaManage.password.subtitle"),
    PASSWORD_SET_PAGE_TITLE("authHosted.mfaManage.password.set_page_title"),
    PASSWORD_SET_SUBTITLE("authHosted.mfaManage.password.set_subtitle"),
    PASSWORD_CURRENT_LABEL("authHosted.mfaManage.password.current_label"),
    PASSWORD_NEW_LABEL("authHosted.mfaManage.password.new_label"),
    PASSWORD_CONFIRM_LABEL("authHosted.mfaManage.password.confirm_label"),
    PASSWORD_MISMATCH("authHosted.mfaManage.password.mismatch"),
    PASSWORD_SUBMIT("authHosted.mfaManage.password.submit"),
    PASSWORD_SET_SUBMIT("authHosted.mfaManage.password.set_submit"),

    // What a change's refusal says

    ACCOUNT_CURRENT_INCORRECT("authHosted.mfaManage.account.current_incorrect"),
    ACCOUNT_BREACHED("authHosted.mfaManage.account.breached"),
    ACCOUNT_LENGTH("authHosted.mfaManage.account.length"),
    ACCOUNT_SAME_EMAIL("authHosted.mfaManage.account.same_email"),
    ACCOUNT_SSO_MANAGED("authHosted.mfaManage.account.sso_managed"),
    ACCOUNT_CHECK_CURRENT("authHosted.mfaManage.account.check_current"),
    ACCOUNT_CHOOSE_DIFFERENT("authHosted.mfaManage.account.choose_different"),
    ACCOUNT_ENTER_SAME_TWICE("authHosted.mfaManage.account.enter_same_twice"),
    ACCOUNT_ENTER_DIFFERENT_ADDRESS("authHosted.mfaManage.account.enter_different_address"),

    // Verify it's you

    STEP_UP_HEADING("authHosted.mfaManage.stepUp.heading"),
    STEP_UP_INTRO("authHosted.mfaManage.stepUp.intro"),
    STEP_UP_FACTOR_TAB_WEBAUTHN("authHosted.mfaManage.stepUp.factor_tab.webauthn"),
    STEP_UP_FACTOR_TAB_TOTP("authHosted.mfaManage.stepUp.factor_tab.totp"),
    STEP_UP_FACTOR_TAB_RECOVERY_CODE("authHosted.mfaManage.stepUp.factor_tab.recovery_code"),
    STEP_UP_CODE_LABEL("authHosted.mfaManage.stepUp.code_label"),
    STEP_UP_WEBAUTHN_HINT("authHosted.mfaManage.stepUp.webauthn_hint"),
    STEP_UP_WEBAUTHN_ERROR("authHosted.mfaManage.stepUp.webauthn_error"),
    STEP_UP_WEBAUTHN_WAITING("authHosted.mfaManage.stepUp.webauthn_waiting"),
    STEP_UP_TOTP_LABEL("authHosted.mfaManage.stepUp.totp_label"),
    STEP_UP_TOTP_HINT("authHosted.mfaManage.stepUp.totp_hint"),
    STEP_UP_RECOVERY_LABEL("authHosted.mfaManage.stepUp.recovery_label"),
    STEP_UP_RECOVERY_HINT("authHosted.mfaManage.stepUp.recovery_hint"),
    STEP_UP_CHECK_CODE("authHosted.mfaManage.stepUp.check_code"),
    STEP_UP_INVALID("authHosted.mfaManage.stepUp.invalid"),
    EMAIL_CODE_LABEL("authHosted.mfaManage.emailCode.label"),
    EMAIL_CODE_SEND("authHosted.mfaManage.emailCode.send"),
    EMAIL_CODE_RESEND("authHosted.mfaManage.emailCode.resend"),
    EMAIL_CODE_INTRO("authHosted.mfaManage.emailCode.intro"),
    EMAIL_CODE_SENT("authHosted.mfaManage.emailCode.sent"),

    // The address

    EMAIL_PAGE_TITLE("authHosted.mfaManage.email.page_title"),
    EMAIL_NEW_LABEL("authHosted.mfaManage.email.new_label"),
    EMAIL_PASSWORD_LABEL("authHosted.mfaManage.email.password_label"),

    // Linking and unlinking

    LINKED_ACCOUNTS_LINK_TITLE("authHosted.mfaManage.linkedAccounts.link_title"),
    LINKED_ACCOUNTS_LINK_SUBTITLE("authHosted.mfaManage.linkedAccounts.link_subtitle"),
    LINKED_ACCOUNTS_LINK_SUBMIT("authHosted.mfaManage.linkedAccounts.link_submit"),
    LINKED_ACCOUNTS_UNLINK_TITLE("authHosted.mfaManage.linkedAccounts.unlink_title"),
    LINKED_ACCOUNTS_UNLINK_SUBTITLE("authHosted.mfaManage.linkedAccounts.unlink_subtitle"),
    LINKED_ACCOUNTS_UNLINK_SUBMIT("authHosted.mfaManage.linkedAccounts.unlink_submit"),
    LINKED_ACCOUNTS_REFUSALS_LINK_TAKEN("authHosted.mfaManage.linkedAccounts.refusals.linkTaken"),
    LINKED_ACCOUNTS_REFUSALS_ALREADY_LINKED(
        "authHosted.mfaManage.linkedAccounts.refusals.alreadyLinked"
    ),
    LINKED_ACCOUNTS_REFUSALS_SSO_MANAGED("authHosted.mfaManage.linkedAccounts.refusals.ssoManaged"),
    LINKED_ACCOUNTS_REFUSALS_PROVIDER_OFF(
        "authHosted.mfaManage.linkedAccounts.refusals.providerOff"
    ),
    LINKED_ACCOUNTS_REFUSALS_PROVIDER_UNREACHABLE(
        "authHosted.mfaManage.linkedAccounts.refusals.providerUnreachable"
    ),
    LINKED_ACCOUNTS_REFUSALS_LAST_SIGN_IN_METHOD(
        "authHosted.mfaManage.linkedAccounts.refusals.lastSignInMethod"
    ),
    LINKED_ACCOUNTS_REFUSALS_NOT_FOUND("authHosted.mfaManage.linkedAccounts.refusals.notFound"),
    LINKED_ACCOUNTS_REFUSALS_CODE_NOT_OFFERED(
        "authHosted.mfaManage.linkedAccounts.refusals.codeNotOffered"
    ),
    LINKED_ACCOUNTS_REFUSALS_CODE_TOO_SOON(
        "authHosted.mfaManage.linkedAccounts.refusals.codeTooSoon"
    ),
    LINKED_ACCOUNTS_REFUSALS_FAILED("authHosted.mfaManage.linkedAccounts.refusals.failed"),

    // Removing a method, and new recovery codes

    REMOVE_FACTOR_PAGE_TITLE("authHosted.mfaManage.removeFactor.page_title"),
    REMOVE_FACTOR_PASSKEY_PAGE_TITLE("authHosted.mfaManage.removeFactor.passkey_page_title"),
    REMOVE_FACTOR_SUBTITLE("authHosted.mfaManage.removeFactor.subtitle"),
    REMOVE_FACTOR_PASSKEY_SUBTITLE("authHosted.mfaManage.removeFactor.passkey_subtitle"),
    REMOVE_FACTOR_CALLOUT("authHosted.mfaManage.removeFactor.callout"),
    REMOVE_FACTOR_SUBMIT("authHosted.mfaManage.removeFactor.submit"),
    REMOVE_FACTOR_NO_STEP_UP_FACTOR("authHosted.mfaManage.removeFactor.no_step_up_factor"),
    REMOVE_FACTOR_PASSKEY_NO_STEP_UP_PROOF(
        "authHosted.mfaManage.removeFactor.passkey_no_step_up_proof"
    ),
    REMOVE_FACTOR_NO_FIRST_STEP_UP_PROOF(
        "authHosted.mfaManage.removeFactor.no_first_step_up_proof"
    ),
    REGENERATE_CODES_PAGE_TITLE("authHosted.mfaManage.regenerateCodes.page_title"),
    REGENERATE_CODES_SUBTITLE("authHosted.mfaManage.regenerateCodes.subtitle"),
    REGENERATE_CODES_CALLOUT("authHosted.mfaManage.regenerateCodes.callout"),
    REGENERATE_CODES_SUBMIT("authHosted.mfaManage.regenerateCodes.submit"),
    REGENERATE_CODES_NO_STEP_UP_FACTOR("authHosted.mfaManage.regenerateCodes.no_step_up_factor"),

    // Adding a method

    ADD_FACTOR_STEP_UP_TITLE("authHosted.mfaManage.addFactor.step_up_title"),
    ADD_FACTOR_STEP_UP_SUBTITLE("authHosted.mfaManage.addFactor.step_up_subtitle"),
    ADD_FACTOR_STEP_UP_CALLOUT("authHosted.mfaManage.addFactor.step_up_callout"),
    ADD_FACTOR_STEP_UP_SUBMIT("authHosted.mfaManage.addFactor.step_up_submit"),
    ADD_FACTOR_NO_STEP_UP_FACTOR("authHosted.mfaManage.addFactor.no_step_up_factor"),
    ADD_FACTOR_ADD_FIRST_BUTTON("authHosted.mfaManage.addFactor.add_first_button"),
    ADD_FACTOR_FIRST_STEP_UP_SUBTITLE("authHosted.mfaManage.addFactor.first_step_up_subtitle"),
    ADD_FACTOR_PASSKEY_STEP_UP_SUBTITLE("authHosted.mfaManage.addFactor.passkey_step_up_subtitle"),
    ADD_FACTOR_NO_FIRST_STEP_UP_PROOF("authHosted.mfaManage.addFactor.no_first_step_up_proof"),
    ADD_FACTOR_PASSKEY_NO_STEP_UP_PROOF("authHosted.mfaManage.addFactor.passkey_no_step_up_proof"),
    ADD_FACTOR_PAGE_TITLE("authHosted.mfaManage.addFactor.page_title"),
    ADD_FACTOR_PICKER_SUBTITLE("authHosted.mfaManage.addFactor.picker_subtitle"),
    ADD_FACTOR_TOTP_CARD_TITLE("authHosted.mfaManage.addFactor.totp_card_title"),
    ADD_FACTOR_TOTP_CARD_BODY("authHosted.mfaManage.addFactor.totp_card_body"),
    ADD_FACTOR_WEBAUTHN_CARD_TITLE("authHosted.mfaManage.addFactor.webauthn_card_title"),
    ADD_FACTOR_WEBAUTHN_CARD_BODY("authHosted.mfaManage.addFactor.webauthn_card_body"),

    // The authenticator app

    ADD_FACTOR_TOTP_PAGE_TITLE("authHosted.mfaManage.addFactor.totp.page_title"),
    ADD_FACTOR_TOTP_OPEN_SUBTITLE("authHosted.mfaManage.addFactor.totp.open_subtitle"),
    ADD_FACTOR_TOTP_OPEN_APP("authHosted.mfaManage.addFactor.totp.open_app"),
    ADD_FACTOR_TOTP_NO_APP("authHosted.mfaManage.addFactor.totp.no_app"),
    ADD_FACTOR_TOTP_MANUAL_KEY("authHosted.mfaManage.addFactor.totp.manual_key"),
    ADD_FACTOR_TOTP_LABEL_FIELD("authHosted.mfaManage.addFactor.totp.label_field"),
    ADD_FACTOR_TOTP_LABEL_HINT("authHosted.mfaManage.addFactor.totp.label_hint"),
    ADD_FACTOR_TOTP_CODE_FIELD("authHosted.mfaManage.addFactor.totp.code_field"),
    ADD_FACTOR_TOTP_ENTER_CURRENT("authHosted.mfaManage.addFactor.totp.enter_current"),
    ADD_FACTOR_TOTP_INVALID_CODE("authHosted.mfaManage.addFactor.totp.invalid_code"),
    ADD_FACTOR_TOTP_SUBMIT("authHosted.mfaManage.addFactor.totp.submit"),
    ADD_FACTOR_TOTP_SESSION_EXPIRED("authHosted.mfaManage.addFactor.totp.session_expired"),

    // A security key or passkey

    ADD_FACTOR_WEBAUTHN_PAGE_TITLE("authHosted.mfaManage.addFactor.webauthn.page_title"),
    ADD_FACTOR_WEBAUTHN_PASSKEY_PAGE_TITLE(
        "authHosted.mfaManage.addFactor.webauthn.passkey_page_title"
    ),
    ADD_FACTOR_WEBAUTHN_DEVICE_SUBTITLE("authHosted.mfaManage.addFactor.webauthn.device_subtitle"),
    ADD_FACTOR_WEBAUTHN_LABEL_FIELD("authHosted.mfaManage.addFactor.webauthn.label_field"),
    ADD_FACTOR_WEBAUTHN_PASSKEY_LABEL_FIELD(
        "authHosted.mfaManage.addFactor.webauthn.passkey_label_field"
    ),
    ADD_FACTOR_WEBAUTHN_LABEL_HINT("authHosted.mfaManage.addFactor.webauthn.label_hint"),
    ADD_FACTOR_WEBAUTHN_CTA("authHosted.mfaManage.addFactor.webauthn.cta"),
    ADD_FACTOR_WEBAUTHN_PASSKEY_CTA("authHosted.mfaManage.addFactor.webauthn.passkey_cta"),
    ADD_FACTOR_WEBAUTHN_WAITING("authHosted.mfaManage.addFactor.webauthn.waiting"),
    ADD_FACTOR_WEBAUTHN_PASSKEY_WAITING("authHosted.mfaManage.addFactor.webauthn.passkey_waiting"),
    ADD_FACTOR_WEBAUTHN_CEREMONY_FAILED("authHosted.mfaManage.addFactor.webauthn.ceremony_failed"),
    ADD_FACTOR_WEBAUTHN_PASSKEY_CEREMONY_FAILED(
        "authHosted.mfaManage.addFactor.webauthn.passkey_ceremony_failed"
    ),
    ADD_FACTOR_WEBAUTHN_DEVICE_UNSUPPORTED(
        "authHosted.mfaManage.addFactor.webauthn.device_unsupported"
    ),
    ADD_FACTOR_WEBAUTHN_PASSKEY_DEVICE_UNSUPPORTED(
        "authHosted.mfaManage.addFactor.webauthn.passkey_device_unsupported"
    ),
    ADD_FACTOR_WEBAUTHN_USE_AUTHENTICATOR(
        "authHosted.mfaManage.addFactor.webauthn.use_authenticator"
    ),

    // Confirming

    CONFIRM_SIGN_OUT_EVERYWHERE_TITLE("authHosted.mfaManage.confirm.sign_out_everywhere.title"),
    CONFIRM_SIGN_OUT_EVERYWHERE_BODY("authHosted.mfaManage.confirm.sign_out_everywhere.body"),
    CONFIRM_SIGN_OUT_EVERYWHERE_SUBMIT("authHosted.mfaManage.confirm.sign_out_everywhere.submit"),
    CONFIRM_SIGN_OUT_EVERYWHERE_INCLUDE_THIS_DEVICE(
        "authHosted.mfaManage.confirm.sign_out_everywhere.include_this_device"
    ),
    CONFIRM_REVOKE_ALL_DEVICES_TITLE("authHosted.mfaManage.confirm.revoke_all_devices.title"),
    CONFIRM_REVOKE_ALL_DEVICES_BODY("authHosted.mfaManage.confirm.revoke_all_devices.body"),
    CONFIRM_REVOKE_ALL_DEVICES_SUBMIT("authHosted.mfaManage.confirm.revoke_all_devices.submit"),

    // The new address's code

    FORM_EMAIL_CHANGE_HEADING("authHosted.formEmailChange.heading"),
    FORM_EMAIL_CHANGE_SUBTITLE("authHosted.formEmailChange.subtitle"),
    FORM_EMAIL_CHANGE_SEND("authHosted.formEmailChange.send"),
    FORM_EMAIL_CHANGE_CODE_BODY("authHosted.formEmailChange.codeBody"),
    FORM_EMAIL_CHANGE_CODE_LABEL("authHosted.formEmailChange.codeLabel"),
    FORM_EMAIL_CHANGE_CONFIRM("authHosted.formEmailChange.confirm"),
    FORM_EMAIL_CHANGE_CODE_INVALID("authHosted.formEmailChange.codeInvalid"),
}
