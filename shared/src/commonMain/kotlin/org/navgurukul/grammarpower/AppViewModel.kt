package org.navgurukul.grammarpower

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.data.Course
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.data.Question
import org.navgurukul.grammarpower.data.Store
import org.navgurukul.grammarpower.data.SyncResult
import org.navgurukul.grammarpower.data.Theme
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.data.outOfMemory
import org.navgurukul.grammarpower.domain.AppLinks
import org.navgurukul.grammarpower.domain.CrossApps
import org.navgurukul.grammarpower.domain.DAY_MS
import org.navgurukul.grammarpower.domain.Days
import org.navgurukul.grammarpower.domain.Exam
import org.navgurukul.grammarpower.domain.ExamScore
import org.navgurukul.grammarpower.domain.Exams
import org.navgurukul.grammarpower.domain.Paper
import org.navgurukul.grammarpower.domain.Format
import org.navgurukul.grammarpower.domain.Growth
import org.navgurukul.grammarpower.domain.Milestone
import org.navgurukul.grammarpower.domain.Mode
import org.navgurukul.grammarpower.domain.Pace
import org.navgurukul.grammarpower.domain.Placement
import org.navgurukul.grammarpower.domain.Practice
import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.domain.Round
import org.navgurukul.grammarpower.domain.Update
import org.navgurukul.grammarpower.domain.Updates

enum class Tab(val label: String) { LEARN("Learn"), PRACTICE("Practice"), LOOKUP("Look up"), PROGRESS("Progress"), SETTINGS("Settings") }

sealed interface Screen {
    data class Home(val tab: Tab) : Screen
    /** First run: choose the explanation language. Also opened from Settings ([again]). */
    data class Languages(val again: Boolean = false) : Screen
    data object Tour : Screen
    /** Choose an interest theme. First run after the tour; also opened from Settings and Home ([again]). */
    data class Themes(val again: Boolean = false) : Screen
    /** Take the level test or pick a level. Also opened from Settings ([again]). */
    data class Levels(val again: Boolean = false) : Screen
    data class PlacementTest(val test: Placement) : Screen
    data class Lesson(val topicId: String) : Screen
    data class Quiz(val round: Round) : Screen
    data class Result(val round: Round, val before: Int, val badges: List<Milestone>) : Screen
    data class ExamPaper(val exam: Exam) : Screen
    data class ExamResult(val exam: Exam, val score: ExamScore, val before: Int) : Screen
    data object Feedback : Screen
}

/** Where the lessons came from, for the line in Settings and onboarding. */
data class ContentStatus(val busy: Boolean = false, val message: String = "", val lastSync: Long = 0L)

class AppViewModel(val host: Host) : ViewModel() {
    private val store = Store(host.prefs)
    private val repo = ContentRepo(host.contentDir, bundled = host::bundled, indexUrl = host.contentUrl)
    private val speaker = host.voice
    val canListen: Boolean = host.canListen

    var progress: Progress by mutableStateOf(store.load())
        private set
    /** The lessons. Empty until [ready]: reading them takes too long for the main thread, so the first screen doesn't wait. */
    var course: Course by mutableStateOf(Course(emptyList()))
        private set
    /** The lessons are in [course]. Until then only [Screen.Languages] and [Screen.Tour] show in full. */
    var ready by mutableStateOf(false)
        private set
    /** The lessons are being read, for the first time or again. */
    var reading by mutableStateOf(true)
        private set
    /** Not [ready], and the phone has too little memory to read the lessons: the learner can close other apps and try again. */
    var noRoom by mutableStateOf(false)
        private set
    private val firstLoad = CompletableDeferred<Unit>()
    private val waiting = mutableListOf<() -> Unit>()
    var contentStatus by mutableStateOf(ContentStatus(lastSync = repo.lastSync()))
        private set

    val stack = mutableStateListOf<Screen>()
    val screen: Screen get() = stack.last()

