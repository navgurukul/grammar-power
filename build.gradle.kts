plugins {
    // AGP 8.11.2: its R8 writes shrink and optimisation statistics (r8.json) that Play can read. Play ignores those from
    // AGP 8.10.x and guesses instead, which showed "Improve memory with R8" although R8 was already on. Not 8.12 or
    // later yet: from 8.12 the unit tests' manifest leaves out the app's own activity and receivers, so Robolectric
    // can't deliver the reminder alarm (DailyReminderTest).
    id("com.android.application") version "8.11.2" apply false
    id("com.android.library") version "8.11.2" apply false
    id("com.android.dynamic-feature") version "8.11.2" apply false
    id("org.jetbrains.kotlin.android") version "2.5.0" apply false
    id("org.jetbrains.kotlin.multiplatform") version "2.5.0" apply false
    id("org.jetbrains.kotlin.jvm") version "2.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.5.0" apply false
    id("org.jetbrains.compose") version "1.11.1" apply false
    id("com.google.gms.google-services") version "4.4.2" apply false
}
