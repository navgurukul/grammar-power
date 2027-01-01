import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

// Firebase (reminder push and anonymous analytics) needs app/google-services.json from Grammar Power's own Firebase
// project, grammar-power (setup: store/firebase.md). Without it, both are off.
if (file("google-services.json").exists()) {
    apply(plugin = "com.google.gms.google-services")
} else {
    logger.warn("GrammarPower: app/google-services.json is missing, so this build has no Firebase push or analytics.")
}

// Release signing reads keystore.properties (kept out of version control).
val keyProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "org.navgurukul.grammarpower"
    compileSdk = 36

    defaultConfig {
        applicationId = "org.navgurukul.grammarpower"
        minSdk = 26
        targetSdk = 36
        // CI passes -PversionCode=<one more than Play has seen> (see .github/workflows/play-internal.yml).
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        versionCode = (project.findProperty("versionCode") as String?)?.toInt() ?: 1
        versionName = "1.2.14"
        // One version for every platform: appVersion in gradle.properties (the Windows app) must match. The literal stays
        // here because play-internal.yml reads it from this line.
        check(versionName == project.findProperty("appVersion")) { "versionName ($versionName) and appVersion in gradle.properties differ: change both." }
        // The published index tab of the content sheet (see store/content-sheet.md). Empty = only the lessons inside the app.
        val contentUrl = (project.findProperty("contentUrl") as String?).orEmpty()
        buildConfigField("String", "CONTENT_URL", "\"$contentUrl\"")
    }
    signingConfigs {
        if (keyProps.isNotEmpty()) create("release") {
            storeFile = file(keyProps.getProperty("storeFile"))
            storePassword = keyProps.getProperty("storePassword")
            keyAlias = keyProps.getProperty("keyAlias")
            keyPassword = keyProps.getProperty("keyPassword")
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    // NavGurukul's own voice and its engine: a Play module, downloaded only when no other app of ours on the phone has
    // it (docs/shared-voice.md).
    dynamicFeatures += ":voice"
    // Robolectric runs the app's screens as plain unit tests, with no emulator (LaunchSmokeTest).
    // 1 GB: every test class shares one process, many load all the lessons, and the usual 512 MB ran out once on main.
    testOptions { unitTests { isIncludeAndroidResources = true; all { it.maxHeapSize = "1g" } } }
}

kotlin { compilerOptions { jvmTarget.set(JvmTarget.JVM_17) } }

dependencies {
    // Every screen and the learning logic live in :shared (Kotlin Multiplatform).
    implementation(project(":shared"))

    implementation("androidx.core:core-ktx:1.15.0")
    // Brings the module :voice from Play when it is needed.
    implementation("com.google.android.play:feature-delivery:2.1.0")
    implementation("com.google.android.play:review-ktx:2.0.2")
    // Play Services pulls in fragment 1.1.0, which Play flags as outdated (SDK issues on release 13): ask for a current one.
    implementation("androidx.fragment:fragment:1.8.9")
    implementation("androidx.work:work-runtime-ktx:2.10.0")
    implementation(platform("com.google.firebase:firebase-bom:33.7.0"))
    implementation("com.google.firebase:firebase-messaging")
    implementation("com.google.firebase:firebase-analytics")
    implementation("androidx.activity:activity-compose:1.12.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.10.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.10.0")

    testImplementation("junit:junit:4.13.2")
    // Robolectric runs the app's first screen as a plain unit test, with no emulator (LaunchSmokeTest).
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation("org.json:json:20240303") // Android's org.json is a stub in local unit tests (SpeechTextTest)
    // SharedVoiceOnPhoneTest: both apps on one phone (docs/shared-voice.md).
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
}
