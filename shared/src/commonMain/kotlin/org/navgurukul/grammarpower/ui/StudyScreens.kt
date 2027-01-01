package org.navgurukul.grammarpower.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.LocalHost
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Question
import org.navgurukul.grammarpower.domain.Format
import org.navgurukul.grammarpower.domain.Growth
import org.navgurukul.grammarpower.domain.Milestone
import org.navgurukul.grammarpower.domain.Mode
import org.navgurukul.grammarpower.domain.Pace
import org.navgurukul.grammarpower.domain.Practice
import org.navgurukul.grammarpower.domain.Report
import org.navgurukul.grammarpower.domain.Round

/** A microphone, filled, as Word Power draws it. */
private val Mic = EllaIconData(listOf(
    "M12 3a3 3 0 013 3v5a3 3 0 01-6 0V6a3 3 0 013-3z",
    "M6 11a6 6 0 0012 0h2a8 8 0 01-7 7.94V21h-2v-2.06A8 8 0 014 11z",
))

@Composable
fun LessonScreen(vm: AppViewModel, topicId: String) {
    val t = vm.course.topic(topicId) ?: return
    val lang = vm.language
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        TopBar(t.title, t.titleIn(lang) ?: vm.course.level(t.level).title, onBack = { vm.back() }) {
            Spacer(Modifier.width(8.dp))
            Chip(lang.nativeName, Modifier.press { vm.go(org.navgurukul.grammarpower.Screen.Languages(again = true)) })
        }
        LessonDeck(vm, t.copy(lesson = vm.course.lessonFor(t, vm.progress.theme)), Modifier.weight(1f))
    }
}

/** "formula → example" into its two halves; an arrow inside brackets is part of the formula. */
internal fun splitPattern(text: String): List<String> {
    var depth = 0
    text.forEachIndexed { i, ch ->
        when (ch) {
            '(' -> depth++
            ')' -> depth--
            '→' -> if (depth <= 0) return listOf(text.substring(0, i).trim(), text.substring(i + 1).trim())
        }
    }
    return listOf(text.trim())
}

/** The answer a learner gave, for the feedback panel. */
private data class Answered(val right: Boolean, val choice: Int? = null)

