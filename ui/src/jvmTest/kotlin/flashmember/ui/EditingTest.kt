package flashmember.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.LocalSystemTheme
import androidx.compose.ui.SystemTheme
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SkikoComposeUiTest
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.Density
import flashmember.core.EntryState
import flashmember.core.KitId
import flashmember.core.ListId
import java.io.File
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** What the tests of the overview and the editors share. */
@OptIn(ExperimentalTestApi::class, InternalComposeUiApi::class)
abstract class EditingTest : ScreenTest() {
    protected lateinit var navigator: Navigator

    protected fun list(name: String, vararg items: String): ListId =
        app.createList(name)!!.also { id -> items.forEach { app.addItem(id, it) } }

    protected fun kit(name: String, vararg items: String): KitId =
        app.createKit(name)!!.also { id -> items.forEach { app.addItem(id, it) } }

    protected fun entries(list: ListId): List<String> = state.list(list)!!.entries.map {
        when (it) {
            is EntryState.Item -> it.item.name
            is EntryState.Kit -> "[${it.name}]"
        }
    }

    protected fun items(kit: KitId): List<String> = state.kit(kit)!!.items.map { it.name }

    /** Opens the app on [screens], one behind the other. */
    protected fun ComposeUiTest.open(vararg screens: Screen, dark: Boolean = false, fontScale: Float = 1f) = setContent {
        Look(dark, fontScale) {
            navigator = rememberNavigator(*screens)
            FlashmemberApp(app, navigator)
        }
    }

    @Suppress("DEPRECATION")
    @Composable
    private fun Look(dark: Boolean, fontScale: Float, content: @Composable () -> Unit) = CompositionLocalProvider(
        LocalSystemTheme provides if (dark) SystemTheme.Dark else SystemTheme.Light,
        LocalDensity provides Density(LocalDensity.current.density, fontScale),
        content = content,
    )

    protected fun ComposeUiTest.tap(text: String) = onNodeWithText(text).performClick()

    protected fun ComposeUiTest.type(name: String) {
        onNodeWithTag("Name").performTextReplacement(name)
        onNodeWithTag("Name").performImeAction()
        waitForIdle()
    }

    /** Like [screenshot], but with dialogs and menus. */
    protected fun ComposeUiTest.wholeScreenshot(name: String) {
        waitForIdle()
        val image = Image.makeFromBitmap((this as SkikoComposeUiTest).captureToImage().asSkiaBitmap())
        File("build/screenshots").apply { mkdirs() }.resolve("$name.png")
            .writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
}
