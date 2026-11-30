import java.io.File
import java.io.FileInputStream
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.metro)
}

// Single source of truth for the app version: gradle/libs.versions.toml -> [versions] lib.
val ldVersion = LdVersion.parse(libs.versions.lib.get())

// Release signing: CI env vars first, then a git-ignored keystore.properties, else unsigned (never the debug key).
val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.exists()) FileInputStream(keystorePropertiesFile).use { load(it) }
}

fun signingValue(propertyKey: String, envKey: String): String? =
    (System.getenv(envKey) ?: keystoreProperties.getProperty(propertyKey))?.takeIf(String::isNotBlank)

val releaseStoreFile: File? = signingValue("storeFile", "ANDROID_KEYSTORE_PATH")?.let(::file)?.takeIf(File::exists)

android {
    namespace = "dev.slothiesmooth.linksdetektor"
    compileSdk = libs.versions.android.compileSdk.get().toInt()

    defaultConfig {
        applicationId = "dev.slothiesmooth.linksdetektor"
        minSdk = libs.versions.android.app.minSdk.get().toInt()
        targetSdk = libs.versions.android.compileSdk.get().toInt()
        versionCode = ldVersion.code
        versionName = libs.versions.lib.get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        releaseStoreFile?.let { storeFileValue ->
            create("release") {
                storeFile = storeFileValue
                storePassword = signingValue("storePassword", "ANDROID_KEYSTORE_PASSWORD")
                keyAlias = signingValue("keyAlias", "ANDROID_KEY_ALIAS")
                keyPassword = signingValue("keyPassword", "ANDROID_KEY_PASSWORD")
                enableV1Signing = false
                enableV2Signing = true
                enableV3Signing = true
            }
        }
    }

    buildTypes {
        getByName("release") {
            // proguard-android-optimize.txt is required on AGP 9 (proguard-android.txt was removed).
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            releaseStoreFile?.let { signingConfig = signingConfigs.getByName("release") }
        }
        // Configured after release so it inherits release's final settings. A shrunk build for local checks: minified like release, signed with the debug key so it installs anywhere.
        // `./gradlew :androidApp:installDemo`. Never shipped.
        create("demo") {
            initWith(getByName("release"))
            matchingFallbacks += "release"
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(projects.client)
    implementation(libs.compose.runtime)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui)
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.metro.runtime)
    testImplementation(kotlin("test-junit"))
    testImplementation(libs.junit4)
    androidTestImplementation(libs.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    debugImplementation(libs.compose.ui.test.manifest)
}
