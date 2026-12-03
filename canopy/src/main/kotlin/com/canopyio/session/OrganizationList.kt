package com.canopyio.session

import com.canopyio.Organization
import com.canopyio.OrganizationsState
import com.canopyio.canopyError
import com.canopyio.generated.IdentityOrganizationResponse
import com.canopyio.generated.PageMeta
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * The person's organizations, held by the session: read from the API once and held until the token
 * changes or the person signs out, like a permission answer. One request per 100 organizations,
 * never on a timer, and a failure held before it is asked again.
 */
internal class OrganizationList {
    var state: OrganizationsState = OrganizationsState.Loading
    var reading: Deferred<List<Organization>>? = null

    /** When a failed read may be asked again, in milliseconds since the epoch. */
    var retryAt: Long = Long.MIN_VALUE
    var generation: Int = 0

    companion object {
        /** The most the API returns on one page; the list is read a page at a time. */
        const val PAGE_SIZE: Int = 100
    }
}

private const val ORGANIZATIONS_PATH = "/v1/identity/auth/organizations"

/** The organizations, asking the API only when nothing is held. */
internal suspend fun Session.listOrganizations(): List<Organization> {
    when (val state = organizations.state) {
        is OrganizationsState.Loaded -> return state.organizations
        is OrganizationsState.Error ->
            if (clock.now() < organizations.retryAt) {
                throw state.error
            }
        OrganizationsState.Loading -> Unit
    }

    organizations.reading?.let {
        return it.await()
    }

    val generation = organizations.generation
    val task = scope.async { readOrganizations(generation) }

    organizations.reading = task

    return task.await()
}

/** Forget what is held: the token changed, or nobody is signed in. */
internal fun Session.clearOrganizations() {
    organizations.generation += 1
    organizations.reading = null

    if (organizations.state != OrganizationsState.Loading) {
        organizations.state = OrganizationsState.Loading
        emit()
    }
}

private suspend fun Session.readOrganizations(generation: Int): List<Organization> {
    try {
        val list = readAllOrganizations()

        if (generation == organizations.generation) {
            organizations.reading = null
            organizations.state = OrganizationsState.Loaded(list)
            emit()
        }

        return list
    } catch (cancelled: CancellationException) {
        throw cancelled
    } catch (error: Exception) {
        val failure = canopyError(error)

        if (generation == organizations.generation) {
            organizations.reading = null
            organizations.state = OrganizationsState.Error(failure)
            organizations.retryAt = retryAt(failure, clock.now())
            emit()
        }

        throw failure
    }
}

private suspend fun Session.readAllOrganizations(): List<Organization> {
    val token = accessToken() ?: return emptyList()
    val list = ArrayList<Organization>()
    var page = 1

    while (true) {
        val (items, pagination) =
            apiRequest(
                "$ORGANIZATIONS_PATH?page=$page&take=${OrganizationList.PAGE_SIZE}" +
                    "&sort_by=name&order=asc",
                token,
                "GET",
                null,
            ) { json ->
                val items = json.getJSONArray("items")
                val organizations =
                    List(items.length()) {
                        IdentityOrganizationResponse.fromJson(items.getJSONObject(it))
                    }
                val pagination =
                    if (json.isNull("pagination")) {
                        null
                    } else {
                        PageMeta.fromJson(json.getJSONObject("pagination"))
                    }

                organizations to pagination
            }

        list += items.map { it.toOrganization() }

        if (page >= (pagination?.pageCount ?: 1.0)) {
            return list
        }

        page += 1
    }
}

private fun IdentityOrganizationResponse.toOrganization(): Organization =
    Organization(
        id = id,
        name = name,
        slug = slug,
        roles = roles.map { Organization.Role(it.id, it.name) },
        administers = administers,
        portalAccess = portalAccess,
    )
