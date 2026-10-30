package com.jkassen.tailremote

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dadb.InstallResult
import dadb.SyncResult
import dadb.UninstallResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object Keys {
    const val HOME = 3; const val BACK = 4
    const val UP = 19; const val DOWN = 20; const val LEFT = 21; const val RIGHT = 22; const val CENTER = 23
    const val VOL_UP = 24; const val VOL_DOWN = 25; const val POWER = 26
    const val ENTER = 66; const val DEL = 67; const val MENU = 82
    const val PLAY_PAUSE = 85; const val REWIND = 89; const val FFWD = 90
    const val MUTE = 164; const val SETTINGS = 176; const val SEARCH = 84
    const val SLEEP = 223; const val WAKEUP = 224
}

// ------------------------------------------------------------------ Remote

@Composable
fun RemoteScreen(state: AppState) {
    var text by remember { mutableStateOf("") }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = { state.key(Keys.WAKEUP) }) { Text("Turn on") }
            OutlinedButton(onClick = { state.key(Keys.SLEEP) }) { Text("Sleep") }
            OutlinedButton(onClick = { state.key(Keys.POWER) }) { Text("Power ⏻") }
        }
        Spacer(Modifier.height(20.dp))

        // D-pad
        RemoteKey(Icons.Filled.KeyboardArrowUp, "Up", big = true) { state.key(Keys.UP) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RemoteKey(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Left", big = true) { state.key(Keys.LEFT) }
            FilledIconButton(
                onClick = { state.key(Keys.CENTER) },
                modifier = Modifier.padding(12.dp).size(88.dp),
                shape = CircleShape,
            ) { Text("OK", style = MaterialTheme.typography.titleLarge) }
            RemoteKey(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Right", big = true) { state.key(Keys.RIGHT) }
        }
        RemoteKey(Icons.Filled.KeyboardArrowDown, "Down", big = true) { state.key(Keys.DOWN) }

        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RemoteKey(Icons.AutoMirrored.Filled.ArrowBack, "Back") { state.key(Keys.BACK) }
            RemoteKey(Icons.Filled.Home, "Home") { state.key(Keys.HOME) }
            RemoteKey(Icons.Filled.Menu, "Menu") { state.key(Keys.MENU) }
            RemoteKey(Icons.Filled.Settings, "Settings") { state.key(Keys.SETTINGS) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RemoteKey(Icons.Filled.FastRewind, "Rewind") { state.key(Keys.REWIND) }
            RemoteKey(Icons.Filled.PlayArrow, "Play/Pause") { state.key(Keys.PLAY_PAUSE) }
            RemoteKey(Icons.Filled.FastForward, "Fast forward") { state.key(Keys.FFWD) }
            RemoteKey(Icons.Filled.Search, "Search") { state.key(Keys.SEARCH) }
        }
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            RemoteKey(Icons.AutoMirrored.Filled.VolumeDown, "Volume down") { state.key(Keys.VOL_DOWN) }
            RemoteKey(Icons.AutoMirrored.Filled.VolumeOff, "Mute") { state.key(Keys.MUTE) }
            RemoteKey(Icons.AutoMirrored.Filled.VolumeUp, "Volume up") { state.key(Keys.VOL_UP) }
        }

        SectionTitle("Type on the TV")
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                text, { text = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Search text, passwords…") },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = {
                    if (text.isNotEmpty()) { state.queueShell("input text " + shQuote(text.replace(" ", "%s"))); text = "" }
                }),
            )
            FilledTonalIconButton(onClick = {
                if (text.isNotEmpty()) { state.queueShell("input text " + shQuote(text.replace(" ", "%s"))); text = "" }
            }) { Icon(Icons.AutoMirrored.Filled.Send, "Send text") }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 4.dp)) {
            OutlinedButton(onClick = { state.key(Keys.DEL) }) { Text("⌫ Delete") }
            OutlinedButton(onClick = { state.key(Keys.ENTER) }) { Text("↵ Enter") }
        }
    }
}

