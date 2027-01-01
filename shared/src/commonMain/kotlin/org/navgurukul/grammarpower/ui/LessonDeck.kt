package org.navgurukul.grammarpower.ui

import androidx.compose.runtime.SideEffect
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.domain.Growth
import org.navgurukul.grammarpower.domain.LessonCard
import org.navgurukul.grammarpower.domain.LessonCards
import org.navgurukul.grammarpower.domain.Practice
import kotlin.math.abs

/**
 * The lesson as a stack of cards: one small idea per card, swiped away left or right (or "Next") like a deck.
 * A card with a translation flips over to show it when tapped. The last card starts the practice, and so does
 * "Practise now" under the count on every card after the first rule, for learners who have seen enough.
 */
@Composable
fun LessonDeck(vm: AppViewModel, t: Topic, modifier: Modifier = Modifier) {
    val lang = vm.language
    val cards = remember(t.id, lang, t.lesson) { LessonCards.build(t, lang, ::splitPattern) }
    var index by rememberSaveable(t.id) { mutableIntStateOf(0) }
    if (index > cards.lastIndex) index = cards.lastIndex
    val scope = rememberCoroutineScope()
    val drag = remember { Animatable(0f) }
    val card = cards[index]
    val questions = vm.roundSize(t)
    // Practise is offered from the card after the first rule, all its pieces read (after the intro, with no rule card).
    val practiseFrom = cards.indexOfFirst { it is LessonCard.Rule && it.part == it.of }.let { if (it < 0) 1 else it + 1 }

    LaunchedEffect(index) {
        when (card) {
            is LessonCard.Example -> vm.autoSay(card.en)
            LessonCard.Done -> vm.host.event("lesson_cards_done", "lesson" to t.id, "cards" to cards.size)
            else -> Unit
        }
    }

    var span by remember { mutableStateOf(1000f) } // the deck's width, so a card thrown by a button leaves a wide window's deck too
    val away = if (wide) span * 1.4f else 1400f
    fun forward() { scope.launch { drag.animateTo(away, tween(220)); if (index < cards.lastIndex) index++; drag.snapTo(0f) } }
    OnKey { key ->
        when {
            drag.isRunning -> false
            key == "ArrowLeft" && index > 0 -> { index--; true }
            (key == "ArrowRight" || key == "Enter") && card != LessonCard.Done -> { forward(); true }
            key == "Enter" && questions > 0 -> { vm.startTopic(t.id); true }
            else -> false
        }
    }
    Column(modifier.fillMaxSize().paned()) {
        // Story-style progress: one segment per card.
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            cards.indices.forEach { i ->
                Box(Modifier.weight(1f).height(5.dp).clip(CircleShape).background(if (i <= index) Ella.purple else Ella.inkA(0.08f)))
            }
        }
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = gutter, vertical = 10.dp)) {
            val width = with(LocalDensity.current) { maxWidth.toPx() }
            val throwAt = width * 0.28f
            SideEffect { span = width }
            fun go(to: Int) { if (to in cards.indices) index = to }
            fun fling(dir: Float) = scope.launch {
                drag.animateTo(dir * width * 1.4f, tween(220))
                go(index + 1)
                drag.snapTo(0f)
            }
            val canSwipe = card != LessonCard.Done
            // The next card waits underneath and grows into place as the top one is dragged away.
            if (index + 1 <= cards.lastIndex) {
                val lift = (abs(drag.value) / throwAt).coerceIn(0f, 1f)
                DeckCard(cards[index + 1], vm, t, lang, questions, Modifier.graphicsLayer {
                    val s = 0.93f + 0.07f * lift
                    scaleX = s; scaleY = s
                    translationY = (1f - lift) * 22.dp.toPx()
                    alpha = 0.7f + 0.3f * lift
                }, onRestart = {}, interactive = false)
            }
            DeckCard(
                card, vm, t, lang, questions,
                Modifier
                    .testTag("lesson-card")
                    .pointerInput(index, canSwipe) {
                        if (!canSwipe) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (abs(drag.value) > throwAt) fling(if (drag.value > 0) 1f else -1f)
                                else scope.launch { drag.animateTo(0f, spring(dampingRatio = 0.6f)) }
                            },
                            onDragCancel = { scope.launch { drag.animateTo(0f) } },
                        ) { change, dx -> change.consume(); scope.launch { drag.snapTo(drag.value + dx) } }
                    }
                    // After the gesture detector, so the finger is measured on the still deck, not the moving card.
                    .graphicsLayer {
                        translationX = drag.value
                        rotationZ = drag.value / width * 14f
                    },
                onRestart = { index = 0 },
                interactive = true,
            )
        }
        // Back / count / next, for anyone who prefers buttons to swiping.
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().padding(start = gutter, end = gutter, bottom = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (index > 0) RoundButton(EllaIcons.back, "Previous card") { index-- } else Spacer(Modifier.size(Dims.round))
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Note(
                    when { index == 0 -> if (wide) "Press the arrow to start" else "Swipe the card to start"; card == LessonCard.Done -> ""; else -> "$index of ${cards.size - 2}" },
                    Modifier.fillMaxWidth(), align = TextAlign.Center, size = 14f,
                )
                // Its room is kept from the first card on, so the deck doesn't jump when it appears.
                if (index > 0 && card != LessonCard.Done && questions > 0) {
                    val show = index >= practiseFrom
                    // Hidden, it is also hidden from TalkBack and other screen readers, not just from sight.
                    TextAction("Practise now", Modifier.alpha(if (show) 1f else 0f).then(if (show) Modifier else Modifier.clearAndSetSemantics {}).testTag("practise-early"), enabled = show) {
                        vm.startTopic(t.id, from = "card")
                    }
                }
            }
            if (card != LessonCard.Done) {
                Box(
                    Modifier.size(52.dp).semantics { contentDescription = "Next card" }
                        .press(shrink = true) { forward() }
                        .clip(CircleShape).background(Ella.purple).testTag("next-card"),
                    contentAlignment = Alignment.Center,
                ) { EllaIcon(EllaIcons.chevron, 20.dp, Ella.white) }
            } else Spacer(Modifier.size(52.dp))
        }
    }
}

