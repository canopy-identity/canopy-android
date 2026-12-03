package com.canopyio.support

import com.canopyio.CanopyError
import com.canopyio.hostedlogin.WebAuthenticator
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** The replay clock's start, in seconds: a whole second, as the format asks. */
internal const val REPLAY_START_SECONDS: Long = 1_800_000_000

/** A JSON value as the cases compare them: numbers read back as `Long` or `Double` alike. */
internal fun canonical(value: Any?): Any? =
    Json.parse("[${Json.write(value)}]").let { (it as List<*>)[0] }

/** Whether the JSON object `value` has the member `key`, even one whose value is `null`. */
internal fun Any?.has(key: String): Boolean = (this as? Map<*, *>)?.containsKey(key) ?: false

/**
 * Everything a conformance case fakes, in one place: the transport that checks each request against
 * the case and answers it with the case's canned response, the browser that records where the
 * client sends the person, and what the case has captured and encoded along the way.
 *
 * During a step whose calls are made together, the world holds every answer, and the batching
 * window permission checks wait on, until the replay has seen each call arrive: "each is started,
 * in order, before any response is delivered".
 */
internal class ReplayWorld(private val testCase: Any?) : HttpTransport, WebAuthenticator {
    private val discoveryUrl =
        "${(testCase["client"]["issuer"] as? String ?: "").trimEnd('/')}/.well-known/openid-configuration"
    private val captured = HashMap<String, String>()
    private val encoded = HashMap<String, Pair<String, Any?>>()
    private var pending = ArrayDeque<Any?>()
    private var holding = false
    private val held = ArrayList<CompletableDeferred<Unit>>()
    private var sheet: CompletableDeferred<Result<String>>? = null

    val problems = ArrayList<String>()
    val navigations = ArrayList<String>()

    /**
     * While set, every request but discovery is answered with it, unchecked: the sign-in that
     * reaches a case's starting session is not one of its steps.
     */
    var setupAnswer: Any? = null

    // The step's requests

    fun expect(exchanges: List<*>) {
        pending = ArrayDeque(exchanges)
    }

    /** Any exchange the step listed and the client never asked for. */
    fun unmadeExchanges(): List<String> {
        val left = pending.map {
            "not requested: ${it["request"]["method"]} ${it["request"]["url"]}"
        }

        pending = ArrayDeque()

        return left
    }

    fun takeProblems(): List<String> {
        val taken = problems.toList()

        problems.clear()

        return taken
    }

    fun hold() {
        holding = true
    }

    fun release() {
        holding = false
        held.forEach { it.complete(Unit) }
        held.clear()
    }

    /**
     * The permission checks' batching window: immediate, except while calls made together arrive.
     */
    suspend fun batchGate() {
        if (holding) {
            CompletableDeferred<Unit>().also { held += it }.await()
        }
    }

    // HttpTransport

    override suspend fun send(request: HttpRequest): HttpResponse {
        val outcome = answer(request)

        if (holding) {
            CompletableDeferred<Unit>().also { held += it }.await()
        }

        return outcome()
    }

    private fun answer(request: HttpRequest): () -> HttpResponse {
        if (request.method == "GET" && request.url == discoveryUrl) {
            return canned(testCase["discovery"])
        }

        setupAnswer?.let {
            return canned(it)
        }

        val place = "${request.method} ${originAndPath(request.url)}"
        val exchange = pending.removeFirstOrNull()

        if (exchange == null) {
            problems += "$place: requested, but the case lists no request here"

            return { throw IOException("Cannot connect.") }
        }

        val expected = exchange["request"]
        val method = expected["method"] as? String ?: ""
        val url = expected["url"] as? String ?: ""

        if (request.method != method || originAndPath(request.url) != url) {
            problems += "$place: requested, but the case expects $method $url"
        }

        matchQuery(queryOf(request.url), expected["query"], "$place query")

        if (expected.has("form")) {
            matchQuery(formOf(request.body), expected["form"], "$place form")
        }

        if (expected.has("json")) {
            val sent = request.body?.let { Json.parseOrNull(String(it, Charsets.UTF_8)) }

            match(sent, expected["json"], "$place json", sentAtAll = sent != null)
        }

        for ((name, matcher) in (expected["headers"] as? Map<*, *>).orEmpty()) {
            val value =
                request.headers.entries
                    .firstOrNull { it.key.equals(name.toString(), ignoreCase = true) }
                    ?.value

            match(value, matcher, "$place header $name", sentAtAll = value != null)
        }

        return canned(exchange["response"])
    }

    private fun canned(canned: Any?): () -> HttpResponse {
        if (canned["network_error"] == true) {
            return { throw IOException("The network is unreachable.") }
        }

        val status = (canned["status"] as? Number)?.toInt() ?: 200
        val headers = LinkedHashMap<String, String>()
        var body = ByteArray(0)

        if (canned["text"] is String) {
            body = (canned["text"] as String).toByteArray(Charsets.UTF_8)
        } else if (canned.has("body")) {
            body = Json.write(resolve(canned["body"])).toByteArray(Charsets.UTF_8)
            headers["content-type"] = "application/json"
        }

        for ((name, value) in (canned["headers"] as? Map<*, *>).orEmpty()) {
            headers[name.toString()] = value.toString()
        }

        val response = HttpResponse(status, headers, body)

        return { response }
    }

