# Links Detektor Native Hosts Implementation Plan (desktop installers, Android, iOS)

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Ship the showcase app everywhere the spec's owner decision 4 asks for: desktop native installers attached to each GitHub release, an Android app for phones and tablets, and an iOS host for iPhone and iPad that builds and runs in the Simulator.

**Architecture:** The shared Compose Multiplatform UI in `:client` stays the whole app; each host is a thin shim (one `@DependencyGraph(AppScope::class)` extending `BaseAppGraph`, plus the platform launcher), exactly like `:desktopApp` and `:webApp`. Desktop installers come from `compose.desktop.nativeDistributions` (jpackage, jlink-trimmed JRE) built on a three-runner matrix. Release assets follow the existing `web` job pattern in `master.yml`: one gate decides what is still to ship, the marker asset is attached last, nothing ever re-publishes to Maven Central.

**Tech Stack:** Kotlin 2.4.20, AGP 9.3.3 (built-in Kotlin), Gradle 9.9.0, Compose Multiplatform 1.12.2, Metro 1.5.2, JDK 21 (Temurin in CI), androidx.activity 1.13.0, XcodeGen, Xcode 27, Node >= 22 for scripts.

**Spec:** `docs/superpowers/specs/2026-11-18-kmp-migration-design.md`, phases 9 to 11 of section 7 and owner decisions 3, 4 and 6. Its "Owner decisions" and "House rule: immutable collections" sections override everything above them. The ledger `.superpowers/sdd/2026-11-18-showcase-app-and-web/progress.md` holds rulings F1 to F21 and later ones; they bind this plan too (most relevant: F2 Metro allowlist, F12 `gh release upload --clobber`, F13 no `workflow_dispatch` on `master.yml`, F14 ship only on a new version, F19 thin host shims, F21 Compose UI tests stay in `jvmTest`).

**Ruling N1 (2026-11-30, replaces F19 for iOS only):** the iOS graph and launcher (`IosAppGraph.kt`, `MainViewController.kt`) live in `:client`'s `iosMain`, the Nyx and baro pattern, because iOS has no Kotlin host module. They stay a shim: `createGraph` and `ComposeUIViewController`, no logic, no UI. F19 is unchanged for desktop, web and Android. Metro on iOS is unproven in the house repos (baro uses Koin, Nyx has no graph in `iosMain`), so Task 10's graph test is the first thing Phase 11 runs; if it fails, the implementer stops and reports instead of working around it. Copy this ruling into the ledger when Batch D starts.

