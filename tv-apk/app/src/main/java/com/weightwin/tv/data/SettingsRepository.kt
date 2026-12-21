package com.weightwin.tv.data

import android.content.Context
import android.content.SharedPreferences

class SettingsRepository(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    var socketUrl: String
        get() = prefs.getString(KEY_SOCKET_URL, DEFAULT_SOCKET_URL) ?: DEFAULT_SOCKET_URL
        set(value) = prefs.edit().putString(KEY_SOCKET_URL, value).apply()

    var displayRotation: Int
        get() = prefs.getInt(KEY_DISPLAY_ROTATION, 0)
        set(value) = prefs.edit().putInt(KEY_DISPLAY_ROTATION, value).apply()

    /** Digital zoom applied to the camera picture, 1.0 = no zoom. */
    var cameraZoom: Float
        get() = prefs.getFloat(KEY_CAMERA_ZOOM, MIN_CAMERA_ZOOM)
            .coerceIn(MIN_CAMERA_ZOOM, MAX_CAMERA_ZOOM)
        set(value) = prefs.edit()
            .putFloat(KEY_CAMERA_ZOOM, value.coerceIn(MIN_CAMERA_ZOOM, MAX_CAMERA_ZOOM))
            .apply()

    companion object {
        private const val PREFS_NAME = "weightwin_settings"
        private const val KEY_SOCKET_URL = "socket_url"
        private const val KEY_DISPLAY_ROTATION = "display_rotation"
        private const val KEY_CAMERA_ZOOM = "camera_zoom"
        const val MIN_CAMERA_ZOOM = 1.0f
        const val MAX_CAMERA_ZOOM = 4.0f
        const val CAMERA_ZOOM_STEP = 0.1f
        const val DEFAULT_SOCKET_URL = "http://your-server:3000"
        const val SUPABASE_URL = "https://wylzonfmclwdtxcjwffu.supabase.co"
        const val SCREEN_ID = "screen_1"
    }
}
