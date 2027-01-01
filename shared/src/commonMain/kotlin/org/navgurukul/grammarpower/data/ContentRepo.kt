package org.navgurukul.grammarpower.data

import kotlin.time.Clock

/** What happened when the app tried to download the lessons. */
sealed interface SyncResult {
    /** Every tab was downloaded, checked and saved. */
    data class Updated(val topics: Int) : SyncResult
    /** No download address is set in this build: the lessons inside the app are used. */
    data object NotConfigured : SyncResult
    /** The download failed (no internet, or a tab didn't pass the checks): the lessons already on the phone are kept. */
    data class Failed(val reason: String) : SyncResult
}

/**
 * Keeps the course on the phone and refreshes it from the published Google Sheet.
 *
 * Reading never touches the network: each tab comes from the last good download in [dir], or else from the copy
 * that ships inside the app ([bundled]), so the app works offline from the first launch. [sync] downloads every
 * tab, checks that together they still make a usable course, and only then swaps them all in, so a half-finished
 * edit in the sheet or a dropped connection can never leave a learner with broken lessons.
 *
 * The big tabs (the question bank and the explanation tab of the learner's language) are only downloaded when
 * they are missing or a week old, or when the learner taps "Update now"; the small ones every day.
 * Tabs added after app 1.1 (bank, recent, themes, tr_<lang>) are optional: an index without their row just
 * keeps the copy on the phone or in the app.
 *
 * [indexUrl] is the published `index` tab. Each other tab's address comes from its row there: an absolute `url`,
 * else the same published sheet with that row's `gid`, else `<name>.csv` next to the index file (any static host).
 */
