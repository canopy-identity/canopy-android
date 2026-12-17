package com.canopyio.support

import com.canopyio.CanopyError
import com.canopyio.RefusalDetails
import com.canopyio.generated.SignupFieldsRefusalData
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import org.json.JSONException
import org.json.JSONObject

/** One request the SDK makes, as a plain value a test transport can read. */
internal class HttpRequest(
    val method: String,
    val url: String,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray? = null,
)

/** One answer, whatever its status. */
internal class HttpResponse(
    val status: Int,
    val headers: Map<String, String> = emptyMap(),
    val body: ByteArray = ByteArray(0),
) {
    val isSuccess: Boolean
        get() = status in 200..299

    /** A header's value, its name matched without regard to case. */
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value

    val text: String
        get() = String(body, Charsets.UTF_8)
}

/**
 * Where the SDK's requests go. The default is [UrlConnectionTransport]; tests answer from a script.
 */
internal interface HttpTransport {
    /**
     * Send `request` and return the answer, whatever its status. Throws only when no answer
     * arrived.
     */
    suspend fun send(request: HttpRequest): HttpResponse
}

/**
 * The transport an app gets: `HttpURLConnection`, with no response cache, on the IO dispatcher. A
 * cancelled call interrupts the blocking read. A redirect is never followed: the `3xx` itself is
 * the answer, so a request's body (a refresh token, a password) and its headers (the access token,
 * a step-up proof) reach no address but the one the SDK named.
 */
internal object UrlConnectionTransport : HttpTransport {
    private const val CONNECT_TIMEOUT_MILLIS = 15_000
    private const val READ_TIMEOUT_MILLIS = 30_000

    override suspend fun send(request: HttpRequest): HttpResponse =
        runInterruptible(Dispatchers.IO) {
            val connection = URL(request.url).openConnection() as HttpURLConnection

            try {
                connection.requestMethod = request.method
                connection.connectTimeout = CONNECT_TIMEOUT_MILLIS
                connection.readTimeout = READ_TIMEOUT_MILLIS
                connection.useCaches = false
                connection.instanceFollowRedirects = false

                for ((name, value) in request.headers) {
                    connection.setRequestProperty(name, value)
                }

                val body = request.body

                if (body != null) {
                    connection.doOutput = true
                    connection.setFixedLengthStreamingMode(body.size)
                    connection.outputStream.use { it.write(body) }
                }

                val status = connection.responseCode
                val stream: InputStream? =
                    if (status >= 400) connection.errorStream else connection.inputStream
                val bytes = stream?.use { it.readBytes() } ?: ByteArray(0)
                val headers = LinkedHashMap<String, String>()

                for ((name, values) in connection.headerFields) {
                    if (name != null && values.isNotEmpty()) {
                        headers[name] = values.joinToString(", ")
                    }
                }

                HttpResponse(status, headers, bytes)
            } finally {
                connection.disconnect()
            }
        }
}

/** How the SDK reads answers: every failure becomes a [CanopyError], never a parsing error. */
internal object HttpReading {
    /** The longest wait a `Retry-After` is read as: one day, in seconds. */
    const val LONGEST_RETRY_AFTER: Double = 86_400.0

    /**
     * Send `request`; no answer at all is [CanopyError.Unreachable], and so is a redirect, which is
     * never followed.
     */
    suspend fun send(request: HttpRequest, transport: HttpTransport): HttpResponse {
        val response =
            try {
                transport.send(request)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: IOException) {
                // The network stack's own words: they name the host or the timeout, never a body.
                throw CanopyError.Unreachable(Addresses.withoutQuery(request.url), error.toString())
            } catch (error: RuntimeException) {
                throw CanopyError.Unreachable(
                    Addresses.withoutQuery(request.url),
                    failureKind(error),
                )
            }

        // A `304` answers a read sent with `If-None-Match`; every other `3xx` is a redirect.
        if (response.status in 300..399 && response.status != NOT_MODIFIED) {
            throw redirected(request, response)
        }

        return response
    }