@Composable
fun QuizScreen(vm: AppViewModel, round: Round) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.tick
    val ref = round.current ?: return
    val q = vm.question(ref) ?: run { LaunchedEffect(ref) { vm.next(round) }; return }
    val topic = vm.course.topic(ref.topicId)
    var format by remember(round, round.pos) { mutableStateOf(vm.formatFor(round, ref)) }
    var answered by remember(round, round.pos) { mutableStateOf<Answered?>(null) }
    val title = when (round.mode) {
        Mode.TOPIC -> topic?.title ?: "Practice"
        Mode.DAILY -> "Today's practice"
        Mode.TEST -> round.tag?.toIntOrNull()?.let { "${vm.course.level(it).name} test" } ?: "Full grammar test"
        Mode.MISTAKES -> "Tricky questions"
        Mode.PLACEMENT -> "Level test"
    }
    LaunchedEffect(round, round.pos) { vm.shown(round) }
    fun submit(right: Boolean, choice: Int? = null) {
        if (answered != null) return
        answered = Answered(right, choice)
        vm.record(round, right, format)
        if (right) q.sentence?.let(vm::autoSay)
    }
    Column(Modifier.fillMaxSize().background(Ella.bg).imePadding()) {
        TopBar(title, if (round.mode == Mode.TOPIC) null else topic?.title, onBack = null) {
            Spacer(Modifier.width(8.dp))
            RoundButton(EllaIcons.close, "Stop") { vm.back() }
        }
        val progress = round.progress // read here, so each answer redraws the bar
        Bar(progress, Modifier.paned().padding(horizontal = gutter).padding(top = 4.dp), height = 10.dp)
        val scroll = rememberScrollState()
        val hint = round.hint
        val showHint = answered != null && (hint is Pace.Hint.MoveOn || hint is Pace.Hint.EasierLevel)
        LaunchedEffect(showHint) { if (showHint) { kotlinx.coroutines.delay(350); scroll.animateScrollTo(scroll.maxValue) } }
        androidx.compose.runtime.CompositionLocalProvider(LocalThemeLabel provides { qq -> vm.course.theme(qq.theme.ifBlank { null })?.title }) {
        Column(Modifier.weight(1f).verticalScroll(scroll).paned().padding(horizontal = gutter, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // The question on one white card, as Word Power sets it.
            val card = RoundedCornerShape(Dims.bigCardRadius)
            Column(
                Modifier.fillMaxWidth().clip(card).background(Ella.white).border(1.5.dp, Ella.hairline, card).padding(if (wide) 32.dp else 18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                when (format) {
                    Format.CHOOSE -> ChooseQuestion(q, answered) { i -> submit(i == q.answer, i) }
                    Format.BUILD -> BuildQuestion(q, answered, ref.key) { words -> submit(Practice.norm(words) == Practice.norm(q.sentence.orEmpty())) }
                    Format.TYPE -> TypeQuestion(q, answered) { typed -> submit(Practice.typedRight(typed, q), q.optionMatching(typed, Practice::norm)) }
                    Format.SAY -> SayQuestion(q, answered, onSkip = { format = Format.CHOOSE }) { guesses -> submit(Practice.saidRight(guesses, q.sentence.orEmpty(), q.correct)) }
                }
            }
            AnimatedVisibility(answered != null) {
                answered?.let { Feedback(q, it.right, it.choice, vm.language, retry = round.mode != Mode.TEST && round.mode != Mode.PLACEMENT, onSay = vm::say) }
            }
            if (showHint && hint != null) {
                PaceCard(hint, levelName = { vm.course.level(it).name }, onTake = { vm.takeHint(round) }, onKeep = { vm.next(round) })
            }
        }
        }
        Column(Modifier.navigationBarsPadding().paned().padding(horizontal = gutter, vertical = 14.dp)) {
            // With Ella's pace hint showing, its own two buttons replace Continue.
            if (answered != null && !showHint) OnKey { key -> (key == "Enter").also { if (it) vm.next(round) } }
            if (answered != null && !showHint) PrimaryButton("Continue", Modifier.testTag("continue")) { vm.next(round) }
        }
    }
}

/** Ella's suggestion after six answers in a lesson: move on when quick and right, or step down when it's hard. */
@Composable
private fun PaceCard(hint: Pace.Hint, levelName: (Int) -> String, onTake: () -> Unit, onKeep: () -> Unit) {
    val (line, take, keep) = when (hint) {
        is Pace.Hint.MoveOn -> Triple(
            "You're quick and sure! Faster than most learners. Ready for the next lesson, ${hint.topic.title}?",
            "Go to next lesson", "Keep practising",
        )
        is Pace.Hint.EasierLevel -> Triple(
            "This one is tricky right now. ${levelName(hint.level)} builds the basics it needs. Want to try that first?",
            "Try ${levelName(hint.level)}", "Keep going",
        )
        else -> return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Dims.cardRadius)).background(Ella.lilac).padding(16.dp).testTag("pace_hint"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        EllaSays(line, mood = if (hint is Pace.Hint.MoveOn) EllaMood.HAPPY else EllaMood.CURIOUS, size = 60.dp)
        PrimaryButton(take, Modifier.testTag("pace_take"), onClick = onTake)
        SecondaryButton(keep, Modifier.testTag("pace_keep"), onClick = onKeep)
    }
}

/** The theme a question's sentence comes from, shown as a small label; set while a quiz is on screen. */
private val LocalThemeLabel = androidx.compose.runtime.staticCompositionLocalOf<(Question) -> String?> { { null } }

