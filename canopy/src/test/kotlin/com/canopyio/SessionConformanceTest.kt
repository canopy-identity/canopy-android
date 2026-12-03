@file:OptIn(ExperimentalCoroutinesApi::class)

package com.canopyio

import com.canopyio.hostedlogin.HostedConfiguration
import com.canopyio.support.FormEncoding
import com.canopyio.support.Json
import com.canopyio.support.REPLAY_START_SECONDS
import com.canopyio.support.RandomSource
import com.canopyio.support.ReplayWorld
import com.canopyio.support.SessionClock
import com.canopyio.support.canonical
import com.canopyio.support.get
import com.canopyio.support.has
import com.canopyio.support.originAndPath
import com.canopyio.support.queryOf
import com.canopyio.support.start
import com.canopyio.support.stringList
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

/**
 * The session conformance cases Canopy publishes at
 * `https://canopy-io.com/conformance/session.json`: what a client signing a person in through the
 * hosted login must do, as cases a test suite replays.
 *
 * `src/test/resources/session-conformance.json` is generated, never edited by hand: `./gradlew
 * :tools:generate` writes it, and `./gradlew :tools:generate --args=--check` fails when it is
 * stale.
 */
class SessionConformanceTest {
    /**
     * A replayer refuses a version of the format it does not know, so a new version is a change
     * this SDK must be taught before it can pass.
     */
    @Test
    fun bundleIsVersionOne() {
        assertEquals(Conformance.FORMAT_VERSION.toLong(), Conformance.bundle["version"])
    }

    /** A case is reported by its name, so two cases sharing one would make a failure ambiguous. */
    @Test
    fun everyCaseHasAUniqueName() {
        val names = Conformance.caseNames

        assertFalse(names.isEmpty())
        assertEquals(names.size, names.toSet().size)
    }

    /** A new capability means a case this replay cannot tell whether to run. */
    @Test
    fun everyCaseRequiresOnlyCapabilitiesThisReplayKnows() {
        val unknown =
            Conformance.cases.flatMap { testCase ->
                Conformance.requires(testCase)
                    .filter { it !in Conformance.KNOWN_CAPABILITIES }
                    .map { "${testCase["name"]}: $it" }
            }

        assertEquals(emptyList<String>(), unknown)
    }

    /**
     * Every case is replayed or skipped, and the skipped ones are exactly those a browser page
     * needs, so a case is never dropped without a reason.
     */
    @Test
    fun everyCaseIsReplayedOrSkippedForABrowserCapability() {
        val skipped = Conformance.cases.filter { Conformance.lacking(it).isNotEmpty() }
        val replayed = Conformance.cases.filter { Conformance.lacking(it).isEmpty() }

        assertEquals(Conformance.cases.size, skipped.size + replayed.size)
        assertTrue(
            skipped.all { case ->
                Conformance.lacking(case).all { it in Conformance.KNOWN_CAPABILITIES }
            }
        )
        assertTrue(replayed.isNotEmpty())
    }
}

/**
 * Every case replayed through the real [CanopyClient] with these stand-ins and no per-case
 * handling: a transport that checks each request against the case and answers it with the case's
 * canned response, a clock the case moves, an in-memory token store, and a browser that records
 * where the client sends the person and returns the address the case names. The format is specified
 * in Canopy's repository (`apps/canopy-api/src/oauth/conformance/types.ts`).
 *
 * A native sign-in is one call: `signIn()` opens the Custom Tab and returns when the browser is
 * sent back. The replay maps the format's `sign_in` to starting that call (the step settles once
 * the tab is open), and its `handle_redirect` to the browser being sent to the case's address, the
 * result being what `signIn()` then returns. A case that asks for something that mapping cannot
 * express fails at that step, naming the reason; the replay never bends a call to make a case pass.
 * What only a browser page can do is marked by the cases themselves (`page_redirect`,
 * `silent_resume`), and those cases are reported as skipped, with the capability they need.
 */
