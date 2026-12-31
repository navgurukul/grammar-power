package org.navgurukul.grammarpower

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import org.navgurukul.grammarpower.data.ContentDir
import org.navgurukul.grammarpower.domain.Share
import java.awt.Desktop
import java.awt.Toolkit
import java.awt.datatransfer.StringSelection
import java.io.File
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder

/**
 * Grammar Power on a computer (Windows first; Linux later from the same code).
 *
 * - Progress: a properties file in [dataDir] (%APPDATA%\GrammarPower on Windows).
 * - Lessons: only the ones inside the app (copied from the Android app's assets at build time); never downloaded.
 * - Voice: Windows' offline voice ([WindowsVoice]). No speech input, reminders, store or sister apps: the screens
 *   hide what needs them.
 * - Usage stats: Grammar Power's Google Analytics property, through [DesktopAnalytics]: queued on disk while the
 *   laptop is offline and sent when it is online. Settings has the usual switch.
 * - Share copies the text; the screen says "Copied".
 * - Updates: at launch the app reads [UPDATE_URL] and Home offers a newer version if there is one, except in the
 *   all-users install that IT pushes (RMS on Sama laptops) and the Microsoft Store copy: IT and the Store update those.
 */
class DesktopHost(
    override val versionName: String,
    private val dataDir: File = defaultDataDir(),
    private val updateUrl: String = if (isMachineInstall || isStoreInstall) "" else UPDATE_URL,
    gaStream: String = System.getProperty("grammarpower.ga.stream").orEmpty(),
    gaSecret: String = System.getProperty("grammarpower.ga.secret").orEmpty(),
    send: (String, String) -> Boolean = DesktopAnalytics::post,
    startAnalytics: Boolean = true,
) : Host {
    override val hasReminders = false
    override val hasStore = false
    override val hasSisterApps = false
    override val hasAnalytics get() = analytics.configured
    override val shareCopies = true
    override val deviceNoun = "computer"

    override val prefs: Prefs = FilePrefs(File(dataDir, "progress.properties"))

    /**
     * The stats switch and id, in a file of their own (like Android's separate prefs file): "Start over" clears the
     * progress file, and must not switch stats back on for a learner who turned them off.
     */
    private val statsPrefs: Prefs = FilePrefs(File(dataDir, "stats.properties"))

    /** One random id per computer user, so GA counts learners, not starts. Never tied to a person. */
    private val clientId: String by lazy {
        statsPrefs.getString(CLIENT_ID, null) ?: DesktopAnalytics.newId().also { statsPrefs.edit().putString(CLIENT_ID, it).commit() }
    }

    val analytics = DesktopAnalytics(
        dataDir, gaStream, gaSecret,
        distribution = when { isStoreInstall -> "ms_store"; isMachineInstall -> "sama_rms"; else -> "download" },
        os = System.getProperty("os.name").orEmpty().ifBlank { "unknown" },
        version = versionName,
        clientId = { clientId },
        send = send,
        startThread = startAnalytics,
    )

    override val contentDir: ContentDir = FileDir(File(dataDir, "content"))
    override fun bundled(name: String): String? =
        DesktopHost::class.java.getResourceAsStream("/content/$name")?.use { it.readBytes().toString(Charsets.UTF_8) }
    /** Empty: the app never downloads lessons; they update when the app does. */
    override val contentUrl: String = ""

    override val voice: Voice = WindowsVoice()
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

    override fun share(s: Share): Boolean = runCatching {
        Toolkit.getDefaultToolkit().systemClipboard.setContents(StringSelection(s.text), null)
    }.isSuccess

    override fun rateOnStore() {}
    override fun askForReview() {}
    override fun isInstalled(s: Sister) = false
    override fun openSister(s: Sister) {}

    override fun openUrl(url: String) {
        runCatching { if (Desktop.isDesktopSupported()) Desktop.getDesktop().browse(URI(url)) else openWithOs(url) }
            .onFailure { openWithOs(url) }
    }

    @Composable
    override fun rememberFeel(): (Boolean) -> Unit = remember { { _ -> } }
    override fun reducedMotion() = false

    override val deviceLine: String = "Grammar Power $versionName · ${System.getProperty("os.name").orEmpty().ifBlank { "Desktop" }}"

    override fun sendEmail(to: String, subject: String, body: String): Boolean {
        val uri = URI("mailto:$to?subject=${encode(subject)}&body=${encode(body)}")
        return runCatching {
            val d = Desktop.getDesktop()
            if (d.isSupported(Desktop.Action.MAIL)) d.mail(uri) else d.browse(uri)
        }.isSuccess || openWithOs(uri.toString())
    }

    override fun fontLicence(): String =
        DesktopHost::class.java.getResourceAsStream("/licences/baloo2-ofl.txt")?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()

    override fun fetchUpdateInfo(): String? {
        if (updateUrl.isBlank()) return null
        return runCatching { get(updateUrl) }.getOrNull()
    }

    /** One short GET (4 s timeouts, redirects followed by hand); null unless the answer is 200. */
    private fun get(url: String): String? {
        var target = URL(url)
        repeat(5) {
            val c = target.openConnection() as HttpURLConnection
            c.connectTimeout = 4_000; c.readTimeout = 4_000
            c.instanceFollowRedirects = false
            c.setRequestProperty("Accept", "application/json")
            c.setRequestProperty("User-Agent", "GrammarPower/$versionName")
            try {
                when (c.responseCode) {
                    in 300..399 -> target = URL(target, c.getHeaderField("Location") ?: return null)
                    200 -> return c.inputStream.use { it.readNBytes(64 * 1024).toString(Charsets.UTF_8) }
                    else -> return null
                }
            } finally { c.disconnect() }
        }
        return null
    }

    override fun event(name: String, vararg params: Pair<String, Any>) {
        // analytics_off goes from setAnalyticsEnabled(false), straight to GA, not through the queue it empties.
        if (analyticsEnabled() && name != DesktopAnalytics.OFF_EVENT) analytics.event(name, params.toList())
    }
    /** The same event as Android's screen_view, so phones and computers line up in the reports. */
    override fun screen(name: String) = event("screen_view", "screen_name" to name)
    override fun property(name: String, value: String?) = analytics.property(name, value)
    override fun analyticsEnabled() = statsPrefs.getBoolean(ANALYTICS, true)
    override fun setAnalyticsEnabled(on: Boolean) {
        statsPrefs.edit().putBoolean(ANALYTICS, on).commit()
        if (!on) analytics.optOut()
    }

    companion object {
        private const val ANALYTICS = "desktopAnalyticsOn"
        private const val CLIENT_ID = "desktopAnalyticsId"

        /** The all-users install that IT tools push (built with -PmachineInstall=true). */
        val isMachineInstall: Boolean = System.getProperty("grammarpower.install") == "machine"

        /** Installed from the Microsoft Store (the MSIX, built with -PstoreBuild=true). The Store updates it. */
        val isStoreInstall: Boolean = System.getProperty("grammarpower.install") == "store"

        /**
         * Where the newest release's latest.json is published (see .github/workflows/desktop.yml). Where the Windows
         * downloads live is still being decided: change only this line when it is.
         */
        const val UPDATE_URL = "https://github.com/navgurukul/grammar-power-desktop/releases/latest/download/latest.json"

        /** %APPDATA%\GrammarPower on Windows; $XDG_DATA_HOME/GrammarPower or ~/.local/share/GrammarPower elsewhere. */
        fun defaultDataDir(): File {
            val windows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
            val appData = System.getenv("APPDATA")
            val base = when {
                windows && !appData.isNullOrBlank() -> File(appData)
                !System.getenv("XDG_DATA_HOME").isNullOrBlank() -> File(System.getenv("XDG_DATA_HOME"))
                else -> File(System.getProperty("user.home"), ".local/share")
            }
            return File(base, "GrammarPower")
        }

        private fun encode(s: String) = URLEncoder.encode(s, Charsets.UTF_8).replace("+", "%20")

        /** The last resort for links when java.awt.Desktop can't: Windows' own "start", or xdg-open. */
        private fun openWithOs(url: String): Boolean = runCatching {
            val windows = System.getProperty("os.name").orEmpty().startsWith("Windows", ignoreCase = true)
            val cmd = if (windows) listOf("rundll32", "url.dll,FileProtocolHandler", url) else listOf("xdg-open", url)
            ProcessBuilder(cmd).start()
            true
        }.getOrDefault(false)
    }
}
