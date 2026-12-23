package com.tilelauncher.data

import android.content.ComponentName
import android.content.pm.LauncherActivityInfo
import android.os.UserHandle

/** Identifies a launchable activity in a specific user profile. Stable across restarts. */
data class AppKey(val component: ComponentName, val userSerial: Long)

data class AppEntry(
    val key: AppKey,
    val label: String,
    val user: UserHandle,
    val info: LauncherActivityInfo,
    val isWorkProfile: Boolean,
) {
    val packageName: String get() = key.component.packageName
}

/** Tile footprint in small-cell units. LARGE is only offered for widget tiles. */
enum class TileSize(val w: Int, val h: Int) {
    // Les noms sont écrits dans la disposition enregistrée : ne pas renommer les quatre premiers,
    // ceux d'avant les tailles libres.
    SMALL(1, 1),
    MEDIUM(2, 2),
    WIDE(4, 2),
    LARGE(4, 4),
    W2H1(2, 1),
    W3H1(3, 1),
    W4H1(4, 1),
    W1H2(1, 2),
    W3H2(3, 2),
    W6H1(6, 1),
    W5H1(5, 1),
    W5H2(5, 2),
    W6H2(6, 2),
    W1H3(1, 3),
    W2H3(2, 3),
    W3H3(3, 3),
    W4H3(4, 3),
    W5H3(5, 3),
    W6H3(6, 3);

    /** Une case de large : pas de place pour le nom de l'appli. */
    val compact: Boolean get() = w == 1

    /** Une case de haut sur plusieurs de large : le nom n'a pas la place sous l'icône, il va à côté. */
    val flat: Boolean get() = h == 1 && w > 1
}

enum class TileKind {
    APP,
    FOLDER,
    WIDGET,
    /** A pinned app shortcut, e.g. a Chrome web app or "New Teams chat". */
    SHORTCUT;

    /** Sizes the resize button offers: by height, then by width. */
    val sizes: List<TileSize>
        get() = when (this) {
            APP, FOLDER, SHORTCUT -> listOf(
                TileSize.SMALL, TileSize.W2H1, TileSize.W3H1, TileSize.W4H1, TileSize.W5H1, TileSize.W6H1,
                TileSize.W1H2, TileSize.MEDIUM, TileSize.W3H2, TileSize.WIDE, TileSize.W5H2, TileSize.W6H2,
                TileSize.W1H3, TileSize.W2H3, TileSize.W3H3, TileSize.W4H3, TileSize.W5H3, TileSize.W6H3,
            )
            WIDGET -> listOf(TileSize.MEDIUM, TileSize.WIDE, TileSize.LARGE)
        }
}

/** Identifies a pinned shortcut across restarts. */
data class ShortcutRef(val packageName: String, val id: String, val userSerial: Long)

/** Width of the Start grid, in small cells. */
const val GRID_COLUMNS = 6

data class Tile(
    val id: Long,
    val kind: TileKind = TileKind.APP,
    val size: TileSize = TileSize.MEDIUM,
    val app: AppKey? = null,
    /** Folder this tile lives in; null for tiles on Start itself. */
    val parentId: Long? = null,
    /** Folder name, or a shortcut's label. */
    val title: String? = null,
    val widgetId: Int? = null,
    val shortcut: ShortcutRef? = null,
    /** Case du coin haut gauche ; -1 tant que la tuile n'a pas de place (enfant de dossier, place perdue). */
    val col: Int = -1,
    val row: Int = -1,
    /** Couleur choisie (ARGB) ; null : couleur d'accent, ou photo de fond. */
    val color: Int? = null,
    /** Dossier 1x1 affiché en 2x2 tant qu'il tient peu d'applis ; il reprend sa taille au-delà. */
    val grown: Boolean = false,
) {
    val placed: Boolean get() = col >= 0 && row >= 0

    fun at(col: Int, row: Int) = copy(col = col, row = row)
    fun unplaced() = copy(col = -1, row = -1)
}

/** A top-level Start tile joined with whatever it shows. */
sealed interface StartItem {
    val tile: Tile

    data class App(override val tile: Tile, val app: AppEntry) : StartItem
    data class Folder(override val tile: Tile, val children: List<App>) : StartItem
    data class Widget(override val tile: Tile) : StartItem
    data class Shortcut(override val tile: Tile, val ref: ShortcutRef, val label: String) : StartItem
}
