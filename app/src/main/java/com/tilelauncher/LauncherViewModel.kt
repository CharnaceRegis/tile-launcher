package com.tilelauncher

import com.tilelauncher.R
import android.app.Application
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Rect
import android.os.Bundle
import android.content.ComponentName
import android.net.Uri
import android.os.Build
import android.os.Process
import android.os.UserManager
import android.widget.Toast
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tilelauncher.data.AppEntry
import com.tilelauncher.data.AppKey
import com.tilelauncher.data.AppShortcut
import com.tilelauncher.data.ShortcutRef
import com.tilelauncher.data.Shortcuts
import com.tilelauncher.data.AppRepository
import com.tilelauncher.data.DefaultLayout
import com.tilelauncher.data.DockOps
import com.tilelauncher.data.DockStore
import com.tilelauncher.data.IconLoader
import com.tilelauncher.data.IconPack
import com.tilelauncher.data.IconPackInfo
import com.tilelauncher.data.LauncherSettings
import com.tilelauncher.data.LayoutOps
import com.tilelauncher.data.LayoutStore
import com.tilelauncher.data.NovaImport
import com.tilelauncher.data.NovaItem
import com.tilelauncher.data.SettingsRepository
import com.tilelauncher.data.StartItem
import com.tilelauncher.data.Tile
import com.tilelauncher.data.TilePlacement
import com.tilelauncher.data.TileKind
import com.tilelauncher.data.TileSize
import com.tilelauncher.data.sampleSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.InputStream
import kotlin.math.max

