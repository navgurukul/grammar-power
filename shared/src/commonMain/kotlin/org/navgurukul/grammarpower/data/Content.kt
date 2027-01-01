package org.navgurukul.grammarpower.data

/**
 * The course lives in a Google Sheet, published as CSV ("Publish to the web", one tab per file):
 *
 *  index.csv      key, name, description, gid, url     rows 1..4 describe the levels; rows topics / lessons /
 *                                                      questions / placement say which tab holds that list
 *  topics.csv     id, level, order, title, summary, show, title_<lang>...
 *  lessons.csv    topic, n, type, en, <lang>...         type = rule | pattern | example | tip
 *  questions.csv  topic, n, question, option_a..option_d, answer (A-D), why, why_<lang>...
 *                 optional: theme, difficulty (1-3), wrong_a..wrong_d (why that option doesn't fit), wrong_a_<lang>...
 *  placement.csv  level, topic, n                       the level test: questions picked from each level
 *  bank.csv       more questions, same columns as questions.csv (app 1.2+; older versions don't read it)
 *  recent.csv     recent-events questions, same columns plus date (yyyy-MM-dd); refreshed every 15 days
 *  tr_<lang>.csv  topic, n, why, wrong_a..wrong_d: one language's explanations for questions and bank
 *  themes.csv     id, emoji, color, title, blurb, title_<lang>, blurb_<lang>, show: the interest themes
 *
 * Columns are found by name, so their order doesn't matter and a new language is just a new column.
 * Rows that break the rules are skipped (and reported to the build checks), never shown to learners.
 */
object Csv {
    /** RFC 4180: commas, "quoted, fields", doubled "" quotes and line breaks inside quotes. */
    fun parse(text: String): List<List<String>> = rows(text).toList()

    /** [parse], one row at a time: the big tabs are thousands of rows, and a phone with little memory can't hold them twice. */
    private fun rows(text: String): Sequence<List<String>> = sequence {
        var row = mutableListOf<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = 0
        val s = text.removePrefix("﻿")
        while (i < s.length) {
            val c = s[i]
            if (quoted) {
                if (c == '"') {
                    if (i + 1 < s.length && s[i + 1] == '"') { cell.append('"'); i++ } else quoted = false
                } else cell.append(c)
            } else when (c) {
                '"' -> quoted = true
                ',' -> { row += cell.toString(); cell.clear() }
                '\r' -> {}
                '\n' -> { row += cell.toString(); cell.clear(); if (row.any { it.isNotBlank() }) yield(row); row = mutableListOf() }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) { row += cell.toString(); if (row.any { it.isNotBlank() }) yield(row) }
    }

    /** Rows as maps from lower-case column name to trimmed value. */
    fun records(text: String): List<Map<String, String>> = each(text).toList()

    /** [records], read one at a time as they are used, so that only what is made of them stays in memory. */
    fun each(text: String): Sequence<Map<String, String>> = sequence {
        var head: List<String>? = null
        for (r in rows(text)) {
            val h = head
            if (h == null) head = r.map { it.trim().lowercase() }
            else yield(h.indices.associate { h[it] to (r.getOrNull(it) ?: "").trim() })
        }
    }
}

/**
 * Languages a learner can read the explanations in. [ENGLISH], the default, shows the English explanation only.
 * [HINGLISH] is Hindi written in English letters; [HINDI] is the same in Devanagari. [code] is the sheet column
 * suffix: lessons have a column named [code], questions `why_<code>`, topics `title_<code>`.
 */
enum class Language(val code: String, val nativeName: String, val englishName: String, val sample: String) {
    ENGLISH("en", "English", "Explanations in simple English", "Use 'goes' with he, she and it."),
    HINGLISH("hinglish", "Hinglish", "Hindi in English letters", "he, she, it ke saath 'goes' lagta hai."),
    HINDI("hi", "हिंदी", "Hindi", "he, she, it के साथ 'goes' लगता है।"),
    MARATHI("mr", "मराठी", "Marathi", "he, she, it सोबत 'goes' वापरतात."),
    GUJARATI("gu", "ગુજરાતી", "Gujarati", "he, she, it સાથે 'goes' વપરાય છે.");

    /** The code other apps (Ella) understand: they know Hindi, but not Hinglish as a separate language. */
    val spokenCode: String get() = if (this == HINGLISH) HINDI.code else code

