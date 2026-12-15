package com.canopyio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.canopyio.CanopyError
import com.canopyio.DirectAuthConfig
import com.canopyio.DirectAuthText
import com.canopyio.DirectAuthTheme
import org.json.JSONArray
import org.json.JSONObject

/**
 * How the catalog draws a state. Debug builds only: the published library has no catalog.
 *
 * @property dark the dark scheme, whatever the device's.
 * @property rightToLeft the words drawn right to left.
 * @property brand the look with a brand name and an accent of its own.
 * @property card the bordered card a wide screen draws, rather than the compact one a phone draws.
 * @property bare no switches over the state, for a clean screenshot.
 */
public data class CanopyCatalogLook(
    val dark: Boolean = false,
    val rightToLeft: Boolean = false,
    val brand: Boolean = false,
    val card: Boolean = false,
    val bare: Boolean = false,
)

/**
 * Every state the screen tests draw, listed by group, the account form's after the sign-in form's,
 * then the loading and failed-load states; tapping one shows it full screen, drawn by the real
 * views, where typing works but nothing is sent. On a state with a way back, the system's back is
 * taken as the forms take it, and opens the first state of the group the way back leads to. Debug
 * builds only: the published library has no catalog.
 *
 * @param config the configuration as `GET /v1/identity/auth/config` answers it (its `data`).
 * @param text the words as `GET /v1/identity/auth/config/text` answers it (its `data`).
 * @param theme the look as `GET /v1/identity/auth/config/theme` answers it (its `data`).
 * @param rightToLeftText the words of a right-to-left language as the same read answers it, for the
 *   RTL switch, the account form's words among them; `null` draws [text] right to left.
 * @param accountText the account form's words, as the text read naming the account form answers it
 *   (its `data`); `null` draws the account form's states in [text].
 * @param state the state to open on, as `<group>/<state>`, or `null` for the list.
 * @param look the switches to open with.
 */
@Composable
public fun CanopySignInCatalog(
    config: String,
    text: String,
    theme: String,
    rightToLeftText: String? = null,
    state: String? = null,
    look: CanopyCatalogLook = CanopyCatalogLook(),
    accountText: String? = null,
) {
    val catalog =
        remember(config, text, theme, rightToLeftText, accountText) {
            runCatching { SignInCatalog(config, text, theme, rightToLeftText, accountText) }
        }
    var shown by rememberSaveable { mutableStateOf(state) }
    var switches by remember { mutableStateOf(look) }
    val loaded = catalog.getOrElse { error ->
        BasicText(error.toString(), Modifier.padding(16.dp))

        return
    }
    val id = shown

    if (id == null) {
        CatalogList(loaded) { shown = it }

        return
    }

    val entry = loaded.entry(id)

    if (entry == null) {
        BasicText(
            "No state $id",
            Modifier.safeDrawingPadding().padding(16.dp).clickable { shown = null },
        )

        return
    }

    // The switches keep clear of the status bar, and the state below them draws as a form under
    // a bar of the app's own does: that inset is taken.
    val top = WindowInsets.safeDrawing.only(WindowInsetsSides.Top)

    Column(Modifier.fillMaxSize()) {
        if (!switches.bare) {
            Box(Modifier.background(Color(0xFFEFEFEF)).windowInsetsPadding(top)) {
                CatalogSwitches(id, switches, { switches = it }) { shown = null }
            }
        }

        Box(
            Modifier.weight(1f)
                .then(if (switches.bare) Modifier else Modifier.consumeWindowInsets(top))
        ) {
            CatalogScreen(loaded, entry, switches) { action ->
                val group =
                    if (action == FormAction.BackToSecurity) "account-security" else "sign-in"

                shown = loaded.groups.first { it.first == group }.second.first().id
            }
        }
    }
}

/** One state: the screen to draw, or a load state. */
internal sealed class CatalogEntry {
    abstract val id: String

