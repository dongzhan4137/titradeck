package com.titradeck.app.chemistry

data class InputRowColumn(val label: String, val inputKind: InputKind = InputKind.NUMBER)

private val quotientColumns = listOf(InputRowColumn("活度"), InputRowColumn("计量系数"))
private val quotientSeparator = Regex("[,，;；\\s]+")
private val elementSeparator = Regex("[:：=]")
private val reactionSeparators = charArrayOf('|', '｜')

enum class InputRowsSpec(
    val columns: List<InputRowColumn>,
    val maxRows: Int,
    val addLabel: String,
    private val separator: String,
) {
    PRODUCTS(quotientColumns, 50, "添加生成物", ","),
    REACTANTS(quotientColumns, 50, "添加反应物", ","),
    EMPIRICAL(
        listOf(InputRowColumn("元素符号", InputKind.CHEMICAL_FORMULA), InputRowColumn("质量百分比 (%)")),
        24, "添加元素", ":",
    ),
    HESS(
        listOf(InputRowColumn("反应说明", InputKind.CHEMICAL_EQUATION), InputRowColumn("乘数"), InputRowColumn("ΔH")),
        50, "添加反应", "|",
    );

    fun encode(rows: List<List<String>>): String = rows.joinToString("\n") { it.joinToString(separator) }

    fun decode(value: String): List<List<String>> = value.lineSequence().filter(String::isNotBlank).map { line ->
        val parts = when (this) {
            PRODUCTS, REACTANTS -> line.trim().split(quotientSeparator, limit = 2)
            EMPIRICAL -> line.split(elementSeparator, limit = 2).mapIndexed { index, cell ->
                if (index == 1) cell.trim().removeSuffix("%").trimEnd() else cell.trim()
            }
            HESS -> decodeReaction(line)
        }
        List(columns.size) { parts.getOrElse(it) { "" } }
    }.toList()

    internal fun rowsForCalculation(value: String, group: String, emptyMessage: String): List<IndexedValue<List<String>>> {
        val rows = decode(value).withIndex().filterNot { (_, values) -> values.all(String::isBlank) }
        require(rows.isNotEmpty()) { emptyMessage }
        require(rows.size <= maxRows) { "${group}最多可输入 $maxRows 行。" }
        return rows.onEach { (index, values) ->
            values.forEachIndexed { column, cell ->
                require(cell.isNotBlank()) { "${group}第 ${index + 1} 行缺少${columns[column].label}。" }
            }
        }
    }

    private fun decodeReaction(line: String): List<String> {
        val last = line.lastIndexOfAny(reactionSeparators)
        if (last < 0) return listOf(line)
        // The last two separators delimit the numbers. The description can contain either separator.
        val previous = line.lastIndexOfAny(reactionSeparators, last - 1)
        if (previous < 0) return listOf(line.substring(0, last), line.substring(last + 1).trim())
        return listOf(line.substring(0, previous), line.substring(previous + 1, last).trim(), line.substring(last + 1).trim())
    }
}