    companion object {
        fun fromCode(code: String?): Language? = entries.firstOrNull { it.code == code }
        val TRANSLATED = entries.filter { it != ENGLISH }
    }
}

/**
 * One block of a lesson: a rule, a sentence pattern, an example sentence or a tip. An example's [rule] is the `n` of the
 * rule it shows (the lessons tab's `rule` column, app 1.2.7+): the lesson shows it straight after that rule. 0 = after
 * the rules, where examples used to go.
 */
data class Block(val type: String, val en: String, val tr: Map<Language, String> = emptyMap(), val n: Int = 0, val rule: Int = 0) {
    /** The explanation in [lang], or null in English or when that translation is missing. */
    fun inLang(lang: Language): String? = if (lang == Language.ENGLISH) null else tr[lang]?.takeIf { it.isNotBlank() }
}

data class Question(
    /** The question's number in its lesson (the sheet's `n`): progress is saved against it, so it must not change. */
    val n: Int,
    val q: String,
    val options: List<String>,
    val answer: Int,
    val why: String,
    val whyTr: Map<Language, String> = emptyMap(),
    /** Interest theme id (see [Theme]); blank for everyday questions that belong to no theme. */
    val theme: String = "",
    /** 1 easy, 2 medium, 3 hard: a lesson's first round goes from easy to hard. */
    val difficulty: Int = 2,
    /** Per option: why that option doesn't fit, shown when a learner picks it. Blank for the answer. */
    val wrong: List<String> = emptyList(),
    val wrongTr: Map<Language, List<String>> = emptyMap(),
) {
    fun whyIn(lang: Language): String? = if (lang == Language.ENGLISH) null else whyTr[lang]?.takeIf { it.isNotBlank() }

    /** Why option [i] doesn't fit, in English; null for the answer or when the sheet has no line for it. */
    fun wrongFor(i: Int): String? = if (i == answer) null else wrong.getOrNull(i)?.takeIf { it.isNotBlank() }
    fun wrongIn(i: Int, lang: Language): String? =
        if (lang == Language.ENGLISH || i == answer) null else wrongTr[lang]?.getOrNull(i)?.takeIf { it.isNotBlank() }

    /** The option a typed or spoken answer matches, if any, so its explanation can be shown. */
    fun optionMatching(text: String, norm: (String) -> String): Int? = norm(text).let { t -> options.indexOfFirst { norm(it) == t }.takeIf { it >= 0 } }

    val correct: String get() = options[answer]

    /** The instruction shown above the question, worked out from how it is written. */
    val kind: String get() = when {
        q.contains("___") -> "Fill in the blank"
        q.startsWith("Which word is wrong") -> "Find the mistake"
        q.startsWith("Choose the correct sentence") -> "Choose the correct sentence"
        else -> "Choose the answer"
    }

    /** The question text without an instruction the [kind] label already gives. */
    val body: String get() = when {
        q.startsWith("Which word is wrong?") -> q.removePrefix("Which word is wrong?").trim()
        q == "Choose the correct sentence." -> ""
        else -> q
    }

    /** The whole right sentence, when the question has one: the blank filled in, or the correct sentence chosen. */
    val sentence: String? get() = when {
        q.contains("___") -> q.replace("___", correct).replace(Regex("\\s+"), " ").trim()
        q == "Choose the correct sentence." -> correct
        else -> null
    }
}

data class Topic(
    val id: String,
    val level: Int,
    val order: Int,
    val title: String,
    val titles: Map<Language, String>,
    val summary: String,
    val lesson: List<Block>,
    val questions: List<Question>,
) {
    fun titleIn(lang: Language): String? = titles[lang]?.takeIf { it.isNotBlank() }
    val tips: List<Block> get() = lesson.filter { it.type == "tip" }
}

/** One difficulty level, described in the index tab of the sheet. */
data class Level(val n: Int, val name: String, val description: String) {
    val title: String get() = "Level $n · $name"
}

val DEFAULT_LEVELS = listOf(
    Level(1, "Starter", "Nouns, a / an / the, is / am / are, there is, some and any, prepositions."),
    Level(2, "Basic", "Everyday tenses, questions, negatives, instructions, comparing."),
    Level(3, "Everyday", "Have done, used to, modals, agreement, who / which, linking words."),
    Level(4, "Confident", "Passive voice, reported speech, if sentences and more."),
    Level(5, "Fluent", "Should have, I wish, phrasal verbs, choosing the right tense."),
    Level(6, "Polished", "Polite requests, confusing word pairs, formal linking, natural English at work."),
)

/**
 * An interest the learner picks (cricket, cooking...): most practice sentences then come from it. [color] is the
 * accent the app takes on, as 0xRRGGBB.
 */
data class Theme(
    val id: String,
    val emoji: String,
    val color: Long,
    val title: String,
    val blurb: String,
    val titles: Map<Language, String> = emptyMap(),
    val blurbs: Map<Language, String> = emptyMap(),
) {
    fun titleIn(lang: Language): String? = if (lang == Language.ENGLISH) null else titles[lang]?.takeIf { it.isNotBlank() }
    fun blurbIn(lang: Language): String? = if (lang == Language.ENGLISH) null else blurbs[lang]?.takeIf { it.isNotBlank() }
    val label: String get() = "$emoji $title"

    companion object {
        /** Questions about events of the last two months; they are refreshed every 15 days. */
        const val RECENT = "recent"
    }
}

/** Used when the themes tab is missing (sheet not updated yet) or broken. The sheet's themes tab wins. */
val DEFAULT_THEMES = listOf(
    Theme("cricket", "🏏", 0x1E8E3E, "Cricket", "IPL, Test matches, nets and gully cricket"),
    Theme("kitchen", "🍳", 0xE8590C, "Kitchen and cooking", "Recipes, chai, tiffin and home food"),
    Theme("tech", "🤖", 0x1971C2, "AI and technology", "Phones, apps, AI tools and coding"),
    Theme("interview", "💼", 0x5F3DC4, "Interview preparation", "Talk about yourself, HR rounds, job offers"),
    Theme("science", "🔬", 0x0C8599, "Science", "Space, ISRO, the body, plants and experiments"),
    Theme(Theme.RECENT, "📰", 0xC2255C, "Recent events", "News from the last two months, new every 15 days"),
    Theme("college", "🎓", 0x7048E8, "College life", "Classes, hostel, exams, fests and friends"),
    Theme("office", "🏢", 0x495057, "Jobs and office", "Meetings, emails, deadlines and teams"),
    Theme("movies", "🎬", 0xD6336C, "Movies and music", "Films, songs, OTT shows and concerts"),
    Theme("travel", "🚆", 0x1098AD, "Travel", "Trains, tickets, hill stations and packing"),
    Theme("money", "🛒", 0x2B8A3E, "Money and shopping", "UPI, budgets, markets and online orders"),
    Theme("health", "🏃", 0xF08C00, "Health and fitness", "Yoga, running, food and sleep"),
    Theme("village", "🌾", 0x8F6B00, "Farming and village life", "Crops, monsoon, mandi and village fairs"),
)

/** A question by its lesson and number (the sheet's `n`), so progress can be stored as short keys like "articles#3". */
data class QRef(val topicId: String, val n: Int) {
    val key: String get() = "$topicId#$n"