    /** Bumped on every answer so the quiz redraws (the [Round] itself is mutable). */
    var tick by mutableStateOf(0)
        private set
    /** The Look up tab's search and section, kept while the learner opens a lesson from it. */
    var lookupQuery by mutableStateOf("")
    var lookupPart by mutableStateOf("ALL")
    /** A newer version to offer on Home, where the app checks for updates itself (Windows). Never on Android. */
    var update by mutableStateOf<Update?>(null)
        private set
    /** Set after the first finished round, to ask for notification permission (Android 13+). */
    var wantsNotifPermission by mutableStateOf(false)

    val language: Language get() = Language.fromCode(progress.language) ?: Language.ENGLISH
    /** The learner's interest theme, if chosen and still in the sheet. */
    val theme: Theme? get() = course.theme(progress.theme)

    /** Recent-events questions older than this many days are left out. */
    private fun loadCourse(): Course = repo.course(language, Days.key(now() - RECENT_DAYS * DAY_MS))

    private val oneLoad = Mutex()
    private var loadsAsked = 0

    /**
     * Reads the lessons into [course], off the main thread. One at a time, as each copy takes a lot of memory. Only
     * the latest call's lessons are used: an earlier one may be in the language the learner has just changed from.
     *
     * Too little memory never takes away lessons that are open: they stay as they are, and the next start, which has more
     * room as it holds no other copy, reads the new ones.
     */
    private suspend fun load() {
        val mine = ++loadsAsked
        reading = true
        oneLoad.withLock {
            if (mine != loadsAsked) return
            val c = withContext(ioDispatcher) { try { loadCourse() } catch (e: Error) { if (e.outOfMemory) null else throw e } }
            if (mine != loadsAsked) return
            reading = false
            noRoom = c == null && !ready
            if (c != null && !(ready && c.partial && !course.partial)) course = c
        }
        if (noRoom) return
        if (ready) return
        ready = true
        firstLoad.complete(Unit)
        waiting.toList().also { waiting.clear() }.forEach { it() }
    }

    /** Does [job] now, or, while the app is still reading the lessons it needs, right after. In the order asked. */
    private fun whenReady(job: () -> Unit) { if (ready) job() else waiting += job }

    /** Returns when the lessons are in; fails if they could not be read. The web page keeps its own loading picture until then. */
    suspend fun awaitLessons() = firstLoad.await()

    /** Builds the course again from the tabs: when a language's explanations arrive (web), or to try again after [noRoom]. */
    fun reloadCourse() { viewModelScope.launch { load() } }
    val streak: Int get() = Practice.liveStreak(progress, Days.today(now()), Days.yesterday(now()))
    val version: String = host.versionName

    /** The time now, from the device's clock. */
    fun now(): Long = host.now()

    init {
        speaker.slow = progress.slowVoice
        stack.add(
            when {
                progress.language == null -> Screen.Languages()
                !progress.tourSeen -> Screen.Tour
                progress.level == 0 && progress.theme == null -> Screen.Themes()
                progress.level == 0 -> Screen.Levels()
                else -> Screen.Home(Tab.LEARN)
            },
        )
        host.property("language", progress.language)
        host.property("level", progress.level.toString())
        host.property("theme", progress.theme ?: "none")
        host.property("reminder", if (progress.reminderOn) "h${progress.reminderHour}" else "off")
        // After the lessons are read: a download swaps the files they are read from.
        whenReady { if (wantsDownload && now() - repo.lastSync() > ContentRepo.STALE_MS) refreshContent(quiet = true) }
        if (progress.onboarded) host.rearmReminder()
        if (progress.onboarded) update(Growth.opened(progress))
        if (progress.onboarded) whenReady { resumeExam() }
        viewModelScope.launch {
            val found = withContext(ioDispatcher) { runCatching { Updates.available(host.fetchUpdateInfo(), host.versionName) }.getOrNull() }
            if (found != null) update = found
        }
        viewModelScope.launch {
            try { load() } catch (e: Throwable) { firstLoad.completeExceptionally(e); throw e }
        }
    }

    private fun update(p: Progress) { progress = p; store.save(p) }

    // ---- navigation ----
    fun go(s: Screen) { stack.add(s); host.screen(screenName(s)) }

