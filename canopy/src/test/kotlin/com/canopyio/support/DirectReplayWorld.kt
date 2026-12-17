package com.canopyio.support

import com.canopyio.CanopyError
import com.canopyio.directlogin.PasskeyAuthenticator
import com.canopyio.directlogin.PasskeyRefusal
import com.canopyio.hostedlogin.WebAuthenticator
import java.io.IOException
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * Everything a Direct API conformance case fakes: the transport that checks each request the client
 * makes against the step's next exchange and answers it with the recorded response, and what the
 * case has captured and encoded along the way. The format is specified in Canopy's repository
 * (`apps/canopy-api/src/auth/conformance/types.ts`).
 *
 * It stands in for the platform's authenticator too: a ceremony takes the step's next exchange,
 * which must be an `authenticator` entry, checks the options JSON the client handed over against
 * the entry's, and gives back the entry's credential as JSON, or refuses as it says.
 *
 * A `body_refresh_token` client keeps no cookie jar, so `credentials` and `cookies` are not checked
 * and an answer's cookies are ignored, as the format says such a client does.
 */
internal class DirectReplayWorld(
    private val testCase: Any?,
    /** The replay clock, in seconds since the epoch. */
    private val clockSeconds: () -> Double,
) : HttpTransport, WebAuthenticator, PasskeyAuthenticator {
    private val baseUrl = (testCase["client"]["base_url"] as? String ?: "").trimEnd('/')
    private val captured = HashMap<String, String>()
    private val encoded = HashMap<String, String>()
    private var pending = ArrayDeque<Any?>()

    val problems = ArrayList<String>()

    // The step's exchanges

    fun expect(exchanges: List<*>) {
        pending = ArrayDeque(exchanges)
    }

    /** Every exchange the step listed and the client never made. */
    fun unmadeExchanges(): List<String> {
        val left = pending.map { exchange ->
            if (exchange.has("authenticator")) {
                "not run: an authenticator ceremony"
            } else {
                "not requested: ${exchange["request"]["method"]} ${exchange["request"]["path"]}"
            }
        }

        pending = ArrayDeque()

        return left
    }

    fun takeProblems(): List<String> {
        val taken = problems.toList()

        problems.clear()

        return taken
    }

    // HttpTransport

    override suspend fun send(request: HttpRequest): HttpResponse {
        val place = "${request.method} ${originAndPath(request.url)}"
        val exchange = pending.removeFirstOrNull()

        if (exchange == null) {
            problems += "$place: requested, but the case lists no request here"

            throw IOException("Cannot connect.")
        }

        if (!exchange.has("request")) {
            problems += "$place: requested, but the case runs an authenticator ceremony here"

            throw IOException("Cannot connect.")
        }

        check(request, exchange["request"], place)

        val answer = exchange["response"]

        if (answer["network_error"] == true) {
            throw IOException("The network is unreachable.")
        }

        val status = (answer["status"] as? Number)?.toInt() ?: 200
        val headers = LinkedHashMap<String, String>()
        var body = ByteArray(0)

        if (answer.has("body")) {
            body = Json.write(resolve(answer["body"])).toByteArray(Charsets.UTF_8)
            headers["content-type"] = "application/json"
        }

        for ((name, value) in (answer["headers"] as? Map<*, *>).orEmpty()) {
            headers[name.toString()] = value.toString()
        }

        return HttpResponse(status, headers, body)
    }

    private fun check(request: HttpRequest, expected: Any?, place: String) {
        val method = expected["method"] as? String ?: ""
        val path = baseUrl + (expected["path"] as? String ?: "")

        if (request.method != method || originAndPath(request.url) != path) {
            problems += "$place: requested, but the case expects $method $path"
        }

        // The query as a whole: no parameter it does not name.
        val query = queryOf(request.url)

        matchQuery(query, expected["query"], "$place query")

        for (name in query.keys.sorted()) {
            if (!expected["query"].has(name)) {
                problems += "$place query.$name: sent, but the case names no such parameter"
            }
        }

        // The headers as a subset, and none of the three credentials it does not name.
        val headers = (expected["headers"] as? Map<*, *>).orEmpty()
        val named = headers.keys.map { it.toString().lowercase() }.toSet()

        for ((name, matcher) in headers) {
            var value =
                request.headers.entries
                    .firstOrNull { it.key.equals(name.toString(), ignoreCase = true) }
                    ?.value

            if (name.toString().equals("content-type", ignoreCase = true)) {
                value = value?.substringBefore(';')?.trim()?.lowercase()
            }

            match(value, matcher, "$place header $name", sentAtAll = value != null)
        }

        for (header in listOf("authorization", "cookie", "x-api-key")) {
            if (header !in named && request.headers.keys.any { it.lowercase() == header }) {
                problems += "$place header $header: sent, but the case does not name it"
            }
        }

        // The body as a whole.
        val sent =
            request.body
                ?.takeIf { it.isNotEmpty() }
                ?.let { Json.parseOrNull(String(it, Charsets.UTF_8)) }

        if (expected.has("json")) {
            match(sent, expected["json"], "$place json", sentAtAll = sent != null, whole = true)
        } else if (sent != null) {
            problems += "$place: sent the body ${Json.write(sent)}, but the case sends none"
        }
    }

    // WebAuthenticator

    /**
     * No case opens a Custom Tab: single sign-on is replayed through the address the client
     * returns.
     */
    override suspend fun authenticate(url: String, callback: String): String {
        problems += "a Custom Tab opened at $url"

        throw CanopyError.Cancelled()
    }

    // PasskeyAuthenticator

    override suspend fun assert(requestJson: String): String = ceremony("get", requestJson)

    override suspend fun register(requestJson: String): String = ceremony("create", requestJson)

    /**
     * Take the step's next exchange as a `ceremony`, check the options the client `handed` the
     * authenticator, as a whole, and give back the entry's credential, or throw its refusal.
     */
    private fun ceremony(ceremony: String, handed: String): String {
        val place = "authenticator $ceremony"
        val entry = pending.firstOrNull()?.takeIf { it.has("authenticator") }?.get("authenticator")

        if (entry == null) {
            problems += "$place: run, but the case runs no ceremony here"

            throw PasskeyRefusal(PasskeyRefusal.Reason.NOT_SUPPORTED)
        }

        pending.removeFirst()

        if (entry["ceremony"] != ceremony) {
            problems += "$place: run, but the case runs ${entry["ceremony"]}"
        }

        match(Json.parseOrNull(handed), resolve(entry["options"]), "$place options", whole = true)

        val result = entry["result"]

        return when (val refused = result["refused"] as? String) {
            "cancelled" -> throw PasskeyRefusal(PasskeyRefusal.Reason.CANCELLED)
            "no_credential" -> throw PasskeyRefusal(PasskeyRefusal.Reason.NO_CREDENTIAL)
            "not_supported" -> throw PasskeyRefusal(PasskeyRefusal.Reason.NOT_SUPPORTED)
            null -> Json.write(resolve(result["credential"]))
            else -> {
                problems += "$place: the replay does not know the refusal $refused"

                throw PasskeyRefusal(PasskeyRefusal.Reason.NOT_SUPPORTED)
            }
        }
    }

    // Values that are not literal

    /** A value with every reference resolved. */
    fun resolve(value: Any?, inClaims: Boolean = false): Any? {
        val reference = reference(value)

        if (reference != null) {
            val (kind, name) = reference
            val offset = (name as? Number)?.toDouble() ?: 0.0

            when {
                kind == "served_seconds" && inClaims -> return canonical(clockSeconds() + offset)
                kind == "served_time" -> return time(clockSeconds() + offset)
                kind == "captured" -> return captured[name as? String]
                kind == "jwt" -> return encode(name as? String ?: "")
                kind == "bearer" -> return "Bearer ${encode(name as? String ?: "")}"
            }
        }

        return when (value) {
            is List<*> -> value.map { resolve(it, inClaims) }
            is Map<*, *> ->
                value.entries.associate { it.key.toString() to resolve(it.value, inClaims) }
            else -> value
        }
    }

    /**
     * A token is encoded once, the first time the case refers to it, and every later reference is
     * that same string.
     */
    private fun encode(name: String): String =
        encoded.getOrPut(name) {
            val claims =
                resolve(
                    testCase["tokens"][name]["claims"] ?: emptyMap<String, Any?>(),
                    inClaims = true,
                )

            listOf(
                    """{"alg":"RS256","typ":"JWT","kid":"conformance"}""",
                    Json.write(claims),
                    "conformance-signature",
                )
                .joinToString(".") { Base64Url.encode(it.toByteArray(Charsets.UTF_8)) }
        }

    // Matching what the client sent

    /**
     * Match one sent value (`sentAtAll` false: not sent), capturing what a rule asks to. `whole`
     * matches an object as a whole: a member the matcher does not name is a problem.
     */
    fun match(
        actual: Any?,
        matcher: Any?,
        place: String,
        sentAtAll: Boolean = true,
        whole: Boolean = false,
    ) {
        if (isRule(matcher)) {
            if (matcher["absent"] == true) {
                if (sentAtAll) {
                    problems += "$place: sent, but the case says it is not"
                }

                return
            }

            val sent = if (sentAtAll) scalarText(actual) else null

            if (sent == null) {
                problems += "$place: not sent"

                return
            }

            val pattern = matcher["pattern"] as? String

            if (pattern != null && !Regex(pattern).containsMatchIn(sent)) {
                problems += "$place: $sent does not match $pattern"
            }

            val challenge = matcher["verifies_challenge"] as? String

            if (challenge != null) {
                if (captured[challenge] == null) {
                    problems += "$place: verifies $challenge, which the case has not captured"
                } else if (Base64Url.sha256(sent) != captured[challenge]) {
                    problems += "$place: $sent is not the verifier of the challenge $challenge"
                }
            }

            val name = matcher["capture"] as? String

            if (name != null) {
                if (sent.isEmpty()) {
                    problems += "$place: empty, but the case captures it"
                }

                captured[name] = sent
            }

            return
        }

        if (matcher is Map<*, *> && reference(matcher) == null) {
            if (!sentAtAll || actual !is Map<*, *>) {
                problems += "$place: sent ${describe(actual, sentAtAll)}, expected an object"

                return
            }

            for ((key, inner) in matcher) {
                val name = key.toString()

                match(actual[name], inner, "$place.$name", actual.has(name), whole)
            }

            if (whole) {
                for (key in actual.keys) {
                    if (!matcher.containsKey(key)) {
                        problems += "$place.$key: sent, but the case names no such field"
                    }
                }
            }

            return
        }

        if (matcher is List<*>) {
            if (!sentAtAll || actual !is List<*> || actual.size != matcher.size) {
                problems +=
                    "$place: sent ${describe(actual, sentAtAll)}, expected ${Json.write(matcher)}"

                return
            }

            matcher.forEachIndexed { index, inner ->
                match(actual[index], inner, "$place[$index]", whole = whole)
            }

            return
        }

        val expected = canonical(resolve(matcher))

        if (!sentAtAll || canonical(actual) != expected) {
            problems +=
                "$place: sent ${describe(actual, sentAtAll)}, expected ${Json.write(expected)}"
        }
    }

    /** Match a query, a parameter at a time. */
    fun matchQuery(parameters: Map<String, String>, matcher: Any?, place: String) {
        for ((key, inner) in (matcher as? Map<*, *>).orEmpty()) {
            val name = key.toString()

            match(parameters[name], inner, "$place.$name", parameters.containsKey(name))
        }
    }

    private fun describe(value: Any?, sentAtAll: Boolean): String =
        if (sentAtAll) Json.write(value) else "nothing"

    private fun scalarText(value: Any?): String? =
        when (value) {
            is String -> value
            is Number,
            is Boolean -> Json.write(value)
            else -> null
        }

    private fun reference(value: Any?): Pair<String, Any?>? {
        val map = value as? Map<*, *> ?: return null

        if (map.size != 1) {
            return null
        }

        val (key, inner) = map.entries.first()

        return if (key in REFERENCES) key.toString() to inner else null
    }

    private fun isRule(value: Any?): Boolean {
        val map = value as? Map<*, *> ?: return false

        return map.isNotEmpty() && map.keys.all { it in RULES }
    }

    companion object {
        private val REFERENCES = setOf("jwt", "bearer", "captured", "served_seconds", "served_time")
        private val RULES = setOf("absent", "capture", "pattern", "verifies_challenge")
        private val TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'").withZone(ZoneOffset.UTC)

        /** `{ "served_time": n }`: ISO 8601 with milliseconds, in UTC. */
        fun time(seconds: Double): String =
            TIME_FORMAT.format(Instant.ofEpochMilli(Math.round(seconds * 1000)))
    }
}
