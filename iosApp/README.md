# iosApp

A thin SwiftUI shell for iPhone and iPad. Everything else, logic and UI, is the shared `:client` framework (`LinksDetektorClient`), built by Kotlin/Native.

## Prerequisites

macOS, Xcode, `brew install xcodegen`, JDK 21.

## Build and run

```sh
sh iosApp/generate.sh        # writes the version config, generates iosApp/iosApp.xcodeproj
open iosApp/iosApp.xcodeproj # or use the commands below
```

```sh
xcodebuild -project iosApp/iosApp.xcodeproj -scheme iosApp -configuration Debug \
  -destination 'platform=iOS Simulator,name=iPhone 17' -derivedDataPath build/ios build
xcrun simctl boot "iPhone 17"
xcrun simctl install "iPhone 17" build/ios/Build/Products/Debug-iphonesimulator/iosApp.app
xcrun simctl launch "iPhone 17" dev.slothiesmooth.linksdetektor
```

UI tests: `xcodebuild test -project iosApp/iosApp.xcodeproj -scheme iosApp -destination 'platform=iOS Simulator,name=iPhone 17'`.

`iosApp.xcodeproj` and `Configuration/Version.xcconfig` are generated and never committed. `Version.xcconfig` is only rewritten by `generate.sh`, so run it again after the catalog version changes.

## Swift rule

No force-unwrap, `try!`, `as!` or implicitly-unwrapped optionals. `sh scripts/swift-no-force.sh` enforces it, and it also flags a `!` inside string literals and comments, so avoid those there too.

## Distribution

Simulator only (decision D7); nothing is attached to a release. CI also compiles the device slice unsigned. TestFlight or the App Store needs the Apple Developer Program, a registered bundle id and an App Store Connect API key, and is a separate follow-up.
