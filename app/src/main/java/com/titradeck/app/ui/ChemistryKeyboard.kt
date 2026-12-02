package com.titradeck.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.TextUnit
import com.titradeck.app.chemistry.InputKind
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun chemistryCursorModifier(base: Modifier, value: TextFieldValue, visible: Boolean): Modifier {
    val textMeasurer = rememberTextMeasurer()
    val textStyle = MaterialTheme.typography.bodyLarge
    val layout = remember(value.text, textStyle) {
        textMeasurer.measure(
            androidx.compose.ui.text.AnnotatedString(value.text),
            style = textStyle,
        )
    }
    val cursor = layout.getCursorRect(value.selection.end.coerceIn(0, value.text.length))
    val density = LocalDensity.current
    val x = with(density) { 16.dp.toPx() + 2.dp.toPx() } + cursor.left
    // OutlinedTextField positions its focused single-line content below the floating label.
    // Keep the measured cursor height so the caret follows the text metrics.
    val y = with(density) { 24.dp.toPx() } + cursor.top
    val height = cursor.height
    val stroke = with(density) { 1.5.dp.toPx() }
    val color = MaterialTheme.colorScheme.primary
    val transition = rememberInfiniteTransition(label = "chemistry_cursor_blink")
    val alpha = transition.animateFloat(
        initialValue = 1f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 1000
                1f at 0
                1f at 450
                0f at 500
                0f at 1000
            },
            repeatMode = RepeatMode.Restart,
        ),
        label = "chemistry_cursor_alpha",
    )
    return base.drawWithContent {
        drawContent()
        if (visible) drawLine(color.copy(alpha = alpha.value), Offset(x, y), Offset(x, y + height), strokeWidth = stroke)
    }
}

private enum class KeyboardPage { SYMBOLS, ELEMENTS, LETTERS }

private val elementSymbols = listOf(
    "H", "He", "Li", "Be", "B", "C", "N", "O", "F", "Ne",
    "Na", "Mg", "Al", "Si", "P", "S", "Cl", "Ar", "K", "Ca",
    "Sc", "Ti", "V", "Cr", "Mn", "Fe", "Co", "Ni", "Cu", "Zn",
    "Ga", "Ge", "As", "Se", "Br", "Kr", "Rb", "Sr", "Y", "Zr",
    "Nb", "Mo", "Tc", "Ru", "Rh", "Pd", "Ag", "Cd", "In", "Sn",
    "Sb", "Te", "I", "Xe", "Cs", "Ba", "La", "Ce", "Pr", "Nd",
    "Pm", "Sm", "Eu", "Gd", "Tb", "Dy", "Ho", "Er", "Tm", "Yb",
    "Lu", "Hf", "Ta", "W", "Re", "Os", "Ir", "Pt", "Au", "Hg",
    "Tl", "Pb", "Bi", "Po", "At", "Rn", "Fr", "Ra", "Ac", "Th",
    "Pa", "U", "Np", "Pu", "Am", "Cm", "Bk", "Cf", "Es", "Fm",
    "Md", "No", "Lr", "Rf", "Db", "Sg", "Bh", "Hs", "Mt", "Ds",
    "Rg", "Cn", "Nh", "Fl", "Mc", "Lv", "Ts", "Og",
)

private val qwertyRows = listOf(
    listOf("Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P"),
    listOf("A", "S", "D", "F", "G", "H", "J", "K", "L"),
    listOf("Z", "X", "C", "V", "B", "N", "M"),
)