    companion object {
        fun parse(key: String): QRef? {
            val i = key.lastIndexOf('#')
            if (i <= 0) return null
            val n = key.substring(i + 1).toIntOrNull() ?: return null
            return QRef(key.substring(0, i), n)
        }
    }
}

class Course(
    topics: List<Topic>,
    val levels: List<Level> = DEFAULT_LEVELS,
    val placement: Map<Int, List<QRef>> = emptyMap(),
    val themes: List<Theme> = DEFAULT_THEMES,
    /** The verb-forms table of the Look up tab. */
    verbs: List<VerbForm> = emptyList(),
    /** Confused word pairs and common mistakes, for the Look up tab. */
    words: List<WordNote> = emptyList(),
    /** Lesson examples set in each interest theme (app 1.2.6+), by lesson id and theme id. */
    val examples: Map<Pair<String, String>, List<ThemedExample>> = emptyMap(),
    /** The phone had too little memory for everything: every lesson is here, with fewer questions. */
    val partial: Boolean = false,
) {
    // A repeated row in the content sheet (same id, or the same verb and example) gave two list rows the same key,
    // which crashes the lists on scroll (Play vitals, 1.2.7). Keep the first of each.
    val topics: List<Topic> = topics.distinctBy { it.id }
    val verbs: List<VerbForm> = verbs.distinctBy { it.base to it.example }
    val words: List<WordNote> = words.distinctBy { it.id }

    private val byId = this.topics.associateBy { it.id }
    fun theme(id: String?): Theme? = id?.let { i -> themes.firstOrNull { it.id == i } }
    fun topic(id: String): Topic? = byId[id]
    fun question(ref: QRef): Question? = byId[ref.topicId]?.questions?.firstOrNull { it.n == ref.n }
    fun inLevel(n: Int) = topics.filter { it.level == n }

    /**
     * [t]'s lesson blocks for a learner whose interest is [theme]: its examples become that theme's examples and each
     * pattern's example sentence becomes the theme's one, when the examples tab has them. Rules and tips stay as they
     * are. Without a theme, or without themed examples, it is the lesson as written.
     */
    fun lessonFor(t: Topic, theme: String?): List<Block> {
        val mine = theme?.let { examples[t.id to it] }.orEmpty()
        if (mine.isEmpty()) return t.lesson
        val themedExamples = mine.filter { it.kind == "example" }.map { Block("example", it.en, it.tr, rule = it.ref) }
        val patternSentence = mine.filter { it.kind == "pattern" }.associate { it.ref to it.en }
        val out = mutableListOf<Block>()
        var examplesPlaced = themedExamples.size < 2 // too few themed ones: keep the lesson's own
        t.lesson.forEach { b ->
            when {
                b.type == "example" && !examplesPlaced -> { out += themedExamples; examplesPlaced = true }
                b.type == "example" && themedExamples.size >= 2 -> Unit // replaced by the themed ones
                b.type == "pattern" && b.n in patternSentence -> out += withExample(b, patternSentence.getValue(b.n))
                else -> out += b
            }
        }
        return out
    }
    fun level(n: Int): Level = levels.firstOrNull { it.n == n } ?: Level(n, "Level $n", "")
    val levelNumbers: List<Int> get() = topics.map { it.level }.distinct().sorted()
    val questionCount: Int get() = topics.sumOf { it.questions.size }

    /** The level test's questions for level [n]: from the placement list, or a few middle questions of that level's lessons. */
    fun placementFor(n: Int): List<QRef> = placement[n]?.filter { question(it) != null }?.takeIf { it.size >= 3 }
        ?: inLevel(n).take(4).map { t -> QRef(t.id, t.questions[minOf(7, t.questions.lastIndex)].n) }
}

/**
 * A lesson example set in one interest theme ([kind] "example", [ref] = the `n` of the rule it shows, or 0), or a new
 * example sentence for pattern [ref].
 */
data class ThemedExample(
    val topic: String,
    val theme: String,
    val kind: String,
    val ref: Int,
    val en: String,
    val tr: Map<Language, String> = emptyMap(),
)

/**
 * Pattern block [b] ("recipe → example") with [sentence] as its example. Its translations name the old example in
 * English, so it is swapped there too; a translation that doesn't contain it is kept as it is.
 */
internal fun withExample(b: Block, sentence: String): Block {
    var depth = 0
    var arrow = -1
    for ((i, ch) in b.en.withIndex()) {
        when (ch) { '(' -> depth++; ')' -> depth--; '→' -> if (depth <= 0) { arrow = i; break } }
    }
    if (arrow < 0) return b
    val old = b.en.substring(arrow + 1).trim()
    if (old.isEmpty()) return b
    return b.copy(en = b.en.substring(0, arrow).trimEnd() + " → " + sentence, tr = b.tr.mapValues { (_, v) -> v.replace(old, sentence) })
}

/** The sheet's tabs as text; each optional one can be missing (an older sheet, or not downloaded yet). */
data class Tabs(
    val index: String? = null,
    val topics: String,
    val lessons: String,
    val questions: String,
    val placement: String? = null,
    val bank: String? = null,
    val recent: String? = null,
    val themes: String? = null,
    /** One language's explanation tab (tr_<code>), for [trLanguage]. */
    val tr: String? = null,
    val trLanguage: Language? = null,
    val verbs: String? = null,
    val words: String? = null,
    /** Themed lesson examples (app 1.2.6+). */
    val examples: String? = null,
)

/** The big tabs' texts. Each is asked for when its turn comes and let go after it, so only one is in memory at a time. */
class BigTabs(val bank: () -> String?, val tr: () -> String?, val examples: () -> String?)

/** One verb's forms: go, went, gone, going, goes; [meaning] in each language. */
data class VerbForm(
    val base: String,
    val past: String,
    val pp: String,
    val ing: String,
    val s: String,
    val irregular: Boolean,
    val example: String,
    val meaning: Map<Language, String> = emptyMap(),
) {
    fun meaningIn(lang: Language): String? = if (lang == Language.ENGLISH) null else meaning[lang]?.takeIf { it.isNotBlank() }
    val forms: List<String> get() = listOf(base, past, pp, ing, s)
}

/**
 * A look-up note: a pair of words people mix up ([isMistake] false: since / for), or a common mistake with its
 * [wrong] and [right] sentence (discuss about). [topic] is the lesson that teaches it, if any.
 */
data class WordNote(
    val id: String,
    val isMistake: Boolean,
    val title: String,
    val wrong: String,
    val right: String,
    val explain: String,
    val examples: List<String>,
    val topic: String,
    val explainTr: Map<Language, String> = emptyMap(),
) {
    fun explainIn(lang: Language): String? = if (lang == Language.ENGLISH) null else explainTr[lang]?.takeIf { it.isNotBlank() }
}

/** Builds a [Course] from the sheet's tabs. [problems] collects skipped rows, for the build checks. */
object ContentParser {
    private val ID = Regex("^[a-z0-9-]+$")
    private val TYPES = setOf("rule", "pattern", "example", "tip")
    private val LETTERS = listOf("a", "b", "c", "d")