    /** Fixed names: class names are shortened in release builds, so they can't be used for screen views. */
    private fun screenName(s: Screen): String = when (s) {
        is Screen.Home -> "tab_" + s.tab.name.lowercase()
        is Screen.Languages -> "languages"
        Screen.Tour -> "tour"
        is Screen.Themes -> "themes"
        is Screen.Levels -> "levels"
        is Screen.PlacementTest -> "level_check"
        is Screen.Lesson -> "lesson"
        is Screen.Quiz -> "quiz_" + s.round.mode.name.lowercase()
        is Screen.Result -> "session_done"
        is Screen.ExamPaper -> "exam_" + s.exam.paper.id
        is Screen.ExamResult -> "exam_done"
        Screen.Feedback -> "feedback"
    }
    fun tab(t: Tab) { stack.clear(); stack.add(Screen.Home(t)); host.screen("tab_" + t.name.lowercase()) }
    private fun replaceTop(s: Screen) { stack.removeAt(stack.lastIndex); stack.add(s) }

    fun canGoBack(): Boolean = stack.size > 1 || (screen as? Screen.Home)?.tab.let { it != null && it != Tab.LEARN }
    fun back(): Boolean {
        if (stack.size <= 1) {
            val home = stack.firstOrNull() as? Screen.Home
            if (home != null && home.tab != Tab.LEARN) { tab(Tab.LEARN); return true }
            return false
        }
        // Leaving a paper unfinished is the learner's choice: it is not kept.
        if (stack.removeAt(stack.lastIndex) is Screen.ExamPaper) store.saveExam(null)
        return true
    }

    // ---- content ----
    /**
     * The quiet download waits until the learner has finished a round. The same lessons are inside the app, and
     * downloading behind the setup screens closed the app on phones with little memory. "Update now" always works.
     */
    private val wantsDownload: Boolean get() = repo.configured && progress.onboarded && progress.best.isNotEmpty()

    fun refreshContent(quiet: Boolean = false) {
        if (contentStatus.busy) return
        if (!repo.configured) { contentStatus = contentStatus.copy(message = "Using the lessons inside the app."); return }
        contentStatus = contentStatus.copy(busy = true, message = "Downloading the latest lessons…")
        val lang = language
        viewModelScope.launch {
            // "Update now" fetches everything; the quiet daily refresh leaves the big tabs for once a week.
            val r = withContext(ioDispatcher) { repo.sync(lang, all = !quiet) }
            when (r) {
                is SyncResult.Updated -> {
                    // Not enough memory to read the new copy: keep the lessons that are open; the next start reads it.
                    load()
                    contentStatus = ContentStatus(false, "Up to date: ${course.topics.size} lessons, ${course.questionCount} questions.", repo.lastSync())
                    host.event("content_sync", "ok" to true, "topics" to r.topics)
                }
                is SyncResult.Failed -> {
                    contentStatus = contentStatus.copy(busy = false, message = if (quiet) "Using the lessons on this phone." else "Couldn't update (${r.reason.take(60)}). Your lessons still work offline.")
                    host.event("content_sync", "ok" to false)
                }
                SyncResult.NotConfigured -> contentStatus = contentStatus.copy(busy = false, message = "Using the lessons inside the app.")
            }
        }
    }

    // ---- onboarding ----
    fun chooseLanguage(l: Language, again: Boolean) {
        val changed = l != language
        update(progress.copy(language = l.code))
        host.event("language_chosen", "language" to l.code, "again" to again)
        host.property("language", l.code)
        if (changed) {
            // Explanations for every question come from that language's tab: reload, and fetch it if it's not here yet.
            viewModelScope.launch {
                load()
                if (wantsDownload) refreshContent(quiet = true)
            }
        }
        if (again) back() else replaceTop(Screen.Tour)
    }

    fun tourDone() {
        update(progress.copy(tourSeen = true))
        host.event("tutorial_complete")
        replaceTop(if (progress.theme == null) Screen.Themes() else Screen.Levels())
    }

    /** [id] null: the learner skipped choosing; every theme is mixed. */
    fun chooseTheme(id: String?, again: Boolean) {
        val before = progress.theme
        update(progress.copy(theme = id ?: NO_THEME))
        host.event("theme_chosen", "theme" to (id ?: "none"), "again" to again, "before" to (before ?: "none"))
        host.property("theme", id ?: "none")
        if (again) back() else replaceTop(Screen.Levels())
    }

