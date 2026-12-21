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
 */
class IconLoader(private val context: Context) {

    /**
     * [glyph] icons are designed to sit directly on the accent and are drawn larger.
     * [tint] must be passed to `Image(colorFilter = …)`, or `tintedWith(ink)` on a tile: a monochrome
     * glyph is an ALPHA_8 mask, which draws black without it.
     * [custom] icons are pictures the user chose.
     */
    class TileIcon(val bitmap: ImageBitmap, val glyph: Boolean, val tint: ColorFilter? = null, val custom: Boolean = false)

    // Borné en octets, pas en entrées : une icône couleur pèse 4 fois un glyphe ALPHA_8.
    private val cache = object : LruCache<AppKey, TileIcon>(CACHE_BYTES) {
        override fun sizeOf(key: AppKey, value: TileIcon) = value.bitmap.asAndroidBitmap().allocationByteCount
    }
    val sizePx = (96 * context.resources.displayMetrics.density).toInt()
    private val densityDpi = context.resources.displayMetrics.densityDpi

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
            val file = customFile(key)
            file.parentFile?.mkdirs()
            // Écrite à côté puis renommée : une écriture interrompue ne perd pas l'icône précédente.
            val partial = File(file.path + ".tmp")
            partial.outputStream().use { check(fitSquare(picture).compress(Bitmap.CompressFormat.PNG, 100, it)) }
            check(partial.renameTo(file))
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
            val drawable = app.info.getIcon(densityDpi)
            val mono = if (style == IconStyle.GLYPH) monochromeLayer(drawable) else null
            if (mono != null) TileIcon(renderMonochrome(mono), glyph = true, tint = WHITE)
            else TileIcon(renderFull(drawable), glyph = false)
        }
        cache.put(app.key, icon)
        // Icônes invalidées pendant le chargement : celle-ci est peut-être périmée. Marche parce que
        // la version change toujours avant que le cache soit vidé.
        if (_version.value != startVersion) cache.remove(app.key)
        icon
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