    // WebAuthenticator

    val sheetIsOpen: Boolean
        get() = sheet != null

    override suspend fun authenticate(url: String, callback: String): String {
        navigations += url

        if (sheet != null) {
            problems += "a second browser opened while one was open"

            throw CanopyError.Cancelled()
        }

        val open = CompletableDeferred<Result<String>>()

        sheet = open

        return open.await().getOrThrow()
    }

    /** The browser ends: sent to `result`'s address, or closed. */
    fun resolveSheet(result: Result<String>) {
        val open = sheet

        sheet = null
        open?.complete(result)
    }

    fun popNavigation(): String? = navigations.removeLastOrNull()

    // Values that are not literal

    fun capture(name: String, value: String) {
        captured[name] = value
    }

    /** A value with every reference resolved. */
    fun resolve(value: Any?, inClaims: Boolean = false): Any? {
        val reference = reference(value)

        if (reference != null) {
            val (kind, name) = reference

            when {
                kind == "clock_seconds" && inClaims ->
                    return REPLAY_START_SECONDS + ((name as? Number)?.toLong() ?: 0)
                kind == "captured" -> return captured[name as? String]
                kind == "token" -> return encode(name as? String ?: "").first
                kind == "bearer" -> return "Bearer ${encode(name as? String ?: "").first}"
            }
        }

        return when (value) {
            is List<*> -> value.map { resolve(it, inClaims) }
            is Map<*, *> ->
                value.entries.associate { it.key.toString() to resolve(it.value, inClaims) }
            else -> value
        }
    }

    /** The claims a named token was served with. */
    fun claimsOf(name: String): Any? = encode(name).second

    /**
     * A token is encoded once, the first time the case refers to it, and every later reference is
     * that same string.
     */
    private fun encode(name: String): Pair<String, Any?> =
        encoded.getOrPut(name) {
            val claims =
                resolve(
                    testCase["tokens"][name]["claims"] ?: emptyMap<String, Any?>(),
                    inClaims = true,
                )
            val token =
                listOf(
                        """{"alg":"RS256","typ":"JWT","kid":"conformance"}""",
                        Json.write(claims),
                        "conformance-signature",
                    )
                    .joinToString(".") { Base64Url.encode(it.toByteArray(Charsets.UTF_8)) }

            token to claims
        }

    // Matching what the client sent

    /** Match one sent value (`sentAtAll` false: not sent), capturing what the matcher asks to. */
    fun match(actual: Any?, matcher: Any?, place: String, sentAtAll: Boolean = true) {
        if (isRule(matcher)) {
            if (matcher["absent"] == true) {
                if (sentAtAll) {
                    problems += "$place: sent, but the case says it is not"
                }

                return
            }

            val sent = actual as? String

            if (!sentAtAll || sent == null) {
                problems += "$place: not sent"

                return
            }

            val pattern = matcher["pattern"] as? String

            if (pattern != null && !Regex(pattern).containsMatchIn(sent)) {
                problems += "$place: $sent does not match $pattern"
            }

            val challenge = matcher["verifies_challenge"] as? String

            if (challenge != null && Base64Url.sha256(sent) != captured[challenge]) {
                problems += "$place: not the verifier of $challenge"
            }

            (matcher["capture"] as? String)?.let { captured[it] = sent }

            return
        }

        if (matcher is Map<*, *> && reference(matcher) == null) {
            if (actual !is Map<*, *>) {
                problems += "$place: expected an object"

                return
            }

            for ((key, inner) in matcher) {
                match(actual[key.toString()], inner, "$place.$key", actual.has(key.toString()))
            }

            return
        }

        if (matcher is List<*>) {
            if (actual !is List<*> || actual.size != matcher.size) {
                problems += "$place: expected ${matcher.size} entries"

                return
            }

            matcher.forEachIndexed { index, inner -> match(actual[index], inner, "$place[$index]") }

            return
        }

        val expected = canonical(resolve(matcher))

        if (!sentAtAll || canonical(actual) != expected) {
            problems +=
                "$place: sent ${if (sentAtAll) Json.write(actual) else "nothing"}, expected ${Json.write(expected)}"
        }
    }

    /** Match a query, a parameter at a time. */
    fun matchQuery(parameters: Map<String, String>, matcher: Any?, place: String) {
        for ((key, inner) in (matcher as? Map<*, *>).orEmpty()) {
            val name = key.toString()

            match(parameters[name], inner, "$place.$name", parameters.containsKey(name))
        }
    }

    private fun reference(value: Any?): Pair<String, Any?>? {
        val map = value as? Map<*, *> ?: return null

        if (map.size != 1) {
            return null
        }

        val (key, inner) = map.entries.first()

        return if (key in listOf("token", "bearer", "captured", "clock_seconds")) {
            key.toString() to inner
        } else {
            null
        }
    }

    private fun isRule(value: Any?): Boolean {
        val map = value as? Map<*, *> ?: return false

        return map.isNotEmpty() &&
            map.keys.all { it in listOf("absent", "capture", "pattern", "verifies_challenge") }
    }
}
