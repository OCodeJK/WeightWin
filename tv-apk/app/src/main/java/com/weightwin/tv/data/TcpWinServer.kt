package com.weightwin.tv.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import java.net.ServerSocket

private const val TAG = "TcpWinServer"
private const val PORT = 8000
private const val WIN_BYTE = 0x06
private const val ACK_BYTE = 0x06

data class WinEvent(val guessedWeight: Double)

class TcpWinServer(private val scope: CoroutineScope) {

    private val _winEvents = MutableSharedFlow<WinEvent>(extraBufferCapacity = 8)
    val winEvents: SharedFlow<WinEvent> = _winEvents.asSharedFlow()

    private var serverSocket: ServerSocket? = null

    fun start() {
        scope.launch(Dispatchers.IO) {
            try {
                serverSocket = ServerSocket(PORT)
                Log.d(TAG, "Listening on port $PORT")
                while (true) {
                    val client = serverSocket!!.accept()
                    launch(Dispatchers.IO) {
                        try {
                            val received = client.getInputStream().read()
                            if (received == WIN_BYTE) {
                                client.getOutputStream().write(ACK_BYTE)
                                client.getOutputStream().flush()
                                Log.d(TAG, "Win received (0x06), ACK sent")
                                _winEvents.tryEmit(WinEvent(0.0))
                            } else {
                                Log.w(TAG, "Unexpected byte: 0x${received.toString(16)}")
                            }
                        } catch (e: Exception) {
                            Log.e(TAG, "Error handling client connection", e)
                        } finally {
                            client.close()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Server stopped", e)
            }
        }
    }

    fun stop() {
        try {
            serverSocket?.close()
            serverSocket = null
            Log.d(TAG, "Server stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping server", e)
        }
    }
}
