package com.tilelauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max

/**
 * Renders app icons for tiles. Sources, in order:
 * 1. the picture the user chose for this app,
 * 2. the selected icon pack,
 * 3. the adaptive icon's themed monochrome layer (API 33+), kept as an alpha mask tinted white on screen, unless the style is COLOR,
 * 4. the full-color icon.
 *
 * Quand la lecture des sources 3 et 4 rate, la dernière bonne copie gardée sur disque prend le relais.
 */
class IconLoader(private val context: Context) {

    /**
     * [glyph] icons are designed to sit directly on the accent and are drawn larger.
     * [tint] must be passed to `Image(colorFilter = …)`, or `tintedWith(ink)` on a tile: a monochrome
     * glyph is an ALPHA_8 mask, which draws black without it.
     * [custom] icons are pictures the user chose.
     * [missing] : la lecture a raté, à redemander plus tard.
     */
    class TileIcon(
        val bitmap: ImageBitmap,
        val glyph: Boolean,
        val tint: ColorFilter? = null,
        val custom: Boolean = false,
        val missing: Boolean = false,
    )

    // Borné en octets, pas en entrées : une icône couleur pèse 4 fois un glyphe ALPHA_8.
    private val cache = object : LruCache<AppKey, TileIcon>(CACHE_BYTES) {
        override fun sizeOf(key: AppKey, value: TileIcon) = value.bitmap.asAndroidBitmap().allocationByteCount
    }
    val sizePx = (96 * context.resources.displayMetrics.density).toInt()
    private val densityDpi = context.resources.displayMetrics.densityDpi

    // Image qu'Android renvoie, sans erreur, quand il ne parvient pas à lire l'icône d'une appli.
    private val fallback by lazy { renderFull(context.packageManager.defaultActivityIcon).asAndroidBitmap() }

    @Volatile private var style = IconStyle.GLYPH
    @Volatile private var pack: IconPack? = null
    private var packName: String? = null

    private val _version = MutableStateFlow(0)
    /** Changes whenever cached icons are invalidated, so callers can reload. */
    val version: StateFlow<Int> = _version

    suspend fun configure(style: IconStyle, iconPack: String?) {
        if (style == this.style && iconPack == packName) return
        val loaded = withContext(Dispatchers.IO) { iconPack?.let { IconPack.load(context, it) } }
        this.style = style
        this.pack = loaded
        this.packName = iconPack
        invalidate()
    }

    fun invalidate() {
        _version.value++
        cache.evictAll()
    }

    /** Drops [packageName]'s icons in every profile, so an updated app shows its new icon. */
    fun forget(packageName: String) {
        _version.value++
        cache.snapshot().keys.filter { it.component.packageName == packageName }.forEach { cache.remove(it) }
    }

    /** Remplace l'icône de l'appli par [picture], entière et centrée sur un carré transparent. */
    suspend fun setCustom(key: AppKey, picture: Bitmap) {
        withContext(Dispatchers.IO) {
            write(fitSquare(picture), customFile(key))
        }
        reload(key)
    }

    fun clearCustom(key: AppKey) {
        customFile(key).delete()
        reload(key)
    }

    private fun reload(key: AppKey) {
        _version.value++
        cache.remove(key)
    }

    // Le « - » est interdit dans un nom de paquet ou de classe : deux applis n'ont jamais le même fichier.
    private fun customFile(key: AppKey) =
        File(context.filesDir, "icons/${key.userSerial}-${key.component.packageName}-${key.component.className}.png")

    fun cached(app: AppEntry): TileIcon? = cache.get(app.key)