    fun levels(index: String?): List<Level> = index?.let { Csv.records(it) }.orEmpty().mapNotNull { r ->
        val n = r["key"]?.toIntOrNull() ?: return@mapNotNull null
        Level(n, r["name"].orEmpty().ifBlank { "Level $n" }, r["description"].orEmpty())
    }.sortedBy { it.n }.ifEmpty { DEFAULT_LEVELS }

    fun themes(text: String?): List<Theme> {
        val list = text?.let { Csv.each(it) }.orEmpty().mapNotNull { r ->
            val id = r["id"].orEmpty()
            val title = r["title"].orEmpty()
            if (!ID.matches(id) || title.isBlank()) return@mapNotNull null
            if (r["show"].orEmpty().lowercase() in HIDE) return@mapNotNull null
            val color = r["color"].orEmpty().removePrefix("#").toLongOrNull(16)?.takeIf { it in 0..0xFFFFFF }
            val fallback = DEFAULT_THEMES.firstOrNull { it.id == id }
            Theme(id, r["emoji"].orEmpty().ifBlank { fallback?.emoji ?: "⭐" }, color ?: fallback?.color ?: 0x9347DD, title, r["blurb"].orEmpty(),
                translations(r) { "title_${it.code}" }, translations(r) { "blurb_${it.code}" })
        }.toList()
        return list.ifEmpty { DEFAULT_THEMES }
    }