    /**
     * A redirect from Canopy's address: the issuer or base URL names an address that is not the one
     * Canopy answers on. Names only the origin it pointed to, never its path or query, which can
     * carry what that address was sent.
     */
    private fun redirected(request: HttpRequest, response: HttpResponse): CanopyError {
        val target =
            response.header("Location")?.let { location ->
                try {
                    val uri = URI(request.url).resolve(location.trim())
                    val scheme = uri.scheme
                    val host = uri.host

                    if (scheme == null || host.isNullOrEmpty()) {
                        null
                    } else {
                        "$scheme://$host" + if (uri.port >= 0) ":${uri.port}" else ""
                    }
                } catch (_: Exception) {
                    null
                }
            }
        val pointed = target?.let { " to $it" } ?: ""

        return CanopyError.Unreachable(
            Addresses.withoutQuery(request.url),
            "Canopy's address answered with a redirect (${response.status})$pointed, which is " +
                "not followed. Set the issuer or base URL to the final address.",
        )
    }

    /**
     * An unexpected failure by its kind alone: its message can hold what it was reading (on a
     * device, `org.json` puts its whole input there), and an error's text is what apps log.
     */
    fun failureKind(error: Throwable): String = "Failed with ${error.javaClass.name}."

    /**
     * A response's JSON body, an empty object when it has none. A body that is not JSON (a proxy's
     * error page) is no answer from Canopy: a failure is still a failure, `server_error` with its
     * status, and a success is an answer that could not be read.
     */
    fun json(response: HttpResponse, url: String): Any? {
        if (response.body.isEmpty()) {
            return emptyMap<String, Any?>()
        }

        try {
            return Json.parse(response.text)
        } catch (_: JSONException) {
            if (!response.isSuccess) {
                throw CanopyError.Refused(
                    "server_error",
                    null,
                    response.status,
                    retryAfter(response),
                    null,
                )
            }

            throw CanopyError.Unreachable(Addresses.withoutQuery(url), "The response is not JSON.")
        }
    }

    /**
     * A successful answer read by `read`; one that does not read is an answer that could not be
     * read.
     */
    fun <T> decode(response: HttpResponse, url: String, read: (JSONObject) -> T): T =
        try {
            read(JSONObject(response.text))
        } catch (_: JSONException) {
            // A fixed reason: the parser's message can hold the answer, tokens and all.
            throw CanopyError.Unreachable(
                Addresses.withoutQuery(url),
                "The response could not be read: it is not what the SDK reads.",
            )
        }

    /**
     * The API's refusal, from its `{ "error": { "code", "message" } }` envelope, with the status
     * and any `Retry-After`. A body naming no code is `server_error`.
     */
    fun apiRefusal(response: HttpResponse, body: Any?): CanopyError {
        val failure = body["error"]

        return CanopyError.Refused(
            failure["code"] as? String ?: "server_error",
            failure["message"] as? String,
            response.status,
            retryAfter(response),
            details(failure["data"]),
        )
    }

    /**
     * What a refusal's `error.data` names that a caller acts on: the sign-up fields refused. A
     * `data` of another shape names nothing.
     */
    fun details(data: Any?): RefusalDetails? {
        if (data !is Map<*, *>) {
            return null
        }

        val fields =
            try {
                SignupFieldsRefusalData.fromJson(JSONObject(Json.write(data))).fields
            } catch (_: JSONException) {
                null
            }
        val effectiveTo = data["effective_to"] as? String

        if (fields == null && effectiveTo == null) {
            return null
        }

        return RefusalDetails(fields.orEmpty(), effectiveTo)
    }

    /**
     * A failed answer from the token or revocation endpoint: the OAuth shape (`error` a string)
     * when the endpoint refused, Canopy's envelope (`error` an object) when the request never
     * reached it, such as a server fault or the per-address rate limit.
     */
    fun tokenRefusal(response: HttpResponse, body: Any?): CanopyError {
        val code = body["error"] as? String

        if (code != null) {
            return CanopyError.Refused(
                code,
                body["error_description"] as? String,
                response.status,
                retryAfter(response),
                null,
            )
        }

        return apiRefusal(response, body)
    }

    /**
     * A response's `Retry-After`, in seconds, when it gives a positive number of them, held to one
     * day at most, so no wait a server names is too long to count in.
     */
    fun retryAfter(response: HttpResponse): Double? {
        val seconds = response.header("Retry-After")?.trim()?.toDoubleOrNull() ?: return null

        return if (seconds.isFinite() && seconds > 0) minOf(seconds, LONGEST_RETRY_AFTER) else null
    }

    private const val NOT_MODIFIED = 304
}
