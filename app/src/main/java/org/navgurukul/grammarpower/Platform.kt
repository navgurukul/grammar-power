package org.navgurukul.grammarpower

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerParameters
import com.google.android.play.core.review.ReviewManagerFactory
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.navgurukul.grammarpower.domain.DAY_MS
import org.navgurukul.grammarpower.domain.Days
import org.navgurukul.grammarpower.domain.Growth
import org.navgurukul.grammarpower.domain.NudgeFacts
import org.navgurukul.grammarpower.domain.Nudges
import org.navgurukul.grammarpower.domain.Practice
import org.navgurukul.grammarpower.domain.Share
import org.navgurukul.grammarpower.voice.NavVoice
import org.navgurukul.voice.SharedVoice
import org.navgurukul.grammarpower.voice.SpeechText
import java.io.File
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

object Links {
    fun installed(ctx: Context, s: Sister) = ctx.packageManager.getLaunchIntentForPackage(s.pkg) != null

    /** Opens the sister app if it is installed, or its Play Store page if not (crediting Grammar Power). */
    fun open(ctx: Context, s: Sister) {
        Analytics.event("sister_open", "app" to s.name.lowercase(), "installed" to installed(ctx, s))
        ctx.packageManager.getLaunchIntentForPackage(s.pkg)?.let { launch ->
            if (runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
        store(ctx, s.pkg, "grammar_power")
    }

    /**
     * Opens the sister app at [uri] when the installed version answers that link ([deep] then), else just the app
     * ("app"), else its Play Store page ("store"), crediting Grammar Power.
     */
    /** Whether the installed sister app opens [uri] (versions before that link don't). */
    fun answers(ctx: Context, s: Sister, uri: String): Boolean =
        Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(s.pkg).resolveActivity(ctx.packageManager) != null

    fun openAt(ctx: Context, s: Sister, uri: String?, deep: String): String {
        if (uri != null) {
            val link = Intent(Intent.ACTION_VIEW, Uri.parse(uri)).setPackage(s.pkg).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (link.resolveActivity(ctx.packageManager) != null && runCatching { ctx.startActivity(link) }.isSuccess) return deep
        }
        ctx.packageManager.getLaunchIntentForPackage(s.pkg)?.let { launch ->
            if (runCatching { ctx.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return "app"
        }
        store(ctx, s.pkg, "grammar_power")
        return "store"
    }

    fun store(ctx: Context, pkg: String = Growth.APP_ID, campaign: String? = null) {
        val ref = campaign?.let { "&referrer=utm_source%3D$it%26utm_medium%3Dapp" }.orEmpty()
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg$ref")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { ctx.startActivity(market) }.isFailure) web(ctx, "https://play.google.com/store/apps/details?id=$pkg$ref")
    }

    fun web(ctx: Context, url: String) {
        runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    fun email(ctx: Context, version: String) {
        val i = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).putExtra(Intent.EXTRA_EMAIL, arrayOf(org.navgurukul.grammarpower.ui.Feedback.ADDRESS))
            .putExtra(Intent.EXTRA_SUBJECT, "Grammar Power $version feedback").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { ctx.startActivity(i) }
    }
}

/**
 * Reads English aloud. By default with NavGurukul's own voice ([NavVoice], offline; it comes from Play, or from
 * another NavGurukul app on the phone that has it); with the phone's own voice when the learner picks Indian or British English, while NavGurukul's voice is
 * still downloading, or if it can't run on this phone.
 */
class Speaker(ctx: Context) : TextToSpeech.OnInitListener, Voice, AccentVoice {
    private val app = ctx.applicationContext
    private val tts = TextToSpeech(app, this)
    private val own = NavVoice(app)
    // Its own small file: the "progress" file's keys stay as they are.
    private val prefs = app.getSharedPreferences("voice", Context.MODE_PRIVATE)
    private var ready = false
    private var indianSet = false
    private var indianWasReady = false
    override var slow: Boolean = false
        set(v) { field = v; if (ready) tts.setSpeechRate(rate()) }

    // A pick made in the earlier Voice setting ("british" true or false) is kept; everyone else starts with NavGurukul's voice.
    override var pick: VoicePick = runCatching { VoicePick.valueOf(prefs.getString("pick", null)!!) }.getOrElse {
        when {
            !prefs.contains("british") -> VoicePick.NAVGURUKUL
            prefs.getBoolean("british", false) -> VoicePick.BRITISH
            else -> VoicePick.INDIAN
        }
    }
        set(v) {
            field = v
            prefs.edit().putString("pick", v.name).apply()
            if (v == VoicePick.NAVGURUKUL) own.start()
            if (ready) applyLanguage()
        }

    init { if (pick == VoicePick.NAVGURUKUL) own.start() }

    private val british get() = pick == VoicePick.BRITISH

    private fun rate() = if (slow) 0.65f else 0.9f

    private fun indianStatus() = runCatching { tts.isLanguageAvailable(INDIA) }.getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)

    /** Indian English unless the learner picked British, or the device has no Indian voice (as since 1.0.0). */
    private fun applyLanguage() {
        indianSet = !british && indianStatus() >= TextToSpeech.LANG_AVAILABLE
        runCatching { tts.language = if (indianSet) INDIA else Locale.UK }
    }

    override fun onInit(status: Int) {
        if (status != TextToSpeech.SUCCESS) return
        applyLanguage()
        tts.setSpeechRate(rate())
        ready = true
    }

    override fun ownVoice(): OwnVoice = when (own.state) {
        SharedVoice.State.READY -> OwnVoice.READY
        SharedVoice.State.DOWNLOADING -> OwnVoice.DOWNLOADING
        SharedVoice.State.MISSING -> OwnVoice.MISSING
    }

    override fun hasIndian(): Boolean {
        if (!ready) return true // Not known yet: say nothing.
        // Some engines list the language before its voice is downloaded: then its voices say "not installed".
        val voices = runCatching { tts.voices }.getOrNull().orEmpty().filter { it.locale.language == "en" && it.locale.country == "IN" }
        val downloaded = voices.isEmpty() || voices.any { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty() }
        val ok = indianStatus() >= TextToSpeech.LANG_COUNTRY_AVAILABLE && downloaded
        // Just downloaded from the voices screen: set the language again so the engine starts using it.
        if (ok && !indianWasReady && !british) applyLanguage()
        indianWasReady = ok
        return ok
    }

    override fun getIndian() {
        val install = Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val settings = Intent("com.android.settings.TTS_SETTINGS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching { app.startActivity(install) }.onFailure { runCatching { app.startActivity(settings) } }
    }

    companion object {
        private val INDIA = Locale("en", "IN")

        /**
         * Whether NavGurukul's voice also reads a line of [LONE_WORD_MAX] words or fewer. Off: on the laptop check
         * (28.12) a lone word in this voice was heard right too rarely (the voice learned from whole sentences), so
         * the phone's voice reads those. Grammar Power reads sentences (three words or more) today; this is a guard.
         */
        const val NAV_VOICE_FOR_LONE_WORDS = false
        const val LONE_WORD_MAX = 2
    }

    override fun say(text: String) {
        if (pick == VoicePick.NAVGURUKUL && (NAV_VOICE_FOR_LONE_WORDS || SpeechText.words(text) > LONE_WORD_MAX)) {
            if (ready) tts.stop()
            val line = SpeechText.forVoice(text)
            if (own.say(line, if (slow) 0.8f else 1.0f) { phone(text) }) return
        }
        phone(text)
    }

    private fun phone(text: String) {
        if (!ready) return
        own.stop()
        tts.speak(text.replace("___", "blank"), TextToSpeech.QUEUE_FLUSH, null, "gp")
    }

    override fun stop() { own.stop(); if (ready) tts.stop() }

    override fun close() { own.close(); runCatching { tts.stop(); tts.shutdown() } }
}

/** Speaking questions use the phone's own speech recogniser (usually Google's), through its standard screen. */
object Listen {
    fun intent(prompt: String): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-IN")
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)

    fun available(ctx: Context): Boolean =
        runCatching { ctx.packageManager.queryIntentActivities(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH), 0).isNotEmpty() }.getOrDefault(false)

    fun results(data: Intent?): List<String> = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).orEmpty()
}

/**
 * Anonymous usage analytics (Google Analytics for Firebase), set up the same way as in Word Power and Kagaz.
 *
 * Privacy rules for this file:
 *  - Never log what a learner typed or said, or which questions they got wrong.
 *  - Only counts and coarse categories (e.g. "lesson=articles", "percent=80", "source=push").
 *  - Advertising ID, Android ID and ad personalisation are disabled in the manifest.
 *  - Learners can switch collection off in Settings.
 *
 * Firebase records where each install came from (Play search, a campaign, or a link with utm_ tags)
 * on its first_open event, using Play's install referrer. Without google-services.json every call is a no-op.
 */
object Analytics {
    private const val PREFS = "analytics"
    private var fa: FirebaseAnalytics? = null

