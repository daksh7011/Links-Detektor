import org.jetbrains.compose.desktop.application.dsl.TargetFormat

plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.plugin.compose)
    alias(libs.plugins.compose.multiplatform)
    id("ld.metro")
}

kotlin {
    jvmToolchain(21)
}

dependencies {
    implementation(projects.client)
    implementation(compose.desktop.currentOs)
    implementation(libs.metro.runtime)
    // JVM Main dispatcher (Swing EDT): view models use Dispatchers.Main, which throws without it.
    implementation(libs.kotlinx.coroutines.swing)
    testImplementation(libs.kotlin.test)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.kotlin.test.junit5)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
}

compose.desktop {
    application {
        mainClass = "dev.slothiesmooth.linksdetektor.desktop.MainKt"
        // Run and package with the JDK 21 the module compiles with (it has jpackage), not the JDK running Gradle.
        javaHome = javaToolchains.launcherFor {
            languageVersion = JavaLanguageVersion.of(21)
        }.get().metadata.installationPath.asFile.absolutePath

        val ldVersion = LdVersion.parse(libs.versions.lib.get())

        nativeDistributions {
            // A format the host cannot build is skipped there, so one list serves every runner.
            targetFormats(TargetFormat.Dmg, TargetFormat.Exe, TargetFormat.Msi, TargetFormat.Deb, TargetFormat.Rpm)
            packageName = "Links Detektor"
            packageVersion = ldVersion.marketing
            description = "Finds every link in a text and takes it apart"
            vendor = "Slothie Smooth"
            licenseFile.set(rootProject.file("LICENSE"))
            // From `./gradlew :desktopApp:suggestRuntimeModules` (2026-11-30). jlink adds java.base and java.desktop itself.
            modules("java.instrument", "jdk.unsupported")

            macOS {
                iconFile.set(project.file("icons/app.icns"))
                bundleID = "dev.slothiesmooth.linksdetektor"
                dockName = "Links Detektor"
                appCategory = "public.app-category.developer-tools"
                minimumSystemVersion = "13.0"
                packageBuildVersion = ldVersion.build
                // Signing and notarization are driven by Gradle properties (compose.desktop.mac.*), set by scripts/desktop-package.sh
                // only when the secrets exist. Without them the plugin signs ad hoc, which Apple silicon needs to run the app at all.
            }
            windows {
                iconFile.set(project.file("icons/app.ico"))
                menuGroup = "Links Detektor"
                shortcut = true
                // Decision D12: no administrator prompt. Changing it later moves the install and breaks in-place upgrades.
                perUserInstall = true
                // Never change: Windows matches upgrades by this id.
                upgradeUuid = "47A9F14F-BDDF-48B2-9974-AF8C2FBFC347"
                msiPackageVersion = ldVersion.build
                exePackageVersion = ldVersion.build
            }
            linux {
                iconFile.set(project.file("icons/app.png"))
                packageName = "links-detektor"
                debMaintainer = "contact@slothiesmooth.com"
                menuGroup = "Development"
                appCategory = "Development"
                rpmLicenseType = "MIT"
                debPackageVersion = ldVersion.build
                rpmPackageVersion = ldVersion.build
            }
        }
    }
}
