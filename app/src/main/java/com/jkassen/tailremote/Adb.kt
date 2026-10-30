package com.jkassen.tailremote

import android.content.Context
import dadb.AdbAuthException
import dadb.AdbException
import dadb.AdbKeyPair
import dadb.AdbShellResponse
import dadb.Dadb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Saved TV device (Fire Stick, Mi TV Stick, TV box...). Host is a Tailscale IP or MagicDNS name. */
data class Device(val name: String, val host: String, val port: Int = 5555) {
    val key: String get() = "$host:$port"
}

/**
 * Talks to the stick's adbd directly over TCP (no adb binary needed), using the dadb library.
 * One Dadb per device; dadb reconnects lazily if the socket drops.
 */
object Adb {
    private var keyPair: AdbKeyPair? = null
    private val connections = mutableMapOf<String, Dadb>()

    @Synchronized
    private fun keys(ctx: Context): AdbKeyPair {
        keyPair?.let { return it }
        val priv = File(ctx.filesDir, "adbkey")
        val pub = File(ctx.filesDir, "adbkey.pub")
        if (!priv.exists()) AdbKeyPair.generate(priv, pub)
        return AdbKeyPair.read(priv, pub).also { keyPair = it }
    }

    @Synchronized
    private fun connection(ctx: Context, d: Device): Dadb =
        connections.getOrPut(d.key) {
            Dadb.create(d.host, d.port, keys(ctx), connectTimeout = 8000, socketTimeout = 0, keepAlive = true)
        }

    @Synchronized
    fun reset(d: Device) {
        connections.remove(d.key)?.let { runCatching { it.close() } }
    }

    /** Run [block] against the device on the IO thread; retries once on a dropped connection. */
    suspend fun <T> run(ctx: Context, d: Device, block: (Dadb) -> T): T = withContext(Dispatchers.IO) {
        try {
            block(connection(ctx, d))
        } catch (e: AdbAuthException) {
            reset(d)
            throw e
        } catch (e: dadb.AdbConnectException) {
            reset(d)
            throw e
        } catch (e: AdbException) {
            reset(d)
            block(connection(ctx, d))
        }
    }

    suspend fun shell(ctx: Context, d: Device, cmd: String): AdbShellResponse = run(ctx, d) { it.shell(cmd) }
}

/** Single-quote a string for the device's sh. */
fun shQuote(s: String): String = "'" + s.replace("'", "'\\''") + "'"

fun friendlyError(e: Throwable): String = when (e) {
    is AdbAuthException -> "Not authorised yet – accept the \"Allow debugging?\" prompt on the TV (tick Always allow), then try again."
    is dadb.AdbConnectException -> "Can't reach the stick. Is it on, is Tailscale running on it and your phone, and is ADB debugging enabled?"
    else -> e.message ?: e.javaClass.simpleName
}