    fun init(ctx: Context) {
        if (fa != null) return
        if (!Push.available(ctx)) return
        fa = runCatching { FirebaseAnalytics.getInstance(ctx.applicationContext) }.getOrNull()
        fa?.setAnalyticsCollectionEnabled(enabled(ctx))
    }

    fun enabled(ctx: Context): Boolean = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on", true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on", on).apply()
        init(ctx)
        fa?.setAnalyticsCollectionEnabled(on)
    }

    fun screen(name: String) = event(FirebaseAnalytics.Event.SCREEN_VIEW, FirebaseAnalytics.Param.SCREEN_NAME to name)

    fun property(name: String, value: String?) { runCatching { fa?.setUserProperty(name, value?.take(36)) } }

    fun event(name: String, vararg params: Pair<String, Any>) {
        val f = fa ?: return
        val b = Bundle()
        params.forEach { (k, v) ->
            when (v) {
                is Int -> b.putLong(k, v.toLong())
                is Long -> b.putLong(k, v)
                is Boolean -> b.putString(k, v.toString())
                else -> b.putString(k, v.toString().take(100))
            }
        }
        runCatching { f.logEvent(name, b) }
    }

    /** For background code (alarm, push), which may run before the app has opened. */
    fun event(ctx: Context, name: String, vararg params: Pair<String, Any>) { init(ctx); event(name, *params) }
}

