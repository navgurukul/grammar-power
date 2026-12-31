package org.navgurukul.grammarpower

/**
 * Settings and progress as one piece of text, for the web app's localStorage ([WebPrefs]). Each line is
 * "type, key, value" separated by tabs; a set's values are separated by \u001f. In common code so it can be tested.
 */
object PrefsCodec {
    private const val SEP = '\u001f'

    fun encode(m: Map<String, Any>): String = m.entries.joinToString("\n") { (k, v) ->
        val (t, text) = when (v) {
            is Int -> "i" to v.toString()
            is Boolean -> "b" to v.toString()
            is Set<*> -> "S" to v.joinToString(SEP.toString())
            else -> "s" to v.toString()
        }
        "$t\t${esc(k)}\t${esc(text)}"
    }

    fun decode(text: String?): MutableMap<String, Any> {
        val m = mutableMapOf<String, Any>()
        text?.lineSequence()?.forEach { line ->
            val parts = line.split('\t')
            if (parts.size != 3) return@forEach
            val k = unesc(parts[1]); val v = unesc(parts[2])
            when (parts[0]) {
                "i" -> v.toIntOrNull()?.let { m[k] = it }
                "b" -> m[k] = v == "true"
                "S" -> m[k] = if (v.isEmpty()) emptySet() else v.split(SEP).toSet()
                "s" -> m[k] = v
            }
        }
        return m
    }

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")
    private fun unesc(s: String) = buildString {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                append(when (s[i + 1]) { 'n' -> '\n'; 't' -> '\t'; else -> s[i + 1] }); i += 2
            } else { append(c); i++ }
        }
    }
}