@Composable
internal fun QuestionHead(q: Question, kind: String = q.kind) {
    val label = LocalThemeLabel.current(q)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Label(kind, Modifier.weight(1f), color = Ella.purpleDark)
        if (label != null) Chip(label)
    }
    if (q.body.isNotBlank()) Txt(q.body.replace("___", "______"), display(22.sp, FontWeight.Bold, lineHeight = 30.sp))
    Spacer(Modifier.height(4.dp))
}

/** An option's look: still to choose, the right one, the learner's wrong pick, or one of the others after answering. */
private enum class OptState { IDLE, RIGHT, WRONG, OTHER }

@Composable
fun ChooseQuestion(q: Question, answered: Any?, choose: (Int) -> Unit) {
    val picked = (answered as? Answered)?.choice
    val done = answered != null
    QuestionHead(q)
    Choices(q.options.indices.toList(), enabled = !done, choose) { i, _, m ->
        val opt = q.options[i]
        val state = when {
            !done -> OptState.IDLE
            i == q.answer -> OptState.RIGHT
            i == picked -> OptState.WRONG
            else -> OptState.OTHER
        }
        OptionRow(i, opt, state, enabled = !done, m, Modifier.testTag("option_$i")) { choose(i) }
    }
}

/** One answer to choose: a lettered white row; after the answer, green with a tick or pink with a cross. */
@Composable
private fun OptionRow(i: Int, text: String, state: OptState, enabled: Boolean, cell: Modifier, modifier: Modifier, onClick: () -> Unit) {
    val (bg, edge) = when (state) {
        OptState.RIGHT -> Ella.doneWash to Ella.doneText
        OptState.WRONG -> Ella.missWash to Ella.missText
        else -> Ella.white to Ella.edge
    }
    val marked = state == OptState.RIGHT || state == OptState.WRONG
    val shape = RoundedCornerShape(18.dp)
    Row(
        cell.fillMaxWidth().press(enabled, onClick = onClick).clip(shape).background(bg)
            .border(if (marked) 2.dp else 1.5.dp, edge, shape).padding(horizontal = 14.dp, vertical = 13.dp).then(modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape)
                .background(when (state) { OptState.RIGHT -> Ella.doneText; OptState.WRONG -> Ella.missText; else -> Color.Transparent })
                .then(if (marked) Modifier else Modifier.border(1.5.dp, Ella.edge, CircleShape)),
            contentAlignment = Alignment.Center,
        ) {
            when (state) {
                OptState.RIGHT -> EllaIcon(EllaIcons.tick, 15.dp, Ella.white)
                OptState.WRONG -> EllaIcon(EllaIcons.close, 13.dp, Ella.white)
                else -> Txt("${'A' + i}", sans(13.sp, FontWeight.Bold), color = Ella.muted)
            }
        }
        Spacer(Modifier.width(12.dp))
        Txt(text, sans(17.sp, lineHeight = 24.sp), color = if (state == OptState.OTHER) Ella.muted else Ella.ink)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BuildQuestion(q: Question, answered: Answered?, key: String, check: (String) -> Unit) {
    val sentence = q.sentence ?: return
    val tiles = remember(key) { Practice.tiles(sentence) }
    val used = remember(key) { mutableStateListOf<Int>() }
    QuestionHead(q, "Build the correct sentence")
    // The built sentence: lilac while building, then green or pink.
    val shape = RoundedCornerShape(20.dp)
    FlowRow(
        Modifier.fillMaxWidth().defaultMinSize(minHeight = 64.dp).clip(shape)
            .background(when { answered == null -> Ella.lilac; answered.right -> Ella.doneWash; else -> Ella.missWash })
            .then(if (answered == null) Modifier else Modifier.border(2.dp, if (answered.right) Ella.doneText else Ella.missText, shape))
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        used.toList().forEach { i -> Tile(tiles[i], filled = true, enabled = answered == null) { used.remove(i) } }
    }
    FlowRow(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        tiles.forEachIndexed { i, w -> if (i !in used) Tile(w, filled = false, enabled = answered == null) { used.add(i) } }
    }
    if (answered == null) PrimaryButton("Check", Modifier.testTag("check"), enabled = used.size == tiles.size) {
        check(used.joinToString(" ") { tiles[it] })
    }
}

/** A word tile: white with an edge in the pool, purple once placed in the sentence. */
@Composable
private fun Tile(word: String, filled: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Box(
        Modifier.press(enabled, onClick = onClick).clip(shape).background(if (filled) Ella.purple else Ella.white)
            .then(if (filled) Modifier else Modifier.border(1.5.dp, Ella.edge, shape)).padding(horizontal = 14.dp, vertical = 10.dp),
    ) { Txt(word, sans(17.sp, FontWeight.Bold), color = if (filled) Ella.white else Ella.ink) }
}

@Composable
private fun TypeQuestion(q: Question, answered: Answered?, check: (String) -> Unit) {
    var text by remember(q) { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    QuestionHead(q, "Type the missing words")
    // Ella's answer line: the words sit on an underline that turns purple while the keyboard is up.
    val style = display(24.sp, FontWeight.Bold)
    BasicTextField(
        value = text, onValueChange = { text = it }, enabled = answered == null, singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (text.isNotBlank()) check(text) }),
        modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.testTag("typed"),
        textStyle = style.merge(TextStyle(textAlign = TextAlign.Center)),
        cursorBrush = SolidColor(Ella.purple),
        decorationBox = { inner ->
            Column(Modifier.fillMaxWidth()) {
                Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
                    if (text.isEmpty()) Txt("Type here", sans(18.sp, FontWeight.SemiBold), color = Ella.inkA(0.4f), align = TextAlign.Center)
                    inner()
                }
                Box(Modifier.fillMaxWidth().height(if (focused) 3.dp else 2.dp).clip(CircleShape).background(if (focused) Ella.purple else Ella.inkA(0.16f)))
            }
        },
    )
    if (answered == null) PrimaryButton("Check", Modifier.padding(top = 6.dp), enabled = text.isNotBlank()) { check(text) }
}

