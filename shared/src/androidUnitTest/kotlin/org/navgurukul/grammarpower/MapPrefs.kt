package org.navgurukul.grammarpower

/** An in-memory [Prefs] that keeps values as SharedPreferences would. */
internal class MapPrefs : Prefs {
    val map = mutableMapOf<String, Any>()
    override fun getInt(key: String, default: Int) = map[key] as? Int ?: default
    override fun getString(key: String, default: String?) = map[key] as? String ?: default
    override fun getBoolean(key: String, default: Boolean) = map[key] as? Boolean ?: default
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, default: Set<String>?) = map[key] as? Set<String> ?: default
    override fun edit(): Prefs.Editor = object : Prefs.Editor {
        val next = map.toMutableMap()
        override fun putInt(key: String, value: Int) = apply { next[key] = value }
        override fun putString(key: String, value: String?) = apply { if (value == null) next.remove(key) else next[key] = value }
        override fun putBoolean(key: String, value: Boolean) = apply { next[key] = value }
        override fun putStringSet(key: String, value: Set<String>?) = apply { if (value == null) next.remove(key) else next[key] = value.toSet() }
        override fun clear() = apply { next.clear() }
        override fun commit(): Boolean { map.clear(); map.putAll(next); return true }
    }
}
