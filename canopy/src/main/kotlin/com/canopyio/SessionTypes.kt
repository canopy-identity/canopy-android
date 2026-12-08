package com.canopyio

import com.canopyio.support.Json
import com.canopyio.support.stringList

/**
 * The claims of the signed-in person's ID token. The claims present depend on the scopes asked for;
 * the common ones are properties, and [get] reads any other, such as the Environment's custom
 * claims.
 */
public class IdTokenClaims internal constructor(internal val values: Map<String, Any?>) {
    /** The identity's id: the stable user identifier. */
    public val subject: String
        get() = values["sub"] as? String ?: ""

    /** The issuer: the Environment's issuer, or your custom auth domain. */
    public val issuer: String
        get() = values["iss"] as? String ?: ""

    /** With the `email` scope. */
    public val email: String?
        get() = values["email"] as? String

    /** With the `email` scope. */
    public val emailVerified: Boolean?
        get() = values["email_verified"] as? Boolean

    /** With the `profile` scope. */
    public val name: String?
        get() = values["name"] as? String

    /** The organization the session is inside, when the Environment's organizations are on. */
    public val organizationId: String?
        get() = values["org_id"] as? String

    /** The person's roles in that organization, by name. */
    public val organizationRoles: List<String>?
        get() = values["org_roles"].stringList()

    /**
     * How the sign-in was proven: `pwd`, `otp`, `sso`, `hwk` for a passkey, plus `mfa` once a
     * second factor was verified.
     */
    public val authenticationMethods: List<String>?
        get() = values["amr"].stringList()

    /**
     * The claim `name`, for claims the properties above do not name: a `String`, a `Boolean`, a
     * `Long` (a whole number), a `Double` (any other number), a `List<Any?>`, a `Map<String,
     * Any?>`, or `null` when the token does not carry it.
     */
    public operator fun get(name: String): Any? = values[name]

    /** Every claim, as [get] reads them. */
    public fun toMap(): Map<String, Any?> = values

    override fun equals(other: Any?): Boolean = other is IdTokenClaims && other.values == values

    override fun hashCode(): Int = values.hashCode()

    override fun toString(): String = "IdTokenClaims(${Json.write(values)})"
}

/**
 * The claims of the current access token, read for display and gating only: the app cannot check
 * the token's signature, and your API must verify every token it receives.
 */
public class AccessTokenClaims internal constructor(internal val values: Map<String, Any?>) {
    /** The identity's id. */
    public val subject: String
        get() = values["sub"] as? String ?: ""

    /** With the `permissions` scope: the keys the person holds anywhere in the Environment. */
    public val permissions: List<String>?
        get() = values["permissions"].stringList()

    /**
     * True when [permissions] did not all fit on the token, so a key missing from it is unknown.
     */
    public val permissionsOverflow: Boolean
        get() = values["permissions_overflow"] as? Boolean ?: false

    /** The organization the session is inside. */
    public val organizationId: String?
        get() = values["org_id"] as? String

    /** The person's roles in that organization, by name. */
    public val organizationRoles: List<String>?
        get() = values["org_roles"].stringList()

    /** With the `permissions` scope, inside an organization: what the person holds there. */
    public val organizationPermissions: List<String>?
        get() = values["org_permissions"].stringList()

    /** True when [organizationPermissions] did not all fit on the token. */
    public val organizationPermissionsOverflow: Boolean
        get() = values["org_permissions_overflow"] as? Boolean ?: false

    /** The claim `name`, read as [IdTokenClaims.get] reads one. */
    public operator fun get(name: String): Any? = values[name]

    /** Every claim, as [get] reads them. */
    public fun toMap(): Map<String, Any?> = values

    override fun equals(other: Any?): Boolean = other is AccessTokenClaims && other.values == values

    override fun hashCode(): Int = values.hashCode()

    override fun toString(): String = "AccessTokenClaims(${Json.write(values)})"
}

/**
 * The session as an app renders it. Read it with [CanopyClient.getSnapshot], and again each time
 * [CanopyClient.changes] emits.
 */
public data class SessionSnapshot(
    /** Where the session stands. */
    val status: Status,
    /** The ID token's claims while signed in, else `null`. */
    val claims: IdTokenClaims?,
    /**
     * The signed-in person while signed in through the Direct API ([CanopyDirectClient]), else
     * `null`. A Hosted Login session names the person in [claims] instead.
     */
    val identity: DirectIdentity?,
    /**
     * Why the last sign-in failed or the session ended on its own, or `null`.
     * [CanopyError.needsSignIn] means show your sign-in button.
     */
    val error: CanopyError?,
) {
    /** Where the session stands. */
    public enum class Status {
        /**
         * The stored session has not been read yet: until [CanopyClient.restoreSession] or the
         * first call that needs a token, or a sign-in, settles it. For [CanopyDirectClient], until
         * [CanopyDirectClient.start] has traded the stored refresh token.
         */
        LOADING,

        /** Tokens are held. */
        SIGNED_IN,

        /** Nobody is signed in. */
        SIGNED_OUT,
    }
}

/** One question about the signed-in person's own permission. */
public data class PermissionCheck(
    /** The permission key, for example `deals.read`. */
    val permission: String,
    /**
     * The node to ask at, walking its ancestors. Without one, the question is whether the person
     * holds the permission anywhere in the Environment.
     */
    val nodeId: String? = null,
)

/**
 * What the client knows about one check. Show a gated control only on [Allowed]: [Loading] and
 * [Error] hide it, so nothing appears that the person cannot use.
 */
public sealed class PermissionState {
    /** No answer yet. */
    public data object Loading : PermissionState()

    /** The person holds the permission. */
    public data object Allowed : PermissionState()

    /**
     * The person does not: the API's denial reason, `not_in_token` when the token's own list said
     * so, or `signed_out`.
     */
    public data class Denied(
        /** Why, when the answer says. */
        val reason: String?
    ) : PermissionState()

    /** The check failed. It is asked again by the first call after its wait. */
    public data class Error(
        /** The failure. */
        val error: CanopyError
    ) : PermissionState()
}

/** An organization the signed-in person belongs to, as the API names it. */
public data class Organization(
    /** The organization's id: what [SignInOptions.organization] takes to switch into it. */
    val id: String,
    /** Its name. */
    val name: String,
    /** Its slug. */
    val slug: String,
    /** The roles the person holds at the organization, in effect now. */
    val roles: List<Role>,
    /** A role held here manages the organization itself. */
    val administers: Boolean,
    /** The person administers something inside the organization. */
    val portalAccess: Boolean,
) {
    /** A role the person holds at the organization. */
    public data class Role(
        /** The role's id. */
        val id: String,
        /** The role's name. */
        val name: String,
    )
}

/** What the client knows about the person's organizations now. */
public sealed class OrganizationsState {
    /** Not read yet. */
    public data object Loading : OrganizationsState()

    /** Read and held. */
    public data class Loaded(
        /** The organizations, by name. */
        val organizations: List<Organization>
    ) : OrganizationsState()

    /** The read failed. It is asked again by the first call after its wait. */
    public data class Error(
        /** The failure. */
        val error: CanopyError
    ) : OrganizationsState()
}
