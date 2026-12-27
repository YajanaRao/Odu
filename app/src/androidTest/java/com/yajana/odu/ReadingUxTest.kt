package com.yajana.odu

import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.yajana.odu.data.DocumentRecord
import com.yajana.odu.data.Library
import com.yajana.odu.data.ReaderTheme
import com.yajana.odu.pdf.PageImages
import com.yajana.odu.ui.OduApp
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReadingUxTest {
    @get:Rule
    val compose = createComposeRule()

    private val library by lazy { Library(app()) }

    @Before
    fun prepareLibrary() = runBlocking {
        library.documents.first().forEach { library.remove(it.id) }
        library.setTheme(ReaderTheme.Light)
        val now = System.currentTimeMillis()
        install("ux-broker", "samples/broker-chromium.pdf", "TCS company update", now)
        install("ux-tagged", "samples/tagged.pdf", "Tagged notes", now - 3_600_000)
    }

    @After
    fun resetTheme() = runBlocking {
        library.setTheme(ReaderTheme.System)
    }

    @Test
    fun capturesReadingChromeLibraryAndThemes() {
        compose.setContent { OduApp() }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithText("TCS company update").fetchSemanticsNodes().isNotEmpty()
        }
        compose.waitUntil(20_000) {
            compose.onAllNodesWithTag("cover-ready", useUnmergedTree = true).fetchSemanticsNodes().size >= 2
        }
        compose.onNodeWithText("Continue reading", substring = true, ignoreCase = true).assertIsDisplayed()
        compose.onNodeWithText("Library").assertIsDisplayed()
        shot("ux-library")

        compose.onNodeWithText("Tagged notes").assertIsDisplayed()
        compose.onAllNodesWithContentDescription("More options")[1].performClick()
        compose.waitUntil(5_000) {
            compose.onAllNodesWithText("Open in Reflow").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Open in Page view").assertIsDisplayed()
        compose.onNodeWithText("Remove from library").assertIsDisplayed()
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()

        compose.onNodeWithText("TCS company update").performClick()
        compose.waitUntil(60_000) {
            compose.onAllNodesWithText("Pricing power held", substring = true).fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithContentDescription("Text settings").assertDoesNotExist()
        shot("ux-reader-hidden")

        compose.onNodeWithText("Pricing power held", substring = true).performTouchInput { click(center) }
        compose.waitForIdle()
        if (compose.onAllNodesWithContentDescription("Text settings").fetchSemanticsNodes().isEmpty()) {
            compose.onRoot().performTouchInput { click(center) }
            compose.waitForIdle()
        }
        compose.onNodeWithContentDescription("Text settings").assertIsDisplayed()
        compose.onNodeWithContentDescription("Back").assertIsDisplayed()
        shot("ux-reader-chrome")

        compose.onNodeWithContentDescription("Text settings").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Font size").fetchSemanticsNodes().isNotEmpty()
        }
        shot("ux-reader-aa")

        compose.onNodeWithText("Sepia").assertIsDisplayed()
        compose.onNodeWithText("Dark").performClick()
        compose.waitForIdle()
        dismissSheet()
        hideChrome()
        shot("ux-reader-dark")

        showChrome()
        compose.onNodeWithContentDescription("Text settings").performClick()
        compose.waitUntil(10_000) {
            compose.onAllNodesWithText("Sepia").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Sepia").performClick()
        compose.waitForIdle()
        dismissSheet()
        hideChrome()
        shot("ux-reader-sepia")
    }

    private fun showChrome() {
        if (compose.onAllNodesWithContentDescription("Text settings").fetchSemanticsNodes().isEmpty()) {
            tapCenter()
        }
        compose.onNodeWithContentDescription("Text settings").assertIsDisplayed()
    }

    private fun hideChrome() {
        repeat(2) {
            if (compose.onAllNodesWithContentDescription("Text settings").fetchSemanticsNodes().isEmpty()) return
            tapCenter()
        }
        compose.onNodeWithContentDescription("Text settings").assertDoesNotExist()
    }

    private fun tapCenter() {
        compose.onRoot().performTouchInput { click(center) }
        compose.waitForIdle()
    }

    private fun dismissSheet() {
        InstrumentationRegistry.getInstrumentation().sendKeyDownUpSync(KeyEvent.KEYCODE_BACK)
        compose.waitForIdle()
        compose.onNodeWithText("Pricing power held", substring = true).assertIsDisplayed()
    }

    private fun shot(name: String) {
        compose.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        Thread.sleep(400)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        assertNotNull(bitmap)
        val file = File(app().filesDir, "$name.png")
        file.outputStream().use { bitmap!!.compress(Bitmap.CompressFormat.PNG, 100, it) }
        assertTrue("$name ${file.length()}", file.length() > 5_000)
    }

    private suspend fun install(id: String, asset: String, title: String, openedAt: Long) {
        val destination = library.pdfFile(id)
        test().assets.open(asset).use { input ->
            destination.outputStream().use { input.copyTo(it) }
        }
        val pages = PageImages(destination).use { it.pageCount }
        library.upsert(
            DocumentRecord(
                id = id,
                title = title,
                sourceLabel = "Sample",
                openedAt = openedAt,
                pageCount = pages,
            ),
        )
    }

    private fun test() = InstrumentationRegistry.getInstrumentation().context

    private fun app() = InstrumentationRegistry.getInstrumentation().targetContext
}
