package flashmember.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.v2.runSkikoComposeUiTest
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.unit.Density
import flashmember.core.Document
import flashmember.core.Flashmember
import flashmember.core.Storage
import java.io.File
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Instant
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image

/** Time that only moves when a test says so. */
class TestClock : Clock {
    private var now = Instant.parse("2027-01-04T07:30:00Z")
    override fun now() = now
    fun pass(time: Duration) { now += time }
}

/**
 * The base of the screen tests. They use the real core and check what the person sees, not the rules,
 * which have their own tests in the core.
 */
@OptIn(ExperimentalTestApi::class)
abstract class ScreenTest {
    protected val clock = TestClock()
    protected var phoneIsFull = false
    protected val app = Flashmember(
        object : Storage {
            private val documents = mutableMapOf<Document, String>()
            override fun read(document: Document) = documents[document]
            override fun write(document: Document, text: String) {
                if (phoneIsFull) throw IOException("No space left")
                documents[document] = text
            }
        },
        clock,
    )
    protected val state get() = app.state.value

    /** Runs on a screen the size of an ordinary phone. */
    protected fun onPhone(test: suspend ComposeUiTest.() -> Unit) =
        runSkikoComposeUiTest(size = Size(824f, 1784f), density = Density(2f)) { test() }

    /** Saves what is on screen to build/screenshots, for a person to look at. */
    protected fun ComposeUiTest.screenshot(name: String) {
        waitForIdle()
        val image = Image.makeFromBitmap(onRoot().captureToImage().asSkiaBitmap())
        File("build/screenshots").apply { mkdirs() }.resolve("$name.png")
            .writeBytes(image.encodeToData(EncodedImageFormat.PNG)!!.bytes)
    }
}
