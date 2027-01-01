import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl

// Grammar Power on the web (grammar.navgurukul.org): the shared app in the browser, built with Kotlin/Wasm.
// Everything a learner sees is in :shared. `./gradlew :web:wasmJsBrowserDistribution` builds the site into
// web/build/dist/wasmJs/productionExecutable; .github/workflows/web.yml publishes it on GitHub Pages.
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val composeVersion = "1.11.1"

// One version for every platform: the Android app's versionName, shown in Settings.
val appVersion: String = Regex("versionName = \"([^\"]+)\"")
    .find(rootProject.file("app/build.gradle.kts").readText())!!.groupValues[1]

/**
 * Cuts the big tabs into small files, so a learner downloads the lessons they open and not all 14,000 questions
 * (WebLessons.kt puts them together again). Every row stays on one line and starts with "topic,n,", as the content build writes it.
 */
fun cutLessons(dir: File) {
    fun lines(name: String) = dir.resolve(name).readText().removePrefix("\uFEFF").lines().filter { it.isNotEmpty() }
    fun key(line: String) = line.split(',', limit = 3).let { check(it.size == 3 && it[1].trim().toIntOrNull() != null) { "Not a \"topic,n,\" row: ${line.take(80)}" }; it[0] to it[1] }
    fun write(name: String, rows: List<String>) = dir.resolve(name).run { parentFile.mkdirs(); writeText(rows.joinToString("") { "$it\n" }) }
    val topics = lines("topics.csv").drop(1).map { it.substringBefore(',') }.toSet()
    val own = lines("questions.csv").drop(1).map(::key).toSet()
    val asked = own.map { it.first }.toSet()
    val bank = lines("bank.csv")
    val rows = bank.drop(1).groupBy { key(it).first }
    // To start with: 15 questions for each lesson that has none in the questions tab, and any the level tests use.
    val tests = lines("placement.csv").drop(1).map { it.split(',').let { c -> c[1] to c[2].trim() } }.toSet()
    val start = rows.flatMap { (t, r) -> if (t in asked) r.filter { key(it) in tests && key(it) !in own } else r.filterIndexed { i, l -> i < 15 || key(l) in tests } }.toSet()
    val first = own + start.map(::key)
    check(rows.keys.all { it in topics } && topics.all { t -> first.count { it.first == t } >= 15 }) { "Every lesson needs 15 questions to start with" }
    fun cut(name: String, folder: String) {
        val all = lines(name)
        val (now, later) = all.drop(1).partition { key(it) in first }
        write(name, all.take(1) + now)
        later.groupBy { key(it).first }.forEach { (t, r) -> write("$folder/$t.csv", r) }
    }
    dir.listFiles()!!.filter { it.name.startsWith("tr_") }.forEach { cut(it.name, "tr/" + it.nameWithoutExtension.removePrefix("tr_")) }
    cut("bank.csv", "bank")
    val examples = lines("examples.csv")
    examples.drop(1).groupBy { it.split(',')[1] }.forEach { (theme, r) -> write("examples/$theme.csv", examples.take(1) + r) }
    dir.resolve("examples.csv").delete()
}

// The lessons come with the page: the Android app's tabs and font licence (one copy in git), plus files.txt naming
// them, which the page reads first.
val webContent by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/assets/content"))
    from(rootProject.file("app/src/main/assets/licences"))
    into(layout.buildDirectory.dir("generated/webContent/content"))
    doLast {
        val dir = destinationDir
        cutLessons(dir)
        dir.resolve("files.txt").writeText(dir.walkTopDown().filter { it.isFile && (it.extension == "csv" || it.name.endsWith("-ofl.txt")) }
            .map { it.relativeTo(dir).invariantSeparatorsPath }.sorted().joinToString("\n"))
        dir.resolve("version.txt").writeText(appVersion)
    }
}

// The landing page (index.html) uses the app's display font, served from fonts/.
val landingFonts by tasks.registering(Sync::class) {
    from(rootProject.file("shared/src/commonMain/composeResources/font/baloo2_extrabold.ttf"))
    into(layout.buildDirectory.dir("generated/landing/fonts"))
}

kotlin {
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        outputModuleName = "grammarpower"
        browser { commonWebpackConfig { outputFileName = "grammarpower.js" } }
        binaries.executable()
    }
    sourceSets {
        val wasmJsMain by getting {
            resources.srcDir(webContent.map { it.destinationDir.parentFile })
            resources.srcDir(landingFonts.map { it.destinationDir.parentFile })
            dependencies {
                implementation(project(":shared"))
                implementation("org.jetbrains.compose.runtime:runtime:$composeVersion")
                implementation("org.jetbrains.compose.foundation:foundation:$composeVersion")
                implementation("org.jetbrains.compose.ui:ui:$composeVersion")
                implementation("org.jetbrains.compose.components:components-resources:$composeVersion")
            }
        }
    }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "org.navgurukul.grammarpower.web.resources"
    generateResClass = always
}

// app.html starts every download at once, so it needs the names and sizes of the files (they change with every build).
tasks.matching { it.name == "wasmJsBrowserDistribution" }.configureEach {
    val site = layout.buildDirectory.dir("dist/wasmJs/productionExecutable")
    doLast {
        val out = site.get().asFile
        val parts = out.walkTopDown().filter { f ->
            val p = f.relativeTo(out).invariantSeparatorsPath
            p.endsWith(".wasm") || p == "grammarpower.js" || (p.startsWith("content/") && (f.extension == "csv" || f.name == "files.txt" || f.name == "version.txt")) ||
                (p.startsWith("composeResources/") && ("/font/" in p || f.name.startsWith("Noto")))
        }.sortedBy { it.relativeTo(out).invariantSeparatorsPath }.map { f ->
            val zipped = ByteArrayOutputStream().also { b -> GZIPOutputStream(b).use { z -> f.inputStream().use { it.copyTo(z) } } }.size()
            "['${f.relativeTo(out).invariantSeparatorsPath}', ${zipped / 1024 + 1}]"
        }.toList()
        val page = out.resolve("app.html")
        val text = page.readText()
        check("/*PARTS*/" in text && parts.count { ".wasm" in it } == 2) { "app.html has no place for the file list, or the app's parts changed: $parts" }
        page.writeText(text.replace("/*PARTS*/", parts.joinToString(", ")))
    }
}
