package com.example.calculator

import java.math.BigDecimal
import java.math.RoundingMode

private class Parser(private val s: String) {
    var i = 0
    private var lastPct = false
    private var termPct = false

    fun expr(): Double {
        var v = term()
        while (i < s.length && (s[i] == '+' || s[i] == '-')) {
            val op = s[i++]
            var t = term()
            if (termPct) t *= v
            v = if (op == '+') v + t else v - t
        }
        return v
    }

    private fun term(): Double {
        var v = unary()
        var pctOnly = lastPct
        while (i < s.length && (s[i] == '*' || s[i] == '/')) {
            val op = s[i++]
            val t = unary()
            v = if (op == '*') v * t else v / t
            pctOnly = false
        }
        termPct = pctOnly
        return v
    }

    private fun unary(): Double {
        if (i < s.length && s[i] == '-') {
            i++
            return -unary()
        }
        return number()
    }

    private fun number(): Double {
        var v: Double
        if (i < s.length && s[i] == '(') {
            i++
            v = expr()
            if (i < s.length && s[i] == ')') i++
        } else {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            v = s.substring(start, i).toDouble()
        }
        lastPct = false
        while (i < s.length && s[i] == '%') {
            i++
            v /= 100
            lastPct = true
        }
        return v
    }
}

/** Возвращает отформатированный результат или null, если выражение некорректно. */
fun evaluate(input: String): String? {
    var s = input
    if (s.isNotEmpty() && s.last() in "+-*/.") s = s.dropLast(1)
    if (s.isEmpty()) return null
    return try {
        val p = Parser(s)
        val r = p.expr()
        if (p.i != s.length) null else format(r)
    } catch (e: Exception) {
        null
    }
}

private fun format(r: Double): String {
    if (r.isNaN() || r.isInfinite()) return "Ошибка"
    return BigDecimal(r).setScale(10, RoundingMode.HALF_UP)
        .stripTrailingZeros().toPlainString()
}
