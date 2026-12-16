// Root build file — Novera: Novel Writing Studio (Native Android, Kotlin + XML)
plugins {
    id("com.android.application") version "8.5.2" apply false
    id("org.jetbrains.kotlin.android") version "1.9.24" apply false
    // KSP harus cocok PERSIS dengan versi Kotlin (1.9.24).
    id("com.google.devtools.ksp") version "1.9.24-1.0.20" apply false
}