@Composable
internal fun ChemistryKeyboard(
    kind: InputKind,
    onInsert: (String) -> Unit,
    onDelete: () -> Unit,
    onNewline: () -> Unit,
    onCollapse: () -> Unit,
) {
    var page by remember(kind) {
        mutableStateOf(if (kind == InputKind.CHEMICAL_FORMULA) KeyboardPage.ELEMENTS else KeyboardPage.SYMBOLS)
    }
    var shift by remember { mutableStateOf(true) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                PageButton("123", "数字与符号", page == KeyboardPage.SYMBOLS, Modifier.weight(1f)) { page = KeyboardPage.SYMBOLS }
                PageButton("⚗", "元素符号", page == KeyboardPage.ELEMENTS, Modifier.weight(1f)) { page = KeyboardPage.ELEMENTS }
                PageButton("ABC", "字母键盘", page == KeyboardPage.LETTERS, Modifier.weight(1f)) { page = KeyboardPage.LETTERS }
                PageIconButton("收起键盘", Modifier.width(48.dp), onCollapse) {
                    KeyboardCollapseIcon(Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Box(
                modifier = Modifier.fillMaxWidth().height(190.dp),
                contentAlignment = Alignment.TopCenter,
            ) {
                when (page) {
                    KeyboardPage.SYMBOLS -> SymbolsPage(kind, onInsert)
                    KeyboardPage.ELEMENTS -> ElementsPage(onInsert)
                    KeyboardPage.LETTERS -> LettersPage(shift, { shift = !shift }, onInsert)
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                KeyButton("", Modifier.weight(1f).height(38.dp), "空格") { onInsert(" ") }
                DeleteKeyButton(Modifier.width(52.dp).height(38.dp), onDelete)
                IconKeyButton(Modifier.width(52.dp).height(38.dp), "换行", onNewline) {
                    ReturnKeyIcon(Modifier.size(20.dp))
                }
            }
        }
    }
}

@Composable
internal fun NumericKeyboard(
    onInsert: (String) -> Unit,
    onDelete: () -> Unit,
    onToggleSign: () -> Unit,
    onCollapse: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 3.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("数字键盘", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
                PageIconButton("收起键盘", Modifier.width(48.dp), onCollapse) {
                    KeyboardCollapseIcon(Modifier.size(18.dp))
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 1.dp)
            Column(
                modifier = Modifier.fillMaxWidth().height(190.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                NumericKeyRow(listOf("7", "8", "9"), onInsert, end = {
                    DeleteKeyButton(Modifier.weight(1f).fillMaxHeight(), onDelete)
                })
                NumericKeyRow(listOf("4", "5", "6", "−"), onInsert)
                NumericKeyRow(listOf("1", "2", "3", "+"), onInsert)
                NumericKeyRow(listOf("±", "0", ".", "EXP"), onInsert, onToggleSign)
            }
        }
    }
}

@Composable
private fun ColumnScope.NumericKeyRow(
    keys: List<String>,
    onInsert: (String) -> Unit,
    onToggleSign: (() -> Unit)? = null,
    end: (@Composable RowScope.() -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth().weight(1f),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        keys.forEach { key ->
            val modifier = Modifier.weight(1f).fillMaxHeight()
            when (key) {
                "±" -> KeyButton(key, modifier, "切换正负号", 22.sp) { onToggleSign?.invoke() }
                "EXP" -> KeyButton(key, modifier, "输入科学计数法指数") { onInsert("e") }
                "−" -> KeyButton(key, modifier, fontSize = 22.sp) { onInsert("-") }
                else -> KeyButton(key, modifier, fontSize = if (key.length == 1) 22.sp else 16.sp) { onInsert(key) }
            }
        }
        end?.invoke(this)
    }
}

@Composable
private fun DeleteKeyButton(modifier: Modifier, onDelete: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val currentOnDelete by rememberUpdatedState(onDelete)
    val longPressTimeout = LocalViewConfiguration.current.longPressTimeoutMillis

    Surface(
        modifier = modifier.semantics {
            contentDescription = "删除"
            role = Role.Button
            onClick {
                currentOnDelete()
                true
            }
        }.indication(interactionSource, ripple()).pointerInput(longPressTimeout) {
            detectTapGestures(onPress = { position ->
                val press = PressInteraction.Press(position)
                interactionSource.emit(press)
                var released = false
                try {
                    coroutineScope {
                        currentOnDelete()
                        val repeatJob = launch {
                            delay(longPressTimeout)
                            while (true) {
                                currentOnDelete()
                                delay(75)
                            }
                        }
                        try {
                            released = tryAwaitRelease()
                        } finally {
                            repeatJob.cancel()
                        }
                    }
                } finally {
                    interactionSource.tryEmit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                }
            })
        },
        color = Color.White,
        contentColor = Color.Black,
        shape = RoundedCornerShape(8.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text("⌫", fontSize = 20.sp, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

@Composable
private fun SymbolsPage(
    kind: InputKind,
    onInsert: (String) -> Unit,
) {
    val rows = listOf(
        listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0"),
        listOf("+", "−", "×", "÷", "=", "≈", "^", "·", "(", ")"),
        listOf("⁰", "¹", "²", "³", "⁴", "⁵", "⁶", "⁷", "⁸", "⁹"),
        listOf("₀", "₁", "₂", "₃", "₄", "₅", "₆", "₇", "₈", "₉"),
        if (kind == InputKind.CHEMICAL_EQUATION) {
            listOf("(aq)", "(s)", "(g)", "(l)", "→", "⇌", ":", "⁺", "⁻", "₊", "₋")
        } else {
            listOf("(aq)", "(s)", "(g)", "(l)", "→", "[", "]", "⁺", "⁻", "₊", "₋")
        },
    )
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        rows.forEach { row -> KeyRow(row) { onInsert(it) } }
    }
}

@Composable
private fun ElementsPage(onInsert: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        elementSymbols.chunked(8).forEach { row -> KeyRow(row) { onInsert(it) } }
    }
}

@Composable
private fun LettersPage(shift: Boolean, onShift: () -> Unit, onInsert: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        qwertyRows.forEachIndexed { index, row ->
            Row(Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                if (index == 1) {
                    Spacer(Modifier.weight(0.5f))
                }
                if (index == 2) {
                    Spacer(Modifier.weight(1f))
                    KeyButton(if (shift) "⬆" else "⇧", Modifier.weight(1f).fillMaxHeight(), "切换大小写", 20.sp) { onShift() }
                }
                row.forEach { key ->
                    KeyButton(if (shift) key else key.lowercase(), Modifier.weight(1f).fillMaxHeight()) { onInsert(if (shift) key else key.lowercase()) }
                }
                if (index == 1) Spacer(Modifier.weight(0.5f))
                if (index == 2) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun KeyRow(keys: List<String>, onKey: (String) -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        keys.forEach { key -> KeyButton(key, Modifier.weight(1f)) { onKey(key) } }
    }
}

@Composable
private fun PageButton(label: String, description: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(34.dp).semantics { contentDescription = description },
        contentPadding = PaddingValues(horizontal = 2.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        border = if (selected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
        shape = RoundedCornerShape(8.dp),
    ) { Text(label, fontSize = 13.sp, maxLines = 1) }
}

@Composable
private fun PageIconButton(description: String, modifier: Modifier, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(34.dp).semantics { contentDescription = description },
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        shape = RoundedCornerShape(8.dp),
    ) { icon() }
}

@Composable
private fun KeyButton(label: String, modifier: Modifier, description: String? = null, fontSize: TextUnit = 13.sp, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.heightIn(min = 36.dp).then(if (description == null) Modifier else Modifier.semantics { contentDescription = description }),
        contentPadding = PaddingValues(horizontal = 1.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        shape = RoundedCornerShape(8.dp),
    ) { Text(label, fontSize = fontSize, textAlign = TextAlign.Center, maxLines = 1) }
}

@Composable
private fun IconKeyButton(modifier: Modifier, description: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.semantics { contentDescription = description },
        contentPadding = PaddingValues(0.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
        shape = RoundedCornerShape(8.dp),
    ) { icon() }
}

@Composable
private fun ReturnKeyIcon(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val stroke = 1.8.dp.toPx()
        val left = size.width * 0.18f
        val right = size.width * 0.82f
        val top = size.height * 0.24f
        val bottom = size.height * 0.72f
        val arrowTip = size.width * 0.14f
        val arrowHeight = size.height * 0.18f
        drawLine(color, Offset(right, top), Offset(right, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(right, bottom), Offset(left, bottom), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(left, bottom), Offset(arrowTip + size.width * 0.18f, bottom - arrowHeight), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(left, bottom), Offset(arrowTip + size.width * 0.18f, bottom + arrowHeight), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}

@Composable
private fun KeyboardCollapseIcon(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.onSurface
    Canvas(modifier) {
        val stroke = 1.8.dp.toPx()
        val centerX = size.width / 2f
        val top = size.height * 0.35f
        val centerY = size.height * 0.67f
        drawLine(color, Offset(size.width * 0.2f, top), Offset(centerX, centerY), strokeWidth = stroke, cap = StrokeCap.Round)
        drawLine(color, Offset(centerX, centerY), Offset(size.width * 0.8f, top), strokeWidth = stroke, cap = StrokeCap.Round)
    }
}