@Composable
private fun RemoteKey(icon: ImageVector, label: String, big: Boolean = false, onClick: () -> Unit) {
    val s = if (big) 64.dp else 52.dp
    FilledTonalIconButton(
        onClick = onClick,
        modifier = Modifier.size(s),
        colors = IconButtonDefaults.filledTonalIconButtonColors(),
    ) { Icon(icon, label, modifier = Modifier.size(if (big) 36.dp else 26.dp)) }
}

// ------------------------------------------------------------------ Apps

@Composable
fun AppsScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var apps by remember { mutableStateOf<List<String>>(emptyList()) }
    var showSystem by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var confirm by remember { mutableStateOf<Pair<String, String>?>(null) } // action, package

    fun load() {
        scope.launch {
            loading = true
            val out = state.withDevice { Adb.shell(state.ctx, it, if (showSystem) "pm list packages" else "pm list packages -3").output }
            if (out != null) apps = out.lines().map { it.removePrefix("package:").trim() }.filter { it.isNotEmpty() }.sorted()
            loading = false
        }
    }

    LaunchedEffect(showSystem, state.selected) { load() }

    Column(Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                filter, { filter = it }, modifier = Modifier.weight(1f).padding(vertical = 8.dp),
                singleLine = true, placeholder = { Text("Filter apps") }
            )
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Switch(showSystem, { showSystem = it })
                Text("System", style = MaterialTheme.typography.labelSmall)
            }
            TextButton(onClick = { load() }) { Text("Refresh") }
        }
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        val shown = apps.filter { filter.isBlank() || it.contains(filter, ignoreCase = true) }
        Text("${shown.size} apps", style = MaterialTheme.typography.labelSmall)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
            items(shown, key = { it }) { pkg ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(10.dp)) {
                        Text(pkg, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilledTonalButton(onClick = {
                                scope.launch {
                                    state.withDevice { d ->
                                        var r = Adb.shell(state.ctx, d, "monkey -p $pkg -c android.intent.category.LEANBACK_LAUNCHER 1")
                                        if (r.allOutput.contains("No activities found")) {
                                            r = Adb.shell(state.ctx, d, "monkey -p $pkg -c android.intent.category.LAUNCHER 1")
                                        }
                                        state.toast(if (r.allOutput.contains("No activities found")) "$pkg has no launcher screen" else "Opened $pkg")
                                    }
                                }
                            }) { Text("Open") }
                            OutlinedButton(onClick = {
                                scope.launch { state.withDevice { Adb.shell(state.ctx, it, "am force-stop $pkg"); state.toast("Stopped $pkg") } }
                            }) { Text("Stop") }
                            TextButton(onClick = { confirm = "clear" to pkg }) { Text("Clear") }
                            TextButton(onClick = { confirm = "uninstall" to pkg }) { Text("Remove") }
                        }
                    }
                }
            }
        }
    }

    confirm?.let { (action, pkg) ->
        AlertDialog(
            onDismissRequest = { confirm = null },
            title = { Text(if (action == "uninstall") "Uninstall app?" else "Clear app data?") },
            text = { Text(pkg) },
            confirmButton = {
                TextButton(onClick = {
                    confirm = null
                    scope.launch {
                        state.withDevice { d ->
                            if (action == "uninstall") {
                                when (val r = Adb.run(state.ctx, d) { it.uninstall(pkg) }) {
                                    is UninstallResult.Success -> { state.toast("Uninstalled $pkg"); apps = apps - pkg }
                                    is UninstallResult.Failure -> state.toast("Uninstall failed: ${r.reason}")
                                }
                            } else {
                                val r = Adb.shell(state.ctx, d, "pm clear $pkg")
                                state.toast(r.allOutput.trim().ifEmpty { "Done" })
                            }
                        }
                    }
                }) { Text("Yes") }
            },
            dismissButton = { TextButton(onClick = { confirm = null }) { Text("Cancel") } }
        )
    }
}

// ------------------------------------------------------------------ Install / files

