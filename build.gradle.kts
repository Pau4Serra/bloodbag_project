buildscript {
    repositories { mavenCentral() }
    dependencies {
        // Firebase Auth 25 (BoM 35) contains Kotlin 2.4 metadata.
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.21")
    }
}

plugins {
    id("com.android.application") version "9.2.1" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.21" apply false
    id("com.google.gms.google-services") version "4.5.0" apply false
}
