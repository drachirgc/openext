package org.openext.app

import android.app.Application
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class, qualifiers = "w411dp-h891dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenTest {
    @get:Rule val rule = createComposeRule()
    private val rows = listOf(Entry("Reception", "3000", "+12025550123"), Entry("Office North", "0301", "+12025550124"), Entry("Support", "3002", "+12025550125"))
    private fun sample() = ScreenState(snapshot = Snapshot(listOf(Agenda(id = "demo", name = "Demo team", entries = rows, checked = 1796890000000L)), "demo"), role = 1)
    private fun render(language: String, dark: Boolean, state: ScreenState = sample()) {
        var root: View? = null
        rule.setContent {
            val original = LocalContext.current
            val config = Configuration(original.resources.configuration).apply { setLocale(Locale(language)) }
            val context = original.createConfigurationContext(config)
            CompositionLocalProvider(LocalContext provides context, LocalConfiguration provides config) {
                val view = LocalContext.current // Context is intentionally local to the selected language.
                val actualView = androidx.compose.ui.platform.LocalView.current
                SideEffect { root = actualView }
                OpenExtTheme(dark) { OpenExtScreen(state) }
            }
        }
        rule.waitForIdle()
        rule.runOnIdle {
            val view = requireNotNull(root)
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val output = File("build/outputs/screenshots/openext-$language-${if (dark) "dark" else "light"}.png")
            output.parentFile?.mkdirs()
            output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    @Test fun `Spanish directory is localized and search filters contact rows`() {
        render("es", false)
        rule.onNodeWithText("Directorio").assertExists()
        rule.onNodeWithText("Nombre, extensión o teléfono").performTextInput("0301")
        rule.onNodeWithText("Office North").assertExists()
        rule.onNodeWithText("Reception", substring = false).assertDoesNotExist()
    }
    @Test fun `English dark directory exposes language and help`() {
        render("en", true)
        rule.onNodeWithContentDescription("Language").assertExists()
        rule.onNodeWithContentDescription("Help & privacy").performClick()
        rule.onNodeWithText("Help & privacy").assertExists()
    }
    @Test fun `invalid preview cannot be imported`() {
        render("en", false, sample().copy(pending = PendingImport("Bad", ImportReport(emptyList(), listOf(RowIssue(2, "conflict"))))))
        rule.onNodeWithText("Import directory").assertIsNotEnabled()
    }
}