@Composable
private fun SayQuestion(q: Question, answered: Answered?, onSkip: () -> Unit, check: (List<String>) -> Unit) {
    val listen = LocalHost.current.rememberListener(onHeard = check, onFail = onSkip)
    QuestionHead(q, "Say the full correct sentence")
    if (answered == null) {
        PrimaryButton("Tap and speak", icon = Mic) { listen("Say the full sentence") }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { TextLink("Can't speak now? Choose instead", onClick = onSkip) }
    }
}

/**
 * After an answer. A wrong choice is explained first, in the learner's own terms (what that option means or which
 * rule it breaks), then the right sentence, then the rule for this sentence: the teaching pattern in
 * store/content-style.md.
 */
@Composable
private fun Feedback(q: Question, right: Boolean, choice: Int?, lang: Language, retry: Boolean, onSay: (String) -> Unit) {
    val feel = LocalHost.current.rememberFeel()
    LaunchedEffect(q, right) { feel(right) }
    val tone = if (right) Ella.doneText else Ella.missText
    Panel(color = if (right) Ella.doneWash else Ella.missWash, modifier = Modifier.testTag("feedback")) {
        Row(verticalAlignment = Alignment.Bottom) {
            Ella(Modifier.size(60.dp, 34.dp), if (right) EllaMood.PROUD else EllaMood.CURIOUS, hop = q)
            Spacer(Modifier.width(10.dp))
            Txt(EllaLines.pick(if (right) EllaLines.right else EllaLines.wrong, q.n + q.q.length), display(22.sp, lineHeight = 24.sp),
                Modifier.padding(bottom = 2.dp), color = tone)
        }
        val whyWrong = if (right || choice == null) null else q.wrongFor(choice)
        if (whyWrong != null && choice != null) {
            Txt("You chose “${q.options[choice]}”", sans(14.sp, FontWeight.Bold), Modifier.padding(top = 10.dp), color = Ella.missText)
            Txt(emphasise(whyWrong, Ella.purple), sans(16.sp, lineHeight = 23.sp), Modifier.padding(top = 2.dp).testTag("why_wrong"))
            q.wrongIn(choice, lang)?.let { Txt(emphasise(it, Ella.purple), sans(16.sp, lineHeight = 23.sp), Modifier.padding(top = 2.dp), color = Ella.muted) }
        }
        val full = q.sentence
        if (!right) Label(if (full != null) "The right sentence" else "The right answer", Modifier.padding(top = 12.dp), color = Ella.doneText)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = if (right) 6.dp else 4.dp).let { m -> if (full != null) m.press { onSay(full) } else m }) {
            Txt(full ?: q.correct, sans(17.sp, FontWeight.Bold, lineHeight = 23.sp), Modifier.weight(1f))
            if (full != null) { Spacer(Modifier.width(10.dp)); SayButton({ onSay(full) }, size = 38.dp, light = true, desc = "Listen") }
        }
        if (q.why.isNotBlank()) {
            if (!right) Label("Why", Modifier.padding(top = 12.dp), color = Ella.purpleDark)
            Txt(emphasise(q.why, Ella.purple), sans(16.sp, lineHeight = 23.sp), Modifier.padding(top = if (right) 8.dp else 4.dp))
            q.whyIn(lang)?.let { Txt(emphasise(it, Ella.purple), sans(16.sp, lineHeight = 23.sp), Modifier.padding(top = 4.dp), color = Ella.muted) }
        }
        if (!right && retry) Note("This one comes back at the end.", Modifier.padding(top = 10.dp), size = 14f)
    }
}