@RunWith(Parameterized::class)
class SessionConformanceReplayTest(private val name: String) {
    @Test
    fun replay() {
        val testCase = Conformance.cases.first { it["name"] == name }
        val unknown =
            Conformance.requires(testCase).filter { it !in Conformance.KNOWN_CAPABILITIES }

        assertEquals(
            "$name requires a capability this replay does not know",
            emptyList<String>(),
            unknown,
        )

        val lacking = Conformance.lacking(testCase)

        assumeTrue(
            "$name is not replayed: CanopyClient lacks ${lacking.joinToString()}",
            lacking.isEmpty(),
        )

        val problems = ArrayList<String>()

        runTest {
            val replay = Replay(testCase, this, problems)

            try {
                replay.run()
            } catch (stopped: NotExpressible) {
                problems += "stopped at ${stopped.step}: ${stopped.reason}"
            }

            replay.closeOpenBrowser()
        }

        assertEquals("$name:\n${problems.joinToString("\n")}", emptyList<String>(), problems)
    }

    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun names(): List<String> = Conformance.caseNames
    }
}

/** The bundle, and which cases this replay runs. */
internal object Conformance {
    /** The format version this replay understands. */
    const val FORMAT_VERSION = 1

    /** Every capability the format names, as this replay knows them. */
    val KNOWN_CAPABILITIES = setOf("page_redirect", "silent_resume")

    /**
     * What `CanopyClient` can do. It has no `page_redirect`: a native sign-in is answered through
     * the Custom Tab it opened, never by a page load the client is handed an address on. It has no
     * `silent_resume`: it keeps its session in a `TokenStore` and restores it from there, rather
     * than resuming Canopy's session through the browser on every launch.
     */
    val CAPABILITIES = emptySet<String>()

    val bundle: Any? by lazy {
        val stream = javaClass.classLoader?.getResourceAsStream("session-conformance.json")

        assertNotNull("session-conformance.json is not on the test classpath", stream)

        Json.parse(stream!!.bufferedReader().use { it.readText() })
    }

    val cases: List<Any?>
        get() = bundle["cases"] as? List<*> ?: emptyList<Any?>()

    val caseNames: List<String>
        get() = cases.mapNotNull { it["name"] as? String }

    fun requires(testCase: Any?): List<String> = testCase["requires"].stringList() ?: emptyList()

    fun lacking(testCase: Any?): List<String> = requires(testCase).filter { it !in CAPABILITIES }
}

/** A case asks for something a native sign-in cannot express, at the step where it does. */
private class NotExpressible(val step: String, val reason: String) : Exception(reason)

/**
 * What a call did: returned (`null` for no result), or failed with an error as the cases write one.
 */
private sealed class Settled {
    data class Value(val result: Any?) : Settled()

    data class Failed(val error: Any?) : Settled()
}

