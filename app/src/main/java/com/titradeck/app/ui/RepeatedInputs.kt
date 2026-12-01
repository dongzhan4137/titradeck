package com.titradeck.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.titradeck.app.chemistry.FieldSpec
import com.titradeck.app.chemistry.InputKind
import com.titradeck.app.chemistry.InputRowsSpec

private typealias RowKeyboardFocus = (String, InputKind, TextFieldValue, (String) -> Boolean, (String) -> Unit) -> Unit

@Composable
internal fun RepeatedInputs(
    field: FieldSpec,
    format: InputRowsSpec,
    value: String,
    enabled: Boolean,
    unitLabel: String?,
    unitSelector: (@Composable () -> Unit)?,
    onKeyboardFocus: RowKeyboardFocus,
    keyboardSelection: (String) -> TextRange?,
    onSelectionChanged: (String, TextRange) -> Unit,
    onRemoveRow: () -> Unit,
    onChange: (String) -> Unit,
) {
    val emptyRow = List(format.columns.size) { "" }
    val rows = remember(value, format) { format.decode(value).ifEmpty { listOf(emptyRow) } }
    BoxWithConstraints(Modifier.fillMaxWidth().testTag("input_rows_${field.key}")) {
        val longDescription = format == InputRowsSpec.HESS
        val wrapDescription = longDescription && maxWidth < 400.dp * LocalDensity.current.fontScale
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(field.label, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                unitSelector?.invoke()
            }
            if (field.hint.isNotBlank()) {
                Text(field.hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            rows.forEachIndexed { index, row ->
                val cell: @Composable (Int, Modifier) -> Unit = { columnIndex, modifier ->
                    val column = format.columns[columnIndex]
                    val id = "input_row_${field.key}_${index}_$columnIndex"
                    val label = if (longDescription && columnIndex == 2 && unitLabel != null) {
                        "${column.label} ($unitLabel)"
                    } else {
                        column.label
                    }
                    RowCellInput(
                        id, label, column.inputKind, row[columnIndex], enabled, modifier,
                        keyboardSelection(id), onKeyboardFocus, { onSelectionChanged(id, it) },
                    ) { updated ->
                        val updatedRow = row.toMutableList().apply { set(columnIndex, updated) }
                        val updatedRows = rows.toMutableList().apply { set(index, updatedRow) }
                        onChange(format.encode(updatedRows))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (wrapDescription) cell(0, Modifier.fillMaxWidth())
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val firstColumn = if (wrapDescription) 1 else 0
                        for (columnIndex in firstColumn until format.columns.size) {
                            val weight = when {
                                longDescription && columnIndex == 0 -> 1.5f
                                longDescription && columnIndex == 2 -> 1.35f
                                format == InputRowsSpec.EMPIRICAL && columnIndex == 1 -> 1.4f
                                else -> 1f
                            }
                            cell(columnIndex, Modifier.weight(weight))
                        }
                        IconButton(
                            onClick = {
                                onRemoveRow()
                                onChange(format.encode(rows.filterIndexed { position, _ -> position != index }))
                            },
                            modifier = Modifier.testTag("remove_row_${field.key}_$index")
                                .semantics { contentDescription = "移除第 ${index + 1} 项${field.label}" },
                            enabled = enabled && (rows.size > 1 || row != emptyRow),
                        ) {
                            Text("×", style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
            TextButton(
                onClick = { onChange(format.encode(rows + listOf(emptyRow))) },
                enabled = enabled && rows.size < format.maxRows,
            ) {
                Text(format.addLabel)
            }
        }
    }
}

@Composable
private fun RowCellInput(
    id: String,
    label: String,
    kind: InputKind,
    value: String,
    enabled: Boolean,
    modifier: Modifier,
    customSelection: TextRange?,
    onKeyboardFocus: RowKeyboardFocus,
    onSelectionChanged: (TextRange) -> Unit,
    onChange: (String) -> Unit,
) {
    val commit by rememberUpdatedState(onChange)
    var editing by remember { mutableStateOf(TextFieldValue(value, TextRange(value.length))) }
    var focused by remember { mutableStateOf(false) }
    val cell = when {
        customSelection != null -> TextFieldValue(value, customSelection)
        editing.text == value -> editing
        else -> TextFieldValue(value, TextRange(value.length))
    }
    val accepts: (String) -> Boolean = { text ->
        text.length <= 4000 && when (kind) {
            InputKind.NUMBER -> text.all { it in "0123456789.+-eE" }
            InputKind.CHEMICAL_FORMULA -> text.none { it in "\r\n:：=" }
            InputKind.CHEMICAL_EQUATION -> text.none { it in "\r\n" }
        }
    }
    val fieldModifier = modifier.testTag(id).onFocusChanged {
        focused = it.isFocused
        if (focused && enabled) onKeyboardFocus(id, kind, cell, accepts) { commit(it) }
    }
    OutlinedTextField(
        value = cell,
        onValueChange = { updated ->
            if (accepts(updated.text)) {
                editing = updated
                if (updated.text != value) onChange(updated.text)
                onSelectionChanged(updated.selection)
            }
        },
        modifier = if (customSelection != null && focused) chemistryCursorModifier(fieldModifier, cell, true) else fieldModifier,
        label = { Text(label, maxLines = 1) },
        enabled = enabled,
        readOnly = customSelection != null,
        singleLine = true,
        shape = MaterialTheme.shapes.medium,
        keyboardOptions = if (kind == InputKind.NUMBER) KeyboardOptions(keyboardType = KeyboardType.Ascii) else KeyboardOptions.Default,
    )
}
