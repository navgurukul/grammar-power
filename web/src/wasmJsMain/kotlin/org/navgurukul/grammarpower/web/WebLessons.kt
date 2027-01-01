package org.navgurukul.grammarpower.web

import kotlinx.coroutines.MainScope
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The lessons on the web, a little at a time. The Android app reads every tab from the phone; here each one is a download,
 * so the build (`webContent` in build.gradle.kts) cuts the big tabs into files:
 *
 * - `bank.csv`, `tr_hi.csv`: the rows to start with. Every lesson has at least 15 questions, with their explanations.
 * - `bank/<lesson>.csv`, `tr/hi/<lesson>.csv`: the rest of one lesson's rows, without a header line. Fetched when the learner
 *   opens that lesson; at the start for lessons in their saved progress, whose questions they review.
 * - `examples/<theme>.csv`: the lesson examples for one interest theme.
 *
 * [tabs] is what the app reads: the files so far, put together as the tabs it knows. What the page needs first is decided
 * once, in app.html (appFirst), which has already started those downloads.
 */
internal class WebLessons {
    val tabs = mutableMapOf<String, String>()
    var version = ""
        private set
    private var names = emptyList<String>()
    private val files = mutableMapOf<String, String>()
    private val open = mutableSetOf<String>()
    private val one = Mutex()
    private var mixed = false

    /** Everything the first screen needs, all at the same time. */
    suspend fun first() = coroutineScope {
        val v = async { fetchText("content/version.txt").trim() }
        names = fetchText("content/files.txt").lines().filter { it.isNotBlank() }
        names.filter { isFirst("content/$it") }.map { n -> async { files[n] = fetchText("content/$n") } }.awaitAll()
        files.keys.forEach { f -> if (f.startsWith("bank/")) open += lesson(f) }
        version = v.await()
        build()
    }

    /** Fetches what this language, theme, lesson and screen need and isn't here yet, then calls [changed]. */
    fun want(lang: String, theme: String?, lesson: String?, practice: Boolean, changed: () -> Unit) {
        MainScope().launch {
            one.withLock {
                val lessons = open.toMutableSet()
                lesson?.let { lessons += it }
                // Practice and mock exams mix all lessons: once a visit, a few more lessons' questions keep them fresh.
                val more = practice && !mixed
                if (more) lessons += names.filter { it.startsWith("bank/") }.map(::lesson).filter { it !in lessons }.shuffled().take(MIX)
                val need = names.filter { n ->
                    n !in files && when {
                        n.startsWith("bank/") -> lesson(n) in lessons
                        n.startsWith("tr/") -> n.startsWith("tr/$lang/") && lesson(n) in lessons
                        n.startsWith("tr_") -> n == "tr_$lang.csv"
                        n.startsWith("examples/") -> theme != null && lesson(n) == theme
                        else -> false
                    }
                }
                if (need.isEmpty()) return@withLock
                val got = coroutineScope { need.map { n -> async { n to fetchAgain("content/$n") } }.awaitAll() }
                got.forEach { (n, text) -> if (text != null) files[n] = text }
                if (got.all { it.second == null }) return@withLock // no internet: asked for again on the next screen
                got.forEach { (n, text) -> if (text != null && n.startsWith("bank/")) open += lesson(n) }
                if (more) mixed = true
                build()
                changed()
            }
        }
    }

    private fun build() {
        for ((name, text) in files) when {
            '/' !in name -> tabs[name] = text + files.filterKeys { it.startsWith(folder(name)) }.values.joinToString("")
        }
        val examples = files.filterKeys { it.startsWith("examples/") }.values.toList()
        if (examples.isNotEmpty()) tabs["examples.csv"] = examples.first() + examples.drop(1).joinToString("") { it.substringAfter('\n') }
    }

    /** Where the rest of a tab's rows are: "bank.csv" → "bank/", "tr_hi.csv" → "tr/hi/". */
    private fun folder(tab: String) = tab.removeSuffix(".csv").replace("tr_", "tr/") + "/"
    private fun lesson(file: String) = file.substringAfterLast('/').removeSuffix(".csv")

    /** A dropped connection is tried again a few times. */
    private suspend fun fetchAgain(url: String): String? {
        for (attempt in 0..2) {
            if (attempt > 0) delay(attempt * 3_000L)
            runCatching { fetchText(url) }.getOrNull()?.let { return it }
        }
        return null
    }

    private companion object {
        const val MIX = 12
    }
}

private fun isFirst(url: String): Boolean = js("window.appFirst(url)")
