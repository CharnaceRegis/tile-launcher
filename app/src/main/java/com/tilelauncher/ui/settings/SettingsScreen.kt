package com.tilelauncher.ui.settings

import com.tilelauncher.R
import androidx.compose.ui.res.stringResource
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsBottomHeight
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tilelauncher.data.GradientStyle
import com.tilelauncher.data.IconPackInfo
import com.tilelauncher.data.IconStyle
import com.tilelauncher.data.LauncherSettings
import com.tilelauncher.data.ThemeMode
import com.tilelauncher.ui.theme.Accents
import com.tilelauncher.ui.theme.LocalMetro
import com.tilelauncher.ui.theme.SemiLight
import com.tilelauncher.ui.theme.accentInk
import java.util.Locale
import kotlinx.coroutines.launch

private val PAGES = listOf(R.string.page_theme, R.string.page_start, R.string.page_tiles, R.string.page_backup)

/** WP-style pivot: big lowercase headers that slide with the pages. */
@Composable
fun SettingsScreen(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    iconPacks: List<IconPackInfo>,
    /** Changes on every resume, so the default-home state is re-read after a trip to system settings. */
    resumeCount: Int,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit,
    onExport: () -> Unit,
    onImport: () -> Unit,
    onImportNova: () -> Unit,
    onImportNovaDock: () -> Unit,
) {
    val metro = LocalMetro.current
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState { PAGES.size }
    Column(Modifier.fillMaxSize().background(metro.background)) {
        Spacer(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Text(
            stringResource(R.string.app_name).uppercase(Locale.ROOT),
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 18.dp, top = 14.dp),
        )
        // Pivot WP : la page courante en tête, les suivantes derrière en boucle, pour que
        // les pages « à gauche » restent touchables au lieu de sortir de l'écran.
        Row(Modifier.horizontalScroll(rememberScrollState(), enabled = false)) {
            PAGES.indices.map { (pager.currentPage + it) % PAGES.size }.forEach { i ->
                Text(
                    stringResource(PAGES[i]),
                    fontSize = 52.sp,
                    fontWeight = FontWeight.Light,
                    color = if (i == pager.currentPage) metro.foreground else metro.subtle.copy(alpha = 0.6f),
                    modifier = Modifier
                        .clickable { scope.launch { pager.animateScrollToPage(i) } }
                        .padding(start = 16.dp, end = 4.dp),
                )
            }
        }
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth()) { page ->
            Column(
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 18.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                Spacer(Modifier.height(4.dp))
                when (PAGES[page]) {
                    R.string.page_theme -> ThemePage(settings, onUpdate)
                    R.string.page_start -> StartPage(settings, onUpdate, resumeCount, onPickBackground, onClearBackground)
                    R.string.page_tiles -> TilesPage(settings, onUpdate, iconPacks)
                    R.string.page_backup -> BackupPage(onExport, onImport, onImportNova, onImportNovaDock)
                }
                Spacer(Modifier.padding(bottom = 24.dp).windowInsetsBottomHeight(WindowInsets.navigationBars))
            }
        }
    }
}

private val ThemeMode.label
    get() = when (this) {
        ThemeMode.DARK -> R.string.theme_dark
        ThemeMode.LIGHT -> R.string.theme_light
        ThemeMode.SYSTEM -> R.string.theme_system
    }

@Composable
private fun ThemePage(settings: LauncherSettings, onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit) {
    Section(stringResource(R.string.section_background))
    ThemeMode.entries.forEach { mode ->
        Choice(stringResource(mode.label), settings.theme == mode) { onUpdate { it.copy(theme = mode) } }
    }
    Section(stringResource(R.string.section_accent))
    AccentSwatches(settings.accent) { c -> onUpdate { it.copy(accent = c) } }
}

/** Palette d'accents en pastilles, cinq par ligne ; [selected] est encadrée. */
@Composable
private fun AccentSwatches(selected: Int, onPick: (Int) -> Unit) {
    Accents.all.chunked(5).forEach { row ->
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { (name, color) ->
                Box(
                    Modifier
                        .weight(1f)
                        .aspectRatio(1f)
                        .background(color)
                        .then(if (selected == color.toArgb()) Modifier.border(3.dp, LocalMetro.current.foreground) else Modifier)
                        .clickable { onPick(color.toArgb()) },
                ) {
                    Text(stringResource(name), color = accentInk(color), fontSize = 11.sp, modifier = Modifier.align(Alignment.BottomStart).padding(4.dp))
                }
            }
        }
    }
}

@Composable
private fun StartPage(
    settings: LauncherSettings,
    onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit,
    resumeCount: Int,
    onPickBackground: () -> Unit,
    onClearBackground: () -> Unit,
) {
    DefaultHomeRow(resumeCount)
    Section(stringResource(R.string.section_start_background))
    Text(stringResource(R.string.start_background_hint), color = LocalMetro.current.subtle, fontSize = 15.sp)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetroButton(stringResource(R.string.choose), onPickBackground)
        if (settings.backgroundVersion != 0L) MetroButton(stringResource(R.string.remove), onClearBackground)
    }
    // Le dégradé l'emporte sur la photo : la parallaxe ne sert alors à rien.
    if (settings.backgroundVersion != 0L && !settings.gradient) {
        Toggle(stringResource(R.string.parallax), stringResource(R.string.parallax_detail), settings.parallax) { on -> onUpdate { it.copy(parallax = on) } }
    }
    Toggle(stringResource(R.string.gradient), stringResource(R.string.gradient_detail), settings.gradient) { on -> onUpdate { it.copy(gradient = on) } }
    if (settings.gradient) {
        Text(stringResource(R.string.gradient_from), color = LocalMetro.current.subtle, fontSize = 15.sp)
        AccentSwatches(settings.gradientFrom) { c -> onUpdate { it.copy(gradientFrom = c) } }
        Text(stringResource(R.string.gradient_to), color = LocalMetro.current.subtle, fontSize = 15.sp)
        AccentSwatches(settings.gradientTo) { c -> onUpdate { it.copy(gradientTo = c) } }
        GradientStyle.entries.forEach { style ->
            val label = when (style) {
                GradientStyle.VERTICAL -> R.string.gradient_vertical
                GradientStyle.HORIZONTAL -> R.string.gradient_horizontal
                GradientStyle.CLOUDS -> R.string.gradient_clouds
            }
            Choice(stringResource(label), settings.gradientStyle == style) { onUpdate { it.copy(gradientStyle = style) } }
        }
        if (settings.gradientStyle == GradientStyle.CLOUDS) {
            MetroButton(stringResource(R.string.gradient_shuffle), { onUpdate { it.copy(gradientSeed = it.gradientSeed + 1) } })
        }
    }
}

