package com.canopyio.ui

import kotlinx.coroutines.CoroutineScope
import org.junit.Assert.assertNotNull

/** The models the screen tests drive, and what they read back from what a model draws. */
internal object FormModels {
    /** The address of an emailed link to the page `page`, with `token` when there is one. */
    fun link(page: String, token: String? = null): CanopySignInStart.Link =
        CanopySignInStart.Link(
            "https://app.example.test/$page" + (token?.let { "?token=$it" } ?: "")
        )

    /** A form over `calls`, opened at `start`, its outcomes noted in `outcomes`. */
    fun model(
        scope: CoroutineScope,
        calls: FakeCalls,
        start: CanopySignInStart = CanopySignInStart.SignIn,
        outcomes: MutableList<CanopySignInOutcome> = mutableListOf(),
    ): SignInModel =
        SignInModel(
            scope = scope,
            calls = calls,
            start = start,
            options = CanopySignInOptions(returnUrl = "com.example.app://signed-in"),
            platform = FormPlatform(passkeys = false, webAuthn = true),
            deviceLanguages = listOf("en"),
            onOutcome = { outcomes += it },
        )
}

/** Every block drawn now, those inside disclosures included. */
internal val SignInModel.blocks: List<Block>
    get() {
        val found = mutableListOf<Block>()
        val pending = ArrayDeque(content?.sections?.flatten().orEmpty())

        while (pending.isNotEmpty()) {
            val block = pending.removeFirst()

            found += block

            if (block is Block.Disclosure) {
                pending.addAll(block.blocks)
            }
        }

        return found
    }

/** The text or code field `key` drawn now. */
internal fun SignInModel.field(key: FieldKey): FieldBlock {
    val found =
        blocks
            .mapNotNull {
                when (it) {
                    is Block.Field -> it.field
                    is Block.CodeField -> it.field
                    else -> null
                }
            }
            .firstOrNull { it.key == key }

    assertNotNull("no field $key on ${state?.page}", found)

    return found!!
}

/** The sign-up field `key` drawn now, a name or one of the Environment's own. */
internal fun SignInModel.signupField(key: FieldKey): SignupFieldBlock {
    val found =
        blocks
            .flatMap {
                when (it) {
                    is Block.SignupField -> listOf(it.field)
                    is Block.Pair -> listOf(it.start, it.end)
                    else -> emptyList()
                }
            }
            .firstOrNull { it.key == key }

    assertNotNull("no sign-up field $key on ${state?.page}", found)

    return found!!
}

/** The buttons drawn now. */
internal val SignInModel.buttons: List<ButtonBlock>
    get() = blocks.filterIsInstance<Block.Button>().map { it.button }

/** The words for `key` in the language shown. */
internal fun SignInModel.word(key: WordingKey): String = words!!.get(key)
