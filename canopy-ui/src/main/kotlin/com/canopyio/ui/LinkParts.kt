package com.canopyio.ui

import java.net.URI
import java.net.URLDecoder

/**
 * An emailed link as the form reads it: the page its path's last segment names, and its `token`
 * query parameter, empty when it has none.
 */
internal data class LinkParts(val page: String, val token: String) {
    companion object {
        const val VERIFY_EMAIL: String = "verify-email"
        const val RESET_PASSWORD: String = "reset-password"
        const val ACCEPT_INVITE: String = "accept-invite"

        /** `url` read; one that does not parse names no page and no token. */
        fun of(url: String): LinkParts {
            val parsed = runCatching { URI(url) }.getOrNull() ?: return LinkParts("", "")
            val page = parsed.rawPath.orEmpty().trimEnd('/').substringAfterLast('/')
            val token =
                parsed.rawQuery
                    .orEmpty()
                    .split('&')
                    .map { it.split('=', limit = 2) }
                    .firstOrNull { it.first() == "token" }
                    ?.getOrNull(1)
                    ?.let { URLDecoder.decode(it, "UTF-8") }
                    .orEmpty()

            return LinkParts(page, token)
        }
    }
}
