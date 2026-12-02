package com.titradeck.app

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.titradeck.app.ui.NumericKeyboard
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NumericKeyboardTest {
    @get:Rule val compose = createComposeRule()

    @Test fun keysInsertDecimalAndScientificNotationCharacters() {
        var inserted = ""
        compose.setContent {
            MaterialTheme {
                NumericKeyboard(
                    onInsert = { inserted += it },
                    onDelete = {},
                    onToggleSign = { inserted = if (inserted.startsWith("-")) inserted.drop(1) else "-$inserted" },
                    onCollapse = {},
                )
            }
        }

        listOf("1", "2", ".", "5", "EXP", "−", "3").forEach { key ->
            compose.onNodeWithText(key, substring = false).performClick()
        }
        assertEquals("12.5e-3", inserted)
        compose.onNodeWithContentDescription("数字与符号").assertDoesNotExist()
        compose.onNodeWithText("数字键盘", substring = false).assertExists()
    }

    @Test fun signKeyAndCollapseButtonHaveDedicatedActions() {
        var collapsed = false
        compose.setContent {
            MaterialTheme {
                Column {
                    var fieldValue by remember { mutableStateOf("12.5") }
                    Text(fieldValue, Modifier.testTag("number_value"))
                    NumericKeyboard(
                        onInsert = { fieldValue += it },
                        onDelete = { fieldValue = fieldValue.dropLast(1) },
                        onToggleSign = { fieldValue = if (fieldValue.startsWith("-")) fieldValue.drop(1) else "-$fieldValue" },
                        onCollapse = { collapsed = true },
                    )
                }
            }
        }

        compose.onNodeWithContentDescription("切换正负号").performClick()
        compose.onNodeWithTag("number_value").assertTextEquals("-12.5")
        compose.onNodeWithContentDescription("收起键盘").performClick()
        assertEquals(true, collapsed)
    }
}