    fun startPlacement() {
        host.event("level_check_start", "first_time" to (progress.level == 0))
        go(Screen.PlacementTest(Placement(course)))
    }

    fun answerPlacement(test: Placement, right: Boolean) {
        test.answer(right)
        tick++
    }

    fun chooseLevel(n: Int, how: String) {
        val first = progress.level == 0
        update(progress.copy(level = n))
        if (how == "test") host.event("level_check_done", "level" to n, "first_time" to first)
        host.event("level_set", "level" to n, "how" to how, "first" to first)
        host.property("level", n.toString())
        if (first) host.rearmReminder()
        tab(Tab.LEARN)
    }

    // ---- learning ----
    fun openLesson(topicId: String) {
        update(progress.copy(seen = progress.seen + topicId))
        host.event("lesson_open", "lesson" to topicId)
        go(Screen.Lesson(topicId))
    }

    /** Questions in [t]'s next round: short ([Practice.FIRST_SIZE]) until the learner has finished a lesson round. */
    fun roundSize(t: Topic): Int = minOf(t.questions.size, Practice.roundSize(progress))

    /**
     * Starts a round of lesson [topicId]. [from] says where the learner pressed Practise, for analytics: "done" (the
     * lesson's last card), "card" (a card part-way through the lesson) or "again" (a result screen).
     */
    fun startTopic(topicId: String, from: String = "done") {
        val t = course.topic(topicId) ?: return
        val size = Practice.roundSize(progress)
        val refs = Practice.topicQuestions(t, progress, firstTime = topicId !in progress.best, now = now(), size = size)
        if (refs.isEmpty()) return
        val round = Round(Mode.TOPIC, topicId, refs, short = size < Practice.LESSON_SIZE && t.questions.size > refs.size)
        host.event("round_start", "kind" to "lesson", "lesson" to topicId, "from" to from, "size" to refs.size, "sessions_before" to progress.sessions, "theme" to (progress.theme ?: "none"))
        if (screen is Screen.Lesson) replaceTop(Screen.Quiz(round)) else go(Screen.Quiz(round))
    }

    /** After a short first round: [Practice.MORE_SIZE] more questions of the same lesson, none from the round just done. */
    fun practiseMore(done: Round) {
        val t = done.tag?.let(course::topic) ?: return
        val refs = Practice.topicQuestions(t, progress, firstTime = true, now = now(), size = Practice.MORE_SIZE, exclude = done.results.keys + done.queue)
        if (refs.isEmpty()) return
        host.event("round_start", "kind" to "lesson", "lesson" to t.id, "from" to "more", "size" to refs.size, "sessions_before" to progress.sessions, "theme" to (progress.theme ?: "none"))
        replaceTop(Screen.Quiz(Round(Mode.TOPIC, t.id, refs)))
    }

    // ---- NavGurukul's other apps, carrying on from what the learner just did ----
    /** The Word Power topic that goes with a lesson, else with the learner's interest; null for none. */
    fun wordPowerTopicFor(topicId: String?): String? =
        topicId?.let(CrossApps.wordTopic::get) ?: progress.theme?.let(CrossApps.themeTopic::get)

    /** Opens Ella into a talk on the lesson [topicId]'s words; [place] names the card, for analytics. */
    fun openEllaFor(topicId: String?, place: String) {
        val t = topicId?.let(course::topic)
        val words = CrossApps.ellaWordsFor(t?.id)
        val how = host.openElla(words, t?.title, language.spokenCode)
        host.event("sister_open", "app" to "ella", "place" to place, "lesson" to (t?.id ?: "none"), "result" to how)
    }

    /** Opens Word Power at [group]'s topic; [place] names the card, for analytics. */
    fun openWordPowerAt(group: String?, place: String) {
        val how = host.openWordPower(group?.let(CrossApps::wordPowerUri))
        host.event("sister_open", "app" to "wordpower", "place" to place, "topic" to (group ?: "none"), "result" to how)
    }

