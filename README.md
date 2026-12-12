<img src="assets/icon.svg" width="64" height="64" alt="">

# Materialize

A Material You icon pack for Android launchers, including POCO Launcher and HyperOS, which only
take icons from their Themes app. It comes with an app for choosing the icons' shape, colors,
style and size.

<img src="docs/screenshot.png" width="270" alt="The Materialize app: a home-screen preview of the themed icons">

The proof of concept themes 26 apps: 14 Google apps (Chrome, Gmail, Maps, YouTube, Drive, Photos,
Play Store, Google, Keep, Meet, Translate, Calendar, YT Music, Messages), 11 system apps covering
both the HyperOS/MIUI and Google versions (Phone, Contacts, Camera, Settings, Clock, Calculator,
Gallery, Files, Weather, Notes, Security), and Materialize itself.

## Two packs in one install

| Pack | What it is | Colors | Shape |
| --- | --- | --- | --- |
| **Materialize** | The app itself, ready to pick as soon as it's installed | Follow the wallpaper live (`@android:color/system_accent1_*`), with dark-mode variants | Squircle |
| **Materialize Custom** | A separate APK the app builds and installs on the phone | Wallpaper (captured at build time), 10 presets, or any hue and colorfulness | 12 shapes or none |

Launchers read an icon pack's drawables straight from its APK, so changing colors in an app has no
effect until a new APK exists. The app therefore **builds a real icon pack on the device**:

1. `pack-template` is a bare icon pack with placeholder PNGs. The build embeds it in the app's assets.
2. `PackBuilder` paints every icon at 256 px with the chosen settings, twice (light and night).
3. `PackAssembler` swaps the PNGs into the template, bumps the `versionCode` inside the binary
   manifest, and adds `assets/materialize.json` with the settings used.
