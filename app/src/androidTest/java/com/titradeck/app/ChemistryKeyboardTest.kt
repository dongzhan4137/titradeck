package com.titradeck.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.titradeck.app.chemistry.InputKind
import com.titradeck.app.ui.ChemistryKeyboard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

@RunWith(AndroidJUnit4::class)
class ChemistryKeyboardTest {
    @get:Rule val compose = createComposeRule()

    private val deleteCount = AtomicInteger()
    private var longPressTimeoutMillis = 500L

    @Test fun tappingDeleteRemovesOneCharacter() {
        showKeyboard("NaCl")

        compose.onNodeWithContentDescription("删除").performTouchInput { click() }
        advanceTime(1000)

        assertEquals(1, deleteCount.get())
        compose.onNodeWithTag("keyboard_value").assertTextEquals("NaC")
    }

    @Test fun holdingDeleteUsesLatestTextAndStopsOnRelease() {
        val initialText = "ABCDEFGHIJKLMNOPQRSTUVWXYZ"
        showKeyboard(initialText)
        val deleteKey = compose.onNodeWithContentDescription("删除")

        deleteKey.performTouchInput { down(center) }
        advanceTime(longPressTimeoutMillis + 200)
        val firstCount = deleteCount.get()
        assertTrue("Holding delete must remove more than one character", firstCount > 1)

        advanceTime(240)
        val repeatedCount = deleteCount.get()
        assertTrue("Deleting must continue across recompositions", repeatedCount > firstCount)
        compose.onNodeWithTag("keyboard_value").assertTextEquals(initialText.dropLast(repeatedCount))

        deleteKey.performTouchInput { up() }
        compose.waitForIdle()
        val releasedCount = deleteCount.get()
        assertEquals("Releasing delete must not trigger another click", repeatedCount, releasedCount)
        advanceTime(600)
        assertEquals("Deleting must stop after release", releasedCount, deleteCount.get())
    }

    @Test fun movingOutsideDeleteStopsRepeatingBeforeRelease() {
        showKeyboard("ABCDEFGHIJKLMNOPQRSTUVWXYZ")
        val deleteKey = compose.onNodeWithContentDescription("删除")

        deleteKey.performTouchInput { down(center) }
        advanceTime(longPressTimeoutMillis + 200)
        assertTrue(deleteCount.get() > 1)

        deleteKey.performTouchInput { moveTo(Offset(-200f, center.y)) }
        compose.waitForIdle()
        val cancelledCount = deleteCount.get()
        advanceTime(600)
        assertEquals("Sliding outside delete must cancel repetition", cancelledCount, deleteCount.get())

        deleteKey.performTouchInput { up() }
        advanceTime(200)
        assertEquals(cancelledCount, deleteCount.get())
    }

    @Test fun semanticClickRemovesOneCharacter() {
        showKeyboard("NaCl")

        compose.onNodeWithContentDescription("删除")
            .performSemanticsAction(SemanticsActions.OnClick) { click -> click() }
        advanceTime(1000)

        assertEquals(1, deleteCount.get())
        compose.onNodeWithTag("keyboard_value").assertTextEquals("NaC")
    }

    private fun showKeyboard(initialText: String) {
        compose.setContent {
            var text by remember { mutableStateOf(initialText) }
            val capturedText = text
            longPressTimeoutMillis = LocalViewConfiguration.current.longPressTimeoutMillis
            MaterialTheme {
                Column {
                    Text(text, Modifier.testTag("keyboard_value"))
                    ChemistryKeyboard(
                        kind = InputKind.CHEMICAL_FORMULA,
                        onInsert = {},
                        onDelete = {
                            text = capturedText.dropLast(1)
                            deleteCount.incrementAndGet()
                        },
                        onNewline = {},
                        onCollapse = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun advanceTime(durationMillis: Long) {
        compose.mainClock.advanceTimeBy(durationMillis)
        compose.waitForIdle()
    }
}
