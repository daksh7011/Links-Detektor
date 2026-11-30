plugins {
    id("ld.client")
}

// The iOS targets come from ld.kmp.library; here they export the one framework the Xcode host links.
// The app version is the catalog's `lib` entry; Xcode reads it from a generated, git-ignored xcconfig.
val ldVersion = LdVersion.parse(libs.versions.lib.get())
val iosVersionConfig = rootProject.layout.projectDirectory.file("iosApp/Configuration/Version.xcconfig")

tasks.register("writeIosVersionConfig") {
    group = "build"
    description = "Writes the iOS marketing version and build number for Xcode from the catalog version."
    val marketing = ldVersion.marketing
    val code = ldVersion.code
    val target = iosVersionConfig
    inputs.property("marketing", marketing)
    inputs.property("code", code)
    outputs.file(target)
    doLast {
        val file = target.asFile
        file.parentFile.mkdirs()
        file.writeText("MARKETING_VERSION = $marketing\nCURRENT_PROJECT_VERSION = $code\n")
    }
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "LinksDetektorClient"
            isStatic = true
            binaryOption("bundleId", "dev.slothiesmooth.linksdetektor.client")
        }
    }
    sourceSets {
        all {
            languageSettings {
                optIn("kotlinx.coroutines.ExperimentalCoroutinesApi")
            }
        }
        commonMain.dependencies {
            implementation(libs.jetbrains.lifecycle.runtime.compose)
            api(projects.shared.presentation)
            api(projects.shared.designLibrary)
            api(projects.feature.common.client.api)
            api(projects.feature.common.client.metro)
            api(projects.feature.detektor.client.api)
            api(projects.feature.detektor.client.basic)
        }
        jvmTest.dependencies {
            implementation(libs.kotlinx.coroutines.swing)
        }
    }
}
