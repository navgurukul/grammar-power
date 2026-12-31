package org.navgurukul.grammarpower

import java.io.File
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/**
 * [Prefs] in a properties file (desktop): the same keys data/Store.kt uses on Android, one line each.
 *
 * Values carry their type: `i:19`, `b:true`, `s:text`, `set:<count>|<items>` (items comma-separated, with `%` and `,`
 * percent-escaped, so any text survives). The file is written whole to a temporary file next to it, then moved over
 * it, so a crash or power cut mid-write leaves the old progress, never half a file.
 */
class FilePrefs(private val file: File) : Prefs {
    private val values: MutableMap<String, String> = load()

    private fun load(): MutableMap<String, String> {
        if (!file.isFile) return mutableMapOf()
        return runCatching {
            val p = Properties()
            file.inputStream().use { p.load(it) }
            p.stringPropertyNames().associateWith { p.getProperty(it) }.toMutableMap()
        }.getOrElse { mutableMapOf() }
    }

    @Synchronized private fun raw(key: String): String? = values[key]

    override fun getInt(key: String, default: Int): Int =
        raw(key)?.takeIf { it.startsWith("i:") }?.substring(2)?.toIntOrNull() ?: default

    override fun getString(key: String, default: String?): String? =
        raw(key)?.takeIf { it.startsWith("s:") }?.substring(2) ?: default

    override fun getBoolean(key: String, default: Boolean): Boolean =
        when (raw(key)) { "b:true" -> true; "b:false" -> false; else -> default }

    override fun getStringSet(key: String, default: Set<String>?): Set<String>? =
        raw(key)?.takeIf { it.startsWith("set:") }?.let { decodeSet(it.substring(4)) } ?: default

    override fun edit(): Prefs.Editor = Editor()

    private inner class Editor : Prefs.Editor {
        private val changes = mutableMapOf<String, String?>()
        private var clear = false

        override fun putInt(key: String, value: Int) = apply { changes[key] = "i:$value" }
        override fun putString(key: String, value: String?) = apply { changes[key] = value?.let { "s:$it" } }
        override fun putBoolean(key: String, value: Boolean) = apply { changes[key] = "b:$value" }
        override fun putStringSet(key: String, value: Set<String>?) = apply { changes[key] = value?.let { "set:" + encodeSet(it) } }
        override fun clear() = apply { clear = true }

        override fun commit(): Boolean = synchronized(this@FilePrefs) {
            val next = if (clear) mutableMapOf() else values.toMutableMap()
            changes.forEach { (k, v) -> if (v == null) next.remove(k) else next[k] = v }
            val ok = runCatching { write(next) }.isSuccess
            if (ok) { values.clear(); values.putAll(next) }
            ok
        }
    }

    private fun write(map: Map<String, String>) {
        val dir = file.absoluteFile.parentFile
        dir.mkdirs()
        val tmp = File(dir, file.name + ".tmp")
        val p = Properties()
        map.forEach { (k, v) -> p.setProperty(k, v) }
        tmp.outputStream().use { out -> p.store(out, "Grammar Power progress"); out.fd.sync() }
        try {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: AtomicMoveNotSupportedException) {
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    internal companion object {
        fun encodeSet(set: Set<String>): String =
            "${set.size}|" + set.joinToString(",") { it.replace("%", "%25").replace(",", "%2C") }

        fun decodeSet(text: String): Set<String>? {
            val bar = text.indexOf('|')
            if (bar < 0) return null
            val n = text.substring(0, bar).toIntOrNull() ?: return null
            if (n == 0) return emptySet()
            val items = text.substring(bar + 1).split(',').map(::unescape)
            return if (items.size == n) items.toSet() else null
        }

        /** Undoes the escaping in one pass, so "%252C" comes back as "%2C". */
        private fun unescape(s: String): String = buildString {
            var i = 0
            while (i < s.length) {
                when {
                    s.startsWith("%25", i) -> { append('%'); i += 3 }
                    s.startsWith("%2C", i) -> { append(','); i += 3 }
                    else -> { append(s[i]); i++ }
                }
            }
        }
    }
}