/** One case's replay: the stand-ins, the client, and the sign-in waiting on its browser. */
private class Replay(
    private val testCase: Any?,
    private val scope: TestScope,
    private val problems: MutableList<String>,
) {
    private val world = ReplayWorld(testCase)
    private var clockSeconds: Double = REPLAY_START_SECONDS.toDouble()
    private val ended = ArrayList<CanopyError>()
    private var signInWaiting: Deferred<Settled>? = null
    private val client: CanopyClient

    init {
        val config = testCase["client"]

        client =
            CanopyClient(
                HostedConfiguration(
                    config["issuer"] as? String ?: "",
                    config["client_id"] as? String ?: "",
                    config["redirect_uri"] as? String ?: "",
                    config["scopes"].stringList() ?: CanopyClient.DEFAULT_SCOPES,
                    config["post_logout_redirect_uri"] as? String,
                ),
                InMemoryTokenStore(),
                world,
                world,
                object : SessionClock {
                    override fun now(): Long = (clockSeconds * 1000).toLong()

                    override suspend fun batchWindow() {
                        world.batchGate()
                    }
                },
                RandomSource.system,
                StandardTestDispatcher(scope.testScheduler),
                { ended += it },
            )
    }

    suspend fun run() {
        if (testCase.has("session")) {
            establish(testCase["session"]["token_response"])
        }

        (testCase["steps"] as? List<*>).orEmpty().forEachIndexed { index, step ->
            runStep(step, "step $index")
        }
    }

    /** Close a browser a failed case left open, so its sign-in returns. */
    suspend fun closeOpenBrowser() {
        val waiting = signInWaiting ?: return

        world.resolveSheet(Result.failure(CanopyError.Cancelled()))
        waiting.await()
        signInWaiting = null
    }

    /**
     * Reach the case's starting session by signing in: a sign-in whose code exchange is answered
     * with the case's token response, at the clock's start. Its captures stand for the steps; its
     * requests are not theirs.
     */
    private suspend fun establish(tokenResponse: Any?) {
        val (task, opened) = startWithBrowser { client.signIn() }
        val authorize = world.popNavigation()

        if (!opened || authorize == null) {
            problems += "the starting session was not reached: no browser opened"

            return
        }

        val query = queryOf(authorize)

        for (name in listOf("state", "nonce", "code_challenge")) {
            world.capture(name, query[name] ?: "")
        }

        world.setupAnswer = mapOf("status" to 200, "body" to tokenResponse)
        world.resolveSheet(
            Result.success(
                address(
                    testCase["client"]["redirect_uri"] as? String ?: "",
                    listOf("code" to "conformance-setup-code", "state" to (query["state"] ?: "")),
                )
            )
        )

        val settled = task.await()

        world.setupAnswer = null

        if (settled is Settled.Failed) {
            problems += "the starting session was not reached: ${Json.write(settled.error)}"
        }
    }

    private suspend fun runStep(step: Any?, label: String) {
        val seconds = step["advance_clock_seconds"] as? Number

        if (seconds != null) {
            clockSeconds += seconds.toDouble()

            return
        }

        if (step.has("reload")) {
            throw NotExpressible(label, "a reload has no native equivalent outside silent_resume")
        }

        val navigatedFrom = world.navigations.size
        val endedFrom = ended.size

        world.expect(step["exchanges"] as? List<*> ?: emptyList<Any?>())

        val together = step["together"] as? List<*>

        if (together != null) {
            runTogether(together, label)
        } else {
            val call = step["call"]
            val settled = run(call, label)

            checkCall(settled, step["expect"] ?: emptyMap<String, Any?>(), "$label ${nameOf(call)}")
        }

        expectEqual("$label requests", world.unmadeExchanges(), emptyList<String>())
        checkEffects(step["expect"], navigatedFrom, endedFrom, label)
        expectEqual("$label requests and navigations", world.takeProblems(), emptyList<String>())
    }

    /**
     * Calls made together: each is started, in order, and the replay waits until the client has
     * taken it before starting the next; only then are answers delivered.
     */
    private suspend fun runTogether(together: List<*>, label: String) {
        val tasks = ArrayList<Deferred<Settled>>()

        world.hold()

        for (entry in together) {
            val call = world.resolve(entry["call"])
            val before = client.session.callsReceived

            if (nameOf(call) !in SESSION_CALLS) {
                world.release()

                throw NotExpressible(label, "${nameOf(call)} made together with others")
            }

            tasks += scope.start { direct(call) }.settled()
            scope.runCurrent()

            if (client.session.callsReceived == before) {
                world.release()

                throw NotExpressible(label, "${nameOf(call)} did not reach the client")
            }
        }

        world.release()

        together.forEachIndexed { index, entry ->
            val call = entry["call"]
            val suffix = if (together.size > 1) " #$index" else ""

            checkCall(
                tasks[index].await(),
                entry["expect"] ?: emptyMap<String, Any?>(),
                "$label ${nameOf(call)}$suffix",
            )
        }
    }

    // Calls

    private fun nameOf(call: Any?): String = call["name"] as? String ?: "?"

    private suspend fun run(raw: Any?, label: String): Settled {
        val call = world.resolve(raw)

        return when (nameOf(call)) {
            "sign_in" -> signIn(call, label)
            "handle_redirect" -> handleRedirect(call, label)
            "sign_out" -> signOut()
            "start" ->
                throw NotExpressible(
                    label,
                    "start resumes Canopy's session through the browser (silent_resume)",
                )
            else -> settle { direct(call) }
        }
    }

    private suspend fun signIn(call: Any?, label: String): Settled {
        if (call.has("return_to")) {
            throw NotExpressible(
                label,
                "sign_in names return_to, an address the client holds across the redirect and " +
                    "hands back with the answer. A native signIn() returns to its own caller, so " +
                    "CanopyClient has no return_to.",
            )
        }

        val options =
            SignInOptions(
                prompt = SignInOptions.Prompt.entries.firstOrNull { it.value == call["prompt"] },
                organization = call["organization"] as? String,
                loginHint = call["login_hint"] as? String,
                uiLocales = call["ui_locales"] as? String,
            )
        val (task, opened) = startWithBrowser { client.signIn(options) }

        if (opened) {
            signInWaiting = task

            return Settled.Value(null)
        }

        return task.await()
    }

    private suspend fun handleRedirect(call: Any?, label: String): Settled {
        val pairs =
            (call["query"] as? Map<*, *>).orEmpty().map { (key, value) ->
                key.toString() to (value as? String ?: Json.write(value))
            }
        val url = address(call["url"] as? String ?: "", pairs)
        val query = queryOf(url)
        val waiting =
            signInWaiting
                ?: throw NotExpressible(
                    label,
                    "handle_redirect with no sign-in waiting on the browser. A native app receives " +
                        "the redirect only as the answer to the Custom Tab its own signIn() opened, " +
                        "once; there is no other way to hand the client an address.",
                )

        if (query["state"] == null || (query["code"] == null && query["error"] == null)) {
            throw NotExpressible(
                label,
                "handle_redirect with an address that carries no answer, after which the case " +
                    "expects the sign-in to stay open. The browser comes back once, so a native " +
                    "sign-in cannot stay open; CanopyClient ends it with CanopyError.Cancelled.",
            )
        }

        world.resolveSheet(Result.success(url))
        signInWaiting = null

        return when (val settled = waiting.await()) {
            is Settled.Value -> Settled.Value(mapOf("status" to "signed-in"))
            is Settled.Failed ->
                if (settled.error["kind"] == "refused") {
                    Settled.Value(mapOf("status" to "error", "error" to settled.error))
                } else {
                    settled
                }
        }
    }

    /**
     * Sign out, answering the end-session browser as Canopy does: with a post-logout address, it
     * sends the browser there with the `state` it was given; without one, it shows its signed-out
     * page and the person closes it.
     */
    private suspend fun signOut(): Settled {
        val (task, opened) = startWithBrowser { client.signOut() }

        if (opened) {
            val state = world.navigations.lastOrNull()?.let { queryOf(it)["state"] }
            val postLogout = testCase["client"]["post_logout_redirect_uri"] as? String

            if (postLogout != null) {
                world.resolveSheet(
                    Result.success(
                        address(postLogout, state?.let { listOf("state" to it) } ?: emptyList())
                    )
                )
            } else {
                world.resolveSheet(Result.failure(CanopyError.Cancelled()))
            }
        }

        return task.await()
    }

    /** Start `body` and return once it has opened the browser, or has finished without. */
    private fun startWithBrowser(body: suspend () -> Unit): Pair<Deferred<Settled>, Boolean> {
        val task = scope.start { body() }.settled { null }

        scope.runCurrent()

        return task to world.sheetIsOpen
    }

    /** A call that needs no browser, made on the client. */
    private suspend fun direct(call: Any?): Any? {
        val nodeId = call["node_id"] as? String
        val permission = call["permission"] as? String ?: ""

        return when (nameOf(call)) {
            "get_access_token" -> client.getAccessToken()
            "refresh" -> {
                client.refresh()
                null
            }
            "check_permission" -> client.checkPermission(permission, nodeId)
            "check_permissions" ->
                client.checkPermissions(
                    (call["checks"] as? List<*>).orEmpty().map {
                        PermissionCheck(it["permission"] as? String ?: "", it["node_id"] as? String)
                    }
                )
            "permission_state" -> stateJson(client.getPermissionState(permission, nodeId))
            "list_permissions" -> client.listPermissions()
            "list_organizations" -> client.listOrganizations().map { organizationJson(it) }
            "organizations_state" -> organizationsStateJson(client.getOrganizationsState())
            else -> "the replay does not know the call ${nameOf(call)}"
        }
    }

    private suspend fun settle(body: suspend () -> Any?): Settled =
        try {
            Settled.Value(body())
        } catch (error: Throwable) {
            Settled.Failed(errorJson(error))
        }

    private fun <T> Deferred<Result<T>>.settled(map: (T) -> Any? = { it }): Deferred<Settled> =
        scope.async {
            await().fold({ Settled.Value(map(it)) }, { Settled.Failed(errorJson(it)) })
        }

    // Checking

    /** What a call did, against what the case says it does. */
    private fun checkCall(settled: Settled, expect: Any?, label: String) {
        if (expect.has("error")) {
            val expectedError = expect["error"]

            when (settled) {
                is Settled.Failed ->
                    expectEqual(label, asExpected(settled.error, expectedError), expectedError)
                is Settled.Value ->
                    expectEqual(label, mapOf("result" to settled.result), expectedError)
            }

            return
        }

        val expected = if (expect.has("result")) world.resolve(expect["result"]) else NOTHING

        when (settled) {
            is Settled.Failed ->
                expectEqual(
                    label,
                    mapOf("error" to settled.error),
                    expected.takeUnless { it === NOTHING },
                )
            is Settled.Value ->
                if (expected !== NOTHING) {
                    expectEqual(label, narrow(settled.result, expected), expected)
                }
        }
    }

    /** What a step left behind: the session, its reported ends and any navigation. */
    private suspend fun checkEffects(
        effects: Any?,
        navigatedFrom: Int,
        endedFrom: Int,
        label: String,
    ) {
        val navigations = world.navigations.drop(navigatedFrom)

        if (effects.has("navigation")) {
            val navigation = effects["navigation"]

            expectEqual("$label navigations", navigations.size, 1)

            navigations.firstOrNull()?.let { first ->
                expectEqual("$label navigation", originAndPath(first), navigation["url"])
                world.matchQuery(queryOf(first), navigation["query"], "$label navigation query")
            }
        } else {
            expectEqual("$label navigations", navigations, emptyList<String>())
        }

        val expectedEnded = effects["session_ended"] as? List<*> ?: emptyList<Any?>()
        val reported =
            ended.drop(endedFrom).mapIndexed { index, error ->
                asExpected(
                    errorJson(error),
                    expectedEnded.getOrNull(index) ?: emptyMap<String, Any?>(),
                )
            }

        expectEqual("$label session ended", reported, expectedEnded)

        val session = effects["session"] as? Map<*, *> ?: return
        val snapshot = client.getSnapshot()
        val actual = LinkedHashMap<String, Any?>()
        val expected = LinkedHashMap<String, Any?>()

        for ((key, value) in session) {
            val name = key.toString()

            actual[name] =
                when (name) {
                    "signed_in" -> client.isSignedIn()
                    "status" -> statusName(snapshot.status)
                    "error" -> snapshot.error?.let { asExpected(errorJson(it), value) }
                    "id_token" -> client.getClaims()?.toMap()
                    "access_token" -> client.getAccessTokenClaims()?.toMap()
                    else -> "not reported"
                }
            expected[name] =
                if (name == "id_token" || name == "access_token") {
                    world.claimsOf(value as? String ?: "")
                } else {
                    value
                }
        }

        expectEqual("$label session", actual, expected)
    }

    private fun expectEqual(label: String, actual: Any?, expected: Any?) {
        if (canonical(actual) != canonical(expected)) {
            problems += "$label: got ${Json.write(actual)}, expected ${Json.write(expected)}"
        }
    }

    private fun address(base: String, pairs: List<Pair<String, String>>): String {
        if (pairs.isEmpty()) {
            return base
        }

        val separator = if (base.contains("?")) "&" else "?"

        return base + separator + FormEncoding.encode(pairs)
    }

    companion object {
        /** The calls that reach the session directly, as one call each. */
        val SESSION_CALLS =
            setOf(
                "get_access_token",
                "refresh",
                "check_permission",
                "check_permissions",
                "list_permissions",
                "list_organizations",
            )

        /** No expected result: the case does not say. */
        val NOTHING = Any()
    }
}

