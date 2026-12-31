package org.navgurukul.grammarpower.domain

import org.navgurukul.grammarpower.data.Block
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.data.VerbForm
import org.navgurukul.grammarpower.data.WordNote

/** A lesson found by a search: [block] is the rule, tip or example that matched (null: the title matched). */
data class RuleHit(val topic: Topic, val block: Block?)

/**
 * Search for the Look up tab: rules in every lesson, the verb-forms table, confused word pairs and common
 * mistakes. A query matches when every word of it appears (in any order), so "since for" finds the since / for note.
 */
object LookUp {
    // Compiled once: norm runs for every block of every lesson on each keystroke, and compiling the patterns there
    // froze the Look up tab on slower phones (an ANR in Play vitals, 1.2.3).
    private val NOT_WORD = Regex("[^\\p{L}\\p{M}\\p{N}' -]")
    private val SPACES = Regex("\\s+")

    fun norm(s: String): String = s.lowercase().replace('’', '\'').replace(NOT_WORD, " ").replace(SPACES, " ").trim()

    /** Everything the Look up tab shows for one search. */
    data class Found(
        val rules: List<RuleHit> = emptyList(),
        val verbs: List<VerbForm> = emptyList(),
        val pairs: List<WordNote> = emptyList(),
        val mistakes: List<WordNote> = emptyList(),
    )

    fun find(course: Course, query: String, lang: Language = Language.ENGLISH) = Found(
        rules(course, query, lang), verbs(course, query, lang),
        words(course, query, mistakes = false, lang), words(course, query, mistakes = true, lang),
    )

    private fun words(query: String): List<String> = norm(query).split(' ').filter { it.isNotBlank() }

    private fun matches(text: String, ws: List<String>): Boolean {
        val t = " " + norm(text).replace('-', ' ') + " "
        // Short words must start a word ("for" shouldn't find "before"); longer ones may sit inside one.
        return ws.all { w -> t.contains(" " + w.trim('-')) || (w.length >= 4 && t.contains(w)) }
    }

    /** At most one hit per lesson: its title first, else the first rule, tip, pattern or example that matches. */
    fun rules(course: Course, query: String, lang: Language = Language.ENGLISH): List<RuleHit> {
        val ws = words(query)
        if (ws.isEmpty()) return emptyList()
        val byTitle = mutableListOf<RuleHit>()
        val byText = mutableListOf<RuleHit>()
        for (t in course.topics) {
            val title = listOfNotNull(t.title, t.summary, t.titleIn(lang)).joinToString(" ")
            if (matches(title, ws)) { byTitle += RuleHit(t, null); continue }
            val order = t.lesson.sortedBy { if (it.type == "example") 1 else 0 }
            order.firstOrNull { b -> matches(b.en, ws) || (b.inLang(lang)?.let { matches(it, ws) } ?: false) }?.let { byText += RuleHit(t, it) }
        }
        return byTitle + byText
    }

    /** Verbs with a form that starts with the query ("wen" finds went), or whose meaning has it. */
    fun verbs(course: Course, query: String, lang: Language = Language.ENGLISH): List<VerbForm> {
        val q = norm(query)
        if (q.isEmpty()) return course.verbs
        val forms = { v: VerbForm -> v.forms.flatMap { f -> f.split('/').map { norm(it) } } }
        val exact = course.verbs.filter { v -> forms(v).any { it == q } }
        val start = course.verbs.filter { v -> v !in exact && forms(v).any { it.startsWith(q) } }
        val meaning = course.verbs.filter { v -> v !in exact && v !in start && (v.meaningIn(lang)?.let { norm(it).contains(q) } ?: false) }
        return exact + start + meaning
    }

    /** Word notes of one kind ([mistakes] true: common mistakes; false: confused pairs; null: both). */
    fun words(course: Course, query: String, mistakes: Boolean?, lang: Language = Language.ENGLISH): List<WordNote> {
        val list = course.words.filter { mistakes == null || it.isMistake == mistakes }
        val ws = words(query)
        if (ws.isEmpty()) return list
        val titled = list.filter { matches(it.title, ws) }
        val rest = list.filter { n ->
            n !in titled && matches(listOf(n.wrong, n.right, n.explain, n.examples.joinToString(" "), n.explainIn(lang).orEmpty()).joinToString(" "), ws)
        }
        return titled + rest
    }
}
