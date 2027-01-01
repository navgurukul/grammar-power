package org.navgurukul.grammarpower.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.floor
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.data.QRef
import org.navgurukul.grammarpower.domain.Exam
import org.navgurukul.grammarpower.domain.ExamScore
import org.navgurukul.grammarpower.domain.Exams
import org.navgurukul.grammarpower.domain.Practice
import org.navgurukul.grammarpower.domain.Report
import org.navgurukul.grammarpower.domain.TopicScore

private fun clock(ms: Long): String {
    val s = (ms + 999) / 1000
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

private fun marks(m: Double): String = if (m == floor(m)) m.toInt().toString() else twoPlaces(m).trimEnd('0')

/** [m] with two decimals, rounded half up ("%.2f"). */
internal fun twoPlaces(m: Double): String {
    val hundredths = floor(abs(m) * 100 + 0.5).toLong()
    val sign = if (m < 0 && hundredths != 0L) "-" else ""
    return "$sign${hundredths / 100}.${(hundredths % 100).toString().padStart(2, '0')}"
}

/** The time left, in a pill beside the title: orange while it runs, Ella's pink in the last minute. */
@Composable
private fun TimerPill(left: Long) {
    val low = left < 60_000L
    val fg = if (low) Ella.missText else Ella.orangeText
    Row(
        Modifier.height(36.dp).clip(CircleShape).background(if (low) Ella.missWash else Ella.orangeWash).padding(start = 10.dp, end = 12.dp)
            .semantics(mergeDescendants = true) { contentDescription = "${clock(left)} left" }.testTag("exam_timer"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        EllaIcon(EllaIcons.clock, 18.dp, fg)
        Txt(clock(left), display(17.sp), color = fg)
    }
}

/** A timed mock exam: pick answers, move freely between questions, see the marks at the end. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ExamScreen(vm: AppViewModel, exam: Exam) {
    @Suppress("UNUSED_VARIABLE") val tick = vm.tick
    var now by remember { mutableLongStateOf(vm.now()) }
    var leaving by remember { mutableStateOf(false) }
    var finishing by remember { mutableStateOf(false) }
    var grid by remember { mutableStateOf(false) }
    LaunchedEffect(exam) {
        while (!exam.done) {
            now = vm.now()
            if (exam.left(now) <= 0L) { vm.finishExam(exam, timeUp = true); break }
            delay(250)
        }
    }
    SystemBack { leaving = true }
    val i = exam.pos
    val ref = exam.refs[i]
    val q = vm.question(ref)
    val left = exam.left(now)
    val low = left < 60_000L
    val section = Exams.section(exam, i)
    @Composable
    fun Numbers() {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            exam.refs.indices.forEach { j ->
                val done = exam.picks.containsKey(j)
                val here = j == i
                Box(
                    Modifier.size(42.dp).press(shrink = true) { vm.examGo(exam, j); grid = false }.clip(CircleShape)
                        .background(if (done) Ella.purple else Ella.white)
                        .border(if (here) 2.5.dp else 1.5.dp, if (here) Ella.orange else if (done) Ella.purple else Ella.edge, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Txt("${j + 1}", sans(14.sp, FontWeight.Bold), color = if (done) Ella.white else Ella.ink) }
            }
        }
    }
    OnKey(enabled = !finishing && !leaving) { key ->
        when {
            key == "ArrowLeft" && i > 0 -> { vm.examGo(exam, i - 1); true }
            (key == "ArrowRight" || key == "Enter") && i < exam.refs.lastIndex -> { vm.examGo(exam, i + 1); true }
            else -> false
        }
    }
    CompositionLocalProvider(LocalPane provides if (laptop) Wide.page else Wide.study) { Box(Modifier.fillMaxSize().background(Ella.bg)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(exam.paper.title, section?.title ?: "Levels 1-${exam.upToLevel}", onBack = null) {
                TimerPill(left)
                Spacer(Modifier.width(8.dp))
                RoundButton(EllaIcons.close, "Stop", Modifier.testTag("exam_stop")) { leaving = true }
            }
            Bar(
                1f - left.toFloat() / exam.paper.millis, Modifier.paned().padding(horizontal = gutter, vertical = 6.dp),
                color = if (low) Ella.missText else Ella.orange, track = if (low) Ella.missWash else Ella.orangeWash,
            )
            Row(Modifier.fillMaxWidth().paned().padding(start = gutter, end = if (laptop) gutter else gutter - 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("Question ${i + 1} of ${exam.refs.size}", sans(15.sp, FontWeight.Bold), Modifier.weight(1f))
                // A laptop has the numbers beside the question all the time.
                if (laptop) Note("${exam.answeredCount} answered") else TextAction(if (grid) "Hide" else "${exam.answeredCount} answered · See all", Modifier.testTag("exam_grid")) { grid = !grid }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter).padding(top = 6.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (grid && !laptop) Numbers()
                Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f)) {
                        Panel {
                            if (q == null) {
                                Note("This question isn't available any more. Skip it.")
                            } else {
                                QuestionHead(q)
                                val picked = exam.picks[i]
                                Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Choices(q.options.indices.toList(), enabled = true, { k -> vm.pick(exam, i, k) }) { k, _, m -> ExamOption(k, q.options[k], picked == k, m.testTag("option_$k")) { vm.pick(exam, i, k) } }
                                }
                            }
                        }
                    }
                    if (laptop) Panel(Modifier.width(290.dp)) { Label("Questions", Modifier.padding(bottom = 12.dp)); Numbers() }
                }
                if (q != null) Note("${if (wide) "Choose" else "Tap"} an answer again to clear it. Marked at the end: −¼ for a wrong answer, 0 for a skipped one.", size = 13.5f)
            }
            Row(
                Modifier.navigationBarsPadding().footPane().padding(horizontal = gutter, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                SecondaryButton("Back", Modifier.weight(1f), enabled = i > 0) { vm.examGo(exam, i - 1) }
                if (i < exam.refs.lastIndex) {
                    PrimaryButton(if (exam.picks.containsKey(i)) "Next" else "Skip", Modifier.weight(if (wide) 1f else 1.4f).testTag("exam_next")) { vm.examGo(exam, i + 1) }
                } else {
                    PrimaryButton("Finish", Modifier.weight(if (wide) 1f else 1.4f).testTag("exam_finish")) { finishing = true }
                }
            }
        }
        if (finishing) {
            val open = exam.refs.size - exam.answeredCount
            ConfirmSheet(
                "Finish the test?",
                if (open > 0) "$open question${if (open == 1) "" else "s"} not answered. ${clock(left)} left." else "All answered. Let's see your marks.",
                "Finish", onConfirm = { finishing = false; vm.finishExam(exam) }, onDismiss = { finishing = false },
                cancel = "Keep going", confirmTag = "exam_confirm",
            )
        }
        if (leaving) {
            Sheet({ leaving = false }) {
                Txt("Leave the test?", display(24.sp, lineHeight = 27.sp))
                Note("If you leave, your answers won't be marked.", color = Ella.ink)
                PrimaryButton("Finish and see marks", Modifier.padding(top = 4.dp).testTag("exam_finish_now")) { leaving = false; vm.finishExam(exam) }
                SecondaryButton("Keep going") { leaving = false }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                    TextLink("Leave", Modifier.testTag("exam_leave"), color = Ella.missText) { leaving = false; vm.back() }
                }
            }
        }
    }
} }

/** One answer on the paper: a lettered row, purple once picked. No right or wrong until the end. */
@Composable
private fun ExamOption(k: Int, text: String, on: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier.fillMaxWidth().press(onClick = onClick).clip(shape).background(if (on) Ella.lilac else Ella.white)
            .border(if (on) 2.dp else 1.5.dp, if (on) Ella.purple else Ella.edge, shape).padding(horizontal = 14.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(28.dp).clip(CircleShape).background(if (on) Ella.purple else Color.Transparent)
                .then(if (on) Modifier else Modifier.border(1.5.dp, Ella.edge, CircleShape)),
            contentAlignment = Alignment.Center,
        ) { Txt("${'A' + k}", sans(13.sp, FontWeight.Bold), color = if (on) Ella.white else Ella.muted) }
        Spacer(Modifier.width(12.dp))
        Txt(text, sans(17.sp, if (on) FontWeight.Bold else FontWeight.Medium, lineHeight = 24.sp))
    }
}

/** The exam's marks, the strong / weak lessons report, and every question with its answer and explanation. */
@Composable
fun ExamResultScreen(vm: AppViewModel, exam: Exam, score: ExamScore, before: Int) {
    var review by remember { mutableStateOf(false) }
    val used = (exam.finishedAt - exam.startedAt).coerceAtMost(exam.paper.millis)
    val pass = score.percent >= Practice.PASS
    val mood = when { score.percent >= 80 -> EllaMood.CHEER; pass -> EllaMood.PROUD; else -> EllaMood.CURIOUS }
    Column(Modifier.fillMaxSize().background(Ella.bg)) {
        TopBar(exam.paper.title, onBack = { vm.back() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter).padding(top = 8.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            EllaSays(
                when {
                    score.percent >= 80 -> "Exam-ready! Keep this up."
                    pass -> "A solid score. Fix the weak lessons to gain more marks."
                    else -> "Every mock test shows what to fix. Start with the weakest lesson."
                }, Modifier.fillMaxWidth(), mood, size = 96.dp,
            )
            Panel(modifier = Modifier.testTag("exam_score")) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f), verticalAlignment = Alignment.Bottom) {
                        Txt("${score.right}", display(46.sp, lineHeight = 48.sp))
                        Txt(" / ${score.total}", display(22.sp), Modifier.padding(bottom = 7.dp), color = Ella.muted)
                    }
                    Chip("${score.percent}%", bg = if (pass) Ella.doneWash else Ella.missWash, fg = if (pass) Ella.doneText else Ella.missText)
                }
                Row(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                    Stat("${score.wrong}", "wrong", Modifier.weight(1f))
                    Stat("${score.skipped}", "skipped", Modifier.weight(1f))
                    Stat(marks(score.marks), "marks, −¼ a wrong", Modifier.weight(1f).testTag("exam_marks"))
                }
                Box(Modifier.fillMaxWidth().padding(vertical = 12.dp).height(1.dp).background(Ella.hairline))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    EllaIcon(EllaIcons.clock, 16.dp, Ella.muted)
                    Spacer(Modifier.width(6.dp))
                    Note("${clock(used)} of ${exam.paper.minutes}:00", Modifier.weight(1f), size = 14f)
                    when {
                        before in 0 until score.percent -> Chip("New best · was $before%", bg = Ella.orangeWash, fg = Ella.orangeText)
                        before >= 0 -> Note("Best: $before%", size = 14f)
                    }
                }
            }
            val scores = Report.byTopic(vm.course, Exams.results(vm.course, exam))
            WeakAreas(vm, scores)
            SpeakWithElla(vm, scores.firstOrNull { it.weak }?.topic ?: scores.firstOrNull()?.topic, "exam_done")
            if (score.wrong > 0) Note("The ${score.wrong} you got wrong are now in Tricky questions.", size = 14f)
            SecondaryButton(if (review) "Hide the answers" else "See every answer", Modifier.testTag("exam_review")) { review = !review }
            if (review) exam.refs.forEachIndexed { k, r -> ReviewItem(vm, k, r, exam.picks[k]) }
        }
        Row(Modifier.navigationBarsPadding().footPane().padding(horizontal = gutter, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SecondaryButton("Done", Modifier.weight(1f)) { vm.back() }
            PrimaryButton("New paper", Modifier.weight(if (wide) 1f else 1.4f).testTag("exam_again")) { vm.back(); vm.startExam(exam.paper) }
        }
    }
}

