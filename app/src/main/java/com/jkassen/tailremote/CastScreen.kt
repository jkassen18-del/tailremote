package com.jkassen.tailremote

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.mediarouter.app.MediaRouteButton
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastButtonFactory
import com.google.android.gms.cast.framework.CastContext

@Composable
fun CastScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val castContext = remember(context) {
        runCatching { CastContext.getSharedInstance(context) }.getOrNull()
    }
    var mediaUrl by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("TailRemote media") }
    var contentType by remember { mutableStateOf("video/mp4") }
    var message by remember {
        mutableStateOf(
            if (castContext == null) "Google Play services Cast is unavailable on this phone."
            else "Connect to a Google Cast device on the same Wi-Fi network."
        )
    }

    Column(
        Modifier.fillMaxSize()
            .background(Color(0xFF080A0B))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
            Column(Modifier.weight(1f)) {
                Text("CAST", color = Color(0xFFD7FF00), style = MaterialTheme.typography.labelSmall)
                Text("Send media to your TV", color = Color.White, style = MaterialTheme.typography.titleLarge)
            }
            if (castContext != null) {
                AndroidView(
                    factory = { viewContext ->
                        MediaRouteButton(viewContext).apply {
                            CastButtonFactory.setUpMediaRouteButton(viewContext.applicationContext, this)
                        }
                    },
                    modifier = Modifier.size(52.dp),
                )
            } else {
                Icon(Icons.Filled.Cast, contentDescription = "Cast unavailable", tint = Color(0xFF737B7E))
            }
        }

        Box(
            Modifier.fillMaxWidth()
                .background(Color(0xFF141719), RoundedCornerShape(24.dp))
                .padding(18.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("01  CONNECT", color = Color(0xFFD7FF00), style = MaterialTheme.typography.labelMedium)
                Text(
                    "Choose a receiver using the Cast button. Your phone and TV need to be on the same Wi-Fi network.",
                    color = Color(0xFFE7EAE8),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }

        Text("02  MEDIA SOURCE", color = Color(0xFFD7FF00), style = MaterialTheme.typography.labelMedium)
        OutlinedTextField(
            value = mediaUrl,
            onValueChange = { mediaUrl = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Media URL") },
            placeholder = { Text("https://example.com/video.mp4") },
            singleLine = true,
        )
        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Title") },
            singleLine = true,
        )
        OutlinedTextField(
            value = contentType,
            onValueChange = { contentType = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("MIME type") },
            placeholder = { Text("video/mp4 or application/x-mpegURL") },
            singleLine = true,
        )

        Button(
            enabled = castContext != null && mediaUrl.isNotBlank() && contentType.isNotBlank(),
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                val uri = Uri.parse(mediaUrl.trim())
                val validUrl = uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank()
                val session = castContext?.sessionManager?.currentCastSession
                val client = session?.remoteMediaClient
                if (!validUrl) {
                    message = "Enter a valid HTTP or HTTPS media URL."
                } else if (client == null) {
                    message = "Connect to a Cast receiver first."
                } else {
                    val metadata = MediaMetadata(MediaMetadata.MEDIA_TYPE_MOVIE).apply {
                        putString(MediaMetadata.KEY_TITLE, title.ifBlank { "TailRemote media" })
                    }
                    val media = MediaInfo.Builder(mediaUrl.trim())
                        .setStreamType(MediaInfo.STREAM_TYPE_BUFFERED)
                        .setContentType(contentType.trim())
                        .setMetadata(metadata)
                        .build()
                    client.load(MediaLoadRequestData.Builder().setMediaInfo(media).build())
                    message = "Sending to ${session.castDevice?.friendlyName ?: "your TV"}."
                }
            },
        ) {
            Icon(Icons.Filled.Cast, null)
            Spacer(Modifier.size(8.dp))
            Text("Cast media")
        }

        FilledTonalButton(
            enabled = castContext?.sessionManager?.currentCastSession?.remoteMediaClient != null,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                castContext?.sessionManager?.currentCastSession?.remoteMediaClient?.let { client ->
                    client.pause()
                    message = "Playback paused."
                }
            },
        ) { Text("Pause playback") }

        Text(message, color = Color(0xFFD7FF00), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Compatibility: this uses Google Cast. It works with Chromecast and Android TV devices that include Google Cast built in. It does not provide universal screen mirroring or support Fire TV devices without a compatible Cast receiver. The TV fetches the media URL directly, so the URL must be reachable from the TV.",
            color = Color(0xFF9AA3A6),
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