@Composable
private fun DeckCard(
    card: LessonCard, vm: AppViewModel, t: Topic, lang: Language, questions: Int,
    modifier: Modifier, onRestart: () -> Unit, interactive: Boolean,
) {
    val share = rememberShare()
    val tr = when (card) {
        is LessonCard.Rule -> card.tr
        is LessonCard.Pattern -> card.tr
        is LessonCard.Example -> card.tr
        is LessonCard.Tip -> card.tr
        else -> null
    }
    var flipped by remember(card) { mutableStateOf(false) }
    val turn by animateFloatAsState(if (flipped) 180f else 0f, tween(380), label = "flip")
    val back = turn > 90f
    val bg = when (card) {
        is LessonCard.Intro -> Ella.purple
        is LessonCard.Tip -> Ella.cardWash
        LessonCard.Done -> Ella.doneWash
        else -> Ella.white
    }
    val ink = if (card is LessonCard.Intro) Ella.white else Ella.ink
    val shape = RoundedCornerShape(Dims.bigCardRadius)
    Box(
        modifier.fillMaxSize()
            .graphicsLayer { rotationY = turn; cameraDistance = 14f * density }
            // A soft lift on the top card only, so it reads as the one to swipe.
            .then(if (interactive) Modifier.shadow(8.dp, shape, ambientColor = Ella.inkA(0.14f), spotColor = Ella.inkA(0.14f)) else Modifier)
            .clip(shape)
            .background(bg)
            .then(if (bg == Ella.white) Modifier.border(1.5.dp, Ella.hairline, shape) else Modifier)
            .clickable(enabled = interactive && tr != null && card !is LessonCard.Example) { flipped = !flipped },
    ) {
        Column(
            Modifier.fillMaxSize().graphicsLayer { if (back) rotationY = 180f }.verticalScroll(rememberScrollState()).padding(if (wide) 48.dp else 26.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            if (back && tr != null) {
                Label(lang.nativeName)
                Spacer(Modifier.height(14.dp))
                Txt(emphasise(tr, if (card is LessonCard.Intro) Ella.white else Ella.purple), sans(22.sp, lineHeight = 33.sp), color = ink)
            } else when (card) {
                is LessonCard.Intro -> {
                    // Ella sits on a white patch: purple on purple would hide her.
                    Box(Modifier.clip(RoundedCornerShape(Dims.cardRadius)).background(Ella.white).padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Ella(Modifier.size(92.dp, 52.dp), EllaMood.CHEER)
                    }
                    Spacer(Modifier.height(22.dp))
                    Label("Today's lesson", color = Ella.white.copy(alpha = 0.75f))
                    Txt(card.title, display(34.sp, lineHeight = 38.sp), Modifier.padding(top = 6.dp), color = Ella.white)
                    card.titleTr?.let { Txt(it, sans(18.sp), Modifier.padding(top = 2.dp), color = Ella.white.copy(alpha = 0.85f)) }
                    Spacer(Modifier.height(18.dp))
                    Txt(card.summary, sans(20.sp, lineHeight = 28.sp), color = Ella.white)
                    Spacer(Modifier.height(26.dp))
                    Txt("${card.cards} cards · ${maxOf(1, card.cards / 5)} min", sans(15.sp, FontWeight.SemiBold), color = Ella.white.copy(alpha = 0.8f))
                }
                is LessonCard.Rule -> {
                    Label(if (card.of > 1) "The rule · ${card.part}/${card.of}" else "The rule")
                    Spacer(Modifier.height(16.dp))
                    Txt(emphasise(card.en, Ella.purple), sans(23.sp, lineHeight = 34.sp))
                }
                is LessonCard.Pattern -> {
                    Label("Pattern")
                    Spacer(Modifier.height(16.dp))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Ella.lilac).padding(18.dp)) {
                        Txt(card.formula, display(25.sp, FontWeight.Bold, lineHeight = 31.sp), color = Ella.purpleDark)
                    }
                    card.example?.let { ex ->
                        Spacer(Modifier.height(18.dp))
                        Row(Modifier.fillMaxWidth().press(enabled = interactive) { vm.say(ex) }, verticalAlignment = Alignment.CenterVertically) {
                            Txt(ex, sans(22.sp, FontWeight.SemiBold, lineHeight = 30.sp), Modifier.weight(1f))
                            Spacer(Modifier.width(10.dp))
                            SayButton({ if (interactive) vm.say(ex) }, size = 44.dp, desc = "Listen")
                        }
                    }
                }
                is LessonCard.Example -> {
                    Label("Example")
                    Spacer(Modifier.height(24.dp))
                    Txt(
                        card.en, display(30.sp, FontWeight.Bold, lineHeight = 38.sp),
                        Modifier.fillMaxWidth().press(enabled = interactive) { vm.say(card.en) }, align = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        SayButton({ if (interactive) vm.say(card.en) }, size = 64.dp, desc = "Listen")
                    }
                    if (card.tr != null) {
                        Spacer(Modifier.height(20.dp))
                        Txt(emphasise(card.tr, Ella.purple), sans(18.sp, lineHeight = 26.sp), Modifier.fillMaxWidth(), color = Ella.muted, align = TextAlign.Center)
                    }
                }
                is LessonCard.Tip -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(if (card.of > 1) "Tip · ${card.part}/${card.of}" else "Tip", Modifier.weight(1f))
                        if (interactive) ShareButton("Share this tip", light = true) { share(Growth.tip(t.title, card.en)) }
                    }
                    Spacer(Modifier.height(16.dp))
                    Txt(emphasise(card.en, Ella.purple), sans(23.sp, lineHeight = 34.sp))
                }
                LessonCard.Done -> {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { Ella(Modifier.size(120.dp, 66.dp), EllaMood.PROUD) }
                    Spacer(Modifier.height(20.dp))
                    Txt("That's the lesson!", display(30.sp, lineHeight = 34.sp), Modifier.fillMaxWidth(), align = TextAlign.Center)
                    Note("Now try it yourself.", Modifier.fillMaxWidth().padding(top = 6.dp), align = TextAlign.Center, size = 18f)
                    vm.progress.best[t.id]?.let { best ->
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            Txt("Your best: $best%", sans(16.sp, FontWeight.Bold), color = Ella.doneText)
                            Spacer(Modifier.width(8.dp))
                            Stars(Practice.stars(best), 18)
                        }
                    }
                    Spacer(Modifier.height(26.dp))
                    PrimaryButton("Practise · $questions questions", Modifier.testTag("practise")) { vm.startTopic(t.id) }
                    Box(Modifier.fillMaxWidth().padding(top = 6.dp), contentAlignment = Alignment.Center) {
                        TextAction("Read the cards again", onClick = onRestart)
                    }
                }
            }
            if (tr != null && card !is LessonCard.Example && interactive) {
                Spacer(Modifier.height(22.dp))
                Row(
                    Modifier.press { flipped = !flipped }.clip(CircleShape).background(if (bg == Ella.white) Ella.lilac else Ella.white)
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    EllaIcon(EllaIcons.again, 15.dp, Ella.purple)
                    Spacer(Modifier.width(7.dp))
                    Txt(if (back) "Show in English" else "Show in ${lang.nativeName}", sans(15.sp, FontWeight.Bold), color = Ella.purpleDark)
                }
            }
        }
    }
}

/**
 * Words an explanation talks about are in quotes ('Could you', 'please'). Show them in colour and bold, without the
 * quote marks, so they don't read as part of the sentence. An apostrophe inside a word (don't, I'm) is not a quote.
 */
internal fun emphasise(text: String, color: Color): AnnotatedString = buildAnnotatedString {
    val quoted = Regex("""(?<![\p{L}\p{M}\p{N}])(['‘"“])((?:[^'‘’"“”\n]|(?<=\p{L})['’](?=\p{L})){1,60})(['’"”])(?![\p{L}\p{M}\p{N}])""")
    var at = 0
    quoted.findAll(text).forEach { m ->
        append(text.substring(at, m.range.first))
        withStyle(SpanStyle(color = color, fontWeight = FontWeight.Bold)) { append(m.groupValues[2]) }
        at = m.range.last + 1
    }
    append(text.substring(at))
}
