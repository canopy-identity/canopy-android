// GENERATED FILE: do not edit.
//
// Produced by `./gradlew :tools:generate` from Canopy's published OpenAPI document, for the
// schemas listed in tools/sources.json and every schema they refer to. Edit the API, not this
// file: `./gradlew :tools:generate --args=--check` fails when it is stale, so a hand edit is
// reverted by the next run.
//
// Source: https://canopy-io.com/openapi/portal.json

package com.canopyio.generated

import com.canopyio.DirectIdentity
import com.canopyio.MfaEnrollmentTotp
import com.canopyio.SignupAnswer
import com.canopyio.SignupField
import com.canopyio.SignupFieldProblem
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The OpenAPI schema `IdentityPermissionEvaluateDto`. */
internal data class IdentityPermissionEvaluate(
    /** Between 1 and 100 checks, each about the caller. More is refused with a 400. */
    val checks: List<IdentityPermissionCheck>
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put(
            "checks",
            JSONArray().also { array0 ->
                checks.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityPermissionEvaluate =
            IdentityPermissionEvaluate(
                checks =
                    readArray(
                            json.requiredValue("checks", "IdentityPermissionEvaluateDto.checks"),
                            "IdentityPermissionEvaluateDto.checks",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                IdentityPermissionCheck.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityPermissionEvaluateDto.checks[]",
                                    )
                                )
                            }
                        }
            )
    }
}