/**
 * Firebase Cloud Messaging, as a wake-up call for the daily reminder.
 *
 * Grammar Power has its own Firebase project (grammar-power). Its scheduled job (.github/workflows/daily-reminders.yml)
 * sends a data-only message to "remind-HHMM" every half-hour. The message carries no text: the phone picks its own
 * reminder and skips days already practised, as when the local alarm fires. Up to 1.2.5 the app was in Word Power's
 * project (word-power-6d802), so the saved topic is kept per project: after the move the phone joins its topic again.
 */
object Push {
    private const val PREFIX = "remind-"

    fun available(ctx: Context): Boolean = runCatching { FirebaseApp.getApps(ctx).isNotEmpty() }.getOrDefault(false)

    /** The topic for a reminder at local [hour], in the UTC half-hour at or just after it. */
    fun topic(hour: Int, now: Long, zone: TimeZone = TimeZone.getDefault()): String {
        val c = Calendar.getInstance(zone).apply {
            timeInMillis = now; set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val utcMin = Math.floorMod(c.timeInMillis / 60_000L, 24 * 60L).toInt()
        val slot = ((utcMin + 29) / 30 * 30) % (24 * 60)
        return PREFIX + "%02d%02d".format(slot / 60, slot % 60)
    }

    fun sync(ctx: Context, on: Boolean, hour: Int) {
        if (!available(ctx)) return
        val prefs = ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE)
        val key = topicKey()
        val old = prefs.getString(key, null)
        val want = if (on) topic(hour, System.currentTimeMillis()) else null
        if (old == want) return
        val fm = runCatching { FirebaseMessaging.getInstance() }.getOrNull() ?: return
        if (old != null) fm.unsubscribeFromTopic(old)
        if (want == null) { prefs.edit().remove(key).apply(); return }
        fm.subscribeToTopic(want).addOnSuccessListener { prefs.edit().putString(key, want).apply() }
    }