@Composable
fun ResultScreen(vm: AppViewModel, round: Round, before: Int, badges: List<Milestone>) {
    val host = LocalHost.current
    val share = rememberShare()
    val pct = round.percent
    val stars = Practice.stars(pct)
    val topic = round.tag?.let { vm.course.topic(it) }
    val name = when (round.mode) {
        Mode.TOPIC -> topic?.title ?: "Practice"
        Mode.DAILY -> "Today's practice"
        Mode.TEST -> round.tag?.toIntOrNull()?.let { "${vm.course.level(it).name} test" } ?: "Full grammar test"
        Mode.MISTAKES -> "Tricky questions"
        Mode.PLACEMENT -> "Level test"
    }
    val headline = when {
        pct >= 95 -> "Perfect!"
        pct >= 80 -> "Great work!"
        pct >= Practice.PASS -> "Well done!"
        else -> "Good try!"
    }
    // Ask for notification permission after the first finished round, when the learner has seen why reminders help.
    val ask = host.rememberNotificationAsk { granted -> vm.notifAnswer(granted); vm.setReminder(vm.progress.reminderOn) }
    LaunchedEffect(Unit) {
        if (vm.wantsNotifPermission) {
            vm.wantsNotifPermission = false
            ask()
        }
    }
    val mood = when { pct >= 80 -> EllaMood.CHEER; pct >= Practice.PASS -> EllaMood.PROUD; else -> EllaMood.CURIOUS }
    var pokes by remember { mutableIntStateOf(0) }
    Box(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        TopBar(name, null, onBack = { vm.back() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            EllaSays(if (pokes == 0) EllaLines.result(pct) else EllaLines.pick(EllaLines.poke, pokes), Modifier.fillMaxWidth(), mood, size = 120.dp, hop = pokes) { pokes++ }
            Txt(headline, display(34.sp, lineHeight = 36.sp), align = TextAlign.Center)
            Note("${round.firstTryRight} of ${round.total} right first time", align = TextAlign.Center, size = 17f)
            Stars(stars, size = 44)
            if (round.mode == Mode.TOPIC && pct > before && before >= 0) Chip("New best: $pct%", bg = Ella.orangeWash, fg = Ella.orangeText)
            // Ella's line above already says to read the lesson again; the button below does it.
            if (round.mode == Mode.TOPIC && pct < Practice.PASS) Note("Score ${Practice.PASS}% or more to pass this lesson.", align = TextAlign.Center)
            badges.forEach { m ->
                Panel(color = Ella.sunWash, onClick = { share(Growth.badge(m, vm.progress.lessonsDone)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Ella.sun), contentAlignment = Alignment.Center) {
                            EllaIcon(EllaIcons.star, 22.dp, Ella.white)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Label("New badge")
                            Txt(m.title, sans(17.sp, FontWeight.Bold))
                        }
                        ShareButton("Share this badge", light = true) { share(Growth.badge(m, vm.progress.lessonsDone)) }
                    }
                }
            }
            if (round.mode != Mode.TOPIC) WeakAreas(vm, Report.byTopic(vm.course, round.results))
            if (round.missed.isNotEmpty()) {
                Panel {
                    Txt("To remember", display(20.sp, lineHeight = 22.sp))
                    round.missed.distinct().take(5).forEach { r ->
                        vm.question(r)?.let { q ->
                            val s = q.sentence
                            Row(
                                Modifier.fillMaxWidth().padding(top = 8.dp).let { m -> if (s != null) m.press { vm.say(s) } else m },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Txt(s ?: q.correct, sans(16.sp, lineHeight = 22.sp), Modifier.weight(1f))
                                if (s != null) { Spacer(Modifier.width(10.dp)); SayButton({ vm.say(s) }, size = 36.dp, desc = "Listen") }
                            }
                        }
                    }
                    Note("They'll come back in your daily practice.", Modifier.padding(top = 10.dp), size = 14f)
                }
            }
            // Carry on in NavGurukul's other apps from this lesson (or, after mixed practice, the weakest lesson in it).
            val focus = topic ?: Report.byTopic(vm.course, round.results).firstOrNull()?.topic
            val place = if (round.mode == Mode.TOPIC) "lesson_done" else "practice_done"
            SpeakWithElla(vm, focus, place)
            WordsInWordPower(vm, vm.wordPowerTopicFor(topic?.id), wordPowerWhy(vm, topic), place)
            SecondaryButton("Share my score", icon = EllaIcons.share) { share(Growth.result(name, pct, stars, vm.streak)) }
        }
        Column(Modifier.navigationBarsPadding().paned().padding(horizontal = gutter, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val next = if (round.mode == Mode.TOPIC && pct >= Practice.PASS) Practice.nextTopic(vm.course, vm.progress)?.takeIf { it.id != topic?.id } else null
            val more = if (round.short && topic != null) minOf(Practice.MORE_SIZE, topic.questions.size - round.total) else 0
            if (round.mode == Mode.TOPIC && topic != null && pct < Practice.PASS) {
                // Not passed, even in the short first round: the lesson comes first, then more practice.
                PrimaryButton("Read the lesson again", Modifier.testTag("read_again")) { vm.back(); vm.openLesson(topic.id) }
                if (more > 0) SecondaryButton("Practise $more more", Modifier.testTag("practise_more")) { vm.practiseMore(round) }
                else SecondaryButton("Done", Modifier.testTag("done")) { vm.back() }
            } else if (more > 0) {
                // The first, short round: carry on with the rest of a full round, or move on.
                PrimaryButton("Practise $more more", Modifier.testTag("practise_more")) { vm.practiseMore(round) }
                if (next != null) SecondaryButton("Next lesson: ${next.title}", Modifier.testTag("next_lesson")) { vm.back(); vm.openLesson(next.id) }
                else SecondaryButton("Done", Modifier.testTag("done")) { vm.back() }
            } else if (next != null) {
                PrimaryButton("Next lesson: ${next.title}", Modifier.testTag("next_lesson")) { vm.back(); vm.openLesson(next.id) }
                SecondaryButton("Practise again") { topic?.let { vm.back(); vm.startTopic(it.id, from = "again") } }
            } else {
                PrimaryButton("Done", Modifier.testTag("done")) { vm.back() }
            }
        }
    }
    if (pct >= 80 || badges.isNotEmpty()) Confetti(round)
    }
}
