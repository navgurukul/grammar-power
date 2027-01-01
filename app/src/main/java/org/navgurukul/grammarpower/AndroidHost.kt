package org.navgurukul.grammarpower

import android.Manifest
import android.app.Activity
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalView
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.data.Store
import org.navgurukul.grammarpower.domain.CrossApps
import org.navgurukul.grammarpower.domain.Share
import java.io.File
import java.io.IOException
import java.lang.ref.WeakReference

/** SharedPreferences as the shared code's [Prefs]: the same file, keys and encodings as before. */
class SharedPrefs(private val p: SharedPreferences) : Prefs {
    override fun getInt(key: String, default: Int) = p.getInt(key, default)
    override fun getString(key: String, default: String?): String? = p.getString(key, default)
    override fun getBoolean(key: String, default: Boolean) = p.getBoolean(key, default)
    override fun getStringSet(key: String, default: Set<String>?): Set<String>? = p.getStringSet(key, default)
    override fun edit(): Prefs.Editor = Editor(p.edit())

    private class Editor(private val e: SharedPreferences.Editor) : Prefs.Editor {
        override fun putInt(key: String, value: Int) = apply { e.putInt(key, value) }
        override fun putString(key: String, value: String?) = apply { e.putString(key, value) }
        override fun putBoolean(key: String, value: Boolean) = apply { e.putBoolean(key, value) }
        override fun putStringSet(key: String, value: Set<String>?) = apply { e.putStringSet(key, value) }
        override fun clear() = apply { e.clear() }
        override fun commit() = e.commit() // synchronous: the reminder receiver may read it straight after
    }
}

/** The learner's progress: the private preferences file "progress", as in every version so far. */
fun progressPrefs(ctx: Context): Prefs = SharedPrefs(ctx.applicationContext.getSharedPreferences("progress", Context.MODE_PRIVATE))

fun progressStore(ctx: Context) = Store(progressPrefs(ctx))

/** One shared content store for the app and its background reminder code. */
object App {
    @Volatile private var repo: ContentRepo? = null

    fun contentDir(ctx: Context) = FileDir(File(ctx.applicationContext.filesDir, "content"))

    /** Null only if there is no such file. Running out of memory while reading one is passed on ([ContentRepo.course] handles it). */
    fun bundled(ctx: Context, name: String): String? =
        try { ctx.applicationContext.assets.open("content/$name").use { it.readBytes() }.decodeToString() } catch (e: IOException) { null }

    fun repo(ctx: Context): ContentRepo = repo ?: synchronized(this) {
        repo ?: ContentRepo(contentDir(ctx), bundled = { bundled(ctx, it) }, indexUrl = BuildConfig.CONTENT_URL).also { repo = it }
    }
}

/** The activity on screen, for the Play review sheet, which needs one. */
object Foreground { var activity: WeakReference<Activity>? = null }

/** Grammar Power on Android: what the shared app needs from the phone, wrapping Platform.kt. */
class AndroidHost(private val app: Application) : Host {
    init { Analytics.init(app) }

    override val versionName: String = BuildConfig.VERSION_NAME

    override val prefs: Prefs = progressPrefs(app)

    override val contentDir = App.contentDir(app)
    override fun bundled(name: String): String? = App.bundled(app, name)
    override val contentUrl: String = BuildConfig.CONTENT_URL

    override val voice: Voice = Speaker(app)
    override val canListen: Boolean = Listen.available(app)

    @Composable
    override fun rememberListener(onHeard: (List<String>) -> Unit, onFail: () -> Unit): (String) -> Unit {
        val heard by rememberUpdatedState(onHeard)
        val fail by rememberUpdatedState(onFail)
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            if (r.resultCode == Activity.RESULT_OK) Listen.results(r.data).takeIf { it.isNotEmpty() }?.let(heard)
        }
        return { prompt -> runCatching { launcher.launch(Listen.intent(prompt)) }.onFailure { fail() } }
    }

    override fun scheduleReminder(on: Boolean, hour: Int) = Reminders.schedule(app, on, hour)
    override fun rearmReminder() = Reminders.rearm(app)
    override fun sendTestReminder(): Boolean = Reminders.show(app, source = "test")
    override fun canNotify(): Boolean = Reminders.canNotify(app)
    override fun openNotificationSettings() = Reminders.openSettings(app)

    @Composable
    override fun rememberNotificationAsk(onAnswer: (Boolean) -> Unit): () -> Unit {
        val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission(), onAnswer)
        return { if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    override fun share(s: Share): Boolean = Sharer.share(app, s)
    override fun rateOnStore() = Links.store(app)
    override fun askForReview() { Foreground.activity?.get()?.let { Rating.askInApp(it) } }
    override fun isInstalled(s: Sister): Boolean = Links.installed(app, s)
    override fun openSister(s: Sister) = Links.open(app, s)
    override fun openElla(words: List<String>, lesson: String?, lang: String?): String =
        Links.openAt(app, Sister.ELLA, if (words.isEmpty()) null else CrossApps.ellaUri(words, lesson, lang), "lesson")
    override fun ellaTakesLessons(): Boolean = Links.answers(app, Sister.ELLA, CrossApps.ellaUri(listOf("a"), null, null))
    override fun openWordPower(uri: String?): String = Links.openAt(app, Sister.WORD_POWER, uri, "topic")
    override fun openUrl(url: String) = Links.web(app, url)

    @Composable
    override fun rememberFeel(): (Boolean) -> Unit {
        val view = LocalView.current
        return remember(view) { { right -> view.feel(right) } }
    }

    override fun reducedMotion(): Boolean =
        Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    override val deviceLine: String =
        "Grammar Power ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE}) · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}"

    override fun sendEmail(to: String, subject: String, body: String): Boolean {
        // Some mail apps read the mailto: query, others the extras, so set both.
        val uri = Uri.parse("mailto:$to?subject=${Uri.encode(subject)}&body=${Uri.encode(body)}")
        val intent = Intent(Intent.ACTION_SENDTO, uri)
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, body)
        return try {
            app.startActivity(Intent.createChooser(intent, "Send feedback with").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            false
        }
    }

    override fun fontLicence(): String = app.assets.open("licences/baloo2-ofl.txt").bufferedReader().use { it.readText() }
    override fun licence(name: String): String =
        runCatching { app.assets.open("licences/$name.txt").bufferedReader().use { it.readText() } }.getOrDefault("")

    override fun event(name: String, vararg params: Pair<String, Any>) = Analytics.event(name, *params)
    override fun screen(name: String) = Analytics.screen(name)
    override fun property(name: String, value: String?) = Analytics.property(name, value)
    override fun analyticsEnabled(): Boolean = Analytics.enabled(app)
    override fun setAnalyticsEnabled(on: Boolean) = Analytics.setEnabled(app, on)
}

/** A short buzz: a firm one for a right answer, a soft one for a wrong one. No permission needed. */
fun View.feel(right: Boolean) {
    val type = when {
        Build.VERSION.SDK_INT >= 30 -> if (right) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.REJECT
        else -> if (right) HapticFeedbackConstants.VIRTUAL_KEY else HapticFeedbackConstants.KEYBOARD_TAP
    }
    performHapticFeedback(type)
}