@Composable
private fun TilesPage(settings: LauncherSettings, onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit, iconPacks: List<IconPackInfo>) {
    Section(stringResource(R.string.section_icon_style))
    Choice(stringResource(R.string.icon_style_glyph), settings.iconStyle == IconStyle.GLYPH) { onUpdate { it.copy(iconStyle = IconStyle.GLYPH) } }
    Choice(stringResource(R.string.icon_style_color), settings.iconStyle == IconStyle.COLOR) { onUpdate { it.copy(iconStyle = IconStyle.COLOR) } }
    Section(stringResource(R.string.section_icon_pack))
    Choice(stringResource(R.string.icon_pack_none), settings.iconPack == null) { onUpdate { it.copy(iconPack = null) } }
    iconPacks.forEach { pack ->
        Choice(pack.label, settings.iconPack == pack.packageName) { onUpdate { it.copy(iconPack = pack.packageName) } }
    }
    if (iconPacks.isEmpty()) {
        Text(stringResource(R.string.icon_pack_hint), color = LocalMetro.current.subtle, fontSize = 15.sp)
    }
}

@Composable
private fun DefaultHomeRow(resumeCount: Int) {
    val context = LocalContext.current
    val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }
    // resumeCount is read so the state refreshes after returning from system settings.
    val isDefault = remember(resumeCount) { isDefaultHome(context) }
    PermissionRow(stringResource(R.string.default_home), stringResource(R.string.default_home_why), isDefault) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(RoleManager::class.java)
            roleRequest.launch(rm.createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}

private fun isDefaultHome(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        return context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)
    }
    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
    return context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == context.packageName
}

@Composable
private fun BackupPage(
    onExport: () -> Unit,
    onImport: () -> Unit,
    onImportNova: () -> Unit,
    onImportNovaDock: () -> Unit,
) {
    Text(
        stringResource(R.string.backup_hint),
        color = LocalMetro.current.subtle,
        fontSize = 15.sp,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetroButton(stringResource(R.string.export), onExport)
        MetroButton(stringResource(R.string.import_backup), onImport)
    }
    Text(
        stringResource(R.string.nova_hint),
        color = LocalMetro.current.subtle,
        fontSize = 15.sp,
    )
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        MetroButton(stringResource(R.string.import_nova), onImportNova)
        MetroButton(stringResource(R.string.import_nova_dock), onImportNovaDock)
    }
}

// --- Controls ---

@Composable
private fun Section(title: String) {
    Text(title, color = LocalMetro.current.subtle, fontSize = 17.sp, modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val metro = LocalMetro.current
    Text(
        label,
        fontSize = 22.sp,
        fontWeight = SemiLight,
        color = if (selected) metro.accent else metro.foreground,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
    )
}

/** WP toggle: label, then On/Off with a rectangular switch. */
@Composable
private fun Toggle(label: String, detail: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val metro = LocalMetro.current
    Column(Modifier.fillMaxWidth().clickable { onChange(!checked) }) {
        Text(label, fontSize = 20.sp, fontWeight = SemiLight)
        detail?.let { Text(it, fontSize = 14.sp, color = metro.subtle) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(if (checked) stringResource(R.string.toggle_on) else stringResource(R.string.toggle_off), fontSize = 22.sp, fontWeight = SemiLight, modifier = Modifier.weight(1f))
            Box(Modifier.size(width = 60.dp, height = 26.dp).border(2.dp, metro.foreground).padding(4.dp)) {
                if (checked) Box(Modifier.fillMaxSize().background(metro.accent))
                Box(
                    Modifier
                        .align(if (checked) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 0.dp)
                        .width(12.dp)
                        .fillMaxHeight()
                        .background(metro.foreground),
                )
            }
        }
    }
}

@Composable
fun MetroButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, filled: Boolean = false) {
    val metro = LocalMetro.current
    Box(
        modifier
            .then(if (filled) Modifier.background(metro.accent) else Modifier)
            .border(2.dp, if (filled) metro.accent else metro.foreground)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        Text(text, fontSize = 17.sp, color = if (filled) Color.White else metro.foreground)
    }
}

@Composable
private fun PermissionRow(title: String, why: String, granted: Boolean, onGrant: () -> Unit) {
    val metro = LocalMetro.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.weight(1f)) {
            Text(title, fontSize = 20.sp, fontWeight = SemiLight)
            Text(why, fontSize = 14.sp, color = metro.subtle)
        }
        Spacer(Modifier.width(12.dp))
        if (granted) Text(stringResource(R.string.granted_on), fontSize = 17.sp, color = metro.accent) else MetroButton(stringResource(R.string.turn_on), onGrant)
    }
}
