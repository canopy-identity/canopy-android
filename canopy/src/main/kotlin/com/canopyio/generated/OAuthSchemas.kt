// GENERATED FILE: do not edit.
//
// Produced by `./gradlew :tools:generate` from Canopy's published OpenAPI document, for the
// schemas listed in tools/sources.json and every schema they refer to. Edit the API, not this
// file: `./gradlew :tools:generate --args=--check` fails when it is stale, so a hand edit is
// reverted by the next run.
//
// Source: https://canopy-io.com/openapi/oauth.json

package com.canopyio.generated

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** The OpenAPI schema `OpenIdConfigurationResponseDto`. */
internal data class OpenIdConfigurationResponse(
    val issuer: String,
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
    val userinfoEndpoint: String,
    val jwksUri: String,
    val revocationEndpoint: String,
    val endSessionEndpoint: String,
    val backchannelLogoutSupported: Boolean,
    val backchannelLogoutSessionSupported: Boolean,
    val responseTypesSupported: List<String>,
    val grantTypesSupported: List<String>,
    val subjectTypesSupported: List<String>,
    val idTokenSigningAlgValuesSupported: List<String>,
    val scopesSupported: List<String>,
    val codeChallengeMethodsSupported: List<String>,
    /**
     * How a caller authenticates at the token endpoint. `private_key_jwt` is an AI agent's client
     * assertion, signed by one of its key credentials; an OAuth client uses a secret method, or
     * `none` when it is public.
     */
    val tokenEndpointAuthMethodsSupported: List<String>,
    /** The algorithms a `private_key_jwt` client assertion may be signed with. */
    val tokenEndpointAuthSigningAlgValuesSupported: List<String>,
    val revocationEndpointAuthMethodsSupported: List<String>,
    /**
     * The languages the hosted pages are written in, which `ui_locales` on the authorization
     * endpoint may name.
     */
    val uiLocalesSupported: List<String>,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("issuer", issuer)

        json.put("authorization_endpoint", authorizationEndpoint)

        json.put("token_endpoint", tokenEndpoint)

        json.put("userinfo_endpoint", userinfoEndpoint)

        json.put("jwks_uri", jwksUri)

        json.put("revocation_endpoint", revocationEndpoint)

        json.put("end_session_endpoint", endSessionEndpoint)

        json.put("backchannel_logout_supported", backchannelLogoutSupported)

        json.put("backchannel_logout_session_supported", backchannelLogoutSessionSupported)

        json.put(
            "response_types_supported",
            JSONArray().also { array0 ->
                responseTypesSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "grant_types_supported",
            JSONArray().also { array0 ->
                grantTypesSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "subject_types_supported",
            JSONArray().also { array0 ->
                subjectTypesSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "id_token_signing_alg_values_supported",
            JSONArray().also { array0 ->
                idTokenSigningAlgValuesSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "scopes_supported",
            JSONArray().also { array0 ->
                scopesSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "code_challenge_methods_supported",
            JSONArray().also { array0 ->
                codeChallengeMethodsSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "token_endpoint_auth_methods_supported",
            JSONArray().also { array0 ->
                tokenEndpointAuthMethodsSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "token_endpoint_auth_signing_alg_values_supported",
            JSONArray().also { array0 ->
                tokenEndpointAuthSigningAlgValuesSupported.forEach { element0 ->
                    array0.put(element0)
                }
            },
        )

        json.put(
            "revocation_endpoint_auth_methods_supported",
            JSONArray().also { array0 ->
                revocationEndpointAuthMethodsSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        json.put(
            "ui_locales_supported",
            JSONArray().also { array0 ->
                uiLocalesSupported.forEach { element0 -> array0.put(element0) }
            },
        )

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): OpenIdConfigurationResponse =
            OpenIdConfigurationResponse(
                issuer =
                    readString(
                        json.requiredValue("issuer", "OpenIdConfigurationResponseDto.issuer"),
                        "OpenIdConfigurationResponseDto.issuer",
                    ),
                authorizationEndpoint =
                    readString(
                        json.requiredValue(
                            "authorization_endpoint",
                            "OpenIdConfigurationResponseDto.authorization_endpoint",
                        ),
                        "OpenIdConfigurationResponseDto.authorization_endpoint",
                    ),
                tokenEndpoint =
                    readString(
                        json.requiredValue(
                            "token_endpoint",
                            "OpenIdConfigurationResponseDto.token_endpoint",
                        ),
                        "OpenIdConfigurationResponseDto.token_endpoint",
                    ),
                userinfoEndpoint =
                    readString(
                        json.requiredValue(
                            "userinfo_endpoint",
                            "OpenIdConfigurationResponseDto.userinfo_endpoint",
                        ),
                        "OpenIdConfigurationResponseDto.userinfo_endpoint",
                    ),
                jwksUri =
                    readString(
                        json.requiredValue("jwks_uri", "OpenIdConfigurationResponseDto.jwks_uri"),
                        "OpenIdConfigurationResponseDto.jwks_uri",
                    ),
                revocationEndpoint =
                    readString(
                        json.requiredValue(
                            "revocation_endpoint",
                            "OpenIdConfigurationResponseDto.revocation_endpoint",
                        ),
                        "OpenIdConfigurationResponseDto.revocation_endpoint",
                    ),
                endSessionEndpoint =
                    readString(
                        json.requiredValue(
                            "end_session_endpoint",
                            "OpenIdConfigurationResponseDto.end_session_endpoint",
                        ),
                        "OpenIdConfigurationResponseDto.end_session_endpoint",
                    ),
                backchannelLogoutSupported =
                    readBoolean(
                        json.requiredValue(
                            "backchannel_logout_supported",
                            "OpenIdConfigurationResponseDto.backchannel_logout_supported",
                        ),
                        "OpenIdConfigurationResponseDto.backchannel_logout_supported",
                    ),
                backchannelLogoutSessionSupported =
                    readBoolean(
                        json.requiredValue(
                            "backchannel_logout_session_supported",
                            "OpenIdConfigurationResponseDto.backchannel_logout_session_supported",
                        ),
                        "OpenIdConfigurationResponseDto.backchannel_logout_session_supported",
                    ),
                responseTypesSupported =
                    readArray(
                            json.requiredValue(
                                "response_types_supported",
                                "OpenIdConfigurationResponseDto.response_types_supported",
                            ),
                            "OpenIdConfigurationResponseDto.response_types_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.response_types_supported[]",
                                )
                            }
                        },
                grantTypesSupported =
                    readArray(
                            json.requiredValue(
                                "grant_types_supported",
                                "OpenIdConfigurationResponseDto.grant_types_supported",
                            ),
                            "OpenIdConfigurationResponseDto.grant_types_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.grant_types_supported[]",
                                )
                            }
                        },
                subjectTypesSupported =
                    readArray(
                            json.requiredValue(
                                "subject_types_supported",
                                "OpenIdConfigurationResponseDto.subject_types_supported",
                            ),
                            "OpenIdConfigurationResponseDto.subject_types_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.subject_types_supported[]",
                                )
                            }
                        },
                idTokenSigningAlgValuesSupported =
                    readArray(
                            json.requiredValue(
                                "id_token_signing_alg_values_supported",
                                "OpenIdConfigurationResponseDto.id_token_signing_alg_values_supported",
                            ),
                            "OpenIdConfigurationResponseDto.id_token_signing_alg_values_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.id_token_signing_alg_values_supported[]",
                                )
                            }
                        },
                scopesSupported =
                    readArray(
                            json.requiredValue(
                                "scopes_supported",
                                "OpenIdConfigurationResponseDto.scopes_supported",
                            ),
                            "OpenIdConfigurationResponseDto.scopes_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.scopes_supported[]",
                                )
                            }
                        },
                codeChallengeMethodsSupported =
                    readArray(
                            json.requiredValue(
                                "code_challenge_methods_supported",
                                "OpenIdConfigurationResponseDto.code_challenge_methods_supported",
                            ),
                            "OpenIdConfigurationResponseDto.code_challenge_methods_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.code_challenge_methods_supported[]",
                                )
                            }
                        },
                tokenEndpointAuthMethodsSupported =
                    readArray(
                            json.requiredValue(
                                "token_endpoint_auth_methods_supported",
                                "OpenIdConfigurationResponseDto.token_endpoint_auth_methods_supported",
                            ),
                            "OpenIdConfigurationResponseDto.token_endpoint_auth_methods_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.token_endpoint_auth_methods_supported[]",
                                )
                            }
                        },
                tokenEndpointAuthSigningAlgValuesSupported =
                    readArray(
                            json.requiredValue(
                                "token_endpoint_auth_signing_alg_values_supported",
                                "OpenIdConfigurationResponseDto.token_endpoint_auth_signing_alg_values_supported",
                            ),
                            "OpenIdConfigurationResponseDto.token_endpoint_auth_signing_alg_values_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.token_endpoint_auth_signing_alg_values_supported[]",
                                )
                            }
                        },
                revocationEndpointAuthMethodsSupported =
                    readArray(
                            json.requiredValue(
                                "revocation_endpoint_auth_methods_supported",
                                "OpenIdConfigurationResponseDto.revocation_endpoint_auth_methods_supported",
                            ),
                            "OpenIdConfigurationResponseDto.revocation_endpoint_auth_methods_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.revocation_endpoint_auth_methods_supported[]",
                                )
                            }
                        },
                uiLocalesSupported =
                    readArray(
                            json.requiredValue(
                                "ui_locales_supported",
                                "OpenIdConfigurationResponseDto.ui_locales_supported",
                            ),
                            "OpenIdConfigurationResponseDto.ui_locales_supported",
                        )
                        .let { array0 ->
                            List(array0.length()) { index0 ->
                                readString(
                                    array0.get(index0),
                                    "OpenIdConfigurationResponseDto.ui_locales_supported[]",
                                )
                            }
                        },
            )
    }
}