    /** Kept for callers that pass the original five tabs. */
    fun course(index: String?, topics: String, lessons: String, questions: String, placement: String?, problems: MutableList<String>? = null): Course =
        course(Tabs(index, topics, lessons, questions, placement), problems)

    /**
     * [recentSince] (yyyy-MM-dd): recent-events questions dated before it are dropped, so old news doesn't linger
     * on a phone that hasn't downloaded for a while. [few]: only some of each lesson's questions ([inFew]).
     */
    fun course(
        tabs: Tabs, problems: MutableList<String>? = null, recentSince: String? = null,
        big: BigTabs = BigTabs({ tabs.bank }, { tabs.tr }, { tabs.examples }), few: Boolean = false,
    ): Course {
        val blocks = Csv.each(tabs.lessons).mapNotNull { r ->
            val type = r["type"].orEmpty().lowercase()
            val en = r["en"].orEmpty()
            val id = r["topic"].orEmpty()
            if (type !in TYPES || en.isBlank() || id.isBlank()) { problems?.add("lesson $id/${r["n"]}: type or text"); return@mapNotNull null }
            val n = r["n"]?.toIntOrNull() ?: 0
            val rule = if (type == "example") r["rule"]?.trim()?.toIntOrNull() ?: 0 else 0
            Triple(id, n, Block(type, en, translations(r) { it.code }, n, rule))
        }.groupBy({ it.first }) { it.second to it.third }.mapValues { (_, v) -> v.sortedBy { it.first }.map { it.second } }

        // One language's explanations, by "topic#n".
        class Explained(val why: String, val wrong: List<String>)
        val tr: Map<String, Explained> = if (tabs.trLanguage != null && tabs.trLanguage != Language.ENGLISH) {
            big.tr()?.let { Csv.each(it) }.orEmpty().filter { r -> !few || inFew(r["n"]?.trim()?.toIntOrNull() ?: 0) }.associate { r ->
                "${r["topic"].orEmpty()}#${r["n"].orEmpty().trim()}" to Explained(r["why"].orEmpty(), LETTERS.map { r["wrong_$it"].orEmpty() })
            }
        } else emptyMap()

        fun parse(text: String?, tab: String): List<Triple<String, Int, Question>> = text?.let { Csv.each(it) }.orEmpty().mapNotNull { r ->
            val id = r["topic"].orEmpty()
            val options = LETTERS.map { r["option_$it"].orEmpty() }
            val count = options.indexOfLast { it.isNotBlank() } + 1
            val letter = r["answer"].orEmpty().trim().uppercase()
            val answer = if (letter.length == 1 && letter[0] in 'A'..'D') letter[0] - 'A' else -1
            val q = r["question"].orEmpty()
            val n = r["n"]?.trim()?.toIntOrNull()
            when {
                q.isBlank() || id.isBlank() -> { problems?.add("$tab $id/${r["n"]}: empty"); null }
                count < 2 || options.take(count).any { it.isBlank() } || answer !in 0 until count -> { problems?.add("$tab $id/${r["n"]}: options or answer"); null }
                q.split("___").size > 2 -> { problems?.add("$tab $id/${r["n"]}: more than one blank"); null }
                n == null -> { problems?.add("$tab $id: no number"); null }
                few && !inFew(n) -> null
                recentSince != null && tab == "recent" && r["date"].orEmpty().let { it.isNotBlank() && it < recentSince } -> null
                else -> {
                    val t = tr["$id#$n"]
                    val whyTr = translations(r) { "why_${it.code}" }.toMutableMap()
                    t?.why?.takeIf { it.isNotBlank() }?.let { whyTr[tabs.trLanguage!!] = it }
                    val wrongTr = Language.TRANSLATED.associateWith { lang ->
                        LETTERS.take(count).mapIndexed { i, l -> (if (lang == tabs.trLanguage) t?.wrong?.get(i) else null)?.takeIf { it.isNotBlank() } ?: r["wrong_${l}_${lang.code}"].orEmpty() }
                    }.filterValues { list -> list.any { it.isNotBlank() } }
                    val theme = r["theme"].orEmpty().lowercase().ifBlank { if (tab == "recent") Theme.RECENT else "" }
                    Triple(id, n, Question(
                        n, q, options.take(count), answer, r["why"].orEmpty(), whyTr,
                        theme = theme, difficulty = r["difficulty"]?.trim()?.toIntOrNull()?.coerceIn(1, 3) ?: 2,
                        wrong = LETTERS.take(count).map { r["wrong_$it"].orEmpty() }, wrongTr = wrongTr,
                    ))
                }
            }
        }.toList()

        // The questions tab wins over the bank, the bank over recent events, if a number is used twice.
        val qs = (parse(tabs.questions, "question") + parse(big.bank(), "bank") + parse(tabs.recent, "recent"))
            .groupBy({ it.first }) { it.second to it.third }
            .mapValues { (_, v) -> v.distinctBy { it.first }.sortedBy { it.first }.map { it.second } }

        val list = Csv.records(tabs.topics).mapNotNull { r ->
            val id = r["id"].orEmpty()
            if (!ID.matches(id)) { problems?.add("topic '$id': id"); return@mapNotNull null }
            if (r["show"].orEmpty().lowercase() in HIDE) return@mapNotNull null
            val lesson = blocks[id].orEmpty()
            val questionList = qs[id].orEmpty()
            if (lesson.isEmpty() || questionList.size < 3) { problems?.add("topic $id: needs a lesson and 3+ questions"); return@mapNotNull null }
            Topic(
                id = id, level = r["level"]?.toIntOrNull()?.coerceIn(1, 9) ?: 1, order = r["order"]?.toIntOrNull() ?: 999,
                title = r["title"].orEmpty().ifBlank { id }, titles = translations(r) { "title_${it.code}" },
                summary = r["summary"].orEmpty(), lesson = lesson, questions = questionList,
            )
        }.sortedWith(compareBy({ it.level }, { it.order }))

        val place = tabs.placement?.let { Csv.records(it) }.orEmpty().mapNotNull { r ->
            val n = r["level"]?.toIntOrNull() ?: return@mapNotNull null
            val idx = r["n"]?.toIntOrNull() ?: return@mapNotNull null
            n to QRef(r["topic"].orEmpty(), idx)
        }.groupBy({ it.first }) { it.second }

        return Course(list, levels(tabs.index), place, themes(tabs.themes), verbs(tabs.verbs), words(tabs.words), examples(big.examples()), partial = few)
    }