/** An answer line in the review: Ella's tick or cross, then the option. */
@Composable
private fun AnswerLine(icon: EllaIconData, text: String, color: Color, struck: Boolean = false) {
    Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(22.dp).clip(CircleShape).background(color), contentAlignment = Alignment.Center) { EllaIcon(icon, 12.dp, Ella.white) }
        Spacer(Modifier.width(8.dp))
        Txt(text, sans(15.sp, FontWeight.Bold, lineHeight = 20.sp).let {
            if (struck) it.copy(textDecoration = TextDecoration.LineThrough) else it
        }, color = color)
    }
}

@Composable
private fun ReviewItem(vm: AppViewModel, k: Int, ref: QRef, pick: Int?) {
    val q = vm.question(ref) ?: return
    val right = pick == q.answer
    Panel(color = when { pick == null -> Ella.white; right -> Ella.doneWash; else -> Ella.missWash }) {
        Note("${k + 1} · ${q.kind}" + (vm.course.topic(ref.topicId)?.let { " · ${it.title}" } ?: ""), size = 13f)
        if (q.body.isNotBlank()) Txt(q.body.replace("___", "______"), sans(16.sp, FontWeight.SemiBold, lineHeight = 22.sp), Modifier.padding(top = 4.dp))
        when {
            pick == null -> { Label("Skipped", Modifier.padding(top = 8.dp)); AnswerLine(EllaIcons.tick, q.correct, Ella.doneText) }
            right -> AnswerLine(EllaIcons.tick, q.options[pick], Ella.doneText)
            else -> { AnswerLine(EllaIcons.close, q.options[pick], Ella.missText, struck = true); AnswerLine(EllaIcons.tick, q.correct, Ella.doneText) }
        }
        val prose = sans(15.sp, lineHeight = 21.sp)
        if (pick != null && !right) q.wrongFor(pick)?.let { Txt(emphasise(it, Ella.purple), prose, Modifier.padding(top = 8.dp)) }
        if (q.why.isNotBlank()) Txt(emphasise(q.why, Ella.purple), prose, Modifier.padding(top = 6.dp))
        q.whyIn(vm.language)?.let { Txt(emphasise(it, Ella.purple), prose, Modifier.padding(top = 2.dp), color = Ella.muted) }
    }
}