/** The OpenAPI schema `OAuthTokenResponseDto`. */
internal data class OAuthTokenResponse(
    /** Access token (RS256 JWT) */
    val accessToken: String,
    /** OpenID Connect ID token. Issued on the `authorization_code` grant only. */
    val idToken: String?,
    val tokenType: String,
    /** Access token lifetime in seconds */
    val expiresIn: Int,
    /**
     * Refresh token. Rotates on every use: the one presented stops working. Not issued on the
     * `client_credentials` grant or a token exchange.
     */
    val refreshToken: String?,
    /**
     * The type of token issued, on a token exchange only (RFC 8693): always
     * `urn:ietf:params:oauth:token-type:access_token`.
     */
    val issuedTokenType: String?,
    /**
     * The scopes the tokens were granted, space-separated (RFC 6749 §5.1). On a refresh it can be
     * narrower than the original grant: a scope taken off the client since is not carried into the
     * new pair.
     */
    val scope: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("access_token", accessToken)

        if (idToken != null) {
            json.put("id_token", idToken)
        }

        json.put("token_type", tokenType)

        json.put("expires_in", expiresIn)

        if (refreshToken != null) {
            json.put("refresh_token", refreshToken)
        }

        if (issuedTokenType != null) {
            json.put("issued_token_type", issuedTokenType)
        }

        json.put("scope", scope)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): OAuthTokenResponse =
            OAuthTokenResponse(
                accessToken =
                    readString(
                        json.requiredValue("access_token", "OAuthTokenResponseDto.access_token"),
                        "OAuthTokenResponseDto.access_token",
                    ),
                idToken =
                    json.optionalValue("id_token")?.let { value ->
                        readString(value, "OAuthTokenResponseDto.id_token")
                    },
                tokenType =
                    readString(
                        json.requiredValue("token_type", "OAuthTokenResponseDto.token_type"),
                        "OAuthTokenResponseDto.token_type",
                    ),
                expiresIn =
                    readInt(
                        json.requiredValue("expires_in", "OAuthTokenResponseDto.expires_in"),
                        "OAuthTokenResponseDto.expires_in",
                    ),
                refreshToken =
                    json.optionalValue("refresh_token")?.let { value ->
                        readString(value, "OAuthTokenResponseDto.refresh_token")
                    },
                issuedTokenType =
                    json.optionalValue("issued_token_type")?.let { value ->
                        readString(value, "OAuthTokenResponseDto.issued_token_type")
                    },
                scope =
                    readString(
                        json.requiredValue("scope", "OAuthTokenResponseDto.scope"),
                        "OAuthTokenResponseDto.scope",
                    ),
            )
    }

    /** This value with its secrets redacted, so a log of it holds none. */
    override fun toString(): String =
        "OAuthTokenResponse(accessToken=<redacted>, idToken=${if (idToken == null) "null" else "<redacted>"}, tokenType=$tokenType, expiresIn=$expiresIn, refreshToken=${if (refreshToken == null) "null" else "<redacted>"}, issuedTokenType=$issuedTokenType, scope=$scope)"
}

/** The OpenAPI schema `OAuthErrorResponseDto`. */
internal data class OAuthErrorResponse(
    val error: String,
    val errorDescription: String,
) {
    /** This value as the JSON object the API reads and writes. */
    fun toJson(): JSONObject {
        val json = JSONObject()

        json.put("error", error)

        json.put("error_description", errorDescription)

        return json
    }

    /** Reading the value from the JSON object the API sends. */
    companion object {
        /** Reads the JSON object the API sends; throws `JSONException` if it does not match. */
        fun fromJson(json: JSONObject): OAuthErrorResponse =
            OAuthErrorResponse(
                error =
                    readString(
                        json.requiredValue("error", "OAuthErrorResponseDto.error"),
                        "OAuthErrorResponseDto.error",
                    ),
                errorDescription =
                    readString(
                        json.requiredValue(
                            "error_description",
                            "OAuthErrorResponseDto.error_description",
                        ),
                        "OAuthErrorResponseDto.error_description",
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

private fun readArray(value: Any, location: String): JSONArray {
    if (value !is JSONArray) {
        throw JSONException("$location is not an array")
    }

    return value
}