    suspend fun load(app: AppEntry): TileIcon = cache.get(app.key) ?: withContext(Dispatchers.IO) {
        val startVersion = _version.value
        val chosen = customFile(app.key).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }
        val fromPack = if (chosen == null) pack?.drawableFor(app.key.component, densityDpi) else null
        val icon = if (chosen != null) {
            TileIcon(chosen.asImageBitmap(), glyph = false, custom = true)
        } else if (fromPack != null) {
            TileIcon(renderFull(fromPack), glyph = true)
        } else {
            readSystemIcon(app)
        }
        // Un raté n'est pas gardé en mémoire : la prochaine demande relit chez Android.
        if (!icon.missing) cache.put(app.key, icon)
        // Icônes invalidées pendant le chargement : celle-ci est peut-être périmée. Marche parce que
        // la version change toujours avant que le cache soit vidé.
        if (_version.value != startVersion) cache.remove(app.key)
        icon
    }

    private fun readSystemIcon(app: AppEntry): TileIcon {
        val wanted = style
        val drawable = app.info.getIcon(densityDpi)
        val full = renderFull(drawable)
        val failed = full.asAndroidBitmap().sameAs(fallback)
        val mono = if (wanted == IconStyle.GLYPH) monochromeLayer(drawable) else null
        val fresh = if (mono != null) TileIcon(renderMonochrome(mono), glyph = true, tint = WHITE, missing = failed)
        else TileIcon(full, glyph = false, missing = failed)
        return recoverIcon(fresh, failed, save = { saveCopy(app, wanted, it) }, copy = { loadCopy(app.key, wanted) })
    }

    // ponytail: les copies des applis désinstallées restent ; Android vide ce dossier s'il manque de place.
    private fun copyFile(key: AppKey, style: IconStyle, mono: Boolean) = File(
        context.cacheDir,
        "icons/${key.userSerial}-${key.component.packageName}-${key.component.className}-$style${if (mono) "-mono" else ""}.png",
    )

    private fun saveCopy(app: AppEntry, style: IconStyle, icon: TileIcon) {
        val mono = icon.tint != null
        val file = copyFile(app.key, style, mono)
        // Déjà copiée depuis la dernière mise à jour de l'appli : pas de réécriture à chaque lecture.
        if (file.lastModified() > File(app.info.applicationInfo.sourceDir).lastModified()) return
        runCatching {
            var bitmap = icon.bitmap.asAndroidBitmap()
            // Un masque ALPHA_8 ne survit pas au PNG : peint en blanc, son alpha est repris à la lecture.
            if (mono) {
                val white = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
                Canvas(white).drawBitmap(bitmap, 0f, 0f, Paint().apply { color = android.graphics.Color.WHITE })
                bitmap = white
            }
            write(bitmap, file)
            copyFile(app.key, style, !mono).delete()
        }
    }

    private fun loadCopy(key: AppKey, style: IconStyle): TileIcon? {
        val mask = copyFile(key, style, mono = true)
        if (mask.exists()) {
            val alpha = BitmapFactory.decodeFile(mask.path)?.extractAlpha() ?: return null
            return TileIcon(alpha.asImageBitmap(), glyph = true, tint = WHITE, missing = true)
        }
        val bitmap = BitmapFactory.decodeFile(copyFile(key, style, mono = false).path) ?: return null
        return TileIcon(bitmap.asImageBitmap(), glyph = false, missing = true)
    }

    // Écrite à côté puis renommée : une écriture interrompue ne perd pas l'image précédente.
    private fun write(bitmap: Bitmap, file: File) {
        file.parentFile?.mkdirs()
        val partial = File(file.path + ".tmp")
        partial.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) }
        check(partial.renameTo(file))
    }

    private fun monochromeLayer(drawable: Drawable): Drawable? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && drawable is AdaptiveIconDrawable) {
            drawable.monochrome?.mutate()
        } else {
            null
        }

    private fun renderMonochrome(layer: Drawable): ImageBitmap {
        // Seule la forme compte : un masque ALPHA_8 pèse 4 fois moins qu'un ARGB_8888 blanc.
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ALPHA_8)
        // Adaptive layers are 108dp with a 72dp visible zone, so draw at 1.5x and crop to the safe zone.
        val inset = sizePx / 4
        layer.setBounds(-inset, -inset, sizePx + inset, sizePx + inset)
        layer.draw(Canvas(bitmap))
        return bitmap.asImageBitmap()
    }

    private fun renderFull(drawable: Drawable): ImageBitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        drawable.setBounds(0, 0, sizePx, sizePx)
        drawable.draw(Canvas(bitmap))
        return bitmap.asImageBitmap()
    }

    private fun fitSquare(source: Bitmap): Bitmap {
        val scale = sizePx.toFloat() / max(source.width, source.height)
        val left = (sizePx - source.width * scale) / 2
        val top = (sizePx - source.height * scale) / 2
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        Canvas(bitmap).drawBitmap(source, null, RectF(left, top, sizePx - left, sizePx - top), Paint(Paint.FILTER_BITMAP_FLAG))
        return bitmap
    }

    private companion object {
        const val CACHE_BYTES = 16 * 1024 * 1024
        val WHITE = ColorFilter.tint(Color.White)
    }
}
