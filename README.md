# Tile Launcher

[![CI](https://github.com/CharnaceRegis/tile-launcher/actions/workflows/ci.yml/badge.svg)](https://github.com/CharnaceRegis/tile-launcher/actions/workflows/ci.yml)

An Android home screen inspired by the Windows Phone 8.1 Start screen. See [docs/DESIGN_PLAN.md](docs/DESIGN_PLAN.md) for the original design.

## Story

**Where it comes from.** Tile Launcher was started by Sai Prakash Reddy Chandupatla ([prakash6018/tile-launcher](https://github.com/prakash6018/tile-launcher)), under the MIT license: a Start screen with live tiles fed by notifications, an app list, page animations and a home-screen widget.

**Where this version went.** The goal became a launcher that is fluid, fast and easy to use, so it grew in another direction (December 2026):

1. **Static tiles.** Live tiles, notification access and animations were removed. Tiles are placed freely on a 6-column grid, in 18 sizes, and grouped into folders.
2. **Lighter icons.** White icons take less memory, and the cache is bounded.
3. **French.** The interface speaks English and French, and the screen is locked to portrait.
4. **A dock.** Five apps stay at the bottom while the tiles scroll behind them.
6. **Personal touches.** One color per tile, your own icon for an app.
7. **Backdrop.** A two-color gradient or clouds, as an alternative to the background picture, shown through the tiles and the app list. An animated plasma was considered and dropped.

One animation came back along the way: the tile you launch, and only that one, turns.

## Features

**Start screen**
- Tiles from 1×1 to 4×2 on a 6-column grid. Each tile stays where you put it, gaps included.
- Accent color (the 20 WP colors), dark/light/system theme, Selawik font.
- Tilt on press; the launched tile turns.
- Background picture that shows through the tiles, with optional parallax.
- Or a gradient between two colors: top to bottom, left to right, or clouds (with "another layout" to reshuffle them).
- Portrait only, in English or French.

**Dock**
- Five app slots and the all-apps arrow, fixed at the bottom. Tiles scroll behind it, blurred (Android 12+).
- Long-press an app in the list to pin it to the dock. Long-press a dock app to unpin it, or drag it to another slot.
- Hidden while a folder is open, a tile menu is shown, or in edit mode.

**Edit mode** (long-press a tile)
- The selected tile lifts and the others recede.
- Corner buttons: unpin, resize (every size drawn in dots, one per cell, tap one), a brush (tile color, app icon), and a "…" menu (app shortcuts, rename folder).
- Drag a tile anywhere, with auto-scroll at the screen edges. Pause over the edge of a tile and the tiles in the way move down, so you drop into the space you see.
- Rest a dragged app on the middle of another app or folder for 3 seconds (a ring fills up), then drop, to group them. Drop earlier and the tile underneath moves down instead.
- Back or tapping empty space leaves edit mode.

**Folders**
- The folder tile shows miniatures of its contents. Tap it to open it over the Start screen, apps shown as 2×2 tiles; the other tiles stay put.
- Long-press a tile inside an open folder to remove it from the folder or unpin it.
- An unnamed folder shows no title. Name it from its "…" menu in edit mode; tap an existing title to rename it.

**Shortcuts and extras**
- "Add to home screen" from other apps becomes a tile, after a "pin to start" confirmation. That covers Chrome web apps, chat shortcuts and Maps directions. Apps that ask to pin a widget get a widget tile.
- Long-press an app in the list, or use "…" in edit mode, to see its shortcuts ("New email", "New chat"). Tap one to open it, or tap the pin to make it a tile.

**Elsewhere**
- App list: swipe left, swipe down on Start (from the top of the grid, or anywhere on the dock), swipe up from the dock, or tap →. Search (Enter opens the top result), letter groups, a–z jump grid, same background as the tiles. Long-press an app to pin it, open app info or uninstall.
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
| Dock | `data/DockOps.kt` (unit-tested), `data/DockStore.kt`, `ui/start/Dock.kt` |
| Widgets | `widgets/Widgets.kt`, binding flow in `MainActivity.kt` |
| Settings, welcome | `ui/settings/` |

## Notes

- App window close and Recents animations belong to the system (One UI Home / Pixel Launcher own gestures and Recents). Third-party launchers can't animate them.
- Layout is stored as JSON in the app's files directory, covered by Android Auto Backup. Settings use SharedPreferences.
- App, folder and shortcut tiles take any size from 1 to 6 cells wide and 1 to 3 high. Widget tiles keep medium, wide and 4×4.
- Selawik is Microsoft's open-source font under the SIL OFL ([SELAWIK_LICENSE.txt](SELAWIK_LICENSE.txt)). No Segoe or other Microsoft assets are bundled.

## License

MIT, see [LICENSE](LICENSE). The original code is by Sai Prakash Reddy Chandupatla, later changes by CRegis. The Selawik font is under the SIL OFL ([SELAWIK_LICENSE.txt](SELAWIK_LICENSE.txt)).