/** An error as the cases write it: what kind, and what the client says of it. */
private fun errorJson(error: Throwable): Map<String, Any?> =
    when (error) {
        is CanopyError.Refused ->
            buildMap {
                put("kind", "refused")
                put("code", error.code)
                error.status?.let { put("status", it) }
                error.retryAfterSeconds?.let { put("retry_after_seconds", it) }
            }
        is CanopyError.Unreachable -> mapOf("kind" to "unreachable")
        is CanopyError.Cancelled -> mapOf("kind" to "cancelled")
        is CanopyError.UnsupportedRedirectUri ->
            mapOf("kind" to "unsupported redirect URI ${error.uri}")
        else -> mapOf("kind" to "not a CanopyError: $error")
    }

/** Only the fields an expected error names are compared. */
private fun asExpected(actual: Any?, expected: Any?): Any? {
    val keys = (expected as? Map<*, *>)?.keys ?: return actual

    if (actual !is Map<*, *>) {
        return actual
    }

    return keys.associate { it.toString() to actual[it.toString()] }
}

/** A result, with every `error` inside it narrowed to what the case names. */
private fun narrow(actual: Any?, expected: Any?): Any? {
    if (actual is List<*> && expected is List<*>) {
        return actual.mapIndexed { index, value -> narrow(value, expected.getOrNull(index)) }
    }

    if (actual !is Map<*, *> || expected !is Map<*, *>) {
        return actual
    }

    return actual.entries.associate { (key, value) ->
        val name = key.toString()

        name to
            if (name == "error" && expected.has("error")) {
                asExpected(value, expected["error"])
            } else {
                narrow(value, expected[name])
            }
    }
}

