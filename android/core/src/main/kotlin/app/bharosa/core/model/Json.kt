package app.bharosa.core.model

/**
 * A small JSON reader for the model's one-object reply. Core has no
 * libraries, and the reply is a few dozen tokens, so a plain recursive
 * reader is enough. Returns Map, List, String, Double, Boolean or null;
 * throws IllegalArgumentException on anything that is not JSON.
 */
object Json {
    private const val MAX_DEPTH = 8

    /** [maxDepth] above the default only for trusted, library-made JSON (LiteRt.kt reads LiteRT-LM's reply with it). */
    fun parse(text: String, maxDepth: Int = MAX_DEPTH): Any? {
        val r = Reader(text, maxDepth)
        r.ws()
        val v = r.value(0)
        r.ws()
        require(r.i == text.length) { "trailing text at ${r.i}" }
        return v
    }

    /** The first {...} in the text, for a model that wrapped its JSON in words or a ``` block. */
    fun firstObject(text: String): Map<*, *>? {
        val start = text.indexOf('{')
        if (start < 0) return null
        var depth = 0; var inStr = false; var esc = false
        for (k in start until text.length) {
            val c = text[k]
            if (inStr) { if (esc) esc = false else if (c == '\\') esc = true else if (c == '"') inStr = false; continue }
            when (c) {
                '"' -> inStr = true
                '{' -> depth++
                '}' -> { depth--; if (depth == 0) return runCatching { parse(text.substring(start, k + 1)) as? Map<*, *> }.getOrNull() }
            }
        }
        return null
    }

    private class Reader(val s: String, val maxDepth: Int) {
        var i = 0
        fun ws() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun value(d: Int): Any? {
            require(d <= maxDepth) { "too deep" }
            require(i < s.length) { "end of text" }
            return when (val c = s[i]) {
                '{' -> obj(d)
                '[' -> arr(d)
                '"' -> str()
                't' -> word("true", true)
                'f' -> word("false", false)
                'n' -> word("null", null)
                else -> if (c == '-' || c.isDigit()) num() else throw IllegalArgumentException("unexpected '$c' at $i")
            }
        }
        private fun word(w: String, v: Any?): Any? { require(s.startsWith(w, i)) { "bad word at $i" }; i += w.length; return v }
        private fun num(): Double {
            val st = i
            if (s[i] == '-') i++
            while (i < s.length && (s[i].isDigit() || s[i] in ".eE+-")) i++
            return s.substring(st, i).toDoubleOrNull() ?: throw IllegalArgumentException("bad number at $st")
        }
        private fun str(): String {
            i++
            val b = StringBuilder()
            while (true) {
                require(i < s.length) { "open string" }
                val c = s[i++]
                when (c) {
                    '"' -> return b.toString()
                    '\\' -> {
                        require(i < s.length) { "open escape" }
                        when (val e = s[i++]) {
                            'n' -> b.append('\n'); 't' -> b.append('\t'); 'r' -> b.append('\r')
                            'b' -> b.append('\b'); 'f' -> b.append('\u000c')
                            'u' -> { require(i + 4 <= s.length) { "short \\u" }; b.append(s.substring(i, i + 4).toInt(16).toChar()); i += 4 }
                            else -> b.append(e)
                        }
                    }
                    else -> b.append(c)
                }
            }
        }
        private fun arr(d: Int): List<Any?> {
            i++; ws()
            val out = mutableListOf<Any?>()
            if (i < s.length && s[i] == ']') { i++; return out }
            while (true) {
                ws(); out += value(d + 1); ws()
                require(i < s.length) { "open array" }
                when (s[i++]) { ',' -> continue; ']' -> return out; else -> throw IllegalArgumentException("bad array at ${i - 1}") }
            }
        }
        private fun obj(d: Int): Map<String, Any?> {
            i++; ws()
            val out = LinkedHashMap<String, Any?>()
            if (i < s.length && s[i] == '}') { i++; return out }
            while (true) {
                ws()
                require(i < s.length && s[i] == '"') { "key expected at $i" }
                val k = str(); ws()
                require(i < s.length && s[i] == ':') { "colon expected at $i" }
                i++; ws()
                out[k] = value(d + 1); ws()
                require(i < s.length) { "open object" }
                when (s[i++]) { ',' -> continue; '}' -> return out; else -> throw IllegalArgumentException("bad object at ${i - 1}") }
            }
        }
    }
}
