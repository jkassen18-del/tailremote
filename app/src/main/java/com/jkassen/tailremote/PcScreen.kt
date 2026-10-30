package com.jkassen.tailremote

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Saved address + token of the TailRemote PC hub (the pc-hub folder in this repo). */
object PcPrefs {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("tailremote", Context.MODE_PRIVATE)
    fun url(ctx: Context): String = prefs(ctx).getString("hub_url", "") ?: ""
    fun token(ctx: Context): String = prefs(ctx).getString("hub_token", "") ?: ""
    fun save(ctx: Context, url: String, token: String) {
        prefs(ctx).edit().putString("hub_url", url.trim()).putString("hub_token", token.trim()).apply()
    }
}

fun hubStartUrl(url: String, token: String): String {
    var u = url.trim().trimEnd('/')
    if (!u.startsWith("http://") && !u.startsWith("https://")) u = "https://$u"
    return "$u/?token=" + Uri.encode(token.trim())
}

/** PC tab: trackpad, keyboard, live screen, power, commands and files, served by the PC hub. */
@Composable
fun PcScreen() {
    val ctx = LocalContext.current
    var url by remember { mutableStateOf(PcPrefs.url(ctx)) }
    var token by remember { mutableStateOf(PcPrefs.token(ctx)) }
    var editing by remember { mutableStateOf(url.isBlank() || token.isBlank()) }

    if (editing) {
        HubSetup(url, token) { u, t ->
            PcPrefs.save(ctx, u, t)
            url = u.trim(); token = t.trim(); editing = false
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        var webView by remember { mutableStateOf<WebView?>(null) }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                url, Modifier.weight(1f),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            IconButton(onClick = { webView?.loadUrl(hubStartUrl(url, token)) }) {
                Icon(Icons.Filled.Refresh, "Reload")
            }
            IconButton(onClick = { editing = true }) { Icon(Icons.Filled.Settings, "PC hub settings") }
        }
        HubWebView(hubStartUrl(url, token), Modifier.weight(1f).fillMaxWidth()) { webView = it }
    }
}

@Composable
private fun HubSetup(url0: String, token0: String, onSave: (String, String) -> Unit) {
    var url by remember { mutableStateOf(url0) }
    var token by remember { mutableStateOf(token0) }
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionTitle("Connect to your PC")
        Text(
            "Run pc-hub\\install.ps1 on the PC once. It prints the hub address and access token.",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedTextField(
            url, { url = it }, Modifier.fillMaxWidth(),
            label = { Text("Hub address") },
            placeholder = { Text("https://your-pc.tailXXXX.ts.net") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
        )
        OutlinedTextField(
            token, { token = it }, Modifier.fillMaxWidth(),
            label = { Text("Access token") }, singleLine = true,
        )
        Button(
            onClick = { onSave(url, token) },
            enabled = url.isNotBlank() && token.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Save & connect") }
        if (url0.isNotBlank()) {
            OutlinedButton(onClick = { onSave(url0, token0) }, modifier = Modifier.fillMaxWidth()) { Text("Cancel") }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun HubWebView(startUrl: String, modifier: Modifier, onCreated: (WebView) -> Unit) {
    val ctx = LocalContext.current
    val pending = remember { arrayOfNulls<ValueCallback<Array<Uri>>>(1) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        pending[0]?.onReceiveValue(uris.toTypedArray())
        pending[0] = null
    }
    val launchPicker by rememberUpdatedState { picker.launch("*/*") }
    var canGoBack by remember { mutableStateOf(false) }
    var view by remember { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = canGoBack) { view?.goBack() }

    AndroidView(
        modifier = modifier,
        factory = { c ->
            WebView(c).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                settings.javaScriptEnabled = true
                settings.domStorageEnabled = true
                settings.mediaPlaybackRequiresUserGesture = false
                setBackgroundColor(0xFF0B0D12.toInt())
                webViewClient = object : WebViewClient() {
                    override fun doUpdateVisitedHistory(v: WebView?, u: String?, isReload: Boolean) {
                        canGoBack = v?.canGoBack() == true
                    }
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?,
                    ): Boolean {
                        pending[0]?.onReceiveValue(emptyArray())
                        pending[0] = filePathCallback
                        launchPicker()
                        return true
                    }
                }
                // Files downloaded from the PC open in the phone's browser / download manager.
                setDownloadListener { dlUrl, _, _, _, _ ->
                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(dlUrl))) }
                }
                loadUrl(startUrl)
                view = this
                onCreated(this)
            }
        },
    )
}