private fun statusName(status: SessionSnapshot.Status): String =
    when (status) {
        SessionSnapshot.Status.LOADING -> "loading"
        SessionSnapshot.Status.SIGNED_IN -> "signed-in"
        SessionSnapshot.Status.SIGNED_OUT -> "signed-out"
    }

private fun stateJson(state: PermissionState): Map<String, Any?> =
    when (state) {
        PermissionState.Loading -> mapOf("status" to "loading")
        PermissionState.Allowed -> mapOf("status" to "allowed")
        is PermissionState.Denied -> mapOf("status" to "denied", "reason" to state.reason)
        is PermissionState.Error -> mapOf("status" to "error", "error" to errorJson(state.error))
    }

private fun organizationJson(organization: Organization): Map<String, Any?> =
    mapOf(
        "id" to organization.id,
        "name" to organization.name,
        "slug" to organization.slug,
        "roles" to organization.roles.map { mapOf("id" to it.id, "name" to it.name) },
        "administers" to organization.administers,
        "portal_access" to organization.portalAccess,
    )

private fun organizationsStateJson(state: OrganizationsState): Map<String, Any?> =
    when (state) {
        OrganizationsState.Loading -> mapOf("status" to "loading")
        is OrganizationsState.Loaded ->
            mapOf(
                "status" to "loaded",
                "organizations" to state.organizations.map { organizationJson(it) },
            )
        is OrganizationsState.Error -> mapOf("status" to "error", "error" to errorJson(state.error))
    }
