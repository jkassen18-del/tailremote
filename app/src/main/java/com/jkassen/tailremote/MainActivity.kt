package com.jkassen.tailremote

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Color(0xFFD7FF00),
                    onPrimary = Color(0xFF11140A),
                    secondary = Color(0xFFA8C900),
                    background = Color(0xFF080A0B),
                    onBackground = Color(0xFFF5F6F4),
                    surface = Color(0xFF141719),
                    onSurface = Color(0xFFF5F6F4),
                    surfaceVariant = Color(0xFF252B2E),
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { App() }
            }
        }
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    Remote("Remote", Icons.Filled.Gamepad),
    Apps("Apps", Icons.Filled.Apps),
    Install("Install", Icons.Filled.Download),
    Shell("Shell", Icons.Filled.Terminal),
    Screen("Screen", Icons.Filled.CameraAlt),
    Pc("PC", Icons.Filled.Computer),
    Cast("Cast", Icons.Filled.Cast),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun App() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val state = remember { AppState(ctx.applicationContext, scope) }
    var tab by remember { mutableStateOf(Tab.Remote) }
    var menuOpen by remember { mutableStateOf(false) }
    var editIndex by remember { mutableIntStateOf(-2) } // -2 closed, -1 new, >=0 edit

    LaunchedEffect(Unit) {
        if (state.devices.isEmpty()) editIndex = -1 else state.connect()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(state.snackbar) },
        topBar = {
            TopAppBar(
                title = {
                    Box {
                        Column(Modifier.padding(end = 8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(10.dp).background(
                                        if (state.connected) Color(0xFF4CAF50) else Color(0xFF9E9E9E), CircleShape
                                    )
                                )
                                Spacer(Modifier.width(8.dp))
                                TextButton(onClick = { menuOpen = true }) {
                                    Text(state.device?.name ?: "Add a stick", style = MaterialTheme.typography.titleMedium)
                                    Icon(Icons.Filled.ArrowDropDown, null)
                                }
                            }
                            Text(
                                state.status,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            state.devices.forEachIndexed { i, d ->
                                DropdownMenuItem(
                                    text = { Text("${d.name}  (${d.host})") },
                                    onClick = { menuOpen = false; state.select(i) },
                                    trailingIcon = {
                                        IconButton(onClick = { menuOpen = false; editIndex = i }) {
                                            Icon(Icons.Filled.Edit, "Edit")
                                        }
                                    }
                                )
                            }
                            if (state.devices.isNotEmpty()) HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text("Add device") },
                                leadingIcon = { Icon(Icons.Filled.Add, null) },
                                onClick = { menuOpen = false; editIndex = -1 }
                            )
                        }
                    }
                },
                actions = {
                    IconButton(onClick = { tab = Tab.Cast }) { Icon(Icons.Filled.Cast, "Cast media") }
                    IconButton(onClick = { state.connect() }) { Icon(Icons.Filled.Refresh, "Reconnect") }
                    IconButton(onClick = { state.key(Keys.WAKEUP); state.toast("Wake sent") }) {
                        Icon(Icons.Filled.PowerSettingsNew, "Turn on", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                Tab.entries.filter { it != Tab.Cast }.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                Tab.Remote -> RemoteScreen(state)
                Tab.Apps -> AppsScreen(state)
                Tab.Install -> InstallScreen(state)
                Tab.Shell -> ShellScreen(state)
                Tab.Screen -> ScreenScreen(state)
                Tab.Pc -> PcScreen()
                Tab.Cast -> CastScreen(onBack = { tab = Tab.Remote })
            }
        }
    }

    if (editIndex != -2) {
        DeviceDialog(
            existing = state.devices.getOrNull(editIndex),
            onDismiss = { editIndex = -2 },
            onSave = { state.saveDevice(if (editIndex >= 0) editIndex else null, it); editIndex = -2 },
            onDelete = if (editIndex >= 0) ({ state.deleteDevice(editIndex); editIndex = -2 }) else null,
        )
    }
}

@Composable
private fun DeviceDialog(
    existing: Device?,
    onDismiss: () -> Unit,
    onSave: (Device) -> Unit,
    onDelete: (() -> Unit)?,
) {
    var name by remember { mutableStateOf(existing?.name ?: "Fire Stick") }
    var host by remember { mutableStateOf(existing?.host ?: "") }
    var port by remember { mutableStateOf((existing?.port ?: 5555).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add device" else "Edit device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true)
                OutlinedTextField(
                    host, { host = it.trim() },
                    label = { Text("Tailscale IP or name") },
                    placeholder = { Text("100.x.y.z") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    port, { port = it.filter(Char::isDigit) },
                    label = { Text("ADB port") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(
                    "On the stick: Settings → Developer options → ADB/USB debugging ON. " +
                        "The first time you connect, accept \"Allow debugging?\" on the TV and tick Always allow.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = host.isNotBlank() && name.isNotBlank(),
                onClick = { onSave(Device(name.trim(), host, port.toIntOrNull() ?: 5555)) }
            ) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    IconButton(onClick = onDelete) { Icon(Icons.Filled.Delete, "Delete") }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp)
    )
}
