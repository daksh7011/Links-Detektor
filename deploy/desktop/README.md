# Links Detektor desktop installers

Built by `.github/workflows/_desktop.yml` on a macOS, Windows and Linux runner, and attached to each GitHub release by `master.yml` (job `desktop`).

## Files on a release

For version `V`:

- `links-detektor-desktop-V-macos-arm64-unsigned.dmg`
- `links-detektor-desktop-V-windows-x64-unsigned.exe`
- `links-detektor-desktop-V-windows-x64-unsigned.msi`
- `links-detektor-desktop-V-linux-x64.deb`
- `links-detektor-desktop-V-linux-x64.rpm`
- `links-detektor-desktop-V-linux-x64.tar.gz`
- `links-detektor-desktop-V.sha256`, the checksums of the six files above. It is attached last, so its presence means the set is complete.

With signing on, `-unsigned` disappears from the macOS and Windows names. A macOS DMG that is signed but not notarized is named `-unnotarized`.

## Installing

**macOS (Apple silicon only).** Open the DMG and drag the app to Applications. An unsigned build shows "Apple could not verify Links Detektor is free of malware": click Done, then System Settings, Privacy & Security, Open Anyway.

**Windows.** Run the `.exe` or `.msi`. The install is per user: no administrator prompt, and the app goes under `%LOCALAPPDATA%`. An unsigned build shows SmartScreen "Windows protected your PC": click More info, then Run anyway.

**Linux.** `sudo apt install ./<file>.deb`, `sudo dnf install ./<file>.rpm`, or unpack the tarball and run `Links Detektor/bin/Links Detektor`.

## Turning signing on

Add these repository secrets. Every one is optional; a missing secret skips that step with a warning and never fails the build. A half-configured set (for example an identity without its certificate, or an Apple ID without its password) fails the build instead of skipping.

- macOS: `MACOS_CERT_P12_BASE64`, `MACOS_CERT_PASSWORD`, `MACOS_SIGN_IDENTITY`, `MACOS_NOTARY_APPLE_ID`, `MACOS_NOTARY_PASSWORD` (an app-specific password), `MACOS_NOTARY_TEAM_ID`. They need the Apple Developer Program and a Developer ID Application certificate. Export the certificate as `.p12` and encode it with `base64 -i cert.p12 | pbcopy`. `MACOS_SIGN_IDENTITY` is the certificate holder name without the "Developer ID Application: " prefix.
- Windows: `WINDOWS_CERT_PFX_BASE64`, `WINDOWS_CERT_PASSWORD`. Only the installer is signed, not the launcher inside it. Certificates issued since 2023 often live on a hardware or cloud HSM, so a PFX may not be obtainable; use Azure Trusted Signing or SignPath then.

The file names lose `-unsigned` on the next release.

## Version numbers

Installers compare numbers, so the build number is derived from the catalog `lib` version with a stage: alphaN is N, betaN is 30+N, rcN is 60+N, final is 99. Windows and Linux packages carry the build number, so alpha2 upgrades alpha1 in place and the final replaces every pre-release.

| `lib` | Marketing | Build | Android `versionCode` |
|---|---|---|---|
| `3.0.0-alpha1` | 3.0.0 | 3.0.1 | 3000001 |
| `3.0.0-beta2` | 3.0.0 | 3.0.32 | 3000032 |
| `3.0.0-rc1` | 3.0.0 | 3.0.61 | 3000061 |
| `3.0.0` | 3.0.0 | 3.0.99 | 3000099 |

macOS shows the marketing number and carries the build number underneath. Windows "Apps" and `dpkg -l` show `3.0.99` for 3.0.0.

## Manual recovery

The release workflow has no manual trigger, since that would re-run the publish. The workflow's build artifacts are kept 7 days, so "re-run failed jobs" on an older run fails at the download step of the attach job, and a later push that has moved `master` past the tag makes the gate decline to ship. Both cases are recovered by hand:

1. Check out the tag.
2. On each OS run `bash scripts/desktop-package.sh <macos-arm64|windows-x64|linux-x64>`. The files land in `build/desktop-dist/`.
3. Collect the six files, then `sha256sum` them into `links-detektor-desktop-<version>.sha256`.
4. `gh release upload <version> <files> --clobber`, and the checksum file last.
