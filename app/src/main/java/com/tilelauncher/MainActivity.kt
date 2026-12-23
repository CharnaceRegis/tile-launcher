package com.tilelauncher

import android.app.role.RoleManager
import android.app.ActivityOptions
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProviderInfo
import android.content.ComponentName
import android.content.Intent
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.tilelauncher.data.AppEntry
import com.tilelauncher.data.AppKey
import com.tilelauncher.data.ShortcutRef
import com.tilelauncher.data.TileSize
import com.tilelauncher.ui.tile.ShortcutMenuActions
import com.tilelauncher.ui.applist.AppListScreen
import com.tilelauncher.ui.applist.rowKey
import com.tilelauncher.ui.settings.SettingsScreen
import com.tilelauncher.ui.settings.WelcomeScreen
import com.tilelauncher.ui.start.StartActions
import com.tilelauncher.ui.start.StartController
import com.tilelauncher.ui.start.StartScreen
import com.tilelauncher.ui.start.TileEnv
import com.tilelauncher.ui.start.Turnstile
import com.tilelauncher.ui.theme.MetroTheme
import com.tilelauncher.ui.theme.metroColors
import com.tilelauncher.ui.theme.resolveLight
import com.tilelauncher.ui.theme.withDailyColors
import com.tilelauncher.widgets.WidgetPicker
import java.time.LocalDateTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.graphics.Color as ComposeColor

private const val PAGE_START = 0
private const val PAGE_APPS = 1
private const val REQUEST_CONFIGURE_WIDGET = 41

private val AppKeySaver = listSaver<AppKey?, Any>(
    save = { key -> key?.let { listOf(it.component, it.userSerial) }.orEmpty() },
    restore = { AppKey(it[0] as ComponentName, it[1] as Long) },
)

class MainActivity : ComponentActivity() {

    private val viewModel: LauncherViewModel by viewModels()
    /** Home intents; the value says whether the launcher was already in front when it arrived. */
    private val homePresses = MutableSharedFlow<Boolean>(extraBufferCapacity = 1)
    private val lifecycleEvents = MutableSharedFlow<Lifecycle.Event>(extraBufferCapacity = 8)
    private val resumed = MutableStateFlow(false)
    private val resumeCount = MutableStateFlow(0)
    // Compte les fins de transition d'entrée : le fly-in attend la suivante pour ne pas se jouer sous la fenêtre qui se referme.
    private val enterAnimations = MutableStateFlow(0)
    // Android met l'activité en pause avant onNewIntent, même au premier plan : seul un ON_STOP dit qu'on revient d'une appli.
    private var stoppedSinceResume = false

    /** Widget being added while the bind/configure screens are up. */
    private var pendingWidget: Pair<Int, AppWidgetProviderInfo>? = null
    private val bindWidget = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val (id, info) = pendingWidget ?: return@registerForActivityResult
        if (result.resultCode == RESULT_OK) configureOrAddWidget(id, info) else abandonWidget(id)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        applySystemBars(light = false)
        super.onCreate(savedInstanceState)
        lifecycle.addObserver(LifecycleEventObserver { _, event ->
            lifecycleEvents.tryEmit(event)
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    resumed.value = true
                    stoppedSinceResume = false
                    resumeCount.value++
                }
                Lifecycle.Event.ON_PAUSE -> resumed.value = false
                Lifecycle.Event.ON_STOP -> stoppedSinceResume = true
                else -> Unit
            }
        })
        setContent {
            LauncherRoot(this, viewModel, homePresses, lifecycleEvents, resumed, resumeCount, enterAnimations)
        }
    }

    override fun onEnterAnimationComplete() {
        super.onEnterAnimationComplete()
        enterAnimations.value++
    }

    override fun onStart() {
        super.onStart()
        runCatching { viewModel.widgetHost.startListening() }
    }

    override fun onStop() {
        super.onStop()
        runCatching { viewModel.widgetHost.stopListening() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_MAIN && intent.hasCategory(Intent.CATEGORY_HOME)) {
            homePresses.tryEmit(!stoppedSinceResume)
        }
    }

    fun applySystemBars(light: Boolean) {
        val style = if (light) SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT) else SystemBarStyle.dark(Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    fun requestDefaultHome(launcher: (Intent) -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            launcher(getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME))
        } else {
            startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
        }
    }

    // --- Widgets: allocate → bind (may ask the user) → configure (if the widget has a config screen) → tile ---

    fun startAddWidget(info: AppWidgetProviderInfo) {
        val id = viewModel.widgetHost.allocateAppWidgetId()
        pendingWidget = id to info
        if (viewModel.widgetManager.bindAppWidgetIdIfAllowed(id, info.provider)) {
            configureOrAddWidget(id, info)
        } else {
            bindWidget.launch(
                Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, info.provider)
            )
        }
    }

    private fun configureOrAddWidget(id: Int, info: AppWidgetProviderInfo) {
        if (info.configure == null) {
            finishWidget(id, info)
            return
        }
        runCatching {
            viewModel.widgetHost.startAppWidgetConfigureActivityForResult(this, id, 0, REQUEST_CONFIGURE_WIDGET, null)
        }.onFailure { finishWidget(id, info) }
    }

    private fun finishWidget(id: Int, info: AppWidgetProviderInfo) {
        pendingWidget = null
        viewModel.addWidgetTile(id, info)
    }

    private fun abandonWidget(id: Int) {
        pendingWidget = null
        viewModel.deleteWidget(id)
    }

    @Deprecated("Widget configuration still reports through onActivityResult")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_CONFIGURE_WIDGET) return
        val (id, info) = pendingWidget ?: return
        if (resultCode == RESULT_OK) finishWidget(id, info) else abandonWidget(id)
    }
}