    fun forget(ctx: Context) { ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE).edit().remove(topicKey()).apply() }

    /** Topics belong to a Firebase project, so the joined topic is saved per project. */
    private fun topicKey(): String =
        "topic@" + (runCatching { FirebaseApp.getInstance().options.projectId }.getOrNull() ?: "")
}

class PushService : FirebaseMessagingService() {
    override fun onMessageReceived(message: RemoteMessage) {
        if (message.data["type"] == "daily") Reminders.maybeShow(applicationContext, "push")
    }

    override fun onNewToken(token: String) {
        Push.forget(applicationContext)
        Reminders.rearm(applicationContext)
    }
}

/**
 * A daily nudge at the learner's chosen hour (7 PM unless changed), skipped on days they have already practised.
 * Three things fire it, so it still arrives on phones that kill background apps: a Firebase push at the
 * reminder time ([Push]), an exact alarm set again every time it fires or the app opens, and a WorkManager check
 * every few hours that shows a reminder the alarm missed. It shows at most once a day.
 */
object Reminders {
    private const val CHANNEL = "daily"
    const val OPENED_FROM = "reminder_source"
    private const val REQ = 41
    private const val WORK = "daily-reminder-check"
    private const val LATE_MS = 5 * 60 * 60 * 1000L

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("reminders", Context.MODE_PRIVATE)