class ContentRepo(
    private val dir: ContentDir,
    private val bundled: (String) -> String?,
    private val indexUrl: String,
    private val fetch: (String) -> String = ::httpGet,
    private val clock: () -> Long = { Clock.System.now().toEpochMilliseconds() },
) {

    val configured: Boolean get() = indexUrl.isNotBlank()

    fun read(name: String): String? = tryOrNull { dir.read(name) } ?: bundled(name)

    /**
     * [read], plus for the question bank and its explanation tabs the bundled rows the downloaded copy doesn't have
     * yet: questions added in an app update show before the sheet gets them. Rows are matched by "topic,n,".
     */
    private fun readWithAppRows(name: String): String? {
        val saved = tryOrNull { dir.read(name) } ?: return bundled(name)
        if (name != BANK && !name.startsWith("tr_")) return saved
        val app = bundled(name) ?: return saved
        return withMissingRows(saved, app)
    }

    /**
     * The course from the files on the phone, with explanations in [lang]; falls back to the bundled copy if the
     * saved one can't be read. Recent-events questions older than [recentSince] (yyyy-MM-dd) are left out.
     *
     * A phone with too little memory for everything gets every lesson with fewer questions ([Course.partial]). If there
     * is no room for that either, this throws: running out of memory must never look like lessons that don't exist.
     */
    fun course(lang: Language = Language.ENGLISH, recentSince: String? = null): Course =
        try { course(lang, recentSince, few = false) } catch (e: Error) {
            if (!e.outOfMemory) throw e
            course(lang, recentSince, few = true)
        }

    private fun course(lang: Language, recentSince: String?, few: Boolean): Course {
        val saved = build(::readWithAppRows, lang, recentSince, few).let {
            Course(withRuleLinks(it.topics), it.levels, it.placement, it.themes, it.verbs, it.words, it.examples, few)
        }
        if (saved.topics.size < MIN_TOPICS) return build(bundled, lang, recentSince, few)
        // Lessons that ship in the app but aren't in the downloaded sheet yet (added in an app update before the
        // sheet) still show. Hiding one in the sheet (show = no) keeps its row, so it stays hidden.
        val inSheet = read(TOPICS)?.let { Csv.each(it) }.orEmpty().map { it["id"].orEmpty() }.toSet()
        val inApp = bundled(TOPICS)?.let { Csv.each(it) }.orEmpty().map { it["id"].orEmpty() }.toSet()
        val verbs = saved.verbs.ifEmpty { ContentParser.verbs(bundled(VERBS)) }
        val words = saved.words.ifEmpty { ContentParser.words(bundled(WORDS)) }
        val examples = saved.examples.ifEmpty { ContentParser.examples(bundled(EXAMPLES)) }
        val missing = inApp - inSheet
        if (missing.isEmpty()) return Course(saved.topics, saved.levels, saved.placement, saved.themes, verbs, words, examples, few)
        // Parse only the missing lessons' rows of the app's copy: the big tabs are thousands of rows.
        val only = { name: String -> bundled(name)?.let { keepTopics(it, missing) } }
        val app = build(only, lang, recentSince, few)
        val added = app.topics.filter { it.id in missing }
        return Course(
            topics = (saved.topics + added).sortedWith(compareBy({ it.level }, { it.order })),
            levels = (saved.levels + app.levels.filter { a -> saved.levels.none { it.n == a.n } }).sortedBy { it.n },
            placement = app.placement.filterKeys { n -> added.any { it.level == n } } + saved.placement,
            themes = saved.themes, verbs = verbs, words = words, examples = examples, partial = few,
        )
    }

    /**
     * A downloaded lessons tab without the `rule` column (a sheet older than app 1.2.7) gets each example's rule from the
     * app's own lessons, matched by lesson and the example's exact text, so the examples still follow their rules.
     */
    private fun withRuleLinks(topics: List<Topic>): List<Topic> {
        if (topics.any { t -> t.lesson.any { it.type == "example" && it.rule > 0 } }) return topics
        val app = bundled(LESSONS)?.let { Csv.each(it) }.orEmpty()
            .filter { it["type"].orEmpty().lowercase() == "example" }
            .mapNotNull { r -> r["rule"]?.trim()?.toIntOrNull()?.let { (r["topic"].orEmpty() to r["en"].orEmpty().trim()) to it } }
            .toMap()
        if (app.isEmpty()) return topics
        return topics.map { t ->
            t.copy(lesson = t.lesson.map { b -> if (b.type == "example") b.copy(rule = app[t.id to b.en.trim()] ?: 0) else b })
        }
    }

    private fun build(src: (String) -> String?, lang: Language, recentSince: String?, few: Boolean): Course = tryOrNull {
        ContentParser.course(
            Tabs(
                src(INDEX), src(TOPICS).orEmpty(), src(LESSONS).orEmpty(), src(QUESTIONS).orEmpty(), src(PLACEMENT),
                recent = src(RECENT), themes = src(THEMES), trLanguage = lang, verbs = src(VERBS), words = src(WORDS),
            ),
            recentSince = recentSince, few = few, big = BigTabs({ src(BANK) }, { src(tr(lang)) }, { src(EXAMPLES) }),
        )
    } ?: Course(emptyList())

    /**
     * The header and the rows of [text] that belong to [ids] (rows start with their lesson id, as the build writes
     * them). Tabs not keyed by lesson (index, themes, verbs...) come back whole.
     */
    private fun keepTopics(text: String, ids: Set<String>): String {
        val nl = text.indexOf('\n')
        if (nl < 0) return text
        val head = text.substring(0, nl).trim().lowercase()
        val first = head.removePrefix("\uFEFF").split(',').firstOrNull()
        if (first != "topic" && first != "id") return text
        val prefixes = ids.map { "$it," }
        return buildString {
            append(text, 0, nl + 1)
            text.substring(nl + 1).lineSequence().filter { line -> prefixes.any { line.startsWith(it) } }.forEach { append(it).append('\n') }
        }
    }

    /** When the lessons were last downloaded (0 = never). */
    fun lastSync(): Long = dir.read(STAMP)?.trim()?.toLongOrNull() ?: 0L

    /**
     * Downloads the tabs: every small tab, and the big ones ([BANK], the explanations in [lang]) when they are
     * missing, a week old or [all] is set. Blocking: call it off the main thread.
     *
     * A big tab goes to a file as soon as it arrives and is not kept in memory: all of them together (about 16 MB of
     * text, more once parsed) closed the app on phones with little memory. Nothing replaces the learner's lessons
     * until every tab is here. If a big tab turns out to be unusable, [course] falls back to the app's own copy.
     */
    fun sync(lang: Language = Language.ENGLISH, all: Boolean = false): SyncResult {
        if (!configured) return SyncResult.NotConfigured
        return try {
            val index = fetch(indexUrl)
            val rows = Csv.records(index)
            if (rows.none { it["key"].orEmpty().isNotBlank() }) return SyncResult.Failed("The index tab is empty or has no 'key' column.")
            fun row(name: String) = rows.firstOrNull { it["key"].equals(name.removeSuffix(".csv"), ignoreCase = true) }
            val got = mutableMapOf(INDEX to index)
            val onDisk = mutableListOf<String>()
            fun get(name: String): Boolean {
                val text = fetch(urlFor(row(name), name))
                if (text.trimStart().startsWith("<")) return false
                got[name] = text
                return true
            }
            for (name in listOf(TOPICS, LESSONS, QUESTIONS, PLACEMENT)) {
                if (!get(name)) return SyncResult.Failed("$name came back as a web page, not CSV.")
            }
            val now = clock()
            val big = listOfNotNull(BANK, EXAMPLES, if (lang == Language.ENGLISH) null else tr(lang))
            for (name in listOf(RECENT, THEMES, VERBS, WORDS) + big) {
                if (row(name) == null) continue // an older sheet without this tab: keep what the phone has
                if (name in big && !all && dir.exists(name) && now - stamp(name) < BIG_STALE_MS) continue
                if (!get(name)) return SyncResult.Failed("$name came back as a web page, not CSV.")
                if (name in big) { dir.write("$name.tmp", got.getValue(name)); got.remove(name); onDisk += name }
            }
            val problems = mutableListOf<String>()
            // The check needs only the small tabs: the lessons and their first questions.
            val course = ContentParser.course(
                Tabs(got[INDEX], got.getValue(TOPICS), got.getValue(LESSONS), got.getValue(QUESTIONS), got[PLACEMENT],
                    recent = got[RECENT], themes = got[THEMES]),
                problems,
            )
            if (course.topics.size < MIN_TOPICS) return SyncResult.Failed("Only ${course.topics.size} usable lessons (${problems.take(3).joinToString("; ")}).")
            got.forEach { (name, text) -> dir.write("$name.tmp", text) }
            (got.keys + onDisk).forEach { name -> dir.replace("$name.tmp", name) }
            onDisk.forEach { dir.write("$it.at", now.toString()) }
            dir.write(STAMP, now.toString())
            SyncResult.Updated(course.topics.size)
        } catch (e: Throwable) { // Throwable: running out of memory is an Error, and must not close the app
            SyncResult.Failed(e.message ?: e::class.simpleName ?: "error")
        }
    }

    private fun stamp(name: String): Long = dir.read("$name.at")?.trim()?.toLongOrNull() ?: 0L

    internal fun urlFor(row: Map<String, String>?, name: String): String = when {
        row != null && row["url"].orEmpty().isNotBlank() -> row.getValue("url")
        row != null && row["gid"].orEmpty().isNotBlank() && GID.containsMatchIn(indexUrl) -> indexUrl.replace(GID, "gid=${row.getValue("gid")}")
        else -> sibling(indexUrl, name)
    }

    companion object {
        /**
         * [saved] with the rows of [app] whose "topic,n," isn't in it, when both have the same header line (a sheet
         * whose columns were moved is left alone). Both must have one row per line, as the build writes them.
         */
        internal fun withMissingRows(saved: String, app: String): String {
            fun header(t: String) = t.substringBefore('\n').trim().removePrefix("\uFEFF")
            if (header(saved) != header(app)) return saved
            fun key(line: String): String? = line.split(',', limit = 3).takeIf { it.size == 3 }?.let { "${it[0]},${it[1]}" }
            val have = saved.lineSequence().drop(1).mapNotNull(::key).toHashSet()
            val extra = app.lineSequence().drop(1).filter { it.isNotBlank() && key(it)?.let { k -> k !in have } == true }.toList()
            if (extra.isEmpty()) return saved
            return buildString {
                append(saved)
                if (!saved.endsWith('\n')) append('\n')
                extra.forEach { append(it).append('\n') }
            }
        }

        const val INDEX = "index.csv"
        const val TOPICS = "topics.csv"
        const val LESSONS = "lessons.csv"
        const val QUESTIONS = "questions.csv"
        const val PLACEMENT = "placement.csv"
        const val BANK = "bank.csv"
        const val RECENT = "recent.csv"
        const val THEMES = "themes.csv"
        /** The Look up tab's verb forms and word notes (app 1.2.2+). */
        const val VERBS = "verbs.csv"
        const val WORDS = "words.csv"
        /** Lesson examples set in each interest theme (app 1.2.6+). */
        const val EXAMPLES = "examples.csv"
        /** One language's explanations of every question: tr_hi.csv, tr_mr.csv... */
        fun tr(lang: Language) = "tr_${lang.code}.csv"
        /** The big tabs are downloaded again only after this long, unless the learner asks. */
        const val BIG_STALE_MS = 7 * 24 * 60 * 60 * 1000L
        private const val STAMP = "synced.txt"
        /** A download with fewer usable lessons than this is treated as a mistake and not used. */
        const val MIN_TOPICS = 10
        /** Refresh quietly on opening the app when the last download is older than this. */
        const val STALE_MS = 24 * 60 * 60 * 1000L
        private val GID = Regex("gid=[0-9]+")

        /** [name] in the same folder as the address [base], as a browser resolves a relative link. */
        internal fun sibling(base: String, name: String): String {
            val path = base.substringBefore('#').substringBefore('?')
            val origin = Regex("^[a-zA-Z][a-zA-Z0-9+.-]*://[^/]*").find(path)?.value ?: ""
            val rest = path.removePrefix(origin)
            return origin + rest.substringBeforeLast('/', "") + "/" + name
        }
    }
}

/** [block]'s result, or null if it fails. Errors, such as running out of memory, are passed on: they don't mean "not there". */
internal inline fun <T> tryOrNull(block: () -> T): T? = try { block() } catch (e: Throwable) { if (e is Error) throw e else null }

/** By name, as shared code doesn't know the JVM's class. */
internal val Error.outOfMemory: Boolean get() = this::class.simpleName == "OutOfMemoryError"

/** The folder the downloaded tabs are kept in. */
interface ContentDir {
    /** The file's text, or null if there is no such file. */
    fun read(name: String): String?
    fun write(name: String, text: String)
    fun exists(name: String): Boolean
    /** Moves [from] onto [to], replacing it. */
    fun replace(from: String, to: String)
}

/** Downloads [url] as text, following redirects. Blocking: call it off the main thread. */
expect fun httpGet(url: String): String
