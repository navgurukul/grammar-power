package org.navgurukul.grammarpower.ui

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.navgurukul.grammarpower.AppViewModel
import org.navgurukul.grammarpower.Host
import org.navgurukul.grammarpower.LocalHost

/**
 * Feedback goes through the learner's own email app: they see the whole message and tap Send themselves,
 * and nothing is uploaded by the app. (Same pattern as Kagaz.)
 */
object Feedback {
    /** Shared AgentMail inbox for Word Power, Grammar Power and Raga Clock; kagaz/feedback-relay posts it to Slack. */
    const val ADDRESS = "navgurukul-apps-feedback@agentmail.to"
    val kinds = listOf("Problem", "Idea", "Wrong answer", "Praise", "Other")

    fun subject(kind: String) = "Grammar Power feedback: $kind"

    fun body(message: String, includeDevice: Boolean, deviceLine: String): String = buildString {
        append(message.trim())
        if (includeDevice) append("\n\n—\n").append(deviceLine)
    }

    /** Opens the email app with everything filled in. Returns false if the phone has no email app. */
    fun send(host: Host, kind: String, message: String, includeDevice: Boolean): Boolean =
        host.sendEmail(ADDRESS, subject(kind), body(message, includeDevice, host.deviceLine))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FeedbackScreen(vm: AppViewModel) {
    val host = LocalHost.current
    var kind by rememberSaveable { mutableStateOf(Feedback.kinds.first()) }
    var message by rememberSaveable { mutableStateOf("") }
    var includeDevice by rememberSaveable { mutableStateOf(true) }
    var noMailApp by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Ella.bg).imePadding().testTag("feedback_screen")) {
        TopBar("Send feedback", null, onBack = { vm.back() })
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).paned().padding(horizontal = gutter, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            EllaSays("Tell us what to fix or what you'd like next. We read every message.", mood = EllaMood.CURIOUS, size = 84.dp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Feedback.kinds.forEach { k -> KindChip(k, k == kind) { kind = k } }
            }
            MessageField(message, { message = it },
                if (kind == "Wrong answer") "Which lesson and question? What should the answer be?" else "Write in English, Hindi or any language")
            Row(
                Modifier.fillMaxWidth().press(role = Role.Switch) { includeDevice = !includeDevice }.testTag("feedback_device"),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Txt("Add ${host.deviceNoun} details", sans(15.sp, FontWeight.Bold))
                    Txt(host.deviceLine, sans(12.5.sp, lineHeight = 17.sp), color = Ella.muted)
                }
                Spacer(Modifier.width(12.dp))
                Toggle(includeDevice)
            }
            Note("This opens your email app with the message ready. Nothing is sent until you tap Send there. We see your email address so we can reply to you.", size = 13f)
            if (noMailApp) Note("No email app found. Write to ${Feedback.ADDRESS}.", color = Ella.missText, size = 14f)
        }
        Box(Modifier.navigationBarsPadding().paned().padding(horizontal = gutter).padding(top = 8.dp, bottom = 14.dp)) {
            PrimaryButton("Write email", Modifier.testTag("feedback_send"), enabled = message.isNotBlank()) {
                host.event("feedback_send", "kind" to kind.lowercase().replace(' ', '_'))
                noMailApp = !Feedback.send(host, kind, message, includeDevice)
            }
        }
    }
}

/** A feedback kind: a pill, purple when chosen. */
@Composable
private fun KindChip(text: String, on: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.height(40.dp).press(role = Role.RadioButton, onClick = onClick).clip(CircleShape)
            .background(if (on) Ella.purple else Ella.white)
            .then(if (on) Modifier else Modifier.border(1.5.dp, Ella.edge, CircleShape)).padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) { Txt(text, sans(14.sp, FontWeight.Bold), color = if (on) Ella.white else Ella.ink) }
}

/** The message: a white rounded box with a hairline edge that turns purple while typing. */
@Composable
private fun MessageField(text: String, onChange: (String) -> Unit, hint: String) {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(20.dp)
    BasicTextField(
        text, onChange,
        Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused }.testTag("feedback_message"),
        textStyle = sans(16.sp, lineHeight = 22.sp), cursorBrush = SolidColor(Ella.purple),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = 160.dp).clip(shape).background(Ella.white)
                    .border(if (focused) 2.dp else 1.5.dp, if (focused) Ella.purple else Ella.edge, shape).padding(16.dp),
            ) {
                if (text.isEmpty()) Txt(hint, sans(16.sp, lineHeight = 22.sp), color = Ella.inkA(0.4f))
                inner()
            }
        },
    )
}