    fun canNotify(ctx: Context): Boolean =
        (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            NotificationManagerCompat.from(ctx).areNotificationsEnabled()

    private fun pending(ctx: Context): PendingIntent = PendingIntent.getBroadcast(
        ctx, REQ, Intent(ctx, ReminderReceiver::class.java).setAction(ReminderReceiver.FIRE),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    fun todayAt(hour: Int, now: Long): Long = Calendar.getInstance().apply {
        timeInMillis = now; set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    fun nextAt(hour: Int, now: Long): Long = todayAt(hour, now).let { if (it <= now) it + DAY_MS else it }

    fun inWindow(hour: Int, now: Long): Boolean {
        val start = todayAt(hour, now)
        val lastCall = todayAt(23, now) + 30 * 60 * 1000L
        return now >= start && now <= minOf(start + LATE_MS, maxOf(lastCall, start + 30 * 60 * 1000L))
    }

    fun schedule(ctx: Context, on: Boolean, hour: Int) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        am.cancel(pending(ctx))
        val wm = runCatching { WorkManager.getInstance(ctx) }.getOrNull()
        Push.sync(ctx, on, hour)
        if (!on) { wm?.cancelUniqueWork(WORK); return }
        val at = nextAt(hour, System.currentTimeMillis())
        val exact = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
        runCatching {
            if (exact) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx))
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx))
        }.onFailure { am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx)) }
        wm?.enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, PeriodicWorkRequestBuilder<ReminderWorker>(3, TimeUnit.HOURS).build())
    }

    fun rearm(ctx: Context) {
        val p = progressStore(ctx).load()
        schedule(ctx, p.reminderOn && p.onboarded, p.reminderHour)
    }

    fun maybeShow(ctx: Context, source: String) {
        val p = progressStore(ctx).load()
        if (!p.reminderOn || !p.onboarded) return
        val now = System.currentTimeMillis()
        val today = Days.key(now)
        if (source != "alarm" && !inWindow(p.reminderHour, now)) return
        if (prefs(ctx).getString("shownOn", null) == today) return
        if (p.lastDay == today) return // already practised today
        if (show(ctx, now, source)) prefs(ctx).edit().putString("shownOn", today).apply()
    }

    /** Builds the next message in the rotation and posts it. Returns false if notifications are off. */
    fun show(ctx: Context, now: Long = System.currentTimeMillis(), source: String = "test"): Boolean {
        if (!canNotify(ctx)) { Analytics.event(ctx, "reminder_blocked", "source" to source); return false }
        val p = progressStore(ctx).load()
        val course = runCatching { App.repo(ctx).course() }.getOrNull()
        val next = course?.let { Practice.nextTopic(it, p) }
        val lang = org.navgurukul.grammarpower.data.Language.fromCode(p.language) ?: org.navgurukul.grammarpower.data.Language.ENGLISH
        val facts = NudgeFacts(
            streak = Practice.liveStreak(p, Days.key(now), Days.key(now - DAY_MS)),
            mistakes = p.mistakes.size,
            nextLesson = next?.let { it.titleIn(lang)?.takeIf { lang == org.navgurukul.grammarpower.data.Language.HINGLISH } ?: it.title },
            lessonsDone = p.lessonsDone,
        )
        val rp = prefs(ctx)
        val (nudge, pos) = Nudges.pick(rp.getInt("next", 0), facts)
        rp.edit().putInt("next", pos).apply()
        Analytics.event(ctx, "reminder_shown", "source" to source, "streak" to facts.streak)

        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Daily reminder", NotificationManager.IMPORTANCE_DEFAULT))
        val open = PendingIntent.getActivity(
            ctx, 0,
            Intent(ctx, MainActivity::class.java).putExtra(OPENED_FROM, source).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_notify)
            .setColor(0xFF4338CA.toInt())
            .setContentTitle(nudge.title).setContentText(nudge.body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(nudge.body))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(open).setAutoCancel(true)
            .build()
        return runCatching { NotificationManagerCompat.from(ctx).notify(1, n) }.isSuccess
    }

    fun openSettings(ctx: Context) {
        val i = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (runCatching { ctx.startActivity(i) }.isFailure) {
            runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.action) {
            // Tomorrow's alarm first: it must be set even if the lessons can't be read or Android stops the app midway.
            FIRE -> { Reminders.rearm(ctx); showInBackground(ctx.applicationContext) }
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED -> Reminders.rearm(ctx)
        }
    }

    /**
     * The reminder names the next lesson, so it may read every lesson: too slow for the main thread, where this runs.
     * [goAsync] keeps the app alive meanwhile, but Android expects an answer within 10 seconds. After [LIMIT_MS] the
     * work goes on without that promise, and if it is cut off, [ReminderWorker] shows the reminder later.
     */
    private fun showInBackground(ctx: Context) {
        val alarm: PendingResult? = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            val work = launch { Reminders.maybeShow(ctx, "alarm") }
            try { withTimeoutOrNull(LIMIT_MS) { work.join() } } finally { alarm?.finish() }
        }
    }

    companion object {
        const val FIRE = "org.navgurukul.grammarpower.REMIND"
        private const val LIMIT_MS = 9_000L
    }
}

/** The backup check: shows a reminder the alarm missed, and sets the alarm again in case the phone cleared it. */
class ReminderWorker(ctx: Context, params: WorkerParameters) : Worker(ctx, params) {
    override fun doWork(): Result {
        Reminders.maybeShow(applicationContext, "backup")
        Reminders.rearm(applicationContext)
        return Result.success()
    }
}

/** Shares a picture card plus a text with a Play link, through Android's share sheet. */
object Sharer {
    const val W = 1080
    const val H = 1350