    data class Screen(
        override val id: String,
        val state: SignInState,
        val fields: FormFields = FormFields(),
        val activity: Activity? = null,
        val config: DirectAuthConfig? = null,
        val returnUrl: Boolean = true,
        val showsCancel: Boolean = false,
        /** Who the client holds a session for, which an invitation for someone else names. */
        val signedInEmail: String? = null,
        /** The moment the state is drawn at, which decides whether access has started. */
        val now: java.util.Date? = null,
    ) : CatalogEntry()

    /** One state of the account form. */
    data class Account(val entry: AccountCatalogEntry) : CatalogEntry() {
        override val id: String
            get() = entry.id
    }

    data class Loading(override val id: String) : CatalogEntry()

    /**
     * A failed load: in the Environment's look and words when `themed`, else in the built-in ones;
     * with Cancel when `showsCancel`; with every footer link and the mark under it when `footer`.
     */
    data class Failed(
        override val id: String,
        val themed: Boolean,
        val showsCancel: Boolean = true,
        val footer: Boolean = false,
    ) : CatalogEntry()

    /** A failed load of the account form, its failure as given. */
    data class AccountFailed(override val id: String, val failure: LoadFailure) : CatalogEntry()
}

/** The states, built from the recorded configuration, words and look. */
internal class SignInCatalog(
    configJson: String,
    textJson: String,
    themeJson: String,
    rightToLeftJson: String? = null,
    accountJson: String? = null,
) {
    private val configObject = JSONObject(configJson)
    val config: DirectAuthConfig = configWith(emptyMap())
    val text: DirectAuthText = DirectAuthText.fromJson(JSONObject(textJson))
    val rightToLeft: DirectAuthText =
        DirectAuthText.fromJson(JSONObject(rightToLeftJson ?: textJson).put("direction", "rtl"))
    /** The account form's words, or the sign-in form's where none were given. */
    val accountText: DirectAuthText = DirectAuthText.fromJson(JSONObject(accountJson ?: textJson))
    val theme: DirectAuthTheme = DirectAuthTheme.fromJson(JSONObject(themeJson))
    val bareCard: DirectAuthTheme =
        DirectAuthTheme.fromJson(
            JSONObject(themeJson)
                .put(
                    "card",
                    JSONObject()
                        .put("bordered", false)
                        .put("border_width", 0)
                        .put("shadow", JSONArray()),
                )
        )
    val brandTheme: DirectAuthTheme =
        DirectAuthTheme.fromJson(
            JSONObject(themeJson)
                .put("brand", JSONObject().put("name", "Northwind").put("logo", JSONObject.NULL))
        )

    /** The configuration with every way a phone form offers turned on, and `changes` over it. */
    fun configWith(changes: Map<String, Any?>): DirectAuthConfig {
        val json = JSONObject(configObject.toString())

        (EVERY_WAY + changes).forEach { (key, value) -> json.put(key, value ?: JSONObject.NULL) }

        return DirectAuthConfig.fromJson(json)
    }

    /**
     * The load states: reading the Environment, and a read that failed, themed and not, with Cancel
     * and without, and once with the footer under it.
     */
    private val loads: List<CatalogEntry> =
        listOf(
            CatalogEntry.Loading("load/loading"),
            CatalogEntry.Failed("load/failed", themed = true),
            CatalogEntry.Failed("load/failed-no-cancel", themed = true, showsCancel = false),
            CatalogEntry.Failed(
                "load/failed-footer",
                themed = true,
                showsCancel = false,
                footer = true,
            ),
            CatalogEntry.Failed("load/failed-unthemed", themed = false),
            CatalogEntry.Failed(
                "load/failed-unthemed-no-cancel",
                themed = false,
                showsCancel = false,
            ),
        )

    /** The configuration whose branding carries every footer link and the mark. */
    private val footed: DirectAuthConfig = CatalogStates(configObject, Words(text)).everyFooter()

    /** The failure a failed load draws, in `words` where it is themed. */
    fun failure(entry: CatalogEntry.Failed, words: Words): LoadFailure =
        LoadFailure(
            CanopyError.Unreachable("https://example.test", "offline"),
            if (entry.themed) words.get(WordingKey.COMMON_GENERIC_ERROR) else FallbackWords.MESSAGE,
            if (entry.themed) words.get(WordingKey.CAPTCHA_RELOAD) else FallbackWords.RETRY,
            if (entry.themed) words.get(WordingKey.COMMON_CANCEL) else FallbackWords.CANCEL,
            FormFooter.of((if (entry.footer) footed else config).branding, words),
        )

    /** Every state, by group, in the recorded words. */
    val groups: List<Pair<String, List<CatalogEntry>>> = groupsIn(Words(text), Words(accountText))

    /**
     * Every state, by group, the sign-in form's alerts written in `words` and the account form's
     * states in `accountWords`.
     */
    fun groupsIn(words: Words, accountWords: Words): List<Pair<String, List<CatalogEntry>>> {
        val states = CatalogStates(configObject, words).build()
        val byGroup = states.groupBy { it.id.substringBefore('/') }
        val account =
            AccountCatalogStates(configObject, accountWords).build().map {
                CatalogEntry.Account(it)
            }
        val footer = FormFooter.of(config.branding, accountWords)
        val accountLoads =
            AccountCatalogStates.loads(accountWords, footer).map { (id, failure) ->
                CatalogEntry.AccountFailed(id, failure)
            }

        return byGroup.toList() +
            account.groupBy { it.id.substringBefore('/') }.toList() +
            listOf("load" to loads + accountLoads)
    }

    fun entry(id: String): CatalogEntry? = groups.flatMap { it.second }.firstOrNull { it.id == id }

    companion object {
        private val EVERY_WAY: Map<String, Any?> =
            mapOf(
                "password_login_enabled" to true,
                "email_otp_login_enabled" to true,
                "passkey_login_enabled" to true,
                "native_passkeys_available" to true,
                "sso_login_enabled" to true,
                "allow_self_signup" to true,
                "social_providers" to
                    JSONArray(
                        listOf(
                                "google" to "Google",
                                "github" to "GitHub",
                                "microsoft" to "Microsoft",
                            )
                            .map { (kind, name) ->
                                JSONObject()
                                    .put("slug", kind)
                                    .put("kind", kind)
                                    .put("display_name", name)
                            }
                    ),
            )
    }
}