    /**
     * Question [n] of a lesson is one of the few a phone with little memory gets: the first 15, which the level test uses,
     * every fifth after them, and recent events. The bank has 8 questions in a row for an interest, easy to hard, so
     * every fifth is some of every interest and difficulty.
     */
    private fun inFew(n: Int) = n <= 15 || n > 1000 || n % 5 == 0

    /** verbs.csv: base, past, pp, ing, s, group (irregular / regular), example, meaning_<lang>. Bad rows are skipped. */
    fun verbs(text: String?): List<VerbForm> = text?.let { Csv.each(it) }.orEmpty().mapNotNull { r ->
        val base = r["base"].orEmpty(); val past = r["past"].orEmpty(); val pp = r["pp"].orEmpty()
        if (base.isBlank() || past.isBlank() || pp.isBlank()) return@mapNotNull null
        VerbForm(base, past, pp, r["ing"].orEmpty(), r["s"].orEmpty(), r["group"].orEmpty().lowercase() != "regular",
            r["example"].orEmpty(), translations(r) { "meaning_${it.code}" })
    }.sortedBy { it.base.lowercase() }.toList()

    /**
     * examples.csv: topic, theme, kind (example / pattern), ref (the pattern's n), en, then one column per language
     * code for an example's meaning. Bad rows are skipped.
     */
    fun examples(text: String?): Map<Pair<String, String>, List<ThemedExample>> =
        text?.let { Csv.each(it) }.orEmpty().mapNotNull { r ->
            val topic = r["topic"].orEmpty().trim(); val theme = r["theme"].orEmpty().trim().lowercase()
            val kind = r["kind"].orEmpty().trim().lowercase(); val en = r["en"].orEmpty().trim()
            val ref = r["ref"]?.trim()?.toIntOrNull() ?: 0
            if (topic.isBlank() || theme.isBlank() || en.isBlank()) return@mapNotNull null
            if (kind != "example" && !(kind == "pattern" && ref > 0)) return@mapNotNull null
            ThemedExample(topic, theme, kind, ref, en, translations(r) { it.code })
        }.groupBy { it.topic to it.theme }

