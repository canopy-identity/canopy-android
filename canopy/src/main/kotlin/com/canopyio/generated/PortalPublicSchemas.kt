// GENERATED FILE: do not edit.
//
// Produced by `./gradlew :tools:generate` from Canopy's published OpenAPI document, for the
// schemas listed in tools/sources.json and every schema they refer to. Edit the API, not this
// file: `./gradlew :tools:generate --args=--check` fails when it is stale, so a hand edit is
// reverted by the next run.
//
// Source: https://canopy-io.com/openapi/portal.json

package com.canopyio

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The OpenAPI schema `PageMetaDto`. */
@ConsistentCopyVisibility
public data class PageInfo
internal constructor(
    /** Current page number (1-based) */
    public val page: Int,
    /** Items per page */
    public val take: Int,
    /** Total number of items matching the query */
    public val itemCount: Int,
    /** Total number of pages */
    public val pageCount: Int,
    /** Whether a previous page exists */
    public val hasPreviousPage: Boolean,
    /** Whether a next page exists */
    public val hasNextPage: Boolean,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("page", page)

        json.put("take", take)

        json.put("item_count", itemCount)

        json.put("page_count", pageCount)

        json.put("has_previous_page", hasPreviousPage)

        json.put("has_next_page", hasNextPage)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): PageInfo =
            PageInfo(
                page = readInt(json.requiredValue("page", "PageMetaDto.page"), "PageMetaDto.page"),
                take = readInt(json.requiredValue("take", "PageMetaDto.take"), "PageMetaDto.take"),
                itemCount =
                    readInt(
                        json.requiredValue("item_count", "PageMetaDto.item_count"),
                        "PageMetaDto.item_count",
                    ),
                pageCount =
                    readInt(
                        json.requiredValue("page_count", "PageMetaDto.page_count"),
                        "PageMetaDto.page_count",
                    ),
                hasPreviousPage =
                    readBoolean(
                        json.requiredValue("has_previous_page", "PageMetaDto.has_previous_page"),
                        "PageMetaDto.has_previous_page",
                    ),
                hasNextPage =
                    readBoolean(
                        json.requiredValue("has_next_page", "PageMetaDto.has_next_page"),
                        "PageMetaDto.has_next_page",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthConfigDto`. */
@ConsistentCopyVisibility
public data class DirectAuthConfig
internal constructor(
    /**
     * The Environment the publishable key names: the same id an identity access token carries as
     * its `environment_id` claim, so a page can tell whether a session it holds belongs to this
     * Environment.
     */
    public val environmentId: String,
    /** Whether password (email + password) login is enabled for this Environment. */
    public val passwordLoginEnabled: Boolean,
    /** Whether passwordless email-OTP login is enabled for this Environment. */
    public val emailOtpLoginEnabled: Boolean,
    /**
     * Whether an identity holding a passkey can sign in with it alone (`POST
     * /v1/identity/auth/login/passkey/options` and `/verify`). A passkey sign-in counts as the
     * second factor.
     */
    public val passkeyLoginEnabled: Boolean,
    /**
     * Whether a phone app holding this publishable key can run a passkey ceremony in this
     * Environment: the key is `native`, a relying party a phone will let the app use resolves (the
     * Environment's `webauthn_rp_id` once its domain serves the files naming the apps, otherwise
     * its active custom auth domain), and at least one active OAuth client names an iOS or Android
     * app. Always `false` for a `web` key. When it is `false`, a passkey ceremony started with a
     * `native` key answers `403` (`auth.native_passkeys_unavailable`), and a sign-in that requires
     * a second factor offers none of the person's passkeys.
     */
    public val nativePasskeysAvailable: Boolean,
    /**
     * Whether single sign-on is a way into this Environment: an active end-user SSO connection is
     * bound to it, the developer's or an organization's. With this, password and email-OTP login
     * all off, an email leads nowhere, so a login page offers only its passkey and provider
     * buttons.
     */
    public val ssoLoginEnabled: Boolean,
    /**
     * The social providers this Environment offers, in the order to show them: Google, GitHub,
     * Microsoft and Apple, then custom providers by display name. Empty when none is enabled. An
     * organization's policy may still refuse one for its members.
     */
    public val socialProviders: List<SocialProvider>,
    /** Whether self-signup (public registration) is enabled. */
    public val allowSelfSignup: Boolean,
    /**
     * Whether a self-signup creates an organization for the new identity and makes them its first
     * member, so the first session after verification already carries `org_id` and `org_roles`.
     */
    public val organizationsCreateOnSignup: Boolean,
    /**
     * Whether this Environment refuses a session to an identity that belongs to no organization
     * (`403 auth.organization_membership_required`), so a sign-in screen can explain the refusal
     * rather than treat it as a wrong password.
     */
    public val organizationsMembershipRequired: Boolean,
    /** Whether login requires a CAPTCHA token. */
    public val requireCaptchaLogin: Boolean,
    /** Whether self-signup requires a CAPTCHA token. */
    public val requireCaptchaSignup: Boolean,
    /**
     * The origin this Environment's auth-email links point at, or null when they land on Canopy's
     * hosted pages. A consumer rendering its own auth screens can confirm at boot that links will
     * reach it, at /verify-email, /reset-password and /accept-invite.
     */
    public val authLinksBaseUrl: String?,
    /**
     * How many days a device is remembered after a second-factor challenge answered with
     * `remember_device: true`, so that browser is not challenged again. 0 means this Environment
     * does not remember devices: `remember_device` is accepted and does nothing, so offer the
     * choice only when this is above 0. Set under Authentication → MFA in the Console.
     */
    public val mfaTrustedDeviceDays: Int,
    /**
     * The password rules this Environment enforces, for rendering signup and reset forms
     * accurately.
     */
    public val passwordPolicy: PasswordPolicy,
    /**
     * The Environment's branding, defaults filled in, so a consumer rendering its own sign-in
     * screens and the organization admin portal show the same name, logo, and color as the hosted
     * pages.
     */
    public val branding: DirectAuthBranding,
    /**
     * The questions a sign-up form asks, in order: `email` and `password`, `first_name` and
     * `last_name` where the Environment asks them, and each field of the customer's own the person
     * may see, with its type, whether it is required and its settings. A field kept to
     * administrators (`person_can_see: false`) is left out. The list's built-in fields alone on a
     * plan without hosted page customization. A field's `label`, `help_text`, `pattern_message` and
     * choice labels here are the field's own wording; `GET /v1/identity/auth/config/text` returns
     * them in a language under `signupFields.<key>.`.
     */
    public val signupFields: List<SignupField>,
    /**
     * What to call the product in a sentence: `branding.product_name`, or the Application's name
     * when none is set, as Canopy's emails do.
     */
    public val productDisplayName: String,
    /**
     * The languages this Environment offers its end users, as lower-case tags (`en`, `pt-br`), in
     * the order the catalogue lists them. Always includes `default_language`. A form asks `GET
     * /v1/identity/auth/config/text` for one of these.
     */
    public val languages: List<String>,
    /** The language to show when the reader's own is not offered. Always one of `languages`. */
    public val defaultLanguage: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("environment_id", environmentId)

        json.put("password_login_enabled", passwordLoginEnabled)

        json.put("email_otp_login_enabled", emailOtpLoginEnabled)

        json.put("passkey_login_enabled", passkeyLoginEnabled)

        json.put("native_passkeys_available", nativePasskeysAvailable)

        json.put("sso_login_enabled", ssoLoginEnabled)

        json.put(
            "social_providers",
            JSONArray().also { array0 ->
                socialProviders.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("allow_self_signup", allowSelfSignup)

        json.put("organizations_create_on_signup", organizationsCreateOnSignup)

        json.put("organizations_membership_required", organizationsMembershipRequired)

        json.put("require_captcha_login", requireCaptchaLogin)

        json.put("require_captcha_signup", requireCaptchaSignup)

        if (authLinksBaseUrl != null) {
            json.put("auth_links_base_url", authLinksBaseUrl)
        }

        json.put("mfa_trusted_device_days", mfaTrustedDeviceDays)

        json.put("password_policy", passwordPolicy.toJson())

        json.put("branding", branding.toJson())

        json.put(
            "signup_fields",
            JSONArray().also { array0 ->
                signupFields.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("product_display_name", productDisplayName)

        json.put(
            "languages",
            JSONArray().also { array0 -> languages.forEach { element0 -> array0.put(element0) } },
        )

        json.put("default_language", defaultLanguage)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthConfig =
            DirectAuthConfig(
                environmentId =
                    readString(
                        json.requiredValue(
                            "environment_id",
                            "IdentityAuthConfigDto.environment_id",
                        ),
                        "IdentityAuthConfigDto.environment_id",
                    ),
                passwordLoginEnabled =
                    readBoolean(
                        json.requiredValue(
                            "password_login_enabled",
                            "IdentityAuthConfigDto.password_login_enabled",
                        ),
                        "IdentityAuthConfigDto.password_login_enabled",
                    ),
                emailOtpLoginEnabled =
                    readBoolean(
                        json.requiredValue(
                            "email_otp_login_enabled",
                            "IdentityAuthConfigDto.email_otp_login_enabled",
                        ),
                        "IdentityAuthConfigDto.email_otp_login_enabled",
                    ),
                passkeyLoginEnabled =
                    readBoolean(
                        json.requiredValue(
                            "passkey_login_enabled",
                            "IdentityAuthConfigDto.passkey_login_enabled",
                        ),
                        "IdentityAuthConfigDto.passkey_login_enabled",
                    ),
                nativePasskeysAvailable =
                    readBoolean(
                        json.requiredValue(
                            "native_passkeys_available",
                            "IdentityAuthConfigDto.native_passkeys_available",
                        ),
                        "IdentityAuthConfigDto.native_passkeys_available",
                    ),
                ssoLoginEnabled =
                    readBoolean(
                        json.requiredValue(
                            "sso_login_enabled",
                            "IdentityAuthConfigDto.sso_login_enabled",
                        ),
                        "IdentityAuthConfigDto.sso_login_enabled",
                    ),
                socialProviders =
                    readArray(
                            json.requiredValue(
                                "social_providers",
                                "IdentityAuthConfigDto.social_providers",
                            ),
                            "IdentityAuthConfigDto.social_providers",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                SocialProvider.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityAuthConfigDto.social_providers[]",
                                    )
                                )
                            }
                        },
                allowSelfSignup =
                    readBoolean(
                        json.requiredValue(
                            "allow_self_signup",
                            "IdentityAuthConfigDto.allow_self_signup",
                        ),
                        "IdentityAuthConfigDto.allow_self_signup",
                    ),
                organizationsCreateOnSignup =
                    readBoolean(
                        json.requiredValue(
                            "organizations_create_on_signup",
                            "IdentityAuthConfigDto.organizations_create_on_signup",
                        ),
                        "IdentityAuthConfigDto.organizations_create_on_signup",
                    ),
                organizationsMembershipRequired =
                    readBoolean(
                        json.requiredValue(
                            "organizations_membership_required",
                            "IdentityAuthConfigDto.organizations_membership_required",
                        ),
                        "IdentityAuthConfigDto.organizations_membership_required",
                    ),
                requireCaptchaLogin =
                    readBoolean(
                        json.requiredValue(
                            "require_captcha_login",
                            "IdentityAuthConfigDto.require_captcha_login",
                        ),
                        "IdentityAuthConfigDto.require_captcha_login",
                    ),
                requireCaptchaSignup =
                    readBoolean(
                        json.requiredValue(
                            "require_captcha_signup",
                            "IdentityAuthConfigDto.require_captcha_signup",
                        ),
                        "IdentityAuthConfigDto.require_captcha_signup",
                    ),
                authLinksBaseUrl =
                    json.optionalValue("auth_links_base_url")?.let { value ->
                        readString(value, "IdentityAuthConfigDto.auth_links_base_url")
                    },
                mfaTrustedDeviceDays =
                    readInt(
                        json.requiredValue(
                            "mfa_trusted_device_days",
                            "IdentityAuthConfigDto.mfa_trusted_device_days",
                        ),
                        "IdentityAuthConfigDto.mfa_trusted_device_days",
                    ),
                passwordPolicy =
                    PasswordPolicy.fromJson(
                        readObject(
                            json.requiredValue(
                                "password_policy",
                                "IdentityAuthConfigDto.password_policy",
                            ),
                            "IdentityAuthConfigDto.password_policy",
                        )
                    ),
                branding =
                    DirectAuthBranding.fromJson(
                        readObject(
                            json.requiredValue("branding", "IdentityAuthConfigDto.branding"),
                            "IdentityAuthConfigDto.branding",
                        )
                    ),
                signupFields =
                    readArray(
                            json.requiredValue(
                                "signup_fields",
                                "IdentityAuthConfigDto.signup_fields",
                            ),
                            "IdentityAuthConfigDto.signup_fields",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                SignupField.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityAuthConfigDto.signup_fields[]",
                                    )
                                )
                            }
                        },
                productDisplayName =
                    readString(
                        json.requiredValue(
                            "product_display_name",
                            "IdentityAuthConfigDto.product_display_name",
                        ),
                        "IdentityAuthConfigDto.product_display_name",
                    ),
                languages =
                    readArray(
                            json.requiredValue("languages", "IdentityAuthConfigDto.languages"),
                            "IdentityAuthConfigDto.languages",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(array0.get(index0), "IdentityAuthConfigDto.languages[]")
                            }
                        },
                defaultLanguage =
                    readString(
                        json.requiredValue(
                            "default_language",
                            "IdentityAuthConfigDto.default_language",
                        ),
                        "IdentityAuthConfigDto.default_language",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthTextDto`. */
@ConsistentCopyVisibility
public data class DirectAuthText
internal constructor(
    /**
     * The language the text is in: the one asked for when the Environment offers it, else the
     * Environment's default language.
     */
    public val language: String,
    /**
     * Which way the language runs, for the form's `dir`: `rtl` for Arabic and Hebrew, `ltr` for the
     * rest.
     */
    public val direction: Direction,
    /**
     * Each text of the form's screens, by the key the hosted pages read it under, with the
     * customer's own wording laid over it where the plan carries hosted page customization. The
     * `sign-in` form: the sign-in, sign-up, password, emailed code, passkey, second-factor
     * challenge, factor enrollment and recovery codes, email verification, forgotten and reset
     * password, and invitation screens, and the form's own screen that takes an emailed
     * verification code under `authHosted.formVerify.*`. The `account` form: the security overview,
     * account changes, adding and removing a factor and regenerating recovery codes, and the form's
     * own screen that confirms a new email address with an emailed code under
     * `authHosted.formEmailChange.*`. Placeholders such as `{{email}}` are left in for the form to
     * fill.
     */
    public val texts: Map<String, String>,
    /**
     * The sentence to show for each refusal a sign-in can carry, by its error `code`: the `code` of
     * an API refusal, and the `error` a social sign-in's return URL carries. A code not listed
     * reads `texts["authHosted.common.genericError"]`.
     */
    public val refusals: Map<String, String>,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Direction(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `ltr`. */
            public val LTR: Direction = Direction("ltr")
            /** `rtl`. */
            public val RTL: Direction = Direction("rtl")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("language", language)

        json.put("direction", direction.rawValue)

        json.put(
            "texts",
            JSONObject().also { object0 ->
                texts.forEach { (key0, value0) -> object0.put(key0, value0) }
            },
        )

        json.put(
            "refusals",
            JSONObject().also { object0 ->
                refusals.forEach { (key0, value0) -> object0.put(key0, value0) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthText =
            DirectAuthText(
                language =
                    readString(
                        json.requiredValue("language", "IdentityAuthTextDto.language"),
                        "IdentityAuthTextDto.language",
                    ),
                direction =
                    Direction(
                        readString(
                            json.requiredValue("direction", "IdentityAuthTextDto.direction"),
                            "IdentityAuthTextDto.direction",
                        )
                    ),
                texts =
                    readObject(
                            json.requiredValue("texts", "IdentityAuthTextDto.texts"),
                            "IdentityAuthTextDto.texts",
                        )
                        .let { object0 ->
                            object0.keys().asSequence().associateWith { key0 ->
                                readString(object0.get(key0), "IdentityAuthTextDto.texts{}")
                            }
                        },
                refusals =
                    readObject(
                            json.requiredValue("refusals", "IdentityAuthTextDto.refusals"),
                            "IdentityAuthTextDto.refusals",
                        )
                        .let { object0 ->
                            object0.keys().asSequence().associateWith { key0 ->
                                readString(object0.get(key0), "IdentityAuthTextDto.refusals{}")
                            }
                        },
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeDto`. */
@ConsistentCopyVisibility
public data class DirectAuthTheme
internal constructor(
    /**
     * Which look the form wears: `light`, `dark`, or `system` to follow the device's appearance.
     */
    public val colorScheme: ColorScheme,
    /** The light look's colors, answered whichever look the form wears. */
    public val light: DirectAuthThemeColors,
    /** The dark look's colors, answered whichever look the form wears. */
    public val dark: DirectAuthThemeColors,
    /** The `radius` the API sends. */
    public val radius: DirectAuthThemeRadius,
    /** The `card` the API sends. */
    public val card: DirectAuthThemeCard,
    /** The `fonts` the API sends. */
    public val fonts: DirectAuthThemeFonts,
    /** The logo and product name above the heading, or null when neither is shown. */
    public val brand: DirectAuthThemeBrand?,
    /**
     * The hosted pages' fixed measures, the same for every Environment: sizes and spacing in CSS px
     * (one point on iOS, one dp on Android, one logical pixel in Flutter), letter spacing in em,
     * weights and line heights as numbers.
     */
    public val metrics: DirectAuthThemeMetrics,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class ColorScheme(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `light`. */
            public val LIGHT: ColorScheme = ColorScheme("light")
            /** `dark`. */
            public val DARK: ColorScheme = ColorScheme("dark")
            /** `system`. */
            public val SYSTEM: ColorScheme = ColorScheme("system")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("color_scheme", colorScheme.rawValue)

        json.put("light", light.toJson())

        json.put("dark", dark.toJson())

        json.put("radius", radius.toJson())

        json.put("card", card.toJson())

        json.put("fonts", fonts.toJson())

        if (brand != null) {
            json.put("brand", brand.toJson())
        }

        json.put("metrics", metrics.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthTheme =
            DirectAuthTheme(
                colorScheme =
                    ColorScheme(
                        readString(
                            json.requiredValue("color_scheme", "IdentityAuthThemeDto.color_scheme"),
                            "IdentityAuthThemeDto.color_scheme",
                        )
                    ),
                light =
                    DirectAuthThemeColors.fromJson(
                        readObject(
                            json.requiredValue("light", "IdentityAuthThemeDto.light"),
                            "IdentityAuthThemeDto.light",
                        )
                    ),
                dark =
                    DirectAuthThemeColors.fromJson(
                        readObject(
                            json.requiredValue("dark", "IdentityAuthThemeDto.dark"),
                            "IdentityAuthThemeDto.dark",
                        )
                    ),
                radius =
                    DirectAuthThemeRadius.fromJson(
                        readObject(
                            json.requiredValue("radius", "IdentityAuthThemeDto.radius"),
                            "IdentityAuthThemeDto.radius",
                        )
                    ),
                card =
                    DirectAuthThemeCard.fromJson(
                        readObject(
                            json.requiredValue("card", "IdentityAuthThemeDto.card"),
                            "IdentityAuthThemeDto.card",
                        )
                    ),
                fonts =
                    DirectAuthThemeFonts.fromJson(
                        readObject(
                            json.requiredValue("fonts", "IdentityAuthThemeDto.fonts"),
                            "IdentityAuthThemeDto.fonts",
                        )
                    ),
                brand =
                    json.optionalValue("brand")?.let { value ->
                        DirectAuthThemeBrand.fromJson(
                            readObject(value, "IdentityAuthThemeDto.brand")
                        )
                    },
                metrics =
                    DirectAuthThemeMetrics.fromJson(
                        readObject(
                            json.requiredValue("metrics", "IdentityAuthThemeDto.metrics"),
                            "IdentityAuthThemeDto.metrics",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityVerifyEmailLinkStateDto`. */
@ConsistentCopyVisibility
public data class EmailVerificationLink
internal constructor(
    /**
     * `valid`: the link verifies its address when spent. `verified`: the address is already
     * verified, by this link or another way. `invalid`: no link was issued with this token.
     * `expired`: the link is past its 24 hours; `POST verify-email/resend-link` mails a new one.
     * `replaced`: a newer verification email replaced it; the newest link works, or `POST
     * verify-email/resend-link` mails a new one.
     */
    public val state: State
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class State(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `valid`. */
            public val VALID: State = State("valid")
            /** `verified`. */
            public val VERIFIED: State = State("verified")
            /** `invalid`. */
            public val INVALID: State = State("invalid")
            /** `expired`. */
            public val EXPIRED: State = State("expired")
            /** `replaced`. */
            public val REPLACED: State = State("replaced")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("state", state.rawValue)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): EmailVerificationLink =
            EmailVerificationLink(
                state =
                    State(
                        readString(
                            json.requiredValue("state", "IdentityVerifyEmailLinkStateDto.state"),
                            "IdentityVerifyEmailLinkStateDto.state",
                        )
                    )
            )
    }
}

/** The OpenAPI schema `IdentityResetPasswordLinkStateDto`. */
@ConsistentCopyVisibility
public data class PasswordResetLink
internal constructor(
    /**
     * `valid`: the link sets a new password when spent. `invalid`: no link was issued with this
     * token. `expired`: the link is past its hour. `used`: a completed reset spent it. `replaced`:
     * a newer reset email replaced it. Every state but `valid` means asking for a new reset email.
     */
    public val state: State
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class State(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `valid`. */
            public val VALID: State = State("valid")
            /** `invalid`. */
            public val INVALID: State = State("invalid")
            /** `expired`. */
            public val EXPIRED: State = State("expired")
            /** `used`. */
            public val USED: State = State("used")
            /** `replaced`. */
            public val REPLACED: State = State("replaced")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("state", state.rawValue)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): PasswordResetLink =
            PasswordResetLink(
                state =
                    State(
                        readString(
                            json.requiredValue("state", "IdentityResetPasswordLinkStateDto.state"),
                            "IdentityResetPasswordLinkStateDto.state",
                        )
                    )
            )
    }
}

/** The OpenAPI schema `IdentityProfileDto`. */
@ConsistentCopyVisibility
public data class AccountProfile
internal constructor(
    /** The `id` the API sends. */
    public val id: String,
    /** The `email` the API sends. */
    public val email: String,
    /** The `first_name` the API sends. */
    public val firstName: String,
    /** The `last_name` the API sends. */
    public val lastName: String,
    /** The `avatar_url` the API sends. */
    public val avatarUrl: String?,
    /** The `email_verified` the API sends. */
    public val emailVerified: Boolean,
    /**
     * Whether the identity has a password. Decides the step-up proof when it holds no second
     * factor: `password` when true, `email_code` when false.
     */
    public val hasPassword: Boolean,
    /**
     * Whether the identity's address is managed by its identity provider, so it cannot be changed
     * here. When true, leave out any way to change email.
     */
    public val emailManagedBySso: Boolean,
    /**
     * Whether the identity's name comes from its organization's single sign-on or directory sync,
     * so it cannot be changed here. When true, show the name without a way to edit it.
     */
    public val nameManaged: Boolean,
    /**
     * The identity's answers to the Environment's sign-up fields it may see, each under its field's
     * key: text for a short text or long text field, a choice's `value` for a dropdown, a number
     * for a number field, and `true` or `false` for a checkbox. A field with no answer is left out,
     * and so is a field whose `person_can_see` is false. `{}` when there are none.
     */
    public val profile: Map<String, SignupAnswer>,
    /** The profile's version. Send it as `If-Match` on `PATCH /v1/identity/auth/me`. */
    public val version: Int,
    /** The `created_at` the API sends. */
    public val createdAt: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("email", email)

        json.put("first_name", firstName)

        json.put("last_name", lastName)

        if (avatarUrl != null) {
            json.put("avatar_url", avatarUrl)
        }

        json.put("email_verified", emailVerified)

        json.put("has_password", hasPassword)

        json.put("email_managed_by_sso", emailManagedBySso)

        json.put("name_managed", nameManaged)

        json.put(
            "profile",
            JSONObject().also { object0 ->
                profile.forEach { (key0, value0) -> object0.put(key0, writeSignupAnswer(value0)) }
            },
        )

        json.put("version", version)

        json.put("created_at", createdAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): AccountProfile =
            AccountProfile(
                id =
                    readString(
                        json.requiredValue("id", "IdentityProfileDto.id"),
                        "IdentityProfileDto.id",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityProfileDto.email"),
                        "IdentityProfileDto.email",
                    ),
                firstName =
                    readString(
                        json.requiredValue("first_name", "IdentityProfileDto.first_name"),
                        "IdentityProfileDto.first_name",
                    ),
                lastName =
                    readString(
                        json.requiredValue("last_name", "IdentityProfileDto.last_name"),
                        "IdentityProfileDto.last_name",
                    ),
                avatarUrl =
                    json.optionalValue("avatar_url")?.let { value ->
                        readString(value, "IdentityProfileDto.avatar_url")
                    },
                emailVerified =
                    readBoolean(
                        json.requiredValue("email_verified", "IdentityProfileDto.email_verified"),
                        "IdentityProfileDto.email_verified",
                    ),
                hasPassword =
                    readBoolean(
                        json.requiredValue("has_password", "IdentityProfileDto.has_password"),
                        "IdentityProfileDto.has_password",
                    ),
                emailManagedBySso =
                    readBoolean(
                        json.requiredValue(
                            "email_managed_by_sso",
                            "IdentityProfileDto.email_managed_by_sso",
                        ),
                        "IdentityProfileDto.email_managed_by_sso",
                    ),
                nameManaged =
                    readBoolean(
                        json.requiredValue("name_managed", "IdentityProfileDto.name_managed"),
                        "IdentityProfileDto.name_managed",
                    ),
                profile =
                    readObject(
                            json.requiredValue("profile", "IdentityProfileDto.profile"),
                            "IdentityProfileDto.profile",
                        )
                        .let { object0 ->
                            object0.keys().asSequence().associateWith { key0 ->
                                readSignupAnswer(object0.get(key0), "IdentityProfileDto.profile{}")
                            }
                        },
                version =
                    readInt(
                        json.requiredValue("version", "IdentityProfileDto.version"),
                        "IdentityProfileDto.version",
                    ),
                createdAt =
                    readString(
                        json.requiredValue("created_at", "IdentityProfileDto.created_at"),
                        "IdentityProfileDto.created_at",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentitySecurityOverviewDto`. */
@ConsistentCopyVisibility
public data class AccountSecurity
internal constructor(
    /**
     * Whether two-step verification is on: the identity holds a factor that counts as a second
     * factor in this Environment.
     */
    public val twoStepEnabled: Boolean,
    /** How many unused recovery codes the identity has left. */
    public val recoveryCodesRemaining: Int,
    /**
     * Whether a second factor may be added here: one is accepted for this identity and the allowed
     * factors leave a kind to add. Equal to `second_factor_kinds` being non-empty.
     */
    public val canAddSecondFactor: Boolean,
    /**
     * The second-factor kinds that may be added, in the order to offer them. Empty when none may be
     * added.
     */
    public val secondFactorKinds: List<SecondFactorKind>,
    /**
     * Whether a passkey to sign in with may be added (`use: sign_in` on `POST
     * /v1/identity/auth/mfa/webauthn/enroll/options`).
     */
    public val canAddSignInPasskey: Boolean,
    /**
     * Whether the identity has no password and may set one with `POST
     * /v1/identity/auth/set-password`: the Environment takes passwords and single sign-on does not
     * manage the identity.
     */
    public val canSetPassword: Boolean,
    /**
     * Whether the identity has a password to change with `POST /v1/identity/auth/change-password`.
     */
    public val canChangePassword: Boolean,
    /**
     * Whether the email address may be changed with `POST /v1/identity/auth/change-email`. False
     * when the identity's identity provider owns it.
     */
    public val canChangeEmail: Boolean,
    /**
     * The proofs the identity can give for a step-up, in the order to offer them: its second
     * factors when it holds one (a passkey through `POST
     * /v1/identity/auth/mfa/step-up/webauthn/options`, the rest through `POST
     * /v1/identity/auth/mfa/step-up`); otherwise `password`; otherwise `email_code`, sent by `POST
     * /v1/identity/auth/mfa/step-up/email`. Empty when it has no proof to give.
     */
    public val stepUpProofs: List<StepUpProof>,
    /**
     * The Environment's enabled social providers the identity has not linked yet. Empty for an
     * identity single sign-on manages, which signs in there only.
     */
    public val linkableSocialProviders: List<LinkableSocialProvider>,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class SecondFactorKind(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `totp`. */
            public val TOTP: SecondFactorKind = SecondFactorKind("totp")
            /** `webauthn`. */
            public val WEBAUTHN: SecondFactorKind = SecondFactorKind("webauthn")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class StepUpProof(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `webauthn`. */
            public val WEBAUTHN: StepUpProof = StepUpProof("webauthn")
            /** `totp`. */
            public val TOTP: StepUpProof = StepUpProof("totp")
            /** `recovery_code`. */
            public val RECOVERY_CODE: StepUpProof = StepUpProof("recovery_code")
            /** `password`. */
            public val PASSWORD: StepUpProof = StepUpProof("password")
            /** `email_code`. */
            public val EMAIL_CODE: StepUpProof = StepUpProof("email_code")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("two_step_enabled", twoStepEnabled)

        json.put("recovery_codes_remaining", recoveryCodesRemaining)

        json.put("can_add_second_factor", canAddSecondFactor)

        json.put(
            "second_factor_kinds",
            JSONArray().also { array0 ->
                secondFactorKinds.forEach { element0 -> array0.put(element0.rawValue) }
            },
        )

        json.put("can_add_sign_in_passkey", canAddSignInPasskey)

        json.put("can_set_password", canSetPassword)

        json.put("can_change_password", canChangePassword)

        json.put("can_change_email", canChangeEmail)

        json.put(
            "step_up_proofs",
            JSONArray().also { array0 ->
                stepUpProofs.forEach { element0 -> array0.put(element0.rawValue) }
            },
        )

        json.put(
            "linkable_social_providers",
            JSONArray().also { array0 ->
                linkableSocialProviders.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): AccountSecurity =
            AccountSecurity(
                twoStepEnabled =
                    readBoolean(
                        json.requiredValue(
                            "two_step_enabled",
                            "IdentitySecurityOverviewDto.two_step_enabled",
                        ),
                        "IdentitySecurityOverviewDto.two_step_enabled",
                    ),
                recoveryCodesRemaining =
                    readInt(
                        json.requiredValue(
                            "recovery_codes_remaining",
                            "IdentitySecurityOverviewDto.recovery_codes_remaining",
                        ),
                        "IdentitySecurityOverviewDto.recovery_codes_remaining",
                    ),
                canAddSecondFactor =
                    readBoolean(
                        json.requiredValue(
                            "can_add_second_factor",
                            "IdentitySecurityOverviewDto.can_add_second_factor",
                        ),
                        "IdentitySecurityOverviewDto.can_add_second_factor",
                    ),
                secondFactorKinds =
                    readArray(
                            json.requiredValue(
                                "second_factor_kinds",
                                "IdentitySecurityOverviewDto.second_factor_kinds",
                            ),
                            "IdentitySecurityOverviewDto.second_factor_kinds",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                SecondFactorKind(
                                    readString(
                                        array0.get(index0),
                                        "IdentitySecurityOverviewDto.second_factor_kinds[]",
                                    )
                                )
                            }
                        },
                canAddSignInPasskey =
                    readBoolean(
                        json.requiredValue(
                            "can_add_sign_in_passkey",
                            "IdentitySecurityOverviewDto.can_add_sign_in_passkey",
                        ),
                        "IdentitySecurityOverviewDto.can_add_sign_in_passkey",
                    ),
                canSetPassword =
                    readBoolean(
                        json.requiredValue(
                            "can_set_password",
                            "IdentitySecurityOverviewDto.can_set_password",
                        ),
                        "IdentitySecurityOverviewDto.can_set_password",
                    ),
                canChangePassword =
                    readBoolean(
                        json.requiredValue(
                            "can_change_password",
                            "IdentitySecurityOverviewDto.can_change_password",
                        ),
                        "IdentitySecurityOverviewDto.can_change_password",
                    ),
                canChangeEmail =
                    readBoolean(
                        json.requiredValue(
                            "can_change_email",
                            "IdentitySecurityOverviewDto.can_change_email",
                        ),
                        "IdentitySecurityOverviewDto.can_change_email",
                    ),
                stepUpProofs =
                    readArray(
                            json.requiredValue(
                                "step_up_proofs",
                                "IdentitySecurityOverviewDto.step_up_proofs",
                            ),
                            "IdentitySecurityOverviewDto.step_up_proofs",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                StepUpProof(
                                    readString(
                                        array0.get(index0),
                                        "IdentitySecurityOverviewDto.step_up_proofs[]",
                                    )
                                )
                            }
                        },
                linkableSocialProviders =
                    readArray(
                            json.requiredValue(
                                "linkable_social_providers",
                                "IdentitySecurityOverviewDto.linkable_social_providers",
                            ),
                            "IdentitySecurityOverviewDto.linkable_social_providers",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                LinkableSocialProvider.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentitySecurityOverviewDto.linkable_social_providers[]",
                                    )
                                )
                            }
                        },
            )
    }
}

/** The OpenAPI schema `IdentitySessionDto`. */
@ConsistentCopyVisibility
public data class AccountSession
internal constructor(
    /**
     * The session's current refresh token id: what `DELETE /sessions/:id` takes. It changes on
     * every refresh; `is_current` is how a client finds its own row. A hosted sign-in no
     * application has exchanged a code for yet is listed by its session id instead.
     */
    public val id: String,
    /**
     * The address the session was signed in from. For a sign-in made through a trusted backend
     * (BFF) presenting a valid secret `X-API-Key`, the browser's address forwarded in
     * `X-Canopy-Client-IP`; otherwise the connection's.
     */
    public val ipAddress: String?,
    /**
     * The user agent the session was signed in from. For a sign-in made through a trusted backend,
     * the browser's, forwarded in `X-Canopy-Client-User-Agent`; otherwise the connection's.
     */
    public val userAgent: String?,
    /**
     * Whether this is the session the request's own access token belongs to (its `sid` claim). A UI
     * marks this row "this device" and should not offer to end it from the list; signing out is
     * what ends it.
     */
    public val isCurrent: Boolean,
    /** The `created_at` the API sends. */
    public val createdAt: String,
    /** The `expires_at` the API sends. */
    public val expiresAt: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        if (ipAddress != null) {
            json.put("ip_address", ipAddress)
        }

        if (userAgent != null) {
            json.put("user_agent", userAgent)
        }

        json.put("is_current", isCurrent)

        json.put("created_at", createdAt)

        json.put("expires_at", expiresAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): AccountSession =
            AccountSession(
                id =
                    readString(
                        json.requiredValue("id", "IdentitySessionDto.id"),
                        "IdentitySessionDto.id",
                    ),
                ipAddress =
                    json.optionalValue("ip_address")?.let { value ->
                        readString(value, "IdentitySessionDto.ip_address")
                    },
                userAgent =
                    json.optionalValue("user_agent")?.let { value ->
                        readString(value, "IdentitySessionDto.user_agent")
                    },
                isCurrent =
                    readBoolean(
                        json.requiredValue("is_current", "IdentitySessionDto.is_current"),
                        "IdentitySessionDto.is_current",
                    ),
                createdAt =
                    readString(
                        json.requiredValue("created_at", "IdentitySessionDto.created_at"),
                        "IdentitySessionDto.created_at",
                    ),
                expiresAt =
                    readString(
                        json.requiredValue("expires_at", "IdentitySessionDto.expires_at"),
                        "IdentitySessionDto.expires_at",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityInviteInfoResponseDto`. */
@ConsistentCopyVisibility
public data class InvitationInfo
internal constructor(
    /** The `email` the API sends. */
    public val email: String,
    /**
     * What this invite does, and which form to render. `activate` creates a net-new identity:
     * collect first name, last name, and a new password. `add_to_app` adds an existing identity to
     * this Environment: collect the existing password (checked, never changed), or accept with the
     * invitee's bearer token. `grant` asks someone already in this Environment to join another
     * organization: accepting is their consent, proven by password or by the bearer token, as
     * `proof_methods` allows. `password_reset` rotates the password on an existing identity:
     * collect only the new password.
     */
    public val intent: Intent,
    /** The organization the invitation joins, or null. */
    public val organizationName: String?,
    /**
     * The office or team beneath the organization the role is held at; null at the organization
     * itself.
     */
    public val nodeName: String?,
    /** The role the invitation grants; null for a membership with no role. */
    public val roleName: String?,
    /** When the role starts to count. */
    public val effectiveFrom: String?,
    /** When the role stops counting. */
    public val effectiveTo: String?,
    /** The sender's name: the organization's administrator, or the platform user who sent it. */
    public val inviterName: String?,
    /**
     * How the invitee may prove they control the invited identity: `password` (the existing one,
     * sent as `password`) and `session` (the invitee's identity access token, sent as
     * `Authorization: Bearer`). Empty for `password_reset`. Password is left out when the identity
     * has none, has a second factor enrolled, or joins an organization that does not allow password
     * sign-in.
     */
    public val proofMethods: List<ProofMethod>,
    /** The `first_name` the API sends. */
    public val firstName: String,
    /** The `last_name` the API sends. */
    public val lastName: String,
    /**
     * Display name of the App the recipient is being invited to. Used by the SPA to render welcome
     * copy without a separate lookup.
     */
    public val appName: String,
    /**
     * Email of the admin who issued the invite. Optional in the response — null when the inviter
     * has been deleted.
     */
    public val inviterEmail: String?,
    /**
     * Admin invites only: true when the invite's Account has an active admin SSO connection
     * covering the invitee's email domain. The SPA then accepts the invite password-less and sends
     * the admin to SSO sign-in.
     */
    public val ssoAvailable: Boolean?,
    /**
     * Admin invites only: true when the invited email already has a Canopy login. Accepting then
     * adds the Account to that login and keeps its password; the SPA asks for no new one.
     */
    public val existingLogin: Boolean?,
    /**
     * True when `password` is left out of `proof_methods` because the organization the invitation
     * joins requires single sign-on: the accept page then says the organization signs its members
     * in with single sign-on, rather than only asking for a sign-in. False otherwise, and always
     * false for `password_reset`.
     */
    public val requiresSso: Boolean,
    /**
     * What accepting asks of a new person (`intent: activate`), in order, as `GET
     * /v1/identity/auth/config` lists a sign-up's fields: `first_name` and `last_name` where the
     * invitation's Environment asks them, and each field of the customer's own the person may see,
     * answered in `profile` on accept. An invitation into no Environment asks both names. Null for
     * every other intent, which asks none.
     */
    public val signupFields: List<SignupField>?,
    /**
     * Present only when the request carries a valid identity access token in `Authorization:
     * Bearer`: true when that token is the invitee's own, so accepting needs no password, and false
     * when it is someone else's. Compared by identity, as the hosted accept page compares its
     * signed-in identity with the invitee, and never names either identity. Absent with no token or
     * one that does not verify.
     */
    public val signedInAsInvitee: Boolean?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Intent(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `activate`. */
            public val ACTIVATE: Intent = Intent("activate")
            /** `add_to_app`. */
            public val ADD_TO_APP: Intent = Intent("add_to_app")
            /** `grant`. */
            public val GRANT: Intent = Intent("grant")
            /** `password_reset`. */
            public val PASSWORD_RESET: Intent = Intent("password_reset")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class ProofMethod(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `password`. */
            public val PASSWORD: ProofMethod = ProofMethod("password")
            /** `session`. */
            public val SESSION: ProofMethod = ProofMethod("session")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("email", email)

        json.put("intent", intent.rawValue)

        if (organizationName != null) {
            json.put("organization_name", organizationName)
        }

        if (nodeName != null) {
            json.put("node_name", nodeName)
        }

        if (roleName != null) {
            json.put("role_name", roleName)
        }

        if (effectiveFrom != null) {
            json.put("effective_from", effectiveFrom)
        }

        if (effectiveTo != null) {
            json.put("effective_to", effectiveTo)
        }

        if (inviterName != null) {
            json.put("inviter_name", inviterName)
        }

        json.put(
            "proof_methods",
            JSONArray().also { array0 ->
                proofMethods.forEach { element0 -> array0.put(element0.rawValue) }
            },
        )

        json.put("first_name", firstName)

        json.put("last_name", lastName)

        json.put("app_name", appName)

        if (inviterEmail != null) {
            json.put("inviter_email", inviterEmail)
        }

        if (ssoAvailable != null) {
            json.put("sso_available", ssoAvailable)
        }

        if (existingLogin != null) {
            json.put("existing_login", existingLogin)
        }

        json.put("requires_sso", requiresSso)

        if (signupFields != null) {
            json.put(
                "signup_fields",
                JSONArray().also { array0 ->
                    signupFields.forEach { element0 -> array0.put(element0.toJson()) }
                },
            )
        }

        if (signedInAsInvitee != null) {
            json.put("signed_in_as_invitee", signedInAsInvitee)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): InvitationInfo =
            InvitationInfo(
                email =
                    readString(
                        json.requiredValue("email", "IdentityInviteInfoResponseDto.email"),
                        "IdentityInviteInfoResponseDto.email",
                    ),
                intent =
                    Intent(
                        readString(
                            json.requiredValue("intent", "IdentityInviteInfoResponseDto.intent"),
                            "IdentityInviteInfoResponseDto.intent",
                        )
                    ),
                organizationName =
                    json.optionalValue("organization_name")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.organization_name")
                    },
                nodeName =
                    json.optionalValue("node_name")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.node_name")
                    },
                roleName =
                    json.optionalValue("role_name")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.role_name")
                    },
                effectiveFrom =
                    json.optionalValue("effective_from")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.effective_from")
                    },
                effectiveTo =
                    json.optionalValue("effective_to")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.effective_to")
                    },
                inviterName =
                    json.optionalValue("inviter_name")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.inviter_name")
                    },
                proofMethods =
                    readArray(
                            json.requiredValue(
                                "proof_methods",
                                "IdentityInviteInfoResponseDto.proof_methods",
                            ),
                            "IdentityInviteInfoResponseDto.proof_methods",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                ProofMethod(
                                    readString(
                                        array0.get(index0),
                                        "IdentityInviteInfoResponseDto.proof_methods[]",
                                    )
                                )
                            }
                        },
                firstName =
                    readString(
                        json.requiredValue(
                            "first_name",
                            "IdentityInviteInfoResponseDto.first_name",
                        ),
                        "IdentityInviteInfoResponseDto.first_name",
                    ),
                lastName =
                    readString(
                        json.requiredValue("last_name", "IdentityInviteInfoResponseDto.last_name"),
                        "IdentityInviteInfoResponseDto.last_name",
                    ),
                appName =
                    readString(
                        json.requiredValue("app_name", "IdentityInviteInfoResponseDto.app_name"),
                        "IdentityInviteInfoResponseDto.app_name",
                    ),
                inviterEmail =
                    json.optionalValue("inviter_email")?.let { value ->
                        readString(value, "IdentityInviteInfoResponseDto.inviter_email")
                    },
                ssoAvailable =
                    json.optionalValue("sso_available")?.let { value ->
                        readBoolean(value, "IdentityInviteInfoResponseDto.sso_available")
                    },
                existingLogin =
                    json.optionalValue("existing_login")?.let { value ->
                        readBoolean(value, "IdentityInviteInfoResponseDto.existing_login")
                    },
                requiresSso =
                    readBoolean(
                        json.requiredValue(
                            "requires_sso",
                            "IdentityInviteInfoResponseDto.requires_sso",
                        ),
                        "IdentityInviteInfoResponseDto.requires_sso",
                    ),
                signupFields =
                    json.optionalValue("signup_fields")?.let { value ->
                        readArray(value, "IdentityInviteInfoResponseDto.signup_fields").let { array0
                            ->
                            List(array0.length()) { index0 ->
                                SignupField.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityInviteInfoResponseDto.signup_fields[]",
                                    )
                                )
                            }
                        }
                    },
                signedInAsInvitee =
                    json.optionalValue("signed_in_as_invitee")?.let { value ->
                        readBoolean(value, "IdentityInviteInfoResponseDto.signed_in_as_invitee")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityAcceptInviteResponseDto`. */
@ConsistentCopyVisibility
public data class AcceptedInvitation
internal constructor(
    /**
     * The invitation's intent. `password_reset` answers with the new-password success; `grant` adds
     * that the person's other organizations are unchanged.
     */
    public val intent: Intent,
    /**
     * The Application the invitation joined. Null for an Account invitation into no Environment:
     * the identity now exists in the Account's directory with nowhere to sign in yet, which the
     * success says instead of offering a sign-in.
     */
    public val appName: String?,
    /**
     * The organization the person joined; null for an invitation into no organization, which
     * answers with the plain success.
     */
    public val organizationName: String?,
    /**
     * The office or team beneath the organization the role is held at; null at the organization
     * itself.
     */
    public val nodeName: String?,
    /** The role the person now holds; null for a membership with no role. */
    public val roleName: String?,
    /**
     * When the role starts to count. A time still ahead means the access starts later, and the
     * success says from when; a time already past, or null, says nothing about a start.
     */
    public val effectiveFrom: String?,
    /**
     * True when the person was already a member of the organization: the success then says so
     * rather than that they joined.
     */
    public val alreadyMember: Boolean,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Intent(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `activate`. */
            public val ACTIVATE: Intent = Intent("activate")
            /** `add_to_app`. */
            public val ADD_TO_APP: Intent = Intent("add_to_app")
            /** `grant`. */
            public val GRANT: Intent = Intent("grant")
            /** `password_reset`. */
            public val PASSWORD_RESET: Intent = Intent("password_reset")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("intent", intent.rawValue)

        if (appName != null) {
            json.put("app_name", appName)
        }

        if (organizationName != null) {
            json.put("organization_name", organizationName)
        }

        if (nodeName != null) {
            json.put("node_name", nodeName)
        }

        if (roleName != null) {
            json.put("role_name", roleName)
        }

        if (effectiveFrom != null) {
            json.put("effective_from", effectiveFrom)
        }

        json.put("already_member", alreadyMember)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): AcceptedInvitation =
            AcceptedInvitation(
                intent =
                    Intent(
                        readString(
                            json.requiredValue("intent", "IdentityAcceptInviteResponseDto.intent"),
                            "IdentityAcceptInviteResponseDto.intent",
                        )
                    ),
                appName =
                    json.optionalValue("app_name")?.let { value ->
                        readString(value, "IdentityAcceptInviteResponseDto.app_name")
                    },
                organizationName =
                    json.optionalValue("organization_name")?.let { value ->
                        readString(value, "IdentityAcceptInviteResponseDto.organization_name")
                    },
                nodeName =
                    json.optionalValue("node_name")?.let { value ->
                        readString(value, "IdentityAcceptInviteResponseDto.node_name")
                    },
                roleName =
                    json.optionalValue("role_name")?.let { value ->
                        readString(value, "IdentityAcceptInviteResponseDto.role_name")
                    },
                effectiveFrom =
                    json.optionalValue("effective_from")?.let { value ->
                        readString(value, "IdentityAcceptInviteResponseDto.effective_from")
                    },
                alreadyMember =
                    readBoolean(
                        json.requiredValue(
                            "already_member",
                            "IdentityAcceptInviteResponseDto.already_member",
                        ),
                        "IdentityAcceptInviteResponseDto.already_member",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityMfaFactorResponseDto`. */
@ConsistentCopyVisibility
public data class AccountFactor
internal constructor(
    /** The `id` the API sends. */
    public val id: String,
    /** The `type` the API sends. */
    public val type: Type,
    /** The `label` the API sends. */
    public val label: String,
    /** The `enrolled_at` the API sends. */
    public val enrolledAt: String,
    /** Last time this factor satisfied a challenge. `null` until the first use. */
    public val lastUsedAt: String?,
    /**
     * For a passkey, the relying-party id it was created under and the only domain it answers on:
     * the Environment's `webauthn_rp_id`, or Canopy's own when the Environment names none. `null`
     * for every other factor type.
     */
    public val webauthnRpId: String?,
    /**
     * Whether the factor was enrolled as a second factor. An authenticator app always is. A passkey
     * is `false` when it was added only to sign in with, which happens where the Account's plan
     * does not include multi-factor authentication and nothing else asks for a second factor; such
     * a passkey is still challenged as a second factor wherever MFA is required.
     */
    public val secondFactor: Boolean,
    /**
     * Whether the Environment's `mfa_factor_allowlist`, narrowed by the policy of the organization
     * the session acts in, still accepts this kind of factor. A factor whose kind was dropped from
     * the list stays here so the person can remove it, but it answers no sign-in challenge and
     * proves no step-up. A person holding no allowed factor is treated as holding none.
     */
    public val allowed: Boolean,
    /**
     * Whether the factor counts as a second factor for this session: where the hosted security page
     * lists it, under two-step verification (`true`) or under how the person signs in (`false`). A
     * factor enrolled as a second factor always counts (`second_factor`); where the Environment, or
     * the organization the session acts in, requires MFA, every passkey counts too, because a
     * passkey added only to sign in with is then challenged as a second factor. Read beside
     * `allowed`, which says whether its kind is still accepted.
     */
    public val countsAsSecondFactor: Boolean,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Type(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `totp`. */
            public val TOTP: Type = Type("totp")
            /** `webauthn`. */
            public val WEBAUTHN: Type = Type("webauthn")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("type", type.rawValue)

        json.put("label", label)

        json.put("enrolled_at", enrolledAt)

        if (lastUsedAt != null) {
            json.put("last_used_at", lastUsedAt)
        }

        if (webauthnRpId != null) {
            json.put("webauthn_rp_id", webauthnRpId)
        }

        json.put("second_factor", secondFactor)

        json.put("allowed", allowed)

        json.put("counts_as_second_factor", countsAsSecondFactor)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): AccountFactor =
            AccountFactor(
                id =
                    readString(
                        json.requiredValue("id", "IdentityMfaFactorResponseDto.id"),
                        "IdentityMfaFactorResponseDto.id",
                    ),
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "IdentityMfaFactorResponseDto.type"),
                            "IdentityMfaFactorResponseDto.type",
                        )
                    ),
                label =
                    readString(
                        json.requiredValue("label", "IdentityMfaFactorResponseDto.label"),
                        "IdentityMfaFactorResponseDto.label",
                    ),
                enrolledAt =
                    readString(
                        json.requiredValue(
                            "enrolled_at",
                            "IdentityMfaFactorResponseDto.enrolled_at",
                        ),
                        "IdentityMfaFactorResponseDto.enrolled_at",
                    ),
                lastUsedAt =
                    json.optionalValue("last_used_at")?.let { value ->
                        readString(value, "IdentityMfaFactorResponseDto.last_used_at")
                    },
                webauthnRpId =
                    json.optionalValue("webauthn_rp_id")?.let { value ->
                        readString(value, "IdentityMfaFactorResponseDto.webauthn_rp_id")
                    },
                secondFactor =
                    readBoolean(
                        json.requiredValue(
                            "second_factor",
                            "IdentityMfaFactorResponseDto.second_factor",
                        ),
                        "IdentityMfaFactorResponseDto.second_factor",
                    ),
                allowed =
                    readBoolean(
                        json.requiredValue("allowed", "IdentityMfaFactorResponseDto.allowed"),
                        "IdentityMfaFactorResponseDto.allowed",
                    ),
                countsAsSecondFactor =
                    readBoolean(
                        json.requiredValue(
                            "counts_as_second_factor",
                            "IdentityMfaFactorResponseDto.counts_as_second_factor",
                        ),
                        "IdentityMfaFactorResponseDto.counts_as_second_factor",
                    ),
            )
    }
}

/** The OpenAPI schema `MfaTotpEnrollStartResponseDto`. */
@ConsistentCopyVisibility
public data class TotpEnrollmentStart
internal constructor(
    /**
     * Opaque short-lived (5 min) sealed token carrying the provisional TOTP secret. Must be
     * returned to the verify endpoint exactly.
     */
    public val enrollmentToken: String,
    /**
     * `otpauth://totp/...` URI for the authenticator app to import. Render as a QR code on the
     * client.
     */
    public val otpauthUri: String,
    /** Human-readable fallback for users who can't scan the QR. Base32-encoded secret string. */
    public val manualEntryKey: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("enrollment_token", enrollmentToken)

        json.put("otpauth_uri", otpauthUri)

        json.put("manual_entry_key", manualEntryKey)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): TotpEnrollmentStart =
            TotpEnrollmentStart(
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "MfaTotpEnrollStartResponseDto.enrollment_token",
                        ),
                        "MfaTotpEnrollStartResponseDto.enrollment_token",
                    ),
                otpauthUri =
                    readString(
                        json.requiredValue(
                            "otpauth_uri",
                            "MfaTotpEnrollStartResponseDto.otpauth_uri",
                        ),
                        "MfaTotpEnrollStartResponseDto.otpauth_uri",
                    ),
                manualEntryKey =
                    readString(
                        json.requiredValue(
                            "manual_entry_key",
                            "MfaTotpEnrollStartResponseDto.manual_entry_key",
                        ),
                        "MfaTotpEnrollStartResponseDto.manual_entry_key",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "TotpEnrollmentStart(enrollmentToken=<redacted>, otpauthUri=<redacted>, manualEntryKey=<redacted>)"
}

