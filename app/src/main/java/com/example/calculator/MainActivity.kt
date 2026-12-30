package com.example.calculator

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.math.BigDecimal
import java.math.RoundingMode

private val Bg = Color(0xFF161A22)
private val KeyLight = Color(0xFF2C3446)
private val KeyDark = Color(0xFF242938)
private val Green = Color(0xFF2FA84F)
private val GreenText = Color(0xFF4CAF50)
private val PanelBg = Color(0xFF1E2430)
private val Muted = Color(0xFFB0B5C0)

private const val PREFS = "calculator"
private const val HISTORY_KEY = "history"
private const val TAPE_KEY = "tape"
private const val HISTORY_LIMIT = 50
private const val UNDO_LIMIT = 100

private fun loadLines(ctx: Context, key: String): List<String> =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(key, "")
        .orEmpty()
        .split("\n")

private fun saveList(ctx: Context, key: String, list: List<String>) {
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(key, list.joinToString("\n"))
        .apply()
}

private fun group(num: String): String {
    val dot = num.indexOf('.')
    val int = if (dot >= 0) num.substring(0, dot) else num
    val frac = if (dot >= 0) num.substring(dot + 1) else null
    val grouped = int.reversed().chunked(3).joinToString("\u202F").reversed()
    return if (frac != null) grouped + "," + frac else grouped
}

private fun formatExpr(s: String): String {
    val sb = StringBuilder()
    var i = 0
    while (i < s.length) {
        val c = s[i]
        when {
            c.isDigit() || c == '.' -> {
                val start = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                sb.append(group(s.substring(start, i)))
            }
            c in "+-*/" -> {
                val prev = sb.lastOrNull()
                val binary = prev != null && (prev.isDigit() || prev == ')' || prev == '%' || prev == ',')
                val sym = when (c) {
                    '*' -> "×"
                    '/' -> "÷"
                    '-' -> "−"
                    else -> "+"
                }
                if (binary) sb.append(' ').append(sym).append(' ') else sb.append(sym)
                i++
            }
            c == '%' -> {
                sb.append(" %")
                i++
            }
            else -> {
                sb.append(c)
                i++
            }
        }
    }
    return sb.toString()
}

private fun formatResult(r: String): String {
    if (r == "Ошибка") return r
    val bd = BigDecimal(r)
    val scale = if (bd.signum() == 0 || bd.abs() >= BigDecimal("0.01")) 2 else 6
    val plain = bd.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()
    return group(plain)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CalculatorScreen() }
    }
}

private enum class Kind { NUM, OP, FN, EQ }