    /** A `grammarpower://lesson/<id>` link from Word Power: opens the lesson, unless the learner is in the middle of something. */
    fun openLink(uri: String?) {
        val id = AppLinks.lesson(uri) ?: return
        whenReady { openLinked(id, AppLinks.source(uri)) }
    }

    private fun openLinked(id: String, source: String) {
        val busy = screen is Screen.Quiz || screen is Screen.ExamPaper || screen is Screen.PlacementTest || !progress.onboarded
        val known = course.topic(id) != null
        host.event("link_open", "source" to source, "lesson" to id, "opened" to (known && !busy))
        if (busy || !known) return
        tab(Tab.LEARN); openLesson(id)
    }

    /** Launcher shortcut "Today's practice": straight into the daily round once onboarding is done. */
    fun openFromShortcut() {
        if (!progress.onboarded) return
        whenReady {
            host.event("shortcut_open", "kind" to "daily")
            tab(Tab.LEARN); startDaily()
        }
    }

    fun startDaily() = startRound(Mode.DAILY, null, Practice.daily(course, progress, now()))
    fun startTest(level: Int?) = startRound(Mode.TEST, level?.toString(), Practice.test(course, level, theme = progress.theme))
    fun startMistakes() = startRound(Mode.MISTAKES, null, Practice.mistakesRound(course, progress))

    private fun startRound(mode: Mode, tag: String?, refs: List<QRef>) {
        if (refs.isEmpty()) return
        host.event("round_start", "kind" to kindOf(mode), "size" to refs.size, "sessions_before" to progress.sessions, "theme" to (progress.theme ?: "none"))
        go(Screen.Quiz(Round(mode, tag, refs)))
    }

    fun question(ref: QRef): Question? = course.question(ref)

    /** How the current question is asked: the format climbs as it is answered right on more days. */
    fun formatFor(round: Round, ref: QRef): Format {
        val q = course.question(ref) ?: return Format.CHOOSE
        // A question answered wrong earlier in this round comes back as multiple choice.
        if (round.missed.contains(ref)) return Format.CHOOSE
        return Practice.format(q, progress.cards[ref.key], round.mode, canListen)
    }

    /** Records an answer to the current question; returns whether it was right. */
    fun record(round: Round, right: Boolean, format: Format = Format.CHOOSE): Boolean {
        val ref = round.current ?: return false
        val now = now()
        val first = round.answer(right)
        var p = progress
        p = if (first) Practice.answered(p, ref, right, now)
        else p.copy(cards = p.cards + (ref.key to org.navgurukul.grammarpower.domain.Card(0, now + org.navgurukul.grammarpower.domain.DAY_MS)))
        if (first) Pace.timed(format, round.shownAt, now, right)?.let { t ->
            round.timed += t
            p = p.copy(paceMs = p.paceMs + (format.name to Pace.average(p.paceMs[format.name], t.ms)))
            host.event(
                "answer_time", "format" to format.name.lowercase(), "ms" to t.ms, "sec" to t.ms / 1000, "right" to right,
                "kind" to kindOf(round.mode), "level" to (course.topic(ref.topicId)?.level ?: 0), "lesson" to ref.topicId,
            )
        }
        update(Practice.practised(p, Days.today(now), Days.yesterday(now)))
        if (first && round.mode == Mode.TOPIC && round.tag != null && round.hint == null) {
            Pace.hint(course, progress, round.tag, round.firstAnswers, round.firstTryRight, round.timed)?.let { h ->
                round.hint = h
                host.event("pace_hint", "hint" to hintName(h), "lesson" to round.tag)
            }
        }
        tick++
        return right
    }

    /** The question is on screen now: start timing the answer. */
    fun shown(round: Round) { round.shownAt = now() }

    /** The learner took the pace hint: the next lesson, or an easier level. */
    fun takeHint(round: Round) {
        val h = round.hint?.takeIf { it != Pace.Dismissed } ?: return
        host.event("pace_hint_taken", "hint" to hintName(h), "lesson" to (round.tag ?: ""))
        when (h) {
            is Pace.Hint.MoveOn -> {
                update(progress.copy(seen = progress.seen + h.topic.id))
                host.event("lesson_open", "lesson" to h.topic.id)
                replaceTop(Screen.Lesson(h.topic.id))
            }
            is Pace.Hint.EasierLevel -> chooseLevel(h.level, "pace_hint")
            Pace.Dismissed -> {}
        }
    }

