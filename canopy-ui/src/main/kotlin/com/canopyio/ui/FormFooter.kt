package com.canopyio.ui

import com.canopyio.DirectAuthBranding

/**
 * What the form draws under its card, as the web form's `footerLinks` does: the support, terms and
 * privacy links the branding sets, in that order, each only when its address is one the API takes
 * for its field, then the attribution mark while the branding keeps it.
 */
internal data class FormFooter(val items: List<Item>) {
    /** One thing in the footer's row, in the order it is drawn. */
    sealed class Item {
        /** A link that opens outside the form. */
        data class Link(val label: String, val url: String) : Item()

        /** The attribution mark, with what a screen reader says for it. */
        data class Attribution(val label: String) : Item()
    }

    /** The links, without the mark. */
    val links: List<Item.Link>
        get() = items.filterIsInstance<Item.Link>()

    /** What a screen reader says for the attribution mark, when it is drawn. */
    val attribution: String?
        get() = items.filterIsInstance<Item.Attribution>().firstOrNull()?.label

    companion object {
        /** The footer, or `null` when there is none of it or no words to draw it with. */
        fun of(branding: DirectAuthBranding?, words: Words?): FormFooter? {
            if (branding == null || words == null) {
                return null
            }

            val entries =
                listOf(
                    Triple(branding.supportUrl, WordingKey.SHELL_NEED_HELP, FooterAddress.SUPPORT),
                    Triple(branding.termsUrl, WordingKey.SHELL_TERMS, FooterAddress.POLICY),
                    Triple(branding.privacyUrl, WordingKey.SHELL_PRIVACY, FooterAddress.POLICY),
                )
            val items: MutableList<Item> =
                entries
                    .mapNotNull { (address, key, rule) ->
                        if (address != null && rule.admits(address)) {
                            Item.Link(words.get(key), address)
                        } else {
                            null
                        }
                    }
                    .toMutableList()

            if (branding.attribution) {
                items.add(Item.Attribution(words.get(WordingKey.SHELL_ATTRIBUTION)))
            }

            return if (items.isEmpty()) null else FormFooter(items)
        }
    }
}

/**
 * The addresses the API takes for a footer link, as the web form checks them before drawing one.
 */
internal enum class FooterAddress(private val rule: Regex) {
    /** `support_url`: an https address or a `mailto:` address (`SUPPORT_ADDRESS`). */
    SUPPORT(Regex("""^(https://\S+|mailto:[^\s@]+@[^\s@]+\.[^\s@]+)$""")),

    /**
     * `terms_url` and `privacy_url`: an absolute https address, `https` in any case, with no space,
     * `<` or `>` (`POLICY_ADDRESS`).
     */
    POLICY(Regex("""^https://[^\s<>/?#][^\s<>]*$""", RegexOption.IGNORE_CASE));

    // `matches` takes the whole address, as JavaScript's `$` without the multiline flag does.
    fun admits(address: String): Boolean = rule.matches(address)
}