@Composable
fun CalculatorScreen() {
    val ctx = LocalContext.current
    val history = remember {
        mutableStateListOf<String>().apply {
            addAll(loadLines(ctx, HISTORY_KEY).filter { it.isNotBlank() })
        }
    }
    val lines = remember {
        mutableStateListOf<String>().apply {
            addAll(loadLines(ctx, TAPE_KEY))
            if (isEmpty()) add("")
        }
    }
    val undoStack = remember { mutableStateListOf<String>() }
    var sel by remember { mutableStateOf(lines.lastIndex) }
    var showHistory by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    LaunchedEffect(lines.size, sel) {
        if (sel in lines.indices) listState.animateScrollToItem(sel)
    }

    fun internal(label: String) = when (label) {
        "÷" -> "/"
        "×" -> "*"
        "−" -> "-"
        "," -> "."
        else -> label
    }

    fun setText(t: String) {
        lines[sel] = t
        saveList(ctx, TAPE_KEY, lines)
    }

    fun finishLine() {
        val row = computeRows(lines.toList())[sel]
        val r = row.result ?: return
        val e = row.resolved ?: return
        if (r == "Ошибка") return
        if (e.drop(1).any { it in "+-*/%" }) {
            history.add(0, e + "\t" + r)
            while (history.size > HISTORY_LIMIT) history.removeAt(history.size - 1)
            saveList(ctx, HISTORY_KEY, history)
        }
        if (lines.last().isNotEmpty()) lines.add("")
        sel = lines.lastIndex
        saveList(ctx, TAPE_KEY, lines)
    }

    fun link(i: Int) {
        if (i >= sel) {
            sel = i
            return
        }
        val t = lines[sel]
        val r = computeRows(lines.toList())[i].result
        if (r == null || r == "Ошибка") return
        if (t.isEmpty() || t.last() in "+-*/(") setText(t + "#" + (i + 1))
    }

    fun handleKey(label: String) {
        val t = lines[sel]
        when (label) {
            "C" -> {
                if (t.isNotEmpty()) {
                    setText("")
                } else {
                    lines.clear()
                    lines.add("")
                    sel = 0
                    saveList(ctx, TAPE_KEY, lines)
                }
            }
            "⌫" -> {
                val m = Regex("#\\d+$").find(t)
                setText(if (m != null) t.removeRange(m.range) else t.dropLast(1))
            }
            "=" -> finishLine()
            "%" -> {
                if (t.isEmpty() || t.last() in "+-*/.%(") return
                setText(t + "%")
                finishLine()
            }
            "(" -> {
                if (t.isEmpty() || t.last() in "+-*/(") setText(t + "(")
            }
            ")" -> {
                val open = t.count { it == '(' } - t.count { it == ')' }
                if (open > 0 && t.isNotEmpty() && (t.last().isDigit() || t.last() == ')')) setText(t + ")")
            }
            "00" -> {
                if (t.isEmpty()) return
                if (Regex(".*#\\d+$").matches(t)) return
                if (t.last().isDigit() || t.last() == '.') setText(t + "00")
            }
            else -> {
                val c = internal(label)
                if (c in listOf("+", "-", "*", "/")) {
                    if (t.isEmpty()) {
                        if (c == "-") {
                            setText("-")
                        } else if (sel > 0) {
                            val prev = computeRows(lines.toList())[sel - 1].result
                            if (prev != null && prev != "Ошибка") setText("#" + sel + c)
                        }
                        return
                    }
                    if (t.last() == '(') {
                        if (c == "-") setText(t + c)
                        return
                    }
                    if (t == "-") return
                    setText(if (t.last() in "+-*/") t.dropLast(1) + c else t + c)
                } else {
                    if (t.isNotEmpty() && t.last() == ')') return
                    if (Regex(".*#\\d+$").matches(t)) return
                    if (c == "." && '.' in t.takeLastWhile { it.isDigit() || it == '.' }) return
                    setText(t + c)
                }
            }
        }
    }

    fun snapshot() = lines.joinToString("\n") + "|" + sel

    fun undo() {
        if (undoStack.isEmpty()) return
        val s = undoStack.removeAt(undoStack.size - 1)
        val idx = s.lastIndexOf('|')
        val restored = s.substring(0, idx).split("\n")
        lines.clear()
        lines.addAll(restored)
        sel = s.substring(idx + 1).toInt().coerceIn(0, lines.lastIndex)
        saveList(ctx, TAPE_KEY, lines)
    }

    fun onKey(label: String) {
        if (label == "↶") {
            undo()
            return
        }
        val before = snapshot()
        handleKey(label)
        if (snapshot() != before) {
            undoStack.add(before)
            if (undoStack.size > UNDO_LIMIT) undoStack.removeAt(0)
        }
    }

    val tapeRows = computeRows(lines.toList())

    fun share() {
        val text = lines.indices
            .filter { lines[it].isNotBlank() && tapeRows[it].result != null }
            .joinToString("\n") { i ->
                formatExpr(tapeRows[i].resolved ?: lines[i]) + " = " + formatResult(tapeRows[i].result!!)
            }
        if (text.isEmpty()) return
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        ctx.startActivity(Intent.createChooser(intent, null))
    }

    Box(modifier = Modifier.fillMaxSize().background(Bg)) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (total > 60f) showHistory = true },
                            onVerticalDrag = { _, dy -> total += dy }
                        )
                    }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Память",
                    color = Muted,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable { showHistory = true }.padding(12.dp)
                )
                Text(
                    text = "Поделиться",
                    color = Muted,
                    fontSize = 16.sp,
                    modifier = Modifier.clickable { share() }.padding(12.dp)
                )
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp)
            ) {
                itemsIndexed(lines) { i, t ->
                    val row = tapeRows.getOrNull(i)
                    val expr = formatExpr(row?.resolved ?: t)
                    val res = row?.result?.let { formatResult(it) }
                    TapeLine(
                        expr = expr,
                        result = res,
                        selected = i == sel,
                        onExpr = { sel = i },
                        onResult = { link(i) }
                    )
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                KeyRow(listOf("↶" to Kind.FN, "C" to Kind.FN, "⌫" to Kind.FN, "÷" to Kind.OP), ::onKey)
                KeyRow(listOf("(" to Kind.NUM, ")" to Kind.NUM, "%" to Kind.NUM, "×" to Kind.OP), ::onKey)
                KeyRow(listOf("7" to Kind.NUM, "8" to Kind.NUM, "9" to Kind.NUM, "−" to Kind.OP), ::onKey)
                KeyRow(listOf("4" to Kind.NUM, "5" to Kind.NUM, "6" to Kind.NUM, "+" to Kind.OP), ::onKey)
                Row(modifier = Modifier.fillMaxWidth().height(144.dp)) {
                    Column(modifier = Modifier.weight(3f)) {
                        Row(modifier = Modifier.weight(1f)) {
                            listOf("1", "2", "3").forEach { l ->
                                KeyBox(l, Kind.NUM, Modifier.weight(1f).fillMaxHeight(), ::onKey)
                            }
                        }
                        Row(modifier = Modifier.weight(1f)) {
                            listOf("0", "00", ",").forEach { l ->
                                KeyBox(l, Kind.NUM, Modifier.weight(1f).fillMaxHeight(), ::onKey)
                            }
                        }
                    }
                    KeyBox("=", Kind.EQ, Modifier.weight(1f).fillMaxHeight(), ::onKey)
                }
            }
        }

        if (showHistory) {
            HistoryPanel(
                entries = history,
                modifier = Modifier.align(Alignment.TopCenter),
                onPick = { result ->
                    val t = lines[sel]
                    if (t.isEmpty() || t.last() in "+-*/(") setText(t + result)
                    showHistory = false
                },
                onClear = {
                    history.clear()
                    saveList(ctx, HISTORY_KEY, history)
                },
                onClose = { showHistory = false }
            )
        }
    }
}

