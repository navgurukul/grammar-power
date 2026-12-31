package org.navgurukul.grammarpower.ui

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.LocalHost
import org.navgurukul.grammarpower.Sister
import org.navgurukul.grammarpower.data.Topic
import org.navgurukul.grammarpower.domain.CrossApps

/**
 * "Speak with Ella", carrying on from a lesson: the lesson's words to say, and a button that opens Ella straight into
 * a talk where the learner uses them. Drawn in Ella's ink, as her own cards are. Without a lesson, a plain invitation.
 * [place] names the card in analytics.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeakWithElla(vm: AppViewModel, topic: Topic?, place: String, modifier: Modifier = Modifier) {
    val host = LocalHost.current
    if (!host.hasSisterApps) return
    val words = CrossApps.ellaWordsFor(topic?.id)
    val white = { a: Float -> Ella.white.copy(alpha = a) }
    Column(
        modifier.fillMaxWidth().clip(Corner).background(Ella.ink).padding(20.dp).testTag("ella_$place"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Label("Speak with Ella", color = white(0.6f))
        Txt(if (words.isEmpty()) "Practise speaking English" else "Now say it out loud", display(22.sp, lineHeight = 25.sp), color = Ella.white)
        Txt(
            if (words.isEmpty() || topic == null) AnnotatedString("Ella is NavGurukul's free AI speaking partner. Talk with her about your day, your work, anything.")
            else buildAnnotatedString {
                append("Use ")
                withStyle(SpanStyle(color = Ella.white, fontWeight = FontWeight.Bold)) { append(topic.title) }
                append(
                    if (host.ellaTakesLessons()) " in a real talk. Ella asks you questions so you say these in sentences of your own."
                    else " in a real talk with Ella, NavGurukul's free AI speaking partner. Try saying these in your own sentences.",
                )
            },
            sans(14.5.sp, lineHeight = 20.sp), color = white(0.8f),
        )
        if (words.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            words.forEach { w ->
                Box(Modifier.clip(CircleShape).background(white(0.14f)).padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Txt(w, sans(13.sp, FontWeight.Bold), color = Ella.white)
                }
            }
        }
        PrimaryButton(
            if (!host.isInstalled(Sister.ELLA)) "Get Ella, free" else if (words.isEmpty()) "Open Ella" else "Talk with Ella",
            Modifier.testTag("open_ella_$place"), color = Ella.white, textColor = Ella.ink, icon = EllaIcons.bubble,
        ) { vm.openEllaFor(topic?.id, place) }
    }
}

/**
 * Word Power, carrying on from a lesson or the learner's interest: the topic of words that goes with it, opened
 * straight in Word Power. Nothing when there is no such topic. [place] names the card in analytics.
 */
@Composable
fun WordsInWordPower(vm: AppViewModel, group: String?, why: String, place: String, modifier: Modifier = Modifier, orGeneral: Boolean = false) {
    val host = LocalHost.current
    val name = group?.let(CrossApps.wordPowerTopics::get)
    if (!host.hasSisterApps || (name == null && !orGeneral)) return
    Panel(modifier.testTag("wordpower_$place"), onClick = { vm.openWordPowerAt(group, place) }) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Label("Word Power")
                Txt(if (name == null) "Learn new English words" else "Learn ${name.lowercase()} words", sans(17.sp, FontWeight.Bold), Modifier.padding(top = 2.dp))
                Txt(why, sans(14.sp, lineHeight = 20.sp), Modifier.padding(top = 2.dp), color = Ella.muted)
            }
            Spacer(Modifier.width(10.dp))
            Chip(if (host.isInstalled(Sister.WORD_POWER)) "Open" else "Get")
        }
    }
}

/** Why a Word Power topic goes with [topic] (else with the learner's interest, else Word Power itself), in a learner's words. */
fun wordPowerWhy(vm: AppViewModel, topic: Topic?): String = when {
    topic != null && CrossApps.wordTopic[topic.id] != null -> "Words to use with this lesson, with meanings in your language. Free, no ads."
    vm.theme != null -> "Words for ${vm.theme!!.title.lowercase()}, with meanings in your language. Free, no ads."
    else -> "2,300+ English words with meanings in your language. Free, no ads."
}
