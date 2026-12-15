package com.canopyio.ui

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import java.io.File
import java.util.Locale
import java.util.TimeZone
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Every state the form catalog lists, drawn on the phone by the real views as a person sees it, one
 * PNG per state and variant, at `<variant>/<group>/<state>.png` under the directory
 * `canopy.snapshots.images` names. `canopy.snapshots.mode` says what is done with them: `record`
 * writes them there; `compare` checks them against the approved images there and writes each state
 * that differs, as drawn, as approved and the difference, under `canopy.snapshots.failures`. The
 * brand variant draws the look in the folder `canopy.snapshots.fixtures` names. The build runs this
 * only when snapshots/snapshots.sh sets a mode.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@Config(sdk = [ScreenSnapshots.SDK])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
internal class ScreenSnapshotTest(private val variant: ScreenSnapshots.Variant) {
    @get:Rule val compose = createEmptyComposeRule()

    @Before
    fun fixTheZone() {
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @Test
    fun everyCatalogStateIsDrawn() {
        val mode = ScreenSnapshots.mode()
        val capture = ScreenCapture(compose)
        val shots = ScreenSnapshots.shots(variant)
        val failures = mutableListOf<String>()

        assertTrue(shots.isNotEmpty())

        for (shot in shots) {
            val png = capture.png(variant.traits, shot.brand) { shot.screen() }
            val path = ScreenSnapshots.path(variant, shot.id)

            when (mode) {
                is ScreenSnapshots.Mode.Record ->
                    ScreenSnapshots.write(png, File(mode.images, path))
                is ScreenSnapshots.Mode.Compare ->
                    ScreenSnapshots.compare(png, mode, path)?.let { failures += it }
            }
        }

        File(ScreenSnapshots.property("renderedWith")).writeText(ScreenSnapshots.renderedWith())
        assertTrue(failures.joinToString("\n", "\n"), failures.isEmpty())
    }

    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun variants(): List<Array<Any>> = ScreenSnapshots.Variant.entries.map { arrayOf(it) }
    }
}

/** Every approved image is of a state the catalog lists, in a variant drawn. */
internal class ScreenSnapshotImagesTest {
    @Test
    fun everyApprovedImageIsAState() {
        val mode = ScreenSnapshots.mode() as? ScreenSnapshots.Mode.Compare ?: return
        val drawn =
            ScreenSnapshots.Variant.entries
                .flatMap { variant ->
                    ScreenSnapshots.ids().map { ScreenSnapshots.path(variant, it) }
                }
                .toSet()
        val failures = mutableListOf<String>()

        for (path in ScreenSnapshots.images(mode.images) - drawn) {
            failures += ScreenSnapshots.failed(mode, path, "an approved image of no state")
            ScreenSnapshots.write(
                File(mode.images, path).readBytes(),
                ScreenSnapshots.failure(mode, path, "expected"),
            )
        }

        assertTrue(failures.joinToString("\n", "\n"), failures.isEmpty())
    }
}

/** The states the catalog lists, the ways each is drawn, and what is done with the images. */
internal object ScreenSnapshots {
    /** The Android release the states are drawn on: the compileSdk. */
    const val SDK: Int = 36

    /**
     * How a state is drawn: in light or dark; in light at the largest text size; in light with
     * right-to-left wording; or in light with a customized Environment's look.
     */
    enum class Variant(val folder: String) {
        LIGHT("light"),
        DARK("dark"),
        LARGEST_TEXT("largest-text"),
        RTL("rtl"),
        BRAND("brand");

        internal val traits: ScreenCapture.Traits
            get() = ScreenCapture.Traits(dark = this == DARK, largestText = this == LARGEST_TEXT)

        override fun toString(): String = folder
    }

    /** What is done with the images, and where. */
    sealed class Mode {
        /** Write them into `images`. */
        data class Record(val images: File) : Mode()

        /**
         * Check them against the approved images in `images`, writing each that differs under
         * `failures`.
         */
        data class Compare(val images: File, val failures: File) : Mode()
    }

    /** One state the catalog lists, by its catalog id: the screen it draws, and its brand mark. */
    class Shot(
        val id: String,
        val brand: ScreenCapture.Brand?,
        val screen: @Composable () -> Unit,
    )

    /** A system property the build passes from the script, `canopy.snapshots.<name>`. */
    fun property(name: String): String =
        checkNotNull(System.getProperty("canopy.snapshots.$name")?.ifEmpty { null }) {
            "canopy.snapshots.$name is not set"
        }

    /** The mode the properties set, failing on a mode it does not know. */
    fun mode(): Mode =
        when (val mode = property("mode")) {
            "record" -> Mode.Record(File(property("images")))
            "compare" -> Mode.Compare(File(property("images")), File(property("failures")))
            else -> error("unknown canopy.snapshots.mode $mode")
        }

    /** A state's image under the images directory: `<variant>/<group>/<state>.png`. */
    fun path(variant: Variant, id: String): String = "${variant.folder}/$id.png"

    /** An image's path without its extension, `<variant>/<group>/<state>`, as failures name it. */
    private fun name(path: String): String = path.removeSuffix(".png")

    /** Where a failing state's `kind` of image (`actual`, `expected` or `diff`) is written. */
    fun failure(mode: Mode.Compare, path: String, kind: String): File =
        File(mode.failures, "${name(path)}.$kind.png")

