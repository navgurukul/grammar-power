package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** Usage stats on a computer: queued on disk while the laptop is offline, sent when it is online. */
class DesktopAnalyticsTest {
    @get:Rule val tmp = TemporaryFolder()

    /** Where the stats go while [online] is true. */
    private class Net { var online = false; val sent = mutableListOf<Pair<String, String>>() }

    private fun host(dir: File, net: Net, secret: String = "s3") = DesktopHost("1.2.7", dataDir = dir, updateUrl = "",
        gaStream = "G-TEST123", gaSecret = secret,
        send = { url, body -> if (net.online) { net.sent += url to body; true } else false }, startAnalytics = false)

    @Test fun statsWaitOnDiskWhileOfflineAndGoWhenOnline() {
        val dir = tmp.newFolder()
        val net = Net()
        val h = host(dir, net)
        assertTrue(h.hasAnalytics)
        repeat(30) { h.event("lesson_done", "lesson" to "l1", "score" to 4) }
        h.screen("home")
        assertEquals(0, h.analytics.flush()) // offline: nothing sent, nothing lost
        assertTrue(File(dir, "analytics-queue.txt").isFile)
        // The app closes and opens again later, online: the same queue goes, in batches of 25.
        net.online = true
        assertEquals(31, host(dir, net).analytics.flush())
        assertFalse(File(dir, "analytics-queue.txt").exists())
        assertEquals(2, net.sent.size)
        val (url, body) = net.sent[0]
        assertTrue(url, url.contains("measurement_id=G-TEST123") && url.contains("api_secret=s3"))
        assertTrue(body, Regex("\"client_id\":\"[0-9a-f]{32}\"").containsMatchIn(body))
        assertTrue(body, body.contains("\"app_platform\":{\"value\":\"desktop\"}"))
        assertTrue(body, body.contains("\"distribution\":{\"value\":\"download\"}"))
        assertTrue(body, body.contains("\"name\":\"lesson_done\",\"params\":{\"lesson\":\"l1\",\"score\":4,\"platform\":\"desktop\""))
        assertEquals(25, Regex("\"name\":").findAll(body).count())
        assertTrue(net.sent[1].second.contains("\"name\":\"screen_view\",\"params\":{\"screen_name\":\"home\""))
        // The id stays the same from one start to the next.
        val id = Regex("client_id\":\"(\\w+)").find(body)!!.groupValues[1]
        assertTrue(net.sent[1].second.contains(id))
    }

    @Test fun oldEventsGoWithoutTheirTimeAndSayHowLate() {
        var now = 1_800_000_000_000L
        val a = DesktopAnalytics(tmp.newFolder(), "G-TEST123", "s", "sama_rms", "windows", "1.2.7", { "id" },
            send = { _, _ -> true }, now = { now }, startThread = false)
        val body = a.body(listOf(a.line("app_open", emptyList(), now - 5 * 86_400_000L), a.line("app_open", emptyList(), now - 60_000)))
        assertTrue(body, body.contains("\"days_late\":5}}"))
        assertEquals(1, Regex("timestamp_micros").findAll(body).count())
        assertTrue(body, body.contains("\"distribution\":{\"value\":\"sama_rms\"}"))
        // A clock set to the past (flat battery): sent without a time of its own.
        now = 1_500_000_000_000L
        assertFalse(a.body(listOf(a.line("app_open", emptyList(), now - 60_000))).contains("timestamp_micros"))
    }

    @Test fun withoutTheSecretEventsAreKeptForALaterVersionThatHasIt() {
        val dir = tmp.newFolder()
        val net = Net().apply { online = true }
        val noSecret = host(dir, net, secret = "")
        assertTrue(noSecret.hasAnalytics)
        noSecret.event("app_open")
        assertEquals(0, noSecret.analytics.flush())
        assertTrue(net.sent.isEmpty())
        assertEquals(1, host(dir, net).analytics.flush())
        // GA refuses its own names, so they go with a gp_ prefix.
        noSecret.event("session_start")
        host(dir, net).analytics.flush()
        assertTrue(net.sent.last().second.contains("\"name\":\"gp_session_start\""))
    }

    @Test fun switchingStatsOffSendsNothingAndForgetsTheQueue() {
        val dir = tmp.newFolder()
        val net = Net()
        val h = host(dir, net)
        h.event("app_open")
        h.setAnalyticsEnabled(false)
        h.event("lesson_done")
        assertFalse(File(dir, "analytics-queue.txt").exists())
        assertFalse(host(dir, net).analyticsEnabled()) // remembered
        net.online = true
        assertEquals(0, h.analytics.flush())
        assertTrue(net.sent.isEmpty())
    }

    @Test fun startingOverKeepsTheStatsChoice() {
        val dir = tmp.newFolder()
        val net = Net()
        val h = host(dir, net)
        h.setAnalyticsEnabled(false)
        org.navgurukul.grammarpower.data.Store(h.prefs).reset() // Settings > Start over
        assertFalse(h.analyticsEnabled())
        assertFalse(host(dir, net).analyticsEnabled())
    }

    @Test fun noStreamMeansNoStatsAtAll() {
        val h = DesktopHost("1.2.7", dataDir = tmp.newFolder(), updateUrl = "", gaStream = "", gaSecret = "", startAnalytics = false)
        assertFalse(h.hasAnalytics)
    }

    @Test fun switchingStatsOffOnlineSaysSoOnceAndSendsNothingElse() {
        val dir = tmp.newFolder()
        val net = Net().apply { online = true }
        val h = host(dir, net)
        h.event("app_open")
        h.event(DesktopAnalytics.OFF_EVENT) // what AppViewModel.setAnalytics does first, for Android's sake
        h.setAnalyticsEnabled(false)
        assertEquals(1, net.sent.size)
        assertTrue(net.sent[0].second, net.sent[0].second.contains("\"name\":\"analytics_off\""))
        assertEquals(1, Regex("\"name\":").findAll(net.sent[0].second).count())
        assertFalse(File(dir, "analytics-queue.txt").exists())
        assertEquals(0, h.analytics.flush())
    }

    @Test fun aFailedSendKeepsTheRestOfTheQueueWhole() {
        val dir = tmp.newFolder()
        var calls = 0
        val a = DesktopAnalytics(dir, "G-TEST123", "s", "download", "windows", "1.2.7", { "id" },
            send = { _, _ -> ++calls == 1 }, startThread = false)
        repeat(30) { a.event("e$it", emptyList()) }
        assertEquals(25, a.flush())
        val left = File(dir, DesktopAnalytics.QUEUE).readLines()
        assertEquals(5, left.size)
        assertTrue(left[0], left[0].contains("\"n\":\"e25\""))
        assertFalse(File(dir, DesktopAnalytics.QUEUE + ".tmp").exists())
    }

    @Test fun anAppClosedMidSendLeavesTheQueueUntouched() {
        val dir = tmp.newFolder()
        var calls = 0
        val a = DesktopAnalytics(dir, "G-TEST123", "s", "download", "windows", "1.2.7", { "id" },
            send = { _, _ -> if (++calls == 2) throw InterruptedException("closing") else true }, startThread = false)
        repeat(60) { a.event("e$it", emptyList()) }
        val before = File(dir, DesktopAnalytics.QUEUE).readText()
        runCatching { a.flush() }
        // Nothing was rewritten half-way: the first batch just goes again next time.
        assertEquals(before, File(dir, DesktopAnalytics.QUEUE).readText())
    }
}