@Composable
fun InstallScreen(state: AppState) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var log by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var url by remember { mutableStateOf("") }
    var downgrade by remember { mutableStateOf(false) }

    fun say(s: String) { log = (log + "\n" + s).trim() }

    fun installFile(file: File) {
        scope.launch {
            busy = true
            say("Installing ${file.name} (${file.length() / 1024 / 1024} MB)…")
            state.withDevice { d ->
                val opts = if (downgrade) arrayOf("-r", "-d") else arrayOf("-r")
                when (val r = Adb.run(state.ctx, d) { it.install(file, *opts) }) {
                    is InstallResult.Success -> { say("✅ Installed"); state.toast("Installed ${file.name}") }
                    is InstallResult.Failure -> say("❌ ${r.reason.trim()}")
                }
            }
            file.delete()
            busy = false
        }
    }

    val pickApk = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val f = withContext(Dispatchers.IO) { copyToCache(ctx, uri, "apk") }
            busy = false
            installFile(f)
        }
    }

    val pickAny = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            busy = true
            val f = withContext(Dispatchers.IO) { copyToCache(ctx, uri, null) }
            val remote = "/sdcard/Download/${f.name}"
            say("Sending ${f.name} to $remote…")
            state.withDevice { d ->
                when (val r = Adb.run(state.ctx, d) { it.push(f, remote) }) {
                    is SyncResult.Success -> say("✅ Saved to $remote")
                    is SyncResult.Failure -> say("❌ ${r.reason}")
                }
            }
            f.delete()
            busy = false
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
        SectionTitle("Install an APK on the stick")
        Button(
            enabled = !busy,
            modifier = Modifier.fillMaxWidth(),
            onClick = { pickApk.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }
        ) { Text("Pick APK from this phone") }
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            url, { url = it.trim() }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, label = { Text("…or APK download link") },
            placeholder = { Text("https://…/app.apk") }
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(downgrade, { downgrade = it })
            Spacer(Modifier.width(8.dp))
            Text("Allow downgrade", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))
            FilledTonalButton(enabled = !busy && url.startsWith("http"), onClick = {
                scope.launch {
                    busy = true
                    say("Downloading $url …")
                    val f = runCatching { withContext(Dispatchers.IO) { download(ctx, url) } }
                        .onFailure { say("❌ Download failed: ${it.message}") }.getOrNull()
                    busy = false
                    if (f != null) installFile(f)
                }
            }) { Text("Download & install") }
        }

        SectionTitle("Send any file (movie, music…) to the stick's Download folder")
        OutlinedButton(enabled = !busy, modifier = Modifier.fillMaxWidth(), onClick = { pickAny.launch(arrayOf("*/*")) }) {
            Text("Pick file to send")
        }

        if (busy) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 16.dp))
        SectionTitle("Log")
        Text(log.ifEmpty { "—" }, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
    }
}

private fun displayName(ctx: android.content.Context, uri: Uri): String? =
    ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
        if (it.moveToFirst()) it.getString(0) else null
    }

private fun copyToCache(ctx: android.content.Context, uri: Uri, forceExt: String?): File {
    var name = (displayName(ctx, uri) ?: "file").replace(Regex("[^A-Za-z0-9._-]"), "_")
    if (forceExt != null && !name.endsWith(".$forceExt", ignoreCase = true)) name += ".$forceExt"
    val out = File(ctx.cacheDir, name)
    ctx.contentResolver.openInputStream(uri)!!.use { input -> out.outputStream().use { input.copyTo(it) } }
    return out
}

private fun download(ctx: android.content.Context, url: String): File {
    var current = URL(url)
    var conn: HttpURLConnection
    var hops = 0
    while (true) {
        conn = current.openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = false
        conn.connectTimeout = 15000
        conn.readTimeout = 60000
        val code = conn.responseCode
        if (code in 300..399 && hops++ < 8) {
            current = URL(current, conn.getHeaderField("Location"))
            conn.disconnect()
            continue
        }
        if (code !in 200..299) throw IllegalStateException("HTTP $code")
        break
    }
    var name = current.path.substringAfterLast('/').ifBlank { "download.apk" }.replace(Regex("[^A-Za-z0-9._-]"), "_")
    if (!name.endsWith(".apk", ignoreCase = true)) name += ".apk"
    val out = File(ctx.cacheDir, name)
    conn.inputStream.use { input -> out.outputStream().use { input.copyTo(it) } }
    conn.disconnect()
    return out
}

