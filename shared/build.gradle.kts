import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// The learning logic and every screen of Grammar Power, shared by the Android app (:app), the Windows app (:desktop)
// and the web app (:web, grammar.navgurukul.org).
plugins {
    id("org.jetbrains.kotlin.multiplatform")
    id("com.android.library")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.compose")
}

val composeVersion = "1.11.1"

// The desktop app carries the lessons inside it: the Android app's copy, put on the desktop classpath at build time
// (content/*.csv, licences/*.txt), so there is one copy in git.
val desktopContent by tasks.registering(Sync::class) {
    from(rootProject.file("app/src/main/assets")) { include("content/**", "licences/**") }
    into(layout.buildDirectory.dir("generated/desktopContent"))
}

kotlin {
    androidTarget { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    jvm("desktop") { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }
    @OptIn(ExperimentalWasmDsl::class)
    wasmJs { browser() }
    compilerOptions {
        optIn.add("kotlin.time.ExperimentalTime")
    }
    sourceSets {
        commonMain.dependencies {
            api("org.jetbrains.compose.runtime:runtime:$composeVersion")
            api("org.jetbrains.compose.foundation:foundation:$composeVersion")
            api("org.jetbrains.compose.ui:ui:$composeVersion")
            implementation("org.jetbrains.compose.material3:material3:1.9.0")
            implementation("org.jetbrains.compose.components:components-resources:$composeVersion")
            api("org.jetbrains.androidx.lifecycle:lifecycle-viewmodel:2.10.0")
            api("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.11.0")
            api("org.jetbrains.kotlinx:kotlinx-datetime:0.7.1")
        }
        androidMain.dependencies {
            implementation("androidx.activity:activity-compose:1.12.1")
        }
        // The unit tests run on the JVM, as Android unit tests (testDebugUnitTest).
        val androidUnitTest by getting {
            dependencies { implementation("junit:junit:4.13.2") }
        }
        val desktopMain by getting {
            resources.srcDir(desktopContent)
            dependencies { implementation("org.jetbrains.kotlinx:kotlinx-coroutines-swing:1.11.0") }
        }
        val desktopTest by getting {
            dependencies { implementation("junit:junit:4.13.2") }
        }
    }
}

android {
    namespace = "org.navgurukul.grammarpower.shared"
    compileSdk = 36
    defaultConfig { minSdk = 26 }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    testOptions { unitTests.isReturnDefaultValues = true }
}

compose.resources {
    publicResClass = false
    packageOfResClass = "org.navgurukul.grammarpower.resources"
    generateResClass = always
}
