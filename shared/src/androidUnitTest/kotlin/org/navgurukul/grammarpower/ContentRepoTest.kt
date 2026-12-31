package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.data.Language
import org.navgurukul.grammarpower.data.SyncResult
import java.io.File

class ContentRepoTest {
    @get:Rule val tmp = TemporaryFolder()
    private val assets = listOf("../app/src/main/assets/content", "app/src/main/assets/content").map(::File).first { it.isDirectory }
    private fun bundled(name: String): String? = File(assets, name).takeIf { it.isFile }?.readText()

    private val index = "https://docs.google.com/spreadsheets/d/e/X/pub?gid=0&single=true&output=csv"
    private val oldGids = mapOf("topics" to "11", "lessons" to "22", "questions" to "33", "placement" to "44")
    private val gids = oldGids + mapOf("bank" to "55", "recent" to "66", "themes" to "77", "tr_hi" to "88", "tr_mr" to "99")
    private fun indexCsv(g: Map<String, String>) = "key,name,description,gid,url\n1,Starter,Easy,,\n" + g.entries.joinToString("") { "${it.key},,,${it.value},\n" }
    private val fetched = mutableListOf<String>()
    /** Lessons in the app's own copy (every row is shown). */
    private val lessons: Int by lazy { bundled("topics.csv")!!.trim().lines().size - 1 }
    private fun sheet(g: Map<String, String> = gids, edit: (String, String) -> String = { _, t -> t }): (String) -> String = { url ->
        if (url == index) indexCsv(g)
        else {
            val name = g.entries.first { url.contains("gid=${it.value}&") }.key
            fetched += name
            edit(name, bundled("$name.csv")!!)
        }
    }

    @Test fun withoutAnAddressTheBundledLessonsAreUsed() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, "")
        assertEquals(SyncResult.NotConfigured, repo.sync())
        assertEquals(lessons, repo.course().topics.size)
    }

    @Test fun syncFollowsGidsAndSavesEveryTab() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = sheet { name, t -> if (name == "topics") t.replace("Nouns and Pronouns", "Nouns & Pronouns") else t }, clock = { 42L })
        val r = repo.sync(Language.HINDI)
        assertTrue(r.toString(), r is SyncResult.Updated)
        assertEquals("Nouns & Pronouns", repo.course().topic("nouns-pronouns")?.title)
        assertEquals(42L, repo.lastSync())
        assertTrue(File(tmp.root, "questions.csv").isFile && File(tmp.root, "bank.csv").isFile && File(tmp.root, "tr_hi.csv").isFile)
        assertTrue("tr_mr" !in fetched) // only the learner's language
    }

    @Test fun bigTabsWaitAWeekUnlessAsked() {
        var now = 1_000L
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = sheet(), clock = { now })
        repo.sync(Language.HINDI); fetched.clear()
        now += 24 * 60 * 60 * 1000L
        repo.sync(Language.HINDI)
        assertTrue(fetched.toString(), "bank" !in fetched && "tr_hi" !in fetched && "topics" in fetched && "recent" in fetched)
        fetched.clear(); repo.sync(Language.HINDI, all = true)
        assertTrue("bank" in fetched && "tr_hi" in fetched)
        fetched.clear(); repo.sync(Language.MARATHI) // a new language is fetched at once
        assertTrue("tr_mr" in fetched && "bank" !in fetched)
    }

    @Test fun anOlderSheetWithoutTheNewTabsKeepsTheBundledOnes() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = sheet(oldGids))
        assertTrue(repo.sync(Language.HINDI) is SyncResult.Updated)
        val c = repo.course(Language.HINDI)
        assertTrue(c.questionCount > 450)
        assertTrue(c.topics.first().questions.last().whyIn(Language.HINDI) != null)
    }

    @Test fun explanationsComeInTheChosenLanguage() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, "")
        val q = repo.course(Language.GUJARATI).topics.first().questions.last { it.n < 1001 } // recent rows carry every language
        assertTrue(q.whyIn(Language.GUJARATI) != null)
        assertEquals(null, q.whyIn(Language.MARATHI))
    }

    @Test fun aBrokenDownloadKeepsTheOldLessons() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = sheet { name, t -> if (name == "topics") "id,level\n" else t })
        assertTrue(repo.sync() is SyncResult.Failed)
        assertEquals(lessons, repo.course().topics.size)
        assertTrue(!File(tmp.root, "questions.csv").exists())
    }

    @Test fun lessonsTheSheetDoesNotHaveYetStillShow() {
        // The sheet lacks the newest lessons (added to the app first) and hides one lesson with show = no.
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = sheet { name, t ->
            if (name != "topics") t else t.lines().filterNot { it.startsWith("cleft-sentences,") }.joinToString("\n")
                .replace(Regex("(?m)^(articles,.*),yes,"), "$1,no,")
        })
        assertTrue(repo.sync(Language.HINDI) is SyncResult.Updated)
        val c = repo.course(Language.HINDI)
        assertTrue(c.topic("articles") == null)
        assertTrue(c.topic("cleft-sentences") != null || bundled("topics.csv")!!.lines().none { it.startsWith("cleft-sentences,") })
        assertEquals(lessons - 1, c.topics.size)
        assertTrue(c.verbs.isNotEmpty())
    }

    @Test fun anHtmlPageIsNotTakenForCsv() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = sheet { name, t -> if (name == "lessons") "<html>sign in</html>" else t })
        assertTrue(repo.sync() is SyncResult.Failed)
    }

    @Test fun noInternetIsAFailureNotACrash() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, index, fetch = { throw java.io.IOException("offline") })
        assertEquals(SyncResult.Failed("offline"), repo.sync())
    }

    @Test fun tabsCanAlsoSitNextToTheIndexFile() {
        val repo = ContentRepo(FileDir(tmp.root), ::bundled, "https://example.org/gp/index.csv")
        assertEquals("https://example.org/gp/lessons.csv", repo.urlFor(mapOf("key" to "lessons"), "lessons.csv"))
        assertEquals("https://x.org/q.csv", repo.urlFor(mapOf("key" to "questions", "url" to "https://x.org/q.csv"), "questions.csv"))
    }
}
