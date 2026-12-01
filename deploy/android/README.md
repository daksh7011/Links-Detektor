# Links Detektor Android app

Built by `.github/workflows/_android.yml` and attached to each GitHub release by `master.yml` (job `android`).

## On a release

For version `V`, once the signing secrets exist:

- `links-detektor-android-V.apk`, a release APK shrunk by R8 and signed with the project key.
- `links-detektor-android-V.apk.sha256`, its checksum. The APK is attached last, so its presence means the upload is complete.

Until the secrets exist, pull requests and `develop` still build, test and shrink the app, and a release attaches no APK and says "Android APK not shipped: signing secrets not configured". A half-configured set (the keystore without all three of the other secrets) fails `android-package` rather than skipping. There is no debug-key fallback: a runner's debug key changes every run, so an update would refuse to install over the last one.

## Installing

Needs Android 12 or newer. Download the APK on the phone or tablet, open it from the browser or the Files app, and allow installs from that app when asked.

## Owner setup, once

1. Create the keystore:

   ```bash
   keytool -genkeypair -v -keystore links-detektor-release.jks -keyalg RSA -keysize 4096 -validity 10000 -alias links-detektor
   ```

2. Encode it for a secret: `base64 -i links-detektor-release.jks | pbcopy`.
3. Add these repository secrets: `ANDROID_KEYSTORE_BASE64` (the encoded file), `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` (`links-detektor` above) and `ANDROID_KEY_PASSWORD`.

**Back the keystore and both passwords up somewhere safe.** Without them no update can ever be signed: users would have to uninstall the app to move to a build with a new key.

## Local builds

- `./gradlew :androidApp:installDebug` installs the debug build on a connected device or emulator.
- `./gradlew :androidApp:installDemo` installs a shrunk build (like release, signed with the debug key) to check that R8 did not break the app. It is never shipped.
- A signed release build locally: put `storeFile`, `storePassword`, `keyAlias` and `keyPassword` in a git-ignored `keystore.properties` at the repo root, or set `ANDROID_KEYSTORE_PATH`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`, then run `./gradlew :androidApp:assembleRelease`. With neither, the build is `androidApp-release-unsigned.apk`.

## Manual recovery

If a release has no APK (a failed run, or secrets added after the release): check out the tag, build with the four variables above set, then upload the checksum first and the APK last.

```bash
git checkout V
./gradlew :androidApp:assembleRelease
cp androidApp/build/outputs/apk/release/androidApp-release.apk links-detektor-android-V.apk
sha256sum links-detektor-android-V.apk > links-detektor-android-V.apk.sha256
gh release upload V links-detektor-android-V.apk.sha256 --clobber
gh release upload V links-detektor-android-V.apk --clobber
```

## Play Store, later

Needs a Play Console account (25 USD once) and an AAB (`bundleRelease`) step with Play App Signing. Not wired.
