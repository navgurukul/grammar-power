package org.navgurukul.grammarpower

/** [Prefs] in the browser's localStorage, all keys in one item named [key] ([PrefsCodec]), written whole on each commit. */
class WebPrefs(private val key: String) : Prefs {
    private val values: MutableMap<String, Any> = PrefsCodec.decode(Web.load(key))

    override fun getInt(key: String, default: Int) = values[key] as? Int ?: default
    override fun getString(key: String, default: String?) = values[key] as? String ?: default
    override fun getBoolean(key: String, default: Boolean) = values[key] as? Boolean ?: default
    @Suppress("UNCHECKED_CAST")
    override fun getStringSet(key: String, default: Set<String>?) = values[key] as? Set<String> ?: default

    override fun edit(): Prefs.Editor = object : Prefs.Editor {
        private val changes = mutableListOf<(MutableMap<String, Any>) -> Unit>()
        private fun put(k: String, v: Any?): Prefs.Editor = apply { changes += { m -> if (v == null) m.remove(k) else m[k] = v } }
        override fun putInt(key: String, value: Int) = put(key, value)
        override fun putString(key: String, value: String?) = put(key, value)
        override fun putBoolean(key: String, value: Boolean) = put(key, value)
        override fun putStringSet(key: String, value: Set<String>?) = put(key, value?.toSet())
        override fun clear() = apply { changes += { it.clear() } }
        override fun commit(): Boolean {
            changes.forEach { it(values) }
            // False when the browser refused to save (storage full, or blocked as in some private windows):
            // the progress then lasts only until the page closes. Web.save has already warned in the console.
            return Web.save(this@WebPrefs.key, PrefsCodec.encode(values))
        }
    }
}
