package com.titradeck.app

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.titradeck.app.chemistry.ReactionTools
import com.titradeck.app.data.AppStore
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class RepeatedInputsTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val calculator get() = compose.onNodeWithTag("calculator_list")
    private var originalKeyboardMode = false

    @Before fun useSystemKeyboard() {
        AppStore(context).use { store ->
            originalKeyboardMode = store.useSystemKeyboard
            store.useSystemKeyboard = true
        }
        compose.activityRule.scenario.recreate()
        compose.waitForIdle()
    }

    @After fun restoreKeyboardMode() {
        AppStore(context).use { it.useSystemKeyboard = originalKeyboardMode }
    }

    @Test fun quotientEditsBothSidesAndCalculatesWithRemainingRows() {
        openTool("反应商与平衡方向")
        cell("products", 0, 0).assertTextContains("0.1")
        cell("products", 0, 1).assertTextContains("2")
        cell("reactants", 1, 0).assertTextContains("0.3")

        clickCalculatorButton("添加生成物")
        editRow("products", 1, "0.5", "1")
        removeRow("products", 0)
        cell("products", 0, 0).assertTextContains("0.5")
        cell("products", 0, 1).assertTextContains("1")

        clickCalculatorButton("添加反应物")
        editRow("reactants", 2, "0.5", "1")
        removeRow("reactants", 1)
        cell("reactants", 0, 0).assertTextContains("0.2")
        cell("reactants", 1, 0).assertTextContains("0.5")
        compose.onNodeWithTag("input_row_reactants_2_0").assertDoesNotExist()

        assertCalculation("5")
    }

    @Test fun empiricalRestoresLegacyRowsAndAllowsReplacingAnElement() {
        AppStore(context).use { store ->
            val title = "经验式测试 ${UUID.randomUUID()}"
            val tool = ReactionTools.tools.single { it.id == "empirical" }
            val inputs = mapOf("percentages" to "C = 40.00%\nH：6.71\nO: 53.29", "molarMass" to "180.156")
            store.save(tool.copy(title = title), inputs, tool.calculate(inputs))
            val savedId = store.history(query = title).single().id
            try {
                compose.onNodeWithText("历史", substring = false).performClick()
                compose.waitUntil(10000) { compose.onAllNodesWithText(title).fetchSemanticsNodes().isNotEmpty() }
                compose.onNodeWithText(title).performClick()
                cell("percentages", 0, 0).assertTextContains("C")
                cell("percentages", 0, 1).assertTextContains("40.00")
                cell("percentages", 1, 0).assertTextContains("H")

                removeRow("percentages", 1)
                cell("percentages", 1, 0).assertTextContains("O")
                clickCalculatorButton("添加元素")
                editRow("percentages", 2, "H", "6.71")
                cell("percentages", 2, 1).assertTextContains("6.71")
                assertCalculation("C₆H₁₂O₆")
            } finally {
                store.delete(savedId)
            }
        }
    }

    @Test fun hessUsesSeparateReactionMultiplierAndEnthalpyFields() {
        openTool("盖斯定律焓变叠加")
        cell("reactions", 1, 0).assertTextContains("CO + 0.5O2 → CO2", substring = true)
        cell("reactions", 1, 1).assertTextContains("-1")
        cell("reactions", 1, 2).assertTextContains("-283.0")

        removeRow("reactions", 1)
        clickCalculatorButton("添加反应")
        editRow("reactions", 1, "H2 + 0.5O2 = H2O", "-2", "-50.25")
        cell("reactions", 1, 0).assertTextContains("H2 + 0.5O2 = H2O")
        assertCalculation("-293")
    }

    @Test fun hessEnthalpySupportsNegativeDecimalsOnTheChemistryKeyboard() {
        AppStore(context).use { it.useSystemKeyboard = false }
        compose.activityRule.scenario.recreate()
        openTool("盖斯定律焓变叠加")
        clickCalculatorButton("添加反应")
        cell("reactions", 2, 2).performClick()
        for (key in listOf("−", "2", ".", "5")) {
            compose.onNode(hasText(key, substring = false) and hasClickAction()).performClick()
        }
        cell("reactions", 2, 2).assertTextContains("-2.5")
        compose.onNodeWithContentDescription("收起键盘").performClick()
        clickCalculatorButton("开始计算")
        compose.onNodeWithText("已知反应第 3 行缺少反应说明。").assertExists()
    }

    private fun openTool(title: String) {
        val heading = hasText(title, substring = false)
        compose.onNodeWithTag("home_list").performScrollToNode(heading)
        compose.onNode(heading).performClick()
    }

    private fun cell(group: String, row: Int, column: Int): SemanticsNodeInteraction {
        val tag = "input_row_${group}_${row}_${column}"
        calculator.performScrollToNode(hasTestTag(tag))
        return compose.onNodeWithTag(tag).performScrollTo()
    }

    private fun editRow(group: String, row: Int, vararg values: String) {
        values.forEachIndexed { column, value -> cell(group, row, column).performTextReplacement(value) }
    }

    private fun removeRow(group: String, row: Int) {
        val tag = "remove_row_${group}_${row}"
        calculator.performScrollToNode(hasTestTag(tag))
        compose.onNodeWithTag(tag).performScrollTo().performClick()
    }

    private fun clickCalculatorButton(label: String) {
        val button = hasText(label, substring = false) and hasClickAction()
        calculator.performScrollToNode(button)
        compose.onNode(button).performScrollTo().performClick()
    }

    private fun assertCalculation(expected: String) {
        clickCalculatorButton("开始计算")
        val result = hasText(expected, substring = false) and !hasSetTextAction()
        compose.waitUntil(10000) { compose.onAllNodes(result).fetchSemanticsNodes().isNotEmpty() }
        compose.onAllNodes(result).onFirst().assertExists()
    }
}
