package com.eagleeye.sound.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.eagleeye.sound.ble.BleManager
import com.eagleeye.sound.data.Store
import kotlinx.coroutines.delay

enum class Tab(val label: String) {
    DRIVE("Drive"), MUSIC("Music"), SOUND("Sound"), LIGHTS("Lights"), SCENES("Scenes"), SETTINGS("Settings")
}

private fun Tab.icon() = when (this) {
    Tab.DRIVE -> Icons.Filled.Speed
    Tab.MUSIC -> Icons.Filled.MusicNote
    Tab.SOUND -> Icons.Filled.Equalizer
    Tab.LIGHTS -> Icons.Filled.Lightbulb
    Tab.SCENES -> Icons.Filled.Star
    Tab.SETTINGS -> Icons.Filled.Settings
}

@Composable
fun AppRoot(
    ble: BleManager,
    store: Store,
    permissions: Array<String>,
    onKeepScreenOn: (Boolean) -> Unit,
) {
    var dark by remember { mutableStateOf(store.darkTheme) }
    var hidden by remember { mutableStateOf(store.hiddenCards) }
    var style by remember { mutableStateOf(store.carStyle) }
    var showPhoto by remember { mutableStateOf(store.showPhoto) }
    var autoSpin by remember { mutableStateOf(store.autoSpin) }
    var showGarage by rememberSaveable { mutableStateOf(false) }
    var tab by rememberSaveable { mutableStateOf(Tab.DRIVE) }
    var showConnect by rememberSaveable { mutableStateOf(false) }
    val state by ble.state.collectAsStateWithLifecycle()

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        if (ble.hasPermissions()) ble.startScan()
    }
    val scan = { if (ble.hasPermissions()) ble.startScan() else launcher.launch(permissions) }

    LaunchedEffect(Unit) {
        val address = store.lastAddress
        if (store.autoReconnect && address != null && ble.hasPermissions() && state.speakers.isEmpty()) {
            ble.connect(address)
        }
    }
    // Ask for battery level once a minute while connected.
    LaunchedEffect(state.connected.size) {
        while (state.connected.isNotEmpty()) {
            delay(60_000)
            ble.refresh()
        }
    }

    EagleTheme(dark) {
        val wide = LocalConfiguration.current.screenWidthDp > LocalConfiguration.current.screenHeightDp
        val select = { next: Tab ->
            tab = next
            showConnect = false
            showGarage = false
        }
        BackHandler(enabled = showGarage || showConnect || tab != Tab.DRIVE) {
            when {
                showGarage -> showGarage = false
                showConnect -> showConnect = false
                else -> tab = Tab.DRIVE
            }
        }
        val drive = rememberDrive()
        val onHome = tab == Tab.DRIVE && !showGarage && !showConnect
        Box {
            Scaffold(
                bottomBar = {
                    if (!wide) NavigationBar {
                        Tab.entries.forEach {
                            NavigationBarItem(
                                selected = tab == it && !showConnect,
                                onClick = { select(it) },
                                icon = { Icon(it.icon(), contentDescription = null) },
                                label = { Text(it.label) },
                            )
                        }
                    }
                },
            ) { padding ->
                Row(Modifier.fillMaxSize().padding(padding)) {
                    if (wide && !onHome) NavigationRail {
                        Tab.entries.forEach {
                            NavigationRailItem(
                                selected = tab == it && !showConnect,
                                onClick = { select(it) },
                                icon = { Icon(it.icon(), contentDescription = it.label) },
                            )
                        }
                    }
                    Column(Modifier.fillMaxSize()) {
                        val count = state.connected.size
                        if (!onHome) TextButton(
                            onClick = { showConnect = true; showGarage = false },
                            modifier = Modifier.align(Alignment.End).padding(horizontal = 8.dp),
                        ) {
                            Icon(Icons.Filled.Bluetooth, contentDescription = null)
                            Text(if (count == 0) "Connect speaker" else "$count connected")
                        }
                        state.message?.let {
                            Text(it, Modifier.fillMaxWidth().padding(horizontal = 16.dp), color = EagleRed)
                        }
                        if (showGarage) {
                            GarageScreen(
                                state = state,
                                ble = ble,
                                style = style,
                                onStyle = { style = it; store.carStyle = it },
                                autoSpin = autoSpin,
                                onAutoSpin = { autoSpin = it; store.autoSpin = it },
                                onClose = { showGarage = false },
                            )
                        } else if (showConnect) {
                            ConnectScreen(state, ble, scan)
                        } else when (tab) {
                            Tab.DRIVE -> HomeScreen(
                                state, store, drive, wide, style,
                                showPhoto = showPhoto,
                                onShowPhoto = { showPhoto = it; store.showPhoto = it },
                                onTab = { select(it) },
                                onGarage = { showGarage = true },
                            ) { showConnect = true }
                            Tab.MUSIC -> MusicScreen(wide)
                            Tab.SOUND -> SoundScreen(state, ble, store)
                            Tab.LIGHTS -> LightsScreen(state, ble)
                            Tab.SCENES -> ScenesScreen(state, ble, store)
                            Tab.SETTINGS -> SettingsScreen(
                                store = store,
                                wide = wide,
                                dark = dark,
                                onDark = { dark = it; store.darkTheme = it },
                                hidden = hidden,
                                onHidden = { hidden = it; store.hiddenCards = it },
                                onKeepScreenOn = onKeepScreenOn,
                            )
                        }
                    }
                }
            }
            DriveAlerts(drive, store, Modifier.align(Alignment.TopCenter).statusBarsPadding())
        }
    }
}