    fun share(ctx: Context, s: Share): Boolean {
        Analytics.event("share", "content_type" to s.kind)
        val uri = runCatching { saveCard(ctx, s) }.getOrNull()
        val send = Intent(Intent.ACTION_SEND).apply {
            putExtra(Intent.EXTRA_TEXT, s.text)
            if (uri != null) {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri("", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } else type = "text/plain"
        }
        return runCatching { ctx.startActivity(Intent.createChooser(send, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess
    }

    private fun saveCard(ctx: Context, s: Share): Uri {
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val f = File(dir, "grammarpower-${s.kind}-${System.currentTimeMillis()}.png")
        val bmp = render(ctx, s)
        f.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return FileProvider.getUriForFile(ctx, "${ctx.packageName}.share", f)
    }

    fun render(ctx: Context, s: Share): Bitmap {
        val bmp = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val indigo = 0xFF4338CA.toInt(); val deep = 0xFF2E2596.toInt()
        val orange = 0xFFF57C00.toInt(); val ink = 0xFF1B1A2E.toInt(); val muted = 0xFF686783.toInt()
        c.drawPaint(Paint().apply { shader = LinearGradient(0f, 0f, W.toFloat(), H.toFloat(), indigo, deep, Shader.TileMode.CLAMP) })
        val panel = RectF(70f, 150f, W - 70f, H - 230f)
        c.drawRoundRect(panel, 64f, 64f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
        c.drawText(s.emoji, W / 2f, panel.top + 300f, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { textSize = 200f; textAlign = Paint.Align.CENTER })
        var y = panel.top + 380f
        y += block(c, s.title, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = ink; textSize = if (s.title.length > 24) 60f else 88f; typeface = Typeface.DEFAULT_BOLD }, y, 5)
        y += 24f
        block(c, s.subtitle, TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 46f }, y, 2)
        val pill = RectF(panel.left + 90f, panel.bottom - 160f, panel.right - 90f, panel.bottom - 60f)
        c.drawRoundRect(pill, 50f, 50f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = orange })
        c.drawText("Learn English grammar with me", W / 2f, pill.centerY() + 16f,
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 44f; typeface = Typeface.DEFAULT_BOLD; textAlign = Paint.Align.CENTER })
        val icon = ContextCompat.getDrawable(ctx, R.mipmap.ic_launcher)
        val size = 120
        val footY = H - 175
        val name = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt(); textSize = 62f; typeface = Typeface.DEFAULT_BOLD }
        val tag = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE0DDFF.toInt(); textSize = 38f }
        val textW = maxOf(name.measureText("Grammar Power"), tag.measureText("Free on Google Play · No ads"))
        val startX = ((W - size - 32 - textW) / 2f).toInt()
        icon?.setBounds(startX, footY, startX + size, footY + size); icon?.draw(c)
        c.drawText("Grammar Power", startX + size + 32f, footY + 58f, name)
        c.drawText("Free on Google Play · No ads", startX + size + 32f, footY + 106f, tag)
        return bmp
    }

    private fun block(c: Canvas, text: String, p: TextPaint, top: Float, maxLines: Int): Float {
        val width = W - 260
        val l = StaticLayout.Builder.obtain(text, 0, text.length, p, width)
            .setAlignment(Layout.Alignment.ALIGN_CENTER).setMaxLines(maxLines).setEllipsize(android.text.TextUtils.TruncateAt.END).build()
        c.save(); c.translate(130f, top); l.draw(c); c.restore()
        return l.height.toFloat()
    }
}

/** Play Store rating: the in-app review sheet. Play decides whether it actually appears. */
object Rating {
    fun askInApp(activity: Activity, done: () -> Unit = {}) {
        val mgr = ReviewManagerFactory.create(activity)
        mgr.requestReviewFlow().addOnCompleteListener { req ->
            if (req.isSuccessful) mgr.launchReviewFlow(activity, req.result).addOnCompleteListener { done() } else done()
        }
    }
}