/** The OpenAPI schema `IdentityMfaTotpEnrollVerifyResponseDto`. */
@ConsistentCopyVisibility
public data class FactorEnrolled
internal constructor(
    /** The `factor` the API sends. */
    public val factor: EnrolledFactor,
    /**
     * Ten single-use recovery codes. **Shown exactly once** — the server only stores hashes.
     * Display, allow copy/download, and proceed only after the user confirms they have saved them.
     */
    public val recoveryCodes: List<String>,
    /**
     * Monotonically-increasing generation number for this batch. Used by the portal admin surface
     * to show "X of 10 remaining" against the current batch.
     */
    public val recoveryCodesGeneration: Int,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("factor", factor.toJson())

        json.put(
            "recovery_codes",
            JSONArray().also { array0 ->
                recoveryCodes.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put("recovery_codes_generation", recoveryCodesGeneration)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): FactorEnrolled =
            FactorEnrolled(
                factor =
                    EnrolledFactor.fromJson(
                        readObject(
                            json.requiredValue(
                                "factor",
                                "IdentityMfaTotpEnrollVerifyResponseDto.factor",
                            ),
                            "IdentityMfaTotpEnrollVerifyResponseDto.factor",
                        )
                    ),
                recoveryCodes =
                    readArray(
                            json.requiredValue(
                                "recovery_codes",
                                "IdentityMfaTotpEnrollVerifyResponseDto.recovery_codes",
                            ),
                            "IdentityMfaTotpEnrollVerifyResponseDto.recovery_codes",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "IdentityMfaTotpEnrollVerifyResponseDto.recovery_codes[]",
                                )
                            }
                        },
                recoveryCodesGeneration =
                    readInt(
                        json.requiredValue(
                            "recovery_codes_generation",
                            "IdentityMfaTotpEnrollVerifyResponseDto.recovery_codes_generation",
                        ),
                        "IdentityMfaTotpEnrollVerifyResponseDto.recovery_codes_generation",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "FactorEnrolled(factor=$factor, recoveryCodes=<redacted>, recoveryCodesGeneration=$recoveryCodesGeneration)"
}

/** The OpenAPI schema `MfaRecoveryCodesResponseDto`. */
@ConsistentCopyVisibility
public data class RecoveryCodes
internal constructor(
    /**
     * Ten freshly-minted single-use codes. **Shown exactly once** — the prior generation is
     * invalidated in the same call and the server only stores hashes from here on.
     */
    public val recoveryCodes: List<String>,
    /**
     * Monotonically-increasing generation number for this batch. Used by the portal admin surface
     * to show "X of 10 remaining" against the current batch.
     */
    public val recoveryCodesGeneration: Int,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put(
            "recovery_codes",
            JSONArray().also { array0 ->
                recoveryCodes.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put("recovery_codes_generation", recoveryCodesGeneration)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): RecoveryCodes =
            RecoveryCodes(
                recoveryCodes =
                    readArray(
                            json.requiredValue(
                                "recovery_codes",
                                "MfaRecoveryCodesResponseDto.recovery_codes",
                            ),
                            "MfaRecoveryCodesResponseDto.recovery_codes",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "MfaRecoveryCodesResponseDto.recovery_codes[]",
                                )
                            }
                        },
                recoveryCodesGeneration =
                    readInt(
                        json.requiredValue(
                            "recovery_codes_generation",
                            "MfaRecoveryCodesResponseDto.recovery_codes_generation",
                        ),
                        "MfaRecoveryCodesResponseDto.recovery_codes_generation",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "RecoveryCodes(recoveryCodes=<redacted>, recoveryCodesGeneration=$recoveryCodesGeneration)"
}

/** The OpenAPI schema `MfaTrustedDeviceResponseDto`. */
@ConsistentCopyVisibility
public data class TrustedDevice
internal constructor(
    /** The `id` the API sends. */
    public val id: String,
    /**
     * Environment this device was trusted under. The cookie satisfies the MFA gate only for this
     * env; logging into a different env's surface always requires a fresh challenge.
     */
    public val environmentId: String,
    /**
     * Short human-readable label derived from the User-Agent at issuance time (e.g. 'Mozilla/5.0
     * ...'). Truncated to 100 chars.
     */
    public val label: String?,
    /** IP the cookie was issued from. */
    public val ipAddress: String?,
    /** The `created_at` the API sends. */
    public val createdAt: String,
    /** Bumped on every login that presents this cookie successfully. */
    public val lastSeenAt: String,
    /** The `expires_at` the API sends. */
    public val expiresAt: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("environment_id", environmentId)

        if (label != null) {
            json.put("label", label)
        }

        if (ipAddress != null) {
            json.put("ip_address", ipAddress)
        }

        json.put("created_at", createdAt)

        json.put("last_seen_at", lastSeenAt)

        json.put("expires_at", expiresAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): TrustedDevice =
            TrustedDevice(
                id =
                    readString(
                        json.requiredValue("id", "MfaTrustedDeviceResponseDto.id"),
                        "MfaTrustedDeviceResponseDto.id",
                    ),
                environmentId =
                    readString(
                        json.requiredValue(
                            "environment_id",
                            "MfaTrustedDeviceResponseDto.environment_id",
                        ),
                        "MfaTrustedDeviceResponseDto.environment_id",
                    ),
                label =
                    json.optionalValue("label")?.let { value ->
                        readString(value, "MfaTrustedDeviceResponseDto.label")
                    },
                ipAddress =
                    json.optionalValue("ip_address")?.let { value ->
                        readString(value, "MfaTrustedDeviceResponseDto.ip_address")
                    },
                createdAt =
                    readString(
                        json.requiredValue("created_at", "MfaTrustedDeviceResponseDto.created_at"),
                        "MfaTrustedDeviceResponseDto.created_at",
                    ),
                lastSeenAt =
                    readString(
                        json.requiredValue(
                            "last_seen_at",
                            "MfaTrustedDeviceResponseDto.last_seen_at",
                        ),
                        "MfaTrustedDeviceResponseDto.last_seen_at",
                    ),
                expiresAt =
                    readString(
                        json.requiredValue("expires_at", "MfaTrustedDeviceResponseDto.expires_at"),
                        "MfaTrustedDeviceResponseDto.expires_at",
                    ),
            )
    }
}

/** The OpenAPI schema `ResolveIdentitySsoResponseDto`. */
@ConsistentCopyVisibility
public data class SsoRoute
internal constructor(
    /** Whether SSO is available for this email. */
    public val ssoAvailable: Boolean,
    /** The SSO connection id, when available. */
    public val connectionId: String?,
    /** Connection protocol: saml | oidc. */
    public val type: String?,
    /**
     * The sign-in methods this email may use, so a sign-in page shows only what will work: the
     * Environment's methods, narrowed by the organization the email's domain routes to (`sso` alone
     * while it requires SSO), and without `sso` when no connection routes the email. Absent only
     * when the publishable key is unknown. Each is `password`, `email_otp`, `passkey`, `sso`, a
     * social provider (`google`, `github`, `microsoft`, `apple`), or `oidc:<slug>` for a custom
     * OpenID Connect provider.
     */
    public val allowedMethods: List<String>?,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("sso_available", ssoAvailable)

        if (connectionId != null) {
            json.put("connection_id", connectionId)
        }

        if (type != null) {
            json.put("type", type)
        }

        if (allowedMethods != null) {
            json.put(
                "allowed_methods",
                JSONArray().also { array0 ->
                    allowedMethods.forEach { element0 -> array0.put(element0) }
                },
            )
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SsoRoute =
            SsoRoute(
                ssoAvailable =
                    readBoolean(
                        json.requiredValue(
                            "sso_available",
                            "ResolveIdentitySsoResponseDto.sso_available",
                        ),
                        "ResolveIdentitySsoResponseDto.sso_available",
                    ),
                connectionId =
                    json.optionalValue("connection_id")?.let { value ->
                        readString(value, "ResolveIdentitySsoResponseDto.connection_id")
                    },
                type =
                    json.optionalValue("type")?.let { value ->
                        readString(value, "ResolveIdentitySsoResponseDto.type")
                    },
                allowedMethods =
                    json.optionalValue("allowed_methods")?.let { value ->
                        readArray(value, "ResolveIdentitySsoResponseDto.allowed_methods").let {
                            array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "ResolveIdentitySsoResponseDto.allowed_methods[]",
                                )
                            }
                        }
                    },
            )
    }
}

