package com.jkassen.tailremote

import android.content.Context
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

class AppState(val ctx: Context, val scope: CoroutineScope) {
    private val prefs = ctx.getSharedPreferences("tailremote", Context.MODE_PRIVATE)

    var devices by mutableStateOf(loadDevices())
        private set
    var selected by mutableStateOf(prefs.getInt("selected", 0))
        private set
    var connected by mutableStateOf(false)
    var status by mutableStateOf("Not connected")
    val snackbar = SnackbarHostState()

    val device: Device? get() = devices.getOrNull(selected)

    // Input is bounded so a stalled TV cannot build an unbounded backlog.
    // Navigation key bursts are coalesced into one ADB shell round-trip.
    private sealed interface RemoteCommand {
        data class Key(val code: Int) : RemoteCommand
        data class Shell(val command: String) : RemoteCommand
    }

    private val keyQueue = Channel<Int>(
        capacity = 64,
        onBufferOverflow = kotlinx.coroutines.channels.BufferOverflow.DROP_OLDEST,
    )
    private val shellQueue = Channel<String>(capacity = 16)

    init {
        scope.launch {
            while (true) {
                val immediateKey = keyQueue.tryReceive().getOrNull()
                val next = immediateKey?.let { RemoteCommand.Key(it) } ?: kotlinx.coroutines.selects.select<RemoteCommand> {
                    keyQueue.onReceive { RemoteCommand.Key(it) }
                    shellQueue.onReceive { RemoteCommand.Shell(it) }
                }

                val command = when (next) {
                    is RemoteCommand.Key -> {
                        val codes = mutableListOf(next.code)
                        while (codes.size < 8) {
                            val queued = keyQueue.tryReceive().getOrNull() ?: break
                            codes += queued
                        }
                        keyEventCommand(codes)
                    }
                    is RemoteCommand.Shell -> next.command
                }

                val d = device ?: continue
                try {
                    Adb.shell(ctx, d, command)
                    if (!connected) {
                        connected = true
                        status = "Connected"
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    connected = false
                    status = "Offline"
                    toast(friendlyError(e))
                }
            }
        }
    }

    fun key(code: Int) {
        keyQueue.trySend(code)
    }

    fun queueShell(cmd: String) {
        if (shellQueue.trySend(cmd).isFailure) toast("Remote is busy. Try again.")
    }

    fun toast(msg: String) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            snackbar.showSnackbar(msg)
        }
    }

    /** Runs [block] for the selected device, turning errors into a friendly message. */
    suspend fun <T> withDevice(block: suspend (Device) -> T): T? {
        val d = device ?: run { toast("Add your stick first (tap the TV name at the top)."); return null }
        return try {
            block(d).also { if (!connected) { connected = true; status = "Connected" } }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            connected = false
            status = "Offline"
            toast(friendlyError(e))
            null
        }
    }

    fun connect() {
        val d = device ?: return
        status = "Connecting to ${d.host}…"
        scope.launch {
            val out = withDevice {
                Adb.shell(ctx, it, "echo $(getprop ro.product.manufacturer) $(getprop ro.product.model) - Android $(getprop ro.build.version.release)").output.trim()
            }
            if (out != null) status = out
        }
    }

    // ---- device list ----
    fun select(i: Int) {
        selected = i
        prefs.edit().putInt("selected", i).apply()
        connected = false
        status = "Not connected"
        connect()
    }

    fun saveDevice(index: Int?, d: Device) {
        val list = devices.toMutableList()
        if (index == null) list.add(d) else { device?.let { Adb.reset(it) }; list[index] = d }
        devices = list
        persist()
        select(index ?: (list.size - 1))
    }

    fun deleteDevice(index: Int) {
        val list = devices.toMutableList()
        Adb.reset(list[index])
        list.removeAt(index)
        devices = list
        persist()
        select(0)
    }

    private fun persist() {
        val arr = JSONArray()
        devices.forEach { arr.put(JSONObject().put("name", it.name).put("host", it.host).put("port", it.port)) }
        prefs.edit().putString("devices", arr.toString()).apply()
    }

    private fun loadDevices(): List<Device> {
        val raw = prefs.getString("devices", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map {
                val o = arr.getJSONObject(it)
                Device(o.getString("name"), o.getString("host"), o.optInt("port", 5555))
            }
        }.getOrDefault(emptyList())
    }
}


internal fun keyEventCommand(codes: List<Int>): String {
    require(codes.isNotEmpty()) { "At least one key code is required" }
    return "input keyevent ${codes.joinToString(" ")}"
}
