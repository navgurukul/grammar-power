package org.navgurukul.grammarpower.domain

/** A newer release of the app, from the release's latest.json. */
data class Update(val version: String, val url: String, val notes: String)

/**
 * The update check of apps that no store updates (Windows): latest.json is `{"version":"1.2.4","url":"…","notes":"…"}`.
 * Anything that isn't that shape gives no update, so a broken file or an error page never shows a card.
 */
object Updates {
    private val VERSION = Regex("^\\d+(\\.\\d+)*$")

    /** The update [json] describes if it is newer than [current], else null. */
    fun available(json: String?, current: String): Update? = parse(json)?.takeIf { isNewer(it.version, current) }

    fun parse(json: String?): Update? = runCatching { read(json) }.getOrNull()

    private fun read(json: String?): Update? {
        val text = json?.trim() ?: return null
        if (!text.startsWith("{") || !text.endsWith("}")) return null
        val version = field(text, "version")?.trim() ?: return null
        val url = field(text, "url")?.trim() ?: return null
        if (!VERSION.matches(version)) return null
        if (!url.startsWith("https://") && !url.startsWith("http://")) return null
        return Update(version, url, field(text, "notes").orEmpty().trim())
    }

    /** Whether [candidate] is a later version than [current], number by number: 1.2.10 is later than 1.2.9. */
    fun isNewer(candidate: String, current: String): Boolean {
        val a = parts(candidate) ?: return false
        val b = parts(current) ?: return false
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }

    private fun parts(v: String): List<Long>? =
        v.trim().takeIf { VERSION.matches(it) }?.split('.')?.map { it.toLongOrNull() ?: return null }

    /**
     * The string value of "[name]" in a flat JSON object, with its escapes undone; null if missing or not a string.
     * A broken escape throws, so the whole file counts as malformed.
     */
    private fun field(json: String, name: String): String? {
        val m = Regex("\"" + Regex.escape(name) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json) ?: return null
        val raw = m.groupValues[1]
        val out = StringBuilder()
        var i = 0
        while (i < raw.length) {
            val c = raw[i]
            if (c != '\\' || i + 1 >= raw.length) { out.append(c); i++; continue }
            when (val e = raw[i + 1]) {
                'n' -> out.append('\n')
                't' -> out.append('\t')
                'r' -> out.append('\r')
                'b' -> out.append('\b')
                'f' -> out.append('\u000C')
                'u' -> {
                    val hex = raw.substring(i + 2, minOf(i + 6, raw.length))
                    val code = hex.takeIf { it.length == 4 }?.toIntOrNull(16) ?: throw IllegalArgumentException("Bad \\u escape")
                    out.append(code.toChar()); i += 4
                }
                else -> out.append(e) // \" \\ \/
            }
            i += 2
        }
        return out.toString()
    }
}