@Composable
private fun TapeLine(
    expr: String,
    result: String?,
    selected: Boolean,
    onExpr: () -> Unit,
    onResult: () -> Unit
) {
    val total = expr.length + (result?.length ?: 0)
    val size = when {
        total <= 12 -> 40.sp
        total <= 16 -> 32.sp
        total <= 21 -> 26.sp
        total <= 27 -> 20.sp
        else -> 16.sp
    }
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (expr.isEmpty() && result == null) {
            if (selected) {
                Text(text = "0", color = Color(0xFF5E6575), fontSize = size, fontWeight = FontWeight.Light)
            }
        } else {
            Text(
                text = expr,
                color = Color(0xFFE6E8EC),
                fontSize = size,
                fontWeight = FontWeight.Light,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.weight(1f, fill = false).clickable(onClick = onExpr)
            )
            if (result != null) {
                Text(
                    text = " = ",
                    color = Muted,
                    fontSize = size,
                    fontWeight = FontWeight.Light,
                    maxLines = 1,
                    softWrap = false
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Green else Color.Transparent)
                        .clickable(onClick = onResult)
                        .padding(horizontal = 6.dp)
                ) {
                    Text(
                        text = result,
                        color = if (selected) Color.White else GreenText,
                        fontSize = size,
                        fontWeight = FontWeight.Light,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun KeyRow(keys: List<Pair<String, Kind>>, onKey: (String) -> Unit) {
    Row(modifier = Modifier.fillMaxWidth().height(72.dp)) {
        keys.forEach { (label, kind) ->
            KeyBox(label, kind, Modifier.weight(1f).fillMaxHeight(), onKey)
        }
    }
}

@Composable
private fun KeyBox(label: String, kind: Kind, modifier: Modifier, onKey: (String) -> Unit) {
    val bg = when (kind) {
        Kind.NUM -> KeyLight
        Kind.OP, Kind.FN -> KeyDark
        Kind.EQ -> Green
    }
    val fg = when (kind) {
        Kind.OP, Kind.EQ -> Color.White
        else -> Color(0xFFC9CED8)
    }
    Box(
        modifier = modifier
            .background(bg)
            .border(0.5.dp, Bg)
            .clickable { onKey(label) },
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = fg, fontSize = 28.sp, fontWeight = FontWeight.Light)
    }
}

@Composable
private fun HistoryPanel(
    entries: List<String>,
    modifier: Modifier,
    onPick: (String) -> Unit,
    onClear: () -> Unit,
    onClose: () -> Unit
) {
    var total by remember { mutableStateOf(0f) }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .fillMaxHeight(0.7f)
            .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
            .background(PanelBg)
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -120f) onClose() },
                    onVerticalDrag = { _, dy -> total += dy }
                )
            }
            .systemBarsPadding()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Память", color = Color(0xFFF5F5F5), fontSize = 22.sp)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Очистить",
                    color = Color(0xFFFF8A80),
                    fontSize = 16.sp,
                    modifier = Modifier.clickable(onClick = onClear).padding(8.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "✕",
                    color = Color(0xFFEEEEEE),
                    fontSize = 20.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(8.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        if (entries.isEmpty()) {
            Text(text = "Память пуста", color = Muted, fontSize = 16.sp)
        } else {
            LazyColumn(modifier = Modifier.fillMaxWidth()) {
                items(entries) { entry ->
                    val parts = entry.split("\t")
                    if (parts.size == 2) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onPick(parts[1]) }
                                .padding(vertical = 10.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = formatExpr(parts[0]),
                                color = Muted,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "= " + formatResult(parts[1]),
                                color = GreenText,
                                fontSize = 26.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
