package com.weightwin.tv.data

import android.content.Context
import android.util.Log
import com.weightwin.tv.BuildConfig
import com.weightwin.tv.data.model.AppSetting
import com.weightwin.tv.data.model.PlaylistItem
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "SupabaseRepo"

class SupabaseRepository {

    private var cachedClient: io.github.jan.supabase.SupabaseClient? = null

    private fun client(): io.github.jan.supabase.SupabaseClient {
        return cachedClient ?: createSupabaseClient(
            supabaseUrl = SettingsRepository.SUPABASE_URL,
            supabaseKey = BuildConfig.SUPABASE_ANON_KEY
        ) {
            install(Postgrest)
        }.also { cachedClient = it }
    }

    fun getClient() = client()

    fun invalidateClient() {
        cachedClient = null
    }

    suspend fun fetchPlaylist(): List<PlaylistItem> {
        return try {
            val items = client().from("playlists")
                .select {
                    order("order", Order.ASCENDING)
                }
                .decodeList<PlaylistItem>()
            Log.d(TAG, "fetchPlaylist: got ${items.size} items")
            items
        } catch (e: Exception) {
            Log.e(TAG, "fetchPlaylist failed", e)
            emptyList()
        }
    }

    suspend fun fetchWinnerDuration(): Int {
        return try {
            val row = client().from("settings")
                .select {
                    filter {
                        eq("key", "winner_duration")
                    }
                    limit(1)
                }
                .decodeList<AppSetting>()
                .firstOrNull()
            Log.d(TAG, "fetchWinnerDuration: row=$row")
            row?.value?.toIntOrNull() ?: DEFAULT_WINNER_DURATION
        } catch (e: Exception) {
            Log.e(TAG, "fetchWinnerDuration failed", e)
            DEFAULT_WINNER_DURATION
        }
    }

    suspend fun fetchTotalBowlsGiven(): Int {
        return try {
            val row = client().from("settings")
                .select {
                    filter { eq("key", "total_bowls_given") }
                    limit(1)
                }
                .decodeList<AppSetting>()
                .firstOrNull()
            row?.value?.toIntOrNull() ?: 0
        } catch (e: Exception) {
            Log.e(TAG, "fetchTotalBowlsGiven failed", e)
            0
        }
    }

    suspend fun incrementTotalBowlsGiven(): Int {
        val next = fetchTotalBowlsGiven() + 1
        return try {
            client().from("settings").upsert(
                AppSetting(key = "total_bowls_given", value = "$next")
            )
            Log.d(TAG, "incrementTotalBowlsGiven: now $next")
            next
        } catch (e: Exception) {
            Log.e(TAG, "incrementTotalBowlsGiven failed", e)
            next
        }
    }

    suspend fun downloadCelebrationSound(context: Context): Boolean {
        return try {
            val url = "${SettingsRepository.SUPABASE_URL}/storage/v1/object/public/sounds/celebration"
            withContext(Dispatchers.IO) {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 30_000
                connection.connect()
                if (connection.responseCode != 200) {
                    connection.disconnect()
                    return@withContext false
                }
                // Write to tmp first so we never leave a partial file
                val tmp = File(context.filesDir, "celebration_sound.tmp")
                connection.inputStream.use { input ->
                    tmp.outputStream().use { output -> input.copyTo(output) }
                }
                connection.disconnect()
                tmp.renameTo(File(context.filesDir, SOUND_FILE))
                Log.d(TAG, "downloadCelebrationSound: saved")
                true
            }
        } catch (e: Exception) {
            Log.e(TAG, "downloadCelebrationSound failed", e)
            false
        }
    }

    companion object {
        const val DEFAULT_WINNER_DURATION = 12
        const val SOUND_FILE = "celebration_sound"
    }
}