// ------------------------------------------------------------------ Shell

@Composable
fun ShellScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var cmd by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(listOf<String>()) }
    var confirmReboot by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    fun run(c: String) {
        if (c.isBlank()) return
        history = history + "$ $c"
        scope.launch {
            val r = state.withDevice { Adb.shell(state.ctx, it, c) }
            history = history + (r?.let { res -> res.allOutput.trimEnd().ifEmpty { "(exit ${res.exitCode})" } } ?: "(failed)")
            listState.animateScrollToItem((history.size - 1).coerceAtLeast(0))
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            AssistChip(onClick = { run("getprop ro.product.model; getprop ro.build.version.release; uptime") }, label = { Text("Info") })
            AssistChip(onClick = { run("df -h /data /sdcard 2>/dev/null") }, label = { Text("Storage") })
            AssistChip(onClick = { run("dumpsys activity activities | grep -m1 -E 'mResumedActivity|topResumedActivity'") }, label = { Text("On screen") })
            AssistChip(onClick = { confirmReboot = true }, label = { Text("Reboot") })
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
                items(history) { line ->
                    Text(
                        line, fontFamily = FontFamily.Monospace, fontSize = 12.sp,
                        color = if (line.startsWith("$ ")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(vertical = 2.dp)
                    )
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                cmd, { cmd = it }, modifier = Modifier.weight(1f), singleLine = true,
                placeholder = { Text("shell command") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(onSend = { run(cmd); cmd = "" }),
            )
            FilledTonalIconButton(onClick = { run(cmd); cmd = "" }) { Icon(Icons.AutoMirrored.Filled.Send, "Run") }
        }
    }

    if (confirmReboot) {
        AlertDialog(
            onDismissRequest = { confirmReboot = false },
            title = { Text("Reboot the stick?") },
            confirmButton = { TextButton(onClick = { confirmReboot = false; state.queueShell("reboot") }) { Text("Reboot") } },
            dismissButton = { TextButton(onClick = { confirmReboot = false }) { Text("Cancel") } },
        )
    }
}

// ------------------------------------------------------------------ Screen

@Composable
fun ScreenScreen(state: AppState) {
    val scope = rememberCoroutineScope()
    var bmp by remember { mutableStateOf<Bitmap?>(null) }
    var live by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var viewSize by remember { mutableStateOf(IntSize.Zero) }

    suspend fun capture() {
        busy = true
        val img = state.withDevice { d ->
            val local = File(state.ctx.cacheDir, "screen.png")
            Adb.run(state.ctx, d) {
                it.shell("screencap -p /sdcard/.tailremote_screen.png")
                val r = it.pull(local, "/sdcard/.tailremote_screen.png")
                if (r is SyncResult.Failure) throw IllegalStateException(r.reason)
            }
            withContext(Dispatchers.IO) { BitmapFactory.decodeFile(local.absolutePath) }
        }
        if (img != null) bmp = img
        busy = false
    }

    LaunchedEffect(live) {
        while (live && isActive) {
            capture()
            delay(1500)
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(enabled = !busy && !live, onClick = { scope.launch { capture() } }) { Text("Capture screen") }
            FilterChip(selected = live, onClick = { live = !live }, label = { Text("Live") })
        }
        if (busy && bmp == null) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 12.dp))
        Spacer(Modifier.height(12.dp))
        bmp?.let { b ->
            Image(
                b.asImageBitmap(), "TV screen",
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(b.width.toFloat() / b.height)
                    .onSizeChanged { viewSize = it }
                    .pointerInput(b) {
                        detectTapGestures { o ->
                            if (viewSize.width > 0) {
                                val x = (o.x / viewSize.width * b.width).toInt()
                                val y = (o.y / viewSize.height * b.height).toInt()
                                state.queueShell("input tap $x $y")
                                scope.launch { delay(600); if (!live) capture() }
                            }
                        }
                    }
            )
            Text("Tap the picture to tap on the TV", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 6.dp))
        } ?: Text("Grab a screenshot of what's on the TV right now.", style = MaterialTheme.typography.bodyMedium)
    }
}
