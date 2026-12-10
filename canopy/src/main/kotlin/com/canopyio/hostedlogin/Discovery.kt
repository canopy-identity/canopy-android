package com.canopyio.hostedlogin

import com.canopyio.CanopyError
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpTransport
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import org.json.JSONException
import org.json.JSONObject

/**
 * The part of an issuer's OpenID Connect discovery document the client uses. Read loosely rather
 * than as the published `OpenIdConfigurationResponse`, which requires every one of its eighteen
 * fields: only these five are needed, and an issuer that does not offer revocation or an
 * end-session endpoint can still sign a person in.
 */
internal class Discovery(
    val issuer: String,
    val authorizationEndpoint: String,
    val tokenEndpoint: String,
    val revocationEndpoint: String?,
    val endSessionEndpoint: String?,
) {
    companion object {
        fun fromJson(json: JSONObject): Discovery =
            Discovery(
                issuer = required(json, "issuer"),
                authorizationEndpoint = required(json, "authorization_endpoint"),
                tokenEndpoint = required(json, "token_endpoint"),
                revocationEndpoint = optional(json, "revocation_endpoint"),
                endSessionEndpoint = optional(json, "end_session_endpoint"),
            )

        private fun required(json: JSONObject, key: String): String =
            optional(json, key) ?: throw JSONException("$key is missing")

        private fun optional(json: JSONObject, key: String): String? {
            if (json.isNull(key)) {
                return null
            }

            return json.get(key) as? String ?: throw JSONException("$key is not a string")
        }
    }
}

/**
 * The issuer's discovery document, read once and held for the client's life. A read that fails is
 * not held, so the next call tries again. Used only on the session's dispatcher.
 */
internal class DiscoveryCache(
    private val issuer: String,
    private val transport: HttpTransport,
    private val scope: CoroutineScope,
) {
    private var reading: Deferred<Discovery>? = null

    suspend fun document(): Discovery {
        reading?.let {
            return it.await()
        }

        val task = scope.async { read() }

        reading = task

        try {
            return task.await()
        } catch (error: Throwable) {
            if (reading === task) {
                reading = null
            }

            throw error
        }
    }

    private suspend fun read(): Discovery {
        val url = "$issuer/.well-known/openid-configuration"

        if (!url.startsWith("https://") && !url.startsWith("http://")) {
            throw CanopyError.clientRefusal("invalid_issuer", "$issuer is not a URL.")
        }

        val response = HttpReading.send(HttpRequest("GET", url), transport)

        if (!response.isSuccess) {
            throw CanopyError.Refused(
                "invalid_issuer",
                "$url answered ${response.status}. Check the issuer.",
                response.status,
                null,
                null,
            )
        }

        val discovery = HttpReading.decode(response, url) { Discovery.fromJson(it) }

        // OpenID Connect Discovery 4.3: the document must name the issuer it was fetched for, or
        // its endpoints belong to someone else.
        if (discovery.issuer != issuer) {
            throw CanopyError.clientRefusal(
                "invalid_issuer",
                "The discovery document names ${discovery.issuer}, not $issuer.",
            )
        }

        return discovery
    }
}
