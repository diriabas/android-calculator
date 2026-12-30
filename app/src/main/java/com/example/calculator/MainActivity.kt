package com.example.calculator

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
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
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF121212)
private val DisplayBg = Color(0xFF0D0D0D)
private val KeyBg = Color(0xFF2C2C2C)
private val OpBg = Color(0xFF3B3B4F)
private val FnBg = Color(0xFF333333)
private val EqBg = Color(0xFF5C7CFA)
private val PanelBg = Color(0xFF1E1E1E)
private val SelectedBg = Color(0xFF1B1B26)

private const val PREFS = "calculator"
private const val HISTORY_KEY = "history"
private const val TAPE_KEY = "tape"
private const val HISTORY_LIMIT = 50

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

private fun sizeFor(len: Int): TextUnit = when {
    len <= 9 -> 36.sp
    len <= 13 -> 30.sp
    len <= 18 -> 24.sp
    else -> 18.sp
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { CalculatorScreen() }
    }
}

private enum class Kind { NUM, OP, FN, EQ }

private val rows = listOf(
    listOf("C" to Kind.FN, "⌫" to Kind.FN, "%" to Kind.OP, "÷" to Kind.OP),
    listOf("7" to Kind.NUM, "8" to Kind.NUM, "9" to Kind.NUM, "×" to Kind.OP),
    listOf("4" to Kind.NUM, "5" to Kind.NUM, "6" to Kind.NUM, "−" to Kind.OP),
    listOf("1" to Kind.NUM, "2" to Kind.NUM, "3" to Kind.NUM, "+" to Kind.OP),
    listOf("0" to Kind.NUM, "." to Kind.NUM, "=" to Kind.EQ)
)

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
        if (t.isEmpty() || t.last() in "+-*/") setText(t + "#" + (i + 1))
    }

    fun onKey(label: String) {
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
                if (t.isEmpty() || t.last() in "+-*/.%") return
                setText(t + "%")
                finishLine()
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
                    if (t == "-") return
                    setText(if (t.last() in "+-*/") t.dropLast(1) + c else t + c)
                } else {
                    if (Regex(".*#\\d+$").matches(t)) return
                    if (c == "." && '.' in t.takeLastWhile { it.isDigit() || it == '.' }) return
                    setText(t + c)
                }
            }
        }
    }

    val tapeRows = computeRows(lines.toList())

    Box(modifier = Modifier.fillMaxSize().background(Bg)) {
        Column(
            modifier = Modifier.fillMaxSize().systemBarsPadding().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(DisplayBg)
            ) {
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
                        .clickable { showHistory = true }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(text = "⌄ Память", color = Color(0xFF777777), fontSize = 14.sp)
                }
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp)
                ) {
                    itemsIndexed(lines) { i, t ->
                        val res = tapeRows.getOrNull(i)?.result
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (i == sel) SelectedBg else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.End
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().clickable { sel = i },
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = "" + (i + 1), color = Color(0xFF5C7CFA), fontSize = 14.sp)
                                Spacer(modifier = Modifier.weight(1f))
                                Text(
                                    text = t.pretty(),
                                    color = Color(0xFF9A9A9A),
                                    fontSize = if (t.length <= 20) 20.sp else 15.sp
                                )
                            }
                            Text(
                                text = res ?: (if (t.isEmpty()) "0" else " "),
                                color = if (res != null) Color(0xFFF5F5F5) else Color(0xFF555555),
                                fontSize = sizeFor(res.orEmpty().length),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.clickable { link(i) }
                            )
                        }
                    }
                }
            }

            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    row.forEach { (label, kind) ->
                        Key(label, kind, Modifier.weight(1f)) { onKey(label) }
                    }
                }
            }
        }

        if (showHistory) {
            HistoryPanel(
                entries = history,
                modifier = Modifier.align(Alignment.TopCenter),
                onPick = { result ->
                    val t = lines[sel]
                    if (t.isEmpty() || t.last() in "+-*/") setText(t + result)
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
            Text(text = "Память пуста", color = Color(0xFF777777), fontSize = 16.sp)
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
                                text = parts[0].pretty(),
                                color = Color(0xFF777777),
                                fontSize = 16.sp
                            )
                            Text(
                                text = "= " + parts[1],
                                color = Color(0xFFF5F5F5),
                                fontSize = 26.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun String.pretty() = replace('*', '×').replace('/', '÷').replace('-', '−')

@Composable
private fun Key(label: String, kind: Kind, modifier: Modifier, onClick: () -> Unit) {
    val (bg, fg) = when (kind) {
        Kind.NUM -> KeyBg to Color(0xFFEEEEEE)
        Kind.OP -> OpBg to Color(0xFF9DB4FF)
        Kind.FN -> FnBg to Color(0xFFFF8A80)
        Kind.EQ -> EqBg to Color.White
    }
    Box(
        modifier = modifier
            .height(68.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text = label, color = fg, fontSize = 26.sp)
    }
}
