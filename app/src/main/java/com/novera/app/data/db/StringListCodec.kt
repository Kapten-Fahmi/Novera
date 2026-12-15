package com.novera.app.data.db

/**
 * Codec JSON minimal untuk List<String> (genre/tag) tanpa menambah dependency.
 * Round-trip diuji di JVM: tanda kutip, backslash, newline, dan unicode escape.
 */
object StringListCodec {

    fun encode(values: List<String>): String {
        val out = StringBuilder()
        out.append('[')
        values.forEachIndexed { index, value ->
            if (index > 0) out.append(',')
            appendQuoted(out, value)
        }
        out.append(']')
        return out.toString()
    }

    fun decode(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val text = raw.trim()
        if (text.length < 2 || text.first() != '[' || text.last() != ']') return emptyList()
        val result = mutableListOf<String>()
        var i = 1
        while (i < text.length - 1) {
            while (i < text.length - 1 && text[i].isWhitespace()) i++
            if (i >= text.length - 1) break
            if (text[i] == ',') {
                i++
                continue
            }
            if (text[i] != '"') return emptyList()
            i++
            val value = StringBuilder()
            var closed = false
            while (i < text.length - 1) {
                val c = text[i]
                if (c == '"') {
                    closed = true
                    i++
                    break
                }
                if (c == '\\') {
                    i++
                    if (i >= text.length - 1) return emptyList()
                    when (val esc = text[i]) {
                        '"' -> value.append('"')
                        '\\' -> value.append('\\')
                        '/' -> value.append('/')
                        'b' -> value.append('\b')
                        'f' -> value.append('\u000C')
                        'n' -> value.append('\n')
                        'r' -> value.append('\r')
                        't' -> value.append('\t')
                        'u' -> {
                            if (i + 4 >= text.length) return emptyList()
                            val hex = text.substring(i + 1, i + 5)
                            val code = hex.toIntOrNull(16) ?: return emptyList()
                            value.append(code.toChar())
                            i += 4
                        }
                        else -> value.append(esc)
                    }
                    i++
                    continue
                }
                value.append(c)
                i++
            }
            if (!closed) return emptyList()
            result.add(value.toString())
        }
        return result
    }

    private fun appendQuoted(out: StringBuilder, value: String) {
        out.append('"')
        for (c in value) {
            when (c) {
                '"' -> out.append("\\\"")
                '\\' -> out.append("\\\\")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> {
                    if (c < ' ') {
                        out.append("\\u").append(c.code.toString(16).padStart(4, '0'))
                    } else {
                        out.append(c)
                    }
                }
            }
        }
        out.append('"')
    }
}