/**
 * Strong and weak lessons from one round or exam: weak ones first, each with a way back to its lesson. Shown only
 * when the round touched at least two lessons (one lesson's score is already the headline).
 */
@Composable
fun WeakAreas(vm: AppViewModel, scores: List<TopicScore>) {
    if (scores.size < 2) return
    val weak = scores.filter { it.weak }
    val strong = scores.filterNot { it.weak }
    Panel(modifier = Modifier.testTag("weak_areas")) {
        Txt("Strong and weak lessons", display(20.sp, lineHeight = 23.sp))
        if (weak.isEmpty()) Note("No weak lessons this time. Well done!", Modifier.padding(top = 2.dp), size = 14f)
        else {
            Note("Read these again, then practise them.", Modifier.padding(top = 2.dp), size = 14f)
            Label("Weak", Modifier.padding(top = 12.dp), color = Ella.missText)
            weak.take(6).forEach { s -> ScoreRow(s, weakOne = true) { vm.openLesson(s.topic.id) } }
        }
        if (strong.isNotEmpty()) {
            Label("Strong", Modifier.padding(top = 12.dp), color = Ella.doneText)
            strong.sortedByDescending { it.percent }.take(6).forEach { s -> ScoreRow(s, weakOne = false) { vm.openLesson(s.topic.id) } }
            if (strong.size > 6) Note("and ${strong.size - 6} more", size = 13f)
        }
    }
}

@Composable
private fun ScoreRow(s: TopicScore, weakOne: Boolean, open: () -> Unit) {
    Row(Modifier.fillMaxWidth().press(onClick = open).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Txt(s.topic.title, sans(15.sp, FontWeight.SemiBold))
            Bar(
                s.percent / 100f, Modifier.padding(top = 5.dp, end = 12.dp), height = 6.dp,
                color = if (weakOne) Ella.missText else Ella.doneText, track = if (weakOne) Ella.missWash else Ella.doneWash,
            )
        }
        Txt("${s.right}/${s.total}", sans(15.sp, FontWeight.Bold), Modifier.width(44.dp), align = TextAlign.End)
        Spacer(Modifier.width(8.dp))
        EllaIcon(EllaIcons.chevron, 16.dp, Ella.inkA(0.35f))
    }
}

/** Where the two buttons under a test sit: side by side in the middle of a wide window. */
@Composable
private fun Modifier.footPane() = if (wide) pane(Wide.button * 2) else paned()
