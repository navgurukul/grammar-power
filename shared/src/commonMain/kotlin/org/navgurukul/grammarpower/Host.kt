package org.navgurukul.grammarpower

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import kotlinx.coroutines.CoroutineDispatcher
import org.navgurukul.grammarpower.data.ContentDir
import org.navgurukul.grammarpower.domain.Share
import kotlin.time.Clock

/**
 * What Grammar Power needs from the device it runs on. Everything else, the learning and every screen, is shared.
 * Android: AndroidHost in the app module. Windows: DesktopHost in shared/src/desktopMain.
 * Screens reach it through [LocalHost].
 */
interface Host {
    /** "1.2.3", shown in Settings. */
    val versionName: String

    // ---- what this device has; where something is missing, its rows and cards are hidden
    /** The daily reminder (Settings row, notification permission). */
    val hasReminders: Boolean get() = true
    /** An app store to rate Grammar Power in. */
    val hasStore: Boolean get() = true
    /** Ella and Word Power can be opened or installed here. */
    val hasSisterApps: Boolean get() = true
    /** Anonymous usage analytics (and its Settings switch). */
    val hasAnalytics: Boolean get() = true
    /** What the learner holds: "phone", or "computer" on desktop, as in "Your progress stays on this phone". */
    val deviceNoun: String get() = "phone"
    /** [share] copies the text instead of opening a share sheet, so the screen says "Copied". */
    val shareCopies: Boolean get() = false

    /** The time now, in milliseconds since 1970. */
    fun now(): Long = Clock.System.now().toEpochMilliseconds()

    // ---- saved progress (data/Store.kt reads and writes it)
    val prefs: Prefs

    // ---- lessons
    /** The last good download of the lessons. */
    val contentDir: ContentDir
    /** A tab that ships inside the app ("topics.csv"), or null. */
    fun bundled(name: String): String?
    /** The published index tab the lessons are downloaded from; empty = only the lessons inside the app. */
    val contentUrl: String

    // ---- sound
    val voice: Voice
    /** Whether "say it" questions can listen on this device. */
    val canListen: Boolean
    /**
     * Opens the device's speech recogniser with [prompt][String]: what it heard goes to [onHeard] (not called when it
     * heard nothing), or [onFail] runs if it can't start.
     */
    @Composable
    fun rememberListener(onHeard: (List<String>) -> Unit, onFail: () -> Unit): (String) -> Unit

    // ---- the daily reminder
    fun scheduleReminder(on: Boolean, hour: Int)
    /** Sets the reminder again from the saved progress (after onboarding, or when permission is given). */
    fun rearmReminder()
    /** Shows a reminder now; false if notifications are off. It may read every lesson: never call it on the main thread. */
    fun sendTestReminder(): Boolean
    fun canNotify(): Boolean
    fun openNotificationSettings()
    /**
     * Asks for permission to show notifications where the system wants one (Android 13+); the answer goes to
     * [onAnswer]. Elsewhere the returned function does nothing.
     */
    @Composable
    fun rememberNotificationAsk(onAnswer: (Boolean) -> Unit): () -> Unit

    // ---- sharing, rating, links
    /** Opens the share sheet with [s]'s picture card and text; false if nothing could take it. */
    fun share(s: Share): Boolean
    /** The store page, for "Rate Grammar Power". */
    fun rateOnStore()
    /** The store's own in-app review sheet, where there is one. */
    fun askForReview()
    fun isInstalled(s: Sister): Boolean
    /** Opens the sister app if it is installed, or its store page if not. */
    fun openSister(s: Sister)
    /**
     * Opens Ella into a talk practising [words] from the lesson called [lesson] ([org.navgurukul.grammarpower.domain.CrossApps.ellaUri]).
     * An Ella too old for that link just opens; without Ella, its store page. Returns "lesson", "app" or "store", for analytics.
     */
    fun openElla(words: List<String>, lesson: String?, lang: String?): String { openSister(Sister.ELLA); return "app" }
    /** Whether the Ella on this phone opens a lesson's talk (a version with `ellatutor://practice/lesson`), so the card can promise it. */
    fun ellaTakesLessons(): Boolean = false
    /** Opens Word Power at [uri] (`wordpower://topic/…`), or just Word Power, or its store page. Returns "topic", "app" or "store". */
    fun openWordPower(uri: String?): String { openSister(Sister.WORD_POWER); return "app" }
    fun openUrl(url: String)

