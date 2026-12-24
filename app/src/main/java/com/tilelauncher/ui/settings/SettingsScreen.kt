package com.tilelauncher.ui.settings

import com.tilelauncher.R
import com.tilelauncher.ui.MetroButton
import com.tilelauncher.ui.tile.BackdropPreview
import androidx.compose.ui.res.stringResource
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Icon
import androidx.compose.ui.res.painterResource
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import com.tilelauncher.ui.theme.suggestedPartner
import com.tilelauncher.ui.theme.withDailyColors
import java.time.LocalDateTime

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
    Segmented(ThemeMode.entries, settings.theme, { stringResource(it.label) }) { mode -> onUpdate { it.copy(theme = mode) } }
    Section(stringResource(R.string.section_accent))
    AccentSwatches(settings.accent) { c -> onUpdate { it.copy(accent = c) } }
}

/**
 * Palette d'accents en pastilles, cinq par ligne ; [selected] est encadrée et nommée dessous.
 * [suggested] est seulement entourée de pointillés : rien n'est choisi à la place de l'utilisateur.
 */
@Composable
private fun AccentSwatches(selected: Int, suggested: Int? = null, onPick: (Int) -> Unit) {
    val metro = LocalMetro.current
    Column(Modifier.fillMaxWidth().selectableGroup()) {
        Accents.all.chunked(5).forEach { row ->
            Row(Modifier.fillMaxWidth()) {
                row.forEach { (name, color) ->
                    val on = selected == color.toArgb()
                    val colorName = stringResource(name)
                    val advised = suggested == color.toArgb()
                    val label = if (advised) stringResource(R.string.color_suggested, colorName) else colorName
                    Box(
                        Modifier
                            .weight(1f)
                            .height(48.dp)
                            .selectable(on, role = Role.RadioButton) { onPick(color.toArgb()) }
                            .semantics { contentDescription = label },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (advised) {
                            Canvas(Modifier.size(48.dp)) {
                                val dash = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))
                                drawRect(metro.foreground, style = Stroke(width = 2.dp.toPx(), pathEffect = dash))
                            }
                        }
                        Box(Modifier.size(40.dp).background(color).then(if (on) Modifier.border(3.dp, metro.foreground) else Modifier))
                    }
                }
            }
        }
        val advice = suggested?.let { accentName(it) }?.let { stringResource(R.string.color_suggested, it) }
        listOfNotNull(accentName(selected), advice).takeIf { it.isNotEmpty() }?.let {
            Text(it.joinToString(" · "), color = metro.subtle, fontSize = 15.sp, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
private fun accentName(argb: Int): String? = Accents.all.firstOrNull { it.second.toArgb() == argb }?.let { stringResource(it.first) }

/** Une des deux couleurs du dégradé : repliée, un appui ouvre la palette sous les deux cases. */
@Composable
private fun ColorField(label: String, argb: Int, open: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val metro = LocalMetro.current
    Column(
        modifier
            .border(2.dp, if (open) metro.accent else metro.subtle)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(label, color = metro.subtle, fontSize = 14.sp)
        Box(Modifier.fillMaxWidth().height(28.dp).background(Color(argb)))
        Text(accentName(argb).orEmpty(), fontSize = 17.sp, fontWeight = SemiLight)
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
        val random = settings.gradientRandomPerDay > 0
        val shown = remember(settings, resumeCount) { settings.withDailyColors(LocalDateTime.now()) }
        // 0 : palette fermée ; 1 : départ ; 2 : arrivée.
        var open by rememberSaveable { mutableIntStateOf(0) }
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            BackdropPreview(shown, stringResource(R.string.gradient_preview), Modifier.height(220.dp))
        }
        Toggle(stringResource(R.string.gradient_random), stringResource(R.string.gradient_random_detail), random) { on ->
            open = 0
            onUpdate { it.copy(gradientRandomPerDay = if (on) 4 else 0) }
        }
        if (random) {
            Text(stringResource(R.string.gradient_per_day), color = LocalMetro.current.subtle, fontSize = 15.sp)
            Segmented(listOf(1, 2, 4, 8, 24), settings.gradientRandomPerDay, { it.toString() }) { n ->
                onUpdate { it.copy(gradientRandomPerDay = n, gradientSeed = it.gradientSeed + 1) }
            }
        }
        if (!random) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            ColorField(stringResource(R.string.gradient_from), settings.gradientFrom, open == 1, Modifier.weight(1f)) { open = if (open == 1) 0 else 1 }
            ColorField(stringResource(R.string.gradient_to), settings.gradientTo, open == 2, Modifier.weight(1f)) { open = if (open == 2) 0 else 2 }
        }
        if (!random && open != 0) {
            val from = open == 1
            // La suggestion s'accorde avec l'autre couleur, celle qu'on n'est pas en train de changer.
            AccentSwatches(
                selected = if (from) settings.gradientFrom else settings.gradientTo,
                suggested = suggestedPartner(if (from) settings.gradientTo else settings.gradientFrom),
            ) { c ->
                open = 0
                onUpdate { if (from) it.copy(gradientFrom = c) else it.copy(gradientTo = c) }
            }
        }
        // La vague n'est pas un style à part : c'est une option des deux sens.
        val wave = settings.gradientStyle == GradientStyle.WAVE || settings.gradientStyle == GradientStyle.WAVE_HORIZONTAL
        val direction = when (settings.gradientStyle) {
            GradientStyle.WAVE -> GradientStyle.VERTICAL
            GradientStyle.WAVE_HORIZONTAL -> GradientStyle.HORIZONTAL
            else -> settings.gradientStyle
        }
        fun styleOf(direction: GradientStyle, wave: Boolean) = when {
            !wave || direction == GradientStyle.CLOUDS -> direction
            direction == GradientStyle.VERTICAL -> GradientStyle.WAVE
            else -> GradientStyle.WAVE_HORIZONTAL
        }
        Segmented(
            listOf(GradientStyle.VERTICAL, GradientStyle.HORIZONTAL, GradientStyle.CLOUDS),
            direction,
            {
                stringResource(
                    when (it) {
                        GradientStyle.VERTICAL -> R.string.gradient_vertical
                        GradientStyle.HORIZONTAL -> R.string.gradient_horizontal
                        else -> R.string.gradient_clouds
                    },
                )
            },
        ) { picked -> onUpdate { it.copy(gradientStyle = styleOf(picked, wave)) } }
        val shuffle = { onUpdate { it.copy(gradientSeed = it.gradientSeed + 1) } }
        if (direction != GradientStyle.CLOUDS) {
            Toggle(
                stringResource(R.string.gradient_wave),
                null,
                wave,
                action = { if (wave) ShuffleIcon(shuffle) },
            ) { on -> onUpdate { it.copy(gradientStyle = styleOf(direction, on)) } }
        } else {
            // Pas d'interrupteur vague pour les nuées : la flèche a sa propre ligne.
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) { ShuffleIcon(shuffle) }
        }
    }
}

