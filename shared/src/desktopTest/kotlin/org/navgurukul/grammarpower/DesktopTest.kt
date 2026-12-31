package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.Store
import org.navgurukul.grammarpower.data.SyncResult
import org.navgurukul.grammarpower.domain.Card
import org.navgurukul.grammarpower.domain.Progress
import org.navgurukul.grammarpower.domain.Updates
import java.io.File

/** The Windows app's own parts: saved progress, the lessons inside it, and the update check. */
class DesktopTest {
    @get:Rule val tmp = TemporaryFolder()

    // ---- progress file

    @Test fun prefsSurviveAReloadFromDisk() {
        val file = File(tmp.root, "GrammarPower/progress.properties")
        val odd = setOf("a,b", "100%", "%2C", "", "नमस्ते", "line\nbreak", "=:#!", " spaced ", "back\\slash")
        FilePrefs(file).edit()
            .putInt("n", -42).putBoolean("t", true).putBoolean("f", false)
            .putString("s", "Héllo, \"world\" = 1 # not a comment\n") .putString("empty", "")
            .putStringSet("odd", odd).putStringSet("none", emptySet()).putStringSet("blank", setOf(""))
            .commit()
        val again = FilePrefs(file)
        assertEquals(-42, again.getInt("n", 0))
        assertTrue(again.getBoolean("t", false))
        assertFalse(again.getBoolean("f", true))
        assertEquals("Héllo, \"world\" = 1 # not a comment\n", again.getString("s", null))
        assertEquals("", again.getString("empty", null))
        assertEquals(odd, again.getStringSet("odd", null))
        assertEquals(emptySet<String>(), again.getStringSet("none", null))
        assertEquals(setOf(""), again.getStringSet("blank", null))
        // Missing keys and keys of another type give the default, as SharedPreferences' defaults do here.
        assertEquals(7, again.getInt("missing", 7))
        assertEquals(7, again.getInt("s", 7))
        assertNull(again.getStringSet("n", null))
        // A null string removes the key; clear() empties the file.
        again.edit().putString("s", null).commit()
        assertNull(FilePrefs(file).getString("s", null))
        again.edit().clear().commit()
        assertEquals(0, FilePrefs(file).getInt("n", 0))
        assertFalse(File(file.parentFile, "progress.properties.tmp").exists())
    }

    @Test fun progressRoundTripsThroughTheFile() {
        val file = File(tmp.root, "progress.properties")
        val p = Progress(
            best = mapOf("articles" to 80, "tenses" to 100), seen = setOf("articles"), cards = mapOf("articles#3" to Card(2, 1234L)),
            streak = 3, lastDay = "2026-12-11", days = listOf("2026-12-10", "2026-12-11"), language = "hi", level = 2,
            theme = "cricket", tourSeen = true, reminderOn = false, slowVoice = true, paceMs = mapOf("TYPE" to 9000), examBest = mapOf("quick" to 60),
        )
        Store(FilePrefs(file)).save(p)
        assertEquals(p, Store(FilePrefs(file)).load())
    }

    @Test fun aDamagedFileStartsFresh() {
        val file = File(tmp.root, "progress.properties")
        file.writeBytes(byteArrayOf(0, 1, 2, 0x5c, 0x75)) // ends in half a \u escape
        assertEquals(Progress(), Store(FilePrefs(file)).load())
    }

    // ---- lessons inside the app

    private val host by lazy { DesktopHost("test", dataDir = tmp.root, updateUrl = "") }

    @Test fun everyBundledTabIsOnTheClasspath() {
        val dir = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
        val names = dir.listFiles()!!.filter { it.name.endsWith(".csv") }.map { it.name }
        assertTrue(names.size >= 10)
        for (n in names) assertEquals(n, File(dir, n).readText(), host.bundled(n))
        assertNull(host.bundled("nothing.csv"))
        assertTrue(host.fontLicence().contains("SIL OPEN FONT LICENSE", ignoreCase = true))
    }

    @Test fun theCourseComesFromInsideTheAppAndIsNeverDownloaded() {
        assertEquals("", host.contentUrl)
        val repo = ContentRepo(host.contentDir, host::bundled, host.contentUrl, fetch = { error("no network: $it") })
        assertFalse(repo.configured)
        assertEquals(SyncResult.NotConfigured, repo.sync(Language.HINDI, all = true))
        val course = repo.course(Language.HINDI)
        assertEquals(60, course.topics.size)
        assertTrue(course.questionCount > 450)
        assertTrue(course.topics.first().questions.last().whyIn(Language.HINDI) != null)
    }

    @Test fun theDesktopHasNoPhoneOnlyFeatures() {
        assertFalse(host.hasReminders || host.hasStore || host.hasSisterApps || host.hasAnalytics || host.canListen)
        assertTrue(host.shareCopies)
        assertNull(host.fetchUpdateInfo()) // no address, no request
        assertTrue(host.deviceLine.startsWith("Grammar Power test · "))
    }

    // ---- update check

    @Test fun versionsCompareNumberByNumber() {
        assertTrue(Updates.isNewer("1.2.10", "1.2.9"))
        assertFalse(Updates.isNewer("1.2.9", "1.2.10"))
        assertTrue(Updates.isNewer("1.3", "1.2.9"))
        assertTrue(Updates.isNewer("2.0.0", "1.99.99"))
        assertFalse(Updates.isNewer("1.2.3", "1.2.3"))
        assertFalse(Updates.isNewer("1.2", "1.2.0"))
        assertTrue(Updates.isNewer("1.2.0.1", "1.2"))
        assertFalse(Updates.isNewer("1.2.x", "1.2.3"))
        assertFalse(Updates.isNewer("", "1.2.3"))
    }

    @Test fun aNewerReleaseGivesTheCard() {
        val json = """{"version":"1.2.10","url":"https://github.com/navgurukul/grammar-power-desktop/releases/tag/desktop-v1.2.10","notes":"- Exam mode \"fixed\"\n- Faster: 2× \u00e9"}"""
        val u = Updates.available(json, "1.2.9")
        assertNotNull(u)
        assertEquals("1.2.10", u!!.version)
        assertEquals("https://github.com/navgurukul/grammar-power-desktop/releases/tag/desktop-v1.2.10", u.url)
        assertEquals("- Exam mode \"fixed\"\n- Faster: 2× é", u.notes)
        assertNull(Updates.available(json, "1.2.10"))
        assertNull(Updates.available(json, "1.3.0"))
        // Whitespace and key order don't matter; notes may be missing.
        assertEquals("1.4", Updates.available(" {\n \"url\" : \"https://x.org/d\",\n \"version\" : \"1.4\" }\n", "1.2.3")?.version)
    }

    @Test fun anythingMalformedGivesNoCard() {
        for (bad in listOf(
            null, "", "{", "not json", "<html><body>Not Found</body></html>", "{\"version\":\"1.9\"}",
            "{\"version\":\"one\",\"url\":\"https://x.org\"}", "{\"version\":2,\"url\":\"https://x.org\"}",
            "{\"version\":\"9.9\",\"url\":\"javascript:alert(1)\"}", "{\"version\":\"9.9\",\"url\":\"https://x.org\"", "[1,2]",
            "{\"version\":\"9.9\",\"url\":\"https://x.org\",\"notes\":\"bad \\u12\"}",
        )) assertNull(bad, Updates.available(bad, "1.2.3"))
    }
}