/** The OpenAPI schema `IdentityLinkedAccountResponseDto`. */
@ConsistentCopyVisibility
public data class LinkedAccount
internal constructor(
    /** The link's ID, which `DELETE social-links/:id` takes. */
    public val id: String,
    /**
     * The provider's name as the sign-in page shows it, or, when the provider has been removed, the
     * host the account signed in at.
     */
    public val label: String,
    /** The slug of the provider it signs in through, or null when the provider has been removed. */
    public val slug: String?,
    /**
     * The provider's kind, `oidc` for a custom OpenID Connect provider, or null when the provider
     * has been removed.
     */
    public val kind: Kind?,
    /**
     * The email the provider reported when the account was linked. It need not match the
     * identity's.
     */
    public val email: String?,
    /** The `linked_at` the API sends. */
    public val linkedAt: String,
    /** The last time the identity signed in with this account. */
    public val lastUsedAt: String?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Kind(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `google`. */
            public val GOOGLE: Kind = Kind("google")
            /** `github`. */
            public val GITHUB: Kind = Kind("github")
            /** `microsoft`. */
            public val MICROSOFT: Kind = Kind("microsoft")
            /** `apple`. */
            public val APPLE: Kind = Kind("apple")
            /** `oidc`. */
            public val OIDC: Kind = Kind("oidc")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("label", label)

        if (slug != null) {
            json.put("slug", slug)
        }

        if (kind != null) {
            json.put("kind", kind.rawValue)
        }

        if (email != null) {
            json.put("email", email)
        }

        json.put("linked_at", linkedAt)

        if (lastUsedAt != null) {
            json.put("last_used_at", lastUsedAt)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): LinkedAccount =
            LinkedAccount(
                id =
                    readString(
                        json.requiredValue("id", "IdentityLinkedAccountResponseDto.id"),
                        "IdentityLinkedAccountResponseDto.id",
                    ),
                label =
                    readString(
                        json.requiredValue("label", "IdentityLinkedAccountResponseDto.label"),
                        "IdentityLinkedAccountResponseDto.label",
                    ),
                slug =
                    json.optionalValue("slug")?.let { value ->
                        readString(value, "IdentityLinkedAccountResponseDto.slug")
                    },
                kind =
                    json.optionalValue("kind")?.let { value ->
                        Kind(readString(value, "IdentityLinkedAccountResponseDto.kind"))
                    },
                email =
                    json.optionalValue("email")?.let { value ->
                        readString(value, "IdentityLinkedAccountResponseDto.email")
                    },
                linkedAt =
                    readString(
                        json.requiredValue(
                            "linked_at",
                            "IdentityLinkedAccountResponseDto.linked_at",
                        ),
                        "IdentityLinkedAccountResponseDto.linked_at",
                    ),
                lastUsedAt =
                    json.optionalValue("last_used_at")?.let { value ->
                        readString(value, "IdentityLinkedAccountResponseDto.last_used_at")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityMfaWebAuthnEnrollVerifyResponseDto`. */
@ConsistentCopyVisibility
public data class KeyEnrolled
internal constructor(
    /** The `factor` the API sends. */
    public val factor: EnrolledFactor,
    /**
     * Ten freshly-minted single-use recovery codes — **only present on the first factor
     * enrollment**. Subsequent enrollments return `null` here because the prior batch is still
     * valid; the user already saw it the first time around.
     */
    public val recoveryCodes: List<String>?,
    /**
     * Generation number of the active batch — `null` when no codes were issued from this enrollment
     * (subsequent factor).
     */
    public val recoveryCodesGeneration: Int?,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("factor", factor.toJson())

        if (recoveryCodes != null) {
            json.put(
                "recovery_codes",
                JSONArray().also { array0 ->
                    recoveryCodes.forEach { element0 -> array0.put(element0) }
                },
            )
        }

        if (recoveryCodesGeneration != null) {
            json.put("recovery_codes_generation", recoveryCodesGeneration)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): KeyEnrolled =
            KeyEnrolled(
                factor =
                    EnrolledFactor.fromJson(
                        readObject(
                            json.requiredValue(
                                "factor",
                                "IdentityMfaWebAuthnEnrollVerifyResponseDto.factor",
                            ),
                            "IdentityMfaWebAuthnEnrollVerifyResponseDto.factor",
                        )
                    ),
                recoveryCodes =
                    json.optionalValue("recovery_codes")?.let { value ->
                        readArray(
                                value,
                                "IdentityMfaWebAuthnEnrollVerifyResponseDto.recovery_codes",
                            )
                            .let { array0 ->
                                List(array0.length()) { index0 ->
                                    readString(
                                        array0.get(index0),
                                        "IdentityMfaWebAuthnEnrollVerifyResponseDto.recovery_codes[]",
                                    )
                                }
                            }
                    },
                recoveryCodesGeneration =
                    json.optionalValue("recovery_codes_generation")?.let { value ->
                        readInt(
                            value,
                            "IdentityMfaWebAuthnEnrollVerifyResponseDto.recovery_codes_generation",
                        )
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "KeyEnrolled(factor=$factor, recoveryCodes=${if (recoveryCodes == null) "null" else "<redacted>"}, recoveryCodesGeneration=$recoveryCodesGeneration)"
}

/** The OpenAPI schema `IdentitySocialProviderDto`. */
@ConsistentCopyVisibility
public data class SocialProvider
internal constructor(
    /**
     * The provider's name in this Environment, which its sign-in route takes: the kind for a named
     * provider, the developer's own name for a custom one.
     */
    public val slug: String,
    /** The `kind` the API sends. */
    public val kind: Kind,
    /**
     * What the button says: the provider's own name for a named provider, the developer's choice
     * for a custom one.
     */
    public val displayName: String,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Kind(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `google`. */
            public val GOOGLE: Kind = Kind("google")
            /** `github`. */
            public val GITHUB: Kind = Kind("github")
            /** `microsoft`. */
            public val MICROSOFT: Kind = Kind("microsoft")
            /** `apple`. */
            public val APPLE: Kind = Kind("apple")
            /** `oidc`. */
            public val OIDC: Kind = Kind("oidc")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("slug", slug)

        json.put("kind", kind.rawValue)

        json.put("display_name", displayName)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SocialProvider =
            SocialProvider(
                slug =
                    readString(
                        json.requiredValue("slug", "IdentitySocialProviderDto.slug"),
                        "IdentitySocialProviderDto.slug",
                    ),
                kind =
                    Kind(
                        readString(
                            json.requiredValue("kind", "IdentitySocialProviderDto.kind"),
                            "IdentitySocialProviderDto.kind",
                        )
                    ),
                displayName =
                    readString(
                        json.requiredValue(
                            "display_name",
                            "IdentitySocialProviderDto.display_name",
                        ),
                        "IdentitySocialProviderDto.display_name",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityPasswordPolicyDto`. */
@ConsistentCopyVisibility
public data class PasswordPolicy
internal constructor(
    /** Minimum password length, in characters. */
    public val minLength: Int,
    /** Maximum password length, in characters. */
    public val maxLength: Int,
    /** Whether at least one uppercase letter is required. */
    public val requireUppercase: Boolean,
    /** Whether at least one lowercase letter is required. */
    public val requireLowercase: Boolean,
    /** Whether at least one digit is required. */
    public val requireNumbers: Boolean,
    /** Whether at least one special character is required. */
    public val requireSpecialChar: Boolean,
    /**
     * Whether the password is checked against the HaveIBeenPwned breach corpus. The check is
     * k-anonymous: only the first five characters of the password's SHA-1 leave the server. It
     * fails open — if that service is unreachable the password is allowed — so read this as 'Canopy
     * checks', not as a guarantee that every breached password is refused.
     */
    public val breachCheck: Boolean,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("min_length", minLength)

        json.put("max_length", maxLength)

        json.put("require_uppercase", requireUppercase)

        json.put("require_lowercase", requireLowercase)

        json.put("require_numbers", requireNumbers)

        json.put("require_special_char", requireSpecialChar)

        json.put("breach_check", breachCheck)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): PasswordPolicy =
            PasswordPolicy(
                minLength =
                    readInt(
                        json.requiredValue("min_length", "IdentityPasswordPolicyDto.min_length"),
                        "IdentityPasswordPolicyDto.min_length",
                    ),
                maxLength =
                    readInt(
                        json.requiredValue("max_length", "IdentityPasswordPolicyDto.max_length"),
                        "IdentityPasswordPolicyDto.max_length",
                    ),
                requireUppercase =
                    readBoolean(
                        json.requiredValue(
                            "require_uppercase",
                            "IdentityPasswordPolicyDto.require_uppercase",
                        ),
                        "IdentityPasswordPolicyDto.require_uppercase",
                    ),
                requireLowercase =
                    readBoolean(
                        json.requiredValue(
                            "require_lowercase",
                            "IdentityPasswordPolicyDto.require_lowercase",
                        ),
                        "IdentityPasswordPolicyDto.require_lowercase",
                    ),
                requireNumbers =
                    readBoolean(
                        json.requiredValue(
                            "require_numbers",
                            "IdentityPasswordPolicyDto.require_numbers",
                        ),
                        "IdentityPasswordPolicyDto.require_numbers",
                    ),
                requireSpecialChar =
                    readBoolean(
                        json.requiredValue(
                            "require_special_char",
                            "IdentityPasswordPolicyDto.require_special_char",
                        ),
                        "IdentityPasswordPolicyDto.require_special_char",
                    ),
                breachCheck =
                    readBoolean(
                        json.requiredValue(
                            "breach_check",
                            "IdentityPasswordPolicyDto.breach_check",
                        ),
                        "IdentityPasswordPolicyDto.breach_check",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthBrandingDto`. */
@ConsistentCopyVisibility
public data class DirectAuthBranding
internal constructor(
    /** Null when the customer set none; surfaces then show no name. */
    public val productName: String?,
    /** The `logo_url` the API sends. */
    public val logoUrl: String?,
    /**
     * `full`: the logo is shown alone. `icon`: it is shown at icon size with the product name
     * beside it.
     */
    public val logoKind: LogoKind,
    /**
     * Whether the hosted pages show the product name above the heading: `show` or `hide`. Hidden
     * there, the name still shows in the browser tab, the organization admin portal and the emails.
     */
    public val hostedProductName: HostedProductName,
    /**
     * Whether the hosted pages show the logo above the heading: `show` or `hide`. Hidden there, the
     * logo still shows in the organization admin portal and the emails.
     */
    public val hostedLogo: HostedLogo,
    /** The logo the dark look shows in place of `logo_url`, or null to show the same one. */
    public val logoDarkUrl: String?,
    /** The `favicon_url` the API sends. */
    public val faviconUrl: String?,
    /**
     * Which look the hosted pages wear: `light`, `dark`, or `system` for whichever the visitor's
     * device asks for; `light` when unset.
     */
    public val colorScheme: ColorScheme,
    /** Six-digit hex. */
    public val primaryColor: String,
    /** Six-digit hex, or null for the neutral grey. */
    public val backgroundColor: String?,
    /** Six-digit hex for text on the card, or null for the neutral ink. */
    public val textColor: String?,
    /** Six-digit hex for the card, or null for white. */
    public val surfaceColor: String?,
    /**
     * Six-digit hex for buttons and links in the dark look, or null to derive it from
     * `primary_color`.
     */
    public val primaryDarkColor: String?,
    /**
     * Six-digit hex for the page behind the card in the dark look, or null for the neutral
     * near-black.
     */
    public val backgroundDarkColor: String?,
    /** Six-digit hex for text on the card in the dark look, or null for the neutral light ink. */
    public val textDarkColor: String?,
    /** Six-digit hex for the card in the dark look, or null for the neutral dark card. */
    public val surfaceDarkColor: String?,
    /**
     * How the pages are laid out: one centred `card`, or `split` with a panel beside it. `card`
     * when unset.
     */
    public val layout: Layout,
    /**
     * What is painted behind the card in the `card` layout: the background `color`, a `gradient` or
     * an `image`. `color` when unset.
     */
    public val backgroundStyle: BackgroundStyle,
    /** Six-digit hex at the top of a gradient background, or null for the background color. */
    public val gradientStartColor: String?,
    /** Six-digit hex at the bottom of a gradient background, or null for the background color. */
    public val gradientEndColor: String?,
    /** The dark look's color at the top of the gradient, or null to darken the light look's. */
    public val gradientStartDarkColor: String?,
    /** The dark look's color at the bottom of the gradient, or null to darken the light look's. */
    public val gradientEndDarkColor: String?,
    /** The image behind the card, or null for none. */
    public val backgroundImageUrl: String?,
    /** The image the dark look shows behind the card, or null to dim the same one. */
    public val backgroundImageDarkUrl: String?,
    /** The heading on the split layout's panel, or null for none. */
    public val panelHeading: String?,
    /** The text under the panel's heading, or null for none. */
    public val panelText: String?,
    /** The image that fills the split layout's panel, or null to fill it from the primary color. */
    public val panelImageUrl: String?,
    /** The image the dark look shows on the panel, or null to show the same one. */
    public val panelImageDarkUrl: String?,
    /** How round the corners are; `medium` when unset. */
    public val cornerRadius: CornerRadius,
    /**
     * Whether the card has a border: `border` (a hairline) or `flat` (none); `border` when unset.
     */
    public val cardStyle: CardStyle,
    /** The shadow under the card: `none`, `soft` or `strong`; `soft` when unset. */
    public val cardShadow: CardShadow,
    /**
     * The font headings are set in: a curated font's id (served at
     * `/auth/static/fonts/<id>-400.woff2` and `-600.woff2`) or the https URL of a WOFF2 file. Null
     * follows `body_font`.
     */
    public val headingFont: String?,
    /** The font everything but headings is set in, likewise. Null is the system font. */
    public val bodyFont: String?,
    /** The `support_url` the API sends. */
    public val supportUrl: String?,
    /** The `terms_url` the API sends. */
    public val termsUrl: String?,
    /** The `privacy_url` the API sends. */
    public val privacyUrl: String?,
    /**
     * The customer's notice shown above the sign-in card, already cleaned to the allow-listed
     * markup the hosted pages show, or null for none. Insert it as markup.
     */
    public val noticeHtml: String?,
    /**
     * The customer's content shown under the sign-in card, before the support, terms and privacy
     * links, already cleaned to the allow-listed markup the hosted pages show, or null for none.
     * Insert it as markup.
     */
    public val footerHtml: String?,
    /** Whether to keep the attribution mark. False only when the Account's plan removes it. */
    public val attribution: Boolean,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class LogoKind(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `full`. */
            public val FULL: LogoKind = LogoKind("full")
            /** `icon`. */
            public val ICON: LogoKind = LogoKind("icon")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class HostedProductName(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `show`. */
            public val SHOW: HostedProductName = HostedProductName("show")
            /** `hide`. */
            public val HIDE: HostedProductName = HostedProductName("hide")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class HostedLogo(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `show`. */
            public val SHOW: HostedLogo = HostedLogo("show")
            /** `hide`. */
            public val HIDE: HostedLogo = HostedLogo("hide")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class ColorScheme(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `light`. */
            public val LIGHT: ColorScheme = ColorScheme("light")
            /** `dark`. */
            public val DARK: ColorScheme = ColorScheme("dark")
            /** `system`. */
            public val SYSTEM: ColorScheme = ColorScheme("system")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Layout(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `card`. */
            public val CARD: Layout = Layout("card")
            /** `split`. */
            public val SPLIT: Layout = Layout("split")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class BackgroundStyle(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `color`. */
            public val COLOR: BackgroundStyle = BackgroundStyle("color")
            /** `gradient`. */
            public val GRADIENT: BackgroundStyle = BackgroundStyle("gradient")
            /** `image`. */
            public val IMAGE: BackgroundStyle = BackgroundStyle("image")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class CornerRadius(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `none`. */
            public val NONE: CornerRadius = CornerRadius("none")
            /** `small`. */
            public val SMALL: CornerRadius = CornerRadius("small")
            /** `medium`. */
            public val MEDIUM: CornerRadius = CornerRadius("medium")
            /** `large`. */
            public val LARGE: CornerRadius = CornerRadius("large")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class CardStyle(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `border`. */
            public val BORDER: CardStyle = CardStyle("border")
            /** `flat`. */
            public val FLAT: CardStyle = CardStyle("flat")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class CardShadow(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `none`. */
            public val NONE: CardShadow = CardShadow("none")
            /** `soft`. */
            public val SOFT: CardShadow = CardShadow("soft")
            /** `strong`. */
            public val STRONG: CardShadow = CardShadow("strong")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        if (productName != null) {
            json.put("product_name", productName)
        }

        if (logoUrl != null) {
            json.put("logo_url", logoUrl)
        }

        json.put("logo_kind", logoKind.rawValue)

        json.put("hosted_product_name", hostedProductName.rawValue)

        json.put("hosted_logo", hostedLogo.rawValue)

        if (logoDarkUrl != null) {
            json.put("logo_dark_url", logoDarkUrl)
        }

        if (faviconUrl != null) {
            json.put("favicon_url", faviconUrl)
        }

        json.put("color_scheme", colorScheme.rawValue)

        json.put("primary_color", primaryColor)

        if (backgroundColor != null) {
            json.put("background_color", backgroundColor)
        }

        if (textColor != null) {
            json.put("text_color", textColor)
        }

        if (surfaceColor != null) {
            json.put("surface_color", surfaceColor)
        }

        if (primaryDarkColor != null) {
            json.put("primary_dark_color", primaryDarkColor)
        }

        if (backgroundDarkColor != null) {
            json.put("background_dark_color", backgroundDarkColor)
        }

        if (textDarkColor != null) {
            json.put("text_dark_color", textDarkColor)
        }

        if (surfaceDarkColor != null) {
            json.put("surface_dark_color", surfaceDarkColor)
        }

        json.put("layout", layout.rawValue)

        json.put("background_style", backgroundStyle.rawValue)

        if (gradientStartColor != null) {
            json.put("gradient_start_color", gradientStartColor)
        }

        if (gradientEndColor != null) {
            json.put("gradient_end_color", gradientEndColor)
        }

        if (gradientStartDarkColor != null) {
            json.put("gradient_start_dark_color", gradientStartDarkColor)
        }

        if (gradientEndDarkColor != null) {
            json.put("gradient_end_dark_color", gradientEndDarkColor)
        }

        if (backgroundImageUrl != null) {
            json.put("background_image_url", backgroundImageUrl)
        }

        if (backgroundImageDarkUrl != null) {
            json.put("background_image_dark_url", backgroundImageDarkUrl)
        }

        if (panelHeading != null) {
            json.put("panel_heading", panelHeading)
        }

        if (panelText != null) {
            json.put("panel_text", panelText)
        }

        if (panelImageUrl != null) {
            json.put("panel_image_url", panelImageUrl)
        }

        if (panelImageDarkUrl != null) {
            json.put("panel_image_dark_url", panelImageDarkUrl)
        }

        json.put("corner_radius", cornerRadius.rawValue)

        json.put("card_style", cardStyle.rawValue)

        json.put("card_shadow", cardShadow.rawValue)

        if (headingFont != null) {
            json.put("heading_font", headingFont)
        }

        if (bodyFont != null) {
            json.put("body_font", bodyFont)
        }

        if (supportUrl != null) {
            json.put("support_url", supportUrl)
        }

        if (termsUrl != null) {
            json.put("terms_url", termsUrl)
        }

        if (privacyUrl != null) {
            json.put("privacy_url", privacyUrl)
        }

        if (noticeHtml != null) {
            json.put("notice_html", noticeHtml)
        }

        if (footerHtml != null) {
            json.put("footer_html", footerHtml)
        }

        json.put("attribution", attribution)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthBranding =
            DirectAuthBranding(
                productName =
                    json.optionalValue("product_name")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.product_name")
                    },
                logoUrl =
                    json.optionalValue("logo_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.logo_url")
                    },
                logoKind =
                    LogoKind(
                        readString(
                            json.requiredValue("logo_kind", "IdentityAuthBrandingDto.logo_kind"),
                            "IdentityAuthBrandingDto.logo_kind",
                        )
                    ),
                hostedProductName =
                    HostedProductName(
                        readString(
                            json.requiredValue(
                                "hosted_product_name",
                                "IdentityAuthBrandingDto.hosted_product_name",
                            ),
                            "IdentityAuthBrandingDto.hosted_product_name",
                        )
                    ),
                hostedLogo =
                    HostedLogo(
                        readString(
                            json.requiredValue(
                                "hosted_logo",
                                "IdentityAuthBrandingDto.hosted_logo",
                            ),
                            "IdentityAuthBrandingDto.hosted_logo",
                        )
                    ),
                logoDarkUrl =
                    json.optionalValue("logo_dark_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.logo_dark_url")
                    },
                faviconUrl =
                    json.optionalValue("favicon_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.favicon_url")
                    },
                colorScheme =
                    ColorScheme(
                        readString(
                            json.requiredValue(
                                "color_scheme",
                                "IdentityAuthBrandingDto.color_scheme",
                            ),
                            "IdentityAuthBrandingDto.color_scheme",
                        )
                    ),
                primaryColor =
                    readString(
                        json.requiredValue(
                            "primary_color",
                            "IdentityAuthBrandingDto.primary_color",
                        ),
                        "IdentityAuthBrandingDto.primary_color",
                    ),
                backgroundColor =
                    json.optionalValue("background_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.background_color")
                    },
                textColor =
                    json.optionalValue("text_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.text_color")
                    },
                surfaceColor =
                    json.optionalValue("surface_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.surface_color")
                    },
                primaryDarkColor =
                    json.optionalValue("primary_dark_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.primary_dark_color")
                    },
                backgroundDarkColor =
                    json.optionalValue("background_dark_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.background_dark_color")
                    },
                textDarkColor =
                    json.optionalValue("text_dark_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.text_dark_color")
                    },
                surfaceDarkColor =
                    json.optionalValue("surface_dark_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.surface_dark_color")
                    },
                layout =
                    Layout(
                        readString(
                            json.requiredValue("layout", "IdentityAuthBrandingDto.layout"),
                            "IdentityAuthBrandingDto.layout",
                        )
                    ),
                backgroundStyle =
                    BackgroundStyle(
                        readString(
                            json.requiredValue(
                                "background_style",
                                "IdentityAuthBrandingDto.background_style",
                            ),
                            "IdentityAuthBrandingDto.background_style",
                        )
                    ),
                gradientStartColor =
                    json.optionalValue("gradient_start_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.gradient_start_color")
                    },
                gradientEndColor =
                    json.optionalValue("gradient_end_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.gradient_end_color")
                    },
                gradientStartDarkColor =
                    json.optionalValue("gradient_start_dark_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.gradient_start_dark_color")
                    },
                gradientEndDarkColor =
                    json.optionalValue("gradient_end_dark_color")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.gradient_end_dark_color")
                    },
                backgroundImageUrl =
                    json.optionalValue("background_image_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.background_image_url")
                    },
                backgroundImageDarkUrl =
                    json.optionalValue("background_image_dark_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.background_image_dark_url")
                    },
                panelHeading =
                    json.optionalValue("panel_heading")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.panel_heading")
                    },
                panelText =
                    json.optionalValue("panel_text")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.panel_text")
                    },
                panelImageUrl =
                    json.optionalValue("panel_image_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.panel_image_url")
                    },
                panelImageDarkUrl =
                    json.optionalValue("panel_image_dark_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.panel_image_dark_url")
                    },
                cornerRadius =
                    CornerRadius(
                        readString(
                            json.requiredValue(
                                "corner_radius",
                                "IdentityAuthBrandingDto.corner_radius",
                            ),
                            "IdentityAuthBrandingDto.corner_radius",
                        )
                    ),
                cardStyle =
                    CardStyle(
                        readString(
                            json.requiredValue("card_style", "IdentityAuthBrandingDto.card_style"),
                            "IdentityAuthBrandingDto.card_style",
                        )
                    ),
                cardShadow =
                    CardShadow(
                        readString(
                            json.requiredValue(
                                "card_shadow",
                                "IdentityAuthBrandingDto.card_shadow",
                            ),
                            "IdentityAuthBrandingDto.card_shadow",
                        )
                    ),
                headingFont =
                    json.optionalValue("heading_font")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.heading_font")
                    },
                bodyFont =
                    json.optionalValue("body_font")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.body_font")
                    },
                supportUrl =
                    json.optionalValue("support_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.support_url")
                    },
                termsUrl =
                    json.optionalValue("terms_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.terms_url")
                    },
                privacyUrl =
                    json.optionalValue("privacy_url")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.privacy_url")
                    },
                noticeHtml =
                    json.optionalValue("notice_html")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.notice_html")
                    },
                footerHtml =
                    json.optionalValue("footer_html")?.let { value ->
                        readString(value, "IdentityAuthBrandingDto.footer_html")
                    },
                attribution =
                    readBoolean(
                        json.requiredValue("attribution", "IdentityAuthBrandingDto.attribution"),
                        "IdentityAuthBrandingDto.attribution",
                    ),
            )
    }
}

/** The OpenAPI schema `SignupFieldResponseDto`. */
@ConsistentCopyVisibility
public data class SignupField
internal constructor(
    /**
     * The field's key: `first_name`, `last_name`, `email` or `password` for a built-in field, and
     * the key it was created with for a field of the customer's own.
     */
    public val key: String,
    /** What the field is. `built_in` for a built-in field. */
    public val type: Type,
    /** Whether the person must answer. */
    public val required: Boolean,
    /** What the person reads above the field. */
    public val label: String?,
    /** A line under the field, or null for none. */
    public val helpText: String?,
    /**
     * Whether the person is asked the field and sees their answer. False keeps it to
     * administrators.
     */
    public val personCanSee: Boolean?,
    /** Whether the person may change their answer after sign-up. An administrator always can. */
    public val personCanEdit: Boolean?,
    /** A dropdown's choices, in the order shown; null on every other type. */
    public val choices: List<SignupFieldChoice>?,
    /** The longest answer a text field takes, in characters, or null for the type's own limit. */
    public val maxLength: Int?,
    /** The lowest a number field takes, or null for no lower bound. */
    public val min: Double?,
    /** The highest a number field takes, or null for no upper bound. */
    public val max: Double?,
    /** A regular expression a short text answer must match in full, or null for none. */
    public val pattern: String?,
    /**
     * What the person is told when their answer does not match `pattern`, or null for a general
     * message.
     */
    public val patternMessage: String?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Type(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `built_in`. */
            public val BUILT_IN: Type = Type("built_in")
            /** `short_text`. */
            public val SHORT_TEXT: Type = Type("short_text")
            /** `long_text`. */
            public val LONG_TEXT: Type = Type("long_text")
            /** `dropdown`. */
            public val DROPDOWN: Type = Type("dropdown")
            /** `checkbox`. */
            public val CHECKBOX: Type = Type("checkbox")
            /** `number`. */
            public val NUMBER: Type = Type("number")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("key", key)

        json.put("type", type.rawValue)

        json.put("required", required)

        if (label != null) {
            json.put("label", label)
        }

        if (helpText != null) {
            json.put("help_text", helpText)
        }

        if (personCanSee != null) {
            json.put("person_can_see", personCanSee)
        }

        if (personCanEdit != null) {
            json.put("person_can_edit", personCanEdit)
        }

        if (choices != null) {
            json.put(
                "choices",
                JSONArray().also { array0 ->
                    choices.forEach { element0 -> array0.put(element0.toJson()) }
                },
            )
        }

        if (maxLength != null) {
            json.put("max_length", maxLength)
        }

        if (min != null) {
            json.put("min", min)
        }

        if (max != null) {
            json.put("max", max)
        }

        if (pattern != null) {
            json.put("pattern", pattern)
        }

        if (patternMessage != null) {
            json.put("pattern_message", patternMessage)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SignupField =
            SignupField(
                key =
                    readString(
                        json.requiredValue("key", "SignupFieldResponseDto.key"),
                        "SignupFieldResponseDto.key",
                    ),
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "SignupFieldResponseDto.type"),
                            "SignupFieldResponseDto.type",
                        )
                    ),
                required =
                    readBoolean(
                        json.requiredValue("required", "SignupFieldResponseDto.required"),
                        "SignupFieldResponseDto.required",
                    ),
                label =
                    json.optionalValue("label")?.let { value ->
                        readString(value, "SignupFieldResponseDto.label")
                    },
                helpText =
                    json.optionalValue("help_text")?.let { value ->
                        readString(value, "SignupFieldResponseDto.help_text")
                    },
                personCanSee =
                    json.optionalValue("person_can_see")?.let { value ->
                        readBoolean(value, "SignupFieldResponseDto.person_can_see")
                    },
                personCanEdit =
                    json.optionalValue("person_can_edit")?.let { value ->
                        readBoolean(value, "SignupFieldResponseDto.person_can_edit")
                    },
                choices =
                    json.optionalValue("choices")?.let { value ->
                        readArray(value, "SignupFieldResponseDto.choices").let { array0 ->
                            List(array0.length()) { index0 ->
                                SignupFieldChoice.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "SignupFieldResponseDto.choices[]",
                                    )
                                )
                            }
                        }
                    },
                maxLength =
                    json.optionalValue("max_length")?.let { value ->
                        readInt(value, "SignupFieldResponseDto.max_length")
                    },
                min =
                    json.optionalValue("min")?.let { value ->
                        readDouble(value, "SignupFieldResponseDto.min")
                    },
                max =
                    json.optionalValue("max")?.let { value ->
                        readDouble(value, "SignupFieldResponseDto.max")
                    },
                pattern =
                    json.optionalValue("pattern")?.let { value ->
                        readString(value, "SignupFieldResponseDto.pattern")
                    },
                patternMessage =
                    json.optionalValue("pattern_message")?.let { value ->
                        readString(value, "SignupFieldResponseDto.pattern_message")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeColorsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeColors
internal constructor(
    /**
     * The page behind the card, which the footer's color is worked out against. A form on a web
     * page does not paint it: the page around the form is the customer's.
     */
    public val background: String,
    /** The support, terms and privacy links and the attribution mark under the card. */
    public val footer: String,
    /** The card. */
    public val surface: String,
    /** A panel on the card: the recovery codes, the tab bar, the setup key's box. */
    public val surface2: String,
    /** A faint panel on the card. */
    public val surface3: String,
    /** A field's fill. */
    public val fieldBackground: String,
    /** Text on the card, the labels and the typed text. */
    public val text: String,
    /** Strong secondary text. */
    public val textSecondary: String,
    /** Muted text: subtitles, hints and details. */
    public val textMuted: String,
    /** Hairlines between rows, the divider, and the card's border. */
    public val line: String,
    /** A field's border, and a secondary button's. */
    public val fieldBorder: String,
    /** The primary button's fill. */
    public val button: String,
    /** The primary button's label. */
    public val buttonText: String,
    /** The primary button's fill while it is pressed (on a web page, under the pointer). */
    public val buttonHover: String,
    /** Links, selected states, a checked box, and the icons in tiles. */
    public val link: String,
    /** A focused field's border and ring. */
    public val focus: String,
    /** Selected and pressed rows, and icon tiles. */
    public val tint: String,
    /** The halo around a focused field, and the edge of a tinted tile. */
    public val tintStrong: String,
    /** A field's refusal and its border. */
    public val error: String,
    /** A destructive button's fill. */
    public val dangerButton: String,
    /** A destructive button's label. */
    public val dangerButtonText: String,
    /** Red, green and amber, each with the tint, line and ink of a message drawn in it. */
    public val status: DirectAuthThemeStatuses,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("background", background)

        json.put("footer", footer)

        json.put("surface", surface)

        json.put("surface_2", surface2)

        json.put("surface_3", surface3)

        json.put("field_background", fieldBackground)

        json.put("text", text)

        json.put("text_secondary", textSecondary)

        json.put("text_muted", textMuted)

        json.put("line", line)

        json.put("field_border", fieldBorder)

        json.put("button", button)

        json.put("button_text", buttonText)

        json.put("button_hover", buttonHover)

        json.put("link", link)

        json.put("focus", focus)

        json.put("tint", tint)

        json.put("tint_strong", tintStrong)

        json.put("error", error)

        json.put("danger_button", dangerButton)

        json.put("danger_button_text", dangerButtonText)

        json.put("status", status.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeColors =
            DirectAuthThemeColors(
                background =
                    readString(
                        json.requiredValue("background", "IdentityAuthThemeColorsDto.background"),
                        "IdentityAuthThemeColorsDto.background",
                    ),
                footer =
                    readString(
                        json.requiredValue("footer", "IdentityAuthThemeColorsDto.footer"),
                        "IdentityAuthThemeColorsDto.footer",
                    ),
                surface =
                    readString(
                        json.requiredValue("surface", "IdentityAuthThemeColorsDto.surface"),
                        "IdentityAuthThemeColorsDto.surface",
                    ),
                surface2 =
                    readString(
                        json.requiredValue("surface_2", "IdentityAuthThemeColorsDto.surface_2"),
                        "IdentityAuthThemeColorsDto.surface_2",
                    ),
                surface3 =
                    readString(
                        json.requiredValue("surface_3", "IdentityAuthThemeColorsDto.surface_3"),
                        "IdentityAuthThemeColorsDto.surface_3",
                    ),
                fieldBackground =
                    readString(
                        json.requiredValue(
                            "field_background",
                            "IdentityAuthThemeColorsDto.field_background",
                        ),
                        "IdentityAuthThemeColorsDto.field_background",
                    ),
                text =
                    readString(
                        json.requiredValue("text", "IdentityAuthThemeColorsDto.text"),
                        "IdentityAuthThemeColorsDto.text",
                    ),
                textSecondary =
                    readString(
                        json.requiredValue(
                            "text_secondary",
                            "IdentityAuthThemeColorsDto.text_secondary",
                        ),
                        "IdentityAuthThemeColorsDto.text_secondary",
                    ),
                textMuted =
                    readString(
                        json.requiredValue("text_muted", "IdentityAuthThemeColorsDto.text_muted"),
                        "IdentityAuthThemeColorsDto.text_muted",
                    ),
                line =
                    readString(
                        json.requiredValue("line", "IdentityAuthThemeColorsDto.line"),
                        "IdentityAuthThemeColorsDto.line",
                    ),
                fieldBorder =
                    readString(
                        json.requiredValue(
                            "field_border",
                            "IdentityAuthThemeColorsDto.field_border",
                        ),
                        "IdentityAuthThemeColorsDto.field_border",
                    ),
                button =
                    readString(
                        json.requiredValue("button", "IdentityAuthThemeColorsDto.button"),
                        "IdentityAuthThemeColorsDto.button",
                    ),
                buttonText =
                    readString(
                        json.requiredValue("button_text", "IdentityAuthThemeColorsDto.button_text"),
                        "IdentityAuthThemeColorsDto.button_text",
                    ),
                buttonHover =
                    readString(
                        json.requiredValue(
                            "button_hover",
                            "IdentityAuthThemeColorsDto.button_hover",
                        ),
                        "IdentityAuthThemeColorsDto.button_hover",
                    ),
                link =
                    readString(
                        json.requiredValue("link", "IdentityAuthThemeColorsDto.link"),
                        "IdentityAuthThemeColorsDto.link",
                    ),
                focus =
                    readString(
                        json.requiredValue("focus", "IdentityAuthThemeColorsDto.focus"),
                        "IdentityAuthThemeColorsDto.focus",
                    ),
                tint =
                    readString(
                        json.requiredValue("tint", "IdentityAuthThemeColorsDto.tint"),
                        "IdentityAuthThemeColorsDto.tint",
                    ),
                tintStrong =
                    readString(
                        json.requiredValue("tint_strong", "IdentityAuthThemeColorsDto.tint_strong"),
                        "IdentityAuthThemeColorsDto.tint_strong",
                    ),
                error =
                    readString(
                        json.requiredValue("error", "IdentityAuthThemeColorsDto.error"),
                        "IdentityAuthThemeColorsDto.error",
                    ),
                dangerButton =
                    readString(
                        json.requiredValue(
                            "danger_button",
                            "IdentityAuthThemeColorsDto.danger_button",
                        ),
                        "IdentityAuthThemeColorsDto.danger_button",
                    ),
                dangerButtonText =
                    readString(
                        json.requiredValue(
                            "danger_button_text",
                            "IdentityAuthThemeColorsDto.danger_button_text",
                        ),
                        "IdentityAuthThemeColorsDto.danger_button_text",
                    ),
                status =
                    DirectAuthThemeStatuses.fromJson(
                        readObject(
                            json.requiredValue("status", "IdentityAuthThemeColorsDto.status"),
                            "IdentityAuthThemeColorsDto.status",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeRadiusDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeRadius
internal constructor(
    /** The card. */
    public val card: Double,
    /** The icon tile above an outcome's heading. */
    public val mark: Double,
    /** Panels on the card: method rows, the recovery codes, the tab bar, the QR code. */
    public val panel: Double,
    /** An icon logo and the icon tiles in method rows. */
    public val icon: Double,
    /** Fields, buttons, messages, tabs and the setup key's box. */
    public val control: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("card", card)

        json.put("mark", mark)

        json.put("panel", panel)

        json.put("icon", icon)

        json.put("control", control)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeRadius =
            DirectAuthThemeRadius(
                card =
                    readDouble(
                        json.requiredValue("card", "IdentityAuthThemeRadiusDto.card"),
                        "IdentityAuthThemeRadiusDto.card",
                    ),
                mark =
                    readDouble(
                        json.requiredValue("mark", "IdentityAuthThemeRadiusDto.mark"),
                        "IdentityAuthThemeRadiusDto.mark",
                    ),
                panel =
                    readDouble(
                        json.requiredValue("panel", "IdentityAuthThemeRadiusDto.panel"),
                        "IdentityAuthThemeRadiusDto.panel",
                    ),
                icon =
                    readDouble(
                        json.requiredValue("icon", "IdentityAuthThemeRadiusDto.icon"),
                        "IdentityAuthThemeRadiusDto.icon",
                    ),
                control =
                    readDouble(
                        json.requiredValue("control", "IdentityAuthThemeRadiusDto.control"),
                        "IdentityAuthThemeRadiusDto.control",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeCardDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeCard
internal constructor(
    /**
     * Whether the card's border is drawn, in the look's `line` color. A card with none keeps the
     * clear edge's width, so it keeps its size.
     */
    public val bordered: Boolean,
    /** The border's width, in px, drawn or clear. */
    public val borderWidth: Double,
    /** The card's shadow, its layers from the top; no layers for none. */
    public val shadow: List<DirectAuthThemeShadowLayer>,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("bordered", bordered)

        json.put("border_width", borderWidth)

        json.put(
            "shadow",
            JSONArray().also { array0 ->
                shadow.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeCard =
            DirectAuthThemeCard(
                bordered =
                    readBoolean(
                        json.requiredValue("bordered", "IdentityAuthThemeCardDto.bordered"),
                        "IdentityAuthThemeCardDto.bordered",
                    ),
                borderWidth =
                    readDouble(
                        json.requiredValue("border_width", "IdentityAuthThemeCardDto.border_width"),
                        "IdentityAuthThemeCardDto.border_width",
                    ),
                shadow =
                    readArray(
                            json.requiredValue("shadow", "IdentityAuthThemeCardDto.shadow"),
                            "IdentityAuthThemeCardDto.shadow",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                DirectAuthThemeShadowLayer.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityAuthThemeCardDto.shadow[]",
                                    )
                                )
                            }
                        },
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeFontsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeFonts
internal constructor(
    /**
     * The font everything but headings is set in, or null for the system font: no font is set, or a
     * font file is set by URL, which names no family a phone can match.
     */
    public val body: DirectAuthThemeFont?,
    /**
     * The font headings, the product name and a split layout's heading are set in: the body's where
     * none of its own is set, and null for the system font.
     */
    public val heading: DirectAuthThemeFont?,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        if (body != null) {
            json.put("body", body.toJson())
        }

        if (heading != null) {
            json.put("heading", heading.toJson())
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeFonts =
            DirectAuthThemeFonts(
                body =
                    json.optionalValue("body")?.let { value ->
                        DirectAuthThemeFont.fromJson(
                            readObject(value, "IdentityAuthThemeFontsDto.body")
                        )
                    },
                heading =
                    json.optionalValue("heading")?.let { value ->
                        DirectAuthThemeFont.fromJson(
                            readObject(value, "IdentityAuthThemeFontsDto.heading")
                        )
                    },
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeBrandDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeBrand
internal constructor(
    /** The logo, or null when none is shown. */
    public val logo: DirectAuthThemeLogo?,
    /**
     * The product name drawn beside an icon logo, or alone as a wordmark when there is no logo, in
     * the heading font; null when none is drawn (a full logo carries it).
     */
    public val name: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        if (logo != null) {
            json.put("logo", logo.toJson())
        }

        if (name != null) {
            json.put("name", name)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeBrand =
            DirectAuthThemeBrand(
                logo =
                    json.optionalValue("logo")?.let { value ->
                        DirectAuthThemeLogo.fromJson(
                            readObject(value, "IdentityAuthThemeBrandDto.logo")
                        )
                    },
                name =
                    json.optionalValue("name")?.let { value ->
                        readString(value, "IdentityAuthThemeBrandDto.name")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeMetrics
internal constructor(
    /** The `text` the API sends. */
    public val text: DirectAuthThemeTextMetrics,
    /** The `card` the API sends. */
    public val card: DirectAuthThemeCardMetrics,
    /** The `brand` the API sends. */
    public val brand: DirectAuthThemeBrandMetrics,
    /** The `heading` the API sends. */
    public val heading: DirectAuthThemeHeadingMetrics,
    /** The `spacing` the API sends. */
    public val spacing: DirectAuthThemeSpacingMetrics,
    /** The `fields` the API sends. */
    public val fields: DirectAuthThemeFieldsMetrics,
    /** The `buttons` the API sends. */
    public val buttons: DirectAuthThemeButtonsMetrics,
    /** The `links` the API sends. */
    public val links: DirectAuthThemeLinksMetrics,
    /** The `alerts` the API sends. */
    public val alerts: DirectAuthThemeAlertsMetrics,
    /** The `checkbox` the API sends. */
    public val checkbox: DirectAuthThemeCheckboxMetrics,
    /** The `method_rows` the API sends. */
    public val methodRows: DirectAuthThemeMethodRowsMetrics,
    /** The `codes` the API sends. */
    public val codes: DirectAuthThemeCodesMetrics,
    /** The `qr` the API sends. */
    public val qr: DirectAuthThemeQrMetrics,
    /** The `tabs` the API sends. */
    public val tabs: DirectAuthThemeTabsMetrics,
    /** The `footer` the API sends. */
    public val footer: DirectAuthThemeFooterMetrics,
    /** The `compact` the API sends. */
    public val compact: DirectAuthThemeCompactMetrics,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("text", text.toJson())

        json.put("card", card.toJson())

        json.put("brand", brand.toJson())

        json.put("heading", heading.toJson())

        json.put("spacing", spacing.toJson())

        json.put("fields", fields.toJson())

        json.put("buttons", buttons.toJson())

        json.put("links", links.toJson())

        json.put("alerts", alerts.toJson())

        json.put("checkbox", checkbox.toJson())

        json.put("method_rows", methodRows.toJson())

        json.put("codes", codes.toJson())

        json.put("qr", qr.toJson())

        json.put("tabs", tabs.toJson())

        json.put("footer", footer.toJson())

        json.put("compact", compact.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeMetrics =
            DirectAuthThemeMetrics(
                text =
                    DirectAuthThemeTextMetrics.fromJson(
                        readObject(
                            json.requiredValue("text", "IdentityAuthThemeMetricsDto.text"),
                            "IdentityAuthThemeMetricsDto.text",
                        )
                    ),
                card =
                    DirectAuthThemeCardMetrics.fromJson(
                        readObject(
                            json.requiredValue("card", "IdentityAuthThemeMetricsDto.card"),
                            "IdentityAuthThemeMetricsDto.card",
                        )
                    ),
                brand =
                    DirectAuthThemeBrandMetrics.fromJson(
                        readObject(
                            json.requiredValue("brand", "IdentityAuthThemeMetricsDto.brand"),
                            "IdentityAuthThemeMetricsDto.brand",
                        )
                    ),
                heading =
                    DirectAuthThemeHeadingMetrics.fromJson(
                        readObject(
                            json.requiredValue("heading", "IdentityAuthThemeMetricsDto.heading"),
                            "IdentityAuthThemeMetricsDto.heading",
                        )
                    ),
                spacing =
                    DirectAuthThemeSpacingMetrics.fromJson(
                        readObject(
                            json.requiredValue("spacing", "IdentityAuthThemeMetricsDto.spacing"),
                            "IdentityAuthThemeMetricsDto.spacing",
                        )
                    ),
                fields =
                    DirectAuthThemeFieldsMetrics.fromJson(
                        readObject(
                            json.requiredValue("fields", "IdentityAuthThemeMetricsDto.fields"),
                            "IdentityAuthThemeMetricsDto.fields",
                        )
                    ),
                buttons =
                    DirectAuthThemeButtonsMetrics.fromJson(
                        readObject(
                            json.requiredValue("buttons", "IdentityAuthThemeMetricsDto.buttons"),
                            "IdentityAuthThemeMetricsDto.buttons",
                        )
                    ),
                links =
                    DirectAuthThemeLinksMetrics.fromJson(
                        readObject(
                            json.requiredValue("links", "IdentityAuthThemeMetricsDto.links"),
                            "IdentityAuthThemeMetricsDto.links",
                        )
                    ),
                alerts =
                    DirectAuthThemeAlertsMetrics.fromJson(
                        readObject(
                            json.requiredValue("alerts", "IdentityAuthThemeMetricsDto.alerts"),
                            "IdentityAuthThemeMetricsDto.alerts",
                        )
                    ),
                checkbox =
                    DirectAuthThemeCheckboxMetrics.fromJson(
                        readObject(
                            json.requiredValue("checkbox", "IdentityAuthThemeMetricsDto.checkbox"),
                            "IdentityAuthThemeMetricsDto.checkbox",
                        )
                    ),
                methodRows =
                    DirectAuthThemeMethodRowsMetrics.fromJson(
                        readObject(
                            json.requiredValue(
                                "method_rows",
                                "IdentityAuthThemeMetricsDto.method_rows",
                            ),
                            "IdentityAuthThemeMetricsDto.method_rows",
                        )
                    ),
                codes =
                    DirectAuthThemeCodesMetrics.fromJson(
                        readObject(
                            json.requiredValue("codes", "IdentityAuthThemeMetricsDto.codes"),
                            "IdentityAuthThemeMetricsDto.codes",
                        )
                    ),
                qr =
                    DirectAuthThemeQrMetrics.fromJson(
                        readObject(
                            json.requiredValue("qr", "IdentityAuthThemeMetricsDto.qr"),
                            "IdentityAuthThemeMetricsDto.qr",
                        )
                    ),
                tabs =
                    DirectAuthThemeTabsMetrics.fromJson(
                        readObject(
                            json.requiredValue("tabs", "IdentityAuthThemeMetricsDto.tabs"),
                            "IdentityAuthThemeMetricsDto.tabs",
                        )
                    ),
                footer =
                    DirectAuthThemeFooterMetrics.fromJson(
                        readObject(
                            json.requiredValue("footer", "IdentityAuthThemeMetricsDto.footer"),
                            "IdentityAuthThemeMetricsDto.footer",
                        )
                    ),
                compact =
                    DirectAuthThemeCompactMetrics.fromJson(
                        readObject(
                            json.requiredValue("compact", "IdentityAuthThemeMetricsDto.compact"),
                            "IdentityAuthThemeMetricsDto.compact",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityUserDto`. */
@ConsistentCopyVisibility
public data class DirectIdentity
internal constructor(
    /** The `id` the API sends. */
    public val id: String,
    /** The `email` the API sends. */
    public val email: String,
    /** The `first_name` the API sends. */
    public val firstName: String,
    /** The `last_name` the API sends. */
    public val lastName: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("email", email)

        json.put("first_name", firstName)

        json.put("last_name", lastName)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectIdentity =
            DirectIdentity(
                id =
                    readString(
                        json.requiredValue("id", "IdentityUserDto.id"),
                        "IdentityUserDto.id",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityUserDto.email"),
                        "IdentityUserDto.email",
                    ),
                firstName =
                    readString(
                        json.requiredValue("first_name", "IdentityUserDto.first_name"),
                        "IdentityUserDto.first_name",
                    ),
                lastName =
                    readString(
                        json.requiredValue("last_name", "IdentityUserDto.last_name"),
                        "IdentityUserDto.last_name",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityLinkableProviderDto`. */
@ConsistentCopyVisibility
public data class LinkableSocialProvider
internal constructor(
    /** The provider's slug, for `POST /v1/identity/auth/social-links/:provider/start`. */
    public val slug: String,
    /** The provider's kind, such as `google`. */
    public val kind: String,
    /** The provider's display name. */
    public val label: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("slug", slug)

        json.put("kind", kind)

        json.put("label", label)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): LinkableSocialProvider =
            LinkableSocialProvider(
                slug =
                    readString(
                        json.requiredValue("slug", "IdentityLinkableProviderDto.slug"),
                        "IdentityLinkableProviderDto.slug",
                    ),
                kind =
                    readString(
                        json.requiredValue("kind", "IdentityLinkableProviderDto.kind"),
                        "IdentityLinkableProviderDto.kind",
                    ),
                label =
                    readString(
                        json.requiredValue("label", "IdentityLinkableProviderDto.label"),
                        "IdentityLinkableProviderDto.label",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityEnrolledFactorResponseDto`. */
@ConsistentCopyVisibility
public data class EnrolledFactor
internal constructor(
    /** The `id` the API sends. */
    public val id: String,
    /** The `type` the API sends. */
    public val type: Type,
    /** The `label` the API sends. */
    public val label: String,
    /** The `enrolled_at` the API sends. */
    public val enrolledAt: String,
    /** Last time this factor satisfied a challenge. `null` until the first use. */
    public val lastUsedAt: String?,
    /**
     * For a passkey, the relying-party id it was created under and the only domain it answers on:
     * the Environment's `webauthn_rp_id`, or Canopy's own when the Environment names none. `null`
     * for every other factor type.
     */
    public val webauthnRpId: String?,
    /**
     * Whether the factor was enrolled as a second factor. An authenticator app always is. A passkey
     * is `false` when it was added only to sign in with, which happens where the Account's plan
     * does not include multi-factor authentication and nothing else asks for a second factor; such
     * a passkey is still challenged as a second factor wherever MFA is required.
     */
    public val secondFactor: Boolean,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Type(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `totp`. */
            public val TOTP: Type = Type("totp")
            /** `webauthn`. */
            public val WEBAUTHN: Type = Type("webauthn")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("type", type.rawValue)

        json.put("label", label)

        json.put("enrolled_at", enrolledAt)

        if (lastUsedAt != null) {
            json.put("last_used_at", lastUsedAt)
        }

        if (webauthnRpId != null) {
            json.put("webauthn_rp_id", webauthnRpId)
        }

        json.put("second_factor", secondFactor)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): EnrolledFactor =
            EnrolledFactor(
                id =
                    readString(
                        json.requiredValue("id", "IdentityEnrolledFactorResponseDto.id"),
                        "IdentityEnrolledFactorResponseDto.id",
                    ),
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "IdentityEnrolledFactorResponseDto.type"),
                            "IdentityEnrolledFactorResponseDto.type",
                        )
                    ),
                label =
                    readString(
                        json.requiredValue("label", "IdentityEnrolledFactorResponseDto.label"),
                        "IdentityEnrolledFactorResponseDto.label",
                    ),
                enrolledAt =
                    readString(
                        json.requiredValue(
                            "enrolled_at",
                            "IdentityEnrolledFactorResponseDto.enrolled_at",
                        ),
                        "IdentityEnrolledFactorResponseDto.enrolled_at",
                    ),
                lastUsedAt =
                    json.optionalValue("last_used_at")?.let { value ->
                        readString(value, "IdentityEnrolledFactorResponseDto.last_used_at")
                    },
                webauthnRpId =
                    json.optionalValue("webauthn_rp_id")?.let { value ->
                        readString(value, "IdentityEnrolledFactorResponseDto.webauthn_rp_id")
                    },
                secondFactor =
                    readBoolean(
                        json.requiredValue(
                            "second_factor",
                            "IdentityEnrolledFactorResponseDto.second_factor",
                        ),
                        "IdentityEnrolledFactorResponseDto.second_factor",
                    ),
            )
    }
}

/** The OpenAPI schema `SignupFieldProblemDto`. */
@ConsistentCopyVisibility
public data class SignupFieldProblem
internal constructor(
    /**
     * The refused field: `first_name`, `last_name`, or the key of a field of the Environment's own.
     */
    public val key: String,
    /**
     * What is wrong: `required` (left out or empty), `not_asked` (a field the person is not asked),
     * `not_editable` (a field the person may not change), `not_text`, `not_a_number`,
     * `not_a_boolean`, `not_a_choice`, `too_long` (with `max_length`), `too_low` (with `min`),
     * `too_high` (with `max`), `not_one_line` or `pattern`.
     */
    public val code: Code,
    /** The longest answer the field takes, in characters. Present with `too_long` only. */
    public val maxLength: Int?,
    /** The lowest number the field takes. Present with `too_low` only. */
    public val min: Double?,
    /** The highest number the field takes. Present with `too_high` only. */
    public val max: Double?,
    /** Canopy's own English sentence for the problem, for a log rather than a person. */
    public val message: String,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Code(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `required`. */
            public val REQUIRED: Code = Code("required")
            /** `not_asked`. */
            public val NOT_ASKED: Code = Code("not_asked")
            /** `not_editable`. */
            public val NOT_EDITABLE: Code = Code("not_editable")
            /** `not_text`. */
            public val NOT_TEXT: Code = Code("not_text")
            /** `not_a_number`. */
            public val NOT_A_NUMBER: Code = Code("not_a_number")
            /** `not_a_boolean`. */
            public val NOT_A_BOOLEAN: Code = Code("not_a_boolean")
            /** `not_a_choice`. */
            public val NOT_A_CHOICE: Code = Code("not_a_choice")
            /** `too_long`. */
            public val TOO_LONG: Code = Code("too_long")
            /** `too_low`. */
            public val TOO_LOW: Code = Code("too_low")
            /** `too_high`. */
            public val TOO_HIGH: Code = Code("too_high")
            /** `not_one_line`. */
            public val NOT_ONE_LINE: Code = Code("not_one_line")
            /** `pattern`. */
            public val PATTERN: Code = Code("pattern")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("key", key)

        json.put("code", code.rawValue)

        if (maxLength != null) {
            json.put("max_length", maxLength)
        }

        if (min != null) {
            json.put("min", min)
        }

        if (max != null) {
            json.put("max", max)
        }

        json.put("message", message)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SignupFieldProblem =
            SignupFieldProblem(
                key =
                    readString(
                        json.requiredValue("key", "SignupFieldProblemDto.key"),
                        "SignupFieldProblemDto.key",
                    ),
                code =
                    Code(
                        readString(
                            json.requiredValue("code", "SignupFieldProblemDto.code"),
                            "SignupFieldProblemDto.code",
                        )
                    ),
                maxLength =
                    json.optionalValue("max_length")?.let { value ->
                        readInt(value, "SignupFieldProblemDto.max_length")
                    },
                min =
                    json.optionalValue("min")?.let { value ->
                        readDouble(value, "SignupFieldProblemDto.min")
                    },
                max =
                    json.optionalValue("max")?.let { value ->
                        readDouble(value, "SignupFieldProblemDto.max")
                    },
                message =
                    readString(
                        json.requiredValue("message", "SignupFieldProblemDto.message"),
                        "SignupFieldProblemDto.message",
                    ),
            )
    }
}

/** The OpenAPI schema `SignupFieldChoiceResponseDto`. */
@ConsistentCopyVisibility
public data class SignupFieldChoice
internal constructor(
    /** What is stored as a person's answer. */
    public val value: String,
    /** What the person reads. */
    public val label: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("value", value)

        json.put("label", label)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SignupFieldChoice =
            SignupFieldChoice(
                value =
                    readString(
                        json.requiredValue("value", "SignupFieldChoiceResponseDto.value"),
                        "SignupFieldChoiceResponseDto.value",
                    ),
                label =
                    readString(
                        json.requiredValue("label", "SignupFieldChoiceResponseDto.label"),
                        "SignupFieldChoiceResponseDto.label",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeStatusesDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeStatuses
internal constructor(
    /** Errors and refusals. */
    public val red: DirectAuthThemeStatus,
    /** Success. */
    public val green: DirectAuthThemeStatus,
    /** Warnings. */
    public val amber: DirectAuthThemeStatus,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("red", red.toJson())

        json.put("green", green.toJson())

        json.put("amber", amber.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeStatuses =
            DirectAuthThemeStatuses(
                red =
                    DirectAuthThemeStatus.fromJson(
                        readObject(
                            json.requiredValue("red", "IdentityAuthThemeStatusesDto.red"),
                            "IdentityAuthThemeStatusesDto.red",
                        )
                    ),
                green =
                    DirectAuthThemeStatus.fromJson(
                        readObject(
                            json.requiredValue("green", "IdentityAuthThemeStatusesDto.green"),
                            "IdentityAuthThemeStatusesDto.green",
                        )
                    ),
                amber =
                    DirectAuthThemeStatus.fromJson(
                        readObject(
                            json.requiredValue("amber", "IdentityAuthThemeStatusesDto.amber"),
                            "IdentityAuthThemeStatusesDto.amber",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeShadowLayerDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeShadowLayer
internal constructor(
    /** Horizontal offset, in px. */
    public val x: Double,
    /** Vertical offset, in px. */
    public val y: Double,
    /** Blur, in px, as CSS draws it: about twice the radius SwiftUI and Compose take. */
    public val blur: Double,
    /** Spread, in px: how far the shadow grows (or, negative, shrinks) before it blurs. */
    public val spread: Double,
    /** Six-digit hex. */
    public val color: String,
    /** From 0 to 1. */
    public val opacity: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("x", x)

        json.put("y", y)

        json.put("blur", blur)

        json.put("spread", spread)

        json.put("color", color)

        json.put("opacity", opacity)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeShadowLayer =
            DirectAuthThemeShadowLayer(
                x =
                    readDouble(
                        json.requiredValue("x", "IdentityAuthThemeShadowLayerDto.x"),
                        "IdentityAuthThemeShadowLayerDto.x",
                    ),
                y =
                    readDouble(
                        json.requiredValue("y", "IdentityAuthThemeShadowLayerDto.y"),
                        "IdentityAuthThemeShadowLayerDto.y",
                    ),
                blur =
                    readDouble(
                        json.requiredValue("blur", "IdentityAuthThemeShadowLayerDto.blur"),
                        "IdentityAuthThemeShadowLayerDto.blur",
                    ),
                spread =
                    readDouble(
                        json.requiredValue("spread", "IdentityAuthThemeShadowLayerDto.spread"),
                        "IdentityAuthThemeShadowLayerDto.spread",
                    ),
                color =
                    readString(
                        json.requiredValue("color", "IdentityAuthThemeShadowLayerDto.color"),
                        "IdentityAuthThemeShadowLayerDto.color",
                    ),
                opacity =
                    readDouble(
                        json.requiredValue("opacity", "IdentityAuthThemeShadowLayerDto.opacity"),
                        "IdentityAuthThemeShadowLayerDto.opacity",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeFontDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeFont
internal constructor(
    /** The family's name, as people know it. */
    public val family: String,
    /** Which system font stands in where the app has no such family. */
    public val kind: Kind,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Kind(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `sans-serif`. */
            public val SANS_SERIF: Kind = Kind("sans-serif")
            /** `serif`. */
            public val SERIF: Kind = Kind("serif")
            /** `monospace`. */
            public val MONOSPACE: Kind = Kind("monospace")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("family", family)

        json.put("kind", kind.rawValue)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeFont =
            DirectAuthThemeFont(
                family =
                    readString(
                        json.requiredValue("family", "IdentityAuthThemeFontDto.family"),
                        "IdentityAuthThemeFontDto.family",
                    ),
                kind =
                    Kind(
                        readString(
                            json.requiredValue("kind", "IdentityAuthThemeFontDto.kind"),
                            "IdentityAuthThemeFontDto.kind",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeLogoDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeLogo
internal constructor(
    /**
     * `full`: a logo carrying the product name, drawn alone, at most
     * `metrics.brand.logo_max_height` tall and `logo_max_width` wide. `icon`: a square mark drawn
     * at `metrics.brand.icon_size` with the `icon` radius, the name beside it.
     */
    public val kind: Kind,
    /** The light look's logo, an https address. */
    public val url: String,
    /** The dark look's logo: its own where the Environment set one, the light look's otherwise. */
    public val darkUrl: String,
    /** Its accessibility label: the product name, or empty where the name is drawn beside it. */
    public val alt: String,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    public value class Kind(
        /** The value as the API sends it. */
        public val rawValue: String
    ) {
        /** The values the document names. */
        public companion object {
            /** `full`. */
            public val FULL: Kind = Kind("full")
            /** `icon`. */
            public val ICON: Kind = Kind("icon")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("kind", kind.rawValue)

        json.put("url", url)

        json.put("dark_url", darkUrl)

        json.put("alt", alt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeLogo =
            DirectAuthThemeLogo(
                kind =
                    Kind(
                        readString(
                            json.requiredValue("kind", "IdentityAuthThemeLogoDto.kind"),
                            "IdentityAuthThemeLogoDto.kind",
                        )
                    ),
                url =
                    readString(
                        json.requiredValue("url", "IdentityAuthThemeLogoDto.url"),
                        "IdentityAuthThemeLogoDto.url",
                    ),
                darkUrl =
                    readString(
                        json.requiredValue("dark_url", "IdentityAuthThemeLogoDto.dark_url"),
                        "IdentityAuthThemeLogoDto.dark_url",
                    ),
                alt =
                    readString(
                        json.requiredValue("alt", "IdentityAuthThemeLogoDto.alt"),
                        "IdentityAuthThemeLogoDto.alt",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeTextMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeTextMetrics
internal constructor(
    /** Body text size. */
    public val fontSize: Double,
    /** Body line height, as a multiple of the size. */
    public val lineHeight: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("font_size", fontSize)

        json.put("line_height", lineHeight)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeTextMetrics =
            DirectAuthThemeTextMetrics(
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeTextMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeTextMetricsDto.font_size",
                    ),
                lineHeight =
                    readDouble(
                        json.requiredValue(
                            "line_height",
                            "IdentityAuthThemeTextMetricsDto.line_height",
                        ),
                        "IdentityAuthThemeTextMetricsDto.line_height",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeCardMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeCardMetrics
internal constructor(
    /** Space inside the card above its content. */
    public val paddingTop: Double,
    /** Space inside the card at each side. */
    public val paddingInline: Double,
    /** Space inside the card below its content. */
    public val paddingBottom: Double,
    /** The widest the column, and so the card, is drawn. */
    public val maxWidth: Double,
    /** The widest a list screen's wider card is drawn. */
    public val wideMaxWidth: Double,
    /** Space between the card and what stands above and under it in its column. */
    public val columnGap: Double,
    /** Space above and below the column. */
    public val pagePaddingBlock: Double,
    /** Space at each side of the column. */
    public val pagePaddingInline: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("padding_top", paddingTop)

        json.put("padding_inline", paddingInline)

        json.put("padding_bottom", paddingBottom)

        json.put("max_width", maxWidth)

        json.put("wide_max_width", wideMaxWidth)

        json.put("column_gap", columnGap)

        json.put("page_padding_block", pagePaddingBlock)

        json.put("page_padding_inline", pagePaddingInline)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeCardMetrics =
            DirectAuthThemeCardMetrics(
                paddingTop =
                    readDouble(
                        json.requiredValue(
                            "padding_top",
                            "IdentityAuthThemeCardMetricsDto.padding_top",
                        ),
                        "IdentityAuthThemeCardMetricsDto.padding_top",
                    ),
                paddingInline =
                    readDouble(
                        json.requiredValue(
                            "padding_inline",
                            "IdentityAuthThemeCardMetricsDto.padding_inline",
                        ),
                        "IdentityAuthThemeCardMetricsDto.padding_inline",
                    ),
                paddingBottom =
                    readDouble(
                        json.requiredValue(
                            "padding_bottom",
                            "IdentityAuthThemeCardMetricsDto.padding_bottom",
                        ),
                        "IdentityAuthThemeCardMetricsDto.padding_bottom",
                    ),
                maxWidth =
                    readDouble(
                        json.requiredValue(
                            "max_width",
                            "IdentityAuthThemeCardMetricsDto.max_width",
                        ),
                        "IdentityAuthThemeCardMetricsDto.max_width",
                    ),
                wideMaxWidth =
                    readDouble(
                        json.requiredValue(
                            "wide_max_width",
                            "IdentityAuthThemeCardMetricsDto.wide_max_width",
                        ),
                        "IdentityAuthThemeCardMetricsDto.wide_max_width",
                    ),
                columnGap =
                    readDouble(
                        json.requiredValue(
                            "column_gap",
                            "IdentityAuthThemeCardMetricsDto.column_gap",
                        ),
                        "IdentityAuthThemeCardMetricsDto.column_gap",
                    ),
                pagePaddingBlock =
                    readDouble(
                        json.requiredValue(
                            "page_padding_block",
                            "IdentityAuthThemeCardMetricsDto.page_padding_block",
                        ),
                        "IdentityAuthThemeCardMetricsDto.page_padding_block",
                    ),
                pagePaddingInline =
                    readDouble(
                        json.requiredValue(
                            "page_padding_inline",
                            "IdentityAuthThemeCardMetricsDto.page_padding_inline",
                        ),
                        "IdentityAuthThemeCardMetricsDto.page_padding_inline",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeBrandMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeBrandMetrics
internal constructor(
    /** Space under the mark. */
    public val marginBottom: Double,
    /** The tallest a full logo is drawn. */
    public val logoMaxHeight: Double,
    /** The widest a full logo is drawn. */
    public val logoMaxWidth: Double,
    /** The width and height of an icon logo. */
    public val iconSize: Double,
    /** Space between an icon logo and the name beside it. */
    public val iconGap: Double,
    /** The product name's size, set in the heading font. */
    public val wordmarkFontSize: Double,
    /** The product name's weight. */
    public val wordmarkFontWeight: Int,
    /** The product name's letter spacing, in em. */
    public val wordmarkLetterSpacing: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("margin_bottom", marginBottom)

        json.put("logo_max_height", logoMaxHeight)

        json.put("logo_max_width", logoMaxWidth)

        json.put("icon_size", iconSize)

        json.put("icon_gap", iconGap)

        json.put("wordmark_font_size", wordmarkFontSize)

        json.put("wordmark_font_weight", wordmarkFontWeight)

        json.put("wordmark_letter_spacing", wordmarkLetterSpacing)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeBrandMetrics =
            DirectAuthThemeBrandMetrics(
                marginBottom =
                    readDouble(
                        json.requiredValue(
                            "margin_bottom",
                            "IdentityAuthThemeBrandMetricsDto.margin_bottom",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.margin_bottom",
                    ),
                logoMaxHeight =
                    readDouble(
                        json.requiredValue(
                            "logo_max_height",
                            "IdentityAuthThemeBrandMetricsDto.logo_max_height",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.logo_max_height",
                    ),
                logoMaxWidth =
                    readDouble(
                        json.requiredValue(
                            "logo_max_width",
                            "IdentityAuthThemeBrandMetricsDto.logo_max_width",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.logo_max_width",
                    ),
                iconSize =
                    readDouble(
                        json.requiredValue(
                            "icon_size",
                            "IdentityAuthThemeBrandMetricsDto.icon_size",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.icon_size",
                    ),
                iconGap =
                    readDouble(
                        json.requiredValue("icon_gap", "IdentityAuthThemeBrandMetricsDto.icon_gap"),
                        "IdentityAuthThemeBrandMetricsDto.icon_gap",
                    ),
                wordmarkFontSize =
                    readDouble(
                        json.requiredValue(
                            "wordmark_font_size",
                            "IdentityAuthThemeBrandMetricsDto.wordmark_font_size",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.wordmark_font_size",
                    ),
                wordmarkFontWeight =
                    readInt(
                        json.requiredValue(
                            "wordmark_font_weight",
                            "IdentityAuthThemeBrandMetricsDto.wordmark_font_weight",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.wordmark_font_weight",
                    ),
                wordmarkLetterSpacing =
                    readDouble(
                        json.requiredValue(
                            "wordmark_letter_spacing",
                            "IdentityAuthThemeBrandMetricsDto.wordmark_letter_spacing",
                        ),
                        "IdentityAuthThemeBrandMetricsDto.wordmark_letter_spacing",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeHeadingMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeHeadingMetrics
internal constructor(
    /** Heading size, set in the heading font. */
    public val fontSize: Double,
    /** Heading weight. */
    public val fontWeight: Int,
    /** Heading line height, as a multiple of the size. */
    public val lineHeight: Double,
    /** Heading letter spacing, in em. */
    public val letterSpacing: Double,
    /** Space between the heading and the muted line under it. */
    public val subtitleGap: Double,
    /** The width and height of the icon tile above an outcome's heading. */
    public val markSize: Double,
    /** The icon's size in that tile. */
    public val markIconSize: Double,
    /** Space under that tile. */
    public val markGap: Double,
    /** The size of the pill above a heading, such as an invitation's. */
    public val contextFontSize: Double,
    /** Space under that pill. */
    public val contextGap: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("font_size", fontSize)

        json.put("font_weight", fontWeight)

        json.put("line_height", lineHeight)

        json.put("letter_spacing", letterSpacing)

        json.put("subtitle_gap", subtitleGap)

        json.put("mark_size", markSize)

        json.put("mark_icon_size", markIconSize)

        json.put("mark_gap", markGap)

        json.put("context_font_size", contextFontSize)

        json.put("context_gap", contextGap)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeHeadingMetrics =
            DirectAuthThemeHeadingMetrics(
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeHeadingMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.font_size",
                    ),
                fontWeight =
                    readInt(
                        json.requiredValue(
                            "font_weight",
                            "IdentityAuthThemeHeadingMetricsDto.font_weight",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.font_weight",
                    ),
                lineHeight =
                    readDouble(
                        json.requiredValue(
                            "line_height",
                            "IdentityAuthThemeHeadingMetricsDto.line_height",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.line_height",
                    ),
                letterSpacing =
                    readDouble(
                        json.requiredValue(
                            "letter_spacing",
                            "IdentityAuthThemeHeadingMetricsDto.letter_spacing",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.letter_spacing",
                    ),
                subtitleGap =
                    readDouble(
                        json.requiredValue(
                            "subtitle_gap",
                            "IdentityAuthThemeHeadingMetricsDto.subtitle_gap",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.subtitle_gap",
                    ),
                markSize =
                    readDouble(
                        json.requiredValue(
                            "mark_size",
                            "IdentityAuthThemeHeadingMetricsDto.mark_size",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.mark_size",
                    ),
                markIconSize =
                    readDouble(
                        json.requiredValue(
                            "mark_icon_size",
                            "IdentityAuthThemeHeadingMetricsDto.mark_icon_size",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.mark_icon_size",
                    ),
                markGap =
                    readDouble(
                        json.requiredValue(
                            "mark_gap",
                            "IdentityAuthThemeHeadingMetricsDto.mark_gap",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.mark_gap",
                    ),
                contextFontSize =
                    readDouble(
                        json.requiredValue(
                            "context_font_size",
                            "IdentityAuthThemeHeadingMetricsDto.context_font_size",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.context_font_size",
                    ),
                contextGap =
                    readDouble(
                        json.requiredValue(
                            "context_gap",
                            "IdentityAuthThemeHeadingMetricsDto.context_gap",
                        ),
                        "IdentityAuthThemeHeadingMetricsDto.context_gap",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeSpacingMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeSpacingMetrics
internal constructor(
    /** Space between the heading and the screen's form. */
    public val bodyGap: Double,
    /** Space between one field, button or block of the form and the next. */
    public val fieldGap: Double,
    /** Space between the heading and a message above the form. */
    public val alertGap: Double,
    /** Space between that message and the form. */
    public val alertBodyGap: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("body_gap", bodyGap)

        json.put("field_gap", fieldGap)

        json.put("alert_gap", alertGap)

        json.put("alert_body_gap", alertBodyGap)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeSpacingMetrics =
            DirectAuthThemeSpacingMetrics(
                bodyGap =
                    readDouble(
                        json.requiredValue(
                            "body_gap",
                            "IdentityAuthThemeSpacingMetricsDto.body_gap",
                        ),
                        "IdentityAuthThemeSpacingMetricsDto.body_gap",
                    ),
                fieldGap =
                    readDouble(
                        json.requiredValue(
                            "field_gap",
                            "IdentityAuthThemeSpacingMetricsDto.field_gap",
                        ),
                        "IdentityAuthThemeSpacingMetricsDto.field_gap",
                    ),
                alertGap =
                    readDouble(
                        json.requiredValue(
                            "alert_gap",
                            "IdentityAuthThemeSpacingMetricsDto.alert_gap",
                        ),
                        "IdentityAuthThemeSpacingMetricsDto.alert_gap",
                    ),
                alertBodyGap =
                    readDouble(
                        json.requiredValue(
                            "alert_body_gap",
                            "IdentityAuthThemeSpacingMetricsDto.alert_body_gap",
                        ),
                        "IdentityAuthThemeSpacingMetricsDto.alert_body_gap",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeFieldsMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeFieldsMetrics
internal constructor(
    /** Label size. */
    public val labelFontSize: Double,
    /** Label weight. */
    public val labelFontWeight: Int,
    /** Space between the label and the box. */
    public val labelGap: Double,
    /** The box's height. */
    public val height: Double,
    /** The box's border width. */
    public val borderWidth: Double,
    /** Space above and below the text in the box. */
    public val paddingBlock: Double,
    /** Space at each side of the text in the box. */
    public val paddingInline: Double,
    /** The typed text's size. */
    public val fontSize: Double,
    /**
     * Letter spacing of a code typed into a code field, in em, set in the system monospace font.
     */
    public val codeLetterSpacing: Double,
    /** The ring drawn in the focus color around a focused box, outside its border. */
    public val focusRingWidth: Double,
    /** The halo drawn in the stronger tint around that ring. */
    public val focusHaloWidth: Double,
    /** A hint's size, in the muted text color. */
    public val hintFontSize: Double,
    /** Space above a hint. */
    public val hintGap: Double,
    /** A field's refusal size, in the error color. */
    public val errorFontSize: Double,
    /** A field's refusal weight. */
    public val errorFontWeight: Int,
    /** Space above a field's refusal. */
    public val errorGap: Double,
    /** The icon beside a field's refusal. */
    public val errorIconSize: Double,
    /** Space between two fields drawn side by side, such as first and last name. */
    public val pairGap: Double,
    /** How many columns fields drawn side by side take. */
    public val pairColumns: Int,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("label_font_size", labelFontSize)

        json.put("label_font_weight", labelFontWeight)

        json.put("label_gap", labelGap)

        json.put("height", height)

        json.put("border_width", borderWidth)

        json.put("padding_block", paddingBlock)

        json.put("padding_inline", paddingInline)

        json.put("font_size", fontSize)

        json.put("code_letter_spacing", codeLetterSpacing)

        json.put("focus_ring_width", focusRingWidth)

        json.put("focus_halo_width", focusHaloWidth)

        json.put("hint_font_size", hintFontSize)

        json.put("hint_gap", hintGap)

        json.put("error_font_size", errorFontSize)

        json.put("error_font_weight", errorFontWeight)

        json.put("error_gap", errorGap)

        json.put("error_icon_size", errorIconSize)

        json.put("pair_gap", pairGap)

        json.put("pair_columns", pairColumns)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeFieldsMetrics =
            DirectAuthThemeFieldsMetrics(
                labelFontSize =
                    readDouble(
                        json.requiredValue(
                            "label_font_size",
                            "IdentityAuthThemeFieldsMetricsDto.label_font_size",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.label_font_size",
                    ),
                labelFontWeight =
                    readInt(
                        json.requiredValue(
                            "label_font_weight",
                            "IdentityAuthThemeFieldsMetricsDto.label_font_weight",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.label_font_weight",
                    ),
                labelGap =
                    readDouble(
                        json.requiredValue(
                            "label_gap",
                            "IdentityAuthThemeFieldsMetricsDto.label_gap",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.label_gap",
                    ),
                height =
                    readDouble(
                        json.requiredValue("height", "IdentityAuthThemeFieldsMetricsDto.height"),
                        "IdentityAuthThemeFieldsMetricsDto.height",
                    ),
                borderWidth =
                    readDouble(
                        json.requiredValue(
                            "border_width",
                            "IdentityAuthThemeFieldsMetricsDto.border_width",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.border_width",
                    ),
                paddingBlock =
                    readDouble(
                        json.requiredValue(
                            "padding_block",
                            "IdentityAuthThemeFieldsMetricsDto.padding_block",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.padding_block",
                    ),
                paddingInline =
                    readDouble(
                        json.requiredValue(
                            "padding_inline",
                            "IdentityAuthThemeFieldsMetricsDto.padding_inline",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.padding_inline",
                    ),
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeFieldsMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.font_size",
                    ),
                codeLetterSpacing =
                    readDouble(
                        json.requiredValue(
                            "code_letter_spacing",
                            "IdentityAuthThemeFieldsMetricsDto.code_letter_spacing",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.code_letter_spacing",
                    ),
                focusRingWidth =
                    readDouble(
                        json.requiredValue(
                            "focus_ring_width",
                            "IdentityAuthThemeFieldsMetricsDto.focus_ring_width",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.focus_ring_width",
                    ),
                focusHaloWidth =
                    readDouble(
                        json.requiredValue(
                            "focus_halo_width",
                            "IdentityAuthThemeFieldsMetricsDto.focus_halo_width",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.focus_halo_width",
                    ),
                hintFontSize =
                    readDouble(
                        json.requiredValue(
                            "hint_font_size",
                            "IdentityAuthThemeFieldsMetricsDto.hint_font_size",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.hint_font_size",
                    ),
                hintGap =
                    readDouble(
                        json.requiredValue(
                            "hint_gap",
                            "IdentityAuthThemeFieldsMetricsDto.hint_gap",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.hint_gap",
                    ),
                errorFontSize =
                    readDouble(
                        json.requiredValue(
                            "error_font_size",
                            "IdentityAuthThemeFieldsMetricsDto.error_font_size",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.error_font_size",
                    ),
                errorFontWeight =
                    readInt(
                        json.requiredValue(
                            "error_font_weight",
                            "IdentityAuthThemeFieldsMetricsDto.error_font_weight",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.error_font_weight",
                    ),
                errorGap =
                    readDouble(
                        json.requiredValue(
                            "error_gap",
                            "IdentityAuthThemeFieldsMetricsDto.error_gap",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.error_gap",
                    ),
                errorIconSize =
                    readDouble(
                        json.requiredValue(
                            "error_icon_size",
                            "IdentityAuthThemeFieldsMetricsDto.error_icon_size",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.error_icon_size",
                    ),
                pairGap =
                    readDouble(
                        json.requiredValue(
                            "pair_gap",
                            "IdentityAuthThemeFieldsMetricsDto.pair_gap",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.pair_gap",
                    ),
                pairColumns =
                    readInt(
                        json.requiredValue(
                            "pair_columns",
                            "IdentityAuthThemeFieldsMetricsDto.pair_columns",
                        ),
                        "IdentityAuthThemeFieldsMetricsDto.pair_columns",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeButtonsMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeButtonsMetrics
internal constructor(
    /** A button's height. */
    public val height: Double,
    /** Space above and below a button's label. */
    public val paddingBlock: Double,
    /** Space at each side of a button's label. */
    public val paddingInline: Double,
    /** A button's label size. */
    public val fontSize: Double,
    /** A button's label weight. */
    public val fontWeight: Int,
    /** Space between a button's icon and its label. */
    public val gap: Double,
    /** A button's icon. */
    public val iconSize: Double,
    /**
     * A button's border width: the secondary button's border is drawn in the field border color.
     */
    public val borderWidth: Double,
    /** A small button's height. */
    public val smallHeight: Double,
    /** Space above and below a small button's label. */
    public val smallPaddingBlock: Double,
    /** Space at each side of a small button's label. */
    public val smallPaddingInline: Double,
    /** A small button's label size. */
    public val smallFontSize: Double,
    /** Space between one social sign-in button and the next. */
    public val socialGap: Double,
    /** A social sign-in button's mark. */
    public val socialIconSize: Double,
    /** Space between that mark and the label. */
    public val socialIconGap: Double,
    /** Space between buttons drawn side by side. */
    public val actionsGap: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("height", height)

        json.put("padding_block", paddingBlock)

        json.put("padding_inline", paddingInline)

        json.put("font_size", fontSize)

        json.put("font_weight", fontWeight)

        json.put("gap", gap)

        json.put("icon_size", iconSize)

        json.put("border_width", borderWidth)

        json.put("small_height", smallHeight)

        json.put("small_padding_block", smallPaddingBlock)

        json.put("small_padding_inline", smallPaddingInline)

        json.put("small_font_size", smallFontSize)

        json.put("social_gap", socialGap)

        json.put("social_icon_size", socialIconSize)

        json.put("social_icon_gap", socialIconGap)

        json.put("actions_gap", actionsGap)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeButtonsMetrics =
            DirectAuthThemeButtonsMetrics(
                height =
                    readDouble(
                        json.requiredValue("height", "IdentityAuthThemeButtonsMetricsDto.height"),
                        "IdentityAuthThemeButtonsMetricsDto.height",
                    ),
                paddingBlock =
                    readDouble(
                        json.requiredValue(
                            "padding_block",
                            "IdentityAuthThemeButtonsMetricsDto.padding_block",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.padding_block",
                    ),
                paddingInline =
                    readDouble(
                        json.requiredValue(
                            "padding_inline",
                            "IdentityAuthThemeButtonsMetricsDto.padding_inline",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.padding_inline",
                    ),
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeButtonsMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.font_size",
                    ),
                fontWeight =
                    readInt(
                        json.requiredValue(
                            "font_weight",
                            "IdentityAuthThemeButtonsMetricsDto.font_weight",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.font_weight",
                    ),
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeButtonsMetricsDto.gap"),
                        "IdentityAuthThemeButtonsMetricsDto.gap",
                    ),
                iconSize =
                    readDouble(
                        json.requiredValue(
                            "icon_size",
                            "IdentityAuthThemeButtonsMetricsDto.icon_size",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.icon_size",
                    ),
                borderWidth =
                    readDouble(
                        json.requiredValue(
                            "border_width",
                            "IdentityAuthThemeButtonsMetricsDto.border_width",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.border_width",
                    ),
                smallHeight =
                    readDouble(
                        json.requiredValue(
                            "small_height",
                            "IdentityAuthThemeButtonsMetricsDto.small_height",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.small_height",
                    ),
                smallPaddingBlock =
                    readDouble(
                        json.requiredValue(
                            "small_padding_block",
                            "IdentityAuthThemeButtonsMetricsDto.small_padding_block",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.small_padding_block",
                    ),
                smallPaddingInline =
                    readDouble(
                        json.requiredValue(
                            "small_padding_inline",
                            "IdentityAuthThemeButtonsMetricsDto.small_padding_inline",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.small_padding_inline",
                    ),
                smallFontSize =
                    readDouble(
                        json.requiredValue(
                            "small_font_size",
                            "IdentityAuthThemeButtonsMetricsDto.small_font_size",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.small_font_size",
                    ),
                socialGap =
                    readDouble(
                        json.requiredValue(
                            "social_gap",
                            "IdentityAuthThemeButtonsMetricsDto.social_gap",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.social_gap",
                    ),
                socialIconSize =
                    readDouble(
                        json.requiredValue(
                            "social_icon_size",
                            "IdentityAuthThemeButtonsMetricsDto.social_icon_size",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.social_icon_size",
                    ),
                socialIconGap =
                    readDouble(
                        json.requiredValue(
                            "social_icon_gap",
                            "IdentityAuthThemeButtonsMetricsDto.social_icon_gap",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.social_icon_gap",
                    ),
                actionsGap =
                    readDouble(
                        json.requiredValue(
                            "actions_gap",
                            "IdentityAuthThemeButtonsMetricsDto.actions_gap",
                        ),
                        "IdentityAuthThemeButtonsMetricsDto.actions_gap",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeLinksMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeLinksMetrics
internal constructor(
    /** The size of a screen's links under its form. */
    public val fontSize: Double,
    /** A link's weight. */
    public val fontWeight: Int,
    /** Space between one of those links and the next. */
    public val gap: Double,
    /** How far under the text a link's underline is drawn. */
    public val underlineOffset: Double,
    /** A link's underline thickness. */
    public val underlineThickness: Double,
    /** The size of the word in a divider such as "or". */
    public val dividerFontSize: Double,
    /** Space between that word and the lines at each side. */
    public val dividerGap: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("font_size", fontSize)

        json.put("font_weight", fontWeight)

        json.put("gap", gap)

        json.put("underline_offset", underlineOffset)

        json.put("underline_thickness", underlineThickness)

        json.put("divider_font_size", dividerFontSize)

        json.put("divider_gap", dividerGap)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeLinksMetrics =
            DirectAuthThemeLinksMetrics(
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeLinksMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeLinksMetricsDto.font_size",
                    ),
                fontWeight =
                    readInt(
                        json.requiredValue(
                            "font_weight",
                            "IdentityAuthThemeLinksMetricsDto.font_weight",
                        ),
                        "IdentityAuthThemeLinksMetricsDto.font_weight",
                    ),
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeLinksMetricsDto.gap"),
                        "IdentityAuthThemeLinksMetricsDto.gap",
                    ),
                underlineOffset =
                    readDouble(
                        json.requiredValue(
                            "underline_offset",
                            "IdentityAuthThemeLinksMetricsDto.underline_offset",
                        ),
                        "IdentityAuthThemeLinksMetricsDto.underline_offset",
                    ),
                underlineThickness =
                    readDouble(
                        json.requiredValue(
                            "underline_thickness",
                            "IdentityAuthThemeLinksMetricsDto.underline_thickness",
                        ),
                        "IdentityAuthThemeLinksMetricsDto.underline_thickness",
                    ),
                dividerFontSize =
                    readDouble(
                        json.requiredValue(
                            "divider_font_size",
                            "IdentityAuthThemeLinksMetricsDto.divider_font_size",
                        ),
                        "IdentityAuthThemeLinksMetricsDto.divider_font_size",
                    ),
                dividerGap =
                    readDouble(
                        json.requiredValue(
                            "divider_gap",
                            "IdentityAuthThemeLinksMetricsDto.divider_gap",
                        ),
                        "IdentityAuthThemeLinksMetricsDto.divider_gap",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeAlertsMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeAlertsMetrics
internal constructor(
    /** Space above and below the message's text. */
    public val paddingBlock: Double,
    /** Space at each side of the message's text. */
    public val paddingInline: Double,
    /** The message's size. */
    public val fontSize: Double,
    /** The message's line height, as a multiple of the size. */
    public val lineHeight: Double,
    /** Space between the message's icon and its text. */
    public val gap: Double,
    /** The message's icon. */
    public val iconSize: Double,
    /** A titled message's title weight. */
    public val titleFontWeight: Int,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("padding_block", paddingBlock)

        json.put("padding_inline", paddingInline)

        json.put("font_size", fontSize)

        json.put("line_height", lineHeight)

        json.put("gap", gap)

        json.put("icon_size", iconSize)

        json.put("title_font_weight", titleFontWeight)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeAlertsMetrics =
            DirectAuthThemeAlertsMetrics(
                paddingBlock =
                    readDouble(
                        json.requiredValue(
                            "padding_block",
                            "IdentityAuthThemeAlertsMetricsDto.padding_block",
                        ),
                        "IdentityAuthThemeAlertsMetricsDto.padding_block",
                    ),
                paddingInline =
                    readDouble(
                        json.requiredValue(
                            "padding_inline",
                            "IdentityAuthThemeAlertsMetricsDto.padding_inline",
                        ),
                        "IdentityAuthThemeAlertsMetricsDto.padding_inline",
                    ),
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeAlertsMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeAlertsMetricsDto.font_size",
                    ),
                lineHeight =
                    readDouble(
                        json.requiredValue(
                            "line_height",
                            "IdentityAuthThemeAlertsMetricsDto.line_height",
                        ),
                        "IdentityAuthThemeAlertsMetricsDto.line_height",
                    ),
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeAlertsMetricsDto.gap"),
                        "IdentityAuthThemeAlertsMetricsDto.gap",
                    ),
                iconSize =
                    readDouble(
                        json.requiredValue(
                            "icon_size",
                            "IdentityAuthThemeAlertsMetricsDto.icon_size",
                        ),
                        "IdentityAuthThemeAlertsMetricsDto.icon_size",
                    ),
                titleFontWeight =
                    readInt(
                        json.requiredValue(
                            "title_font_weight",
                            "IdentityAuthThemeAlertsMetricsDto.title_font_weight",
                        ),
                        "IdentityAuthThemeAlertsMetricsDto.title_font_weight",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeCheckboxMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeCheckboxMetrics
internal constructor(
    /** The box's width and height, in the link color when checked. */
    public val size: Double,
    /** Space between the box and its label. */
    public val gap: Double,
    /** The label's size. */
    public val fontSize: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("size", size)

        json.put("gap", gap)

        json.put("font_size", fontSize)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeCheckboxMetrics =
            DirectAuthThemeCheckboxMetrics(
                size =
                    readDouble(
                        json.requiredValue("size", "IdentityAuthThemeCheckboxMetricsDto.size"),
                        "IdentityAuthThemeCheckboxMetricsDto.size",
                    ),
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeCheckboxMetricsDto.gap"),
                        "IdentityAuthThemeCheckboxMetricsDto.gap",
                    ),
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeCheckboxMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeCheckboxMetricsDto.font_size",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeMethodRowsMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeMethodRowsMetrics
internal constructor(
    /** Space between one row and the next. */
    public val gap: Double,
    /** A row's least height. */
    public val minHeight: Double,
    /** Space above and below a row's content. */
    public val paddingBlock: Double,
    /** Space at each side of a row's content. */
    public val paddingInline: Double,
    /** Space between a row's icon tile and its text. */
    public val contentGap: Double,
    /** The icon tile's width and height. */
    public val iconSize: Double,
    /** The icon's size in that tile. */
    public val iconGlyphSize: Double,
    /** A row's title size. */
    public val titleFontSize: Double,
    /** A row's title weight. */
    public val titleFontWeight: Int,
    /** A row's detail size, in the muted text color. */
    public val detailFontSize: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("gap", gap)

        json.put("min_height", minHeight)

        json.put("padding_block", paddingBlock)

        json.put("padding_inline", paddingInline)

        json.put("content_gap", contentGap)

        json.put("icon_size", iconSize)

        json.put("icon_glyph_size", iconGlyphSize)

        json.put("title_font_size", titleFontSize)

        json.put("title_font_weight", titleFontWeight)

        json.put("detail_font_size", detailFontSize)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeMethodRowsMetrics =
            DirectAuthThemeMethodRowsMetrics(
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeMethodRowsMetricsDto.gap"),
                        "IdentityAuthThemeMethodRowsMetricsDto.gap",
                    ),
                minHeight =
                    readDouble(
                        json.requiredValue(
                            "min_height",
                            "IdentityAuthThemeMethodRowsMetricsDto.min_height",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.min_height",
                    ),
                paddingBlock =
                    readDouble(
                        json.requiredValue(
                            "padding_block",
                            "IdentityAuthThemeMethodRowsMetricsDto.padding_block",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.padding_block",
                    ),
                paddingInline =
                    readDouble(
                        json.requiredValue(
                            "padding_inline",
                            "IdentityAuthThemeMethodRowsMetricsDto.padding_inline",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.padding_inline",
                    ),
                contentGap =
                    readDouble(
                        json.requiredValue(
                            "content_gap",
                            "IdentityAuthThemeMethodRowsMetricsDto.content_gap",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.content_gap",
                    ),
                iconSize =
                    readDouble(
                        json.requiredValue(
                            "icon_size",
                            "IdentityAuthThemeMethodRowsMetricsDto.icon_size",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.icon_size",
                    ),
                iconGlyphSize =
                    readDouble(
                        json.requiredValue(
                            "icon_glyph_size",
                            "IdentityAuthThemeMethodRowsMetricsDto.icon_glyph_size",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.icon_glyph_size",
                    ),
                titleFontSize =
                    readDouble(
                        json.requiredValue(
                            "title_font_size",
                            "IdentityAuthThemeMethodRowsMetricsDto.title_font_size",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.title_font_size",
                    ),
                titleFontWeight =
                    readInt(
                        json.requiredValue(
                            "title_font_weight",
                            "IdentityAuthThemeMethodRowsMetricsDto.title_font_weight",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.title_font_weight",
                    ),
                detailFontSize =
                    readDouble(
                        json.requiredValue(
                            "detail_font_size",
                            "IdentityAuthThemeMethodRowsMetricsDto.detail_font_size",
                        ),
                        "IdentityAuthThemeMethodRowsMetricsDto.detail_font_size",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeCodesMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeCodesMetrics
internal constructor(
    /** How many columns the recovery codes are listed in. */
    public val columns: Int,
    /** A recovery code's size, set in the system monospace font. */
    public val fontSize: Double,
    /** Space between rows of codes. */
    public val rowGap: Double,
    /** Space between columns of codes. */
    public val columnGap: Double,
    /** Space above and below the codes in their panel. */
    public val paddingBlock: Double,
    /** Space at each side of the codes in their panel. */
    public val paddingInline: Double,
    /** The setup key's size, set in the system monospace font. */
    public val keyFontSize: Double,
    /** The setup key's letter spacing, in em. */
    public val keyLetterSpacing: Double,
    /** Space above and below the setup key in its box. */
    public val keyPaddingBlock: Double,
    /** Space at each side of the setup key in its box. */
    public val keyPaddingInline: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("columns", columns)

        json.put("font_size", fontSize)

        json.put("row_gap", rowGap)

        json.put("column_gap", columnGap)

        json.put("padding_block", paddingBlock)

        json.put("padding_inline", paddingInline)

        json.put("key_font_size", keyFontSize)

        json.put("key_letter_spacing", keyLetterSpacing)

        json.put("key_padding_block", keyPaddingBlock)

        json.put("key_padding_inline", keyPaddingInline)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeCodesMetrics =
            DirectAuthThemeCodesMetrics(
                columns =
                    readInt(
                        json.requiredValue("columns", "IdentityAuthThemeCodesMetricsDto.columns"),
                        "IdentityAuthThemeCodesMetricsDto.columns",
                    ),
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeCodesMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.font_size",
                    ),
                rowGap =
                    readDouble(
                        json.requiredValue("row_gap", "IdentityAuthThemeCodesMetricsDto.row_gap"),
                        "IdentityAuthThemeCodesMetricsDto.row_gap",
                    ),
                columnGap =
                    readDouble(
                        json.requiredValue(
                            "column_gap",
                            "IdentityAuthThemeCodesMetricsDto.column_gap",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.column_gap",
                    ),
                paddingBlock =
                    readDouble(
                        json.requiredValue(
                            "padding_block",
                            "IdentityAuthThemeCodesMetricsDto.padding_block",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.padding_block",
                    ),
                paddingInline =
                    readDouble(
                        json.requiredValue(
                            "padding_inline",
                            "IdentityAuthThemeCodesMetricsDto.padding_inline",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.padding_inline",
                    ),
                keyFontSize =
                    readDouble(
                        json.requiredValue(
                            "key_font_size",
                            "IdentityAuthThemeCodesMetricsDto.key_font_size",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.key_font_size",
                    ),
                keyLetterSpacing =
                    readDouble(
                        json.requiredValue(
                            "key_letter_spacing",
                            "IdentityAuthThemeCodesMetricsDto.key_letter_spacing",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.key_letter_spacing",
                    ),
                keyPaddingBlock =
                    readDouble(
                        json.requiredValue(
                            "key_padding_block",
                            "IdentityAuthThemeCodesMetricsDto.key_padding_block",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.key_padding_block",
                    ),
                keyPaddingInline =
                    readDouble(
                        json.requiredValue(
                            "key_padding_inline",
                            "IdentityAuthThemeCodesMetricsDto.key_padding_inline",
                        ),
                        "IdentityAuthThemeCodesMetricsDto.key_padding_inline",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeQrMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeQrMetrics
internal constructor(
    /** The ground the code is drawn on, on any card, as six-digit hex: a scanner needs it light. */
    public val background: String,
    /**
     * The code's width and height, drawn on a white ground on any card, with a border in the line
     * color.
     */
    public val size: Double,
    /** Space between the code and what follows it. */
    public val gap: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("background", background)

        json.put("size", size)

        json.put("gap", gap)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeQrMetrics =
            DirectAuthThemeQrMetrics(
                background =
                    readString(
                        json.requiredValue(
                            "background",
                            "IdentityAuthThemeQrMetricsDto.background",
                        ),
                        "IdentityAuthThemeQrMetricsDto.background",
                    ),
                size =
                    readDouble(
                        json.requiredValue("size", "IdentityAuthThemeQrMetricsDto.size"),
                        "IdentityAuthThemeQrMetricsDto.size",
                    ),
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeQrMetricsDto.gap"),
                        "IdentityAuthThemeQrMetricsDto.gap",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeTabsMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeTabsMetrics
internal constructor(
    /** Space between the heading and the tabs. */
    public val marginTop: Double,
    /** Space inside the tab bar, around its tabs; the bar is filled with the panel color. */
    public val padding: Double,
    /** Space between one tab and the next. */
    public val gap: Double,
    /** A tab's height. */
    public val minHeight: Double,
    /** A tab's label size. */
    public val fontSize: Double,
    /** A tab's label weight. */
    public val fontWeight: Int,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("margin_top", marginTop)

        json.put("padding", padding)

        json.put("gap", gap)

        json.put("min_height", minHeight)

        json.put("font_size", fontSize)

        json.put("font_weight", fontWeight)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeTabsMetrics =
            DirectAuthThemeTabsMetrics(
                marginTop =
                    readDouble(
                        json.requiredValue(
                            "margin_top",
                            "IdentityAuthThemeTabsMetricsDto.margin_top",
                        ),
                        "IdentityAuthThemeTabsMetricsDto.margin_top",
                    ),
                padding =
                    readDouble(
                        json.requiredValue("padding", "IdentityAuthThemeTabsMetricsDto.padding"),
                        "IdentityAuthThemeTabsMetricsDto.padding",
                    ),
                gap =
                    readDouble(
                        json.requiredValue("gap", "IdentityAuthThemeTabsMetricsDto.gap"),
                        "IdentityAuthThemeTabsMetricsDto.gap",
                    ),
                minHeight =
                    readDouble(
                        json.requiredValue(
                            "min_height",
                            "IdentityAuthThemeTabsMetricsDto.min_height",
                        ),
                        "IdentityAuthThemeTabsMetricsDto.min_height",
                    ),
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeTabsMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeTabsMetricsDto.font_size",
                    ),
                fontWeight =
                    readInt(
                        json.requiredValue(
                            "font_weight",
                            "IdentityAuthThemeTabsMetricsDto.font_weight",
                        ),
                        "IdentityAuthThemeTabsMetricsDto.font_weight",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeFooterMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeFooterMetrics
internal constructor(
    /** The links' size, in the footer color. */
    public val fontSize: Double,
    /** Space between rows of links. */
    public val rowGap: Double,
    /** Space between one link and the next. */
    public val columnGap: Double,
    /** The attribution mark's size. */
    public val attributionSize: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("font_size", fontSize)

        json.put("row_gap", rowGap)

        json.put("column_gap", columnGap)

        json.put("attribution_size", attributionSize)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeFooterMetrics =
            DirectAuthThemeFooterMetrics(
                fontSize =
                    readDouble(
                        json.requiredValue(
                            "font_size",
                            "IdentityAuthThemeFooterMetricsDto.font_size",
                        ),
                        "IdentityAuthThemeFooterMetricsDto.font_size",
                    ),
                rowGap =
                    readDouble(
                        json.requiredValue("row_gap", "IdentityAuthThemeFooterMetricsDto.row_gap"),
                        "IdentityAuthThemeFooterMetricsDto.row_gap",
                    ),
                columnGap =
                    readDouble(
                        json.requiredValue(
                            "column_gap",
                            "IdentityAuthThemeFooterMetricsDto.column_gap",
                        ),
                        "IdentityAuthThemeFooterMetricsDto.column_gap",
                    ),
                attributionSize =
                    readDouble(
                        json.requiredValue(
                            "attribution_size",
                            "IdentityAuthThemeFooterMetricsDto.attribution_size",
                        ),
                        "IdentityAuthThemeFooterMetricsDto.attribution_size",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityAuthThemeCompactMetricsDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeCompactMetrics
internal constructor(
    /**
     * The narrowest screen, in px, the card is drawn at its full size on. Below it, the values here
     * replace the ones they name.
     */
    public val breakpoint: Int,
    /** The card's shadow: no layers. */
    public val cardShadow: List<DirectAuthThemeShadowLayer>,
    /** Space under the column. */
    public val pagePaddingBottom: Double,
    /** Space between the card and what stands above and under it. */
    public val columnGap: Double,
    /** The card's corner radius. */
    public val cardRadius: Double,
    /** The card's border on its top and sides. */
    public val cardBorderWidth: Double,
    /** The card's border on its bottom edge, in the line color. */
    public val cardBorderBottomWidth: Double,
    /** Space inside the card above its content. */
    public val cardPaddingTop: Double,
    /** Space inside the card at each side. */
    public val cardPaddingInline: Double,
    /** Space inside the card below its content. */
    public val cardPaddingBottom: Double,
    /** Heading size. */
    public val headingFontSize: Double,
    /** How many columns fields drawn side by side take: one, so they stack. */
    public val fieldPairColumns: Int,
    /** How many columns the recovery codes are listed in. */
    public val codesColumns: Int,
    /** A recovery code's size. */
    public val codesFontSize: Double,
    /** A recovery code's letter spacing, in em. */
    public val codesLetterSpacing: Double,
    /** Space around the codes in their panel. */
    public val codesPadding: Double,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("breakpoint", breakpoint)

        json.put(
            "card_shadow",
            JSONArray().also { array0 ->
                cardShadow.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("page_padding_bottom", pagePaddingBottom)

        json.put("column_gap", columnGap)

        json.put("card_radius", cardRadius)

        json.put("card_border_width", cardBorderWidth)

        json.put("card_border_bottom_width", cardBorderBottomWidth)

        json.put("card_padding_top", cardPaddingTop)

        json.put("card_padding_inline", cardPaddingInline)

        json.put("card_padding_bottom", cardPaddingBottom)

        json.put("heading_font_size", headingFontSize)

        json.put("field_pair_columns", fieldPairColumns)

        json.put("codes_columns", codesColumns)

        json.put("codes_font_size", codesFontSize)

        json.put("codes_letter_spacing", codesLetterSpacing)

        json.put("codes_padding", codesPadding)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeCompactMetrics =
            DirectAuthThemeCompactMetrics(
                breakpoint =
                    readInt(
                        json.requiredValue(
                            "breakpoint",
                            "IdentityAuthThemeCompactMetricsDto.breakpoint",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.breakpoint",
                    ),
                cardShadow =
                    readArray(
                            json.requiredValue(
                                "card_shadow",
                                "IdentityAuthThemeCompactMetricsDto.card_shadow",
                            ),
                            "IdentityAuthThemeCompactMetricsDto.card_shadow",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                DirectAuthThemeShadowLayer.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityAuthThemeCompactMetricsDto.card_shadow[]",
                                    )
                                )
                            }
                        },
                pagePaddingBottom =
                    readDouble(
                        json.requiredValue(
                            "page_padding_bottom",
                            "IdentityAuthThemeCompactMetricsDto.page_padding_bottom",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.page_padding_bottom",
                    ),
                columnGap =
                    readDouble(
                        json.requiredValue(
                            "column_gap",
                            "IdentityAuthThemeCompactMetricsDto.column_gap",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.column_gap",
                    ),
                cardRadius =
                    readDouble(
                        json.requiredValue(
                            "card_radius",
                            "IdentityAuthThemeCompactMetricsDto.card_radius",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.card_radius",
                    ),
                cardBorderWidth =
                    readDouble(
                        json.requiredValue(
                            "card_border_width",
                            "IdentityAuthThemeCompactMetricsDto.card_border_width",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.card_border_width",
                    ),
                cardBorderBottomWidth =
                    readDouble(
                        json.requiredValue(
                            "card_border_bottom_width",
                            "IdentityAuthThemeCompactMetricsDto.card_border_bottom_width",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.card_border_bottom_width",
                    ),
                cardPaddingTop =
                    readDouble(
                        json.requiredValue(
                            "card_padding_top",
                            "IdentityAuthThemeCompactMetricsDto.card_padding_top",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.card_padding_top",
                    ),
                cardPaddingInline =
                    readDouble(
                        json.requiredValue(
                            "card_padding_inline",
                            "IdentityAuthThemeCompactMetricsDto.card_padding_inline",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.card_padding_inline",
                    ),
                cardPaddingBottom =
                    readDouble(
                        json.requiredValue(
                            "card_padding_bottom",
                            "IdentityAuthThemeCompactMetricsDto.card_padding_bottom",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.card_padding_bottom",
                    ),
                headingFontSize =
                    readDouble(
                        json.requiredValue(
                            "heading_font_size",
                            "IdentityAuthThemeCompactMetricsDto.heading_font_size",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.heading_font_size",
                    ),
                fieldPairColumns =
                    readInt(
                        json.requiredValue(
                            "field_pair_columns",
                            "IdentityAuthThemeCompactMetricsDto.field_pair_columns",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.field_pair_columns",
                    ),
                codesColumns =
                    readInt(
                        json.requiredValue(
                            "codes_columns",
                            "IdentityAuthThemeCompactMetricsDto.codes_columns",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.codes_columns",
                    ),
                codesFontSize =
                    readDouble(
                        json.requiredValue(
                            "codes_font_size",
                            "IdentityAuthThemeCompactMetricsDto.codes_font_size",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.codes_font_size",
                    ),
                codesLetterSpacing =
                    readDouble(
                        json.requiredValue(
                            "codes_letter_spacing",
                            "IdentityAuthThemeCompactMetricsDto.codes_letter_spacing",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.codes_letter_spacing",
                    ),
                codesPadding =
                    readDouble(
                        json.requiredValue(
                            "codes_padding",
                            "IdentityAuthThemeCompactMetricsDto.codes_padding",
                        ),
                        "IdentityAuthThemeCompactMetricsDto.codes_padding",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityMfaEnrollmentTotpDto`. */
@ConsistentCopyVisibility
public data class MfaEnrollmentTotp
internal constructor(
    /** otpauth:// URI for the authenticator app (render as a QR code). */
    public val otpauthUri: String,
    /** Base32 secret for manual authenticator entry. */
    public val manualEntryKey: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("otpauth_uri", otpauthUri)

        json.put("manual_entry_key", manualEntryKey)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaEnrollmentTotp =
            MfaEnrollmentTotp(
                otpauthUri =
                    readString(
                        json.requiredValue(
                            "otpauth_uri",
                            "IdentityMfaEnrollmentTotpDto.otpauth_uri",
                        ),
                        "IdentityMfaEnrollmentTotpDto.otpauth_uri",
                    ),
                manualEntryKey =
                    readString(
                        json.requiredValue(
                            "manual_entry_key",
                            "IdentityMfaEnrollmentTotpDto.manual_entry_key",
                        ),
                        "IdentityMfaEnrollmentTotpDto.manual_entry_key",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaEnrollmentTotp(otpauthUri=<redacted>, manualEntryKey=<redacted>)"
}

/** The OpenAPI schema `IdentityAuthThemeStatusDto`. */
@ConsistentCopyVisibility
public data class DirectAuthThemeStatus
internal constructor(
    /** Its icons and text drawn on the card. */
    public val accent: String,
    /** The fill of a message in it. */
    public val tint: String,
    /** The border of that message. */
    public val line: String,
    /** The text of that message. */
    public val ink: String,
) {
    /** This value as the JSON object the API reads and writes. */
    internal fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("accent", accent)

        json.put("tint", tint)

        json.put("line", line)

        json.put("ink", ink)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    internal companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): DirectAuthThemeStatus =
            DirectAuthThemeStatus(
                accent =
                    readString(
                        json.requiredValue("accent", "IdentityAuthThemeStatusDto.accent"),
                        "IdentityAuthThemeStatusDto.accent",
                    ),
                tint =
                    readString(
                        json.requiredValue("tint", "IdentityAuthThemeStatusDto.tint"),
                        "IdentityAuthThemeStatusDto.tint",
                    ),
                line =
                    readString(
                        json.requiredValue("line", "IdentityAuthThemeStatusDto.line"),
                        "IdentityAuthThemeStatusDto.line",
                    ),
                ink =
                    readString(
                        json.requiredValue("ink", "IdentityAuthThemeStatusDto.ink"),
                        "IdentityAuthThemeStatusDto.ink",
                    ),
            )
    }
}

private fun JSONObject.requiredValue(key: String, location: String): Any {
    if (isNull(key)) {
        throw JSONException("$location is missing")
    }

    return get(key)
}

private fun JSONObject.optionalValue(key: String): Any? {
    if (isNull(key)) {
        return null
    }

    return get(key)
}

private fun readString(value: Any, location: String): String {
    if (value !is String) {
        throw JSONException("$location is not a string")
    }

    return value
}

private fun readDouble(value: Any, location: String): Double {
    if (value !is Number) {
        throw JSONException("$location is not a number")
    }

    return value.toDouble()
}

private fun readInt(value: Any, location: String): Int {
    if (value !is Number) {
        throw JSONException("$location is not a number")
    }

    val number = value.toDouble()

    if (number % 1.0 != 0.0 || number < Int.MIN_VALUE || number > Int.MAX_VALUE) {
        throw JSONException("$location is not an integer")
    }

    return value.toInt()
}

private fun readBoolean(value: Any, location: String): Boolean {
    if (value !is Boolean) {
        throw JSONException("$location is not a boolean")
    }

    return value
}

private fun readSignupAnswer(value: Any, location: String): SignupAnswer =
    when (value) {
        is Boolean -> SignupAnswer.Flag(value)
        is Number -> SignupAnswer.Number(value.toDouble())
        is String -> SignupAnswer.Text(value)
        else -> throw JSONException("$location is not a string, number or boolean")
    }

private fun writeSignupAnswer(answer: SignupAnswer): Any =
    when (answer) {
        is SignupAnswer.Flag -> answer.value
        is SignupAnswer.Number -> answer.value
        is SignupAnswer.Text -> answer.value
    }

private fun readObject(value: Any, location: String): JSONObject {
    if (value !is JSONObject) {
        throw JSONException("$location is not an object")
    }

    return value
}

private fun readArray(value: Any, location: String): JSONArray {
    if (value !is JSONArray) {
        throw JSONException("$location is not an array")
    }

    return value
}