@Composable
private fun TilesPage(settings: LauncherSettings, onUpdate: ((LauncherSettings) -> LauncherSettings) -> Unit, iconPacks: List<IconPackInfo>) {
    Section(stringResource(R.string.section_icon_style))
    Segmented(
        listOf(IconStyle.GLYPH, IconStyle.COLOR),
        settings.iconStyle,
        { stringResource(if (it == IconStyle.GLYPH) R.string.icon_style_glyph else R.string.icon_style_color) },
    ) { style -> onUpdate { it.copy(iconStyle = style) } }
    Text(stringResource(R.string.icon_style_glyph_detail), color = LocalMetro.current.subtle, fontSize = 15.sp)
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
    Text(
        title.uppercase(),
        color = LocalMetro.current.subtle,
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 10.dp),
    )
}

/** Choix exclusif en boutons côte à côte, l'actif rempli avec l'accent. */
@Composable
private fun <T> Segmented(options: List<T>, selected: T, label: @Composable (T) -> String, onPick: (T) -> Unit) {
    val metro = LocalMetro.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min).selectableGroup().border(2.dp, metro.foreground)) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .heightIn(min = 48.dp)
                    .background(if (on) metro.accent else Color.Transparent)
                    .selectable(on, role = Role.RadioButton) { onPick(option) }
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label(option), fontSize = 16.sp, textAlign = TextAlign.Center, color = if (on) accentInk(metro.accent) else metro.foreground)
            }
        }
    }
}

/** Ligne d'une liste à choix unique, de longueur variable (packs d'icônes) : un carré marque l'actif. */
@Composable
private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    val metro = LocalMetro.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).selectable(selected, role = Role.RadioButton, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(18.dp).border(2.dp, metro.foreground).padding(4.dp)) {
            if (selected) Box(Modifier.fillMaxSize().background(metro.accent))
        }
        Text(label, fontSize = 20.sp, fontWeight = SemiLight)
    }
}

/** Flèche tournante : tire une autre forme de vague ou de nuées. */
@Composable
private fun ShuffleIcon(onClick: () -> Unit) {
    Box(Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(
            painterResource(R.drawable.ic_refresh),
            stringResource(R.string.gradient_shuffle),
            Modifier.size(28.dp),
            tint = LocalMetro.current.foreground,
        )
    }
}

/** WP toggle: label, then On/Off with a rectangular switch ; [action] se place avant l'interrupteur. */
@Composable
private fun Toggle(
    label: String,
    detail: String?,
    checked: Boolean,
    action: @Composable () -> Unit = {},
    onChange: (Boolean) -> Unit,
) {
    val metro = LocalMetro.current
    Column(Modifier.fillMaxWidth().clickable { onChange(!checked) }) {
        Text(label, fontSize = 20.sp, fontWeight = SemiLight)
        detail?.let { Text(it, fontSize = 14.sp, color = metro.subtle) }
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 6.dp)) {
            Text(if (checked) stringResource(R.string.toggle_on) else stringResource(R.string.toggle_off), fontSize = 22.sp, fontWeight = SemiLight, modifier = Modifier.weight(1f))
            action()
            Box(Modifier.padding(start = 12.dp).size(width = 60.dp, height = 26.dp).border(2.dp, metro.foreground).padding(4.dp)) {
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