4. The APK is signed (v2) with [apksig](https://android.googlesource.com/platform/tools/apksig)
   using a key generated in the Android Keystore, and then installed with `PackageInstaller`.

The first install asks for "Install unknown apps" permission and a confirmation. After that,
rebuilds update in place without a prompt on Android 12+. The status card loads the installed
pack's icons through `Resources.getIdentifier`, the same way a launcher does, so you can see
what the launcher will get.

## Using it on the phone

1. Install the app and open it. Pick a shape, colors, style and sizes; the preview updates live.
   The **Icons** tab shows every icon in the pack in that look, with a search bar to find an app
   by name or package.
   The round button beside the tabs builds the pack: **Install pack** the first time, then
   **Update pack** after you change settings.
2. Follow the steps under **Your pack**. The app finds your home app and shows the steps for it:

| Launcher | How the icons get there |
| --- | --- |
| Lawnchair, Nova, Smart Launcher, Niagara, Kvaesitso, Microsoft, Action, ColorOS/OxygenOS, Nothing, Motorola, Sony… | Tap **Install pack**, then pick **Materialize Custom** (or **Materialize**, for icons that follow the wallpaper) in the launcher's icon pack setting |
| POCO Launcher, HyperOS/MIUI launcher | These don't read icon pack apps. Tap **Send to Themes** and leave **Keep theme** on (see below) |
| One UI Home | Tap **Install pack**, then in Good Lock's Theme Park: Icon → Create new → Icon pack → **Materialize Custom** |
| Pixel Launcher | No icon pack support; use another launcher |

**Apply to a launcher** lists the third-party launchers Materialize knows, installed ones first and
the rest grayed out. Tap one to switch it to Materialize Custom (or Materialize, before the custom
pack is installed). Nova, Smart, Niagara, Action, Square Home, Apex, ADW and Lawnchair 2 take the
pack directly, usually after asking to confirm. Lawnchair, Kvaesitso, Microsoft and Hyperion have
no way for an app to set it, so their settings open for you to pick it under Icon pack.

After you change settings, tap **Update pack** (or **Send to Themes** again). If the launcher keeps
the old icons, select the pack again.

### POCO Launcher and HyperOS

These launchers only take icons from the Themes app, and outside China the Themes app has no
import button: it installs store themes only. Materialize gets in the way
[MTZ Tester](https://play.google.com/store/apps/details?id=com.arteneta.miuithemetester) does:

1. **Send to Themes** paints an icons-only theme (`Download/Materialize.mtz`) and starts the Themes
   app's `ApplyThemeForScreenshot` activity with its path and `ver2_step=ver2_step_apply`.
   **Try the other way** sends MTZ Tester's other variant (a `VIEW` intent with
   `RestorFromConfigurationChange=false`) for Themes versions that ignore the first.
   **Download .mtz** saves the theme to `Download/` and opens that file (a `VIEW` intent through
   a chooser), so you apply it with Themes, MTZ Tester or a file manager. It skips the entry
   point, so it still works when a Themes update closed it.
2. Themes treats a theme applied this way as a trial. When the trial is over it sends the ordered
   broadcast `miui.intent.action.CHECK_TIME_UP`, and its own receiver switches back to the default
   theme. **Keep theme** runs a foreground service (with a notification saying Materialize is
   active) that receives that broadcast first, at the highest priority, and aborts it. The
   service starts again after a reboot or an app update.
3. HyperOS kills background apps aggressively, so the app links to the **Autostart** list and asks
   to leave **battery optimization**.
4. Store updates of Themes tend to close the entry point. The app checks for that (the activity is
   missing or no longer exported) and points to **Uninstall updates** on the Themes app page,
   which usually opens it again.

**Reapply** (next to Send to Themes, and in the Keep theme notification) hands the last theme
back to Themes without repainting it, the way that last worked, and turns Keep theme back on. Use
it after the theme switched back, after turning Keep theme off, or just to reload it. The theme
file stays in the app's storage (`files/theme/Materialize.mtz`) for this.

Both the entry point and the broadcast are undocumented, so a Themes update can break either one.

**Shizuku (optional).** With [Shizuku](https://shizuku.rikka.app/) running, Materialize does steps 3
and 4 itself: `pm uninstall-system-updates com.android.thememanager`, and
`cmd deviceidle whitelist +dev.materialize` plus the background and Autostart (`10008`) app ops.

A `.mtz` is a zip with `description.xml` and `icons`, a nested zip of PNGs named
`<package>.<activity>.png` plus a `<package>.png` fallback. Themes have no night variant, so the
theme uses the colors for the light/dark mode the phone is in when you send it.

## Building

Requirements: JDK 17+ and the Android SDK (compileSdk 37.2). `local.properties` must point at the SDK.

```sh
./gradlew :app:assembleDebug        # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest    # repaints and re-signs the real template APK, checks signature + alignment
./gradlew :app:assembleRelease      # minified; set ANDROID_KEYSTORE_* env vars to sign with your key
```

`android.enableResourceOptimizations=false` in `gradle.properties` is required. It keeps the
template's resource paths readable (`res/drawable-nodpi-v4/gmail.png`), which is how the app
finds the PNGs to replace. The build fails if the paths get shortened.

## CI

`.github/workflows/ci.yml` runs on every pull request and every push to `main`. It runs the unit
tests, then builds the debug APK and attaches it to the run (Artifacts → `Materialize-debug`),
so a change can be tried on a phone without building it locally.

Debug APKs are signed with `app/debug.keystore` (password `android`), kept in the repo, so each one
installs over the last, whether CI or your machine built it. A debug APK can't update a release
install, or the other way round: they're signed with different keys.

## Releases

Both workflows run by hand from the Actions tab. Each builds the release APK and publishes it as a
GitHub release (Releases page) with the APK attached. The APK is also on the run's page under Artifacts.

| Workflow | Version | Tag | Notes list the PRs merged since |
| --- | --- | --- | --- |
| **Release** | `0.0.1`, `0.0.2`, … (patch +1 from the latest release) | `v0.0.2` | the last release |
| **Pre-release** | `0.0.2-beta 1`, `0.0.2-beta 2`, … (the next release + a beta counter) | `v0.0.2-beta.1` | the last pre-release |

Releases are signed with one release key, so each APK installs over the last. The workflows read
it from the repository secrets `ANDROID_KEYSTORE_BASE64` (the keystore, base64-encoded),
`ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS` and `ANDROID_KEY_PASSWORD`, and fail if any is
missing. Keep a copy of the keystore and its passwords outside GitHub: secrets can't be read back,
and an APK signed with any other key can't update an installed one.

## Adding apps, glyphs or shapes

Everything icon-related is generated from `icons/catalog.json` and `icons/glyphs/*.svg` by
`tools/generate.py` (needs Python 3.10+, Pillow and `rsvg-convert`). The generated files are
committed, so a normal build doesn't need Python.

1. Add an SVG (single-color paths) to `icons/glyphs/`.
2. Add an entry to `icons/catalog.json`: `id` (the drawable name), `label`, `category`, `glyph`, and
   the launcher `components` (`package/fully.qualified.Activity`). Run
   `adb shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER <package>` to
   find the component.
3. Run `python3 tools/generate.py`. Then check `docs/icons.png` and `docs/shapes.png`.

The generator centers each glyph's ink and evens out its optical weight. It also writes the glyph
and shape vectors, the built-in pack's icons, `appfilter.xml`/`drawable.xml` for both packs, the
template's placeholder PNGs, and `Catalog.kt`. Shapes are computed in `build_shapes()` (polar
curves, unions of circles, rounded polygons).

## Project layout

```
app/                    the settings app + built-in "Materialize" pack
  catalog/              generated catalog of apps and shapes
  color/                tonal palettes (wallpaper or HCT seed) → icon color pairs per style
  render/               shared icon geometry + PNG renderer
  keep/                 "Keep theme": the service that stops HyperOS reverting the theme
  launcher/             detects the home app, which decides the setup steps
  system/               Shizuku bridge, HyperOS Autostart and battery settings
  pack/                 template assembly, binary manifest patch, signing, install, readback,
                        and the HyperOS theme (.mtz) for POCO Launcher
  ui/                   Compose screens; the app re-themes with the palette being edited
pack-template/          the icon pack APK that gets repainted on the device
icons/                  catalog.json + source glyphs (see icons/glyphs/SOURCES.md)
tools/generate.py       resource generator
```

## Known limits

- Not yet tested on a real POCO phone. Pack building, signing, install, silent updates and
  launcher discovery (`org.adw.launcher.THEMES`, `com.novalauncher.THEME`) were verified on an
  Android 16 emulator.
- The built-in pack uses vector drawables so it can follow the wallpaper. If a launcher
  mishandles vectors, use the custom pack, which ships PNGs.
- The signing key lives in this app's Keystore. Uninstalling the app or clearing its data loses
  the key. The app then offers to uninstall the old custom pack before building a new one.
- Apps outside the catalog keep their own icons; the pack has no `iconback`/`iconmask` fallback yet.

Glyphs: Simple Icons (CC0) and Material Symbols (Apache 2.0); see `icons/glyphs/SOURCES.md`.