/** The OpenAPI schema `IdentityPermissionCheckDto`. */
internal data class IdentityPermissionCheck(
    /** The permission key, for example `deals.read`. */
    val permission: String,
    /**
     * `node` asks whether the caller holds the permission at `node_id`, walking its ancestors.
     * `app_wide` asks whether the caller holds it anywhere in the Environment, for UI gating only.
     * `node` requires `node_id`; `app_wide` forbids it. To check inside the caller's organization,
     * send `node` with the token's `org_id` as `node_id`.
     */
    val scope: Scope,
    /** Required when `scope` is `node`; must be omitted when `scope` is `app_wide`. */
    val nodeId: String?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Scope(val rawValue: String) {
        companion object {
            val NODE: Scope = Scope("node")
            val APP_WIDE: Scope = Scope("app_wide")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("permission", permission)

        json.put("scope", scope.rawValue)

        if (nodeId != null) {
            json.put("node_id", nodeId)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityPermissionCheck =
            IdentityPermissionCheck(
                permission =
                    readString(
                        json.requiredValue("permission", "IdentityPermissionCheckDto.permission"),
                        "IdentityPermissionCheckDto.permission",
                    ),
                scope =
                    Scope(
                        readString(
                            json.requiredValue("scope", "IdentityPermissionCheckDto.scope"),
                            "IdentityPermissionCheckDto.scope",
                        )
                    ),
                nodeId =
                    json.optionalValue("node_id")?.let { value ->
                        readString(value, "IdentityPermissionCheckDto.node_id")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityPermissionDecisionDto`. */
internal data class IdentityPermissionDecision(
    /**
     * Whether the caller holds the permission where the check asked. Decides what a front end
     * shows; the application's API still authorizes each request.
     */
    val allowed: Boolean,
    /**
     * Why the check was refused: `NO_ROLE_ASSIGNMENT`, `PERMISSION_NOT_GRANTED`,
     * `NODE_SCOPE_VIOLATION` (the node is not in this Environment), `ROLE_EXPIRED`,
     * `ORGANIZATION_MEMBERSHIP_INACTIVE`, `DENIED` (a deny at the node or above it refuses the
     * permission) or `STAFF_ENTRY_REFUSED` (the node is inside an organization that refuses staff,
     * and only a role at the Environment root would have allowed it). Null on an allow.
     */
    val denialReason: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("allowed", allowed)

        if (denialReason != null) {
            json.put("denial_reason", denialReason)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityPermissionDecision =
            IdentityPermissionDecision(
                allowed =
                    readBoolean(
                        json.requiredValue("allowed", "IdentityPermissionDecisionDto.allowed"),
                        "IdentityPermissionDecisionDto.allowed",
                    ),
                denialReason =
                    json.optionalValue("denial_reason")?.let { value ->
                        readString(value, "IdentityPermissionDecisionDto.denial_reason")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityOrganizationResponseDto`. */
internal data class IdentityOrganizationResponse(
    val id: String,
    val name: String,
    val slug: String,
    /**
     * The roles the identity holds at the organization node, in effect now, by name. Empty for a
     * member who holds none there.
     */
    val roles: List<IdentityOrganizationRole>,
    /**
     * Whether a role held here carries `canopy:organization.manage`: the identity administers this
     * organization and its admin portal opens on it.
     */
    val administers: Boolean,
    /**
     * Whether the identity administers anything in this organization: `canopy:organization.manage`
     * or `canopy:roles.manage` at its node, or `canopy:access.manage` or `canopy:structure.manage`
     * at any node inside it. The admin portal admits on this; `administers` says whether it is the
     * whole organization.
     */
    val portalAccess: Boolean,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("name", name)

        json.put("slug", slug)

        json.put(
            "roles",
            JSONArray().also { array0 ->
                roles.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("administers", administers)

        json.put("portal_access", portalAccess)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityOrganizationResponse =
            IdentityOrganizationResponse(
                id =
                    readString(
                        json.requiredValue("id", "IdentityOrganizationResponseDto.id"),
                        "IdentityOrganizationResponseDto.id",
                    ),
                name =
                    readString(
                        json.requiredValue("name", "IdentityOrganizationResponseDto.name"),
                        "IdentityOrganizationResponseDto.name",
                    ),
                slug =
                    readString(
                        json.requiredValue("slug", "IdentityOrganizationResponseDto.slug"),
                        "IdentityOrganizationResponseDto.slug",
                    ),
                roles =
                    readArray(
                            json.requiredValue("roles", "IdentityOrganizationResponseDto.roles"),
                            "IdentityOrganizationResponseDto.roles",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                IdentityOrganizationRole.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityOrganizationResponseDto.roles[]",
                                    )
                                )
                            }
                        },
                administers =
                    readBoolean(
                        json.requiredValue(
                            "administers",
                            "IdentityOrganizationResponseDto.administers",
                        ),
                        "IdentityOrganizationResponseDto.administers",
                    ),
                portalAccess =
                    readBoolean(
                        json.requiredValue(
                            "portal_access",
                            "IdentityOrganizationResponseDto.portal_access",
                        ),
                        "IdentityOrganizationResponseDto.portal_access",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityOrganizationRoleDto`. */
internal data class IdentityOrganizationRole(
    val id: String,
    val name: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("name", name)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityOrganizationRole =
            IdentityOrganizationRole(
                id =
                    readString(
                        json.requiredValue("id", "IdentityOrganizationRoleDto.id"),
                        "IdentityOrganizationRoleDto.id",
                    ),
                name =
                    readString(
                        json.requiredValue("name", "IdentityOrganizationRoleDto.name"),
                        "IdentityOrganizationRoleDto.name",
                    ),
            )
    }
}

/** The OpenAPI schema `ErrorResponseDto`. */
internal data class ErrorResponse(val error: ApiErrorBody) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("error", error.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): ErrorResponse =
            ErrorResponse(
                error =
                    ApiErrorBody.fromJson(
                        readObject(
                            json.requiredValue("error", "ErrorResponseDto.error"),
                            "ErrorResponseDto.error",
                        )
                    )
            )
    }
}

/** The OpenAPI schema `ApiErrorBodyDto`. */
internal data class ApiErrorBody(
    /** HTTP status code. */
    val statusCode: Int,
    /**
     * Stable, machine-readable error code. Present on every error; branch on this rather than on
     * `message`.
     */
    val code: String,
    /** Human-readable English fallback message. */
    val message: String,
    /** ISO-8601 timestamp of when the error was produced. */
    val timestamp: String,
    /** Request path that produced the error. */
    val path: String,
    /** Request HTTP method. */
    val method: String,
    /**
     * The request's correlation id, the same value as the `X-Correlation-Id` response header. Quote
     * it to support: it finds this exact request in Canopy's logs and error reports.
     */
    val correlationId: String?,
    /**
     * Field-level validation messages, present only on 400 responses from request-body validation.
     */
    val details: List<String>?,
    /**
     * Structured detail about the refusal, present only on the errors that carry it; its fields
     * depend on `code`. For example, a version mismatch (`version_mismatch`, `409`) carries
     * `current`, the record as the server holds it now, and `attempted_version`, the version the
     * request sent; a plan limit (`plan_limit_exceeded`, `409`) carries `dimension`,
     * `current_plan`, `limit`, `used`, `required_plan` and `upgrade_url`; and an identity
     * invitation whose access window has ended (`invite.window_ended`, `400`) carries
     * `effective_to`. Absent on every error that carries no detail.
     */
    val data: JSONObject?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("statusCode", statusCode)

        json.put("code", code)

        json.put("message", message)

        json.put("timestamp", timestamp)

        json.put("path", path)

        json.put("method", method)

        if (correlationId != null) {
            json.put("correlation_id", correlationId)
        }

        if (details != null) {
            json.put(
                "details",
                JSONArray().also { array0 -> details.forEach { element0 -> array0.put(element0) } },
            )
        }

        if (data != null) {
            json.put("data", data)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): ApiErrorBody =
            ApiErrorBody(
                statusCode =
                    readInt(
                        json.requiredValue("statusCode", "ApiErrorBodyDto.statusCode"),
                        "ApiErrorBodyDto.statusCode",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "ApiErrorBodyDto.code"),
                        "ApiErrorBodyDto.code",
                    ),
                message =
                    readString(
                        json.requiredValue("message", "ApiErrorBodyDto.message"),
                        "ApiErrorBodyDto.message",
                    ),
                timestamp =
                    readString(
                        json.requiredValue("timestamp", "ApiErrorBodyDto.timestamp"),
                        "ApiErrorBodyDto.timestamp",
                    ),
                path =
                    readString(
                        json.requiredValue("path", "ApiErrorBodyDto.path"),
                        "ApiErrorBodyDto.path",
                    ),
                method =
                    readString(
                        json.requiredValue("method", "ApiErrorBodyDto.method"),
                        "ApiErrorBodyDto.method",
                    ),
                correlationId =
                    json.optionalValue("correlation_id")?.let { value ->
                        readString(value, "ApiErrorBodyDto.correlation_id")
                    },
                details =
                    json.optionalValue("details")?.let { value ->
                        readArray(value, "ApiErrorBodyDto.details").let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(array0.get(index0), "ApiErrorBodyDto.details[]")
                            }
                        }
                    },
                data =
                    json.optionalValue("data")?.let { value ->
                        readObject(value, "ApiErrorBodyDto.data")
                    },
            )
    }
}

/** The OpenAPI schema `CaptchaChallengeResponseDto`. */
internal data class CaptchaChallengeResponse(
    val parameters: CaptchaChallengeParameters,
    /** Canopy's signature over `parameters` */
    val signature: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("parameters", parameters.toJson())

        json.put("signature", signature)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): CaptchaChallengeResponse =
            CaptchaChallengeResponse(
                parameters =
                    CaptchaChallengeParameters.fromJson(
                        readObject(
                            json.requiredValue(
                                "parameters",
                                "CaptchaChallengeResponseDto.parameters",
                            ),
                            "CaptchaChallengeResponseDto.parameters",
                        )
                    ),
                signature =
                    readString(
                        json.requiredValue("signature", "CaptchaChallengeResponseDto.signature"),
                        "CaptchaChallengeResponseDto.signature",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityLoginDto`. */
internal data class IdentityLogin(
    /**
     * Non-secret publishable key (`pk_…`) the developer embedded in their app. It names the
     * Environment this login targets.
     */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /** Identity password */
    val password: String,
    /**
     * The solved CAPTCHA from `<canopy-captcha>` (its `token`). Required only when the Environment
     * has login CAPTCHA enabled (`login_require_captcha`).
     */
    val captchaToken: String?,
    /**
     * The organization (id) the session should start in, for a tenanted sign-in where the app
     * already knows which organization the person is entering. It is entered as on Hosted Login: by
     * a member, or by staff (an identity holding a role at the Environment root) while the
     * organization allows staff. Anyone else is refused with `403 organization.not_a_member` once
     * the credentials are proven, and so is an id that names no organization of this Environment;
     * staff an organization refuses get `403 organization.staff_entry_refused`. The organization's
     * policy (its sign-in methods, MFA) applies to this login. Without it, the session starts in
     * the identity's only organization or the first one it joined.
     */
    val organization: String?,
    /**
     * The `trusted_device_token` a second-factor challenge answered with `remember_device: true`
     * returned in its body. Presenting it for the device it was issued to skips the second factor
     * until it expires. Read only when the session is delivered in the body: from a trusted backend
     * (BFF) that authenticates with a secret `X-API-Key`, or from an installed app with a `native`
     * publishable key. A browser never sends it: for it the device rides in the httpOnly
     * `ca_identity_mfa_trusted_device` cookie, and a body token is ignored.
     */
    val trustedDeviceToken: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        json.put("password", password)

        if (captchaToken != null) {
            json.put("captcha_token", captchaToken)
        }

        if (organization != null) {
            json.put("organization", organization)
        }

        if (trustedDeviceToken != null) {
            json.put("trusted_device_token", trustedDeviceToken)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLogin =
            IdentityLogin(
                publishableKey =
                    readString(
                        json.requiredValue("publishable_key", "IdentityLoginDto.publishable_key"),
                        "IdentityLoginDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityLoginDto.email"),
                        "IdentityLoginDto.email",
                    ),
                password =
                    readString(
                        json.requiredValue("password", "IdentityLoginDto.password"),
                        "IdentityLoginDto.password",
                    ),
                captchaToken =
                    json.optionalValue("captcha_token")?.let { value ->
                        readString(value, "IdentityLoginDto.captcha_token")
                    },
                organization =
                    json.optionalValue("organization")?.let { value ->
                        readString(value, "IdentityLoginDto.organization")
                    },
                trustedDeviceToken =
                    json.optionalValue("trusted_device_token")?.let { value ->
                        readString(value, "IdentityLoginDto.trusted_device_token")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLogin(publishableKey=$publishableKey, email=$email, password=<redacted>, captchaToken=$captchaToken, organization=$organization, trustedDeviceToken=${if (trustedDeviceToken == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityLoginResponseDto`. */
internal data class IdentityLoginResponse(
    /**
     * True when the env requires MFA and the identity has ≥ 1 enrolled factor. The client must POST
     * one of `/v1/identity/auth/mfa/challenge&#47;*` with the supplied
     * `mfa_challenge.challenge_token` to mint a session.
     */
    val requiresMfaChallenge: Boolean,
    val expiresIn: Int,
    val identity: DirectIdentity,
    val accessToken: String?,
    val tokenType: String?,
    /**
     * Refresh token — present ONLY for trusted backend (BFF) callers that authenticate the request
     * with a secret `X-API-Key` scoped to this environment. Browser callers never receive it here;
     * for them it rides exclusively in the httpOnly `ca_identity_refresh_token` cookie.
     */
    val refreshToken: String?,
    /**
     * Present when the challenge was answered with `remember_device: true`: whether this device is
     * now remembered. False when the Environment does not remember devices
     * (`mfa_trusted_device_days` is 0 in `GET /v1/identity/auth/config`), in which case nothing was
     * stored and the next sign-in is challenged again.
     */
    val deviceRemembered: Boolean?,
    /**
     * The remembered device's token, present only when the session is delivered in the body (a
     * trusted backend (BFF) with a secret `X-API-Key`, or an installed app with a `native`
     * publishable key), in place of the httpOnly `ca_identity_mfa_trusted_device` cookie a browser
     * receives. Keep it beside the refresh token (a backend in its own first-party cookie, an app
     * in its own secure storage) and send it back as `trusted_device_token` on `login`,
     * `login/email-otp/verify`, `login/passkey/verify` and `sso/authenticate` to skip the second
     * factor on that device.
     */
    val trustedDeviceToken: String?,
    /**
     * When the remembered device's token stops being honoured. Present with `trusted_device_token`.
     */
    val trustedDeviceExpiresAt: String?,
    val mfaChallenge: IdentityMfaChallengePrompt?,
    /**
     * True when the env requires MFA, the identity has not yet enrolled a factor, and the per-env
     * grace timer has time on it. Session is fully issued; the client should nudge the user to
     * enroll a factor before `grace_expires_at`.
     */
    val mfaEnrollmentPending: Boolean?,
    /**
     * Wall-clock deadline by which the identity must enroll a factor; after this, login issues no
     * session and answers `requires_mfa_enrollment` with an enrollment token instead.
     */
    val graceExpiresAt: String?,
    /**
     * True when the env requires MFA, the identity has no factor, and grace is unavailable/expired.
     * No session is issued — the client must enroll a first factor via `login/mfa-enroll&#47;*`
     * with `mfa_enrollment.enrollment_token`.
     */
    val requiresMfaEnrollment: Boolean?,
    val mfaEnrollment: IdentityMfaEnrollmentPrompt?,
    /**
     * True when every factor has cleared but the person has not answered a field the Environment's
     * sign-up fields require. No session is issued: send `profile_completion.completion_token` and
     * the answers to `POST /v1/identity/auth/login/profile` to receive it.
     */
    val requiresProfileCompletion: Boolean?,
    /**
     * Present with `requires_profile_completion`: the token that finishes the sign-in and the
     * fields to ask.
     */
    val profileCompletion: IdentityProfileCompletionPrompt?,
    /**
     * One-time recovery codes, returned ONLY when this response completes a FIRST-factor
     * enrollment. Shown once — the client must surface them for the user to save.
     */
    val recoveryCodes: List<String>?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("requires_mfa_challenge", requiresMfaChallenge)

        json.put("expires_in", expiresIn)

        json.put("identity", identity.toJson())

        if (accessToken != null) {
            json.put("access_token", accessToken)
        }

        if (tokenType != null) {
            json.put("token_type", tokenType)
        }

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        if (deviceRemembered != null) {
            json.put("device_remembered", deviceRemembered)
        }

        if (trustedDeviceToken != null) {
            json.put("trusted_device_token", trustedDeviceToken)
        }

        if (trustedDeviceExpiresAt != null) {
            json.put("trusted_device_expires_at", trustedDeviceExpiresAt)
        }

        if (mfaChallenge != null) {
            json.put("mfa_challenge", mfaChallenge.toJson())
        }

        if (mfaEnrollmentPending != null) {
            json.put("mfa_enrollment_pending", mfaEnrollmentPending)
        }

        if (graceExpiresAt != null) {
            json.put("grace_expires_at", graceExpiresAt)
        }

        if (requiresMfaEnrollment != null) {
            json.put("requires_mfa_enrollment", requiresMfaEnrollment)
        }

        if (mfaEnrollment != null) {
            json.put("mfa_enrollment", mfaEnrollment.toJson())
        }

        if (requiresProfileCompletion != null) {
            json.put("requires_profile_completion", requiresProfileCompletion)
        }

        if (profileCompletion != null) {
            json.put("profile_completion", profileCompletion.toJson())
        }

        if (recoveryCodes != null) {
            json.put(
                "recovery_codes",
                JSONArray().also { array0 ->
                    recoveryCodes.forEach { element0 -> array0.put(element0) }
                },
            )
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLoginResponse =
            IdentityLoginResponse(
                requiresMfaChallenge =
                    readBoolean(
                        json.requiredValue(
                            "requires_mfa_challenge",
                            "IdentityLoginResponseDto.requires_mfa_challenge",
                        ),
                        "IdentityLoginResponseDto.requires_mfa_challenge",
                    ),
                expiresIn =
                    readInt(
                        json.requiredValue("expires_in", "IdentityLoginResponseDto.expires_in"),
                        "IdentityLoginResponseDto.expires_in",
                    ),
                identity =
                    DirectIdentity.fromJson(
                        readObject(
                            json.requiredValue("identity", "IdentityLoginResponseDto.identity"),
                            "IdentityLoginResponseDto.identity",
                        )
                    ),
                accessToken =
                    json.optionalValue("access_token")?.let { value ->
                        readString(value, "IdentityLoginResponseDto.access_token")
                    },
                tokenType =
                    json.optionalValue("token_type")?.let { value ->
                        readString(value, "IdentityLoginResponseDto.token_type")
                    },
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "IdentityLoginResponseDto.refresh_token")
                    },
                deviceRemembered =
                    json.optionalValue("device_remembered")?.let { value ->
                        readBoolean(value, "IdentityLoginResponseDto.device_remembered")
                    },
                trustedDeviceToken =
                    json.optionalValue("trusted_device_token")?.let { value ->
                        readString(value, "IdentityLoginResponseDto.trusted_device_token")
                    },
                trustedDeviceExpiresAt =
                    json.optionalValue("trusted_device_expires_at")?.let { value ->
                        readString(value, "IdentityLoginResponseDto.trusted_device_expires_at")
                    },
                mfaChallenge =
                    json.optionalValue("mfa_challenge")?.let { value ->
                        IdentityMfaChallengePrompt.fromJson(
                            readObject(value, "IdentityLoginResponseDto.mfa_challenge")
                        )
                    },
                mfaEnrollmentPending =
                    json.optionalValue("mfa_enrollment_pending")?.let { value ->
                        readBoolean(value, "IdentityLoginResponseDto.mfa_enrollment_pending")
                    },
                graceExpiresAt =
                    json.optionalValue("grace_expires_at")?.let { value ->
                        readString(value, "IdentityLoginResponseDto.grace_expires_at")
                    },
                requiresMfaEnrollment =
                    json.optionalValue("requires_mfa_enrollment")?.let { value ->
                        readBoolean(value, "IdentityLoginResponseDto.requires_mfa_enrollment")
                    },
                mfaEnrollment =
                    json.optionalValue("mfa_enrollment")?.let { value ->
                        IdentityMfaEnrollmentPrompt.fromJson(
                            readObject(value, "IdentityLoginResponseDto.mfa_enrollment")
                        )
                    },
                requiresProfileCompletion =
                    json.optionalValue("requires_profile_completion")?.let { value ->
                        readBoolean(value, "IdentityLoginResponseDto.requires_profile_completion")
                    },
                profileCompletion =
                    json.optionalValue("profile_completion")?.let { value ->
                        IdentityProfileCompletionPrompt.fromJson(
                            readObject(value, "IdentityLoginResponseDto.profile_completion")
                        )
                    },
                recoveryCodes =
                    json.optionalValue("recovery_codes")?.let { value ->
                        readArray(value, "IdentityLoginResponseDto.recovery_codes").let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "IdentityLoginResponseDto.recovery_codes[]",
                                )
                            }
                        }
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLoginResponse(requiresMfaChallenge=$requiresMfaChallenge, expiresIn=$expiresIn, identity=$identity, accessToken=${if (accessToken == null) "null" else "<redacted>"}, tokenType=$tokenType, refreshToken=${if (refreshToken == null) "null" else "<redacted>"}, deviceRemembered=$deviceRemembered, trustedDeviceToken=${if (trustedDeviceToken == null) "null" else "<redacted>"}, trustedDeviceExpiresAt=$trustedDeviceExpiresAt, mfaChallenge=$mfaChallenge, mfaEnrollmentPending=$mfaEnrollmentPending, graceExpiresAt=$graceExpiresAt, requiresMfaEnrollment=$requiresMfaEnrollment, mfaEnrollment=$mfaEnrollment, requiresProfileCompletion=$requiresProfileCompletion, profileCompletion=$profileCompletion, recoveryCodes=${if (recoveryCodes == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityLoginSsoRecoveryDto`. */
internal data class IdentityLoginSsoRecovery(
    /**
     * Non-secret publishable key (`pk_…`) the developer embedded in their app. It names the
     * Environment this login targets.
     */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /** One of the organization's SSO recovery codes. Dashes and case are normalised server-side. */
    val code: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        json.put("code", code)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLoginSsoRecovery =
            IdentityLoginSsoRecovery(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityLoginSsoRecoveryDto.publishable_key",
                        ),
                        "IdentityLoginSsoRecoveryDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityLoginSsoRecoveryDto.email"),
                        "IdentityLoginSsoRecoveryDto.email",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "IdentityLoginSsoRecoveryDto.code"),
                        "IdentityLoginSsoRecoveryDto.code",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityEmailOtpStartDto`. */
internal data class IdentityEmailOtpStart(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /**
     * The solved CAPTCHA from `<canopy-captcha>` (its `token`). Required when the Environment has
     * `login_require_captcha` enabled: requesting a login code is a login attempt and is gated by
     * the same per-env CAPTCHA policy as password login.
     */
    val captchaToken: String?,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        if (captchaToken != null) {
            json.put("captcha_token", captchaToken)
        }

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityEmailOtpStart =
            IdentityEmailOtpStart(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityEmailOtpStartDto.publishable_key",
                        ),
                        "IdentityEmailOtpStartDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityEmailOtpStartDto.email"),
                        "IdentityEmailOtpStartDto.email",
                    ),
                captchaToken =
                    json.optionalValue("captcha_token")?.let { value ->
                        readString(value, "IdentityEmailOtpStartDto.captcha_token")
                    },
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityEmailOtpStartDto.language")
                    },
            )
    }
}

/** The OpenAPI schema `MessageResponseDto`. */
internal data class MessageResponse(val message: String) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("message", message)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MessageResponse =
            MessageResponse(
                message =
                    readString(
                        json.requiredValue("message", "MessageResponseDto.message"),
                        "MessageResponseDto.message",
                    )
            )
    }
}

/** The OpenAPI schema `IdentityEmailOtpVerifyDto`. */
internal data class IdentityEmailOtpVerify(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /** The 6-digit login code from the email */
    val code: String,
    /**
     * The organization (id) the session should start in, for a tenanted sign-in where the app
     * already knows which organization the person is entering. It is entered as on Hosted Login: by
     * a member, or by staff (an identity holding a role at the Environment root) while the
     * organization allows staff. Anyone else is refused with `403 organization.not_a_member` once
     * the credentials are proven, and so is an id that names no organization of this Environment;
     * staff an organization refuses get `403 organization.staff_entry_refused`. The organization's
     * policy (its sign-in methods, MFA) applies to this login. Without it, the session starts in
     * the identity's only organization or the first one it joined.
     */
    val organization: String?,
    /**
     * The `trusted_device_token` a second-factor challenge answered with `remember_device: true`
     * returned in its body. Presenting it for the device it was issued to skips the second factor
     * until it expires. Read only when the session is delivered in the body: from a trusted backend
     * (BFF) that authenticates with a secret `X-API-Key`, or from an installed app with a `native`
     * publishable key. A browser never sends it: for it the device rides in the httpOnly
     * `ca_identity_mfa_trusted_device` cookie, and a body token is ignored.
     */
    val trustedDeviceToken: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        json.put("code", code)

        if (organization != null) {
            json.put("organization", organization)
        }

        if (trustedDeviceToken != null) {
            json.put("trusted_device_token", trustedDeviceToken)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityEmailOtpVerify =
            IdentityEmailOtpVerify(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityEmailOtpVerifyDto.publishable_key",
                        ),
                        "IdentityEmailOtpVerifyDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityEmailOtpVerifyDto.email"),
                        "IdentityEmailOtpVerifyDto.email",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "IdentityEmailOtpVerifyDto.code"),
                        "IdentityEmailOtpVerifyDto.code",
                    ),
                organization =
                    json.optionalValue("organization")?.let { value ->
                        readString(value, "IdentityEmailOtpVerifyDto.organization")
                    },
                trustedDeviceToken =
                    json.optionalValue("trusted_device_token")?.let { value ->
                        readString(value, "IdentityEmailOtpVerifyDto.trusted_device_token")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityEmailOtpVerify(publishableKey=$publishableKey, email=$email, code=$code, organization=$organization, trustedDeviceToken=${if (trustedDeviceToken == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityLoginMfaEnrollTotpVerifyDto`. */
internal data class IdentityLoginMfaEnrollTotpVerify(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String,
    /** The sealed enrollment_token from the login `mfa_enrollment` continuation. */
    val enrollmentToken: String,
    /** The 6-digit code from the authenticator app. */
    val code: String,
    /** User-facing nickname for the factor (default "Authenticator app"). */
    val label: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("enrollment_token", enrollmentToken)

        json.put("code", code)

        if (label != null) {
            json.put("label", label)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLoginMfaEnrollTotpVerify =
            IdentityLoginMfaEnrollTotpVerify(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityLoginMfaEnrollTotpVerifyDto.publishable_key",
                        ),
                        "IdentityLoginMfaEnrollTotpVerifyDto.publishable_key",
                    ),
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "IdentityLoginMfaEnrollTotpVerifyDto.enrollment_token",
                        ),
                        "IdentityLoginMfaEnrollTotpVerifyDto.enrollment_token",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "IdentityLoginMfaEnrollTotpVerifyDto.code"),
                        "IdentityLoginMfaEnrollTotpVerifyDto.code",
                    ),
                label =
                    json.optionalValue("label")?.let { value ->
                        readString(value, "IdentityLoginMfaEnrollTotpVerifyDto.label")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLoginMfaEnrollTotpVerify(publishableKey=$publishableKey, enrollmentToken=<redacted>, code=$code, label=$label)"
}

/** The OpenAPI schema `IdentityLoginProfileDto`. */
internal data class IdentityLoginProfile(
    /** The `profile_completion.completion_token` the sign-in answered with. */
    val completionToken: String,
    /**
     * First name. Taken only where the held sign-in listed `first_name`; sent otherwise, it is
     * refused with `400 auth.signup_fields_invalid`.
     */
    val firstName: String?,
    /**
     * Last name. Taken only where the held sign-in listed `last_name`; sent otherwise, it is
     * refused with `400 auth.signup_fields_invalid`.
     */
    val lastName: String?,
    /**
     * The answers to the fields of your own the held sign-in listed, each under its field's key:
     * text for a short text or long text field, a choice's `value` for a dropdown, a number for a
     * number field, and `true` for a checkbox. An answer to a field it did not list is refused with
     * `400 auth.signup_fields_invalid` (`not_asked`).
     */
    val profile: JSONObject?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("completion_token", completionToken)

        if (firstName != null) {
            json.put("first_name", firstName)
        }

        if (lastName != null) {
            json.put("last_name", lastName)
        }

        if (profile != null) {
            json.put("profile", profile)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLoginProfile =
            IdentityLoginProfile(
                completionToken =
                    readString(
                        json.requiredValue(
                            "completion_token",
                            "IdentityLoginProfileDto.completion_token",
                        ),
                        "IdentityLoginProfileDto.completion_token",
                    ),
                firstName =
                    json.optionalValue("first_name")?.let { value ->
                        readString(value, "IdentityLoginProfileDto.first_name")
                    },
                lastName =
                    json.optionalValue("last_name")?.let { value ->
                        readString(value, "IdentityLoginProfileDto.last_name")
                    },
                profile =
                    json.optionalValue("profile")?.let { value ->
                        readObject(value, "IdentityLoginProfileDto.profile")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLoginProfile(completionToken=<redacted>, firstName=$firstName, lastName=$lastName, profile=$profile)"
}

/** The OpenAPI schema `RefreshTokenDto`. */
internal data class RefreshToken(
    /**
     * Refresh token for backend (BFF) callers that hold the session server-side instead of in the
     * httpOnly cookie. Omit for browser callers — the token is read from the cookie. Requires a
     * matching secret `X-API-Key` to have the rotated token returned in the body.
     */
    val refreshToken: String?
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): RefreshToken =
            RefreshToken(
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "RefreshTokenDto.refresh_token")
                    }
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "RefreshToken(refreshToken=${if (refreshToken == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityRefreshResponseDto`. */
internal data class IdentityRefreshResponse(
    val accessToken: String,
    val tokenType: String,
    val expiresIn: Int,
    /**
     * Rotated refresh token — present ONLY for trusted backend (BFF) callers that authenticate the
     * request with a secret `X-API-Key` scoped to this environment. Browser callers never receive
     * it here; for them it rides exclusively in the httpOnly `ca_identity_refresh_token` cookie.
     */
    val refreshToken: String?,
    val identity: DirectIdentity,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("access_token", accessToken)

        json.put("token_type", tokenType)

        json.put("expires_in", expiresIn)

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        json.put("identity", identity.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityRefreshResponse =
            IdentityRefreshResponse(
                accessToken =
                    readString(
                        json.requiredValue(
                            "access_token",
                            "IdentityRefreshResponseDto.access_token",
                        ),
                        "IdentityRefreshResponseDto.access_token",
                    ),
                tokenType =
                    readString(
                        json.requiredValue("token_type", "IdentityRefreshResponseDto.token_type"),
                        "IdentityRefreshResponseDto.token_type",
                    ),
                expiresIn =
                    readInt(
                        json.requiredValue("expires_in", "IdentityRefreshResponseDto.expires_in"),
                        "IdentityRefreshResponseDto.expires_in",
                    ),
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "IdentityRefreshResponseDto.refresh_token")
                    },
                identity =
                    DirectIdentity.fromJson(
                        readObject(
                            json.requiredValue("identity", "IdentityRefreshResponseDto.identity"),
                            "IdentityRefreshResponseDto.identity",
                        )
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityRefreshResponse(accessToken=<redacted>, tokenType=$tokenType, expiresIn=$expiresIn, refreshToken=${if (refreshToken == null) "null" else "<redacted>"}, identity=$identity)"
}

/** The OpenAPI schema `SwitchOrganizationDto`. */
internal data class SwitchOrganization(
    /** The organization to act in next. Must be one the session's identity belongs to. */
    val orgId: String,
    /**
     * Refresh token, for callers that hold the session themselves instead of in the httpOnly
     * cookie: an installed app with a `native` key, or a backend (BFF). Omit for browser callers:
     * the token is read from the cookie.
     */
    val refreshToken: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("org_id", orgId)

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SwitchOrganization =
            SwitchOrganization(
                orgId =
                    readString(
                        json.requiredValue("org_id", "SwitchOrganizationDto.org_id"),
                        "SwitchOrganizationDto.org_id",
                    ),
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "SwitchOrganizationDto.refresh_token")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "SwitchOrganization(orgId=$orgId, refreshToken=${if (refreshToken == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityOrganizationSwitchResponseDto`. */
internal data class IdentityOrganizationSwitchResponse(
    /**
     * True when the target organization requires MFA and the session has not yet presented a
     * factor. Complete `mfa_challenge` to receive the session in the target organization.
     */
    val requiresMfaChallenge: Boolean,
    val expiresIn: Int,
    val accessToken: String?,
    val tokenType: String?,
    /**
     * Rotated refresh token — present ONLY for trusted backend (BFF) callers that authenticate the
     * request with a secret `X-API-Key` scoped to this environment. Browser callers never receive
     * it here; for them it rides exclusively in the httpOnly `ca_identity_refresh_token` cookie.
     */
    val refreshToken: String?,
    val mfaChallenge: IdentityMfaChallengePrompt?,
    /**
     * True when the target organization requires MFA, the identity has no factor, and its grace
     * window still has time on it. The session is issued in the target organization; nudge the
     * person to enroll before `grace_expires_at`. Once the window has passed, the switch is refused
     * with `organization.mfa_enrollment_required` and the person enrolls from the session they
     * already hold.
     */
    val mfaEnrollmentPending: Boolean?,
    val graceExpiresAt: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("requires_mfa_challenge", requiresMfaChallenge)

        json.put("expires_in", expiresIn)

        if (accessToken != null) {
            json.put("access_token", accessToken)
        }

        if (tokenType != null) {
            json.put("token_type", tokenType)
        }

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        if (mfaChallenge != null) {
            json.put("mfa_challenge", mfaChallenge.toJson())
        }

        if (mfaEnrollmentPending != null) {
            json.put("mfa_enrollment_pending", mfaEnrollmentPending)
        }

        if (graceExpiresAt != null) {
            json.put("grace_expires_at", graceExpiresAt)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityOrganizationSwitchResponse =
            IdentityOrganizationSwitchResponse(
                requiresMfaChallenge =
                    readBoolean(
                        json.requiredValue(
                            "requires_mfa_challenge",
                            "IdentityOrganizationSwitchResponseDto.requires_mfa_challenge",
                        ),
                        "IdentityOrganizationSwitchResponseDto.requires_mfa_challenge",
                    ),
                expiresIn =
                    readInt(
                        json.requiredValue(
                            "expires_in",
                            "IdentityOrganizationSwitchResponseDto.expires_in",
                        ),
                        "IdentityOrganizationSwitchResponseDto.expires_in",
                    ),
                accessToken =
                    json.optionalValue("access_token")?.let { value ->
                        readString(value, "IdentityOrganizationSwitchResponseDto.access_token")
                    },
                tokenType =
                    json.optionalValue("token_type")?.let { value ->
                        readString(value, "IdentityOrganizationSwitchResponseDto.token_type")
                    },
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "IdentityOrganizationSwitchResponseDto.refresh_token")
                    },
                mfaChallenge =
                    json.optionalValue("mfa_challenge")?.let { value ->
                        IdentityMfaChallengePrompt.fromJson(
                            readObject(value, "IdentityOrganizationSwitchResponseDto.mfa_challenge")
                        )
                    },
                mfaEnrollmentPending =
                    json.optionalValue("mfa_enrollment_pending")?.let { value ->
                        readBoolean(
                            value,
                            "IdentityOrganizationSwitchResponseDto.mfa_enrollment_pending",
                        )
                    },
                graceExpiresAt =
                    json.optionalValue("grace_expires_at")?.let { value ->
                        readString(value, "IdentityOrganizationSwitchResponseDto.grace_expires_at")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityOrganizationSwitchResponse(requiresMfaChallenge=$requiresMfaChallenge, expiresIn=$expiresIn, accessToken=${if (accessToken == null) "null" else "<redacted>"}, tokenType=$tokenType, refreshToken=${if (refreshToken == null) "null" else "<redacted>"}, mfaChallenge=$mfaChallenge, mfaEnrollmentPending=$mfaEnrollmentPending, graceExpiresAt=$graceExpiresAt)"
}

/** The OpenAPI schema `IdentityLogoutDto`. */
internal data class IdentityLogout(
    /**
     * The refresh token of the session to end, for callers that hold it themselves (a backend
     * proxy, or a native app whose publishable key delivers it in the body). Omit for browser
     * callers, whose token is read from the cookie. Without an access token, the refresh token
     * alone ends its own session. With an access token and neither refresh token, every session of
     * the identity is revoked.
     */
    val refreshToken: String?
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLogout =
            IdentityLogout(
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "IdentityLogoutDto.refresh_token")
                    }
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLogout(refreshToken=${if (refreshToken == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityVerifyEmailDto`. */
internal data class IdentityVerifyEmail(
    /** Email verification token */
    val token: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("token", token)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityVerifyEmail =
            IdentityVerifyEmail(
                token =
                    readString(
                        json.requiredValue("token", "IdentityVerifyEmailDto.token"),
                        "IdentityVerifyEmailDto.token",
                    )
            )
    }
}

/** The OpenAPI schema `IdentityResendVerificationLinkDto`. */
internal data class IdentityResendVerificationLink(
    /**
     * Non-secret publishable key (`pk_…`) the developer embedded in their app. It names the
     * Environment whose links the new one follows.
     */
    val publishableKey: String,
    /** The token of the expired or replaced verification link the person opened. */
    val token: String,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("token", token)

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityResendVerificationLink =
            IdentityResendVerificationLink(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityResendVerificationLinkDto.publishable_key",
                        ),
                        "IdentityResendVerificationLinkDto.publishable_key",
                    ),
                token =
                    readString(
                        json.requiredValue("token", "IdentityResendVerificationLinkDto.token"),
                        "IdentityResendVerificationLinkDto.token",
                    ),
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityResendVerificationLinkDto.language")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityVerifyEmailCodeDto`. */
internal data class IdentityVerifyEmailCode(
    /** Non-secret publishable key (`pk_…`) — names the Environment the identity registered into. */
    val publishableKey: String,
    /** The email address being verified */
    val email: String,
    /** The 6-digit verification code from the email */
    val code: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        json.put("code", code)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityVerifyEmailCode =
            IdentityVerifyEmailCode(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityVerifyEmailCodeDto.publishable_key",
                        ),
                        "IdentityVerifyEmailCodeDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityVerifyEmailCodeDto.email"),
                        "IdentityVerifyEmailCodeDto.email",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "IdentityVerifyEmailCodeDto.code"),
                        "IdentityVerifyEmailCodeDto.code",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityResendVerificationDto`. */
internal data class IdentityResendVerification(
    /**
     * Non-secret publishable key (`pk_…`) the developer embedded in their app. It identifies the
     * tenant the end user belongs to.
     */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityResendVerification =
            IdentityResendVerification(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityResendVerificationDto.publishable_key",
                        ),
                        "IdentityResendVerificationDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityResendVerificationDto.email"),
                        "IdentityResendVerificationDto.email",
                    ),
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityResendVerificationDto.language")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityRegisterDto`. */
internal data class IdentityRegister(
    /**
     * Non-secret publishable key (`pk_…`) the developer embedded in their app. It identifies the
     * Environment the new identity is registered into.
     */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /**
     * Password. 8-64 characters. No composition rules — NIST SP 800-63B aligned. A HaveIBeenPwned
     * breach check runs server-side. The effective policy is published on `GET
     * /v1/identity/auth/config`, so a client can state the rules before submit rather than after.
     */
    val password: String,
    /**
     * First name. Taken only where the Environment's sign-up fields hold `first_name`, and required
     * where the list marks it required; sent where the list does not hold it, it is refused with
     * `400 auth.signup_fields_invalid`.
     */
    val firstName: String?,
    /**
     * Last name. Taken only where the Environment's sign-up fields hold `last_name`, and required
     * where the list marks it required; sent where the list does not hold it, it is refused with
     * `400 auth.signup_fields_invalid`.
     */
    val lastName: String?,
    /**
     * The person's answers to the Environment's own sign-up fields, each under its field's key:
     * text for a short text or long text field, a choice's `value` for a dropdown, a number for a
     * number field, and `true` or `false` for a checkbox. Only the fields the person is asked are
     * taken (`signup_fields` of `GET /v1/identity/auth/config`, without those whose
     * `person_can_see` is false). A required field left out or empty, an answer its field refuses
     * and a key the person is not asked are refused together with `400 auth.signup_fields_invalid`:
     * `error.data.fields` holds one entry for each, with its `key`, a `code` (`required`,
     * `not_asked`, `not_text`, `not_a_number`, `not_a_boolean`, `not_a_choice`, `too_long` with
     * `max_length`, `too_low` with `min`, `too_high` with `max`, `not_one_line`, `pattern`) and a
     * `message`.
     */
    val profile: JSONObject?,
    /**
     * The solved CAPTCHA from `<canopy-captcha>` on the signup page (its `token`). Required only
     * when the target Environment has `settings.self_signup_require_captcha` enabled; Canopy
     * verifies it and accepts each one once.
     */
    val captchaToken: String?,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). A new
     * identity keeps it as its own language, and the verification email is written in it, when the
     * Environment offers it, or offers the language a variety of it reads (`fr-CA` reads `fr`);
     * otherwise the request's `Accept-Language`, then the Environment's default language, as a
     * hosted sign-up does. Omitted, the new identity has no language of its own and its emails are
     * written in the Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        json.put("password", password)

        if (firstName != null) {
            json.put("first_name", firstName)
        }

        if (lastName != null) {
            json.put("last_name", lastName)
        }

        if (profile != null) {
            json.put("profile", profile)
        }

        if (captchaToken != null) {
            json.put("captcha_token", captchaToken)
        }

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityRegister =
            IdentityRegister(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityRegisterDto.publishable_key",
                        ),
                        "IdentityRegisterDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityRegisterDto.email"),
                        "IdentityRegisterDto.email",
                    ),
                password =
                    readString(
                        json.requiredValue("password", "IdentityRegisterDto.password"),
                        "IdentityRegisterDto.password",
                    ),
                firstName =
                    json.optionalValue("first_name")?.let { value ->
                        readString(value, "IdentityRegisterDto.first_name")
                    },
                lastName =
                    json.optionalValue("last_name")?.let { value ->
                        readString(value, "IdentityRegisterDto.last_name")
                    },
                profile =
                    json.optionalValue("profile")?.let { value ->
                        readObject(value, "IdentityRegisterDto.profile")
                    },
                captchaToken =
                    json.optionalValue("captcha_token")?.let { value ->
                        readString(value, "IdentityRegisterDto.captcha_token")
                    },
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityRegisterDto.language")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityRegister(publishableKey=$publishableKey, email=$email, password=<redacted>, firstName=$firstName, lastName=$lastName, profile=$profile, captchaToken=$captchaToken, language=$language)"
}

/** The OpenAPI schema `IdentityForgotPasswordDto`. */
internal data class IdentityForgotPassword(
    /**
     * Non-secret publishable key (`pk_…`) the developer embedded in their app. It identifies the
     * tenant the end user belongs to.
     */
    val publishableKey: String,
    /** Identity email address */
    val email: String,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityForgotPassword =
            IdentityForgotPassword(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityForgotPasswordDto.publishable_key",
                        ),
                        "IdentityForgotPasswordDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityForgotPasswordDto.email"),
                        "IdentityForgotPasswordDto.email",
                    ),
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityForgotPasswordDto.language")
                    },
            )
    }
}

/** The OpenAPI schema `IdentityResetPasswordCodeDto`. */
internal data class IdentityResetPasswordCode(
    /** Non-secret publishable key (`pk_…`) — names the Environment the identity belongs to. */
    val publishableKey: String,
    /** The identity's email address */
    val email: String,
    /** The 6-digit reset code from the email */
    val code: String,
    /**
     * New password. 8-64 characters. No composition rules — NIST SP 800-63B aligned. A
     * HaveIBeenPwned breach check runs server-side. The effective policy is published on `GET
     * /v1/identity/auth/config`, so a client can state the rules before submit rather than after.
     */
    val password: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        json.put("code", code)

        json.put("password", password)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityResetPasswordCode =
            IdentityResetPasswordCode(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityResetPasswordCodeDto.publishable_key",
                        ),
                        "IdentityResetPasswordCodeDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "IdentityResetPasswordCodeDto.email"),
                        "IdentityResetPasswordCodeDto.email",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "IdentityResetPasswordCodeDto.code"),
                        "IdentityResetPasswordCodeDto.code",
                    ),
                password =
                    readString(
                        json.requiredValue("password", "IdentityResetPasswordCodeDto.password"),
                        "IdentityResetPasswordCodeDto.password",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityResetPasswordCode(publishableKey=$publishableKey, email=$email, code=$code, password=<redacted>)"
}

/** The OpenAPI schema `IdentityResetPasswordDto`. */
internal data class IdentityResetPassword(
    /** Password reset token */
    val token: String,
    /**
     * New password. 8-64 characters. No composition rules — NIST SP 800-63B aligned. A
     * HaveIBeenPwned breach check runs server-side. The effective policy is published on `GET
     * /v1/identity/auth/config`, so a client can state the rules before submit rather than after.
     */
    val password: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("token", token)

        json.put("password", password)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityResetPassword =
            IdentityResetPassword(
                token =
                    readString(
                        json.requiredValue("token", "IdentityResetPasswordDto.token"),
                        "IdentityResetPasswordDto.token",
                    ),
                password =
                    readString(
                        json.requiredValue("password", "IdentityResetPasswordDto.password"),
                        "IdentityResetPasswordDto.password",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String = "IdentityResetPassword(token=$token, password=<redacted>)"
}

/** The OpenAPI schema `IdentityResetPasswordCheckDto`. */
internal data class IdentityResetPasswordCheck(
    /** The password reset token from the emailed link. It is read, never spent. */
    val token: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("token", token)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityResetPasswordCheck =
            IdentityResetPasswordCheck(
                token =
                    readString(
                        json.requiredValue("token", "IdentityResetPasswordCheckDto.token"),
                        "IdentityResetPasswordCheckDto.token",
                    )
            )
    }
}

/** The OpenAPI schema `IdentityChangePasswordDto`. */
internal data class IdentityChangePassword(
    /** Current password */
    val currentPassword: String,
    /**
     * New password. 8-64 characters. No composition rules — NIST SP 800-63B aligned. A
     * HaveIBeenPwned breach check runs server-side. The effective policy is published on `GET
     * /v1/identity/auth/config`, so a client can state the rules before submit rather than after.
     */
    val newPassword: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("current_password", currentPassword)

        json.put("new_password", newPassword)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityChangePassword =
            IdentityChangePassword(
                currentPassword =
                    readString(
                        json.requiredValue(
                            "current_password",
                            "IdentityChangePasswordDto.current_password",
                        ),
                        "IdentityChangePasswordDto.current_password",
                    ),
                newPassword =
                    readString(
                        json.requiredValue(
                            "new_password",
                            "IdentityChangePasswordDto.new_password",
                        ),
                        "IdentityChangePasswordDto.new_password",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityChangePassword(currentPassword=<redacted>, newPassword=<redacted>)"
}

/** The OpenAPI schema `IdentitySetPasswordDto`. */
internal data class IdentitySetPassword(
    /**
     * The password to set. 8-64 characters. No composition rules — NIST SP 800-63B aligned. A
     * HaveIBeenPwned breach check runs server-side. The effective policy is published on `GET
     * /v1/identity/auth/config`, so a client can state the rules before submit rather than after.
     */
    val newPassword: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("new_password", newPassword)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentitySetPassword =
            IdentitySetPassword(
                newPassword =
                    readString(
                        json.requiredValue("new_password", "IdentitySetPasswordDto.new_password"),
                        "IdentitySetPasswordDto.new_password",
                    )
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String = "IdentitySetPassword(newPassword=<redacted>)"
}

/** The OpenAPI schema `IdentityRequestEmailChangeDto`. */
internal data class IdentityRequestEmailChange(
    /** The new email address to move the account to */
    val newEmail: String,
    /**
     * Current password — required to re-authenticate the session for password identities. Omit for
     * passwordless/SSO identities (no local password).
     */
    val currentPassword: String?,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("new_email", newEmail)

        if (currentPassword != null) {
            json.put("current_password", currentPassword)
        }

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityRequestEmailChange =
            IdentityRequestEmailChange(
                newEmail =
                    readString(
                        json.requiredValue("new_email", "IdentityRequestEmailChangeDto.new_email"),
                        "IdentityRequestEmailChangeDto.new_email",
                    ),
                currentPassword =
                    json.optionalValue("current_password")?.let { value ->
                        readString(value, "IdentityRequestEmailChangeDto.current_password")
                    },
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityRequestEmailChangeDto.language")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityRequestEmailChange(newEmail=$newEmail, currentPassword=${if (currentPassword == null) "null" else "<redacted>"}, language=$language)"
}

/** The OpenAPI schema `IdentityConfirmEmailChangeDto`. */
internal data class IdentityConfirmEmailChange(
    /** The 6-digit confirmation code sent to the new email */
    val code: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("code", code)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityConfirmEmailChange =
            IdentityConfirmEmailChange(
                code =
                    readString(
                        json.requiredValue("code", "IdentityConfirmEmailChangeDto.code"),
                        "IdentityConfirmEmailChangeDto.code",
                    )
            )
    }
}

/** The OpenAPI schema `IdentityUpdateProfileDto`. */
internal data class IdentityUpdateProfile(
    /**
     * The new first name, trimmed. Leave it out to keep the current one. Empty, or `null`, clears
     * it unless the Environment's sign-up fields hold `first_name` as required; refused `required`
     * then, and `too_long` over the limit, with `400 auth.signup_fields_invalid`.
     */
    val firstName: String?,
    /**
     * The new last name, trimmed. Leave it out to keep the current one. Empty, or `null`, clears it
     * unless the Environment's sign-up fields hold `last_name` as required; refused `required`
     * then, and `too_long` over the limit, with `400 auth.signup_fields_invalid`.
     */
    val lastName: String?,
    /**
     * Answers to change, each under its field's key; an answer not named stays as it is. Text for a
     * short text or long text field, a choice's `value` for a dropdown, a number for a number
     * field, and `true` or `false` for a checkbox. `null`, or text of only spaces, takes an
     * optional answer away; a required one cannot be taken away, and a required checkbox cannot be
     * unticked (`required`). A field whose `person_can_edit` is false is refused `not_editable`,
     * and a key that is no field the person may see is refused `not_asked`, with `400
     * auth.signup_fields_invalid`.
     */
    val profile: Map<String, SignupAnswer?>?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        if (firstName != null) {
            json.put("first_name", firstName)
        }

        if (lastName != null) {
            json.put("last_name", lastName)
        }

        if (profile != null) {
            json.put(
                "profile",
                JSONObject().also { object0 ->
                    profile.forEach { (key0, value0) ->
                        object0.put(
                            key0,
                            value0?.let { value0 -> writeSignupAnswer(value0) } ?: JSONObject.NULL,
                        )
                    }
                },
            )
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityUpdateProfile =
            IdentityUpdateProfile(
                firstName =
                    json.optionalValue("first_name")?.let { value ->
                        readString(value, "IdentityUpdateProfileDto.first_name")
                    },
                lastName =
                    json.optionalValue("last_name")?.let { value ->
                        readString(value, "IdentityUpdateProfileDto.last_name")
                    },
                profile =
                    json.optionalValue("profile")?.let { value ->
                        readObject(value, "IdentityUpdateProfileDto.profile").let { object0 ->
                            object0.keys().asSequence().associateWith { key0 ->
                                if (object0.isNull(key0)) null
                                else
                                    readSignupAnswer(
                                        object0.get(key0),
                                        "IdentityUpdateProfileDto.profile{}",
                                    )
                            }
                        }
                    },
            )
    }
}

/** The OpenAPI schema `IdentityRevokeOtherSessionsResponseDto`. */
internal data class IdentityRevokeOtherSessionsResponse(
    /**
     * How many of the identity's other sessions were ended. The caller's own session is never
     * counted.
     */
    val revokedCount: Int
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("revoked_count", revokedCount)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityRevokeOtherSessionsResponse =
            IdentityRevokeOtherSessionsResponse(
                revokedCount =
                    readInt(
                        json.requiredValue(
                            "revoked_count",
                            "IdentityRevokeOtherSessionsResponseDto.revoked_count",
                        ),
                        "IdentityRevokeOtherSessionsResponseDto.revoked_count",
                    )
            )
    }
}

/** The OpenAPI schema `InviteInfoRequestDto`. */
internal data class InviteInfoRequest(
    /** Invite token from the email link */
    val token: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("token", token)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): InviteInfoRequest =
            InviteInfoRequest(
                token =
                    readString(
                        json.requiredValue("token", "InviteInfoRequestDto.token"),
                        "InviteInfoRequestDto.token",
                    )
            )
    }
}

/** The OpenAPI schema `IdentityAcceptInviteDto`. */
internal data class IdentityAcceptInvite(
    val token: String,
    /**
     * First name, read for an `activate` invitation only. Taken where the sign-up fields of the
     * invitation's Environment hold `first_name`, and required where the list marks it required;
     * sent where the list does not hold it, it is refused with `400 auth.signup_fields_invalid`,
     * and the new identity keeps the name the invitation was sent with. An invitation that names no
     * Environment requires it.
     */
    val firstName: String?,
    /**
     * Last name, read for an `activate` invitation only. Taken where the sign-up fields of the
     * invitation's Environment hold `last_name`, and required where the list marks it required;
     * sent where the list does not hold it, it is refused with `400 auth.signup_fields_invalid`,
     * and the new identity keeps the name the invitation was sent with. An invitation that names no
     * Environment requires it.
     */
    val lastName: String?,
    /**
     * A new person's answers to the own sign-up fields of the invitation's Environment, read for an
     * `activate` invitation only, each under its field's key and checked as `profile` of `POST
     * /v1/identity/auth/register` is: a required field left out or empty, an answer its field
     * refuses and a key the person is not asked are refused together with `400
     * auth.signup_fields_invalid`, `error.data.fields` holding one entry for each.
     */
    val profile: JSONObject?,
    /**
     * Password. For `activate` and `password_reset` the new one (8-64 characters. No composition
     * rules — NIST SP 800-63B aligned. A HaveIBeenPwned breach check runs server-side. The
     * effective policy is published on `GET /v1/identity/auth/config`, so a client can state the
     * rules before submit rather than after.), refused with `400 auth.password_length` outside that
     * length; for `add_to_app` and `grant` the existing one, whatever its length, checked as
     * sign-in checks it and never changed. Leave it out to accept `add_to_app` or `grant` with the
     * invitee's own access token in `Authorization: Bearer`.
     */
    val password: String?,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). On an
     * `activate` invitation the new identity keeps it as its own language when the invitation's
     * Environment offers it, or offers the language a variety of it reads (`fr-CA` reads `fr`), as
     * the hosted accept page does; otherwise the invitation's own language when the Environment
     * offers that, then the request's `Accept-Language`, then the Environment's default. An
     * invitation into no Environment keeps any language there is a catalogue for. The notice a
     * `password_reset` invitation emails is written in it when the Environment offers it; otherwise
     * in the person's stored language, then `Accept-Language`, then the Environment's default.
     * Omitted, the new identity keeps the invitation's own language, and the notice is written in
     * the person's stored language, else the Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("token", token)

        if (firstName != null) {
            json.put("first_name", firstName)
        }

        if (lastName != null) {
            json.put("last_name", lastName)
        }

        if (profile != null) {
            json.put("profile", profile)
        }

        if (password != null) {
            json.put("password", password)
        }

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityAcceptInvite =
            IdentityAcceptInvite(
                token =
                    readString(
                        json.requiredValue("token", "IdentityAcceptInviteDto.token"),
                        "IdentityAcceptInviteDto.token",
                    ),
                firstName =
                    json.optionalValue("first_name")?.let { value ->
                        readString(value, "IdentityAcceptInviteDto.first_name")
                    },
                lastName =
                    json.optionalValue("last_name")?.let { value ->
                        readString(value, "IdentityAcceptInviteDto.last_name")
                    },
                profile =
                    json.optionalValue("profile")?.let { value ->
                        readObject(value, "IdentityAcceptInviteDto.profile")
                    },
                password =
                    json.optionalValue("password")?.let { value ->
                        readString(value, "IdentityAcceptInviteDto.password")
                    },
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityAcceptInviteDto.language")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityAcceptInvite(token=$token, firstName=$firstName, lastName=$lastName, profile=$profile, password=${if (password == null) "null" else "<redacted>"}, language=$language)"
}

/** The OpenAPI schema `IdentityMfaTotpEnrollVerifyDto`. */
internal data class IdentityMfaTotpEnrollVerify(
    /**
     * The sealed enrollment_token returned by the `start` endpoint. Carries the provisional TOTP
     * secret server-side.
     */
    val enrollmentToken: String,
    /** 6-digit code from the authenticator app. */
    val code: String,
    /**
     * User-facing nickname for the factor ("iPhone 15", "Work Laptop"). Shown on the
     * factor-management surface.
     */
    val label: String,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("enrollment_token", enrollmentToken)

        json.put("code", code)

        json.put("label", label)

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityMfaTotpEnrollVerify =
            IdentityMfaTotpEnrollVerify(
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "IdentityMfaTotpEnrollVerifyDto.enrollment_token",
                        ),
                        "IdentityMfaTotpEnrollVerifyDto.enrollment_token",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "IdentityMfaTotpEnrollVerifyDto.code"),
                        "IdentityMfaTotpEnrollVerifyDto.code",
                    ),
                label =
                    readString(
                        json.requiredValue("label", "IdentityMfaTotpEnrollVerifyDto.label"),
                        "IdentityMfaTotpEnrollVerifyDto.label",
                    ),
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityMfaTotpEnrollVerifyDto.language")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityMfaTotpEnrollVerify(enrollmentToken=<redacted>, code=$code, label=$label, language=$language)"
}

/** The OpenAPI schema `IdentityMfaStepUpDto`. */
internal data class IdentityMfaStepUp(
    /**
     * The proof the caller is giving. `password` is offered only to an identity with a password and
     * no second factor. `email_code` is the code `POST /v1/identity/auth/mfa/step-up/email` sent,
     * offered only to an identity with no password and no second factor.
     */
    val factor: Factor,
    /**
     * A 6-digit TOTP code, a single-use recovery code (case and dash insensitive), or the 6-digit
     * emailed code. Required unless `factor` is `password`.
     */
    val code: String?,
    /** The current password. Required when `factor` is `password`. */
    val password: String?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Factor(val rawValue: String) {
        companion object {
            val TOTP: Factor = Factor("totp")
            val RECOVERY_CODE: Factor = Factor("recovery_code")
            val PASSWORD: Factor = Factor("password")
            val EMAIL_CODE: Factor = Factor("email_code")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("factor", factor.rawValue)

        if (code != null) {
            json.put("code", code)
        }

        if (password != null) {
            json.put("password", password)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityMfaStepUp =
            IdentityMfaStepUp(
                factor =
                    Factor(
                        readString(
                            json.requiredValue("factor", "IdentityMfaStepUpDto.factor"),
                            "IdentityMfaStepUpDto.factor",
                        )
                    ),
                code =
                    json.optionalValue("code")?.let { value ->
                        readString(value, "IdentityMfaStepUpDto.code")
                    },
                password =
                    json.optionalValue("password")?.let { value ->
                        readString(value, "IdentityMfaStepUpDto.password")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityMfaStepUp(factor=$factor, code=$code, password=${if (password == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `MfaStepUpResponseDto`. */
internal data class MfaStepUpResponse(
    /**
     * Opaque sealed token (AES-256-GCM, base64url). Pass back on the next mutation via the
     * `X-Mfa-Step-Up-Token` header. Valid for 5 minutes.
     */
    val stepUpToken: String,
    /** After this timestamp the token is rejected and the caller must POST /mfa/step-up again. */
    val expiresAt: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("step_up_token", stepUpToken)

        json.put("expires_at", expiresAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaStepUpResponse =
            MfaStepUpResponse(
                stepUpToken =
                    readString(
                        json.requiredValue("step_up_token", "MfaStepUpResponseDto.step_up_token"),
                        "MfaStepUpResponseDto.step_up_token",
                    ),
                expiresAt =
                    readString(
                        json.requiredValue("expires_at", "MfaStepUpResponseDto.expires_at"),
                        "MfaStepUpResponseDto.expires_at",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaStepUpResponse(stepUpToken=<redacted>, expiresAt=$expiresAt)"
}

/** The OpenAPI schema `EmailLanguageDto`. */
internal data class EmailLanguage(
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): EmailLanguage =
            EmailLanguage(
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "EmailLanguageDto.language")
                    }
            )
    }
}

/** The OpenAPI schema `MfaChallengeTotpDto`. */
internal data class MfaChallengeTotp(
    /**
     * Challenge token returned by /v1/identity/auth/login when `requires_mfa_challenge` was true.
     */
    val challengeToken: String,
    /** 6-digit code from the authenticator app. */
    val code: String,
    /**
     * When true and the env's `mfa_trusted_device_days` > 0, issue a 'remember this device' cookie
     * so future logins from this browser skip the MFA challenge. Default false.
     */
    val rememberDevice: Boolean?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        json.put("code", code)

        if (rememberDevice != null) {
            json.put("remember_device", rememberDevice)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeTotp =
            MfaChallengeTotp(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "MfaChallengeTotpDto.challenge_token",
                        ),
                        "MfaChallengeTotpDto.challenge_token",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "MfaChallengeTotpDto.code"),
                        "MfaChallengeTotpDto.code",
                    ),
                rememberDevice =
                    json.optionalValue("remember_device")?.let { value ->
                        readBoolean(value, "MfaChallengeTotpDto.remember_device")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaChallengeTotp(challengeToken=<redacted>, code=$code, rememberDevice=$rememberDevice)"
}

/** The OpenAPI schema `MfaChallengeRecoveryCodeDto`. */
internal data class MfaChallengeRecoveryCode(
    /**
     * Challenge token returned by /v1/identity/auth/login when `requires_mfa_challenge` was true.
     */
    val challengeToken: String,
    /**
     * A single-use recovery code shown during enrollment. Dashes and case are normalised
     * server-side — `ABCD-EFGH-IJKL-MNOP` and `abcdefghijklmnop` are accepted equivalently.
     */
    val code: String,
    /**
     * When true and the env's `mfa_trusted_device_days` > 0, issue a 'remember this device' cookie
     * so future logins from this browser skip the MFA challenge. Default false.
     */
    val rememberDevice: Boolean?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        json.put("code", code)

        if (rememberDevice != null) {
            json.put("remember_device", rememberDevice)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeRecoveryCode =
            MfaChallengeRecoveryCode(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "MfaChallengeRecoveryCodeDto.challenge_token",
                        ),
                        "MfaChallengeRecoveryCodeDto.challenge_token",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "MfaChallengeRecoveryCodeDto.code"),
                        "MfaChallengeRecoveryCodeDto.code",
                    ),
                rememberDevice =
                    json.optionalValue("remember_device")?.let { value ->
                        readBoolean(value, "MfaChallengeRecoveryCodeDto.remember_device")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaChallengeRecoveryCode(challengeToken=<redacted>, code=$code, rememberDevice=$rememberDevice)"
}

/** The OpenAPI schema `MfaChallengeEmailOtpSendDto`. */
internal data class MfaChallengeEmailOtpSend(
    /**
     * Challenge token returned by /v1/identity/auth/login when `requires_mfa_challenge` was true.
     */
    val challengeToken: String,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeEmailOtpSend =
            MfaChallengeEmailOtpSend(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "MfaChallengeEmailOtpSendDto.challenge_token",
                        ),
                        "MfaChallengeEmailOtpSendDto.challenge_token",
                    ),
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "MfaChallengeEmailOtpSendDto.language")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaChallengeEmailOtpSend(challengeToken=<redacted>, language=$language)"
}

/** The OpenAPI schema `MfaChallengeEmailOtpVerifyDto`. */
internal data class MfaChallengeEmailOtpVerify(
    /** Challenge token from the prior /login. */
    val challengeToken: String,
    /** 8-digit numeric code received via email. */
    val code: String,
    /**
     * When true and the env's `mfa_trusted_device_days` > 0, issue a 'remember this device' cookie
     * so future logins from this browser skip the MFA challenge.
     */
    val rememberDevice: Boolean?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        json.put("code", code)

        if (rememberDevice != null) {
            json.put("remember_device", rememberDevice)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeEmailOtpVerify =
            MfaChallengeEmailOtpVerify(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "MfaChallengeEmailOtpVerifyDto.challenge_token",
                        ),
                        "MfaChallengeEmailOtpVerifyDto.challenge_token",
                    ),
                code =
                    readString(
                        json.requiredValue("code", "MfaChallengeEmailOtpVerifyDto.code"),
                        "MfaChallengeEmailOtpVerifyDto.code",
                    ),
                rememberDevice =
                    json.optionalValue("remember_device")?.let { value ->
                        readBoolean(value, "MfaChallengeEmailOtpVerifyDto.remember_device")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaChallengeEmailOtpVerify(challengeToken=<redacted>, code=$code, rememberDevice=$rememberDevice)"
}

/** The OpenAPI schema `ResolveIdentitySsoDto`. */
internal data class ResolveIdentitySso(
    /** The Environment's publishable key (pk_…). */
    val publishableKey: String,
    /** The end user's email address. */
    val email: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("email", email)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): ResolveIdentitySso =
            ResolveIdentitySso(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "ResolveIdentitySsoDto.publishable_key",
                        ),
                        "ResolveIdentitySsoDto.publishable_key",
                    ),
                email =
                    readString(
                        json.requiredValue("email", "ResolveIdentitySsoDto.email"),
                        "ResolveIdentitySsoDto.email",
                    ),
            )
    }
}

/** The OpenAPI schema `AuthenticateIdentitySsoDto`. */
internal data class AuthenticateIdentitySso(
    /** The Environment's publishable key (pk_…). */
    val publishableKey: String,
    /** The single-use sso_token from the return URL. */
    val ssoToken: String,
    /**
     * The `trusted_device_token` a second-factor challenge answered with `remember_device: true`
     * returned in its body. Presenting it for the device it was issued to skips the second factor
     * until it expires. Read only when the session is delivered in the body: from a trusted backend
     * (BFF) that authenticates with a secret `X-API-Key`, or from an installed app with a `native`
     * publishable key. A browser never sends it: for it the device rides in the httpOnly
     * `ca_identity_mfa_trusted_device` cookie, and a body token is ignored.
     */
    val trustedDeviceToken: String?,
    /**
     * The organization (id) the session should start in, for a tenanted sign-in where the app
     * already knows which organization the person is entering. It is entered as on Hosted Login: by
     * a member, or by staff (an identity holding a role at the Environment root) while the
     * organization allows staff. Anyone else is refused with `403 organization.not_a_member` once
     * the credentials are proven, and so is an id that names no organization of this Environment;
     * staff an organization refuses get `403 organization.staff_entry_refused`. The organization's
     * policy (its sign-in methods, MFA) applies to this login. Without it, the session starts in
     * the organization the SSO connection belongs to when the identity is in it, else the
     * identity's only organization or the first one it joined. A social sign-in finishes here too,
     * so it names its organization here.
     */
    val organization: String?,
    /**
     * PKCE (RFC 7636): the `code_verifier` whose S256 challenge the sign-in's start sent as
     * `code_challenge`, 43 to 128 characters of `A-Z a-z 0-9 - . _ ~`. Required when the start sent
     * a `code_challenge`, and refused when it did not; either refusal is `401
     * auth.sso_token_invalid` and spends the token.
     */
    val codeVerifier: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("sso_token", ssoToken)

        if (trustedDeviceToken != null) {
            json.put("trusted_device_token", trustedDeviceToken)
        }

        if (organization != null) {
            json.put("organization", organization)
        }

        if (codeVerifier != null) {
            json.put("code_verifier", codeVerifier)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): AuthenticateIdentitySso =
            AuthenticateIdentitySso(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "AuthenticateIdentitySsoDto.publishable_key",
                        ),
                        "AuthenticateIdentitySsoDto.publishable_key",
                    ),
                ssoToken =
                    readString(
                        json.requiredValue("sso_token", "AuthenticateIdentitySsoDto.sso_token"),
                        "AuthenticateIdentitySsoDto.sso_token",
                    ),
                trustedDeviceToken =
                    json.optionalValue("trusted_device_token")?.let { value ->
                        readString(value, "AuthenticateIdentitySsoDto.trusted_device_token")
                    },
                organization =
                    json.optionalValue("organization")?.let { value ->
                        readString(value, "AuthenticateIdentitySsoDto.organization")
                    },
                codeVerifier =
                    json.optionalValue("code_verifier")?.let { value ->
                        readString(value, "AuthenticateIdentitySsoDto.code_verifier")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "AuthenticateIdentitySso(publishableKey=$publishableKey, ssoToken=<redacted>, trustedDeviceToken=${if (trustedDeviceToken == null) "null" else "<redacted>"}, organization=$organization, codeVerifier=${if (codeVerifier == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentitySocialLinkStartDto`. */
internal data class IdentitySocialLinkStart(
    /**
     * Where the provider's answer returns, with `link_code=<code>` to claim at `POST
     * social-links/complete`, or `error=<code>`, and `state`. Must match one of the Environment's
     * Redirect URLs exactly.
     */
    val returnUrl: String,
    /** Opaque value echoed back unchanged. */
    val state: String?,
    /**
     * The identity's current password. Required when it has one; omit it for an identity with no
     * password, which proves itself with a step-up token instead.
     */
    val currentPassword: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("return_url", returnUrl)

        if (state != null) {
            json.put("state", state)
        }

        if (currentPassword != null) {
            json.put("current_password", currentPassword)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentitySocialLinkStart =
            IdentitySocialLinkStart(
                returnUrl =
                    readString(
                        json.requiredValue("return_url", "IdentitySocialLinkStartDto.return_url"),
                        "IdentitySocialLinkStartDto.return_url",
                    ),
                state =
                    json.optionalValue("state")?.let { value ->
                        readString(value, "IdentitySocialLinkStartDto.state")
                    },
                currentPassword =
                    json.optionalValue("current_password")?.let { value ->
                        readString(value, "IdentitySocialLinkStartDto.current_password")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentitySocialLinkStart(returnUrl=$returnUrl, state=$state, currentPassword=${if (currentPassword == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentitySocialLinkStartResponseDto`. */
internal data class IdentitySocialLinkStartResponse(
    /**
     * The provider's sign-in address. Send the browser there; the provider's answer returns to
     * `return_url` with a `link_code` to claim.
     */
    val authorizationUrl: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("authorization_url", authorizationUrl)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentitySocialLinkStartResponse =
            IdentitySocialLinkStartResponse(
                authorizationUrl =
                    readString(
                        json.requiredValue(
                            "authorization_url",
                            "IdentitySocialLinkStartResponseDto.authorization_url",
                        ),
                        "IdentitySocialLinkStartResponseDto.authorization_url",
                    )
            )
    }
}

/** The OpenAPI schema `IdentitySocialLinkCompleteDto`. */
internal data class IdentitySocialLinkComplete(
    /**
     * The single-use `link_code` the link's provider answer returned to `return_url` with. Spent by
     * this call whatever it answers.
     */
    val linkCode: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("link_code", linkCode)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentitySocialLinkComplete =
            IdentitySocialLinkComplete(
                linkCode =
                    readString(
                        json.requiredValue("link_code", "IdentitySocialLinkCompleteDto.link_code"),
                        "IdentitySocialLinkCompleteDto.link_code",
                    )
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String = "IdentitySocialLinkComplete(linkCode=<redacted>)"
}

/** The OpenAPI schema `IdentitySocialUnlinkDto`. */
internal data class IdentitySocialUnlink(
    /**
     * The identity's current password. Required when it has one; omit it for an identity with no
     * password, which proves itself with a step-up token instead.
     */
    val currentPassword: String?
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        if (currentPassword != null) {
            json.put("current_password", currentPassword)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentitySocialUnlink =
            IdentitySocialUnlink(
                currentPassword =
                    json.optionalValue("current_password")?.let { value ->
                        readString(value, "IdentitySocialUnlinkDto.current_password")
                    }
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentitySocialUnlink(currentPassword=${if (currentPassword == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `IdentityPasskeyOptionsDto`. */
internal data class IdentityPasskeyOptions(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityPasskeyOptions =
            IdentityPasskeyOptions(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityPasskeyOptionsDto.publishable_key",
                        ),
                        "IdentityPasskeyOptionsDto.publishable_key",
                    )
            )
    }
}

/** The OpenAPI schema `IdentityPasskeyOptionsResponseDto`. */
internal data class IdentityPasskeyOptionsResponse(
    /**
     * Single-use token carrying this sign-in's challenge, valid five minutes. Send it back with the
     * assertion.
     */
    val passkeyToken: String,
    /**
     * `PublicKeyCredentialRequestOptionsJSON` to pass to `navigator.credentials.get()`.
     * `allowCredentials` is empty, so the browser offers the passkeys it holds for the relying
     * party, and `userVerification` is `required`.
     */
    val options: WebAuthnRequestOptions,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("passkey_token", passkeyToken)

        json.put("options", options.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityPasskeyOptionsResponse =
            IdentityPasskeyOptionsResponse(
                passkeyToken =
                    readString(
                        json.requiredValue(
                            "passkey_token",
                            "IdentityPasskeyOptionsResponseDto.passkey_token",
                        ),
                        "IdentityPasskeyOptionsResponseDto.passkey_token",
                    ),
                options =
                    WebAuthnRequestOptions.fromJson(
                        readObject(
                            json.requiredValue(
                                "options",
                                "IdentityPasskeyOptionsResponseDto.options",
                            ),
                            "IdentityPasskeyOptionsResponseDto.options",
                        )
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityPasskeyOptionsResponse(passkeyToken=<redacted>, options=$options)"
}

/** The OpenAPI schema `IdentityPasskeyVerifyDto`. */
internal data class IdentityPasskeyVerify(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String,
    /** The `passkey_token` from `POST /v1/identity/auth/login/passkey/options`. */
    val passkeyToken: String,
    /**
     * The PublicKeyCredential JSON returned by `navigator.credentials.get()`: id, rawId, type,
     * response { clientDataJSON, authenticatorData, signature, userHandle },
     * clientExtensionResults.
     */
    val response: WebAuthnAssertionCredential,
    /**
     * The organization (id) the session should start in, for a tenanted sign-in where the app
     * already knows which organization the person is entering. It is entered as on Hosted Login: by
     * a member, or by staff (an identity holding a role at the Environment root) while the
     * organization allows staff. Anyone else is refused with `403 organization.not_a_member` once
     * the credentials are proven, and so is an id that names no organization of this Environment;
     * staff an organization refuses get `403 organization.staff_entry_refused`. The organization's
     * policy (its sign-in methods, MFA) applies to this login. Without it, the session starts in
     * the identity's only organization or the first one it joined.
     */
    val organization: String?,
    /**
     * The `trusted_device_token` a second-factor challenge answered with `remember_device: true`
     * returned in its body. Presenting it for the device it was issued to skips the second factor
     * until it expires. Read only when the session is delivered in the body: from a trusted backend
     * (BFF) that authenticates with a secret `X-API-Key`, or from an installed app with a `native`
     * publishable key. A browser never sends it: for it the device rides in the httpOnly
     * `ca_identity_mfa_trusted_device` cookie, and a body token is ignored.
     */
    val trustedDeviceToken: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("passkey_token", passkeyToken)

        json.put("response", response.toJson())

        if (organization != null) {
            json.put("organization", organization)
        }

        if (trustedDeviceToken != null) {
            json.put("trusted_device_token", trustedDeviceToken)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityPasskeyVerify =
            IdentityPasskeyVerify(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityPasskeyVerifyDto.publishable_key",
                        ),
                        "IdentityPasskeyVerifyDto.publishable_key",
                    ),
                passkeyToken =
                    readString(
                        json.requiredValue(
                            "passkey_token",
                            "IdentityPasskeyVerifyDto.passkey_token",
                        ),
                        "IdentityPasskeyVerifyDto.passkey_token",
                    ),
                response =
                    WebAuthnAssertionCredential.fromJson(
                        readObject(
                            json.requiredValue("response", "IdentityPasskeyVerifyDto.response"),
                            "IdentityPasskeyVerifyDto.response",
                        )
                    ),
                organization =
                    json.optionalValue("organization")?.let { value ->
                        readString(value, "IdentityPasskeyVerifyDto.organization")
                    },
                trustedDeviceToken =
                    json.optionalValue("trusted_device_token")?.let { value ->
                        readString(value, "IdentityPasskeyVerifyDto.trusted_device_token")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityPasskeyVerify(publishableKey=$publishableKey, passkeyToken=<redacted>, response=$response, organization=$organization, trustedDeviceToken=${if (trustedDeviceToken == null) "null" else "<redacted>"})"
}

/** The OpenAPI schema `MfaChallengeWebAuthnOptionsDto`. */
internal data class MfaChallengeWebAuthnOptions(
    /**
     * Challenge token returned by /v1/identity/auth/login when `requires_mfa_challenge` was true.
     */
    val challengeToken: String
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeWebAuthnOptions =
            MfaChallengeWebAuthnOptions(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "MfaChallengeWebAuthnOptionsDto.challenge_token",
                        ),
                        "MfaChallengeWebAuthnOptionsDto.challenge_token",
                    )
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String = "MfaChallengeWebAuthnOptions(challengeToken=<redacted>)"
}

/** The OpenAPI schema `MfaChallengeWebAuthnOptionsResponseDto`. */
internal data class MfaChallengeWebAuthnOptionsResponse(
    /** The random challenge the authenticator signs, base64url without padding. */
    val challenge: String,
    /** How long the ceremony may take, in milliseconds. */
    val timeout: Int,
    /** The relying party id: the domain the credential is bound to. */
    val rpId: String,
    /**
     * The credentials that may answer. Empty for a passkey sign-in, so the authenticator offers
     * every passkey it holds for the relying party; the person's security keys and passkeys bound
     * to this relying party for a second factor or a step-up.
     */
    val allowCredentials: List<WebAuthnCredentialDescriptor>,
    /**
     * Whether the authenticator must verify the person (biometrics or a PIN): `required` for a
     * passkey sign-in, `preferred` otherwise.
     */
    val userVerification: UserVerification,
    /**
     * Which kind of authenticator the client should offer first. Canopy sends none on a request, so
     * the field is absent there, and an empty list on a registration.
     */
    val hints: List<Hint>?,
    /** Extension inputs for the ceremony. Canopy asks for none, so the field is absent. */
    val extensions: JSONObject?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class UserVerification(val rawValue: String) {
        companion object {
            val REQUIRED: UserVerification = UserVerification("required")
            val PREFERRED: UserVerification = UserVerification("preferred")
            val DISCOURAGED: UserVerification = UserVerification("discouraged")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Hint(val rawValue: String) {
        companion object {
            val HYBRID: Hint = Hint("hybrid")
            val SECURITY_KEY: Hint = Hint("security-key")
            val CLIENT_DEVICE: Hint = Hint("client-device")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge", challenge)

        json.put("timeout", timeout)

        json.put("rpId", rpId)

        json.put(
            "allowCredentials",
            JSONArray().also { array0 ->
                allowCredentials.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("userVerification", userVerification.rawValue)

        if (hints != null) {
            json.put(
                "hints",
                JSONArray().also { array0 ->
                    hints.forEach { element0 -> array0.put(element0.rawValue) }
                },
            )
        }

        if (extensions != null) {
            json.put("extensions", extensions)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeWebAuthnOptionsResponse =
            MfaChallengeWebAuthnOptionsResponse(
                challenge =
                    readString(
                        json.requiredValue(
                            "challenge",
                            "MfaChallengeWebAuthnOptionsResponseDto.challenge",
                        ),
                        "MfaChallengeWebAuthnOptionsResponseDto.challenge",
                    ),
                timeout =
                    readInt(
                        json.requiredValue(
                            "timeout",
                            "MfaChallengeWebAuthnOptionsResponseDto.timeout",
                        ),
                        "MfaChallengeWebAuthnOptionsResponseDto.timeout",
                    ),
                rpId =
                    readString(
                        json.requiredValue("rpId", "MfaChallengeWebAuthnOptionsResponseDto.rpId"),
                        "MfaChallengeWebAuthnOptionsResponseDto.rpId",
                    ),
                allowCredentials =
                    readArray(
                            json.requiredValue(
                                "allowCredentials",
                                "MfaChallengeWebAuthnOptionsResponseDto.allowCredentials",
                            ),
                            "MfaChallengeWebAuthnOptionsResponseDto.allowCredentials",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                WebAuthnCredentialDescriptor.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "MfaChallengeWebAuthnOptionsResponseDto.allowCredentials[]",
                                    )
                                )
                            }
                        },
                userVerification =
                    UserVerification(
                        readString(
                            json.requiredValue(
                                "userVerification",
                                "MfaChallengeWebAuthnOptionsResponseDto.userVerification",
                            ),
                            "MfaChallengeWebAuthnOptionsResponseDto.userVerification",
                        )
                    ),
                hints =
                    json.optionalValue("hints")?.let { value ->
                        readArray(value, "MfaChallengeWebAuthnOptionsResponseDto.hints").let {
                            array0 ->
                            List(array0.length()) { index0 ->
                                Hint(
                                    readString(
                                        array0.get(index0),
                                        "MfaChallengeWebAuthnOptionsResponseDto.hints[]",
                                    )
                                )
                            }
                        }
                    },
                extensions =
                    json.optionalValue("extensions")?.let { value ->
                        readObject(value, "MfaChallengeWebAuthnOptionsResponseDto.extensions")
                    },
            )
    }
}

/** The OpenAPI schema `MfaChallengeWebAuthnVerifyDto`. */
internal data class MfaChallengeWebAuthnVerify(
    /**
     * Challenge token returned by /v1/identity/auth/login when `requires_mfa_challenge` was true.
     */
    val challengeToken: String,
    /**
     * The PublicKeyCredential JSON returned by `navigator.credentials.get()`: id, rawId, type,
     * response { clientDataJSON, authenticatorData, signature, userHandle },
     * clientExtensionResults.
     */
    val response: WebAuthnAssertionCredential,
    /**
     * When true and the env's `mfa_trusted_device_days` > 0, issue a 'remember this device' cookie
     * so future logins from this browser skip the MFA challenge. Default false.
     */
    val rememberDevice: Boolean?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        json.put("response", response.toJson())

        if (rememberDevice != null) {
            json.put("remember_device", rememberDevice)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaChallengeWebAuthnVerify =
            MfaChallengeWebAuthnVerify(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "MfaChallengeWebAuthnVerifyDto.challenge_token",
                        ),
                        "MfaChallengeWebAuthnVerifyDto.challenge_token",
                    ),
                response =
                    WebAuthnAssertionCredential.fromJson(
                        readObject(
                            json.requiredValue(
                                "response",
                                "MfaChallengeWebAuthnVerifyDto.response",
                            ),
                            "MfaChallengeWebAuthnVerifyDto.response",
                        )
                    ),
                rememberDevice =
                    json.optionalValue("remember_device")?.let { value ->
                        readBoolean(value, "MfaChallengeWebAuthnVerifyDto.remember_device")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaChallengeWebAuthnVerify(challengeToken=<redacted>, response=$response, rememberDevice=$rememberDevice)"
}

/** The OpenAPI schema `IdentityLoginMfaEnrollWebAuthnOptionsDto`. */
internal data class IdentityLoginMfaEnrollWebAuthnOptions(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String,
    /** The sealed enrollment_token from the login `mfa_enrollment` continuation. */
    val enrollmentToken: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("enrollment_token", enrollmentToken)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLoginMfaEnrollWebAuthnOptions =
            IdentityLoginMfaEnrollWebAuthnOptions(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityLoginMfaEnrollWebAuthnOptionsDto.publishable_key",
                        ),
                        "IdentityLoginMfaEnrollWebAuthnOptionsDto.publishable_key",
                    ),
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "IdentityLoginMfaEnrollWebAuthnOptionsDto.enrollment_token",
                        ),
                        "IdentityLoginMfaEnrollWebAuthnOptionsDto.enrollment_token",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLoginMfaEnrollWebAuthnOptions(publishableKey=$publishableKey, enrollmentToken=<redacted>)"
}

/** The OpenAPI schema `MfaWebAuthnEnrollOptionsResponseDto`. */
internal data class MfaWebAuthnEnrollOptionsResponse(
    /**
     * Opaque short-lived (5 min) sealed token carrying the WebAuthn challenge nonce. Must be
     * returned to /mfa/webauthn/enroll/verify exactly.
     */
    val enrollmentToken: String,
    /** `PublicKeyCredentialCreationOptionsJSON` to pass to `navigator.credentials.create()`. */
    val options: WebAuthnCreationOptions,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("enrollment_token", enrollmentToken)

        json.put("options", options.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaWebAuthnEnrollOptionsResponse =
            MfaWebAuthnEnrollOptionsResponse(
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "MfaWebAuthnEnrollOptionsResponseDto.enrollment_token",
                        ),
                        "MfaWebAuthnEnrollOptionsResponseDto.enrollment_token",
                    ),
                options =
                    WebAuthnCreationOptions.fromJson(
                        readObject(
                            json.requiredValue(
                                "options",
                                "MfaWebAuthnEnrollOptionsResponseDto.options",
                            ),
                            "MfaWebAuthnEnrollOptionsResponseDto.options",
                        )
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaWebAuthnEnrollOptionsResponse(enrollmentToken=<redacted>, options=$options)"
}

/** The OpenAPI schema `IdentityLoginMfaEnrollWebAuthnVerifyDto`. */
internal data class IdentityLoginMfaEnrollWebAuthnVerify(
    /** Non-secret publishable key (`pk_…`) naming the Environment this login targets. */
    val publishableKey: String,
    /** The sealed enrollment_token returned by `login/mfa-enroll/webauthn/options`. */
    val enrollmentToken: String,
    /** The PublicKeyCredential JSON returned by `navigator.credentials.create()`. */
    val response: WebAuthnAttestationCredential,
    /** User-facing nickname for the factor (default "Security key"). */
    val label: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("publishable_key", publishableKey)

        json.put("enrollment_token", enrollmentToken)

        json.put("response", response.toJson())

        if (label != null) {
            json.put("label", label)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityLoginMfaEnrollWebAuthnVerify =
            IdentityLoginMfaEnrollWebAuthnVerify(
                publishableKey =
                    readString(
                        json.requiredValue(
                            "publishable_key",
                            "IdentityLoginMfaEnrollWebAuthnVerifyDto.publishable_key",
                        ),
                        "IdentityLoginMfaEnrollWebAuthnVerifyDto.publishable_key",
                    ),
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "IdentityLoginMfaEnrollWebAuthnVerifyDto.enrollment_token",
                        ),
                        "IdentityLoginMfaEnrollWebAuthnVerifyDto.enrollment_token",
                    ),
                response =
                    WebAuthnAttestationCredential.fromJson(
                        readObject(
                            json.requiredValue(
                                "response",
                                "IdentityLoginMfaEnrollWebAuthnVerifyDto.response",
                            ),
                            "IdentityLoginMfaEnrollWebAuthnVerifyDto.response",
                        )
                    ),
                label =
                    json.optionalValue("label")?.let { value ->
                        readString(value, "IdentityLoginMfaEnrollWebAuthnVerifyDto.label")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityLoginMfaEnrollWebAuthnVerify(publishableKey=$publishableKey, enrollmentToken=<redacted>, response=$response, label=$label)"
}

/** The OpenAPI schema `IdentityMfaWebAuthnEnrollOptionsDto`. */
internal data class IdentityMfaWebAuthnEnrollOptions(
    /**
     * What the passkey is for. `second_factor` (the default) adds a second factor. `sign_in` adds a
     * passkey to sign in with only, which is not a second factor: it is created as a discoverable
     * credential that verifies the user, and is accepted wherever the Environment has passkey
     * sign-in on (`passkey_login_enabled`), whatever its MFA rules and allowed factors. A use that
     * is not accepted here is refused, never exchanged for the other.
     */
    val use: Use?
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Use(val rawValue: String) {
        companion object {
            val SECOND_FACTOR: Use = Use("second_factor")
            val SIGN_IN: Use = Use("sign_in")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        if (use != null) {
            json.put("use", use.rawValue)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityMfaWebAuthnEnrollOptions =
            IdentityMfaWebAuthnEnrollOptions(
                use =
                    json.optionalValue("use")?.let { value ->
                        Use(readString(value, "IdentityMfaWebAuthnEnrollOptionsDto.use"))
                    }
            )
    }
}

/** The OpenAPI schema `IdentityMfaWebAuthnEnrollVerifyDto`. */
internal data class IdentityMfaWebAuthnEnrollVerify(
    /**
     * The sealed enrollment_token returned by /mfa/webauthn/enroll/options. Carries the WebAuthn
     * challenge nonce server-side.
     */
    val enrollmentToken: String,
    /**
     * The PublicKeyCredential JSON returned by `navigator.credentials.create()`: id, rawId, type,
     * response { clientDataJSON, attestationObject, transports }, clientExtensionResults.
     */
    val response: WebAuthnAttestationCredential,
    /** User-facing nickname for the factor ("YubiKey 5C", "MacBook passkey"). */
    val label: String,
    /**
     * The language the form asking is shown in, as a language tag (`fr`, `fr-CA`, `pt-BR`). The
     * email this request sends is written in it when the Environment offers it, or offers the
     * language a variety of it reads (`fr-CA` reads `fr`); otherwise in the person's own stored
     * language, then the request's `Accept-Language`, then the Environment's default language, as
     * on the hosted pages. Omitted, the email is written in the person's stored language, else the
     * Environment's default.
     */
    val language: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("enrollment_token", enrollmentToken)

        json.put("response", response.toJson())

        json.put("label", label)

        if (language != null) {
            json.put("language", language)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityMfaWebAuthnEnrollVerify =
            IdentityMfaWebAuthnEnrollVerify(
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "IdentityMfaWebAuthnEnrollVerifyDto.enrollment_token",
                        ),
                        "IdentityMfaWebAuthnEnrollVerifyDto.enrollment_token",
                    ),
                response =
                    WebAuthnAttestationCredential.fromJson(
                        readObject(
                            json.requiredValue(
                                "response",
                                "IdentityMfaWebAuthnEnrollVerifyDto.response",
                            ),
                            "IdentityMfaWebAuthnEnrollVerifyDto.response",
                        )
                    ),
                label =
                    readString(
                        json.requiredValue("label", "IdentityMfaWebAuthnEnrollVerifyDto.label"),
                        "IdentityMfaWebAuthnEnrollVerifyDto.label",
                    ),
                language =
                    json.optionalValue("language")?.let { value ->
                        readString(value, "IdentityMfaWebAuthnEnrollVerifyDto.language")
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityMfaWebAuthnEnrollVerify(enrollmentToken=<redacted>, response=$response, label=$label, language=$language)"
}

/** The OpenAPI schema `MfaStepUpWebAuthnOptionsResponseDto`. */
internal data class MfaStepUpWebAuthnOptionsResponse(
    /** Sealed 5-min token carrying the WebAuthn nonce. Must be returned to /verify exactly. */
    val transitToken: String,
    /**
     * `PublicKeyCredentialRequestOptionsJSON` for `navigator.credentials.get()`, offering the
     * security keys and passkeys bound to this relying party.
     */
    val options: WebAuthnRequestOptions,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("transit_token", transitToken)

        json.put("options", options.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaStepUpWebAuthnOptionsResponse =
            MfaStepUpWebAuthnOptionsResponse(
                transitToken =
                    readString(
                        json.requiredValue(
                            "transit_token",
                            "MfaStepUpWebAuthnOptionsResponseDto.transit_token",
                        ),
                        "MfaStepUpWebAuthnOptionsResponseDto.transit_token",
                    ),
                options =
                    WebAuthnRequestOptions.fromJson(
                        readObject(
                            json.requiredValue(
                                "options",
                                "MfaStepUpWebAuthnOptionsResponseDto.options",
                            ),
                            "MfaStepUpWebAuthnOptionsResponseDto.options",
                        )
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaStepUpWebAuthnOptionsResponse(transitToken=<redacted>, options=$options)"
}

/** The OpenAPI schema `MfaStepUpWebAuthnVerifyDto`. */
internal data class MfaStepUpWebAuthnVerify(
    /**
     * Sealed transit_token from /mfa/step-up/webauthn/options. Carries the WebAuthn challenge nonce
     * server-side.
     */
    val transitToken: String,
    /** The PublicKeyCredential JSON returned by `navigator.credentials.get()`. */
    val response: WebAuthnAssertionCredential,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("transit_token", transitToken)

        json.put("response", response.toJson())

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): MfaStepUpWebAuthnVerify =
            MfaStepUpWebAuthnVerify(
                transitToken =
                    readString(
                        json.requiredValue(
                            "transit_token",
                            "MfaStepUpWebAuthnVerifyDto.transit_token",
                        ),
                        "MfaStepUpWebAuthnVerifyDto.transit_token",
                    ),
                response =
                    WebAuthnAssertionCredential.fromJson(
                        readObject(
                            json.requiredValue("response", "MfaStepUpWebAuthnVerifyDto.response"),
                            "MfaStepUpWebAuthnVerifyDto.response",
                        )
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "MfaStepUpWebAuthnVerify(transitToken=<redacted>, response=$response)"
}

/** The OpenAPI schema `SignupFieldsRefusalDataDto`. */
internal data class SignupFieldsRefusalData(
    /** Every refused field, in the order the Environment lists its fields. */
    val fields: List<SignupFieldProblem>
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put(
            "fields",
            JSONArray().also { array0 ->
                fields.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): SignupFieldsRefusalData =
            SignupFieldsRefusalData(
                fields =
                    readArray(
                            json.requiredValue("fields", "SignupFieldsRefusalDataDto.fields"),
                            "SignupFieldsRefusalDataDto.fields",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                SignupFieldProblem.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "SignupFieldsRefusalDataDto.fields[]",
                                    )
                                )
                            }
                        }
            )
    }
}

/** The OpenAPI schema `CaptchaChallengeParametersDto`. */
internal data class CaptchaChallengeParameters(
    /** Key derivation the browser runs */
    val algorithm: String,
    /** Random nonce, hex */
    val nonce: String,
    /** Random salt, hex */
    val salt: String,
    /** Derivation iterations per attempt */
    val cost: Int,
    /** Derived key length in bytes */
    val keyLength: Int,
    /** Hex prefix the derived key of the solution starts with */
    val keyPrefix: String,
    /** Signature over the expected derived key */
    val keySignature: String,
    /** When the challenge stops verifying, in seconds since the epoch */
    val expiresAt: Long,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("algorithm", algorithm)

        json.put("nonce", nonce)

        json.put("salt", salt)

        json.put("cost", cost)

        json.put("keyLength", keyLength)

        json.put("keyPrefix", keyPrefix)

        json.put("keySignature", keySignature)

        json.put("expiresAt", expiresAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): CaptchaChallengeParameters =
            CaptchaChallengeParameters(
                algorithm =
                    readString(
                        json.requiredValue("algorithm", "CaptchaChallengeParametersDto.algorithm"),
                        "CaptchaChallengeParametersDto.algorithm",
                    ),
                nonce =
                    readString(
                        json.requiredValue("nonce", "CaptchaChallengeParametersDto.nonce"),
                        "CaptchaChallengeParametersDto.nonce",
                    ),
                salt =
                    readString(
                        json.requiredValue("salt", "CaptchaChallengeParametersDto.salt"),
                        "CaptchaChallengeParametersDto.salt",
                    ),
                cost =
                    readInt(
                        json.requiredValue("cost", "CaptchaChallengeParametersDto.cost"),
                        "CaptchaChallengeParametersDto.cost",
                    ),
                keyLength =
                    readInt(
                        json.requiredValue("keyLength", "CaptchaChallengeParametersDto.keyLength"),
                        "CaptchaChallengeParametersDto.keyLength",
                    ),
                keyPrefix =
                    readString(
                        json.requiredValue("keyPrefix", "CaptchaChallengeParametersDto.keyPrefix"),
                        "CaptchaChallengeParametersDto.keyPrefix",
                    ),
                keySignature =
                    readString(
                        json.requiredValue(
                            "keySignature",
                            "CaptchaChallengeParametersDto.keySignature",
                        ),
                        "CaptchaChallengeParametersDto.keySignature",
                    ),
                expiresAt =
                    readLong(
                        json.requiredValue("expiresAt", "CaptchaChallengeParametersDto.expiresAt"),
                        "CaptchaChallengeParametersDto.expiresAt",
                    ),
            )
    }
}

/** The OpenAPI schema `IdentityMfaChallengePromptDto`. */
internal data class IdentityMfaChallengePrompt(
    /**
     * Opaque random token (256-bit, base64url) the client must return verbatim to a factor-verify
     * endpoint. Server stores only its SHA-256 hash.
     */
    val challengeToken: String,
    /**
     * Factors the caller may use to satisfy this challenge. Order is informational — the client
     * picks based on what the identity has and what the user prefers.
     */
    val availableFactors: List<AvailableFactor>,
    /** After this timestamp the challenge is invalid and the client must restart from /login. */
    val expiresAt: String,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class AvailableFactor(val rawValue: String) {
        companion object {
            val TOTP: AvailableFactor = AvailableFactor("totp")
            val WEBAUTHN: AvailableFactor = AvailableFactor("webauthn")
            val EMAIL_OTP: AvailableFactor = AvailableFactor("email_otp")
            val RECOVERY_CODE: AvailableFactor = AvailableFactor("recovery_code")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge_token", challengeToken)

        json.put(
            "available_factors",
            JSONArray().also { array0 ->
                availableFactors.forEach { element0 -> array0.put(element0.rawValue) }
            },
        )

        json.put("expires_at", expiresAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityMfaChallengePrompt =
            IdentityMfaChallengePrompt(
                challengeToken =
                    readString(
                        json.requiredValue(
                            "challenge_token",
                            "IdentityMfaChallengePromptDto.challenge_token",
                        ),
                        "IdentityMfaChallengePromptDto.challenge_token",
                    ),
                availableFactors =
                    readArray(
                            json.requiredValue(
                                "available_factors",
                                "IdentityMfaChallengePromptDto.available_factors",
                            ),
                            "IdentityMfaChallengePromptDto.available_factors",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                AvailableFactor(
                                    readString(
                                        array0.get(index0),
                                        "IdentityMfaChallengePromptDto.available_factors[]",
                                    )
                                )
                            }
                        },
                expiresAt =
                    readString(
                        json.requiredValue(
                            "expires_at",
                            "IdentityMfaChallengePromptDto.expires_at",
                        ),
                        "IdentityMfaChallengePromptDto.expires_at",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityMfaChallengePrompt(challengeToken=<redacted>, availableFactors=$availableFactors, expiresAt=$expiresAt)"
}

/** The OpenAPI schema `IdentityMfaEnrollmentPromptDto`. */
internal data class IdentityMfaEnrollmentPrompt(
    /**
     * Sealed enrollment token — return it verbatim to a `/v1/identity/auth/login/mfa-enroll&#47;*`
     * endpoint to enroll a first factor and complete login. Carries the identity + the primary amr
     * proved at login.
     */
    val enrollmentToken: String,
    /** Factor types the caller may enroll to satisfy MFA. */
    val availableFactors: List<AvailableFactor>,
    val totp: MfaEnrollmentTotp?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class AvailableFactor(val rawValue: String) {
        companion object {
            val TOTP: AvailableFactor = AvailableFactor("totp")
            val WEBAUTHN: AvailableFactor = AvailableFactor("webauthn")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("enrollment_token", enrollmentToken)

        json.put(
            "available_factors",
            JSONArray().also { array0 ->
                availableFactors.forEach { element0 -> array0.put(element0.rawValue) }
            },
        )

        if (totp != null) {
            json.put("totp", totp.toJson())
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityMfaEnrollmentPrompt =
            IdentityMfaEnrollmentPrompt(
                enrollmentToken =
                    readString(
                        json.requiredValue(
                            "enrollment_token",
                            "IdentityMfaEnrollmentPromptDto.enrollment_token",
                        ),
                        "IdentityMfaEnrollmentPromptDto.enrollment_token",
                    ),
                availableFactors =
                    readArray(
                            json.requiredValue(
                                "available_factors",
                                "IdentityMfaEnrollmentPromptDto.available_factors",
                            ),
                            "IdentityMfaEnrollmentPromptDto.available_factors",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                AvailableFactor(
                                    readString(
                                        array0.get(index0),
                                        "IdentityMfaEnrollmentPromptDto.available_factors[]",
                                    )
                                )
                            }
                        },
                totp =
                    json.optionalValue("totp")?.let { value ->
                        MfaEnrollmentTotp.fromJson(
                            readObject(value, "IdentityMfaEnrollmentPromptDto.totp")
                        )
                    },
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityMfaEnrollmentPrompt(enrollmentToken=<redacted>, availableFactors=$availableFactors, totp=$totp)"
}

/** The OpenAPI schema `IdentityProfileCompletionPromptDto`. */
internal data class IdentityProfileCompletionPrompt(
    /**
     * Opaque single-use token that finishes the held sign-in. Return it verbatim to `POST
     * /v1/identity/auth/login/profile`; it stays usable after a refused answer and expires at
     * `expires_at`.
     */
    val completionToken: String,
    /**
     * The required sign-up fields the person has not answered, in the order the Environment lists
     * them, shaped as `signup_fields` of `GET /v1/identity/auth/config`.
     */
    val fields: List<SignupField>,
    /** When the held sign-in lapses; after it, the person signs in again. */
    val expiresAt: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("completion_token", completionToken)

        json.put(
            "fields",
            JSONArray().also { array0 ->
                fields.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("expires_at", expiresAt)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): IdentityProfileCompletionPrompt =
            IdentityProfileCompletionPrompt(
                completionToken =
                    readString(
                        json.requiredValue(
                            "completion_token",
                            "IdentityProfileCompletionPromptDto.completion_token",
                        ),
                        "IdentityProfileCompletionPromptDto.completion_token",
                    ),
                fields =
                    readArray(
                            json.requiredValue(
                                "fields",
                                "IdentityProfileCompletionPromptDto.fields",
                            ),
                            "IdentityProfileCompletionPromptDto.fields",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                SignupField.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "IdentityProfileCompletionPromptDto.fields[]",
                                    )
                                )
                            }
                        },
                expiresAt =
                    readString(
                        json.requiredValue(
                            "expires_at",
                            "IdentityProfileCompletionPromptDto.expires_at",
                        ),
                        "IdentityProfileCompletionPromptDto.expires_at",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "IdentityProfileCompletionPrompt(completionToken=<redacted>, fields=$fields, expiresAt=$expiresAt)"
}

/** The OpenAPI schema `WebAuthnRequestOptionsDto`. */
internal data class WebAuthnRequestOptions(
    /** The relying party id: the domain the credential is bound to. */
    val rpId: String,
    /** The random challenge the authenticator signs, base64url without padding. */
    val challenge: String,
    /**
     * The credentials that may answer. Empty for a passkey sign-in, so the authenticator offers
     * every passkey it holds for the relying party; the person's security keys and passkeys bound
     * to this relying party for a second factor or a step-up.
     */
    val allowCredentials: List<WebAuthnCredentialDescriptor>,
    /** How long the ceremony may take, in milliseconds. */
    val timeout: Int,
    /**
     * Whether the authenticator must verify the person (biometrics or a PIN): `required` for a
     * passkey sign-in, `preferred` otherwise.
     */
    val userVerification: UserVerification,
    /**
     * Which kind of authenticator the client should offer first. Canopy sends none on a request, so
     * the field is absent there, and an empty list on a registration.
     */
    val hints: List<Hint>?,
    /** Extension inputs for the ceremony. Canopy asks for none, so the field is absent. */
    val extensions: JSONObject?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class UserVerification(val rawValue: String) {
        companion object {
            val REQUIRED: UserVerification = UserVerification("required")
            val PREFERRED: UserVerification = UserVerification("preferred")
            val DISCOURAGED: UserVerification = UserVerification("discouraged")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Hint(val rawValue: String) {
        companion object {
            val HYBRID: Hint = Hint("hybrid")
            val SECURITY_KEY: Hint = Hint("security-key")
            val CLIENT_DEVICE: Hint = Hint("client-device")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("rpId", rpId)

        json.put("challenge", challenge)

        json.put(
            "allowCredentials",
            JSONArray().also { array0 ->
                allowCredentials.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("timeout", timeout)

        json.put("userVerification", userVerification.rawValue)

        if (hints != null) {
            json.put(
                "hints",
                JSONArray().also { array0 ->
                    hints.forEach { element0 -> array0.put(element0.rawValue) }
                },
            )
        }

        if (extensions != null) {
            json.put("extensions", extensions)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnRequestOptions =
            WebAuthnRequestOptions(
                rpId =
                    readString(
                        json.requiredValue("rpId", "WebAuthnRequestOptionsDto.rpId"),
                        "WebAuthnRequestOptionsDto.rpId",
                    ),
                challenge =
                    readString(
                        json.requiredValue("challenge", "WebAuthnRequestOptionsDto.challenge"),
                        "WebAuthnRequestOptionsDto.challenge",
                    ),
                allowCredentials =
                    readArray(
                            json.requiredValue(
                                "allowCredentials",
                                "WebAuthnRequestOptionsDto.allowCredentials",
                            ),
                            "WebAuthnRequestOptionsDto.allowCredentials",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                WebAuthnCredentialDescriptor.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "WebAuthnRequestOptionsDto.allowCredentials[]",
                                    )
                                )
                            }
                        },
                timeout =
                    readInt(
                        json.requiredValue("timeout", "WebAuthnRequestOptionsDto.timeout"),
                        "WebAuthnRequestOptionsDto.timeout",
                    ),
                userVerification =
                    UserVerification(
                        readString(
                            json.requiredValue(
                                "userVerification",
                                "WebAuthnRequestOptionsDto.userVerification",
                            ),
                            "WebAuthnRequestOptionsDto.userVerification",
                        )
                    ),
                hints =
                    json.optionalValue("hints")?.let { value ->
                        readArray(value, "WebAuthnRequestOptionsDto.hints").let { array0 ->
                            List(array0.length()) { index0 ->
                                Hint(
                                    readString(
                                        array0.get(index0),
                                        "WebAuthnRequestOptionsDto.hints[]",
                                    )
                                )
                            }
                        }
                    },
                extensions =
                    json.optionalValue("extensions")?.let { value ->
                        readObject(value, "WebAuthnRequestOptionsDto.extensions")
                    },
            )
    }
}

/** The OpenAPI schema `WebAuthnAssertionCredentialDto`. */
internal data class WebAuthnAssertionCredential(
    /** The credential's id, base64url without padding. */
    val id: String,
    /** The credential's raw id, base64url without padding: the same text as `id`. */
    val rawId: String,
    /** The authenticator's assertion. */
    val response: WebAuthnAssertionResponse,
    /**
     * Whether the authenticator is built into the device (`platform`) or separate from it
     * (`cross-platform`), when the platform reports it.
     */
    val authenticatorAttachment: AuthenticatorAttachment?,
    /**
     * The extension outputs the platform reported, as it reported them. Canopy reads none of them.
     */
    val clientExtensionResults: JSONObject?,
    /** Always `public-key`. */
    val type: Type,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class AuthenticatorAttachment(val rawValue: String) {
        companion object {
            val PLATFORM: AuthenticatorAttachment = AuthenticatorAttachment("platform")
            val CROSS_PLATFORM: AuthenticatorAttachment = AuthenticatorAttachment("cross-platform")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Type(val rawValue: String) {
        companion object {
            val PUBLIC_KEY: Type = Type("public-key")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("rawId", rawId)

        json.put("response", response.toJson())

        if (authenticatorAttachment != null) {
            json.put("authenticatorAttachment", authenticatorAttachment.rawValue)
        }

        if (clientExtensionResults != null) {
            json.put("clientExtensionResults", clientExtensionResults)
        }

        json.put("type", type.rawValue)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnAssertionCredential =
            WebAuthnAssertionCredential(
                id =
                    readString(
                        json.requiredValue("id", "WebAuthnAssertionCredentialDto.id"),
                        "WebAuthnAssertionCredentialDto.id",
                    ),
                rawId =
                    readString(
                        json.requiredValue("rawId", "WebAuthnAssertionCredentialDto.rawId"),
                        "WebAuthnAssertionCredentialDto.rawId",
                    ),
                response =
                    WebAuthnAssertionResponse.fromJson(
                        readObject(
                            json.requiredValue(
                                "response",
                                "WebAuthnAssertionCredentialDto.response",
                            ),
                            "WebAuthnAssertionCredentialDto.response",
                        )
                    ),
                authenticatorAttachment =
                    json.optionalValue("authenticatorAttachment")?.let { value ->
                        AuthenticatorAttachment(
                            readString(
                                value,
                                "WebAuthnAssertionCredentialDto.authenticatorAttachment",
                            )
                        )
                    },
                clientExtensionResults =
                    json.optionalValue("clientExtensionResults")?.let { value ->
                        readObject(value, "WebAuthnAssertionCredentialDto.clientExtensionResults")
                    },
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "WebAuthnAssertionCredentialDto.type"),
                            "WebAuthnAssertionCredentialDto.type",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `WebAuthnCredentialDescriptorDto`. */
internal data class WebAuthnCredentialDescriptor(
    /** The credential's id, base64url without padding. */
    val id: String,
    /** Always `public-key`. */
    val type: Type,
    /**
     * How the authenticator holding the credential is reached, when known. Canopy names none today,
     * so the field is absent.
     */
    val transports: List<Transport>?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Type(val rawValue: String) {
        companion object {
            val PUBLIC_KEY: Type = Type("public-key")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Transport(val rawValue: String) {
        companion object {
            val BLE: Transport = Transport("ble")
            val CABLE: Transport = Transport("cable")
            val HYBRID: Transport = Transport("hybrid")
            val INTERNAL: Transport = Transport("internal")
            val NFC: Transport = Transport("nfc")
            val SMART_CARD: Transport = Transport("smart-card")
            val USB: Transport = Transport("usb")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("type", type.rawValue)

        if (transports != null) {
            json.put(
                "transports",
                JSONArray().also { array0 ->
                    transports.forEach { element0 -> array0.put(element0.rawValue) }
                },
            )
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnCredentialDescriptor =
            WebAuthnCredentialDescriptor(
                id =
                    readString(
                        json.requiredValue("id", "WebAuthnCredentialDescriptorDto.id"),
                        "WebAuthnCredentialDescriptorDto.id",
                    ),
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "WebAuthnCredentialDescriptorDto.type"),
                            "WebAuthnCredentialDescriptorDto.type",
                        )
                    ),
                transports =
                    json.optionalValue("transports")?.let { value ->
                        readArray(value, "WebAuthnCredentialDescriptorDto.transports").let { array0
                            ->
                            List(array0.length()) { index0 ->
                                Transport(
                                    readString(
                                        array0.get(index0),
                                        "WebAuthnCredentialDescriptorDto.transports[]",
                                    )
                                )
                            }
                        }
                    },
            )
    }
}

/** The OpenAPI schema `WebAuthnCreationOptionsDto`. */
internal data class WebAuthnCreationOptions(
    /** The random challenge the authenticator signs, base64url without padding. */
    val challenge: String,
    /** The relying party the credential is created for. */
    val rp: WebAuthnRelyingParty,
    /** The person the credential is created for. */
    val user: WebAuthnUserEntity,
    /** The key types the relying party accepts, most preferred first. */
    val pubKeyCredParams: List<WebAuthnCredentialParameters>,
    /** How long the ceremony may take, in milliseconds. */
    val timeout: Int,
    /** The attestation the relying party asks for: always `none`. */
    val attestation: Attestation,
    /**
     * The person's credentials already bound to this relying party, which the authenticator must
     * not register again.
     */
    val excludeCredentials: List<WebAuthnCredentialDescriptor>,
    /** What the authenticator must be able to do. */
    val authenticatorSelection: WebAuthnAuthenticatorSelection,
    /**
     * Extension inputs for the registration: Canopy asks for `credProps`, which reports whether the
     * credential is discoverable.
     */
    val extensions: WebAuthnRegistrationExtensions,
    /**
     * Which kind of authenticator the client should offer first. Canopy sends none on a request, so
     * the field is absent there, and an empty list on a registration.
     */
    val hints: List<Hint>,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Attestation(val rawValue: String) {
        companion object {
            val NONE: Attestation = Attestation("none")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Hint(val rawValue: String) {
        companion object {
            val HYBRID: Hint = Hint("hybrid")
            val SECURITY_KEY: Hint = Hint("security-key")
            val CLIENT_DEVICE: Hint = Hint("client-device")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("challenge", challenge)

        json.put("rp", rp.toJson())

        json.put("user", user.toJson())

        json.put(
            "pubKeyCredParams",
            JSONArray().also { array0 ->
                pubKeyCredParams.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("timeout", timeout)

        json.put("attestation", attestation.rawValue)

        json.put(
            "excludeCredentials",
            JSONArray().also { array0 ->
                excludeCredentials.forEach { element0 -> array0.put(element0.toJson()) }
            },
        )

        json.put("authenticatorSelection", authenticatorSelection.toJson())

        json.put("extensions", extensions.toJson())

        json.put(
            "hints",
            JSONArray().also { array0 ->
                hints.forEach { element0 -> array0.put(element0.rawValue) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnCreationOptions =
            WebAuthnCreationOptions(
                challenge =
                    readString(
                        json.requiredValue("challenge", "WebAuthnCreationOptionsDto.challenge"),
                        "WebAuthnCreationOptionsDto.challenge",
                    ),
                rp =
                    WebAuthnRelyingParty.fromJson(
                        readObject(
                            json.requiredValue("rp", "WebAuthnCreationOptionsDto.rp"),
                            "WebAuthnCreationOptionsDto.rp",
                        )
                    ),
                user =
                    WebAuthnUserEntity.fromJson(
                        readObject(
                            json.requiredValue("user", "WebAuthnCreationOptionsDto.user"),
                            "WebAuthnCreationOptionsDto.user",
                        )
                    ),
                pubKeyCredParams =
                    readArray(
                            json.requiredValue(
                                "pubKeyCredParams",
                                "WebAuthnCreationOptionsDto.pubKeyCredParams",
                            ),
                            "WebAuthnCreationOptionsDto.pubKeyCredParams",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                WebAuthnCredentialParameters.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "WebAuthnCreationOptionsDto.pubKeyCredParams[]",
                                    )
                                )
                            }
                        },
                timeout =
                    readInt(
                        json.requiredValue("timeout", "WebAuthnCreationOptionsDto.timeout"),
                        "WebAuthnCreationOptionsDto.timeout",
                    ),
                attestation =
                    Attestation(
                        readString(
                            json.requiredValue(
                                "attestation",
                                "WebAuthnCreationOptionsDto.attestation",
                            ),
                            "WebAuthnCreationOptionsDto.attestation",
                        )
                    ),
                excludeCredentials =
                    readArray(
                            json.requiredValue(
                                "excludeCredentials",
                                "WebAuthnCreationOptionsDto.excludeCredentials",
                            ),
                            "WebAuthnCreationOptionsDto.excludeCredentials",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                WebAuthnCredentialDescriptor.fromJson(
                                    readObject(
                                        array0.get(index0),
                                        "WebAuthnCreationOptionsDto.excludeCredentials[]",
                                    )
                                )
                            }
                        },
                authenticatorSelection =
                    WebAuthnAuthenticatorSelection.fromJson(
                        readObject(
                            json.requiredValue(
                                "authenticatorSelection",
                                "WebAuthnCreationOptionsDto.authenticatorSelection",
                            ),
                            "WebAuthnCreationOptionsDto.authenticatorSelection",
                        )
                    ),
                extensions =
                    WebAuthnRegistrationExtensions.fromJson(
                        readObject(
                            json.requiredValue(
                                "extensions",
                                "WebAuthnCreationOptionsDto.extensions",
                            ),
                            "WebAuthnCreationOptionsDto.extensions",
                        )
                    ),
                hints =
                    readArray(
                            json.requiredValue("hints", "WebAuthnCreationOptionsDto.hints"),
                            "WebAuthnCreationOptionsDto.hints",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                Hint(
                                    readString(
                                        array0.get(index0),
                                        "WebAuthnCreationOptionsDto.hints[]",
                                    )
                                )
                            }
                        },
            )
    }
}

/** The OpenAPI schema `WebAuthnAttestationCredentialDto`. */
internal data class WebAuthnAttestationCredential(
    /** The credential's id, base64url without padding. */
    val id: String,
    /** The credential's raw id, base64url without padding: the same text as `id`. */
    val rawId: String,
    /** The authenticator's attestation. */
    val response: WebAuthnAttestationResponse,
    /**
     * Whether the authenticator is built into the device (`platform`) or separate from it
     * (`cross-platform`), when the platform reports it.
     */
    val authenticatorAttachment: AuthenticatorAttachment?,
    /**
     * The extension outputs the platform reported, as it reported them. Canopy reads none of them.
     */
    val clientExtensionResults: JSONObject?,
    /** Always `public-key`. */
    val type: Type,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class AuthenticatorAttachment(val rawValue: String) {
        companion object {
            val PLATFORM: AuthenticatorAttachment = AuthenticatorAttachment("platform")
            val CROSS_PLATFORM: AuthenticatorAttachment = AuthenticatorAttachment("cross-platform")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Type(val rawValue: String) {
        companion object {
            val PUBLIC_KEY: Type = Type("public-key")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("rawId", rawId)

        json.put("response", response.toJson())

        if (authenticatorAttachment != null) {
            json.put("authenticatorAttachment", authenticatorAttachment.rawValue)
        }

        if (clientExtensionResults != null) {
            json.put("clientExtensionResults", clientExtensionResults)
        }

        json.put("type", type.rawValue)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnAttestationCredential =
            WebAuthnAttestationCredential(
                id =
                    readString(
                        json.requiredValue("id", "WebAuthnAttestationCredentialDto.id"),
                        "WebAuthnAttestationCredentialDto.id",
                    ),
                rawId =
                    readString(
                        json.requiredValue("rawId", "WebAuthnAttestationCredentialDto.rawId"),
                        "WebAuthnAttestationCredentialDto.rawId",
                    ),
                response =
                    WebAuthnAttestationResponse.fromJson(
                        readObject(
                            json.requiredValue(
                                "response",
                                "WebAuthnAttestationCredentialDto.response",
                            ),
                            "WebAuthnAttestationCredentialDto.response",
                        )
                    ),
                authenticatorAttachment =
                    json.optionalValue("authenticatorAttachment")?.let { value ->
                        AuthenticatorAttachment(
                            readString(
                                value,
                                "WebAuthnAttestationCredentialDto.authenticatorAttachment",
                            )
                        )
                    },
                clientExtensionResults =
                    json.optionalValue("clientExtensionResults")?.let { value ->
                        readObject(value, "WebAuthnAttestationCredentialDto.clientExtensionResults")
                    },
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "WebAuthnAttestationCredentialDto.type"),
                            "WebAuthnAttestationCredentialDto.type",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `WebAuthnAssertionResponseDto`. */
internal data class WebAuthnAssertionResponse(
    /** The client data the authenticator signed over, base64url without padding. */
    val clientDataJSON: String,
    /** The authenticator data, base64url without padding. */
    val authenticatorData: String,
    /** The assertion signature, base64url without padding. */
    val signature: String,
    /**
     * The user handle the credential was created with, base64url without padding. A discoverable
     * credential (a passkey) returns it.
     */
    val userHandle: String?,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("clientDataJSON", clientDataJSON)

        json.put("authenticatorData", authenticatorData)

        json.put("signature", signature)

        if (userHandle != null) {
            json.put("userHandle", userHandle)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnAssertionResponse =
            WebAuthnAssertionResponse(
                clientDataJSON =
                    readString(
                        json.requiredValue(
                            "clientDataJSON",
                            "WebAuthnAssertionResponseDto.clientDataJSON",
                        ),
                        "WebAuthnAssertionResponseDto.clientDataJSON",
                    ),
                authenticatorData =
                    readString(
                        json.requiredValue(
                            "authenticatorData",
                            "WebAuthnAssertionResponseDto.authenticatorData",
                        ),
                        "WebAuthnAssertionResponseDto.authenticatorData",
                    ),
                signature =
                    readString(
                        json.requiredValue("signature", "WebAuthnAssertionResponseDto.signature"),
                        "WebAuthnAssertionResponseDto.signature",
                    ),
                userHandle =
                    json.optionalValue("userHandle")?.let { value ->
                        readString(value, "WebAuthnAssertionResponseDto.userHandle")
                    },
            )
    }
}

/** The OpenAPI schema `WebAuthnRelyingPartyDto`. */
internal data class WebAuthnRelyingParty(
    /** The relying party's name, for the prompt. */
    val name: String,
    /** The relying party id: the domain the credential is bound to. */
    val id: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("name", name)

        json.put("id", id)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnRelyingParty =
            WebAuthnRelyingParty(
                name =
                    readString(
                        json.requiredValue("name", "WebAuthnRelyingPartyDto.name"),
                        "WebAuthnRelyingPartyDto.name",
                    ),
                id =
                    readString(
                        json.requiredValue("id", "WebAuthnRelyingPartyDto.id"),
                        "WebAuthnRelyingPartyDto.id",
                    ),
            )
    }
}

/** The OpenAPI schema `WebAuthnUserEntityDto`. */
internal data class WebAuthnUserEntity(
    /** The person's identity id as bytes, base64url without padding. */
    val id: String,
    /** The person's email address. */
    val name: String,
    /** The person's name, or their email address when they have none. */
    val displayName: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("id", id)

        json.put("name", name)

        json.put("displayName", displayName)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnUserEntity =
            WebAuthnUserEntity(
                id =
                    readString(
                        json.requiredValue("id", "WebAuthnUserEntityDto.id"),
                        "WebAuthnUserEntityDto.id",
                    ),
                name =
                    readString(
                        json.requiredValue("name", "WebAuthnUserEntityDto.name"),
                        "WebAuthnUserEntityDto.name",
                    ),
                displayName =
                    readString(
                        json.requiredValue("displayName", "WebAuthnUserEntityDto.displayName"),
                        "WebAuthnUserEntityDto.displayName",
                    ),
            )
    }
}

/** The OpenAPI schema `WebAuthnCredentialParametersDto`. */
internal data class WebAuthnCredentialParameters(
    /** A COSE algorithm identifier (`-8` EdDSA, `-7` ES256, `-257` RS256). */
    val alg: Int,
    /** Always `public-key`. */
    val type: Type,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Type(val rawValue: String) {
        companion object {
            val PUBLIC_KEY: Type = Type("public-key")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("alg", alg)

        json.put("type", type.rawValue)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnCredentialParameters =
            WebAuthnCredentialParameters(
                alg =
                    readInt(
                        json.requiredValue("alg", "WebAuthnCredentialParametersDto.alg"),
                        "WebAuthnCredentialParametersDto.alg",
                    ),
                type =
                    Type(
                        readString(
                            json.requiredValue("type", "WebAuthnCredentialParametersDto.type"),
                            "WebAuthnCredentialParametersDto.type",
                        )
                    ),
            )
    }
}

/** The OpenAPI schema `WebAuthnAuthenticatorSelectionDto`. */
internal data class WebAuthnAuthenticatorSelection(
    /**
     * Whether the authenticator must verify the person: `required` for a passkey added to sign in
     * with, `preferred` for a second factor.
     */
    val userVerification: UserVerification,
    /**
     * Whether the credential is a discoverable one (a passkey): `required` for a passkey added to
     * sign in with, `preferred` for a second factor.
     */
    val residentKey: ResidentKey,
    /**
     * `true` exactly when `residentKey` is `required`, for authenticators that read only the older
     * member.
     */
    val requireResidentKey: Boolean,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class UserVerification(val rawValue: String) {
        companion object {
            val REQUIRED: UserVerification = UserVerification("required")
            val PREFERRED: UserVerification = UserVerification("preferred")
            val DISCOURAGED: UserVerification = UserVerification("discouraged")
        }
    }

    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class ResidentKey(val rawValue: String) {
        companion object {
            val REQUIRED: ResidentKey = ResidentKey("required")
            val PREFERRED: ResidentKey = ResidentKey("preferred")
            val DISCOURAGED: ResidentKey = ResidentKey("discouraged")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("userVerification", userVerification.rawValue)

        json.put("residentKey", residentKey.rawValue)

        json.put("requireResidentKey", requireResidentKey)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnAuthenticatorSelection =
            WebAuthnAuthenticatorSelection(
                userVerification =
                    UserVerification(
                        readString(
                            json.requiredValue(
                                "userVerification",
                                "WebAuthnAuthenticatorSelectionDto.userVerification",
                            ),
                            "WebAuthnAuthenticatorSelectionDto.userVerification",
                        )
                    ),
                residentKey =
                    ResidentKey(
                        readString(
                            json.requiredValue(
                                "residentKey",
                                "WebAuthnAuthenticatorSelectionDto.residentKey",
                            ),
                            "WebAuthnAuthenticatorSelectionDto.residentKey",
                        )
                    ),
                requireResidentKey =
                    readBoolean(
                        json.requiredValue(
                            "requireResidentKey",
                            "WebAuthnAuthenticatorSelectionDto.requireResidentKey",
                        ),
                        "WebAuthnAuthenticatorSelectionDto.requireResidentKey",
                    ),
            )
    }
}

/** The OpenAPI schema `WebAuthnRegistrationExtensionsDto`. */
internal data class WebAuthnRegistrationExtensions(
    /** Always `true`. */
    val credProps: Boolean
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("credProps", credProps)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnRegistrationExtensions =
            WebAuthnRegistrationExtensions(
                credProps =
                    readBoolean(
                        json.requiredValue(
                            "credProps",
                            "WebAuthnRegistrationExtensionsDto.credProps",
                        ),
                        "WebAuthnRegistrationExtensionsDto.credProps",
                    )
            )
    }
}

/** The OpenAPI schema `WebAuthnAttestationResponseDto`. */
internal data class WebAuthnAttestationResponse(
    /** The client data the authenticator signed over, base64url without padding. */
    val clientDataJSON: String,
    /** The attestation object, base64url without padding. */
    val attestationObject: String,
    /** The authenticator data, base64url without padding. */
    val authenticatorData: String?,
    /** How the new credential's authenticator is reached, when the platform reports it. */
    val transports: List<Transport>?,
    /** The COSE algorithm of the new credential's public key, when the platform reports it. */
    val publicKeyAlgorithm: Int?,
    /**
     * The new credential's public key in SubjectPublicKeyInfo form, base64url without padding, when
     * the platform reports it.
     */
    val publicKey: String?,
) {
    /**
     * An open set of values: those the document names are the constants below, and any other value
     * the API sends still reads, as itself.
     */
    @JvmInline
    value class Transport(val rawValue: String) {
        companion object {
            val BLE: Transport = Transport("ble")
            val CABLE: Transport = Transport("cable")
            val HYBRID: Transport = Transport("hybrid")
            val INTERNAL: Transport = Transport("internal")
            val NFC: Transport = Transport("nfc")
            val SMART_CARD: Transport = Transport("smart-card")
            val USB: Transport = Transport("usb")
        }
    }

    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("clientDataJSON", clientDataJSON)

        json.put("attestationObject", attestationObject)

        if (authenticatorData != null) {
            json.put("authenticatorData", authenticatorData)
        }

        if (transports != null) {
            json.put(
                "transports",
                JSONArray().also { array0 ->
                    transports.forEach { element0 -> array0.put(element0.rawValue) }
                },
            )
        }

        if (publicKeyAlgorithm != null) {
            json.put("publicKeyAlgorithm", publicKeyAlgorithm)
        }

        if (publicKey != null) {
            json.put("publicKey", publicKey)
        }

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): WebAuthnAttestationResponse =
            WebAuthnAttestationResponse(
                clientDataJSON =
                    readString(
                        json.requiredValue(
                            "clientDataJSON",
                            "WebAuthnAttestationResponseDto.clientDataJSON",
                        ),
                        "WebAuthnAttestationResponseDto.clientDataJSON",
                    ),
                attestationObject =
                    readString(
                        json.requiredValue(
                            "attestationObject",
                            "WebAuthnAttestationResponseDto.attestationObject",
                        ),
                        "WebAuthnAttestationResponseDto.attestationObject",
                    ),
                authenticatorData =
                    json.optionalValue("authenticatorData")?.let { value ->
                        readString(value, "WebAuthnAttestationResponseDto.authenticatorData")
                    },
                transports =
                    json.optionalValue("transports")?.let { value ->
                        readArray(value, "WebAuthnAttestationResponseDto.transports").let { array0
                            ->
                            List(array0.length()) { index0 ->
                                Transport(
                                    readString(
                                        array0.get(index0),
                                        "WebAuthnAttestationResponseDto.transports[]",
                                    )
                                )
                            }
                        }
                    },
                publicKeyAlgorithm =
                    json.optionalValue("publicKeyAlgorithm")?.let { value ->
                        readInt(value, "WebAuthnAttestationResponseDto.publicKeyAlgorithm")
                    },
                publicKey =
                    json.optionalValue("publicKey")?.let { value ->
                        readString(value, "WebAuthnAttestationResponseDto.publicKey")
                    },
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

private fun readLong(value: Any, location: String): Long {
    if (value !is Number) {
        throw JSONException("$location is not a number")
    }

    val number = value.toDouble()

    if (number % 1.0 != 0.0 || number < Long.MIN_VALUE || number > Long.MAX_VALUE) {
        throw JSONException("$location is not an integer")
    }

    return value.toLong()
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
