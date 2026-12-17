package com.canopyio.support

import com.canopyio.CanopyClient
import com.canopyio.CanopyError
import com.canopyio.InMemoryTokenStore
import com.canopyio.SignInOptions
import com.canopyio.TokenStore
import com.canopyio.hostedlogin.HostedConfiguration
import com.canopyio.hostedlogin.ReturnedRedirects
import com.canopyio.hostedlogin.WebAuthenticator
import com.canopyio.session.StoredSession
import java.io.IOException
import java.net.URI
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.yield
import org.junit.Assert.fail

/** Stand-ins for the unit tests: tokens minted on demand and the addresses they name. */
internal object Fixture {
    const val ISSUER = "https://auth.example.test/environments/env-1"
    const val CLIENT_ID = "client-1"
    const val REDIRECT_URI = "com.example.app:/callback"
    const val POST_LOGOUT = "com.example.app:/signed-out"
    const val START: Long = 1_800_000_000_000
    const val TOKEN_PATH = "/oauth/token"
    const val REVOKE_PATH = "/oauth/revoke"
    const val EVALUATE_PATH = "/v1/identity/auth/me/permissions/evaluate"
    const val LIST_PATH = "/v1/identity/auth/me/permissions"
    const val ORGANIZATIONS_PATH = "/v1/identity/auth/organizations"

    val discovery: Map<String, Any?> =
        mapOf(
            "issuer" to ISSUER,
            "authorization_endpoint" to "https://auth.example.test/oauth/authorize",
            "token_endpoint" to "https://auth.example.test/oauth/token",
            "revocation_endpoint" to "https://auth.example.test/oauth/revoke",
            "end_session_endpoint" to "https://auth.example.test/auth/logout",
        )

    /** A JWT whose claims are `claims`, signed with nothing. */
    fun token(claims: Map<String, Any?>): String =
        listOf("""{"alg":"RS256"}""", Json.write(claims), "signature").joinToString(".") {
            Base64Url.encode(it.toByteArray(Charsets.UTF_8))
        }

    fun idToken(nonce: String?, issuer: String = ISSUER, expiresIn: Long = 900): String {
        val claims =
            linkedMapOf<String, Any?>(
                "iss" to issuer,
                "sub" to "person-1",
                "aud" to CLIENT_ID,
                "exp" to START / 1000 + expiresIn,
            )

        if (nonce != null) {
            claims["nonce"] = nonce
        }

        return token(claims)
    }

    fun accessToken(id: String): String = token(mapOf("sub" to "person-1", "jti" to id))

    fun tokenResponse(access: String, refresh: String?, idToken: String?): HttpResponse {
        val body =
            linkedMapOf<String, Any?>(
                "access_token" to access,
                "token_type" to "Bearer",
                "expires_in" to 900,
                "scope" to "openid profile email",
            )

        if (refresh != null) {
            body["refresh_token"] = refresh
        }

        if (idToken != null) {
            body["id_token"] = idToken
        }

        return json(200, body)
    }

    fun json(status: Int, body: Any?, headers: Map<String, String> = emptyMap()): HttpResponse =
        HttpResponse(
            status,
            mapOf("Content-Type" to "application/json") + headers,
            Json.write(body).toByteArray(Charsets.UTF_8),
        )
}

/** The path of an address. */
internal fun pathOf(url: String): String = URI(url).rawPath ?: ""

/** Scheme, host, port and path, as the conformance cases name an address. */
internal fun originAndPath(url: String): String {
    val uri = URI(url)
    val port = if (uri.port >= 0) ":${uri.port}" else ""
    val authority = uri.host?.let { "//$it" } ?: ""

    return "${uri.scheme}:$authority$port${uri.rawPath ?: ""}"
}

/** An address's query parameters, decoded; the first of a repeated name. */
internal fun queryOf(url: String): Map<String, String> = Addresses.queryParameters(url)

/** An `application/x-www-form-urlencoded` body's fields, decoded. */
internal fun formOf(body: ByteArray?): Map<String, String> =
    FormEncoding.decode(body?.let { String(it, Charsets.UTF_8) } ?: "")

/**
 * A transport answering each request with the next scripted answer for its path, recording every
 * request. Discovery is answered from [discovery] without being scripted.
 */
internal class ScriptedTransport : HttpTransport {
    private val answers = HashMap<String, ArrayDeque<(HttpRequest) -> HttpResponse>>()
    private val gates = HashMap<String, CompletableDeferred<Unit>>()
    private val paused = HashSet<String>()
    private val sent = ArrayList<HttpRequest>()

    var discovery: Map<String, Any?> = Fixture.discovery

    /** Discovery's status from now on; anything but `200` answers with no document. */
    var discoveryStatus: Int = 200

    val requests: List<HttpRequest>
        get() = sent.toList()

    fun script(path: String, answer: HttpResponse) {
        script(path) { answer }
    }

    /** Answer the next request to `path` with what `build` makes of it when it arrives. */
    fun script(path: String, build: (HttpRequest) -> HttpResponse) {
        answers.getOrPut(path) { ArrayDeque() }.addLast(build)
    }

    fun scriptFailure(path: String) {
        script(path) { throw IOException("The network is unreachable.") }
    }

    /**
     * Hold the next request to `path`, discovery's included, until [resume]. Only that one request
     * is held, and it takes its scripted answer as it arrives.
     */
    fun pause(path: String) {
        paused += path
    }

    fun resume(path: String) {
        paused -= path
        gates.remove(path)?.complete(Unit)
    }