    // ---- feel
    /** A short buzz: a firm one for a right answer, a soft one for a wrong one. */
    @Composable
    fun rememberFeel(): (right: Boolean) -> Unit
    /** True when the device's "Remove animations" is on: Ella then stays still and there is no confetti. */
    fun reducedMotion(): Boolean

    // ---- feedback and about
    /** "Grammar Power 1.2.3 (12) · Android 15 (API 35) · Google Pixel 8": added to feedback when the learner leaves it on. */
    val deviceLine: String
    /** Opens the email app with a message ready to send; false if there is none. */
    fun sendEmail(to: String, subject: String, body: String): Boolean
    /** The Baloo 2 font licence, shown under Settings > Licences. */
    fun fontLicence(): String
    /**
     * A text from the app's licences folder ("voice", "gpl-3.0"…); "" where the app has none. Only Android has them:
     * the NavGurukul voice and its engine are only in the Android app.
     */
    fun licence(name: String): String = ""

    // ---- app updates (where the app is not updated by a store)
    /**
     * The latest release's latest.json text ({"version", "url", "notes"}), or null when this device doesn't check or
     * the check failed. Blocking: called off the main thread.
     */
    fun fetchUpdateInfo(): String? = null

    // ---- anonymous usage analytics (never what a learner typed or said)
    fun event(name: String, vararg params: Pair<String, Any>)
    fun screen(name: String)
    fun property(name: String, value: String?)
    fun analyticsEnabled(): Boolean
    fun setAnalyticsEnabled(on: Boolean)
}

/** The device's text-to-speech voice. */
interface Voice {
    var slow: Boolean
    fun say(text: String)
    fun stop()
    /** Stops and lets the voice go, when the app closes. */
    fun close()
}

/**
 * A small key/value store, the shape of Android's SharedPreferences: the progress keys in data/Store.kt are read and
 * written through it unchanged.
 */
interface Prefs {
    fun getInt(key: String, default: Int): Int
    fun getString(key: String, default: String?): String?
    fun getBoolean(key: String, default: Boolean): Boolean
    fun getStringSet(key: String, default: Set<String>?): Set<String>?
    fun edit(): Editor

    interface Editor {
        fun putInt(key: String, value: Int): Editor
        /** A null [value] removes the key. */
        fun putString(key: String, value: String?): Editor
        fun putBoolean(key: String, value: Boolean): Editor
        fun putStringSet(key: String, value: Set<String>?): Editor
        fun clear(): Editor
        /** Writes the changes before returning. */
        fun commit(): Boolean
    }
}

/** The [Host] for the screens. */
val LocalHost = staticCompositionLocalOf<Host> { error("No Host: provide one with LocalHost provides …") }

/** NavGurukul's sister apps: Ella for speaking practice, Word Power for vocabulary. */
enum class Sister(val pkg: String, val title: String, val pitch: String, val emoji: String) {
    ELLA("org.navgurukul.ellatutor", "Ella", "Practise speaking English with a free AI partner", "🗣️"),
    WORD_POWER("org.navgurukul.wordpower", "Word Power", "Learn 2,300+ English words with meanings in your language", "📖"),
}

const val PRIVACY_URL = "https://abhishekgupta92.github.io/grammar-power/privacy.html"

/** For blocking work such as downloads. */
internal expect val ioDispatcher: CoroutineDispatcher
