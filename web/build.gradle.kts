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

// The lessons come with the page: the Android app's tabs and font licence (one copy in git), plus files.txt naming
// them, which the page reads first.
val webContent by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/assets/content"))
    from(rootProject.file("app/src/main/assets/licences"))
    into(layout.buildDirectory.dir("generated/webContent/content"))
    doLast {
        val dir = destinationDir
        dir.resolve("files.txt").writeText(dir.listFiles()!!.map { it.name }.filter { it.endsWith(".csv") || it.endsWith("-ofl.txt") }.sorted().joinToString("\n"))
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
