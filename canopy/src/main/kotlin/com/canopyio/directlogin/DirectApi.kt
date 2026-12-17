package com.canopyio.directlogin

import com.canopyio.CanopyError
import com.canopyio.SignupAnswer
import com.canopyio.canopyError
import com.canopyio.generated.IdentityLogout
import com.canopyio.generated.IdentityRefreshResponse
import com.canopyio.generated.RefreshToken
import com.canopyio.session.IssuedTokens
import com.canopyio.session.RefreshFailure
import com.canopyio.session.SessionRefresher
import com.canopyio.support.Addresses
import com.canopyio.support.DataEnvelope
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.HttpResponse
import com.canopyio.support.HttpTransport
import kotlin.coroutines.cancellation.CancellationException
import org.json.JSONObject

/** A Direct API client's configuration, as the app gives it. */
internal class DirectConfiguration(baseUrl: String, val publishableKey: String) {
    /**
     * Where the Direct API is, as an origin without trailing slashes: every route is
     * `/v1/identity/auth/<route>` on it.
     */
    val baseUrl: String = baseUrl.trimEnd('/')

    /** The address of a Direct API route, with `query` in its order. */
    fun url(route: String, query: List<Pair<String, String>> = emptyList()): String =
        Addresses.withQuery("$baseUrl/v1/identity/auth/$route", query)
}

/**
 * Requests to the Direct API that carry no session: the public reads and the sign-in steps. A
 * refusal throws [CanopyError.Refused] with the API's code; no answer, or an answer that cannot be
 * read, throws [CanopyError.Unreachable].
 */
internal class DirectApi(val configuration: DirectConfiguration, val transport: HttpTransport) {
    /** A request to `route`. A body is sent as JSON. */
    fun request(
        method: String,
        route: String,
        query: List<Pair<String, String>> = emptyList(),
        body: JSONObject? = null,
    ): HttpRequest {
        val url = configuration.url(route, query)

        if (body == null) {
            return HttpRequest(method, url)
        }

        return HttpRequest(
            method,
            url,
            mapOf("Content-Type" to "application/json"),
            body.toString().toByteArray(Charsets.UTF_8),
        )
    }

    /** Send `request`, returning a successful answer; a failure throws the API's refusal. */
    suspend fun send(request: HttpRequest): HttpResponse {
        val response = HttpReading.send(request, transport)

        if (!response.isSuccess && response.status != NOT_MODIFIED) {
            throw HttpReading.apiRefusal(response, HttpReading.json(response, request.url))
        }

        return response
    }

    /** POST a JSON body to `route` and return the answer's `data`, read by `read`. */
    suspend fun <T> post(route: String, body: JSONObject, read: (JSONObject) -> T): T {
        val request = request("POST", route, body = body)

        return data(send(request), request.url, read)
    }

    /** POST a JSON body to `route`, for its success alone. */
    suspend fun post(route: String, body: JSONObject) {
        send(request("POST", route, body = body))
    }

    companion object {
        const val NOT_MODIFIED: Int = 304

        /** The `data` of a successful answer, read by `read`. */
        fun <T> data(response: HttpResponse, url: String, read: (JSONObject) -> T): T =
            HttpReading.decode(response, url) { DataEnvelope.fromJson(it, read).data }
    }
}

/**
 * How a Direct API session refreshes: `POST refresh` with the refresh token in the body, which
 * answers a rotated refresh token and the person.
 */
internal class DirectRefresher(private val api: DirectApi) : SessionRefresher {
    override suspend fun refresh(refreshToken: String): IssuedTokens {
        val answer: IdentityRefreshResponse =
            try {
                api.post("refresh", RefreshToken(refreshToken).toJson()) {
                    IdentityRefreshResponse.fromJson(it)
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                throw RefreshFailure.Answered(canopyError(error))
            }

        if (answer.accessToken.isEmpty()) {
            throw RefreshFailure.Answered(
                CanopyError.Unreachable(
                    api.configuration.url("refresh"),
                    "The response could not be read: its access_token is empty.",
                )
            )
        }

        return IssuedTokens(
            accessToken = answer.accessToken,
            refreshToken = answer.refreshToken,
            idToken = null,
            expiresIn = answer.expiresIn.toDouble(),
            identity = answer.identity,
        )
    }

    /**
     * End, with its own tokens, the session a refresh was answered in after that session ended
     * here, as a sign-in's late answer is.
     */
    override suspend fun discard(issued: IssuedTokens) {
        val plain =
            api.request("POST", "logout", body = IdentityLogout(issued.refreshToken).toJson())

        api.send(
            HttpRequest(
                plain.method,
                plain.url,
                plain.headers + ("Authorization" to "Bearer ${issued.accessToken}"),
                plain.body,
            )
        )
    }
}

/** Answers to sign-up fields as the JSON object a request carries them in. */
internal fun Map<String, SignupAnswer>.toJson(): JSONObject {
    val json = JSONObject()

    for ((key, answer) in this) {
        json.put(
            key,
            when (answer) {
                is SignupAnswer.Text -> answer.value
                is SignupAnswer.Number -> answer.value
                is SignupAnswer.Flag -> answer.value
            },
        )
    }

    return json
}
