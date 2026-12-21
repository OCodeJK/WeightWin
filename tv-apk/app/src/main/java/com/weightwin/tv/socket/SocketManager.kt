package com.weightwin.tv.socket

import com.weightwin.tv.data.SettingsRepository
import io.socket.client.IO
import io.socket.client.Socket
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import org.json.JSONObject

data class WinEvent(val guessedWeight: Double)

class SocketManager(private val settings: SettingsRepository) {

    private var socket: Socket? = null

    private val _winEvents = MutableSharedFlow<WinEvent>(extraBufferCapacity = 8)
    val winEvents: SharedFlow<WinEvent> = _winEvents.asSharedFlow()

    fun connect() {
        val url = settings.socketUrl
        try {
            val opts = IO.Options().apply {
                reconnection = true
                reconnectionAttempts = Int.MAX_VALUE
                reconnectionDelay = 2000
            }
            socket = IO.socket(url, opts).apply {
                on(Socket.EVENT_CONNECT) { /* connected */ }
                on("win") { args ->
                    val payload = args.getOrNull(0) as? JSONObject ?: return@on
                    val weight = payload.optDouble("guessed_weight", 0.0)
                    _winEvents.tryEmit(WinEvent(weight))
                }
                connect()
            }
        } catch (e: Exception) {
            // URL may not be configured yet; settings screen will trigger reconnect
        }
    }

    fun disconnect() {
        socket?.off()
        socket?.disconnect()
        socket = null
    }

    fun reconnect() {
        disconnect()
        connect()
    }
}
