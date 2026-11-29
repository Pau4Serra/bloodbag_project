plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.gms.google-services")
}

android {
    namespace = "cat.tecnocampus.bloodbag"
    compileSdk { version = release(36) { minorApiLevel = 1 } }
    defaultConfig {
        applicationId = "cat.tecnocampus.bloodbag"
        minSdk = 26
        targetSdk = 36
        versionCode = 20
        versionName = "1.1.9"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        val metaAppId = providers.gradleProperty("bloodbagMetaAppId")
            .orElse(providers.environmentVariable("BLOODBAG_META_APP_ID"))
            .orElse("1464195181895444").get().trim()
        require(metaAppId.isEmpty() || metaAppId.matches(Regex("[0-9]+"))) { "bloodbagMetaAppId must be numeric" }
        buildConfigField("String", "META_APP_ID", "\"$metaAppId\"")
        buildConfigField("String", "INVITATION_ORIGIN", "\"https://bloodbag-project.web.app\"")
        manifestPlaceholders["bloodbagInviteScheme"] = "bloodbag"
    }
    buildFeatures { compose = true; buildConfig = true }
    buildTypes {
        create("integration") {
            initWith(getByName("debug"))
            applicationIdSuffix = ".integration"
            matchingFallbacks += "debug"
            buildConfigField("String", "INVITATION_ORIGIN", "\"http://10.0.2.2:5000\"")
            manifestPlaceholders["bloodbagInviteScheme"] = "bloodbag-demo"
        }
    }
    // Isolated test package and Firebase configuration; never included in normal APKs.
    testBuildType = "integration"
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("net.lingala.zip4j:zip4j:2.11.6")
    implementation(platform("androidx.compose:compose-bom:2026.02.01"))
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")
    implementation(platform("com.google.firebase:firebase-bom:35.1.0"))
    implementation("com.google.firebase:firebase-auth")
    implementation("com.google.firebase:firebase-firestore")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.10.2")
    "integrationImplementation"("androidx.compose.ui:ui-test-manifest")
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(platform("androidx.compose:compose-bom:2026.02.01"))
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test:rules:1.7.0")
    // Compose's transitive Espresso 3.5 still reflects a removed API on Android 17.
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
}
