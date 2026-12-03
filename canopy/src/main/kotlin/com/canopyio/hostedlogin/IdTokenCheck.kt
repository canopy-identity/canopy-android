package com.canopyio.hostedlogin

import com.canopyio.CanopyError
import com.canopyio.support.Base64Url
import com.canopyio.support.Jwt
import com.canopyio.support.RandomSource

/**
 * Checking an ID token received straight from the token endpoint.
 *
 * The signature is not checked: OpenID Connect Core 3.1.3.7 lets a client skip it for a token it
 * received directly from the token endpoint over TLS, which is the only way this SDK receives one.
 * Everything that ties the token to this sign-in is checked: the issuer, the audience, the nonce
 * this sign-in sent, and that it has not expired. A backend verifying a token it was handed
 * verifies the signature too.
 */
internal object IdTokenCheck {
    /**
     * The token's claims, or an `invalid_token` refusal naming the check it failed. `nonce` is
     * `null` for an ID token a refresh returned, which answers no sign-in of its own. `now` is in
     * milliseconds since the epoch.
     */
    fun check(
        token: String,
        issuer: String,
        clientId: String,
        nonce: String?,
        now: Long,
    ): Map<String, Any?> {
        val claims = Jwt.claims(token)
        val audiences =
            when (val audience = claims["aud"]) {
                is String -> listOf(audience)
                is List<*> -> audience.filterIsInstance<String>()
                else -> emptyList()
            }
        val named = claims["iss"] as? String

        if (named != issuer) {
            throw CanopyError.clientRefusal(
                "invalid_token",
                "The ID token's issuer is ${named ?: "missing"}, not $issuer.",
            )
        }

        if (clientId !in audiences) {
            throw CanopyError.clientRefusal(
                "invalid_token",
                "The ID token was not issued to this client.",
            )
        }

        if (nonce != null && claims["nonce"] != nonce) {
            throw CanopyError.clientRefusal(
                "invalid_token",
                "The ID token answers another sign-in: its nonce does not match.",
            )
        }

        // In whole seconds, as a JWT's times are: an expiry equal to the clock has passed.
        val expiry = (claims["exp"] as? Number)?.toDouble()

        if (expiry == null || expiry <= Math.floorDiv(now, 1000L).toDouble()) {
            throw CanopyError.clientRefusal("invalid_token", "The ID token has expired.")
        }

        return claims
    }
}

/** A PKCE pair (RFC 7636), S256 only: Canopy refuses `plain`. */
internal class Pkce(random: RandomSource) {
    val verifier: String = random.randomString()
    val challenge: String = Base64Url.sha256(verifier)
}
