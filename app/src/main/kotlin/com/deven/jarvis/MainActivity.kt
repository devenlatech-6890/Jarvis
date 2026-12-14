package com.deven.jarvis

import android.Manifest
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.lifecycleScope
import com.deven.jarvis.ui.components.HudBackground
import com.deven.jarvis.ui.screens.AppDetailScreen
import com.deven.jarvis.ui.screens.AppsScreen
import com.deven.jarvis.ui.screens.CleanScreen
import com.deven.jarvis.ui.screens.HomeScreen
import com.deven.jarvis.ui.screens.NetworkScreen
import com.deven.jarvis.ui.screens.SettingsScreen
import com.deven.jarvis.ui.screens.StorageScreen
import com.deven.jarvis.ui.ShizukuActions
import com.deven.jarvis.ui.openNotificationSettings
import com.deven.jarvis.ui.theme.JarvisTheme
import com.deven.jarvis.ui.theme.Neon
import com.deven.jarvis.work.Notifier
import com.deven.jarvis.work.Scheduler
import kotlinx.coroutines.launch

private data class TabDef(val label: String, val icon: ImageVector)

private val TABS = listOf(
    TabDef("Accueil", Icons.Filled.Shield),
    TabDef("Applis", Icons.Filled.Apps),
    TabDef("Réseau", Icons.Filled.NetworkCheck),
    TabDef("Stockage", Icons.Filled.Storage),
    TabDef("Nettoyage", Icons.Filled.DeleteSweep)
)

class MainActivity : ComponentActivity() {
    private val vm: JarvisViewModel by viewModels()

    /** Appli à ouvrir, demandée par une notification. */
    private var pendingPkg by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        Notifier.ensureChannels(this)
        Scheduler.apply(this, vm.prefs)
        pendingPkg = intent?.getStringExtra(Notifier.EXTRA_OPEN_PKG)
        // L'utilisateur revient souvent des réglages Android après avoir accordé un accès.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) { vm.onResume() }
        }
        setContent {
            JarvisTheme { JarvisApp(vm, pendingPkg) { pendingPkg = null } }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingPkg = intent.getStringExtra(Notifier.EXTRA_OPEN_PKG)
    }
}

@Composable
private fun JarvisApp(vm: JarvisViewModel, pendingPkg: String?, onPendingConsumed: () -> Unit) {
    val ctx = LocalContext.current
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var openPkg by rememberSaveable { mutableStateOf<String?>(null) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    // Permission de notifications : demandée une première fois, ensuite on renvoie vers les réglages Android.
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.onResume() }
    val askNotif: () -> Unit = {
        if (!vm.prefs.notifAsked) {
            vm.prefs.notifAsked = true
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            ctx.openNotificationSettings()
        }
    }
    LaunchedEffect(Unit) { if (!vm.prefs.notifAsked) askNotif() }

    // Une notification demande d'ouvrir la fiche d'une appli (seulement si elle existe vraiment).
    LaunchedEffect(pendingPkg, state.reports) {
        if (pendingPkg != null && state.reports.any { it.app.pkg == pendingPkg }) {
            openPkg = pendingPkg
            showSettings = false
            onPendingConsumed()
        }
    }

    BackHandler(enabled = openPkg != null || showSettings) {
        if (showSettings) showSettings = false else openPkg = null
    }

    val shizukuActions = ShizukuActions(
        isProtected = { vm.isProtected(it) },
        disable = { vm.disableApp(it) },
        uninstall = { vm.uninstallForUser(it) },
        restore = { vm.restoreApp(it) },
        clearCaches = { vm.clearAllCaches() },
        requestPermission = { vm.requestShizuku() }
    )

    HudBackground {
        Scaffold(
            containerColor = ComposeColor.Transparent,
            bottomBar = {
                NavigationBar(containerColor = Neon.Bg.copy(alpha = 0.92f)) {
                    TABS.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i && openPkg == null && !showSettings,
                            onClick = { tab = i; openPkg = null; showSettings = false },
                            icon = { Icon(t.icon, contentDescription = t.label) },
                            label = { Text(t.label, fontSize = 10.sp, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = Neon.Cyan,
                                selectedTextColor = Neon.Cyan,
                                indicatorColor = Neon.Cyan.copy(alpha = 0.15f),
                                unselectedIconColor = Neon.Dim,
                                unselectedTextColor = Neon.Dim
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding)) {
                state.actionMessage?.let { msg ->
                    androidx.compose.material3.AlertDialog(
                        onDismissRequest = { vm.dismissMessage() },
                        containerColor = Neon.Panel,
                        title = { Text("JARVIS", color = Neon.Cyan, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold) },
                        text = { Text(msg, color = Neon.Text) },
                        confirmButton = {
                            androidx.compose.material3.TextButton(onClick = { vm.dismissMessage() }) {
                                Text("OK", color = Neon.Cyan, fontFamily = FontFamily.Monospace)
                            }
                        }
                    )
                }
                val detail = openPkg?.let { p -> state.reports.firstOrNull { it.app.pkg == p } }
                when {
                    showSettings -> SettingsScreen(
                        state = state,
                        prefs = vm.prefs,
                        onBack = { showSettings = false },
                        onSaveKey = { vm.setVtKey(it) },
                        onScanSystem = { vm.setScanSystem(it) },
                        onRescanTrackers = { vm.rescanTrackers(true) },
                        onAutoScan = { vm.setAutoScan(it) },
                        onWeekly = { vm.setWeeklyReport(it) },
                        onUnused = { vm.setUnusedReminder(it) },
                        onRequestNotif = askNotif,
                        onTestNotif = { vm.testNotification() },
                        onTestScan = { vm.testScanNow() },
                        onTestWeekly = { vm.testWeeklyNow() },
                        onUntrust = { vm.toggleTrust(it) }
                    )
                    detail != null -> AppDetailScreen(
                        detail, state,
                        onBack = { openPkg = null },
                        onToggleTrust = { vm.toggleTrust(detail.app.pkg) },
                        actions = shizukuActions
                    )
                    else -> Box(Modifier.fillMaxSize()) {
                        MainContent(tab, state, vm, shizukuActions, onOpen = { openPkg = it }, onSettings = { showSettings = true })
                    }
                }
            }
        }
    }
}

@Composable
private fun MainContent(
    tab: Int,
    state: UiState,
    vm: JarvisViewModel,
    shizukuActions: ShizukuActions,
    onOpen: (String) -> Unit,
    onSettings: () -> Unit
) {
    androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "JARVIS",
                modifier = Modifier.weight(1f),
                color = Neon.Cyan,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                letterSpacing = 4.sp
            )
            IconButton(onClick = onSettings) {
                Icon(Icons.Filled.Settings, contentDescription = "Réglages", tint = Neon.Cyan)
            }
        }
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> HomeScreen(state, onOpen) { vm.refresh() }
                1 -> AppsScreen(state, onOpen)
                2 -> NetworkScreen(
                    state, onOpen,
                    onStartLive = { vm.startLive() },
                    onStopLive = { vm.stopLive() },
                    onReload = { vm.reloadNetwork() }
                )
                3 -> StorageScreen(state, onOpen, shizukuActions)
                else -> CleanScreen(state, onOpen, shizukuActions)
            }
        }
    }
}
