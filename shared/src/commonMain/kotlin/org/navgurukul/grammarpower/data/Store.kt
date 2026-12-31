package org.navgurukul.grammarpower.data

import org.navgurukul.grammarpower.Prefs
import org.navgurukul.grammarpower.domain.Card
import org.navgurukul.grammarpower.domain.Exam
import org.navgurukul.grammarpower.domain.Exams
import org.navgurukul.grammarpower.domain.Paper
import org.navgurukul.grammarpower.domain.Progress

/**
 * Saves [Progress] in the app's private preferences. It stays on the phone.
 * On Android [prefs] is the SharedPreferences file "progress": keep every key and encoding below as it is, or
 * learners lose their progress on updating.
 */
class Store(private val prefs: Prefs) {

    fun load(): Progress = Progress(
        best = prefs.getStringSet("best", emptySet()).orEmpty().mapNotNull { e ->
            val i = e.lastIndexOf('=')
            if (i <= 0) null else e.substring(i + 1).toIntOrNull()?.let { e.substring(0, i) to it }
        }.toMap(),
        seen = prefs.getStringSet("seen", emptySet()).orEmpty().toSet(),
        // "topic#n=box:due"
        cards = prefs.getStringSet("cards", emptySet()).orEmpty().mapNotNull { e ->
            val i = e.lastIndexOf('=')
            if (i <= 0) return@mapNotNull null
            val (box, due) = e.substring(i + 1).split(':').let { (it.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null) to (it.getOrNull(1)?.toLongOrNull() ?: 0L) }
            e.substring(0, i) to Card(box, due)
        }.toMap(),
        streak = prefs.getInt("streak", 0),
        lastDay = prefs.getString("lastDay", null),
        bestStreak = prefs.getInt("bestStreak", 0),
        answered = prefs.getInt("answered", 0),
        correct = prefs.getInt("correct", 0),
        sessions = prefs.getInt("sessions", 0),
        days = prefs.getString("days", "").orEmpty().split(',').filter { it.isNotBlank() },
        language = prefs.getString("language", null),
        level = prefs.getInt("level", 0),
        theme = prefs.getString("theme", null),
        tourSeen = prefs.getBoolean("tourSeen", false),
        reminderOn = prefs.getBoolean("reminderOn", true),
        reminderHour = prefs.getInt("reminderHour", 19),
        notifAsked = prefs.getBoolean("notifAsked", false),
        autoSpeak = prefs.getBoolean("autoSpeak", true),
        slowVoice = prefs.getBoolean("slowVoice", false),
        opens = prefs.getInt("opens", 0),
        rated = prefs.getBoolean("rated", false),
        // Until 1.2.11 the app asked with Play's review sheet; each of those asks counts as a "Not now".
        rateNotNow = prefs.getInt("rateNotNow", prefs.getInt("reviewAsks", 0)),
        rateNextAt = prefs.getInt("rateNextAt", 0),
        // "FORMAT=ms"
        paceMs = prefs.getStringSet("paceMs", emptySet()).orEmpty().mapNotNull { e ->
            val i = e.lastIndexOf('=')
            if (i <= 0) null else e.substring(i + 1).toIntOrNull()?.let { e.substring(0, i) to it }
        }.toMap(),
        examBest = prefs.getStringSet("examBest", emptySet()).orEmpty().mapNotNull { e ->
            val i = e.lastIndexOf('=')
            if (i <= 0) null else e.substring(i + 1).toIntOrNull()?.let { e.substring(0, i) to it }
        }.toMap(),
    )

    fun save(p: Progress) {
        prefs.edit()
            .putStringSet("best", p.best.map { "${it.key}=${it.value}" }.toSet())
            .putStringSet("seen", p.seen)
            .putStringSet("cards", p.cards.map { "${it.key}=${it.value.box}:${it.value.due}" }.toSet())
            .putInt("streak", p.streak)
            .putString("lastDay", p.lastDay)
            .putInt("bestStreak", p.bestStreak)
            .putInt("answered", p.answered)
            .putInt("correct", p.correct)
            .putInt("sessions", p.sessions)
            .putString("days", p.days.joinToString(","))
            .putString("language", p.language)
            .putInt("level", p.level)
            .putString("theme", p.theme)
            .putBoolean("tourSeen", p.tourSeen)
            .putBoolean("reminderOn", p.reminderOn)
            .putInt("reminderHour", p.reminderHour)
            .putBoolean("notifAsked", p.notifAsked)
            .putBoolean("autoSpeak", p.autoSpeak)
            .putBoolean("slowVoice", p.slowVoice)
            .putInt("opens", p.opens)
            .putBoolean("rated", p.rated)
            .putInt("rateNotNow", p.rateNotNow)
            .putInt("rateNextAt", p.rateNextAt)
            .putStringSet("paceMs", p.paceMs.map { "${it.key}=${it.value}" }.toSet())
            .putStringSet("examBest", p.examBest.map { "${it.key}=${it.value}" }.toSet())
            .commit() // synchronous: the reminder receiver may read it straight after
    }

    fun reset() = prefs.edit().clear().commit()

    /**
     * The mock exam being taken, so closing the app (or the phone ending it) doesn't lose the attempt. One line:
     * "paper|startedAt|upToLevel|pos|topic#n,topic#n,...|i=choice,i=choice". Null clears it.
     */
    fun saveExam(e: Exam?) {
        val line = e?.takeIf { !it.done }?.let { x ->
            listOf(x.paper.id, x.startedAt, x.upToLevel, x.pos, x.refs.joinToString(",") { it.key },
                x.picks.entries.joinToString(",") { "${it.key}=${it.value}" }).joinToString("|")
        }
        prefs.edit().putString("exam", line).commit()
    }

    /** The saved exam, or null if there is none or it no longer fits the lessons (see [saveExam]). */
    fun loadExam(course: Course): Exam? = runCatching {
        val f = prefs.getString("exam", null)?.split('|')?.takeIf { it.size == 6 } ?: return null
        val paper = Paper.of(f[0]) ?: return null
        val refs = f[4].split(',').map { QRef.parse(it) ?: return null }
        if (refs.isEmpty() || refs.any { course.question(it) == null }) return null
        Exam(paper, refs, f[1].toLong(), f[2].toInt(), Exams.sections(course, paper, refs)).apply {
            f[5].split(',').filter { it.isNotBlank() }.forEach { e ->
                val (i, c) = e.split('=').map { it.toInt() }
                if (i in refs.indices) picks[i] = c
            }
            pos = f[3].toInt().coerceIn(0, refs.lastIndex)
        }
    }.getOrNull()
}
