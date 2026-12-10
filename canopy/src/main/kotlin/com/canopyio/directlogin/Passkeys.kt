package com.canopyio.directlogin

import com.canopyio.CanopyError
import com.canopyio.generated.WebAuthnAssertionCredential
import com.canopyio.generated.WebAuthnAttestationCredential
import com.canopyio.support.Base64Url
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * The platform's authenticator, as the client asks it for a passkey or a security key: a WebAuthn
 * ceremony between the request that answers the options and the request that sends the credential
 * back.
 *
 * Both sides cross this boundary as WebAuthn JSON, binary values as base64url text, which is the
 * shape Android's Credential Manager takes (`requestJson`) and gives back (the credential's
 * `toJSON()`). A refusal throws [PasskeyRefusal]. The system's is [SystemPasskeyAuthenticator]; a
 * test stands in its own.
 */
internal interface PasskeyAuthenticator {
    /** Prove a key the person holds (`navigator.credentials.get`). */
    suspend fun assert(requestJson: String): String

    /** Create a key (`navigator.credentials.create`). */
    suspend fun register(requestJson: String): String
}

/** How the platform's authenticator refused a ceremony. */
internal class PasskeyRefusal(val reason: Reason) : Exception(reason.name) {
    enum class Reason {
        /** The person dismissed the prompt. */
        CANCELLED,

        /** No key on the device answers the options. */
        NO_CREDENTIAL,

        /** The platform cannot run the ceremony. */
        NOT_SUPPORTED,
    }

    /** The error the call fails with: nothing was sent after the refusal. */
    val error: CanopyError
        get() =
            when (reason) {
                Reason.CANCELLED ->
                    CanopyError.clientRefusal(
                        "passkey_cancelled",
                        "The passkey prompt was dismissed.",
                    )
                Reason.NO_CREDENTIAL ->
                    CanopyError.clientRefusal(
                        "passkey_cancelled",
                        "No passkey or security key on this device answers.",
                    )
                Reason.NOT_SUPPORTED ->
                    CanopyError.clientRefusal(
                        "passkey_failed",
                        "This device cannot use a passkey here.",
                    )
            }
}

/** Between the API's options and answers and the authenticator's JSON. */
internal object PasskeyCodec {
    /**
     * Request options as the authenticator takes them: the API's, without `hints`, which not every
     * platform takes. A binary value that is not base64url makes the answer unreadable.
     */
    fun assertionRequest(options: JSONObject, url: String): String {
        val request = JSONObject(options.toString())

        request.remove("hints")
        base64Url(request.opt("challenge"), "challenge", url)
        descriptors(request.optJSONArray("allowCredentials"), url)

        return request.toString()
    }

    /** Creation options as the authenticator takes them, as [assertionRequest] makes them. */
    fun registrationRequest(options: JSONObject, url: String): String {
        val request = JSONObject(options.toString())

        request.remove("hints")
        base64Url(request.opt("challenge"), "challenge", url)
        base64Url(request.optJSONObject("user")?.opt("id"), "user.id", url)
        descriptors(request.optJSONArray("excludeCredentials"), url)

        return request.toString()
    }

    /** The assertion the authenticator gave, as the API takes it. */
    fun assertion(json: String): WebAuthnAssertionCredential =
        read(json) { WebAuthnAssertionCredential.fromJson(it) }

    /** The registration the authenticator gave, as the API takes it. */
    fun registration(json: String): WebAuthnAttestationCredential =
        read(json) { WebAuthnAttestationCredential.fromJson(it) }

    private fun <T> read(json: String, decode: (JSONObject) -> T): T =
        try {
            decode(JSONObject(json))
        } catch (_: JSONException) {
            throw CanopyError.clientRefusal(
                "passkey_failed",
                "The authenticator's credential could not be read.",
            )
        }

    private fun descriptors(list: JSONArray?, url: String) {
        if (list == null) {
            return
        }

        for (index in 0 until list.length()) {
            base64Url(list.optJSONObject(index)?.opt("id"), "credential id", url)
        }
    }

    private fun base64Url(value: Any?, name: String, url: String) {
        if (value !is String || Base64Url.decode(value) == null) {
            throw CanopyError.Unreachable(
                url,
                "The response could not be read: its $name is not base64url.",
            )
        }
    }
}
