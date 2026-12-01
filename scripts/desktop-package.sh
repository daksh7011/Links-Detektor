#!/usr/bin/env bash
# Builds the native installers for one target, signs them when the secrets exist, renames them and smoke-launches the app.
# Usage: scripts/desktop-package.sh <macos-arm64|windows-x64|linux-x64>   (run from the repo root)
# Optional environment: MACOS_SIGN_IDENTITY, MACOS_KEYCHAIN, MACOS_NOTARY_APPLE_ID, MACOS_NOTARY_PASSWORD, MACOS_NOTARY_TEAM_ID,
# WINDOWS_CERT_PFX (a file path), WINDOWS_CERT_PASSWORD, VERSION.
set -euo pipefail

TARGET="${1:-}"
case "$TARGET" in
  macos-arm64 | windows-x64 | linux-x64) ;;
  *)
    echo "usage: scripts/desktop-package.sh <macos-arm64|windows-x64|linux-x64>" >&2
    exit 2
    ;;
esac

VERSION="${VERSION:-$(grep -m1 '^lib = ' gradle/libs.versions.toml | cut -d'"' -f2)}"
OUT=build/desktop-dist
BIN=desktopApp/build/compose/binaries/main
NAME="links-detektor-desktop-$VERSION"
rm -rf "$OUT"
mkdir -p "$OUT"

case "$TARGET" in
  macos-arm64)
    SIGN_ARGS=()
    SIGNED=false
    NOTARIZED=false
    if [ -n "${MACOS_SIGN_IDENTITY:-}" ]; then
      SIGNED=true
      SIGN_ARGS=(-Pcompose.desktop.mac.sign=true "-Pcompose.desktop.mac.signing.identity=$MACOS_SIGN_IDENTITY")
      if [ -n "${MACOS_KEYCHAIN:-}" ]; then
        SIGN_ARGS+=("-Pcompose.desktop.mac.signing.keychain=$MACOS_KEYCHAIN")
      fi
    else
      echo "::warning::MACOS_SIGN_IDENTITY not set: building an unsigned (ad hoc) DMG"
    fi
    # hdiutil fails now and then on hosted runners.
    built=false
    for attempt in 1 2 3; do
      if ./gradlew :desktopApp:packageDmg ${SIGN_ARGS[@]+"${SIGN_ARGS[@]}"}; then
        built=true
        break
      fi
      echo "packageDmg attempt $attempt failed" >&2
      if [ "$attempt" -lt 3 ]; then sleep 30; fi
    done
    "$built" || { echo "packageDmg failed three times" >&2; exit 1; }
    codesign --verify --deep --strict "$BIN/app/Links Detektor.app"
    if [ "$SIGNED" = true ] && [ -n "${MACOS_NOTARY_APPLE_ID:-}" ]; then
      # The password goes in through the environment, never argv, where `ps` would show it.
      env "ORG_GRADLE_PROJECT_compose.desktop.mac.notarization.password=${MACOS_NOTARY_PASSWORD:-}" \
        ./gradlew :desktopApp:notarizeDmg "${SIGN_ARGS[@]}" \
        "-Pcompose.desktop.mac.notarization.appleID=$MACOS_NOTARY_APPLE_ID" \
        "-Pcompose.desktop.mac.notarization.teamID=${MACOS_NOTARY_TEAM_ID:-}"
      NOTARIZED=true
    elif [ "$SIGNED" = true ]; then
      echo "::warning::MACOS_NOTARY_APPLE_ID not set: DMG is signed but not notarized"
    fi
    bash scripts/desktop-smoke.sh "$BIN/app/Links Detektor.app/Contents/MacOS/Links Detektor"
    SUFFIX=""
    if [ "$SIGNED" != true ]; then SUFFIX="-unsigned"; elif [ "$NOTARIZED" != true ]; then SUFFIX="-unnotarized"; fi
    cp "$BIN"/dmg/*.dmg "$OUT/$NAME-macos-arm64$SUFFIX.dmg"
    ;;

  windows-x64)
    ./gradlew :desktopApp:packageExe :desktopApp:packageMsi :desktopApp:createDistributable
    SUFFIX="-unsigned"
    if [ -n "${WINDOWS_CERT_PFX:-}" ]; then
      SIGNTOOL=$(find "/c/Program Files (x86)/Windows Kits/10/bin" -path '*x64/signtool.exe' 2>/dev/null | sort | tail -n 1 || true)
      if [ -z "$SIGNTOOL" ]; then
        echo "signtool.exe not found: cannot sign the installers" >&2
        exit 1
      fi
      for f in "$BIN"/exe/*.exe "$BIN"/msi/*.msi; do
        "$SIGNTOOL" sign //f "$WINDOWS_CERT_PFX" //p "${WINDOWS_CERT_PASSWORD:-}" //fd SHA256 \
          //tr http://timestamp.digicert.com //td SHA256 "$f"
      done
      SUFFIX=""
    else
      echo "::warning::WINDOWS_CERT_PFX not set: installers are unsigned"
    fi
    bash scripts/desktop-smoke.sh "$BIN/app/Links Detektor/Links Detektor.exe"
    cp "$BIN"/exe/*.exe "$OUT/$NAME-windows-x64$SUFFIX.exe"
    cp "$BIN"/msi/*.msi "$OUT/$NAME-windows-x64$SUFFIX.msi"
    ;;

  linux-x64)
    ./gradlew :desktopApp:packageDeb :desktopApp:packageRpm :desktopApp:createDistributable
    tar -C "$BIN/app" -czf "$OUT/$NAME-linux-x64.tar.gz" .
    cp "$BIN"/deb/*.deb "$OUT/$NAME-linux-x64.deb"
    cp "$BIN"/rpm/*.rpm "$OUT/$NAME-linux-x64.rpm"
    dpkg-deb --info "$OUT/$NAME-linux-x64.deb" | grep -qE '^ *Package: links-detektor$' || {
      echo "the .deb is not named links-detektor" >&2
      exit 1
    }
    LAUNCHER="$BIN/app/Links Detektor/bin/Links Detektor"
    if [ -n "${DISPLAY:-}" ]; then
      bash scripts/desktop-smoke.sh "$LAUNCHER"
    elif command -v xvfb-run >/dev/null 2>&1; then
      xvfb-run -a bash scripts/desktop-smoke.sh "$LAUNCHER"
    else
      echo "No display and no xvfb-run: install the xvfb package to smoke-launch the app" >&2
      exit 1
    fi
    ;;
esac

# Exactly the files for this target, each over 20 MB.
case "$TARGET" in
  macos-arm64) EXPECTED=1 ;;
  windows-x64) EXPECTED=2 ;;
  linux-x64) EXPECTED=3 ;;
esac
COUNT=$(find "$OUT" -type f | wc -l | tr -d ' ')
if [ "$COUNT" -ne "$EXPECTED" ]; then
  echo "expected $EXPECTED files in $OUT, found $COUNT" >&2
  exit 1
fi
for f in "$OUT"/*; do
  SIZE=$(wc -c <"$f" | tr -d ' ')
  if [ "$SIZE" -le 20000000 ]; then
    echo "$f is only $SIZE bytes" >&2
    exit 1
  fi
done
printf "%s\n" "$OUT"/*