    /** words.csv: id, kind (pair / mistake), title, wrong, right, explain, examples (split by |), topic, explain_<lang>. */
    fun words(text: String?): List<WordNote> = text?.let { Csv.each(it) }.orEmpty().mapNotNull { r ->
        val id = r["id"].orEmpty(); val title = r["title"].orEmpty(); val explain = r["explain"].orEmpty()
        val mistake = r["kind"].orEmpty().lowercase() == "mistake"
        if (!ID.matches(id) || title.isBlank() || explain.isBlank()) return@mapNotNull null
        if (mistake && (r["wrong"].isNullOrBlank() || r["right"].isNullOrBlank())) return@mapNotNull null
        if (r["show"].orEmpty().lowercase() in HIDE) return@mapNotNull null
        WordNote(id, mistake, title, r["wrong"].orEmpty(), r["right"].orEmpty(), explain,
            r["examples"].orEmpty().split('|').map { it.trim() }.filter { it.isNotBlank() }, r["topic"].orEmpty(),
            translations(r) { "explain_${it.code}" })
    }.toList()

    private val HIDE = setOf("no", "n", "false", "0", "hide")

    private fun translations(r: Map<String, String>, column: (Language) -> String): Map<Language, String> =
        Language.TRANSLATED.mapNotNull { lang -> r[column(lang)]?.takeIf { it.isNotBlank() }?.let { lang to it } }.toMap()
}