    /** Every PNG under `directory`, by its path from there. */
    fun images(directory: File): Set<String> =
        directory
            .walkTopDown()
            .filter { it.isFile && it.name.endsWith(".png") }
            .map { it.relativeTo(directory).invariantSeparatorsPath }
            .toSet()

    fun write(png: ByteArray, file: File) {
        file.parentFile?.mkdirs()
        file.writeBytes(png)
    }

    /**
     * The failure `<variant>/<group>/<state>: what`, also added as a line to `failures.txt` in the
     * failures folder, which the script prints.
     */
    fun failed(mode: Mode.Compare, path: String, what: String): String {
        val line = "${name(path)}: $what"

        mode.failures.mkdirs()
        File(mode.failures, "failures.txt").appendText("$line\n")

        return line
    }

    /**
     * `png`, the state drawn at `path`, checked against its approved image: the failure naming the
     * state and what differs when it has none or it differs, with the drawn image, the approved one
     * and their difference written under the failures folder; `null` when it matches.
     */
    fun compare(png: ByteArray, mode: Mode.Compare, path: String): String? {
        val approved = File(mode.images, path)

        if (!approved.isFile) {
            write(png, failure(mode, path, "actual"))

            return failed(mode, path, "no approved image")
        }

        val expected = approved.readBytes()
        val comparison = ImageComparison(png, expected)
        val difference = comparison.difference ?: return null

        write(png, failure(mode, path, "actual"))
        write(expected, failure(mode, path, "expected"))
        write(comparison.diffPng(), failure(mode, path, "diff"))

        return failed(mode, path, difference.toString())
    }

    /** What drew the images, one `name: value` line each. */
    fun renderedWith(): String =
        listOf(
                "robolectric: ${property("robolectric")} (native graphics, API level ${Build.VERSION.SDK_INT})",
                "roborazzi: ${property("roborazzi")}",
                "device: ${ScreenCapture.WIDTH}x${ScreenCapture.HEIGHT} dp at 2x " +
                    "(${ScreenCapture.DENSITY}), portrait, ${ScreenCapture.LOCALE}, UTC; " +
                    "taller where a state's content scrolls further",
            )
            .joinToString("\n", postfix = "\n")

    /** The catalog's inputs: the recorded configuration, words, look and account words. */
    private val config: String by lazy { FormFixtures.configJson() }
    private val text: JSONObject by lazy { FormFixtures.text.toJson() }
    private val accountText: JSONObject by lazy { AccountCatalogTest.WORDS.text.toJson() }
    private val theme: String by lazy { FormFixtures.theme.toJson().toString() }

    /**
     * Both forms' words in one answer, for the catalog's right-to-left wording, which draws the
     * account form's states in it too: the two reads agree on every key they share.
     */
    private val bothTexts: String by lazy {
        val both = JSONObject(accountText.toString())

        for (part in listOf("texts", "refusals")) {
            val into = both.getJSONObject(part)
            val from = text.getJSONObject(part)

            from.keys().forEach { into.put(it, from.get(it)) }
        }

        both.toString()
    }

    /** Every state's id, in the catalog's order. */
    fun ids(): List<String> =
        SignInCatalog(config, text.toString(), theme, accountJson = accountText.toString())
            .groups
            .flatMap { (_, entries) -> entries.map { it.id } }

    /**
     * Every state as `variant` draws it: the sign-in form's, the account form's, then the loading
     * and failed-load states, each as the catalog shows it full screen with its switches hidden.
     */
    fun shots(variant: Variant): List<Shot> {
        val brand = if (variant == Variant.BRAND) brandTheme() else null
        val look =
            CanopyCatalogLook(
                dark = variant == Variant.DARK,
                rightToLeft = variant == Variant.RTL,
                bare = true,
            )
        val mark = brand?.let { brandMark(JSONObject(it)) }

        return ids().map { id ->
            Shot(id, mark) {
                CanopySignInCatalog(
                    config = config,
                    text = text.toString(),
                    theme = brand ?: theme,
                    rightToLeftText = if (variant == Variant.RTL) bothTexts else null,
                    state = id,
                    look = look,
                    accountText = accountText.toString(),
                )
            }
        }
    }

    /**
     * The customized Environment's look, `brand-theme.json` in the fixtures folder, with its logo
     * addresses pointing at `brand-logo.png` beside it, so the logo is read from the file rather
     * than the API that served the theme.
     */
    private fun brandTheme(): String {
        val fixtures = File(property("fixtures"))
        val logo = File(fixtures, "brand-logo.png").toURI().toString()
        val json = JSONObject(File(fixtures, "brand-theme.json").readText())
        val mark = json.getJSONObject("brand").getJSONObject("logo")

        mark.put("url", logo)
        mark.put("dark_url", logo)

        return json.toString()
    }

    /** The brand mark the look draws: its name, and how far the logo beside it moves the name. */
    private fun brandMark(theme: JSONObject): ScreenCapture.Brand {
        val metrics = theme.getJSONObject("metrics").getJSONObject("brand")

        return ScreenCapture.Brand(
            theme.getJSONObject("brand").getString("name"),
            (metrics.getDouble("icon_size") + metrics.getDouble("icon_gap")).toFloat() / 2,
        )
    }
}
