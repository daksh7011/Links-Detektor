# Branding

The app mark is a placeholder (decision D8): two linked amber (`#ffb547`) pills on the stage colour (`#0d0c0a`), drawn from the design tokens.

`node scripts/make-icons.mjs` generates the desktop files below; the outputs are committed.

To use real artwork, overwrite these files:

- `branding/icon-1024.png`
- `desktopApp/icons/app.png`, `app.ico`, `app.icns`
- `desktopApp/src/main/resources/app-icon.png`
- once they exist: `androidApp/src/main/res/drawable/ic_launcher_foreground.xml` and `ic_launcher_monochrome.xml`
- once it exists: `iosApp/iosApp/Assets.xcassets/AppIcon.appiconset/icon-1024.png`