@Composable
private fun CatalogList(catalog: SignInCatalog, open: (String) -> Unit) {
    val heading = TextStyle(fontSize = 13.sp, color = Color.Gray)
    val row = TextStyle(fontSize = 17.sp)

    LazyColumn(Modifier.fillMaxSize().background(Color.White).safeDrawingPadding()) {
        item {
            BasicText("Form states", Modifier.padding(16.dp), style = TextStyle(fontSize = 28.sp))
        }

        for ((group, entries) in catalog.groups) {
            item {
                BasicText(
                    group,
                    Modifier.padding(start = 16.dp, top = 16.dp, bottom = 4.dp),
                    style = heading,
                )
            }
            items(entries) { entry ->
                BasicText(
                    entry.id.substringAfter('/'),
                    Modifier.fillMaxWidth()
                        .clickable { open(entry.id) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    style = row,
                )
            }
        }
    }
}

@Composable
private fun CatalogSwitches(
    id: String,
    look: CanopyCatalogLook,
    change: (CanopyCatalogLook) -> Unit,
    close: () -> Unit,
) {
    val style = TextStyle(fontSize = 13.sp)
    val switch =
        @Composable { label: String, on: Boolean, flip: () -> Unit ->
            BasicText(
                if (on) "[$label]" else label,
                Modifier.clickable(onClick = flip).padding(horizontal = 6.dp, vertical = 8.dp),
                style = style,
            )
        }

    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
        switch("< $id", false, close)
        switch("dark", look.dark) { change(look.copy(dark = !look.dark)) }
        switch("rtl", look.rightToLeft) { change(look.copy(rightToLeft = !look.rightToLeft)) }
        switch("brand", look.brand) { change(look.copy(brand = !look.brand)) }
        switch("card", look.card) { change(look.copy(card = !look.card)) }
        switch("bare", look.bare) { change(look.copy(bare = !look.bare)) }
    }
}