@OptIn(ExperimentalCoroutinesApi::class)
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    private val layout = application.launcherApp.layout
    private val settingsRepository = SettingsRepository(application)
    private val shortcuts = Shortcuts(application)
    private val dockStore = DockStore(application)

    val iconLoader = IconLoader(application)
    private val repository = AppRepository(application, viewModelScope, iconLoader::forget)
    val widgetHost: AppWidgetHost = application.launcherApp.widgetHost
    val widgetManager: AppWidgetManager = AppWidgetManager.getInstance(application)

    val apps: StateFlow<List<AppEntry>> = repository.apps
    val settings: StateFlow<LauncherSettings> = settingsRepository.settings

    /** Null until the saved layout (or the first-run default) is loaded. */
    private val tiles = layout.tiles

    /** Top-level Start tiles joined with their apps; tiles for uninstalled apps are hidden, not deleted. */
    val startItems: StateFlow<List<StartItem>> = combine(tiles.filterNotNull(), repository.apps) { tiles, apps ->
        val byKey = apps.associateBy { it.key }
        // Une tuile revenue avec son application peut avoir perdu sa place entre-temps.
        resolve(shown(tiles, hiddenIds(tiles, byKey)), byKey)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val pinnedKeys: StateFlow<Set<AppKey>> = tiles.filterNotNull()
        .map { list -> list.mapNotNullTo(HashSet()) { it.app } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    private val _dock = MutableStateFlow(dockStore.load())
    /** Les [DockOps.SLOTS] cases du dock ; une appli désinstallée garde sa case jusqu'à ce qu'on la retire. */
    val dock: StateFlow<List<AppKey?>> = _dock

    /** Les cases du dock jointes à leurs applis ; une appli désinstallée laisse sa case vide. */
    val dockApps: StateFlow<List<AppEntry?>> = combine(_dock, repository.apps) { dock, apps ->
        val byKey = apps.associateBy { it.key }
        dock.map { it?.let(byKey::get) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, DockOps.empty())

    private val backgroundFile = File(application.filesDir, "start_background.jpg")

    val background: StateFlow<ImageBitmap?> = settings.map { it.backgroundVersion }.distinctUntilChanged()
        .mapLatest { version ->
            if (version == 0L) null
            else withContext(Dispatchers.IO) { BitmapFactory.decodeFile(backgroundFile.path)?.asImageBitmap() }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _iconPacks = MutableStateFlow<List<IconPackInfo>>(emptyList())
    val iconPacks: StateFlow<List<IconPackInfo>> = _iconPacks

    init {
        repository.start()
        viewModelScope.launch {
            if (!layout.awaitLoaded() && tiles.value == null) {
                val installed = repository.apps.first { it.isNotEmpty() }
                layout.set(withContext(Dispatchers.Default) { DefaultLayout.build(application, installed) })
            }
            deleteOrphanWidgets()
        }
        viewModelScope.launch {
            settings.collect { iconLoader.configure(it.iconStyle, it.iconPack) }
        }
        // Package changes can add or remove icon packs and change icons.
        viewModelScope.launch {
            repository.apps.collect {
                _iconPacks.value = withContext(Dispatchers.IO) { IconPack.installed(application) }
            }
        }
    }

    private fun resolve(tiles: List<Tile>, byKey: Map<AppKey, AppEntry>): List<StartItem> {
        val installed = byKey.keys.mapTo(HashSet()) { it.component.packageName to it.userSerial }
        val children = tiles.filter { it.parentId != null }.groupBy { it.parentId }
        return tiles.filter { it.parentId == null }.mapNotNull { t ->
            when (t.kind) {
                TileKind.APP -> t.app?.let(byKey::get)?.let { StartItem.App(t, it) }
                TileKind.FOLDER -> children[t.id].orEmpty()
                    .mapNotNull { c -> c.app?.let(byKey::get)?.let { StartItem.App(c, it) } }
                    .takeIf { it.isNotEmpty() }
                    ?.let { StartItem.Folder(t, it) }
                TileKind.WIDGET -> t.widgetId?.let { StartItem.Widget(t) }
                // Shown while the owning app is installed for that profile.
                TileKind.SHORTCUT -> t.shortcut
                    ?.takeIf { ref -> installed.contains(ref.packageName to ref.userSerial) }
                    ?.let { StartItem.Shortcut(t, it, t.title.orEmpty()) }
            }
        }
    }

    private fun hiddenIds(tiles: List<Tile>, byKey: Map<AppKey, AppEntry>): Set<Long> {
        val top = LayoutOps.topLevel(tiles).mapTo(HashSet()) { it.id } - resolve(tiles, byKey).mapTo(HashSet()) { it.tile.id }
        // Les applis absentes d'un dossier ne comptent pas non plus pour sa taille.
        return top + tiles.filter { it.parentId != null && it.app !in byKey }.map { it.id }
    }

    /** La disposition telle que l'accueil la montre : places réglées, petits dossiers agrandis. */
    private fun shown(tiles: List<Tile>, hidden: Set<Long>): List<Tile> =
        LayoutOps.sizeFolders(TilePlacement.settle(tiles, hidden), hidden)

    // --- Apps ---

    fun launch(app: AppEntry, sourceBounds: Rect?, options: Bundle?) = repository.launch(app, sourceBounds, options)
    fun openAppInfo(app: AppEntry) = repository.openAppInfo(app)
    fun uninstall(app: AppEntry) = repository.uninstall(app)

    // --- Layout ---

    fun pin(app: AppEntry) = updateTiles { tiles, _ -> LayoutOps.pinApp(tiles, app.key) }
    fun resize(tileId: Long, size: TileSize) = updateTiles { tiles, hidden -> LayoutOps.resize(tiles, tileId, size, hidden) }
    fun place(tileId: Long, col: Int, row: Int) =
        updateTiles { tiles, hidden -> TilePlacement.place(tiles, tileId, col, row, hidden) }

    /** Disposition avant et après le dernier rangement, tant qu'on peut encore l'annuler. */
    private val tidied = MutableStateFlow<Pair<List<Tile>, List<Tile>>?>(null)

    /** Faux dès que la disposition a changé depuis : annuler effacerait ce changement. */
    val canUndoTidy: StateFlow<Boolean> = combine(tidied, tiles) { t, now -> t != null && t.second == now }
        .stateIn(viewModelScope, SharingStarted.Eagerly, false)

    fun tidy() {
        val before = tiles.value ?: return
        updateTiles { tiles, hidden -> TilePlacement.tidy(tiles, hidden) }
        val after = tiles.value ?: return
        if (after != before) tidied.value = before to after
    }

    fun undoTidy() {
        val (before, after) = tidied.value ?: return
        tidied.value = null
        layout.update { if (it == after) before else it }
    }

    fun forgetTidy() {
        tidied.value = null
    }

    fun dropOnto(draggedId: Long, targetId: Long) = updateTiles { tiles, _ -> LayoutOps.dropOnto(tiles, draggedId, targetId) }
    fun removeFromFolder(childId: Long) = updateTiles { tiles, _ -> LayoutOps.removeFromFolder(tiles, childId) }
    fun rename(tileId: Long, title: String) = updateTiles { tiles, _ -> LayoutOps.rename(tiles, tileId, title) }
    fun setTileColor(tileId: Long, color: Int?) = updateTiles { tiles, _ -> LayoutOps.setColor(tiles, tileId, color) }

    fun unpin(tileId: Long) {
        val removed = layout.update(asShown { tiles, _ -> LayoutOps.remove(tiles, tileId) })
        releaseResources(removed)
    }

    private fun updateTiles(transform: (List<Tile>, Set<Long>) -> List<Tile>) {
        layout.update(asShown(transform))
    }

    /** Applies [transform] to the layout as shown on Start, along with the ids of its hidden tiles. */
    private fun asShown(transform: (List<Tile>, Set<Long>) -> List<Tile>): (List<Tile>) -> List<Tile> = { tiles ->
        val hidden = hiddenIds(tiles, apps.value.associateBy { it.key })
        LayoutOps.sizeFolders(transform(shown(tiles, hidden), hidden), hidden)
    }

    /** Frees what removed tiles held: widget ids, shortcut pins and cached icons. */
    private fun releaseResources(removed: List<Tile>) {
        removed.mapNotNull { it.widgetId }.forEach { widgetHost.deleteAppWidgetId(it) }
        val refs = removed.mapNotNull { it.shortcut }
        if (refs.isEmpty()) return
        refs.forEach(shortcuts::deleteIcon)
        val remaining = tiles.value.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            shortcuts.syncPins(remaining, refs.map { it.packageName to it.userSerial })
        }
    }

    // --- Dock ---

    fun pinToDock(app: AppEntry) {
        // Une case affichée vide (appli désinstallée) doit pouvoir resservir : sinon « dock plein » sur un dock à trous.
        // La case est choisie sur le dock affiché, mais écrite dans le dock enregistré : les autres applis désinstallées gardent la leur.
        val shown = dockApps.value
        val next = DockOps.pin(_dock.value, app.key) { shown[it] == null }
            ?: return toast(this.app.getString(R.string.toast_dock_full))
        setDock(next)
    }

    fun unpinFromDock(key: AppKey) = setDock(DockOps.unpin(_dock.value, key))

    fun moveInDock(from: Int, to: Int) = setDock(DockOps.move(_dock.value, from, to))

    private fun setDock(dock: List<AppKey?>) {
        if (dock == _dock.value) return
        _dock.value = dock
        dockStore.save(dock)
    }

    // --- Shortcuts ---

    suspend fun shortcutsFor(app: AppEntry): List<AppShortcut> = withContext(Dispatchers.IO) { shortcuts.forApp(app) }

    fun launchShortcut(ref: ShortcutRef, bounds: Rect?, options: Bundle?) = shortcuts.start(ref, bounds, options)

    /** Pins one of an app's own shortcuts as a tile (from the long-press menu). */
    fun pinShortcut(shortcut: AppShortcut) {
        val ref = shortcut.ref
        if (tiles.value.orEmpty().any { it.shortcut == ref }) return
        updateTiles { tiles, _ ->
            LayoutOps.add(tiles, Tile(id = 0, kind = TileKind.SHORTCUT, size = TileSize.MEDIUM, title = shortcut.label, shortcut = ref))
        }
        val now = tiles.value.orEmpty()
        viewModelScope.launch(Dispatchers.IO) {
            shortcuts.saveIcon(ref, shortcut.info)
            shortcuts.syncPins(now, listOf(ref.packageName to ref.userSerial))
        }
    }

    fun shortcutIcon(ref: ShortcutRef): ImageBitmap? = shortcuts.loadIcon(ref)

    // --- Widgets ---

    fun installedWidgets(): List<AppWidgetProviderInfo> =
        widgetManager.installedProviders.sortedBy { it.loadLabel(app.packageManager).lowercase() }

    fun addWidgetTile(widgetId: Int, info: AppWidgetProviderInfo) {
        val dp = app.resources.displayMetrics.density
        val size = when {
            info.minHeight / dp > 200 -> TileSize.LARGE
            info.minWidth / dp > 150 -> TileSize.WIDE
            else -> TileSize.MEDIUM
        }
        updateTiles { tiles, _ -> LayoutOps.add(tiles, Tile(id = 0, kind = TileKind.WIDGET, size = size, widgetId = widgetId)) }
    }

    fun deleteWidget(widgetId: Int) = widgetHost.deleteAppWidgetId(widgetId)

    private fun deleteOrphanWidgets() {
        val used = tiles.value.orEmpty().mapNotNullTo(HashSet()) { it.widgetId }
        widgetHost.appWidgetIds.filterNot { it in used }.forEach { widgetHost.deleteAppWidgetId(it) }
    }

    // --- Settings ---

    fun updateSettings(transform: (LauncherSettings) -> LauncherSettings) = settingsRepository.update(transform)

    /** Copies the picked image, cropped to the screen plus room for parallax, so it survives the picker's grant. */
    fun setBackground(uri: Uri) {
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val metrics = app.resources.displayMetrics
                    val w = metrics.widthPixels
                    val h = (metrics.heightPixels * 1.3f).toInt()
                    val source = decode(uri, max(w, h))
                    val cropped = centerCrop(source, w, h)
                    backgroundFile.outputStream().use { cropped.compress(Bitmap.CompressFormat.JPEG, 90, it) }
                }.isSuccess
            }
            // Choisir une photo, c'est vouloir la photo : le dégradé s'efface.
            if (ok) updateSettings { it.copy(backgroundVersion = System.currentTimeMillis(), gradient = false) }
            else toast(app.getString(R.string.toast_bad_picture))
        }
    }

    fun clearBackground() {
        backgroundFile.delete()
        updateSettings { it.copy(backgroundVersion = 0) }
    }

    /** Remplace l'icône d'une appli par l'image choisie ; image illisible : l'icône actuelle reste. */
    fun setAppIcon(key: AppKey, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                // [decode] rend entre 2 et 4 fois la taille demandée, si l'image est assez grande.
                val picture = withContext(Dispatchers.IO) { decode(uri, iconLoader.sizePx / 2) }
                iconLoader.setCustom(key, picture)
            }.onFailure { toast(app.getString(R.string.toast_bad_picture)) }
        }
    }

    fun clearAppIcon(key: AppKey) = iconLoader.clearCustom(key)

    private fun decode(uri: Uri, targetMax: Int): Bitmap =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(app.contentResolver, uri)) { decoder, info, _ ->
                val sample = sampleSize(max(info.size.width, info.size.height), targetMax)
                if (sample > 1) decoder.setTargetSampleSize(sample)
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            // Avant Android 9 : une première lecture pour les dimensions, une seconde sous-échantillonnée.
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            fun read() = app.contentResolver.openInputStream(uri)!!.use { BitmapFactory.decodeStream(it, null, options) }
            read()
            options.inSampleSize = sampleSize(max(options.outWidth, options.outHeight), targetMax)
            options.inJustDecodeBounds = false
            read()!!
        }

    private fun centerCrop(src: Bitmap, w: Int, h: Int): Bitmap {
        val scale = max(w.toFloat() / src.width, h.toFloat() / src.height)
        val sw = (w / scale).toInt().coerceAtMost(src.width)
        val sh = (h / scale).toInt().coerceAtMost(src.height)
        val region = Bitmap.createBitmap(src, (src.width - sw) / 2, (src.height - sh) / 2, sw, sh)
        return Bitmap.createScaledBitmap(region, w, h, true)
    }

    // --- Backup ---

    fun exportLayout(uri: Uri) {
        viewModelScope.launch {
            val json = JSONObject()
                .put("format", 1)
                .put("tiles", LayoutStore.encode(tiles.value.orEmpty().filter { it.kind != TileKind.WIDGET && it.kind != TileKind.SHORTCUT }))
                .put("settings", SettingsRepository.toJson(settings.value))
                .put("dock", DockStore.encode(_dock.value))
            val ok = withContext(Dispatchers.IO) {
                runCatching { app.contentResolver.openOutputStream(uri)!!.use { it.write(json.toString(2).encodeToByteArray()) } }.isSuccess
            }
            toast(app.getString(if (ok) R.string.toast_exported else R.string.toast_export_failed))
        }
    }

    fun importLayout(uri: Uri) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val json = JSONObject(app.contentResolver.openInputStream(uri)!!.use { readBackup(it) })
                    // Une sauvegarde d'avant le dock n'a pas la clé : le dock est alors vidé.
                    val dock = json.optJSONArray("dock")?.let(DockStore::decode) ?: DockOps.empty()
                    Triple(LayoutStore.restore(json.getJSONArray("tiles")), json.optJSONObject("settings"), dock)
                }.getOrNull()?.takeIf { (tiles, _, _) -> tiles.isNotEmpty() }
            }
            if (parsed == null) {
                toast(app.getString(R.string.toast_not_backup))
                return@launch
            }
            val (imported, settingsJson, dock) = parsed
            tiles.value.orEmpty().mapNotNull { it.widgetId }.forEach { widgetHost.deleteAppWidgetId(it) }
            layout.set(imported)
            setDock(dock)
            settingsJson?.let { o -> updateSettings { SettingsRepository.fromJson(o, it) } }
            toast(app.getString(R.string.toast_imported))
        }
    }

    /**
     * Remplace l'accueil et le dock par ceux de l'export Nova choisi. Le thème ne bouge pas.
     * [dockOnly] : seul le dock est repris, les tuiles restent ; sans appli de dock installée, rien ne change.
     */
    fun importNova(uri: Uri, dockOnly: Boolean = false) {
        viewModelScope.launch {
            val installed = apps.value.mapTo(HashSet()) { it.key }
            val serial = app.getSystemService(UserManager::class.java).getSerialNumberForUser(Process.myUserHandle())
            val parsed = withContext(Dispatchers.IO) {
                runCatching {
                    val json = app.contentResolver.openInputStream(uri)!!.use { readBackup(it) }
                    (if (dockOnly) emptyList() else NovaImport.parse(json)) to NovaImport.parseDock(json)
                }.getOrNull()
            }
            if (dockOnly) {
                val dock = parsed?.second?.map { c -> c?.let { novaKey(it, serial, installed) } }
                val count = dock?.count { it != null } ?: 0
                if (count == 0) return@launch toast(app.getString(R.string.toast_nova_no_dock))
                setDock(dock!!)
                return@launch toast(app.resources.getQuantityString(R.plurals.toast_nova_dock_imported, count, count))
            }
            val imported = parsed?.let { novaTiles(it.first, serial, installed) }?.takeIf { it.isNotEmpty() }
            if (imported == null) {
                toast(app.getString(R.string.toast_not_nova))
                return@launch
            }
            tiles.value.orEmpty().mapNotNull { it.widgetId }.forEach { widgetHost.deleteAppWidgetId(it) }
            layout.set(imported)
            setDock(parsed.second.map { c -> c?.let { novaKey(it, serial, installed) } })
            val count = imported.count { it.kind == TileKind.APP }
            toast(app.resources.getQuantityString(R.plurals.toast_nova_imported, count, count))
        }
    }

    /**
     * Seules les applis installées dans le profil principal deviennent des tuiles, en MEDIUM : une 2x2
     * ne tient pas aux positions d'une grille Nova de 6 colonnes, on garde donc l'ordre de lecture.
     * Sans position, `repair` range tout dans l'ordre de la liste ; il retire aussi les dossiers vides
     * et réduit à une tuile simple, à sa place, un dossier d'une seule appli.
     */
    private fun novaTiles(items: List<NovaItem>, serial: Long, installed: Set<AppKey>): List<Tile> {
        fun key(a: NovaItem.App) = novaKey(a.component, serial, installed)
        val out = ArrayList<Tile>()
        var nextId = 1L
        for (item in items) {
            when (item) {
                is NovaItem.App -> key(item)?.let {
                    out += Tile(id = nextId++, size = TileSize.MEDIUM, app = it)
                }
                is NovaItem.Folder -> {
                    val folderId = nextId++
                    out += Tile(id = folderId, kind = TileKind.FOLDER, size = TileSize.MEDIUM, title = item.title)
                    item.apps.mapNotNull(::key).forEach { out += Tile(id = nextId++, size = TileSize.SMALL, app = it, parentId = folderId) }
                }
            }
        }
        // Un dossier coupé de ses enfants par la limite est vide : repair le retire.
        return LayoutOps.repair(out.take(LayoutOps.MAX_TILES))
    }

    /** Sur Android, un composant JSON null arrive en "null" : unflattenFromString le rejette. */
    private fun novaKey(component: String, serial: Long, installed: Set<AppKey>): AppKey? =
        ComponentName.unflattenFromString(component)?.let { AppKey(it, serial) }?.takeIf { it in installed }

    /** Le fichier vient du sélecteur : sa taille est bornée avant de le charger en mémoire. */
    private fun readBackup(input: InputStream): String {
        val buffer = ByteArray(MAX_BACKUP_BYTES + 1)
        var length = 0
        while (length < buffer.size) {
            val read = input.read(buffer, length, buffer.size - length)
            if (read < 0) break
            length += read
        }
        require(length <= MAX_BACKUP_BYTES) { "Backup too large" }
        return buffer.decodeToString(0, length)
    }

    private fun toast(text: String) = Toast.makeText(app, text, Toast.LENGTH_SHORT).show()

    override fun onCleared() {
        repository.stop()
    }

    private companion object {
        const val MAX_BACKUP_BYTES = 1 shl 20
    }
}
