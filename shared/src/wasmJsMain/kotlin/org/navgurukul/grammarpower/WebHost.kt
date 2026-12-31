package org.navgurukul.grammarpower

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.navgurukul.grammarpower.data.ContentDir
import org.navgurukul.grammarpower.domain.Share

/**
 * Grammar Power in a web browser (grammar.navgurukul.org).
 *
 * - Progress: the browser's localStorage ([WebPrefs]), so it stays on this browser on this device.
 * - Lessons: the same tabs as the Android app's, published with the page. The web app fetches every tab before it
 *   starts, except the explanation tabs (tr_<lang>.csv, several MB each): only the learner's language comes first.
 *   Another language is fetched when it is asked for ([onMissing]), and the course is built again when it arrives.
 *   Nothing is downloaded from the sheet: a new deploy brings new lessons.
 * - Voice: the browser's speech synthesis. No speech input, reminders or store; Word Power opens as its own web app,
 *   Ella at her Play page.
 * - Share: the share sheet on phones; on a computer the text is copied and the screen says "Copied".
 * - Usage stats: Google Analytics through gtag.js ([WebAnalytics]), with the usual Settings switch.
 */
class WebHost(
    override val versionName: String,
    /** The tabs fetched so far, by name ("topics.csv"). */
    private val tabs: MutableMap<String, String>,
    /** Asked for a tab that isn't here yet (another language's explanations). */
    private val onMissing: (String) -> Unit,
) : Host {
    override val hasReminders = false
    override val hasStore = false
    override val hasAnalytics: Boolean get() = WebAnalytics.configured
    override val shareCopies: Boolean = !Web.canShare()
    override val deviceNoun = "browser"

    override val prefs: Prefs = WebPrefs(PROGRESS)

    override val contentDir: ContentDir = object : ContentDir {
        override fun read(name: String): String? = null
        override fun write(name: String, text: String) {}
        override fun exists(name: String) = false
        override fun replace(from: String, to: String) {}
    }
    override fun bundled(name: String): String? = tabs[name] ?: null.also { if (name.endsWith(".csv")) onMissing(name) }
    override val contentUrl: String = ""

    /** Called when a fetched tab arrives. */
    fun arrived(name: String, text: String) { tabs[name] = text }

    override val voice: Voice = WebVoice()
    override val canListen = false

    @Composable
    override fun rememberListener(onHeard: (List<String>) -> Unit, onFail: () -> Unit): (String) -> Unit = remember(onFail) { { onFail() } }

    override fun scheduleReminder(on: Boolean, hour: Int) {}
    override fun rearmReminder() {}
    override fun sendTestReminder() = false
    override fun canNotify() = false
    override fun openNotificationSettings() {}

    @Composable
    override fun rememberNotificationAsk(onAnswer: (Boolean) -> Unit): () -> Unit = remember { {} }

    override fun share(s: Share): Boolean {
        if (Web.canShare()) Web.share("Grammar Power", s.text) else Web.copy(s.text)
        return true
    }

    override fun rateOnStore() {}
    override fun askForReview() {}
    override fun isInstalled(s: Sister) = s == Sister.WORD_POWER
    override fun openSister(s: Sister) = openUrl(
        when (s) {
            Sister.WORD_POWER -> WORD_POWER_WEB
            Sister.ELLA -> "https://play.google.com/store/apps/details?id=${s.pkg}&referrer=utm_source%3Dgrammarpower_web"
        },
    )
    override fun openWordPower(uri: String?): String { openSister(Sister.WORD_POWER); return "web" }
    override fun openUrl(url: String) = Web.open(url)

    @Composable
    override fun rememberFeel(): (Boolean) -> Unit = remember { { right -> jsVibrate(if (right) 30 else 12) } }
    override fun reducedMotion() = jsReducedMotion()

    override val deviceLine: String get() = "Grammar Power $versionName · web · ${Web.userAgent()}"

    override fun sendEmail(to: String, subject: String, body: String): Boolean {
        Web.open("mailto:$to?subject=${encode(subject)}&body=${encode(body)}")
        return true
    }

    override fun fontLicence(): String = tabs[FONT_LICENCE].orEmpty()

    // Usage stats: the "Grammar Power Web" stream of Grammar Power's Google Analytics property (WebAnalytics). Never
    // what a learner typed or said. The switch lives in its own localStorage item, so "Start over" keeps it.
    override fun event(name: String, vararg params: Pair<String, Any>) { if (hasAnalytics && analyticsEnabled()) WebAnalytics.event(name, params.toList()) }
    /** The same event as Android's screen_view, so phones, computers and the web line up in the reports. */
    override fun screen(name: String) = event("screen_view", "screen_name" to name)
    override fun property(name: String, value: String?) { if (hasAnalytics) WebAnalytics.userProperty(name, value) }
    override fun analyticsEnabled() = Web.load(ANALYTICS) != "0"
    override fun setAnalyticsEnabled(on: Boolean) { Web.save(ANALYTICS, if (on) "1" else "0"); WebAnalytics.disable(!on) }

    companion object {
        const val PROGRESS = "grammarpower.progress"
        /** "0" when the learner turned usage stats off; app.html and the landing page read it too, before gtag starts. */
        const val ANALYTICS = "grammarpower.analytics"
        const val WORD_POWER_WEB = "https://vocab.navgurukul.org/"
        /** Fetched with the tabs, from licences/ in the Android app's assets. */
        const val FONT_LICENCE = "baloo2-ofl.txt"

        /** Percent-encodes text for a mailto: link: everything but unreserved characters. */
        fun encode(text: String): String = buildString {
            text.encodeToByteArray().forEach { b ->
                val c = b.toInt() and 0xFF
                if (c in 'a'.code..'z'.code || c in 'A'.code..'Z'.code || c in '0'.code..'9'.code || c.toChar() in "-._~") append(c.toChar())
                else append('%').append("0123456789ABCDEF"[c shr 4]).append("0123456789ABCDEF"[c and 15])
            }
        }
    }
}

/** The browser's text-to-speech, with an Indian English voice when the device has one. */
class WebVoice : Voice {
    override var slow = false
    override fun say(text: String) = Web.say(text, if (slow) 0.7 else 1.0, queue = false)
    override fun stop() = Web.stopSpeaking()
    override fun close() = Web.stopSpeaking()
}
