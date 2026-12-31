package org.navgurukul.grammarpower.domain

import org.navgurukul.grammarpower.data.Block
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Topic

/**
 * A lesson as a deck of small cards the learner swipes through, so each screen holds one idea.
 * Long rules and tips are cut at sentence ends into bites of about [BITE_WORDS] words. A bite shorter than
 * [MIN_BITE_WORDS] joins the one before it, so a rule's own example ("Water boils at 100 degrees.") never sits alone on
 * a card labelled as the rule. The translation is cut the same way when it has the same number of sentences, so each
 * bite flips to its own translation; otherwise the block stays on one card.
 */
sealed class LessonCard {
    data class Intro(val title: String, val titleTr: String?, val summary: String, val cards: Int) : LessonCard()
    /** [part] of [of] when one rule was cut into bites (1-based); 1 of 1 for a whole rule. */
    data class Rule(val en: String, val tr: String?, val part: Int, val of: Int) : LessonCard()
    data class Pattern(val formula: String, val example: String?, val tr: String?) : LessonCard()
    data class Example(val en: String, val tr: String?) : LessonCard()
    data class Tip(val en: String, val tr: String?, val part: Int, val of: Int) : LessonCard()
    data object Done : LessonCard()
}

object LessonCards {
    const val BITE_WORDS = 26
    const val MIN_BITE_WORDS = 10

    private val enEnd = Regex("""(?<=[.!?])\s+(?=[A-Z"“'(])""")
    private val trEnd = Regex("""(?<=[.!?।])\s+(?=[A-Z"“'(\p{L}])""")

    internal fun sentences(text: String, english: Boolean): List<String> =
        text.trim().split(if (english) enEnd else trEnd).map { it.trim() }.filter { it.isNotEmpty() }

    private fun words(s: String) = s.split(Regex("\\s+")).count { it.isNotBlank() }

    /**
     * Sentence indexes grouped into bites of at most [BITE_WORDS] words (a longer sentence is a bite of its own). A bite
     * under [MIN_BITE_WORDS] words, usually an example or a short add-on, joins the bite before it (the first one joins
     * the next), so it never stands alone; that bite may then run a little over [BITE_WORDS].
     */
    internal fun groups(sentences: List<String>): List<IntRange> {
        val out = mutableListOf<IntRange>()
        var start = 0
        var count = 0
        sentences.forEachIndexed { i, s ->
            val w = words(s)
            if (i > start && count + w > BITE_WORDS) { out += start until i; start = i; count = 0 }
            count += w
        }
        if (sentences.isNotEmpty()) out += start until sentences.size
        fun size(r: IntRange) = r.sumOf { words(sentences[it]) }
        var i = 0
        while (out.size > 1 && i < out.size) {
            if (size(out[i]) >= MIN_BITE_WORDS) { i++; continue }
            if (i == 0) { out[1] = out[0].first..out[1].last; out.removeAt(0) }
            else { out[i - 1] = out[i - 1].first..out[i].last; out.removeAt(i) }
        }
        return out
    }

    /** [en] and its translation [tr] cut into matching bites. */
    internal fun bites(en: String, tr: String?): List<Pair<String, String?>> {
        val es = sentences(en, true)
        val g = groups(es)
        if (g.size <= 1) return listOf(en.trim() to tr)
        val ts = tr?.let { sentences(it, false) }
        val trParts = if (ts != null && ts.size == es.size) g.map { r -> r.joinToString(" ") { ts[it] } } else null
        // Translations that don't line up sentence by sentence keep the rule whole, so meaning is never split wrongly.
        if (tr != null && trParts == null) return listOf(en.trim() to tr)
        return g.mapIndexed { i, r -> r.joinToString(" ") { es[it] } to trParts?.get(i) }
    }

    /**
     * The deck for lesson [t]. An example linked to a rule ([Block.rule]) comes straight after that rule's cards, so the
     * learner sees each rule in use at once; other examples (and any whose rule isn't in the lesson) stay where they are
     * in the lesson. Tips come last.
     */
    fun build(t: Topic, lang: Language, splitPattern: (String) -> List<String>): List<LessonCard> {
        val body = mutableListOf<LessonCard>()
        val tips = mutableListOf<Block>()
        val rules = t.lesson.filter { it.type == "rule" && it.n > 0 }.map { it.n }.toSet()
        val linked = t.lesson.filter { it.type == "example" && it.rule in rules }.groupBy { it.rule }
        t.lesson.forEach { b ->
            when (b.type) {
                // A table of forms ("I → me → my | he → him → his") is one row per line, never "formula → example".
                "pattern" -> if (b.en.contains('|')) body += LessonCard.Pattern(b.en.split('|').joinToString("\n") { it.trim() }, null, b.inLang(lang))
                else splitPattern(b.en).let { body += LessonCard.Pattern(it[0], it.getOrNull(1)?.ifBlank { null }, b.inLang(lang)) }
                "example" -> if (b.rule !in rules) body += LessonCard.Example(b.en, b.inLang(lang))
                "tip" -> tips += b
                else -> {
                    bites(b.en, b.inLang(lang)).let { bs -> bs.forEachIndexed { i, (e, tr) -> body += LessonCard.Rule(e, tr, i + 1, bs.size) } }
                    if (b.type == "rule") linked[b.n].orEmpty().forEach { body += LessonCard.Example(it.en, it.inLang(lang)) }
                }
            }
        }
        tips.forEach { b -> bites(b.en, b.inLang(lang)).let { bs -> bs.forEachIndexed { i, (e, tr) -> body += LessonCard.Tip(e, tr, i + 1, bs.size) } } }
        return listOf(LessonCard.Intro(t.title, t.titleIn(lang)?.takeIf { it != t.title }, t.summary, body.size)) + body + LessonCard.Done
    }
}
