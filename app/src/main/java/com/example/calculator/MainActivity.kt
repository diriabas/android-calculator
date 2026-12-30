package com.example.calculator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Bg = Color(0xFF121212)
private val DisplayBg = Color(0xFF0D0D0D)
private val KeyBg = Color(0xFF2C2C2C)
private val OpBg = Color(0xFF3B3B4F)
private val FnBg = Color(0xFF333333)
private val EqBg = Color(0xFF5C7CFA)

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
    var expr by remember { mutableStateOf("") }
    var done by remember { mutableStateOf("") }
    var fresh by remember { mutableStateOf(false) }

    fun internal(label: String) = when (label) {
        "÷" -> "/"
        "×" -> "*"
        "−" -> "-"
        else -> label
    }

    fun onKey(label: String) {
        when (label) {
            "C" -> { expr = ""; done = ""; fresh = false }
            "⌫" -> { expr = expr.dropLast(1); fresh = false }
            "=" -> {
                val r = evaluate(expr)
                if (r != null) {
                    done = expr.pretty() + " ="
                    expr = if (r == "Ошибка") "" else r
                    fresh = r != "Ошибка"
                }
            }
            else -> {
                val c = internal(label)
                val isOp = c in listOf("+", "-", "*", "/")
                if (fresh) {
                    if (!isOp && c != "%") expr = ""
                    fresh = false
                }
                if (expr.isEmpty() && c != "-" && (isOp || c == "%")) return
                if (isOp && expr.isNotEmpty() && expr.last() in "+-*/") expr = expr.dropLast(1)
                expr += c
                done = ""
            }
        }
    }

    val preview = if (expr.isEmpty()) "0" else (evaluate(expr) ?: expr.pretty())

    Column(
        modifier = Modifier.fillMaxSize().background(Bg).systemBarsPadding().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(DisplayBg)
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
                fontSize = 48.sp,
                textAlign = TextAlign.End,
                maxLines = 1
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
