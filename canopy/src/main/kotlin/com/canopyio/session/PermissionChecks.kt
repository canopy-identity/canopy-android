package com.canopyio.session

import com.canopyio.CanopyError
import com.canopyio.PermissionCheck
import com.canopyio.PermissionState
import com.canopyio.canopyError
import com.canopyio.generated.IdentityPermissionCheck
import com.canopyio.generated.IdentityPermissionDecision
import com.canopyio.generated.IdentityPermissionEvaluate
import com.canopyio.support.Addresses
import com.canopyio.support.HttpReading
import com.canopyio.support.HttpRequest
import com.canopyio.support.Json
import com.canopyio.support.stringList
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.json.JSONException
import org.json.JSONObject

/**
 * The person's permission checks, held by the session: answered from the access token where it can,
 * else by the API, and held until the token changes.
 *
 * Every end user's app calls this, so its cost is the product's cost. Checks asked for together go
 * in one request, a check already held or on its way is never sent again, and nothing is re-read on
 * a timer: answers last until the access token is refreshed, the organization changes or the person
 * signs out. A permission removed meanwhile can leave a control showing until then; the checks
 * decide what a screen shows, and the application's API still refuses the action.
 */
internal class PermissionChecks {
    class HeldCheck(
        var state: PermissionState,
        val answer: CompletableDeferred<Boolean>,
        /** For an error: when a new call may ask again, in milliseconds since the epoch. */
        var retryAt: Long? = null,
    )

    class Queued(
        val check: PermissionCheck,
        val key: String,
        val answer: CompletableDeferred<Boolean>,
    )

    val held: MutableMap<String, HeldCheck> = HashMap()
    var queue: MutableList<Queued> = ArrayList()
    var flushing: Boolean = false
    var generation: Int = 0
    var listed: Deferred<List<String>>? = null

    companion object {
        /** The most checks one evaluate request carries; the API refuses more. */
        const val MAX_CHECKS_PER_REQUEST: Int = 100

        /**
         * How long a failed check waits before a new call may ask again, unless `Retry-After` says
         * longer. A failure is kept rather than retried on every recomposition, so a screen that
         * recomposes often cannot turn an outage or a rate limit into a stream of requests.
         */
        const val FAILED_CHECK_RETRY_MILLIS: Long = 30_000
    }
}

/** When a failed read may be asked again: 30 seconds, or longer if `Retry-After` says so. */
internal fun retryAt(error: CanopyError, now: Long): Long {
    val retryAfter = ((error.retryAfterSeconds ?: 0.0) * 1000).toLong()

    return now + maxOf(PermissionChecks.FAILED_CHECK_RETRY_MILLIS, retryAfter)
}

private const val EVALUATE_PATH = "/v1/identity/auth/me/permissions/evaluate"
private const val LIST_PATH = "/v1/identity/auth/me/permissions"

/** What is known about a check now, without asking. Stable until it changes. */
internal fun Session.permissionState(check: PermissionCheck): PermissionState =
    permissionFromToken(check)
        ?: permissions.held[permissionKey(check)]?.state
        ?: PermissionState.Loading

/** Whether the person holds the permission, asking the API only when needed. */
internal suspend fun Session.checkPermission(check: PermissionCheck): Boolean =
    askPermission(check).await()

/** Several checks, all asked before any is awaited, so they share a request. */
internal suspend fun Session.checkPermissions(checks: List<PermissionCheck>): List<Boolean> {
    val answers = checks.map { askPermission(it) }

    return answers.map { it.await() }
}

/** Every permission key the person holds anywhere in the Environment. */
internal suspend fun Session.listPermissions(): List<String> {
    permissions.listed?.let {
        return it.await()
    }

    val task = scope.async { readPermissionList() }

    permissions.listed = task

    try {
        return task.await()
    } catch (error: Throwable) {
        if (permissions.listed === task) {
            permissions.listed = null
        }

        throw error
    }
}

/** Forget every answer: the token changed, or nobody is signed in. */
internal fun Session.clearPermissions() {
    permissions.generation += 1
    permissions.listed = null

    // Checks still queued have not been sent; they are asked with the new token when the queue
    // flushes, so they stay.
    if (permissions.held.isNotEmpty()) {
        permissions.held.clear()
        emit()
    }
}

private fun Session.askPermission(check: PermissionCheck): Deferred<Boolean> {
    val fromToken = permissionFromToken(check)

    if (fromToken != null) {
        return CompletableDeferred(fromToken == PermissionState.Allowed)
    }

    val key = permissionKey(check)
    val existing = permissions.held[key]

    if (existing != null) {
        val waitOver = existing.retryAt?.let { it <= clock.now() } ?: false

        if (!waitOver) {
            return existing.answer
        }
    }

    val answer = CompletableDeferred<Boolean>()

    permissions.held[key] = PermissionChecks.HeldCheck(PermissionState.Loading, answer)
    permissions.queue.add(PermissionChecks.Queued(check, key, answer))
    schedulePermissionFlush()

    return answer
}

/**
 * The answer the token itself gives, when it gives one: an Environment-wide check from
 * `permissions`, a check at the token's organization from `org_permissions`. A key on the list is
 * held; a key off a list that did not overflow is not. Off a list that overflowed, the token cannot
 * say.
 */
private fun Session.permissionFromToken(check: PermissionCheck): PermissionState? {
    val claims = accessClaims ?: return null
    val nodeId =
        check.nodeId ?: return answer(claims.permissions, claims.permissionsOverflow, check)
    val organizationId = claims.organizationId

    if (organizationId != null && nodeId == organizationId) {
        return answer(
            claims.organizationPermissions,
            claims.organizationPermissionsOverflow,
            check,
        )
    }

    return null
}

