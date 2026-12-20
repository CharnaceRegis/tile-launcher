# Tile Launcher

[![CI](https://github.com/prakash6018/tile-launcher/actions/workflows/ci.yml/badge.svg)](https://github.com/prakash6018/tile-launcher/actions/workflows/ci.yml)

An Android home screen inspired by the Windows Phone 8.1 Start screen. See [docs/DESIGN_PLAN.md](docs/DESIGN_PLAN.md) for the design.

## Features

**Start screen**
- Small, medium and wide tiles on a 6-column grid. Each tile stays where you put it, gaps included.
- Accent color (the 20 WP colors), dark/light/system theme, Selawik font.
- Tilt on press.
- Background picture that shows through the tiles, with optional parallax.

**Edit mode** (long-press a tile)
- The selected tile lifts and the others recede.
- Corner buttons: unpin, resize (every size drawn in dots, one per cell, tap one), and a "…" menu (app shortcuts, rename folder).
- Drag a tile anywhere, with auto-scroll at the screen edges. Tiles in the way move down.
- Rest a dragged app on another app or folder for 3 seconds (a ring fills up), then drop, to group them. Drop earlier and the tile underneath moves down instead.
- Back or tapping empty space leaves edit mode.

**Folders**
- The folder tile shows miniatures of its contents. Tap it to open it over the Start screen; the other tiles stay put.
- Long-press a tile inside an open folder to remove it from the folder or unpin it.
- Tap the folder title to rename it.

**Shortcuts and extras**
- "Add to home screen" from other apps becomes a tile, after a "pin to start" confirmation. That covers Chrome web apps, chat shortcuts and Maps directions. Apps that ask to pin a widget get a widget tile.
- Long-press an app in the list, or use "…" in edit mode, to see its shortcuts ("New email", "New chat"). Tap one to open it, or tap the pin to make it a tile.

**Elsewhere**
- App list: swipe left or tap →. Search (Enter opens the top result), letter groups, a–z jump grid. Long-press an app to pin it, open app info or uninstall.
- Long-press empty space on Start to add an Android widget (shown inside a tile), tidy the tiles (removes the gaps, can be undone), or open settings.
- Settings pivot with pages for theme, start, tiles and backup:
  - Icon style: glyph or full color.
  - ADW/Nova-format icon packs.
  - Layout export and import.
- First-run welcome screen: set as home.

## Build and run

Requires JDK 17+ and the Android SDK with platform 37 (Compose BOM 2026.09 needs compileSdk 37).

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell cmd package set-home-activity com.tilelauncher/.MainActivity
```

To switch back to the stock launcher, go to Settings → Apps → Default apps → Home app.

## Code map

| Area | Files |
|---|---|
| Layout data and edits | `data/Models.kt`, `data/LayoutOps.kt` (unit-tested), `data/LayoutStore.kt` |
| Grid placement | `data/TilePlacement.kt` (unit-tested) |
| Start screen, edit mode, drag, folders | `ui/start/StartScreen.kt`, `StartController.kt`, `StartChrome.kt` |
| Tile rendering, backdrop | `ui/tile/TileView.kt` |
| Icons and icon packs | `data/IconLoader.kt`, `data/IconPack.kt` |
| Widgets | `widgets/Widgets.kt`, binding flow in `MainActivity.kt` |
| Settings, welcome | `ui/settings/` |

## Notes

- App window close and Recents animations belong to the system (One UI Home / Pixel Launcher own gestures and Recents). Third-party launchers can't animate them.
- Layout is stored as JSON in the app's files directory, covered by Android Auto Backup. Settings use SharedPreferences.
- App, folder and shortcut tiles take any size from 1 to 4 cells wide and 1 or 2 high. Widget tiles keep medium, wide and 4×4.
- Selawik is Microsoft's open-source font under the SIL OFL ([SELAWIK_LICENSE.txt](SELAWIK_LICENSE.txt)). No Segoe or other Microsoft assets are bundled.
