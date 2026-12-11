package io.github.wkusnierczyk.foodietime

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import foodietime.Budget
import foodietime.Fix
import foodietime.Kind
import foodietime.MadeUpVenues
import foodietime.Position
import foodietime.Query
import foodietime.Ranking
import foodietime.Served
import foodietime.Settings
import foodietime.Tracker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config as Phone
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Phone(qualifiers = "w400dp-h2000dp-xhdpi")
class ScreenTest {
    @get:Rule val rule = createComposeRule()
    private val now = 1_796_940_000L
    private val here = Position(47.0, 8.0)
    private val matches = Ranking.rank(MadeUpVenues().venues(Query(here, 550, Kind.entries.toSet(), now)), Settings(), here)
    private val view = Tracker.View(Fix(here, now - 120, 18.0), matches, null, Budget("", 0))
    private val served = Status(view, Served(12, now - 4000, now - 60, 600))
    private var saved: Config? = null

    private fun show(config: Config = Config(), status: Status = served, following: Boolean = true, refused: Boolean = false) {
        rule.setContent { FoodieTheme { Screen(State(config, status, following, refused, now), {}, { saved = it }, {}) } }
    }

    /** The picture is for looking at, in app/build/screens; nothing compares it. */
    private fun picture(name: String) {
        val file = File("build/screens/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test
    fun `what the watch gets`() {
        show()
        rule.onNodeWithText("★ 4.7  Ramen Kaze").assertIsDisplayed()
        rule.onNodeWithText("+7 more").assertIsDisplayed()
        rule.onNodeWithText("These places are made up.").assertIsDisplayed()
        rule.onNodeWithText("The watch asked 1 min ago. Requests: 12, longest gap 10 min.").assertIsDisplayed()
        picture("following")
    }

    @Test
    fun `what is wrong is said`() {
        show(status = Status(view.copy(failure = "Google answered 403."), portError = "in use", locationOn = false), refused = true)
        listOf("Google answered 403.", "Location is switched off on this phone.", "Open the app's permissions").forEach {
            rule.onNodeWithText(it).assertIsDisplayed()
        }
        picture("trouble")
    }

    @Test
    @Phone(qualifiers = "w400dp-h2000dp-night-xhdpi")
    fun `off, at night`() {
        show(following = false)
        rule.onNodeWithText("Off. The watch gets no list.").assertIsDisplayed()
        picture("off-night")
    }

    @Test
    fun `a chip changes one setting`() {
        show()
        rule.onNodeWithText("Bar").performScrollTo().performClick()
        assertEquals(Settings(kinds = Kind.entries.toSet() - Kind.BAR), saved?.settings)
    }

    @Test
    fun `a key is saved and not shown`() {
        show(Config(google = true))
        rule.onNodeWithText("Google Places API key").performScrollTo().performTextInput(" a-key\n")
        val drawn = rule.onNode(hasSetTextAction()).fetchSemanticsNode().config
        assertTrue(SemanticsProperties.Password in drawn)
        assertEquals("•••••", drawn[SemanticsProperties.EditableText].text)
        rule.onNodeWithText("Save").performClick()
        assertEquals("a-key", saved?.key)
        picture("key")
    }
}