private fun answer(
    list: List<String>?,
    overflow: Boolean,
    check: PermissionCheck,
): PermissionState? {
    if (list == null) {
        return null
    }

    if (check.permission in list) {
        return PermissionState.Allowed
    }

    return if (overflow) null else PermissionState.Denied("not_in_token")
}

private fun Session.schedulePermissionFlush() {
    if (permissions.flushing) {
        return
    }

    permissions.flushing = true

    scope.launch {
        try {
            clock.batchWindow()
        } catch (_: CancellationException) {
            // A cancelled wait ends early rather than stranding the queued checks.
        }

        permissions.flushing = false
        flushPermissions()
    }
}

private suspend fun Session.flushPermissions() {
    val batch = permissions.queue

    permissions.queue = ArrayList()

    if (batch.isEmpty()) {
        return
    }

    val token: String?

    try {
        token = accessToken()
    } catch (cancelled: CancellationException) {
        failAll(batch, canopyError(cancelled), permissions.generation)

        throw cancelled
    } catch (error: Exception) {
        failAll(batch, canopyError(error), permissions.generation)

        return
    }

    // Read after the token: a refresh on the way clears the answers, and the ones asked with the
    // new token belong to the new generation.
    val generation = permissions.generation

    if (token == null) {
        for (queued in batch) {
            store(queued, false, "signed_out", generation)
        }

        return
    }

    // One request per 100 checks, sent one after another so they leave in the order asked.
    for (chunk in batch.chunked(PermissionChecks.MAX_CHECKS_PER_REQUEST)) {
        evaluate(chunk, token, generation)
    }
}

private suspend fun Session.evaluate(
    chunk: List<PermissionChecks.Queued>,
    token: String,
    generation: Int,
) {
    val body =
        IdentityPermissionEvaluate(
            chunk.map { queued ->
                IdentityPermissionCheck(
                    permission = queued.check.permission,
                    scope =
                        if (queued.check.nodeId == null) {
                            IdentityPermissionCheck.Scope.APP_WIDE
                        } else {
                            IdentityPermissionCheck.Scope.NODE
                        },
                    nodeId = queued.check.nodeId,
                )
            }
        )

    try {
        val decisions =
            apiRequest(EVALUATE_PATH, token, "POST", body.toJson().toString()) { json ->
                val items = json.getJSONArray("items")

                List(items.length()) {
                    IdentityPermissionDecision.fromJson(items.getJSONObject(it))
                }
            }

        chunk.forEachIndexed { index, queued ->
            val decision = decisions.getOrNull(index)

            store(queued, decision?.allowed ?: false, decision?.denialReason, generation)
        }
    } catch (cancelled: CancellationException) {
        failAll(chunk, canopyError(cancelled), generation)

        throw cancelled
    } catch (error: Exception) {
        failAll(chunk, canopyError(error), generation)
    }
}

private fun Session.store(
    queued: PermissionChecks.Queued,
    allowed: Boolean,
    reason: String?,
    generation: Int,
) {
    queued.answer.complete(allowed)

    if (generation != permissions.generation) {
        return
    }

    val state = if (allowed) PermissionState.Allowed else PermissionState.Denied(reason)
    val existing = permissions.held[queued.key]

    if (existing != null) {
        existing.state = state
    } else {
        permissions.held[queued.key] =
            PermissionChecks.HeldCheck(state, CompletableDeferred(allowed))
    }

    emit()
}

private fun Session.failAll(
    batch: List<PermissionChecks.Queued>,
    error: CanopyError,
    generation: Int,
) {
    for (queued in batch) {
        queued.answer.completeExceptionally(error)

        if (generation != permissions.generation) {
            continue
        }

        val existing = permissions.held[queued.key] ?: continue

        existing.state = PermissionState.Error(error)
        existing.retryAt = retryAt(error, clock.now())
    }

    if (generation == permissions.generation) {
        emit()
    }
}

private suspend fun Session.readPermissionList(): List<String> {
    val token = accessToken() ?: return emptyList()

    return apiRequest(LIST_PATH, token, "GET", null) { json ->
        Json.normalize(json.get("items")).stringList()
            ?: throw JSONException("items is not a list of strings")
    }
}

/**
 * One call to the signed-in person's own routes, with the token as a bearer. A refusal throws
 * `Refused` with the API's code and any `Retry-After`; no answer at all, or a successful one that
 * does not read, throws `Unreachable`.
 */
internal suspend fun <T> Session.apiRequest(
    path: String,
    token: String,
    method: String,
    body: String?,
    read: (JSONObject) -> T,
): T {
    val url = apiOrigin + path
    val headers = LinkedHashMap<String, String>()

    headers["Authorization"] = "Bearer $token"

    if (body != null) {
        headers["Content-Type"] = "application/json"
    }

    headers["Accept"] = "application/json"

    val response =
        HttpReading.send(
            HttpRequest(method, url, headers, body?.toByteArray(Charsets.UTF_8)),
            transport,
        )

    if (!response.isSuccess) {
        throw HttpReading.apiRefusal(response, HttpReading.json(response, url))
    }

    return HttpReading.decode(response, Addresses.withoutQuery(url), read)
}

private fun permissionKey(check: PermissionCheck): String {
    val nodeId = check.nodeId

    return if (nodeId != null) {
        "node\u0000$nodeId\u0000${check.permission}"
    } else {
        "app_wide\u0000${check.permission}"
    }
}
