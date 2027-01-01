import org.jetbrains.compose.desktop.application.dsl.TargetFormat
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Grammar Power for Windows (and later Linux): a window around the shared app (:shared), with DesktopHost.
plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

/** The one version of Grammar Power, from gradle.properties (the Android versionName is checked against it). */
val appVersion = providers.gradleProperty("appVersion").get()

// Usage stats: the "Grammar Power Desktop" web stream's measurement id (in Grammar Power's Google Analytics property)
// and its Measurement Protocol API secret, which CI passes from the GA_API_SECRET secret. No secret = events wait on
// disk until a build that has it.
val gaStream: String = (findProperty("gaStream") as String?)?.takeIf { it.isNotBlank() } ?: "G-TCK2DFZ4G6"
val gaSecret: String = (findProperty("gaApiSecret") as String?).orEmpty()
// -PmachineInstall=true builds the installer for every user of a computer, into Program Files (what IT tools such as
// RMS push to Sama laptops, silently, as SYSTEM). Without it, the installers are for the current user, no admin.
val machineInstall: Boolean = (findProperty("machineInstall") as String?) == "true"
// -PstoreBuild=true is the Microsoft Store build (packed as MSIX by desktop/msix/make-msix.ps1). The Store updates it,
// so it never looks for a newer version itself, and its stats say distribution=ms_store.
val storeBuild: Boolean = (findProperty("storeBuild") as String?) == "true"

// AppVersion.kt, so the running app knows its version without a second copy of it.
val versionSource by tasks.registering {
    val out = layout.buildDirectory.dir("generated/version")
    val version = appVersion
    inputs.property("version", version)
    outputs.dir(out)
    doLast {
        val f = out.get().file("org/navgurukul/grammarpower/desktop/AppVersion.kt").asFile
        f.parentFile.mkdirs()
        f.writeText("package org.navgurukul.grammarpower.desktop\n\n/** From appVersion in gradle.properties. */\nconst val APP_VERSION = \"$version\"\n")
    }
}

kotlin {
    compilerOptions { jvmTarget.set(JvmTarget.JVM_17) }
    sourceSets.main { kotlin.srcDir(versionSource) }
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

dependencies {
    implementation(project(":shared"))
    implementation(compose.desktop.currentOs)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0")
    testImplementation("junit:junit:4.13.2")
}

compose.desktop {
    application {
        mainClass = "org.navgurukul.grammarpower.desktop.MainKt"
        // Small enough for 4 GB laptops: the lessons and screens need far less heap than this.
        jvmArgs += listOf("-Xmx512m", "-XX:+UseSerialGC", "-Dfile.encoding=UTF-8")
        jvmArgs += listOf("-Dgrammarpower.ga.stream=$gaStream", "-Dgrammarpower.ga.secret=$gaSecret")
        if (machineInstall) jvmArgs += "-Dgrammarpower.install=machine"
        if (storeBuild) jvmArgs += "-Dgrammarpower.install=store"

        nativeDistributions {
            targetFormats(TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.AppImage)
            packageName = "Grammar Power"
            packageVersion = appVersion
            vendor = "NavGurukul"
            description = "Learn English grammar: short lessons, practice in your language, mock exams. Works offline."
            copyright = "NavGurukul Foundation for Social Welfare"
            // A trimmed Java runtime. :desktop:suggestRuntimeModules asks for java.instrument and jdk.unsupported on top
            // of java.desktop; jdk.crypto.ec is for HTTPS (the update check), jdk.accessibility for screen readers, and
            // java.management / java.naming are small and some libraries look for them; jdk.management gives the
            // laptop's memory for the desktop_open stat.
            modules("java.desktop", "java.instrument", "java.management", "java.naming", "jdk.unsupported", "jdk.crypto.ec", "jdk.accessibility", "jdk.management")

            windows {
                iconFile.set(project.file("icons/grammar-power.ico"))
                // The .exe installs for the current user without admin rights, like Ella's installer; the .msi built with
                // -PmachineInstall=true installs for every user (Program Files), for RMS.
                perUserInstall = !machineInstall
                menu = true
                menuGroup = "NavGurukul"
                shortcut = true
                dirChooser = false
                // NEVER CHANGE THIS. Windows uses it to know a new installer upgrades the installed Grammar Power;
                // a different one would install a second copy beside the first.
                upgradeUuid = "1bd02678-7896-4250-90a5-18b9bbce5d13"
            }
            linux {
                packageName = "grammar-power"
                iconFile.set(project.file("src/main/resources/icon.png"))
            }
        }
    }
}