@Composable
private fun CatalogScreen(
    catalog: SignInCatalog,
    entry: CatalogEntry,
    look: CanopyCatalogLook,
    back: (FormAction) -> Unit,
) {
    val text = if (look.rightToLeft) catalog.rightToLeft else catalog.text
    val theme = if (look.brand) catalog.brandTheme else catalog.theme
    val appearance =
        CanopyFormAppearance(
            colorScheme = if (look.dark) CanopyColorScheme.DARK else CanopyColorScheme.LIGHT,
            accent =
                if (look.brand) CanopyColorPair(Color(0xFF0F766E), Color(0xFF5EEAD4)) else null,
        )
    val words = Words(text)
    val accountText = if (look.rightToLeft) catalog.rightToLeft else catalog.accountText
    // The state again with its alerts in the words drawn.
    val shown =
        catalog
            .groupsIn(words, Words(accountText))
            .flatMap { it.second }
            .firstOrNull { it.id == entry.id } ?: entry
    val account = shown is CatalogEntry.Account || shown is CatalogEntry.AccountFailed

    WordsDirection(if (account) accountText else text) {
        CardFrame(look.card, theme) {
            when (val entry = shown) {
                is CatalogEntry.Loading -> FormStatusView(null, false, theme, appearance) {}
                is CatalogEntry.Failed ->
                    FormStatusView(
                        catalog.failure(entry, words),
                        entry.showsCancel,
                        if (entry.themed) theme else null,
                        appearance,
                    ) {}
                is CatalogEntry.AccountFailed -> {
                    val themed = entry.id == "load/account-failed"

                    FormStatusView(entry.failure, false, if (themed) theme else null, appearance) {}
                }
                is CatalogEntry.Account -> {
                    var fields by remember(entry) { mutableStateOf(entry.entry.fields) }
                    val content = entry.entry.content(fields)

                    // A state drawn with a request out takes back and does nothing, as the form
                    // does.
                    SystemBack(content.backAction) { if (entry.entry.activity == null) back(it) }
                    ScreenView(
                        content,
                        theme,
                        appearance,
                        fields,
                        0,
                        { key, value -> fields = fields.with(key, value) },
                    ) {}
                }
                is CatalogEntry.Screen -> {
                    var fields by remember(entry) { mutableStateOf(entry.fields) }
                    val flow =
                        SignInFlow(
                            entry.config ?: catalog.config,
                            words,
                            FormPlatform(passkeys = true, webAuthn = true),
                            entry.returnUrl,
                        )
                    val screens =
                        Screens(
                            flow,
                            fields,
                            entry.activity,
                            entry.showsCancel,
                            entry.signedInEmail,
                            entry.now ?: java.util.Date(),
                        )
                    val content = screens.marked(screens.describe(entry.state), entry.state.invalid)

                    SystemBack(content.backAction) { if (entry.activity == null) back(it) }
                    ScreenView(
                        content,
                        theme,
                        appearance,
                        fields,
                        0,
                        { key, value -> fields = fields.with(key, value) },
                    ) {}
                }
            }
        }
    }
}

/**
 * The state as a wide screen draws it, the bordered card at the theme's breakpoint, scaled to fit;
 * else as the phone draws it.
 */
@Composable
private fun CardFrame(card: Boolean, theme: DirectAuthTheme, content: @Composable () -> Unit) {
    if (!card) {
        Box(Modifier.fillMaxSize()) { content() }

        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds()) {
        val wide = theme.metrics.compact.breakpoint.toFloat()
        val scale = (maxWidth.value / wide).coerceAtMost(1f)

        Box(
            Modifier.wrapContentSize(Alignment.TopStart, unbounded = true)
                .requiredSize(wide.dp, (maxHeight.value / scale).dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0f, 0f)
                }
        ) {
            content()
        }
    }
}
