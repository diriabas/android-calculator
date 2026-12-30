package com.example.calculator

data class Row(val resolved: String?, val result: String?)

private val refRegex = Regex("#(\\d+)")

/** Считает все строки ленты по порядку. Ссылка #k берёт результат строки k, если она выше текущей. */
fun computeRows(texts: List<String>): List<Row> {
    val out = ArrayList<Row>()
    for ((i, t) in texts.withIndex()) {
        var ok = true
        val resolved = refRegex.replace(t) { m ->
            val k = m.groupValues[1].toInt() - 1
            val v = if (k in 0 until i) out[k].result else null
            if (v == null || v == "Ошибка") {
                ok = false
                "0"
            } else {
                v
            }
        }
        val result = if (!ok || t.isBlank()) null else evaluate(resolved)
        out.add(Row(if (ok) resolved else null, result))
    }
    return out
}