    fun isWaiting(path: String): Boolean = gates.containsKey(path)

    fun requests(path: String): List<HttpRequest> = sent.filter { pathOf(it.url) == path }

    override suspend fun send(request: HttpRequest): HttpResponse {
        val path = pathOf(request.url)
        val answer: (HttpRequest) -> HttpResponse

        if (path.endsWith("/.well-known/openid-configuration")) {
            val response =
                if (discoveryStatus == 200) {
                    Fixture.json(200, discovery)
                } else {
                    HttpResponse(discoveryStatus)
                }

            answer = { response }
        } else {
            sent += request
            answer = answers[path]?.removeFirstOrNull() ?: { throw IOException("Cannot connect.") }
        }

        if (paused.remove(path)) {
            val gate = CompletableDeferred<Unit>()

            gates[path] = gate
            gate.await()
        }

        return answer(request)
    }
}

/**
 * A browser the test answers: each opening is recorded, and `answer` decides where it is sent back
 * to, given the address it opened.
 */
internal class ScriptedSheet : WebAuthenticator {
    val opened = ArrayList<String>()
    var answer: (String) -> String = { throw CanopyError.Cancelled() }

    /** Run while the browser is open, before it answers. */
    var onOpen: (suspend () -> Unit)? = null

    override suspend fun authenticate(url: String, callback: String): String {
        opened += url
        onOpen?.invoke()

        return answer(url)
    }
}

/**
 * A store whose value outlives the client it was handed to, so a second client can restore what the
 * first one wrote.
 */
internal class SharedTokenStore : TokenStore {
    var value: ByteArray? = null

    /** While set, reading the store fails, as a store whose key cannot be used does. */
    var readFails = false

    /** While set, deleting the value fails and leaves it, as a file that cannot be removed does. */
    var deleteFails = false

    override fun read(): ByteArray? {
        if (readFails) {
            throw IOException("The store cannot be read now.")
        }

        return value
    }

    override fun write(data: ByteArray) {
        value = data
    }

    override fun delete() {
        if (deleteFails) {
            throw IOException("The store cannot delete now.")
        }

        value = null
    }

    val stored: StoredSession?
        get() = value?.let { StoredSession.decode(it) }
}

/** A client over the stand-ins, with its clock and what it reported ending. */
internal class TestClient(
    scope: TestScope,
    val transport: ScriptedTransport = ScriptedTransport(),
    val sheet: ScriptedSheet = ScriptedSheet(),
    val store: SharedTokenStore = SharedTokenStore(),
    postLogout: String? = Fixture.POST_LOGOUT,
    private val window: suspend () -> Unit = { yield() },
    /**
     * Where the sign-in under way is kept; shared with a later client to stand for a new process.
     */
    val pending: TokenStore = InMemoryTokenStore(),
    /** The process's redirects with no call waiting; a new one stands for a new process. */
    val redirects: ReturnedRedirects = ReturnedRedirects(),
) {
    var now: Long = Fixture.START
    val ended = ArrayList<CanopyError>()

    val client: CanopyClient =
        CanopyClient(
            HostedConfiguration(
                Fixture.ISSUER,
                Fixture.CLIENT_ID,
                Fixture.REDIRECT_URI,
                CanopyClient.DEFAULT_SCOPES,
                postLogout,
            ),
            store,
            transport,
            sheet,
            object : SessionClock {
                override fun now(): Long = now

                override suspend fun batchWindow() {
                    window()
                }
            },
            RandomSource.system,
            StandardTestDispatcher(scope.testScheduler),
            { ended += it },
            pending,
            redirects,
        )

    fun advance(seconds: Long) {
        now += seconds * 1000
    }

    /**
     * Sign in through the browser, its code exchange answered with `response`, or with tokens whose
     * ID token carries the nonce this sign-in sent when `response` is `null`.
     */
    suspend fun signIn(
        options: SignInOptions = SignInOptions(),
        access: String = Fixture.accessToken("a1"),
        refresh: String? = "refresh-1",
        response: HttpResponse? = null,
    ) {
        var nonce: String? = null

        sheet.answer = { url ->
            val query = queryOf(url)

            nonce = query["nonce"]
            "${Fixture.REDIRECT_URI}?code=code-1&state=${query["state"] ?: ""}"
        }
        transport.script(Fixture.TOKEN_PATH) {
            response ?: Fixture.tokenResponse(access, refresh, Fixture.idToken(nonce))
        }
        client.signIn(options)
    }
}

/**
 * Start `block` in the test's scope, its failure held in the result rather than failing the test.
 */
internal fun <T> TestScope.start(block: suspend () -> T): Deferred<Result<T>> = async {
    try {
        Result.success(block())
    } catch (error: Throwable) {
        Result.failure(error)
    }
}

/** What `block` throws, which must be a `T`. */
internal suspend inline fun <reified T : Throwable> thrown(block: () -> Unit): T {
    try {
        block()
    } catch (error: Throwable) {
        if (error is T) {
            return error
        }

        fail("Expected ${T::class.simpleName}, got ${error.stackTraceToString().take(4000)}")
    }

    fail("Expected ${T::class.simpleName}, nothing was thrown")

    throw AssertionError()
}

/** The failure a started call ended in, which must be a `T`. */
internal inline fun <reified T : Throwable> Result<*>.failure(): T {
    val error = exceptionOrNull()

    if (error !is T) {
        fail("Expected ${T::class.simpleName}, got ${error ?: getOrNull()}")
    }

    return error as T
}