@Composable
private fun LauncherRoot(
    activity: MainActivity,
    viewModel: LauncherViewModel,
    homePresses: SharedFlow<Boolean>,
    lifecycleEvents: SharedFlow<Lifecycle.Event>,
    resumed: StateFlow<Boolean>,
    resumeCount: StateFlow<Int>,
    enterAnimations: StateFlow<Int>,
) {
    val settings by viewModel.settings.collectAsState()
    val light = resolveLight(settings.theme)
    LaunchedEffect(light) { activity.applySystemBars(light) }
    val colors = metroColors(ComposeColor(settings.accent), light)

    MetroTheme(colors) {
        val items by viewModel.startItems.collectAsState()
        val canUndoTidy by viewModel.canUndoTidy.collectAsState()
        val apps by viewModel.apps.collectAsState()
        val pinned by viewModel.pinnedKeys.collectAsState()
        val dock by viewModel.dock.collectAsState()
        val docked = remember(dock) { dock.filterNotNullTo(HashSet()) }
        val dockApps by viewModel.dockApps.collectAsState()
        val background by viewModel.background.collectAsState()
        val iconPacks by viewModel.iconPacks.collectAsState()
        val resumes by resumeCount.collectAsState()
        // Relu à chaque retour au premier plan : les couleurs aléatoires changent sans qu'on les voie basculer.
        val shown = remember(settings, resumes) { settings.withDailyColors(LocalDateTime.now()) }

        val pager = rememberPagerState { 2 }
        // Ici et non dans StartScreen : Home et le pager doivent savoir si un dossier est ouvert.
        val startController = remember { StartController() }
        val startScroll = rememberScrollState()
        val appListState = rememberLazyListState()
        val scope = rememberCoroutineScope()
        val focusManager = LocalFocusManager.current
        var query by remember { mutableStateOf("") }
        var settingsOpen by remember { mutableStateOf(false) }
        var widgetChoices by remember { mutableStateOf<List<AppWidgetProviderInfo>?>(null) }

        val pickBackground = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            uri?.let(viewModel::setBackground)
        }
        // Sauvegardée : l'activité peut être recréée pendant que le sélecteur d'images est ouvert.
        var iconTarget by rememberSaveable(stateSaver = AppKeySaver) { mutableStateOf<AppKey?>(null) }
        val pickIcon = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            val key = iconTarget
            if (uri != null && key != null) viewModel.setAppIcon(key, uri)
        }
        val exportFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
            uri?.let(viewModel::exportLayout)
        }
        val importFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(viewModel::importLayout)
        }
        val importNova = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let(viewModel::importNova)
        }
        val importNovaDock = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { viewModel.importNova(it, dockOnly = true) }
        }
        val roleRequest = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { }

        val view = LocalView.current
        val turnstile = remember { Turnstile() }
        // Relu à chaque usage : le réglage peut changer pendant que le launcher tourne.
        fun animationsOff() = Settings.Global.getFloat(activity.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        // Les tuiles se cachent quand le launcher quitte l'écran et reviennent à la fin de la transition
        // de retour : au resume, la fenêtre de l'appli couvre encore l'écran le temps qu'elle se referme.
        LaunchedEffect(Unit) {
            var enterAtStop = enterAnimations.value
            lifecycleEvents.collect { event ->
                when (event) {
                    Lifecycle.Event.ON_STOP -> {
                        enterAtStop = enterAnimations.value
                        if (animationsOff()) turnstile.reset() else turnstile.prepareFlyIn()
                    }
                    Lifecycle.Event.ON_RESUME -> if (!turnstile.isIdle) scope.launch {
                        // Filet : sans fin de transition annoncée (pas de transition, ou lancement raté), on part quand même.
                        withTimeoutOrNull(1_000) { enterAnimations.first { it > enterAtStop } }
                        turnstile.flyIn()
                    }
                    else -> Unit
                }
            }
        }

        /** La fenêtre de l'appli grandit depuis la tuile ou la ligne touchée. */
        fun openOptions(bounds: Rect?): Bundle? = bounds?.let {
            val origin = IntArray(2).also(view::getLocationInWindow)
            ActivityOptions.makeScaleUpAnimation(view, it.left - origin[0], it.top - origin[1], it.width(), it.height()).toBundle()
        }

        fun launchAnimated(origin: Any, launch: () -> Unit) {
            // Animations coupées dans Android : lancement direct. Tourniquet en cours : on ignore l'appui.
            if (animationsOff()) {
                launch()
                return
            }
            if (!turnstile.isIdle) return
            scope.launch {
                turnstile.out(origin, launch)
                // L'appli devrait nous couvrir ; encore au premier plan veut dire que le lancement a échoué.
                delay(1_200)
                if (resumed.value && turnstile.mode == Turnstile.Mode.OUT) turnstile.flyIn()
            }
        }

        // Home while already home: close overlays, then the app list, then scroll Start to the top.
        LaunchedEffect(Unit) {
            homePresses.collect { wasInFront ->
                if (!wasInFront) {
                    // Back from an app: land on Start without sliding the pager.
                    settingsOpen = false
                    widgetChoices = null
                    if (pager.currentPage != PAGE_START) pager.scrollToPage(PAGE_START)
                    return@collect
                }
                when {
                    settingsOpen || widgetChoices != null -> {
                        settingsOpen = false
                        widgetChoices = null
                    }
                    startController.openFolderId != null || startController.editingId != null -> startController.exitEdit()
                    pager.currentPage != PAGE_START -> pager.animateScrollToPage(PAGE_START)
                    else -> startScroll.animateScrollTo(0)
                }
            }
        }
        // Leaving the app list resets it, like WP.
        LaunchedEffect(pager.settledPage) {
            if (pager.settledPage == PAGE_START) {
                focusManager.clearFocus()
                query = ""
                appListState.scrollToItem(0)
            }
        }

        // The launcher must never finish on Back; later handlers win while they're enabled.
        BackHandler { }
        BackHandler(enabled = pager.currentPage == PAGE_APPS) {
            scope.launch { pager.animateScrollToPage(PAGE_START) }
        }
        BackHandler(enabled = settingsOpen) { settingsOpen = false }

        val shortcutMenu = remember {
            ShortcutMenuActions(
                load = viewModel::shortcutsFor,
                launch = { viewModel.launchShortcut(it.ref, null, null) },
                pin = viewModel::pinShortcut,
            )
        }
        val env = remember {
            TileEnv(
                iconLoader = viewModel.iconLoader,
                widgetHost = viewModel.widgetHost,
                widgetManager = viewModel.widgetManager,
                shortcutIcon = viewModel::shortcutIcon,
                shortcutMenu = shortcutMenu,
            )
        }
        val actions = remember {
            object : StartActions {
                override fun launch(app: AppEntry, bounds: Rect?) = viewModel.launch(app, bounds, openOptions(bounds))
                override fun unpin(tileId: Long) = viewModel.unpin(tileId)
                override fun resize(tileId: Long, size: TileSize) = viewModel.resize(tileId, size)
                override fun place(tileId: Long, col: Int, row: Int) = viewModel.place(tileId, col, row)
                override fun dropOnto(draggedId: Long, targetId: Long) = viewModel.dropOnto(draggedId, targetId)
                override fun removeFromFolder(childId: Long) = viewModel.removeFromFolder(childId)
                override fun rename(tileId: Long, title: String) = viewModel.rename(tileId, title)
                override fun setColor(tileId: Long, color: Int?) = viewModel.setTileColor(tileId, color)
                override fun changeIcon(key: AppKey) {
                    iconTarget = key
                    pickIcon.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                }
                override fun resetIcon(key: AppKey) = viewModel.clearAppIcon(key)
                override fun openAppList() {
                    scope.launch { pager.animateScrollToPage(PAGE_APPS) }
                }
                override fun unpinFromDock(key: AppKey) = viewModel.unpinFromDock(key)
                override fun moveInDock(from: Int, to: Int) = viewModel.moveInDock(from, to)
                override fun openSettings() {
                    settingsOpen = true
                }
                override fun launchShortcut(ref: ShortcutRef, bounds: Rect?) = viewModel.launchShortcut(ref, bounds, openOptions(bounds))
                override fun tidy() = viewModel.tidy()
                override fun undoTidy() = viewModel.undoTidy()
                override fun forgetTidy() = viewModel.forgetTidy()
                override fun addWidget() {
                    widgetChoices = viewModel.installedWidgets()
                }
            }
        }

        Box(Modifier.fillMaxSize().background(colors.background)) {
            HorizontalPager(
                state = pager,
                beyondViewportPageCount = 1,
                // Dossier ouvert : pas de balayage vers la liste, où Retour fermerait un dossier invisible.
                userScrollEnabled = startController.openFolderId == null,
                modifier = Modifier.fillMaxSize()) { page ->
                // Keyboard-mode focus must not land on the off-screen page, or the pager scrolls to it.
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusProperties { onEnter = { if (page != pager.currentPage) cancelFocusChange() } }
                        .focusGroup(),
                ) {
                    when (page) {
                        PAGE_START -> StartScreen(
                            items = items,
                            settings = shown,
                            background = background,
                            scrollState = startScroll,
                            env = env,
                            lifecycleEvents = lifecycleEvents,
                            canUndoTidy = canUndoTidy,
                            dockApps = dockApps,
                            turnstile = turnstile,
                            launchAnimated = ::launchAnimated,
                            actions = actions,
                            controller = startController,
                        )
                        PAGE_APPS -> AppListScreen(
                            apps = apps,
                            settings = shown,
                            background = background,
                            pinned = pinned,
                            docked = docked,
                            query = query,
                            onQueryChange = { query = it },
                            listState = appListState,
                            iconLoader = viewModel.iconLoader,
                            turnstile = turnstile,
                            onLaunch = { app, bounds ->
                                launchAnimated(rowKey(app)) { viewModel.launch(app, bounds, openOptions(bounds)) }
                            },
                            onPin = viewModel::pin,
                            onPinToDock = viewModel::pinToDock,
                            onAppInfo = viewModel::openAppInfo,
                            onUninstall = viewModel::uninstall,
                            onOpenSettings = { settingsOpen = true },
                            shortcutMenu = shortcutMenu,
                        )
                    }
                }
            }

            if (settingsOpen) {
                SettingsScreen(
                    settings = settings,
                    onUpdate = viewModel::updateSettings,
                    iconPacks = iconPacks,
                    resumeCount = resumes,
                    onPickBackground = {
                        pickBackground.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    onClearBackground = viewModel::clearBackground,
                    onExport = { exportFile.launch("tile-launcher-layout.json") },
                    onImport = { importFile.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onImportNova = { importNova.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                    onImportNovaDock = { importNovaDock.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                )
            }

            if (!settings.onboarded) {
                WelcomeScreen(
                    onMakeDefault = { activity.requestDefaultHome(roleRequest::launch) },
                    onDone = { viewModel.updateSettings { it.copy(onboarded = true) } },
                )
            }

            widgetChoices?.let { choices ->
                WidgetPicker(
                    providers = choices,
                    onPick = { info ->
                        widgetChoices = null
                        activity.startAddWidget(info)
                    },
                    onDismiss = { widgetChoices = null },
                )
            }
        }
    }
}