    /** The learner chose to keep going with this lesson. */
    fun keepGoing(round: Round) {
        val h = round.hint?.takeIf { it != Pace.Dismissed } ?: return
        host.event("pace_hint_dismissed", "hint" to hintName(h), "lesson" to (round.tag ?: ""))
        round.hint = Pace.Dismissed
        tick++
    }

    private fun hintName(h: Pace.Hint) = when (h) { is Pace.Hint.MoveOn -> "move_on"; is Pace.Hint.EasierLevel -> "easier_level"; Pace.Dismissed -> "none" }

    fun next(round: Round) {
        // Continue without answering the hint counts as keeping going.
        if (round.hint is Pace.Hint.MoveOn || round.hint is Pace.Hint.EasierLevel) keepGoing(round)
        round.next()
        if (round.done) finish(round) else tick++
    }

    private fun finish(round: Round) {
        val total = course.topics.size
        val before = round.tag?.let { progress.best[it] } ?: -1
        val badgesBefore = Growth.earned(progress, total)
        val firstLesson = round.mode == Mode.TOPIC && Practice.isFirstLesson(progress, round.tag)
        var p = progress.copy(sessions = progress.sessions + 1)
        if (round.mode == Mode.TOPIC && round.tag != null) p = Practice.finishedTopic(p, round.tag, round.percent)
        val badges = Growth.newBadges(badgesBefore, p, total)
        if (!p.notifAsked && p.reminderOn) { p = p.copy(notifAsked = true); wantsNotifPermission = true }
        update(p)
        host.event("session_complete", "kind" to kindOf(round.mode), "accuracy" to round.percent, "size" to round.total, "streak" to streak)
        badges.forEach { host.event("unlock_achievement", "achievement_id" to it.title) }
        if (firstLesson) host.event(FIRST_LESSON_EVENT, "lesson" to round.tag.orEmpty(), "accuracy" to round.percent)
        replaceTop(Screen.Result(round, before, badges))
    }

    // ---- mock exams ----
    fun startExam(paper: Paper) {
        val refs = Exams.questions(course, paper, progress.level.coerceAtLeast(1))
        if (refs.isEmpty()) return
        host.event("exam_start", "paper" to paper.id, "size" to refs.size, "level" to progress.level)
        val exam = Exam(paper, refs, now(), Exams.upToLevel(course, progress.level.coerceAtLeast(1)), Exams.sections(course, paper, refs))
        store.saveExam(exam)
        go(Screen.ExamPaper(exam))
    }

    /** Picks (or, tapping the same option again, clears) an answer. Nothing is marked until the end. */
    fun pick(exam: Exam, i: Int, choice: Int) {
        if (exam.done) return
        if (exam.picks[i] == choice) exam.picks.remove(i) else exam.picks[i] = choice
        store.saveExam(exam)
        tick++
    }

    fun examGo(exam: Exam, pos: Int) { exam.pos = pos.coerceIn(0, exam.refs.lastIndex); store.saveExam(exam); tick++ }

    /** Marks the paper: answered questions count like any first answer (wrong ones join Tricky questions). */
    /** An exam the app was closed in the middle of: back to it, or, if its time ran out meanwhile, its marks. */
    private fun resumeExam() {
        // With fewer questions than usual ([Course.partial]) the paper may only look unusable: it stays for the next start.
        val exam = store.loadExam(course) ?: run { if (!course.partial) store.saveExam(null); return }
        if (exam.left(now()) > 0L) go(Screen.ExamPaper(exam)) else finishExam(exam, timeUp = true)
    }

