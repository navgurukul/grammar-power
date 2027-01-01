package org.navgurukul.grammarpower

import org.junit.Assert.assertEquals
import org.junit.Test
import org.navgurukul.grammarpower.data.ContentDir
import org.navgurukul.grammarpower.data.ContentRepo
import org.navgurukul.grammarpower.data.Language
import java.io.File
import java.util.concurrent.TimeUnit

/** The lessons, read by a program that really has little memory. Before issue 68 the smaller sizes here gave no lessons at all, without a word. */
class LowMemoryTest {
    private fun read(lang: Language, mb: Int): String {
        val java = File(System.getProperty("java.home"), "bin/java").path
        val p = ProcessBuilder(java, "-XX:+UseSerialGC", "-Xmx${mb}m", "-cp", System.getProperty("java.class.path"), ReadLessons::class.java.name, lang.name)
            .redirectErrorStream(true).start()
        val said = p.inputStream.bufferedReader().readText().trim()
        check(p.waitFor(60, TimeUnit.SECONDS)) { "still reading" }
        return said.lines().last()
    }

    @Test fun everythingFitsInEnglish() = assertEquals("60 lessons, all questions", read(Language.ENGLISH, 48))
    @Test fun everythingFitsInHindi() = assertEquals("60 lessons, all questions", read(Language.HINDI, 72))
    @Test fun withLessEveryLessonIsStillThere() = assertEquals("60 lessons, fewer questions", read(Language.HINDI, 50))
    @Test fun withFarTooLittleItSaysSo() = assertEquals("no room", read(Language.HINDI, 20))
}

object ReadLessons {
    @JvmStatic fun main(args: Array<String>) {
        val nothing = object : ContentDir {
            override fun read(name: String): String? = null
            override fun write(name: String, text: String) {}
            override fun exists(name: String) = false
            override fun replace(from: String, to: String) {}
        }
        val inApp = { name: String -> ReadLessons::class.java.getResourceAsStream("/content/$name")?.use { it.readBytes().decodeToString() } }
        println(try {
            val c = ContentRepo(nothing, inApp, "").course(Language.valueOf(args[0]))
            "${c.topics.size} lessons, ${if (c.partial) "fewer" else "all"} questions"
        } catch (e: OutOfMemoryError) { "no room" })
    }
}