**Reference repos (read, never modify):**
- `/Users/slothie/IdeaProjects/hr-system-kmp`: primary. Port `androidApp/` and the `nativeDistributions` block of `desktopApp/build.gradle.kts`. "Port" means: copy, rename `hr`/`Hr` to `ld`/`Ld`, package root `dev.slothiesmooth.hrsystem` to `dev.slothiesmooth.linksdetektor`, apply the listed changes, nothing else.
- `/Users/slothie/IdeaProjects/Nyx`: `client/iosApp/project.yml` (XcodeGen), `.github/workflows/release.yml` (installer jobs: hdiutil retry, unsigned file naming), `.github/workflows/_ios.yml` (konan cache, already in this repo's `_apple.yml`).
- `/Users/slothie/IdeaProjects/baro`: `iosApp/` Swift files and `client/src/iosMain/.../MainViewController.kt` (camelCase `mainViewController()`).

**What the references lack (decided here, from the tools themselves):**
- hr has no iOS host and no CI. The iOS host follows Nyx (XcodeGen) and baro (Swift shell); Metro on iOS follows this repo's own host pattern.
- No reference builds `.rpm`, signs or notarizes. Those use the Compose plugin's own properties, read from the 1.12.2 plugin jar: `compose.desktop.mac.sign`, `compose.desktop.mac.signing.identity`, `compose.desktop.mac.signing.keychain`, `compose.desktop.mac.notarization.appleID|password|teamID`.
- Nyx installs WiX with Chocolatey. Not needed: the 1.12.2 plugin downloads `wix311-binaries.zip` itself.
- Nyx releases from a tag push. This repo releases from a `master` push, so the jobs here extend `master.yml` instead of copying `release.yml`.

**What the shared UI already does at width breakpoints (checked 2026-11-30):** `LdSidePaneFrom = 720.dp`. The page gutter is 24 dp from 720 dp of window width, else 16 dp. The list and the detail sit side by side when the *body* is at least 720 dp wide, which is a window of 768 dp or more; below that the detail opens in a bottom sheet. Detail rows stack when a value column would be under 136 dp. Content is capped at 1360 dp. Two gaps this plan closes in common code (Task 6): the screen applies no window insets, and it never scrolls, so a phone with the keyboard open squeezes the results to nothing.

**Precondition:** `./gradlew detektCheck jvmTest :webApp:wasmJsBrowserTest` passes on `feature/showcase-app` at `7a40b49` or later. If it does not, stop and report.

## Owner decisions

Each has a recommended answer, and every task is written so the recommended answer works with no owner action: where a secret is missing, the step is skipped with a warning, never failed.

| # | Decision | Recommended | What it means, and the alternative |
|---|---|---|---|
| D1 | macOS signing and notarization | Ship unsigned now. Signing and notarization are wired and run only when the secrets exist. | Unsigned file is named `...-macos-arm64-unsigned.dmg`. On first launch the user sees "Apple could not verify Links Detektor is free of malware"; they click Done, then System Settings, Privacy & Security, Open Anyway. To turn signing on: Apple Developer Program (99 USD a year), a Developer ID Application certificate, and secrets `MACOS_CERT_P12_BASE64`, `MACOS_CERT_PASSWORD`, `MACOS_SIGN_IDENTITY`, `MACOS_NOTARY_APPLE_ID`, `MACOS_NOTARY_PASSWORD` (app-specific password), `MACOS_NOTARY_TEAM_ID`. |
| D2 | Windows code signing | Ship unsigned now. A `signtool` step is wired and runs only when the secrets exist. | Unsigned files are named `...-windows-x64-unsigned.exe|.msi`. The user sees SmartScreen "Windows protected your PC"; they click More info, then Run anyway. Secrets: `WINDOWS_CERT_PFX_BASE64`, `WINDOWS_CERT_PASSWORD`. Caveats: only the installer is signed, not the launcher inside it; certificates issued since 2023 live on hardware or cloud HSMs, so a PFX may not be obtainable, in which case this step is replaced by Azure Trusted Signing or SignPath in a follow-up. |
| D12 | Windows install scope | Per user: `perUserInstall = true`. No administrator prompt; the app goes under `%LOCALAPPDATA%` and only the installing user sees it. | Right for a small tool, and it removes a UAC prompt that would name an unknown publisher while the installer is unsigned (D2). Alternative: per machine (the jpackage default): installs under `Program Files` for every user and asks for administrator rights. Permanent-ish: switching later changes the install location and the upgrade path, so a per-machine build does not replace a per-user one; users would have to uninstall first. |
| D3 | Linux formats | `.deb`, `.rpm`, and a portable `.tar.gz` of the app folder. No `.AppImage`. | Compose's `TargetFormat.AppImage` is jpackage's unpacked app folder, not an `.AppImage` file. A real one needs `appimagetool`, a third-party binary downloaded in CI. The tarball covers distros without deb or rpm. Alternative: add `appimagetool` (pinned by sha256) later. |
| D4 | Installer architectures | macOS arm64, Windows x64, Linux x64. | One matrix row each. Intel Macs and Linux arm64 are one more row each (`macos-15-intel`, `ubuntu-24.04-arm`) when wanted. |
| D5 | Android distribution | A signed release APK on the GitHub release (sideload). No Play Store yet, no AAB. | Secrets: `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD`. Until they exist, pull requests and `develop` still build, test and R8-shrink the app; a release attaches no APK and says so with one plain notice ("Android APK not shipped: signing secrets not configured"), not a warning. No debug-key fallback: a runner's debug key changes every run, so an update would refuse to install over the last one. The keystore is permanent: losing it means users must uninstall to update. Play Store later needs a Play Console account (25 USD once) and an AAB step. |
| D6 | Android minSdk for the app | 31 (Android 12), the value already in the catalog as `android-app-minSdk` and already compiled into every feature module. | hr's floor. Lowering it is one catalog line plus a re-run of this plan's Android checks. The library stays at 23. |
| D7 | iOS distribution | Simulator only. Nothing is attached to the release. | No Apple account needed. CI also compiles the device slice unsigned so it cannot rot. TestFlight or the App Store needs the Apple Developer Program, a registered bundle id and an App Store Connect API key; that is a separate follow-up plan. |
| D8 | App icon and branding | A placeholder mark drawn from the design tokens: two linked amber (`#ffb547`) pills on the stage colour (`#0d0c0a`), generated by a script, outputs committed. | Replace later by overwriting the files listed in `branding/README.md`. Alternative: the owner supplies artwork before Task 2. |
| D9 | Version numbers a store or installer compares | Derive them from the catalog `lib` version with a stage number: alphaN = N, betaN = 30+N, rcN = 60+N, final = 99. | `3.0.0-alpha1` gives Android `versionCode` 3000001 and build `3.0.1`; `3.0.0` final gives 3000099 and `3.0.99`. Windows (`.exe`/`.msi`) and Linux (`.deb`/`.rpm`) packages carry the build number, so installing alpha2 over alpha1 upgrades in place; macOS shows `3.0.0` and carries the build number (`3.0.1`) underneath; iOS shows `3.0.0` and carries the version code (`3000001`, the same number as Android's `versionCode`) as its build; Android shows the full `3.0.0-alpha1`. Visible oddity: Windows "Apps" and `dpkg -l` show `3.0.99` for 3.0.0. Alternative: strip the suffix as hr does (`3.0.0` everywhere); then a newer pre-release MSI will not replace an older one. |
| D10 | Identifiers (permanent once shipped) | `dev.slothiesmooth.linksdetektor` for the Android applicationId, iOS bundle id and macOS bundle id. Display name "Links Detektor". Windows upgrade UUID `47A9F14F-BDDF-48B2-9974-AF8C2FBFC347`. Linux package name `links-detektor` (the name `apt` and `dnf` upgrade and remove by). | Spec decision 6 gives the root. Changing any of these later breaks in-place updates. |
| D11 | iOS project format and floor | `iosApp/project.yml` (XcodeGen) is committed; `iosApp.xcodeproj` is generated and git-ignored. Deployment target iOS 16.0. | Nyx's pattern: the repo carries a reviewable spec instead of a `pbxproj`. Cost: `brew install xcodegen` once, and `sh iosApp/generate.sh` before opening Xcode. Alternative: commit the generated project. |

## Global Constraints

- Immutable collections everywhere: `ImmutableList`/`ImmutableSet`/`ImmutableMap` (or `Persistent*`) in every signature, property, `StateFlow`, field and local. No plain `List`/`Set`/`Map`, no `mutableListOf`/`ArrayList`/`HashSet`/`HashMap`. The `bannedCollections` task (part of `detektCheck`) enforces it for every `src/**` Kotlin file, the new modules included. Metro's plain `Set`/`Map` stay confined to `BaseAppGraph.kt` and `LdViewModelFactory.kt`; do not extend that allowlist.
- Shared code first: all logic in common KMP code, all UI in Compose Multiplatform. A host module holds only its graph, its launcher and its packaging. No `if (platform == ...)`, no logic or UI in a host, no new `expect`/`actual` unless a task names it (none does).
- Swift: no force-unwrap (`!`), no `try!`, no `as!`, no implicitly-unwrapped optionals. `scripts/swift-no-force.sh` (Task 11) enforces it.
- Kotlin: never `!!`. No new `@Suppress`.
- Namespaces: app modules use `dev.slothiesmooth.linksdetektor.*`; the library stays `com.slothiesmooth.linksdetektor`. App JVM toolchain 21. Do not touch `ld.published.library` or the `:links-detektor` module.
- Versions only in `gradle/libs.versions.toml`. The app version is the catalog's `lib` entry; nothing else hard-codes a version.
- GitHub Actions: every `uses:` is pinned to a full commit SHA with a `# vX.Y.Z` comment. Reuse the SHAs already in `.github/workflows/` for actions the repo already uses (Renovate bumps them). This plan needs no new action. If one becomes necessary, take the SHA of its latest release with `gh api repos/<owner>/<repo>/releases/latest --jq .tag_name` then `gh api repos/<owner>/<repo>/git/ref/tags/<tag> --jq .object.sha`, and say so in the report.
- Releases: a `master` push publishes to Maven Central when the catalog version is new. New jobs never publish, never add `workflow_dispatch` to `master.yml`, run only when the publish job says their asset is still to ship, and attach their marker asset last. Secrets are scoped to the step that uses them. Missing secrets skip a step with a `::warning::`; they never fail a job.
- Agents never use `osascript` or screen control and never click a system dialog. Verification uses Gradle, `xcodebuild`, `xcrun simctl`, the emulator CLI, `adb` and headless checks. Where a step says **Controller check**, save the named screenshot and stop there; the controller looks at it.
- Agents do not push, open PRs, create keystores for release, or add repository secrets. Those are owner steps and are listed in the `deploy/*/README.md` files.
- Commits: one short subject line, at most 1 to 3 short body lines, no `Co-Authored-By`, no AI or assistant mention. Commits are signed; never pass `--no-gpg-sign`. Stage by path. Never stage `.idea/`, `.DS_Store`, `local.properties`, `keystore.properties`, `*.jks`.
- Gate for every task unless it states otherwise: `./gradlew detektCheck` passes in addition to the task's own commands.

## Review Focus

1. **The keyboard opens on a phone, or the window is short (phone landscape, split screen).** The results must stay usable: the page scrolls and the body keeps at least 360 dp, instead of being squeezed to zero. Pinned in Task 6 (`a short viewport gives the body its minimum and the page scrolls`, `a short window keeps the body 360 dp tall`).
2. **Status bar, notch, home indicator and rounded corners.** No text or control sits under a system bar or cutout, on either platform, in either orientation. Pinned in Task 8 (`the title sits below the status bar`) and Task 12 (`testTitleSitsBelowTheStatusBar`).
3. **Installing pre-release N+1 over pre-release N.** `3.0.0-alpha2` must replace `3.0.0-alpha1` on Windows, Linux and Android, and `3.0.0` must replace every pre-release. Pinned in Task 1 (`codes rise with every release in order`).
4. **A re-run after a partial failure, or a later fix-forward push.** A re-run attaches what is missing without re-publishing; a later commit never ships its HEAD under an already released version; a half-uploaded installer set is not mistaken for a complete one. Pinned in Task 5 (the seven `ship-needed` tests, marker attached last).
5. **No signing secrets (a fork, or the owner has not added them yet).** Every workflow stays green, unsigned files say so in their name, and the release build of the Android app, which R8 shrinks, still starts. Pinned in Task 3 (`desktop-package.sh` run with no secrets, launch check on macOS, Windows and Linux), Task 8 (`installDemo` launch check) and Task 9 (unsigned path of `_android.yml`).

---

## File Structure

```
build-logic/src/main/kotlin/LdVersion.kt                 (create) version numbers derived from the catalog `lib` entry
build-logic/src/test/kotlin/LdVersionTest.kt             (create)
build-logic/build.gradle.kts                             (modify: test deps)
scripts/make-icons.mjs, make-icons.test.mjs              (create) draws the placeholder mark; packs .ico and .icns
scripts/ship-needed.mjs, ship-needed.test.mjs            (create) the release gate, as a tested function
scripts/desktop-package.sh, desktop-smoke.sh             (create) build, sign-if-possible, rename, smoke-launch
scripts/swift-no-force.sh                                (create) Swift force-unwrap gate
branding/README.md, branding/icon-1024.png               (create) what the mark is and which files to replace
desktopApp/build.gradle.kts, src/main/.../Main.kt        (modify) nativeDistributions, window icon
desktopApp/icons/app.{icns,ico,png}, src/main/resources/app-icon.png   (create, generated)
shared/design-library/.../molecules/LdHeaderBody.kt      (create) header over a body with a minimum height
feature/detektor/client/basic/.../DetektorScreen.kt      (modify) insets, page scroll
androidApp/                                              (create) build.gradle.kts, proguard-rules.pro, manifest, res, LdApplication, AndroidAppGraph, MainActivity, tests
client/build.gradle.kts                                  (modify) iOS framework, version xcconfig task
client/src/iosMain/.../IosAppGraph.kt, MainViewController.kt, client/src/iosTest/.../IosAppGraphTest.kt   (create)
iosApp/                                                  (create) project.yml, generate.sh, README.md, iosApp/*.swift, Info.plist, Assets.xcassets, iosAppUITests/
deploy/desktop/README.md, deploy/android/README.md       (create) install notes, secrets, manual recovery
.github/workflows/_desktop.yml, _android.yml             (create) reusable
.github/workflows/_build.yml, _apple.yml, ci.yml, develop.yml, master.yml   (modify)
gradle/libs.versions.toml, settings.gradle.kts, build.gradle.kts, .gitignore, README.md   (modify)
```

Batches for the usual process (Sonnet implements, Opus reviews): **A** = Tasks 1 to 3, **B** = Tasks 4 to 5 (Phase 9 ends), **C** = Tasks 6 to 9 (Phase 10), **D** = Tasks 10 to 13 (Phase 11).

---

# Phase 9: desktop native installers

### Task 1: `LdVersion`, the numbers every packager compares

**Files:**
- Create: `build-logic/src/main/kotlin/LdVersion.kt`
- Test: `build-logic/src/test/kotlin/LdVersionTest.kt`
- Modify: `build-logic/build.gradle.kts`, `.github/workflows/_build.yml`

**Interfaces:**
- Produces (default package, visible to every module build script because the root project applies `ld.detekt`):

```kotlin
data class LdVersion(val major: Int, val minor: Int, val patch: Int, val stage: Int) {
    val marketing: String   // "3.0.0"
    val code: Int           // major * 1_000_000 + minor * 10_000 + patch * 100 + stage
    val build: String       // "$major.$minor.${patch * 100 + stage}"
    companion object { fun parse(lib: String): LdVersion }
}
```

- [ ] **Step 1: Add test support to `build-logic/build.gradle.kts`:** `testImplementation(kotlin("test"))` and `tasks.test { useJUnitPlatform() }`.

- [ ] **Step 2: Write the failing tests** in `LdVersionTest`:

```kotlin
private val ordered = arrayOf(
    "3.0.0-alpha1", "3.0.0-alpha2", "3.0.0-beta1", "3.0.0-rc1", "3.0.0", "3.0.1-alpha1", "3.0.1", "3.1.0-alpha1", "4.0.0",
)

@Test fun `alpha1 of 3_0_0`() = LdVersion.parse("3.0.0-alpha1").let {
    assertEquals("3.0.0", it.marketing); assertEquals(3_000_001, it.code); assertEquals("3.0.1", it.build)
}
@Test fun `beta, rc and final stages`() {
    assertEquals(3_000_032, LdVersion.parse("3.0.0-beta2").code)
    assertEquals(3_000_061, LdVersion.parse("3.0.0-rc1").code)
    assertEquals(3_000_099, LdVersion.parse("3.0.0").code)
    assertEquals("3.0.99", LdVersion.parse("3.0.0").build)
    assertEquals("3.12.499", LdVersion.parse("3.12.4").build)
}
@Test fun `codes rise with every release in order`()   // zipWithNext over `ordered`: code strictly increases, and so does the last number of `build` within one major.minor
@Test fun `bad versions are rejected`()                 // each throws IllegalArgumentException: "", "3.0", "v3.0.0", "3.0.0-SNAPSHOT", "3.0.0-alpha0", "3.0.0-alpha30", "3.0.0-rc30", "0.1.0", "3.100.0", "3.0.100"
```

`build-logic` is build tooling: it has no immutable-collections dependency and the guard excludes it (ledger, Batch A ruling on build scripts). Use arrays here rather than adding a dependency.

- [ ] **Step 3: Run** `./gradlew -p build-logic test`. Expected: FAIL, `LdVersion` unresolved.

- [ ] **Step 4: Implement `LdVersion`.** Accepted form: `^(\d+)\.(\d+)\.(\d+)(?:-(alpha|beta|rc)(\d+))?$`, the same shape `master.yml` checks. Stage: `alphaN` = N, `betaN` = 30 + N, `rcN` = 60 + N, each with N in 1..29; no suffix = 99. `require` major >= 1 (jpackage rejects a leading 0 on macOS), minor and patch in 0..99.

- [ ] **Step 5: Run** `./gradlew -p build-logic test`. Expected: `BUILD SUCCESSFUL`, 4 tests.

- [ ] **Step 6: Run it in CI.** In `_build.yml`, add a step before "Detekt, tests and ABI check": `name: Build logic tests`, `run: ./gradlew -p build-logic test`.

- [ ] **Step 7: Commit**

```bash
git add build-logic .github/workflows/_build.yml
git commit -m "Derive installer and store version numbers from the catalog version"
```

---

### Task 2: The placeholder mark and the desktop icon set

**Files:**
- Create: `scripts/make-icons.mjs`, `scripts/make-icons.test.mjs`, `branding/README.md`
- Create (generated by the script, committed): `branding/icon-1024.png`, `desktopApp/icons/app.png`, `desktopApp/icons/app.ico`, `desktopApp/icons/app.icns`, `desktopApp/src/main/resources/app-icon.png`
- Modify: `.github/workflows/_build.yml`

**Interfaces:**
- Produces: the five files above. Task 3 points `nativeDistributions` and the window at them; Task 7 redraws the same mark as an Android vector; Task 11 copies `branding/icon-1024.png` into the iOS asset catalog.
- Produces (exports of `make-icons.mjs`, used by its tests): `render(size, variant): Buffer` (RGBA, `variant` is `"full"` or `"desktop"`), `encodePng(rgba, size): Buffer`, `packIco(rgbaBySize): Buffer`, `packIcns(pngsBySize): Buffer`, `main(outRoot): void`.

The mark, in a 1024 unit square (scale for other sizes):
- `"full"`: every pixel opaque stage `#0d0c0a`.
- `"desktop"`: transparent, except a rounded square from 100 to 924 on both axes with corner radius 184, filled `#0d0c0a`; the glyph is scaled by 0.8 about the centre.
- Glyph, amber `#ffb547`: two pill outlines. Each pill's centre line is a 320 by 184 rounded rectangle with radius 92; stroke width 64. Centres at (392, 512) and (632, 512). The pair is rotated 45 degrees anticlockwise about (512, 512).
- Render with a signed distance function (a pixel is amber where `abs(sdRoundRect) <= 32`), 4 by 4 supersampling for the edges. No dependencies: `node:zlib` for the PNG `IDAT`, a table CRC-32 for the chunks.

Outputs of `main(outRoot)`: `branding/icon-1024.png` (`full`, 1024); `desktopApp/icons/app.png` (`desktop`, 512); `desktopApp/src/main/resources/app-icon.png` (`desktop`, 256); `desktopApp/icons/app.ico` (`desktop` at 16, 24, 32, 48, 64 and 256: the five sizes under 256 as 32-bit BMP entries, 256 as a PNG entry; Windows itself reads PNG at any size, but resource compilers and some installer tooling accept PNG only for 256, and this file cannot be tried on Windows locally). A BMP entry is a 40-byte `BITMAPINFOHEADER` (width = size, height = 2 * size, planes 1, 32 bits, no compression), then the BGRA rows bottom-up, then a 1-bit AND mask of zeros with each row padded to 32 bits; `desktopApp/icons/app.icns` (`desktop` PNGs as `ic07` 128, `ic08` 256, `ic09` 512, `ic10` 1024).

- [ ] **Step 1: Write the failing tests** (`node:test`, same style as `scripts/wasm-size.test.mjs`):
  - `the full mark is opaque stage at the corners`: `render(64, "full")` pixel (0,0) is `13,12,10,255`.
  - `the desktop mark is transparent at the corners and stage inside`: `render(64, "desktop")` pixel (0,0) alpha 0; pixel (32, 8) is `13,12,10,255`.
  - `the glyph is amber and covers a sensible share`: in `render(256, "full")` the count of pixels equal to `255,181,71,255` is between 3% and 20% of the canvas.
  - `the mark is symmetric about its centre`: for `render(128, "full")`, pixel (x, y) equals pixel (127 - x, 127 - y) for every x, y.
  - `encodePng writes a readable PNG`: bytes 0..7 are the PNG signature; IHDR width and height are the size; `zlib.inflateSync` of the IDAT payload has length `size * (size * 4 + 1)`.
  - `packIco lists six images`: reserved 0, type 1, count 6, and each directory entry's offset plus length stays inside the buffer.
  - `small ico entries are bitmaps and the 256 entry is a png`: for 16, 24, 32, 48 and 64 the entry's data starts with the little-endian header size 40, its width field is the size and its height field twice the size, and its length is `40 + size * size * 4 + size * ceil(size / 32) * 4`; the 256 entry's data starts with the PNG signature and its directory width and height bytes are 0.
  - `packIcns is a well-formed container`: starts with `icns`, the big-endian length at bytes 4..7 equals the buffer length, and it contains the four type codes.
  - `output is deterministic`: `main` run twice into two temp folders gives byte-identical files.

- [ ] **Step 2: Run** `node --test scripts/make-icons.test.mjs`. Expected: FAIL, module not found.

- [ ] **Step 3: Implement `scripts/make-icons.mjs`** to the interface and geometry above. CLI: `node scripts/make-icons.mjs` writes into the repo root; the module does nothing on import (guard `main` behind an `import.meta.url` check, as `wasm-size.mjs` does).

- [ ] **Step 4: Run** `node --test scripts/make-icons.test.mjs`. Expected: 9 tests pass.

- [ ] **Step 5: Generate and check the files.**

Run: `node scripts/make-icons.mjs && sips -g pixelWidth -g hasAlpha branding/icon-1024.png desktopApp/icons/app.png && iconutil -c iconset desktopApp/icons/app.icns -o build/app.iconset && ls build/app.iconset`
Expected: widths 1024 and 512; `iconutil` exits 0 and lists four or more PNGs (it proves macOS reads the `.icns`).
**Controller check:** `branding/icon-1024.png` and `desktopApp/icons/app.png`.

- [ ] **Step 6: Write `branding/README.md`:** what the mark is (decision D8), that the files are generated by `node scripts/make-icons.mjs`, and the list of files to overwrite when real artwork arrives: the five above plus, once they exist, `androidApp/src/main/res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml` and `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png`.

- [ ] **Step 7: CI.** In `_build.yml`, change the "Size script tests" step to `name: Script tests`, `run: node --test scripts/*.test.mjs` (the shell expands the glob; a bare directory argument is not accepted by every Node line, and CI runs Node 22).

- [ ] **Step 8: Commit**

```bash
git add scripts/make-icons.mjs scripts/make-icons.test.mjs branding desktopApp/icons desktopApp/src/main/resources/app-icon.png .github/workflows/_build.yml
git commit -m "Add the placeholder app mark and desktop icon set"
```

---

### Task 3: `nativeDistributions`, the packaging script and a launch smoke check

**Files:**
- Modify: `desktopApp/build.gradle.kts`, `desktopApp/src/main/kotlin/dev/slothiesmooth/linksdetektor/desktop/Main.kt`, `.gitignore`
- Create: `scripts/desktop-package.sh`, `scripts/desktop-smoke.sh`

**Interfaces:**
- Consumes: `LdVersion.parse(libs.versions.lib.get())` (Task 1); icons (Task 2); `APP_TITLE` from `:client`.
- Produces: Gradle tasks `:desktopApp:packageDmg|packageExe|packageMsi|packageDeb|packageRpm|createDistributable`.
- Produces: `bash scripts/desktop-package.sh <macos-arm64|windows-x64|linux-x64>` writes final-named files into `build/desktop-dist/` and prints one path per line. `VERSION` defaults to the catalog `lib` value. File names:
  - `links-detektor-desktop-$VERSION-macos-arm64[-unsigned].dmg`
  - `links-detektor-desktop-$VERSION-windows-x64[-unsigned].exe` and `.msi`
  - `links-detektor-desktop-$VERSION-linux-x64.deb`, `.rpm`, `.tar.gz`
- Produces: `bash scripts/desktop-smoke.sh <launcher-path>` exits 0 when the app is still running after 20 s and its output has no line matching `Exception in thread|Caused by:|Failed to launch JVM`; it then stops the app. `desktop-package.sh` runs it on all three systems. It passes its environment on to the app, so `SKIKO_RENDER_API=SOFTWARE` (set by CI) reaches Skiko.
- Optional environment read by `desktop-package.sh`: `MACOS_SIGN_IDENTITY`, `MACOS_KEYCHAIN`, `MACOS_NOTARY_APPLE_ID`, `MACOS_NOTARY_PASSWORD`, `MACOS_NOTARY_TEAM_ID`, `WINDOWS_CERT_PFX` (a file path), `WINDOWS_CERT_PASSWORD`.

- [ ] **Step 1: Add the `nativeDistributions` block** inside `compose.desktop.application` in `desktopApp/build.gradle.kts` (keep `mainClass` and `javaHome`; update the `javaHome` comment to say it also packages with that JDK, which has jpackage):

```kotlin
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
```

`MIT` is the SPDX id of the repo's `LICENSE`, and the maintainer address is the public one in the POM block of `links-detektor/build.gradle.kts` (both checked 2026-11-30); if either file has changed, follow the file. Add `import org.jetbrains.compose.desktop.application.dsl.TargetFormat` at the top of the script, as hr has it.

- [ ] **Step 2: Give the window its icon** in `Main.kt`, as hr's `Main.kt` does: `icon = BitmapPainter(useResource("app-icon.png", ::loadImageBitmap))`, created once before `application {}`. Nothing else changes.

- [ ] **Step 3: Check the runtime modules have not drifted.**

Run: `./gradlew :desktopApp:suggestRuntimeModules -q`
Expected: `modules("java.instrument", "jdk.unsupported")`. If it prints more, use what it prints in Step 1 and fix the comment's date.

- [ ] **Step 4: Write `scripts/desktop-smoke.sh`** (`#!/usr/bin/env bash`, `set -euo pipefail`): start `"$1"` in the background with stdout and stderr to a temp log, sleep 20, fail with the log printed if the process is gone (`kill -0`) or the log matches `Exception in thread|Caused by:|Failed to launch JVM` (`grep -E`), otherwise `kill` it and print `smoke ok`. The pattern is narrow on purpose: an uncaught crash or a launcher failure fails the check, while a renderer line such as Skiko falling back from the GPU does not. The process still being alive is the main signal; a Windows GUI launcher may write nothing at all.

- [ ] **Step 5: Write `scripts/desktop-package.sh`** (`#!/usr/bin/env bash`, `set -euo pipefail`, run from the repo root; read every optional variable as `${NAME:-}`, since `set -u` is on and Step 7 runs with them unset):
  - `VERSION` from the environment, else `grep -m1 '^lib = ' gradle/libs.versions.toml | cut -d'"' -f2`. `OUT=build/desktop-dist`; recreate it. `BIN=desktopApp/build/compose/binaries/main`.
  - `macos-arm64`: build args are `:desktopApp:packageDmg`, plus `-Pcompose.desktop.mac.sign=true -Pcompose.desktop.mac.signing.identity="$MACOS_SIGN_IDENTITY"` (and `-Pcompose.desktop.mac.signing.keychain="$MACOS_KEYCHAIN"` when set) when `MACOS_SIGN_IDENTITY` is non-empty. Run Gradle up to three times, 30 s apart (hdiutil fails now and then on hosted runners; Nyx does the same). Then `codesign --verify --deep --strict "$BIN/app/Links Detektor.app"` must pass. When `MACOS_NOTARY_APPLE_ID` is non-empty and the build was signed, run `:desktopApp:notarizeDmg` with the same signing `-P` arguments as the package run plus the three `-Pcompose.desktop.mac.notarization.*` properties (without the signing arguments Gradle sees changed inputs and re-packages the DMG unsigned before submitting it). Run `scripts/desktop-smoke.sh "$BIN/app/Links Detektor.app/Contents/MacOS/Links Detektor"`. Copy the one `$BIN/dmg/*.dmg` to its final name, with `-unsigned` unless signed.
  - `windows-x64`: `:desktopApp:packageExe :desktopApp:packageMsi`. When `WINDOWS_CERT_PFX` is non-empty, find the newest x64 `signtool.exe` under `/c/Program Files (x86)/Windows Kits/10/bin` and run `signtool sign //f "$WINDOWS_CERT_PFX" //p "$WINDOWS_CERT_PASSWORD" //fd SHA256 //tr http://timestamp.digicert.com //td SHA256` on both files. Run `scripts/desktop-smoke.sh "$BIN/app/Links Detektor/Links Detektor.exe"` (the app image `packageExe` builds on the way; Git Bash can start it and `kill` it). Copy `$BIN/exe/*.exe` and `$BIN/msi/*.msi` to their final names, with `-unsigned` unless signed.
  - `linux-x64`: `:desktopApp:packageDeb :desktopApp:packageRpm :desktopApp:createDistributable`. `tar -C "$BIN/app" -czf "$OUT/links-detektor-desktop-$VERSION-linux-x64.tar.gz" .`. Copy `$BIN/deb/*.deb` and `$BIN/rpm/*.rpm` to their final names. Check `dpkg-deb --info` on the deb prints `Package: links-detektor`. Smoke-launch the app image, `"$BIN/app/Links Detektor/bin/Links Detektor"`: directly when `DISPLAY` is set, otherwise as `xvfb-run -a bash scripts/desktop-smoke.sh <launcher>`; when neither a display nor `xvfb-run` exists, fail with a message naming the `xvfb` package.
  - Last: fail unless `$OUT` holds exactly 1, 2 or 3 files for the three ids, each over 20 MB; print the paths.
  - Any other argument: usage on stderr, exit 2.

- [ ] **Step 6: Ignore local signing material.** Append to `.gitignore`: `keystore.properties`, `*.jks`, `*.p12`, `*.pfx`, `local.properties`.

- [ ] **Step 7: Verify on this Mac, with no signing variables set** (Review Focus 5).

Run: `env -u MACOS_SIGN_IDENTITY -u MACOS_NOTARY_APPLE_ID bash scripts/desktop-package.sh macos-arm64`
Expected: `smoke ok`, then one line `build/desktop-dist/links-detektor-desktop-<lib version>-macos-arm64-unsigned.dmg`.
jpackage lays out the DMG window with its own Finder script; macOS may ask for Automation permission. Do not answer the prompt: jpackage gives up on the layout after its timeout and still writes the DMG. If the run has not finished after 15 minutes, stop it, run `./gradlew :desktopApp:createDistributable` and the smoke script by hand, and report that `packageDmg` is unverified locally.

Run: `APP="desktopApp/build/compose/binaries/main/app/Links Detektor.app"; plutil -extract CFBundleIdentifier raw "$APP/Contents/Info.plist"; plutil -extract CFBundleShortVersionString raw "$APP/Contents/Info.plist"; plutil -extract CFBundleVersion raw "$APP/Contents/Info.plist"; grep MODULES "$APP/Contents/runtime/Contents/Home/release"; codesign -dv "$APP" 2>&1 | grep -i signature`
Expected: `dev.slothiesmooth.linksdetektor`; `LdVersion.marketing` of the catalog version (today `3.0.0`); its `build` (today `3.0.1`); a `MODULES=` line containing `java.base`, `java.desktop`, `java.instrument`, `jdk.unsupported` and no `java.sql` (the JRE is trimmed); `Signature=adhoc`.
Run: `bash scripts/desktop-package.sh nope; echo $?`. Expected: usage text, `2`.
Run: `./gradlew :desktopApp:tasks --all -q | grep -E 'packageDmg|packageExe|packageMsi|packageDeb|packageRpm|notarizeDmg'`. Expected: all six names.
Run: `./gradlew detektCheck :desktopApp:test`. Expected: `BUILD SUCCESSFUL`.
**Controller check:** open the DMG and launch the app (icon in the Dock, window icon, first-launch warning as in D1).

- [ ] **Step 8: Commit**

```bash
git add desktopApp/build.gradle.kts desktopApp/src/main/kotlin scripts/desktop-package.sh scripts/desktop-smoke.sh .gitignore
git commit -m "Package the desktop app as native installers"
```

---

### Task 4: `_desktop.yml`, the three-runner matrix

**Files:**
- Create: `.github/workflows/_desktop.yml`
- Modify: `.github/workflows/ci.yml`, `.github/workflows/develop.yml`

**Interfaces:**
- Consumes: `scripts/desktop-package.sh` (Task 3).
- Produces: a reusable workflow (`on: workflow_call`) with optional secrets `MACOS_CERT_P12_BASE64`, `MACOS_CERT_PASSWORD`, `MACOS_SIGN_IDENTITY`, `MACOS_NOTARY_APPLE_ID`, `MACOS_NOTARY_PASSWORD`, `MACOS_NOTARY_TEAM_ID`, `WINDOWS_CERT_PFX_BASE64`, `WINDOWS_CERT_PASSWORD` (all `required: false`). It uploads three artifacts named `links-detektor-desktop-macos-arm64`, `-windows-x64`, `-linux-x64`, each holding the final-named files, `retention-days: 7`, `if-no-files-found: error`.

- [ ] **Step 1: Write `_desktop.yml`.** One job `package`, `name: Desktop installers (${{ matrix.id }})`, `runs-on: ${{ matrix.os }}`, `timeout-minutes: 45` (hdiutil can hang), `defaults.run.shell: bash`, `strategy.fail-fast: false`, matrix `include`: `{ os: macos-latest, id: macos-arm64 }`, `{ os: windows-latest, id: windows-x64 }`, `{ os: ubuntu-latest, id: linux-x64 }`. Steps:
  1. `actions/checkout` with `persist-credentials: false`, `actions/setup-java` (temurin 21), `gradle/actions/setup-gradle`, at the SHAs `_build.yml` uses. Temurin matters: the Compose plugin refuses a Homebrew JDK on macOS, for good reason.
  2. Linux only (`if: runner.os == 'Linux'`): `command -v rpmbuild >/dev/null || { sudo apt-get update && sudo apt-get install -y rpm; }` and the same pattern for `fakeroot` and for `xvfb-run` (package `xvfb`), which the launch check runs under.
  3. macOS only, "Import signing certificate": step `env` takes `MACOS_CERT_P12_BASE64` and `MACOS_CERT_PASSWORD` from secrets. When `MACOS_CERT_P12_BASE64` is empty: `echo "::warning::macOS installer is unsigned: no signing certificate secret."` and stop the step. Otherwise:

```bash
KEYCHAIN="$RUNNER_TEMP/ld-signing.keychain-db"; KPASS=$(openssl rand -hex 16)
security create-keychain -p "$KPASS" "$KEYCHAIN"
security set-keychain-settings -lut 21600 "$KEYCHAIN"
security unlock-keychain -p "$KPASS" "$KEYCHAIN"
echo "$MACOS_CERT_P12_BASE64" | base64 --decode > "$RUNNER_TEMP/cert.p12"
security import "$RUNNER_TEMP/cert.p12" -k "$KEYCHAIN" -P "$MACOS_CERT_PASSWORD" -T /usr/bin/codesign
security set-key-partition-list -S apple-tool:,apple: -s -k "$KPASS" "$KEYCHAIN" >/dev/null
security list-keychains -d user -s "$KEYCHAIN" $(security list-keychains -d user | tr -d '"')
rm -f "$RUNNER_TEMP/cert.p12"
echo "MACOS_KEYCHAIN=$KEYCHAIN" >> "$GITHUB_ENV"
echo "MACOS_SIGNING=true" >> "$GITHUB_ENV"
```

  4. Windows only, "Decode signing certificate": step `env` takes `WINDOWS_CERT_PFX_BASE64`. Empty: the same kind of warning. Otherwise decode to `$RUNNER_TEMP/cert.pfx` and `echo "WINDOWS_CERT_PFX=$RUNNER_TEMP/cert.pfx" >> "$GITHUB_ENV"`.
  5. "Package": `run: bash scripts/desktop-package.sh ${{ matrix.id }}`. Step `env`: `MACOS_SIGN_IDENTITY: ${{ env.MACOS_SIGNING == 'true' && secrets.MACOS_SIGN_IDENTITY || '' }}`; each of the three `MACOS_NOTARY_*` as `${{ matrix.id == 'macos-arm64' && secrets.MACOS_NOTARY_... || '' }}`; `WINDOWS_CERT_PASSWORD: ${{ matrix.id == 'windows-x64' && secrets.WINDOWS_CERT_PASSWORD || '' }}`. Also `SKIKO_RENDER_API: SOFTWARE`, so the launch check on a runner without a usable GPU renders in software instead of logging a failed GPU start. A leg only ever holds its own platform's secrets, and no secret appears in any other step.
  6. "Remove signing material", `if: always()`: delete `$RUNNER_TEMP/cert.pfx` and, when `MACOS_KEYCHAIN` is set, `security delete-keychain "$MACOS_KEYCHAIN"`.
  7. `actions/upload-artifact` (the SHA `_build.yml` uses): `name: links-detektor-desktop-${{ matrix.id }}`, `path: build/desktop-dist/*`.

- [ ] **Step 2: Call it from `ci.yml` and `develop.yml`** as a job `desktop` with `permissions: { contents: read }` and `uses: ./.github/workflows/_desktop.yml`, passing no secrets. This is the proof that a build with no secrets is green.

- [ ] **Step 3: Verify**

Run: `for f in _desktop ci develop; do ruby -ryaml -e 'YAML.load_file(ARGV[0]); puts "ok"' .github/workflows/$f.yml; done`
Expected: `ok` three times.
Run: `grep -nE 'uses: [^.]' .github/workflows/_desktop.yml | grep -vE '@[0-9a-f]{40} # v[0-9]+\.[0-9]+\.[0-9]+'`
Expected: no output (every action is SHA-pinned with a version comment).
Run: `grep -n 'secrets\.' .github/workflows/_desktop.yml`
Expected: every hit is inside a step-level `env:` block of steps 3, 4 or 5.
The runs themselves happen when the owner pushes; the Windows and Linux legs, their launch checks included, cannot be run here. Say so in the report. A red first run on the pull request is accepted (coordinator ruling): fix the launch check there, do not remove it.

- [ ] **Step 4: Commit**

```bash
git add .github/workflows/_desktop.yml .github/workflows/ci.yml .github/workflows/develop.yml
git commit -m "Build desktop installers on a macOS, Windows and Linux matrix"
```

---

### Task 5: The ship gate as a tested script, and installers on the release

**Files:**
- Create: `scripts/ship-needed.mjs`, `scripts/ship-needed.test.mjs`, `deploy/desktop/README.md`
- Modify: `.github/workflows/master.yml`, `README.md`

**Interfaces:**
- Consumes: `_desktop.yml` (Task 4); the `publish` job of `master.yml` (`ALREADY_PUBLISHED`, `VERSION`, outputs `version` and `web_needed`).
- Produces: `decide({ state, assets, tagSha, headSha, markers, notConfigured }): { outputs, warnings, notices }` exported from `ship-needed.mjs`. `notConfigured` maps an output name to the reason it cannot ship in this repository at all; such an output is always `false`, its marker is never looked for, it never produces a warning, and its reason is returned once in `notices`. `state` is `"new"` (this run made the release), `"found"` (the release exists) or `"missing"`. `assets` is an array of asset names. `markers` maps an output name to the asset whose presence means "shipped". `outputs` maps each name to `true` or `false`.
- Produces: CLI `node scripts/ship-needed.mjs --state S --assets FILE --tag-sha SHA --head-sha SHA --version V --output FILE name=asset ...`: appends `name=true|false` lines to `--output` and prints each warning to stdout as `::warning::...` and each notice as `::notice::...`. Optional, repeatable `--not-configured "name=reason"`, which must come before the `name=asset` arguments.
- Produces: `publish` job outputs `web_needed`, `desktop_needed`, `android_needed`; marker assets `links-detektor-web-$VERSION.zip`, `links-detektor-desktop-$VERSION.sha256`, `links-detektor-android-$VERSION.apk` (the last is used by Task 9).

The rule, unchanged from the reviewed `web` gate: ship when this run made the release; or when the release exists, the marker is absent and the tag still points at this commit. Otherwise do not ship, and warn. One addition: an output whose signing is not configured (Android without a keystore, decision D5) is not part of the gate at all. It reports a plain notice and never the manual-recovery warning, so a repository without the secrets is not warned on every push.

- [ ] **Step 1: Write the failing tests** (Review Focus 4):
  - `a new release ships everything`: `state: "new"` gives every output `true`, no warnings, no notices.
  - `a shipped asset is not shipped again`: `found`, marker present gives `false`, no warning for it.
  - `a re-run on the tagged commit ships what is missing`: `found`, marker absent, `tagSha === headSha` gives `true`.
  - `a later commit never ships under the old version`: `found`, marker absent, `tagSha !== headSha` (and also `tagSha: ""`) gives `false` and one warning naming the output and the version.
  - `a missing release ships nothing`: `missing` gives every output `false` and exactly one warning.
  - `an output that is not configured is never expected`: with `notConfigured: { android_needed: "Android APK not shipped: signing secrets not configured" }`, each of `new`, `found` with the tag on this commit, `found` with the tag elsewhere, and `missing` gives `android_needed` `false`, exactly that one notice, and no warning that names `android_needed`; the other outputs are what they would be without it.
  - `the cli appends to the output file`: run `main` with a temp `--output`; the file ends with `web_needed=true\ndesktop_needed=false\n` for a matching input.

- [ ] **Step 2: Run** `node --test scripts/ship-needed.test.mjs`. Expected: FAIL, module not found.

- [ ] **Step 3: Implement `scripts/ship-needed.mjs`.** No dependencies. Asset names match whole lines exactly. Unknown or missing arguments exit 2.

- [ ] **Step 4: Run** `node --test scripts/*.test.mjs`. Expected: all script tests pass (wasm-size, make-icons, ship-needed).

- [ ] **Step 5: Replace the gate step in `master.yml`.** The step "Check whether the web app is still to ship" becomes (keep its comment, widened to "the web app, the desktop installers and the Android app"):

```yaml
      - name: Check what is still to ship
        id: ship
        run: |
          : > "$RUNNER_TEMP/assets.txt"
          if [ "$ALREADY_PUBLISHED" = "false" ]; then STATE=new
          elif gh release view "$VERSION" --json assets --jq '.assets[].name' > "$RUNNER_TEMP/assets.txt" 2>/dev/null; then STATE=found
          else STATE=missing
          fi
          TAG_SHA=$(gh api "repos/$GITHUB_REPOSITORY/commits/$VERSION" --jq .sha 2>/dev/null || true)
          NOT_CONFIGURED=()
          [ "$ANDROID_SIGNING" = "true" ] || NOT_CONFIGURED=(--not-configured "android_needed=Android APK not shipped: signing secrets not configured")
          node scripts/ship-needed.mjs --state "$STATE" --assets "$RUNNER_TEMP/assets.txt" \
            --tag-sha "$TAG_SHA" --head-sha "$GITHUB_SHA" --version "$VERSION" --output "$GITHUB_OUTPUT" \
            "${NOT_CONFIGURED[@]}" \
            "web_needed=links-detektor-web-$VERSION.zip" \
            "desktop_needed=links-detektor-desktop-$VERSION.sha256" \
            "android_needed=links-detektor-android-$VERSION.apk"
        env:
          GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
          # Only whether the keystore secret exists reaches this step, never its value.
          ANDROID_SIGNING: ${{ secrets.ANDROID_KEYSTORE_BASE64 != '' }}
```

The step keeps the runner's default shell (`bash -e`, no `-u`), which the empty `NOT_CONFIGURED` array needs on the macOS runner's bash 3.2. Job outputs become `web_needed: ${{ steps.ship.outputs.web_needed }}`, `desktop_needed: ${{ steps.ship.outputs.desktop_needed }}`, `android_needed: ${{ steps.ship.outputs.android_needed }}`. The `web` job is not edited. Node is preinstalled on the macOS runner; the script uses nothing newer than Node 18.

- [ ] **Step 6: Add two jobs to `master.yml`** after `web`, with a comment like the one above `web` (they build only when there is something to ship; signing secrets are optional; no manual trigger):

```yaml
  desktop-package:
    needs: publish
    if: needs.publish.outputs.desktop_needed == 'true'
    permissions:
      contents: read
    uses: ./.github/workflows/_desktop.yml
    secrets:
      # Each passed by name. Not `secrets: inherit`.
      MACOS_CERT_P12_BASE64: ${{ secrets.MACOS_CERT_P12_BASE64 }}
      MACOS_CERT_PASSWORD: ${{ secrets.MACOS_CERT_PASSWORD }}
      MACOS_SIGN_IDENTITY: ${{ secrets.MACOS_SIGN_IDENTITY }}
      MACOS_NOTARY_APPLE_ID: ${{ secrets.MACOS_NOTARY_APPLE_ID }}
      MACOS_NOTARY_PASSWORD: ${{ secrets.MACOS_NOTARY_PASSWORD }}
      MACOS_NOTARY_TEAM_ID: ${{ secrets.MACOS_NOTARY_TEAM_ID }}
      WINDOWS_CERT_PFX_BASE64: ${{ secrets.WINDOWS_CERT_PFX_BASE64 }}
      WINDOWS_CERT_PASSWORD: ${{ secrets.WINDOWS_CERT_PASSWORD }}

  desktop:
    name: Attach desktop installers
    needs: [publish, desktop-package]
    permissions:
      contents: write
    runs-on: ubuntu-latest
    timeout-minutes: 10
    env:
      VERSION: ${{ needs.publish.outputs.version }}
      GH_REPO: ${{ github.repository }}
      GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
    steps:
      - uses: actions/download-artifact@9000827ccba6bdab643e8b6fd33ac0654aef8333 # v8.0.2
        with:
          pattern: links-detektor-desktop-*
          merge-multiple: true
          path: dist
      # A partial set is worse than none: all six files or nothing.
      - name: Check the set is complete
        run: |
          cd dist
          [ "$(ls | wc -l)" -eq 6 ] || { echo "::error::Expected 6 installers, found: $(ls)"; exit 1; }
          sha256sum * > "$RUNNER_TEMP/links-detektor-desktop-$VERSION.sha256"
      - name: Attach installers
        run: gh release upload "$VERSION" dist/* --clobber
      # Last: this file is the marker the gate looks for, so it only exists once every installer is up.
      - name: Attach checksums
        run: gh release upload "$VERSION" "$RUNNER_TEMP/links-detektor-desktop-$VERSION.sha256" --clobber
```

`desktop` has no `if:`; it is skipped when `desktop-package` is skipped and does not run when a matrix leg fails. `desktop-package` and `android-package` carry no `timeout-minutes` of their own: a job that calls a reusable workflow cannot, so the limits sit on the jobs inside `_desktop.yml` (45) and `_android.yml` (30).

- [ ] **Step 7: Write `deploy/desktop/README.md`** with these sections: **Files on a release** (the six names and the checksum file); **Installing** (macOS: the D1 wording and that it is Apple silicon only; Windows: the D2 wording, and that the install is per user with no administrator prompt (D12); Linux: `sudo apt install ./<file>.deb`, `sudo dnf install ./<file>.rpm`, or unpack the tarball and run `Links Detektor/bin/Links Detektor`); **Turning signing on** (the secret names from D1 and D2, how to export a Developer ID certificate as base64 with `base64 -i cert.p12 | pbcopy`, and that the file names lose `-unsigned` on the next release); **Version numbers** (D9, with the table of examples from Task 1); **Manual recovery** (check out the tag; on each OS run `bash scripts/desktop-package.sh <id>`; `sha256sum` the six files into `links-detektor-desktop-<version>.sha256`; `gh release upload <version> <files> --clobber`, checksum file last; and the caveat the web README already carries: build artifacts are kept 7 days, so "re-run failed jobs" on an older run fails at the download step of the attach job, and a later push that has moved `master` past the tag makes the gate decline to ship. Both cases are this manual recovery). `deploy/web/README.md` does not name the gate step today (checked 2026-11-30), so it needs no edit; touch it only if that has changed.

- [ ] **Step 8: README.** In the "Showcase app" section add a "Download" line pointing at the releases page (`https://github.com/daksh7011/links-detektor/releases`, not `/releases/latest`: that link skips pre-releases, and every 3.0.0 build so far is one) and at `deploy/desktop/README.md` for the first-launch warning, and `./gradlew :desktopApp:packageDistributionForCurrentOS   # an installer for this machine`.

- [ ] **Step 9: Verify**

Run: `ruby -ryaml -e 'y = YAML.load_file(".github/workflows/master.yml"); puts y["jobs"].keys.join(" "); puts y["jobs"]["publish"]["outputs"].keys.join(" ")'`
Expected: `build apple windows publish web desktop-package desktop` and `version web_needed desktop_needed android_needed`.
Run: `grep -c 'workflow_dispatch' .github/workflows/master.yml; grep -n 'publishAllPublicationsToMavenCentralRepository' .github/workflows/master.yml | wc -l`
Expected: `0` and `1` (no manual trigger, one publish step, still under its `ALREADY_PUBLISHED == 'false'` guard).
Run, to prove the gate end to end with the CLI: `printf 'links-detektor-web-9.9.9.zip\n' > build/assets.txt && : > build/out.txt && node scripts/ship-needed.mjs --state found --assets build/assets.txt --tag-sha abc --head-sha abc --version 9.9.9 --output build/out.txt web_needed=links-detektor-web-9.9.9.zip desktop_needed=links-detektor-desktop-9.9.9.sha256 && cat build/out.txt`
Expected: `web_needed=false` then `desktop_needed=true`.
Run the same with `--head-sha def`. Expected: `desktop_needed=false` and a `::warning::` line on stdout.
Run the same again with `--head-sha def`, `--not-configured "android_needed=Android APK not shipped: signing secrets not configured"` before the `name=asset` arguments and a third argument `android_needed=links-detektor-android-9.9.9.apk`. Expected: `android_needed=false`, one `::notice::Android APK not shipped: signing secrets not configured` line, and no `::warning::` line that mentions `android_needed`.
Run: `git diff 7a40b49 -- .github/workflows/master.yml | grep '^[-+]' | grep -c 'wrangler\|Smoke check\|Package$'`. Expected: `0` (the `web` job's steps are untouched).

- [ ] **Step 10: Commit**

```bash
git add scripts/ship-needed.mjs scripts/ship-needed.test.mjs .github/workflows/master.yml deploy README.md
git commit -m "Attach desktop installers to each release"
```

**Phase 9 ends here.** Green means: `./gradlew detektCheck jvmTest`, `./gradlew -p build-logic test`, `node --test scripts/*.test.mjs` and the local macOS package run all pass. It ships alone: the next new version on `master` carries six installers and a checksum file.

---

# Phase 10: `:androidApp`

### Task 6: A phone-ready screen in common code (insets, and a page that scrolls when it must)

**Files:**
- Create: `shared/design-library/src/commonMain/kotlin/dev/slothiesmooth/linksdetektor/designlibrary/molecules/LdHeaderBody.kt`
- Test: `shared/design-library/src/jvmTest/kotlin/dev/slothiesmooth/linksdetektor/designlibrary/LdHeaderBodyTest.kt`
- Modify: `feature/detektor/client/basic/src/commonMain/kotlin/dev/slothiesmooth/linksdetektor/feature/detektor/basic/presentation/DetektorScreen.kt`
- Test: `feature/detektor/client/basic/src/jvmTest/kotlin/dev/slothiesmooth/linksdetektor/feature/detektor/basic/presentation/DetektorScreenTest.kt`

**Interfaces:**
- Produces:

```kotlin
/**
 * Stacks [header] over [body] with [gap] between. The body gets the height left in [viewportHeight], but never less than
 * [minBodyHeight]; the layout is then taller than the viewport, so put it in a vertical scroll.
 */
@Composable
fun LdHeaderBody(
    viewportHeight: Dp,
    minBodyHeight: Dp,
    gap: Dp,
    modifier: Modifier = Modifier,
    header: @Composable () -> Unit,
    body: @Composable () -> Unit,
)
```

- Produces: test tags `detektor-page` (the scrolling column), `detektor-header`, `detektor-body`; `private val MinBodyHeight = 360.dp` in `DetektorScreen.kt`. Tasks 8 and 12 use the tags.

This is the only UI change in the plan, and it is common code: every host gets it.

- [ ] **Step 1: Write the failing `LdHeaderBodyTest`** (`runComposeUiTest`, header is a 300 dp tall `Box` tagged `h`, body a `Box(Modifier.fillMaxSize())` tagged `b`, the layout tagged `root`, gap 12 dp, minimum 360 dp):
  - `a tall viewport gives the body the rest`: viewport 800 dp: `b` is 488 dp tall, `root` is 800 dp tall.
  - `a short viewport gives the body its minimum and the page scrolls`: viewport 500 dp, the layout inside `Modifier.height(500.dp).verticalScroll(...)`: `b` is 360 dp tall, `root` is 672 dp tall.
  - `a header taller than the viewport still leaves the minimum`: viewport 200 dp: `b` is 360 dp tall.

- [ ] **Step 2: Run** `./gradlew :shared:design-library:jvmTest --tests '*LdHeaderBodyTest*'`. Expected: FAIL, `LdHeaderBody` unresolved.

- [ ] **Step 3: Implement `LdHeaderBody`** as one `Layout` with two slots: measure the header with unbounded height, then the body with a fixed height of `max(minBodyHeight, viewportHeight - headerHeight - gap)`; own height is the sum. No state, no `onSizeChanged` (a one-frame lag would make the page jump).

- [ ] **Step 4: Run** the same command. Expected: 3 tests pass.

- [ ] **Step 5: Write the failing screen tests** in `DetektorScreenTest`. Give the existing `host(...)` helper a `height: Dp = 900.dp` parameter (default keeps every existing test as it is). Add:
  - `a short window keeps the body 360 dp tall`: `host(ready(SAMPLE), width = 400.dp, height = 500.dp)`: `onNodeWithTag("detektor-body").assertHeightIsEqualTo(360.dp)`; then `onNodeWithTag("detektor-page").performScrollToNode(hasTestTag("detektor-results"))` and `onNodeWithTag("result-0").assertIsDisplayed()`.
  - `a tall window does not scroll`: `host(ready(SAMPLE), width = 1000.dp, height = 900.dp)`: the bottom of `detektor-body` is 884 dp from the top of the host (900 minus the 16 dp page padding), within 1 dp.
  - `a fractional density leaves nothing to scroll`: the same host inside `CompositionLocalProvider(LocalDensity provides Density(1.1f))` (the browser at 110% zoom): the scroll range of the page is exactly zero, `onNodeWithTag("detektor-page").fetchSemanticsNode().config[SemanticsProperties.VerticalScrollAxisRange].maxValue()` equals `0f`. This pins the rounding: a viewport height worked out in dp while the padding rounds in pixels would leave the page 1 px taller than the window.

- [ ] **Step 6: Run** `./gradlew :feature:detektor:client:basic:jvmTest --tests '*DetektorScreenTest*'`. Expected: the three new tests FAIL (no such tags).

- [ ] **Step 7: Change `DetektorContent`.**
  - The root becomes `BoxWithConstraints(modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(vertical = dimens.space4))`. The vertical page padding sits here, on the box, so `maxHeight` is already the viewport the page has to fill and nothing is subtracted in dp afterwards. `safeDrawing` covers the system bars, the display cutout and the keyboard; it is zero on desktop and web. The dark background is drawn by `App`, outside this padding, so it still runs edge to edge.
  - Inside, the column keeps its alignment, `widthIn(max = ContentMaxWidth)` and its horizontal gutter (`padding(horizontal = gutter)` only; the vertical padding moved to the box), gains `.testTag("detektor-page").verticalScroll(rememberScrollState())`, and holds one `LdHeaderBody(viewportHeight = maxHeight, minBodyHeight = MinBodyHeight, gap = dimens.space3, ...)`. The gutter still switches on the box's `maxWidth`, which vertical padding does not change.
  - `header`: a `Column(Modifier.testTag("detektor-header"), verticalArrangement = spacedBy(dimens.space3))` with the title, the subtitle, `InputPane` and `OptionChips`, unchanged.
  - `body`: `Body(state, onSelectLink, onRetry, Modifier.fillMaxSize().testTag("detektor-body"))`.
  - Nothing else changes: no copy, no breakpoints, no state.

- [ ] **Step 8: Run**

Run: `./gradlew :shared:design-library:jvmTest :feature:detektor:client:basic:jvmTest :client:jvmTest detektCheck`
Expected: `BUILD SUCCESSFUL`; the feature module reports 3 more tests than before, the design library 3 more, and no existing test changed.
Run: `./gradlew :webApp:wasmJsBrowserDistribution && node scripts/wasm-size.mjs webApp/build/dist/wasmJs/productionExecutable --budget-mb 5`
Expected: under budget.
**Controller check:** `./gradlew :desktopApp:run` at 1280 by 800 looks as before (no scroll); a window dragged down to about 500 px tall scrolls as one page.

- [ ] **Step 9: Commit**

```bash
git add shared/design-library feature/detektor/client/basic
git commit -m "Respect safe areas and scroll the page when the window is short"
```

---

### Task 7: The `:androidApp` module

**Files:**
- Modify: `gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`
- Create: `androidApp/build.gradle.kts`, `androidApp/proguard-rules.pro`
- Create: `androidApp/src/main/AndroidManifest.xml`
- Create: `androidApp/src/main/kotlin/dev/slothiesmooth/linksdetektor/androidapp/LdApplication.kt`, `AndroidAppGraph.kt`, `MainActivity.kt`
- Create: `androidApp/src/main/res/values/strings.xml`, `colors.xml`, `themes.xml`, `res/mipmap-anydpi/ic_launcher.xml`, `res/drawable/ic_launcher_foreground.xml`, `ic_launcher_monochrome.xml`
- Test: `androidApp/src/test/kotlin/dev/slothiesmooth/linksdetektor/androidapp/AndroidAppGraphTest.kt`

**Interfaces:**
- Consumes: `projects.client` (`App(graph: BaseAppGraph)`, `BaseAppGraph`, `DefaultFeatureOrder`), `LdVersion` (Task 1).
- Produces: `class LdApplication : Application { val graph: AndroidAppGraph }`, `@DependencyGraph(AppScope::class) interface AndroidAppGraph : BaseAppGraph`, `class MainActivity : ComponentActivity`. Application id and namespace `dev.slothiesmooth.linksdetektor`. Build types `debug`, `release` (R8, signed only when a keystore is configured) and `demo` (release, signed with the debug key, for local checks only). Release signing reads, env first then git-ignored `keystore.properties`: `ANDROID_KEYSTORE_PATH`/`storeFile`, `ANDROID_KEYSTORE_PASSWORD`/`storePassword`, `ANDROID_KEY_ALIAS`/`keyAlias`, `ANDROID_KEY_PASSWORD`/`keyPassword`.

- [ ] **Step 1: Catalog, settings, root.** Add, copying hr's lines: `[versions] androidx-activity = "1.13.0"`; `[libraries] androidx-activity-compose`, `kotlinx-coroutines-android`, and `compose-ui-test-junit4 = { module = "androidx.compose.ui:ui-test-junit4", version.ref = "androidx-compose-ui-test" }`; `[plugins] android-application = { id = "com.android.application", version.ref = "agp" }`. Add `include(":androidApp")` to `settings.gradle.kts` and `alias(libs.plugins.android.application) apply false` to the root `build.gradle.kts`.

- [ ] **Step 2: Write the failing graph test** (`kotlin.test` on JUnit 4, the test dependencies hr's androidApp declares; hr has no test file to copy):

```kotlin
class AndroidAppGraphTest {
    @Test
    fun `the android graph builds with the detektor feature`() {
        val graph = createGraph<AndroidAppGraph>()
        assertEquals(DefaultFeatureOrder, graph.featureOrder)
        assertEquals(DetektorRoute, graph.appStartRoute.route)
        assertEquals(1, graph.features.size)
    }
}
```

- [ ] **Step 3: Port `androidApp/build.gradle.kts` from hr** with these changes:
  - Plugins: `android.application`, `kotlin.plugin.compose`, `compose.multiplatform`, `metro` (the alias, as hr; `ld.metro` only reacts to the Kotlin JVM and multiplatform plugins).
  - `val ldVersion = LdVersion.parse(libs.versions.lib.get())`; delete hr's `deriveVersionCode`. `versionCode = ldVersion.code`, `versionName = libs.versions.lib.get()`.
  - `namespace` and `applicationId` `dev.slothiesmooth.linksdetektor`; `minSdk = libs.versions.android.app.minSdk.get().toInt()`; `compileSdk` and `targetSdk` from `android-compileSdk`.
  - Keep the signing block, the `demo` and `release` build types, `compileOptions` 21 and `jvmToolchain(21)` exactly as hr has them. Add `defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"`.
  - Dependencies: `projects.client`, `compose.runtime`, `compose.foundation`, `compose.material3`, `compose.ui`, `androidx.activity.compose`, `kotlinx.coroutines.android`, `metro.runtime`; tests `kotlin("test-junit")`, `junit4`; `androidTestImplementation` of `compose.ui.test.junit4`, `androidx.test.runner`, `androidx.test.ext.junit`, `androidx.test.espresso.core`. Drop hr's WorkManager and splash-screen lines.
  - `proguard-rules.pro`: hr's comment-only file.

- [ ] **Step 4: Manifest and resources.**
  - Manifest: port hr's, minus every `uses-permission` and `uses-feature` (the app needs none; no `INTERNET`), with `android:name=".androidapp.LdApplication"`, theme `@style/Theme.LinksDetektor` on both the application and the activity, and hr's `configChanges`, `launchMode` and `windowSoftInputMode="adjustResize"` kept. No orientation lock, no `resizeableActivity="false"`: tablets, split screen and rotation all go to the shared layout.
  - `strings.xml`: `app_name` = `Links Detektor`. `colors.xml`: `stage` = `#0D0C0A`, `amber` = `#FFB547`.
  - `themes.xml`: `Theme.LinksDetektor`, parent `android:Theme.Material.NoActionBar`, with `android:windowBackground`, `android:windowSplashScreenBackground` = `@color/stage` and `android:windowSplashScreenAnimatedIcon` = `@drawable/ic_launcher_foreground`. minSdk 31 has the platform splash screen, so there is no splash library and no second theme.
  - `ic_launcher.xml`: adaptive icon, background `@color/stage`, foreground and monochrome as below.
  - `ic_launcher_foreground.xml`: a 108 dp vector, viewport 108, one `<group android:pivotX="54" android:pivotY="54" android:rotation="-45">` holding two paths with `android:strokeColor="@color/amber"`, `android:strokeWidth="5.76"`, no fill: `M37.08,45.72 H49.32 A8.28,8.28 0 0 1 49.32,62.28 H37.08 A8.28,8.28 0 0 1 37.08,45.72 Z` and `M58.68,45.72 H70.92 A8.28,8.28 0 0 1 70.92,62.28 H58.68 A8.28,8.28 0 0 1 58.68,45.72 Z`. This is the Task 2 mark at 0.09 scale, inside the 66 dp safe zone.
  - `ic_launcher_monochrome.xml`: the same with `android:strokeColor="#FFFFFFFF"`.

- [ ] **Step 5: The three classes.**
  - `AndroidAppGraph`: `@DependencyGraph(AppScope::class) interface AndroidAppGraph : BaseAppGraph`, nothing inside (no `Application` binding; nothing asks for one).
  - `LdApplication`: `val graph: AndroidAppGraph by lazy { createGraph<AndroidAppGraph>() }`.
  - `MainActivity.onCreate`: `super.onCreate`, `enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))` (the app is dark only, so both bars take light icons), `val graph = (application as? LdApplication)?.graph ?: return finish()`, `setContent { App(graph) }`. Nothing else: no layout, no state, no logic.

- [ ] **Step 6: Verify**

Run: `./gradlew :androidApp:testDebugUnitTest :androidApp:assembleDebug :androidApp:assembleRelease :androidApp:lintDebug detektCheck`
Expected: `BUILD SUCCESSFUL`; one unit test; `androidApp/build/outputs/apk/release/androidApp-release-unsigned.apk` exists (no keystore is configured here, and the build must not fall back to the debug key).
Run: `AAPT=$(ls "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/aapt2 | sort | tail -1); "$AAPT" dump badging androidApp/build/outputs/apk/debug/androidApp-debug.apk | grep -E "^package|^sdkVersion|^application-label:|uses-permission" `
Expected: `package: name='dev.slothiesmooth.linksdetektor' versionCode='<LdVersion.code>' versionName='<lib version>'`, `sdkVersion:'31'`, `application-label:'Links Detektor'`, and no `uses-permission` line except any that AGP itself adds (report it if one appears).
Run: `ls -l androidApp/build/outputs/apk/release/*.apk androidApp/build/outputs/apk/debug/*.apk`
Expected: the release APK is clearly smaller than the debug one (R8 ran).

- [ ] **Step 7: Commit**

```bash
git add gradle/libs.versions.toml settings.gradle.kts build.gradle.kts androidApp
git commit -m "Add the Android app"
```

---

### Task 8: On-device tests on a phone and a tablet, and the shrunk build's launch check

**Files:**
- Create: `androidApp/src/androidTest/kotlin/dev/slothiesmooth/linksdetektor/androidapp/MainActivityTest.kt`

**Interfaces:**
- Consumes: `MainActivity` (Task 7); tags `detektor-input`, `result-0`, `detektor-body`, `detektor-detail` and the copy `Links Detektor`, `1 link found`, `Pick a link` (existing, plus Task 6).

- [ ] **Step 1: Write `MainActivityTest`** with `createAndroidComposeRule<MainActivity>()`. The repo's existing Compose tests use the `v2` test API (`androidx.compose.ui.test.v2.runComposeUiTest`), so take the rule from `androidx.compose.ui.test.junit4.v2` too; only if `ui-test-junit4` 1.12.1 has no `v2` rule, use the one in `androidx.compose.ui.test.junit4` and say so in the report. Tests:
  - `the title sits below the status bar` (Review Focus 2): read `top = activity.window.decorView.rootWindowInsets?.getInsets(WindowInsets.Type.systemBars())?.top ?: 0`; assert `top > 0` (otherwise edge to edge is off and the test proves nothing); assert the top of `onNodeWithText("Links Detektor")` in root, in pixels, is at least `top`.
  - `typing text with a link lists it`: `performTextInput("read https://example.com/docs today")` on `detektor-input`, `waitUntil(10_000)` for `result-0`, `onNodeWithText("1 link found").assertExists()`.
  - `a wide screen shows the detail beside the list and a narrow one opens it on demand`: after the same input, `val wide = onNodeWithTag("detektor-body").getUnclippedBoundsInRoot().width >= 720.dp`. Wide: `onNodeWithText("Pick a link").assertIsDisplayed()`. Narrow: `onNodeWithText("Pick a link").assertDoesNotExist()`. Both: click `result-0`, then `onNodeWithTag("detektor-detail").assertIsDisplayed()`.

  Test code follows the house rules too: no plain collections, no `!!`.

- [ ] **Step 2: Start the phone emulator, headless.**

```bash
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
"$SDK/emulator/emulator" -avd Pixel_9_Pro -no-window -no-audio -no-boot-anim -no-snapshot-save &
"$SDK/platform-tools/adb" wait-for-device shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 1; done'
```

- [ ] **Step 3: Run on the phone.**

Run: `./gradlew :androidApp:connectedDebugAndroidTest`
Expected: 3 tests pass; the third took the narrow branch (the report at `androidApp/build/reports/androidTests/connected/debug/index.html` lists the device).
Run (the connected test task uninstalls the app when it ends, so install it again first): `mkdir -p build/verify && ./gradlew :androidApp:installDebug && "$SDK/platform-tools/adb" shell am start -W -n dev.slothiesmooth.linksdetektor/.androidapp.MainActivity && sleep 3 && "$SDK/platform-tools/adb" exec-out screencap -p > build/verify/android-phone.png`

- [ ] **Step 4: Check the R8 build starts** (Review Focus 5; instrumented tests only cover the debug build).

Run: `./gradlew :androidApp:installDemo && "$SDK/platform-tools/adb" logcat -c && "$SDK/platform-tools/adb" shell am start -W -n dev.slothiesmooth.linksdetektor/.androidapp.MainActivity && sleep 5 && "$SDK/platform-tools/adb" shell pidof dev.slothiesmooth.linksdetektor && "$SDK/platform-tools/adb" logcat -d | grep -c 'FATAL EXCEPTION'`
Expected: `Status: ok`, a process id, and `0`.
Run: `"$SDK/platform-tools/adb" shell uiautomator dump /sdcard/ui.xml >/dev/null && "$SDK/platform-tools/adb" shell cat /sdcard/ui.xml | grep -c 'Links Detektor'`
Expected: `1` or more (the shrunk app drew its screen). If the process is missing or a fatal exception is logged, read the stack trace, add the narrowest keep rule to `proguard-rules.pro` with a comment saying which library needs it, and repeat. Then `"$SDK/platform-tools/adb" emu kill`, and wait for the phone to be gone before Step 5 starts the tablet, or `adb wait-for-device` there can attach to the emulator that is still shutting down: `while "$SDK/platform-tools/adb" devices | grep -q emulator; do sleep 1; done`.

- [ ] **Step 5: Run on a tablet.**

```bash
echo no | "$SDK/cmdline-tools/latest/bin/avdmanager" create avd -n LD_Tablet -d pixel_tablet -k "system-images;android-36;google_apis_playstore;arm64-v8a" --force
"$SDK/emulator/emulator" -avd LD_Tablet -no-window -no-audio -no-boot-anim -no-snapshot-save &
"$SDK/platform-tools/adb" wait-for-device shell 'while [ -z "$(getprop sys.boot_completed)" ]; do sleep 1; done'
./gradlew :androidApp:connectedDebugAndroidTest
```

Expected: 3 tests pass, and this time the third took the wide branch. To be sure of that, run `"$SDK/platform-tools/adb" shell wm size` and `wm density`: 2560 px wide at density 320 is 1280 dp, well over the 768 dp the side-by-side layout needs.
Run: `./gradlew :androidApp:installDebug && "$SDK/platform-tools/adb" shell am start -W -n dev.slothiesmooth.linksdetektor/.androidapp.MainActivity && sleep 3 && "$SDK/platform-tools/adb" exec-out screencap -p > build/verify/android-tablet.png && "$SDK/platform-tools/adb" emu kill && while "$SDK/platform-tools/adb" devices | grep -q emulator; do sleep 1; done`
**Controller check:** `build/verify/android-phone.png` and `build/verify/android-tablet.png` (title clear of the status bar, launcher icon, tablet is two panes once a link is picked).

- [ ] **Step 6: Commit**

```bash
git add androidApp
git commit -m "Test the Android app on phone and tablet"
```

---

### Task 9: `_android.yml`, and the APK on the release

**Files:**
- Create: `.github/workflows/_android.yml`, `deploy/android/README.md`
- Modify: `.github/workflows/ci.yml`, `develop.yml`, `master.yml`, `README.md`

**Interfaces:**
- Consumes: Task 7's signing environment variables; `publish` output `android_needed` (Task 5).
- Produces: a reusable workflow with optional secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, `ANDROID_KEY_PASSWORD` and an output `signed` (`'true'` or `'false'`). When signed, it uploads artifact `links-detektor-android` holding `links-detektor-android-$VERSION.apk`.

- [ ] **Step 1: Write `_android.yml`.** `on.workflow_call` with the four secrets (`required: false`) and `outputs.signed.value: ${{ jobs.android.outputs.signed }}`. One job `android`, `name: Android app`, `ubuntu-latest`, `timeout-minutes: 30`, `defaults.run.shell: bash` (which turns `pipefail` on), `outputs.signed: ${{ steps.keystore.outputs.signed }}`. Steps:
  1. checkout (`persist-credentials: false`), setup-java, setup-gradle at the repo's SHAs.
  2. "Decode keystore", `id: keystore`, step `env: ANDROID_KEYSTORE_BASE64`. Empty: `echo "signed=false" >> "$GITHUB_OUTPUT"` and `echo "::notice::Android APK not signed: signing secrets not configured."` (a notice, not a warning: this is the normal state on pull requests and until decision D5's secrets exist). Otherwise decode to `$RUNNER_TEMP/release.jks`, `chmod 600`, `signed=true`.
  3. "Test, lint and build": `./gradlew :androidApp:testDebugUnitTest :androidApp:lintDebug :androidApp:assembleDebug :androidApp:assembleRelease`. Step `env`: `ANDROID_KEYSTORE_PATH: ${{ steps.keystore.outputs.signed == 'true' && format('{0}/release.jks', runner.temp) || '' }}` and the three other secrets.
  4. "Delete keystore", `if: always()`: `rm -f "$RUNNER_TEMP/release.jks"`.
  5. "Verify and name the APK", `if: steps.keystore.outputs.signed == 'true'`: resolve `VERSION` with the catalog `grep`; run the newest `$ANDROID_HOME/build-tools/*/apksigner verify --print-certs androidApp/build/outputs/apk/release/androidApp-release.apk`; copy it to `links-detektor-android-$VERSION.apk`.
  6. `actions/upload-artifact`, same `if`: `name: links-detektor-android`, the one file, `retention-days: 7`, `if-no-files-found: error`.

  Emulator tests are not run in CI (they are Task 8's local checks; the repo's other device tests are not in CI either).

- [ ] **Step 2: Call it** from `ci.yml` and `develop.yml` as job `android`, `permissions: { contents: read }`, no secrets.

- [ ] **Step 3: Add two jobs to `master.yml`** after `desktop`:

```yaml
  android-package:
    needs: publish
    if: needs.publish.outputs.android_needed == 'true'
    permissions:
      contents: read
    uses: ./.github/workflows/_android.yml
    secrets:
      ANDROID_KEYSTORE_BASE64: ${{ secrets.ANDROID_KEYSTORE_BASE64 }}
      ANDROID_KEYSTORE_PASSWORD: ${{ secrets.ANDROID_KEYSTORE_PASSWORD }}
      ANDROID_KEY_ALIAS: ${{ secrets.ANDROID_KEY_ALIAS }}
      ANDROID_KEY_PASSWORD: ${{ secrets.ANDROID_KEY_PASSWORD }}

  android:
    name: Attach Android app
    needs: [publish, android-package]
    # Nothing is attached until the owner adds the keystore secrets: a throwaway key would block every later update.
    # Without them the gate already sets android_needed to false, so android-package does not run on master either.
    if: needs.android-package.outputs.signed == 'true'
    permissions:
      contents: write
    runs-on: ubuntu-latest
    timeout-minutes: 10
    env:
      VERSION: ${{ needs.publish.outputs.version }}
      GH_REPO: ${{ github.repository }}
      GH_TOKEN: ${{ secrets.GITHUB_TOKEN }}
    steps:
      - uses: actions/download-artifact@9000827ccba6bdab643e8b6fd33ac0654aef8333 # v8.0.2
        with:
          name: links-detektor-android
          path: dist
      - name: Attach checksum
        run: cd dist && sha256sum "links-detektor-android-$VERSION.apk" > "links-detektor-android-$VERSION.apk.sha256" && gh release upload "$VERSION" "links-detektor-android-$VERSION.apk.sha256" --clobber
      # Last: the APK is the marker the gate looks for.
      - name: Attach APK
        run: gh release upload "$VERSION" "dist/links-detektor-android-$VERSION.apk" --clobber
```

- [ ] **Step 4: Write `deploy/android/README.md`:** what is on a release; how to install (allow installs from the browser or Files app, Android 12 or newer); **Owner setup, once** with the exact command `keytool -genkeypair -v -keystore links-detektor-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias links-detektor`, `base64 -i links-detektor-release.jks | pbcopy`, the four secret names, and the warning that the keystore and its passwords must be backed up because no update can ever be signed without them; local release builds through a git-ignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`); `./gradlew :androidApp:installDemo` for a shrunk build on an emulator; manual recovery (check out the tag, build with the four variables set, `gh release upload`, APK last); and what Play Store would add later (D5).

- [ ] **Step 5: README.** In "Showcase app" add `./gradlew :androidApp:installDebug   # Android, on a connected device or emulator` and one sentence on the APK with a link to `deploy/android/README.md`.

- [ ] **Step 6: Verify**

Run: `for f in _android ci develop master; do ruby -ryaml -e 'YAML.load_file(ARGV[0]); puts "ok"' .github/workflows/$f.yml; done`
Expected: `ok` four times.
Run: `grep -nE 'uses: [^.]' .github/workflows/_android.yml .github/workflows/master.yml | grep -vE '@[0-9a-f]{40} # v[0-9]+\.[0-9]+\.[0-9]+'`
Expected: no output.
Run, the unsigned path the workflow takes without secrets (Review Focus 5): `ANDROID_KEYSTORE_PATH= ANDROID_KEYSTORE_PASSWORD= ANDROID_KEY_ALIAS= ANDROID_KEY_PASSWORD= ./gradlew :androidApp:assembleRelease && ls androidApp/build/outputs/apk/release/`
Expected: `BUILD SUCCESSFUL` and `androidApp-release-unsigned.apk`.
Run, the signed path, with a throwaway keystore outside the repo: `keytool -genkeypair -keystore "$TMPDIR/ld-test.jks" -storepass testpass -keypass testpass -alias test -keyalg RSA -keysize 2048 -validity 1 -dname CN=test && ANDROID_KEYSTORE_PATH="$TMPDIR/ld-test.jks" ANDROID_KEYSTORE_PASSWORD=testpass ANDROID_KEY_ALIAS=test ANDROID_KEY_PASSWORD=testpass ./gradlew :androidApp:assembleRelease && "$(ls "${ANDROID_HOME:-$HOME/Library/Android/sdk}"/build-tools/*/apksigner | sort | tail -1)" verify --print-certs androidApp/build/outputs/apk/release/androidApp-release.apk | head -1; rm -f "$TMPDIR/ld-test.jks"`
Expected: a `Signer #1 certificate DN: CN=test` line.

- [ ] **Step 7: Commit**

```bash
git add .github/workflows deploy/android README.md
git commit -m "Build the Android app in CI and attach a signed APK to releases"
```

**Phase 10 ends here.** Green means: `./gradlew build detektCheck` passes and the Task 8 device runs passed on both emulators. It ships alone: the app builds and installs from source today, and the APK appears on the first release after the owner adds the four secrets.

---

# Phase 11: the iOS host

### Task 10: `:client` as an iOS framework, with the iOS graph

**Files:**
- Modify: `client/build.gradle.kts`, `.gitignore`
- Create: `client/src/iosMain/kotlin/dev/slothiesmooth/linksdetektor/client/IosAppGraph.kt`, `MainViewController.kt`
- Test: `client/src/iosTest/kotlin/dev/slothiesmooth/linksdetektor/client/IosAppGraphTest.kt`

**Interfaces:**
- Consumes: `App(graph)`, `BaseAppGraph`, `LdVersion` (Task 1).
- Produces: a static framework `LinksDetektorClient` for `iosArm64` and `iosSimulatorArm64`; Swift sees `MainViewControllerKt.mainViewController() -> UIViewController`.
- Produces: `./gradlew :client:writeIosVersionConfig` writes `iosApp/Configuration/Version.xcconfig` (git-ignored) with exactly two lines, `MARKETING_VERSION = <LdVersion.marketing>` and `CURRENT_PROJECT_VERSION = <LdVersion.code>`.

Ruling N1 (top of this plan) puts the iOS graph and launcher in `:client`'s `iosMain`, where Nyx and baro keep theirs; it is two files and holds no logic or UI. This task is the first proof that Metro builds a graph on iOS: do Steps 1 to 3 before anything else in Phase 11. If the graph test cannot be made to pass with the code as specified (a Metro compiler or link error, a missing contribution), stop and report the full error. Do not move the graph, add `@Suppress`, hand-write a factory or change `BaseAppGraph` to get past it.

- [ ] **Step 1: Write the failing test** (it mirrors `WebAppGraphTest`):

```kotlin
class IosAppGraphTest {
    @Test
    fun `the ios graph builds with the detektor feature`() {
        val graph = createGraph<IosAppGraph>()
        assertEquals(DefaultFeatureOrder, graph.featureOrder)
        assertEquals(DetektorRoute, graph.appStartRoute.route)
        assertEquals(1, graph.features.size)
    }
}
```

- [ ] **Step 2: Run** `./gradlew :client:iosSimulatorArm64Test`. Expected: FAIL, `IosAppGraph` unresolved.

- [ ] **Step 3: Implement.**
  - `IosAppGraph.kt`: `@DependencyGraph(AppScope::class) interface IosAppGraph : BaseAppGraph`.
  - `MainViewController.kt`: `fun mainViewController(): UIViewController` creates the graph with `createGraph<IosAppGraph>()` and returns `ComposeUIViewController { App(graph) }`. The name is camelCase on purpose (baro's): detekt's `FunctionNaming` rejects `MainViewController`, and `@Suppress` is not allowed.
  - `client/build.gradle.kts`, inside `kotlin {}`:

```kotlin
// The iOS targets come from ld.kmp.library; here they export the one framework the Xcode host links.
listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
    target.binaries.framework {
        baseName = "LinksDetektorClient"
        isStatic = true
        binaryOption("bundleId", "dev.slothiesmooth.linksdetektor.client")
    }
}
```

  - Register `writeIosVersionConfig` in the same file. Read the version at configuration time into a local `val`, declare the output file, and write the two lines in `doLast` without touching `project` (configuration cache).
  - `.gitignore`: add `iosApp/iosApp.xcodeproj/` and `iosApp/Configuration/Version.xcconfig`.

- [ ] **Step 4: Verify**

Run: `./gradlew :client:iosSimulatorArm64Test :client:linkDebugFrameworkIosSimulatorArm64 :client:linkDebugFrameworkIosArm64 :client:jvmTest detektCheck`
Expected: `BUILD SUCCESSFUL`; the iOS test passes; `client/build/bin/iosSimulatorArm64/debugFramework/LinksDetektorClient.framework` exists.
Run: `grep -c 'mainViewController' client/build/bin/iosSimulatorArm64/debugFramework/LinksDetektorClient.framework/Headers/LinksDetektorClient.h`
Expected: `1` or more.
Run: `./gradlew :client:writeIosVersionConfig && cat iosApp/Configuration/Version.xcconfig && git status --short iosApp`
Expected: the two lines (today `MARKETING_VERSION = 3.0.0`, `CURRENT_PROJECT_VERSION = 3000001`) and no status output (the file is ignored).
Run: `./gradlew bannedCollections`
Expected: `BUILD SUCCESSFUL` with the Metro allowlist unchanged.

- [ ] **Step 5: Commit**

```bash
git add client .gitignore
git commit -m "Export the client as an iOS framework with its app graph"
```

---

### Task 11: The Xcode host, built and run on an iPhone and an iPad simulator

**Files:**
- Create: `iosApp/project.yml`, `iosApp/generate.sh`, `iosApp/README.md`
- Create: `iosApp/iosApp/LinksDetektorApp.swift`, `ComposeView.swift`, `Info.plist`
- Create: `iosApp/iosApp/Assets.xcassets/Contents.json`, `AppIcon.appiconset/Contents.json`, `AppIcon.appiconset/icon-1024.png` (a copy of `branding/icon-1024.png`), `LaunchBackground.colorset/Contents.json`
- Create: `scripts/swift-no-force.sh`

**Interfaces:**
- Consumes: framework `LinksDetektorClient` and `:client:writeIosVersionConfig` (Task 10); `branding/icon-1024.png` (Task 2).
- Produces: `sh iosApp/generate.sh` (writes the version config, then runs `xcodegen generate`), giving `iosApp/iosApp.xcodeproj` with scheme `iosApp`; bundle id `dev.slothiesmooth.linksdetektor`; `sh scripts/swift-no-force.sh` exits 1 when a Swift file under `iosApp/` force-unwraps.

- [ ] **Step 1: Write `scripts/swift-no-force.sh`** and prove it bites.

```sh
#!/bin/sh
# Fails when Swift sources force-unwrap, force-try, force-cast or declare an implicitly-unwrapped optional.
if grep -rnE 'try!|as!|[A-Za-z0-9_)>\]]!([^=]|$)' --include='*.swift' iosApp; then
  echo "Swift force operators are not allowed (house rule)." >&2
  exit 1
fi
```

Run: `mkdir -p iosApp/iosApp && printf 'let a = b!\nlet c: Int! = nil\nlet d = try! e()\nlet f = g as! H\nif a != c && !flag {}\n' > iosApp/iosApp/Probe.swift && sh scripts/swift-no-force.sh; echo $?; rm iosApp/iosApp/Probe.swift`
Expected: lines 1 to 4 printed, line 5 not, then `1`.

- [ ] **Step 2: Write `iosApp/project.yml`.**

```yaml
name: iosApp
options:
  bundleIdPrefix: dev.slothiesmooth
  deploymentTarget:
    iOS: "16.0"
configFiles:
  Debug: Configuration/Version.xcconfig
  Release: Configuration/Version.xcconfig
targets:
  iosApp:
    type: application
    platform: iOS
    sources:
      - path: iosApp
    settings:
      base:
        PRODUCT_BUNDLE_IDENTIFIER: dev.slothiesmooth.linksdetektor
        INFOPLIST_FILE: iosApp/Info.plist
        TARGETED_DEVICE_FAMILY: "1,2"
        ASSETCATALOG_COMPILER_APPICON_NAME: AppIcon
        # The Gradle build phase writes outside the sandbox.
        ENABLE_USER_SCRIPT_SANDBOXING: NO
        # Compose Multiplatform publishes no x86_64 simulator slice.
        "EXCLUDED_ARCHS[sdk=iphonesimulator*]": x86_64
        FRAMEWORK_SEARCH_PATHS:
          - "$(SRCROOT)/../client/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)"
        OTHER_LDFLAGS:
          - "-framework"
          - "LinksDetektorClient"
    preBuildScripts:
      - name: "Build LinksDetektorClient.framework (Kotlin/Native)"
        # Gradle decides what is up to date; without this Xcode warns that the phase has no outputs.
        basedOnDependencyAnalysis: false
        script: |
          cd "$SRCROOT/.."
          ./gradlew :client:embedAndSignAppleFrameworkForXcode
```

Do not use XcodeGen's `info:` key: it rewrites `Info.plist` on every generate.

- [ ] **Step 3: Write `iosApp/generate.sh`** (`#!/bin/sh`, `set -eu`): `cd` to the repo root from the script's own location, `./gradlew -q :client:writeIosVersionConfig`, then `cd iosApp && xcodegen generate`.

- [ ] **Step 4: Swift and resources.**
  - `ComposeView.swift`: baro's file, importing `LinksDetektorClient` and returning `MainViewControllerKt.mainViewController()`.
  - `LinksDetektorApp.swift`: `@main struct LinksDetektorApp: App` with one `WindowGroup { ComposeView().ignoresSafeArea(.all).ignoresSafeArea(.keyboard) }`. Compose owns the insets (Task 6), so SwiftUI must not add its own.
  - `Info.plist`: baro's keys, with `CFBundleName` and `CFBundleDisplayName` `Links Detektor`, `CFBundleShortVersionString` `$(MARKETING_VERSION)`, `CFBundleVersion` `$(CURRENT_PROJECT_VERSION)`, `UILaunchScreen` with `UIColorName` `LaunchBackground`, `UIUserInterfaceStyle` `Dark` (the app is dark only, so the status bar text is light), `CADisableMinimumFrameDurationOnPhone` true, `UISupportedInterfaceOrientations` with portrait and both landscapes, and `UISupportedInterfaceOrientations~ipad` with all four (iPad multitasking needs all four). No usage-description keys and no network keys: the app asks for nothing.
  - Asset catalog: `AppIcon` as a single 1024 universal iOS image; `LaunchBackground` as sRGB `#0D0C0A`, so launch never flashes white.

- [ ] **Step 5: Build for the simulator and, unsigned, for a device.**

Run: `sh iosApp/generate.sh && xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -destination 'platform=iOS Simulator,name=iPhone 17' -derivedDataPath build/ios build | tail -3`
Expected: `** BUILD SUCCEEDED **`.
Run: `xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphoneos -destination 'generic/platform=iOS' -derivedDataPath build/ios-device CODE_SIGNING_ALLOWED=NO build | tail -3`
Expected: `** BUILD SUCCEEDED **` (proves the `iosArm64` slice links; nothing is signed or shipped, decision D7).
Run: `APP=build/ios/Build/Products/Debug-iphonesimulator/iosApp.app; plutil -extract CFBundleShortVersionString raw "$APP/Info.plist"; plutil -extract CFBundleVersion raw "$APP/Info.plist"; plutil -extract CFBundleIdentifier raw "$APP/Info.plist"; ls "$APP/compose-resources" | head -3`
Expected: `3.0.0`, `3000001` (for today's catalog version), `dev.slothiesmooth.linksdetektor`, and a non-empty listing (the Geist fonts travelled with the app).
Run: `sh scripts/swift-no-force.sh; echo $?`. Expected: `0`.

- [ ] **Step 6: Run it on both idioms.**

```bash
for DEVICE in "iPhone 17" "iPad (A16)"; do
  xcrun simctl boot "$DEVICE" 2>/dev/null || true
  xcrun simctl bootstatus "$DEVICE" -b
  xcrun simctl install "$DEVICE" build/ios/Build/Products/Debug-iphonesimulator/iosApp.app
  xcrun simctl launch "$DEVICE" dev.slothiesmooth.linksdetektor
  sleep 8
  xcrun simctl spawn "$DEVICE" launchctl list | grep -c 'dev.slothiesmooth.linksdetektor'
  NAME=$(echo "$DEVICE" | tr -cd 'A-Za-z0-9' | tr 'A-Z' 'a-z')
  mkdir -p build/verify && xcrun simctl io "$DEVICE" screenshot "build/verify/ios-$NAME.png"
done
```

Expected: for each device a `dev.slothiesmooth.linksdetektor: <pid>` line, then `1` (the app is still running 8 s after launch), and two screenshots. Leave the simulators booted for Task 12.
**Controller check:** `build/verify/ios-iphone17.png` and `build/verify/ios-ipada16.png` (dark from the first frame, title clear of the notch, Geist type, home screen icon).

- [ ] **Step 7: Write `iosApp/README.md`:** what the folder is (a thin SwiftUI shell; everything else is the shared `:client` framework); prerequisites (macOS, Xcode, `brew install xcodegen`, JDK 21); `sh iosApp/generate.sh` then open `iosApp/iosApp.xcodeproj`, or the `xcodebuild` and `simctl` commands above; that the project file and `Version.xcconfig` are generated and never committed, and that `Version.xcconfig` is only rewritten by `generate.sh`, so run it again after the catalog version changes; the Swift rule and `sh scripts/swift-no-force.sh`; and decision D7 (simulator only, what TestFlight would need).

- [ ] **Step 8: Commit**

```bash
git add iosApp scripts/swift-no-force.sh
git commit -m "Add the iOS host app"
```

---

### Task 12: UI tests on iPhone and iPad

**Files:**
- Modify: `iosApp/project.yml`
- Create: `iosApp/iosAppUITests/LinksDetektorUITests.swift`

**Interfaces:**
- Consumes: scheme `iosApp` (Task 11); the copy `Links Detektor`, `Your text` (the input's accessibility label), `1 link found`, `Pick a link`.
- Produces: `xcodebuild test` on the `iosApp` scheme runs target `iosAppUITests`.

- [ ] **Step 1: Add the test target** to `project.yml`:

```yaml
  iosAppUITests:
    type: bundle.ui-testing
    platform: iOS
    sources:
      - path: iosAppUITests
    dependencies:
      - target: iosApp
    settings:
      base:
        PRODUCT_BUNDLE_IDENTIFIER: dev.slothiesmooth.linksdetektor.uitests
        GENERATE_INFOPLIST_FILE: YES
        TEST_TARGET_NAME: iosApp
```

and, under target `iosApp`, `scheme: { testTargets: [iosAppUITests] }`.

- [ ] **Step 2: Write the tests** (`final class LinksDetektorUITests: XCTestCase`, `continueAfterFailure = false`, `XCUIApplication().launch()` in each). No `!`, `try!`, `as!` anywhere; use `XCTUnwrap` or `guard let ... else { return XCTFail(...) }`.
  - `testTitleSitsBelowTheStatusBar` (Review Focus 2): `let title = app.staticTexts["Links Detektor"].firstMatch`; `XCTAssertTrue(title.waitForExistence(timeout: 30))`; `XCTAssertGreaterThanOrEqual(title.frame.minY, UIDevice.current.userInterfaceIdiom == .pad ? 20 : 44)`.
  - `testTypingALinkListsItAndWideScreensShowTheDetailBesideIt`: find the input as the first element of any type whose label is `Your text` (`app.descendants(matching: .any).matching(NSPredicate(format: "label == %@", "Your text")).firstMatch`), `tap()`, `typeText("read https://example.com/docs today")`; `XCTAssertTrue(app.staticTexts["1 link found"].waitForExistence(timeout: 15))`. Then `let wide = app.windows.firstMatch.frame.width >= 768`; `XCTAssertEqual(app.staticTexts["Pick a link"].exists, wide)`.

- [ ] **Step 3: Run on both idioms.**

Run: `sh iosApp/generate.sh && for DEVICE in "iPhone 17" "iPad (A16)"; do xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp -destination "platform=iOS Simulator,name=$DEVICE" -derivedDataPath build/ios 2>&1 | grep -E "Test Case .* (passed|failed)|\*\* TEST"; done`
Expected: for each device, two `passed` lines and `** TEST SUCCEEDED **`. On the iPhone `wide` is false (402 pt); on the iPad it is true (820 pt in portrait).
If an element is not found, print `app.debugDescription` in the failure message and report what the accessibility tree shows. Do not loosen an assertion, add a sleep, or add an identifier in Swift to make it pass: the labels come from the shared UI, and a mismatch there is a finding.
Run: `sh scripts/swift-no-force.sh; echo $?`. Expected: `0`.
Run: `xcrun simctl shutdown all`.

- [ ] **Step 4: Commit**

```bash
git add iosApp
git commit -m "Test the iOS app on iPhone and iPad simulators"
```

---

### Task 13: iOS in CI, docs, and the whole-plan check

**Files:**
- Modify: `.github/workflows/_apple.yml`, `README.md`

**Interfaces:**
- Consumes: `iosApp/generate.sh`, `scripts/swift-no-force.sh`, `:client:iosSimulatorArm64Test`.

- [ ] **Step 1: Extend `_apple.yml`.** Add `:client:iosSimulatorArm64Test` to the existing Gradle line (`:client:compileKotlinIosSimulatorArm64` stays). After it add three steps:
  1. `name: Swift house rules`, `run: sh scripts/swift-no-force.sh`.
  2. `name: Generate the Xcode project`, `run: command -v xcodegen >/dev/null || brew install xcodegen; sh iosApp/generate.sh`.
  3. `name: Build the iOS app (simulator, and device unsigned)`:

```bash
set -o pipefail
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphonesimulator -destination 'generic/platform=iOS Simulator' -derivedDataPath build/ios CODE_SIGNING_ALLOWED=NO build | tail -20
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug -sdk iphoneos -destination 'generic/platform=iOS' -derivedDataPath build/ios-device CODE_SIGNING_ALLOWED=NO build | tail -20
```

  The UI tests stay local (Task 12): simulator UI tests on hosted runners are slow and flaky, and CI's job here is to keep both slices compiling. If the macOS runner runs out of memory, the fix is Nyx's "Trim daemon heaps" step from its `release.yml`; add it only if a run shows the need.

- [ ] **Step 2: README.** In "Showcase app", add the iOS lines (`sh iosApp/generate.sh`, then open the project or see `iosApp/README.md`) and a small table of hosts: web (live URL), desktop (installers on the release), Android (APK on the release once signed), iOS (build from source, Simulator). In "Development Setup" mention Xcode and XcodeGen as optional, for iOS only.

- [ ] **Step 3: Verify the workflow file.**

Run: `ruby -ryaml -e 'YAML.load_file(".github/workflows/_apple.yml"); puts "ok"'`
Expected: `ok`.
Run the two `xcodebuild` lines of Step 1 locally exactly as written.
Expected: `** BUILD SUCCEEDED **` twice (the generic simulator destination is the case `EXCLUDED_ARCHS` exists for).

- [ ] **Step 4: Commit**

```bash
git add .github/workflows/_apple.yml README.md
git commit -m "Build the iOS app in CI and document every host"
```

**Phase 11 ends here.**

---

## Verification of the whole plan

- [ ] `./gradlew build detektCheck` and `./gradlew -p build-logic test` pass; `node --test scripts/*.test.mjs` passes.
- [ ] `grep -rnE --exclude-dir=build '\b(mutableListOf|mutableSetOf|mutableMapOf|ArrayList|HashSet|HashMap)\b|!!' --include='*.kt' androidApp client/src/iosMain client/src/iosTest desktopApp shared feature` prints nothing.
- [ ] `git grep -n '@Suppress' -- androidApp client/src/iosMain desktopApp iosApp` prints nothing, and `sh scripts/swift-no-force.sh` exits 0.
- [ ] `git diff feature/kmp-migration --stat -- links-detektor build-logic/src/main/kotlin/ld.published.library.gradle.kts` is empty for this plan's commits (the library is untouched).
- [ ] `grep -rnE 'uses: [^.]' .github/workflows | grep -vE '@[0-9a-f]{40} # v[0-9]+\.[0-9]+\.[0-9]+'` prints nothing.
- [ ] `grep -c workflow_dispatch .github/workflows/master.yml` prints `0`, and the Maven Central step is still the only publish, still behind `ALREADY_PUBLISHED == 'false'`.
- [ ] No host module holds logic or UI: `find androidApp/src/main desktopApp/src/main client/src/iosMain -name '*.kt' | xargs wc -l` shows only graphs, launchers and the application class, each well under 50 lines.
- [ ] Controller checks done: the mark (Task 2), the macOS installer (Task 3), the desktop short-window scroll (Task 6), the Android phone and tablet screenshots (Task 8), the iPhone and iPad screenshots (Task 11).
- [ ] Owner steps recorded, none done by an agent: push and PR; optional secrets for D1, D2 and D5; decision D12 confirmed before the first release carries a Windows installer; the Android keystore; and, on the first release after merge, a look at the release page for six installers, the checksum file and (once signed) the APK.