    fun finishExam(exam: Exam, timeUp: Boolean = false) {
        if (exam.done) return
        val now = now()
        exam.finishedAt = now
        store.saveExam(null)
        val score = Exams.score(course, exam)
        var p = progress
        Exams.results(course, exam).forEach { (ref, right) -> p = Practice.answered(p, ref, right, now) }
        val before = p.examBest[exam.paper.id] ?: -1
        p = p.copy(sessions = p.sessions + 1, examBest = p.examBest + (exam.paper.id to maxOf(score.percent, before)))
        update(Practice.practised(p, Days.today(now), Days.yesterday(now)))
        host.event("exam_complete", "paper" to exam.paper.id, "accuracy" to score.percent, "answered" to exam.answeredCount,
            "size" to exam.refs.size, "time_up" to timeUp, "minutes" to ((now - exam.startedAt) / 60_000L).toInt())
        if (screen is Screen.ExamPaper) replaceTop(Screen.ExamResult(exam, score, before)) else go(Screen.ExamResult(exam, score, before))
    }

    // ---- audio ----
    fun say(text: String) = speaker.say(text)
    fun autoSay(text: String) { if (progress.autoSpeak) speaker.say(text) }

    // ---- settings ----
    fun setAutoSpeak(on: Boolean) = update(progress.copy(autoSpeak = on))
    fun setSlowVoice(on: Boolean) { update(progress.copy(slowVoice = on)); speaker.slow = on; speaker.say("This is how sentences will sound.") }
    fun setReminder(on: Boolean, hour: Int = progress.reminderHour) {
        update(progress.copy(reminderOn = on, reminderHour = hour))
        host.scheduleReminder(on && progress.onboarded, hour)
        host.event("reminder_set", "on" to on, "hour" to hour)
        host.property("reminder", if (on) "h$hour" else "off")
    }
    /** True while a test reminder is being made: the button waits, so a second tap doesn't send another. */
    var sendingTest by mutableStateOf(false)
        private set
    /**
     * Shows a reminder now, then tells [onDone] whether it could (false: notifications are off). Off the main thread:
     * the reminder names the next lesson, so it may read every lesson first, which froze slow phones.
     */
    fun testReminder(onDone: (Boolean) -> Unit) {
        if (sendingTest) return
        sendingTest = true
        viewModelScope.launch {
            val shown = try { withContext(ioDispatcher) { host.sendTestReminder() } } finally { sendingTest = false }
            onDone(shown)
        }
    }
    fun setAnalytics(on: Boolean) { if (!on) host.event("analytics_off"); host.setAnalyticsEnabled(on) }
    fun rateOnStore() { host.event("rate_on_store"); host.rateOnStore() }

    /** Show the quiet "Rate on Play" card on Home? Only where there is a store to rate in. */
    val askRating: Boolean get() = host.hasStore && Growth.shouldAskRating(progress)
    fun rateFromCard() { update(Growth.rated(progress)); host.event("rate_card", "choice" to "rate"); host.rateOnStore() }
    fun rateNotNow() { update(Growth.notNow(progress)); host.event("rate_card", "choice" to "not_now") }
    fun notifAnswer(granted: Boolean) {
        host.event(if (granted) "reminder_allowed" else "reminder_declined")
        if (granted) host.rearmReminder()
    }
    private fun kindOf(m: Mode) = when (m) { Mode.TOPIC -> "lesson"; Mode.DAILY -> "daily"; Mode.TEST -> "test"; Mode.MISTAKES -> "tricky"; Mode.PLACEMENT -> "level_check" }
    fun analyticsOn(): Boolean = host.analyticsEnabled()
    fun moveLevel(by: Int) {
        val levels = course.levelNumbers
        val i = levels.indexOf(progress.level).coerceAtLeast(0)
        levels.getOrNull(i + by)?.let { chooseLevel(it, if (by > 0) "harder" else "easier"); tab(Tab.SETTINGS) }
    }

    fun startOver() {
        store.reset()
        progress = Progress(language = progress.language, tourSeen = true, theme = progress.theme)
        store.save(progress)
        host.event("start_over")
        stack.clear(); stack.add(Screen.Levels())
    }

    override fun onCleared() { speaker.close() }

    companion object {
        /** Stored when the learner skips choosing a theme, so they aren't asked again; matches no question. */
        const val NO_THEME = Practice.MIXED
        const val RECENT_DAYS = 75
        /** Sent once per learner, when their first lesson round ends (docs/web.md): Ads imports it as a conversion. */
        const val FIRST_LESSON_EVENT = "first_lesson_complete"
    }
}
