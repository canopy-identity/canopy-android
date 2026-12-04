// GENERATED FILE: do not edit.
//
// Produced by `./gradlew :tools:generate` from Canopy's published OpenAPI document, for the
// schemas listed in tools/sources.json. Edit the API, not this file:
// `./gradlew :tools:generate --args=--check` fails when it is stale, so a hand edit is
// reverted by the next run.
//
// Source: https://canopy-io.com/openapi/portal.json

package com.canopyio.generated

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

/** The OpenAPI schema `PageMetaDto`. */
internal data class PageMeta(
    /** Current page number (1-based) */
    val page: Int,
    /** Items per page */
    val take: Int,
    /** Total number of items matching the query */
    val itemCount: Int,
    /** Total number of pages */
    val pageCount: Int,
    /** Whether a previous page exists */
    val hasPreviousPage: Boolean,
    /** Whether a next page exists */
    val hasNextPage: Boolean,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("page", page)

        json.put("take", take)

        json.put("item_count", itemCount)

        json.put("page_count", pageCount)

        json.put("has_previous_page", hasPreviousPage)

        json.put("has_next_page", hasNextPage)

        return json
    }

    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): PageMeta =
            PageMeta(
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

/** The OpenAPI schema `ErrorResponseDto`. */
internal data class ErrorResponse(val error: ApiErrorBody) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("error", error.toJson())

        return json
    }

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

private fun readBoolean(value: Any, location: String): Boolean {
    if (value !is Boolean) {
        throw JSONException("$location is not a boolean")
    }

    return value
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
