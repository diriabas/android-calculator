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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF121212)
private val DisplayBg = Color(0xFF0D0D0D)
private val KeyBg = Color(0xFF2C2C2C)
private val OpBg = Color(0xFF3B3B4F)
private val FnBg = Color(0xFF333333)
private val EqBg = Color(0xFF5C7CFA)
private val PanelBg = Color(0xFF1E1E1E)

private const val PREFS = "calculator"
private const val HISTORY_KEY = "history"
private const val HISTORY_LIMIT = 50

private fun loadHistory(ctx: Context): List<String> =
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .getString(HISTORY_KEY, "")
        .orEmpty()
        .split("\n")
        .filter { it.isNotBlank() }

private fun saveHistory(ctx: Context, list: List<String>) {
    ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        .edit()
        .putString(HISTORY_KEY, list.joinToString("\n"))
        .apply()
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
    val history = remember { mutableStateListOf<String>().apply { addAll(loadHistory(ctx)) } }
    var showHistory by remember { mutableStateOf(false) }
    var expr by remember { mutableStateOf("") }
    var done by remember { mutableStateOf("") }
    var fresh by remember { mutableStateOf(false) }

    fun internal(label: String) = when (label) {
        "÷" -> "/"
        "×" -> "*"
        "−" -> "-"
        else -> label
    }

    fun finish(e: String) {
        val r = evaluate(e) ?: return
        val isAction = e.drop(1).any { it in "+-*/%" }
        if (isAction && r != "Ошибка") {
            history.add(0, e + "\t" + r)
            while (history.size > HISTORY_LIMIT) history.removeAt(history.size - 1)
            saveHistory(ctx, history)
        }
        done = e.pretty() + " ="
        expr = if (r == "Ошибка") "" else r
        fresh = r != "Ошибка"
    }

    fun onKey(label: String) {
        when (label) {
            "C" -> { expr = ""; done = ""; fresh = false }
            "⌫" -> { expr = expr.dropLast(1); fresh = false }
            "=" -> {
                if (fresh) return
                finish(expr)
            }
            "%" -> {
                if (fresh || expr.isEmpty() || expr.last() in "+-*/.%") return
                finish(expr + "%")
            }
            else -> {
                val c = internal(label)
                val isOp = c in listOf("+", "-", "*", "/")
                if (fresh) {
                    expr = ""
                    fresh = false
                }
                if (expr.isEmpty() && c != "-" && isOp.not() && !c[0].isDigit() && c != ".") return
                if (expr.isEmpty() && isOp && c != "-") return
                if (isOp && expr.isNotEmpty() && expr.last() in "+-*/") expr = expr.dropLast(1)
                expr += c
                done = ""
            }
        }
    }

    val preview = if (expr.isEmpty()) "0" else (evaluate(expr) ?: expr.pretty())
    val bigSize = when {
        preview.length <= 9 -> 48.sp
        preview.length <= 13 -> 36.sp
        preview.length <= 18 -> 28.sp
        else -> 22.sp
    }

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
                    .pointerInput(Unit) {
                        var total = 0f
                        detectVerticalDragGestures(
                            onDragStart = { total = 0f },
                            onDragEnd = { if (total > 120f) showHistory = true },
                            onVerticalDrag = { _, dy -> total += dy }
                        )
                    }
                    .padding(20.dp),
                verticalArrangement = Arrangement.Bottom,
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = if (done.isNotEmpty()) done else expr.pretty(),
                    color = Color(0xFF777777),
                    fontSize = 20.sp,
                    textAlign = TextAlign.End
                )
                Text(
                    text = preview,
                    color = Color(0xFFF5F5F5),
                    fontSize = bigSize,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    softWrap = false
                )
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
                    expr = result
                    done = ""
                    fresh = false
                    showHistory = false
                },
                onClear = {
                    history.clear()
                    saveHistory(ctx, history)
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
