package com.weightwin.tv.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.weightwin.tv.data.SettingsRepository
import com.weightwin.tv.data.SupabaseRepository
import com.weightwin.tv.data.TcpWinServer
import com.weightwin.tv.data.model.PlaylistItem
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

sealed class AppScreen {
    object Slideshow : AppScreen()
    data class Celebration(val guessedWeight: Double) : AppScreen()
    object Settings : AppScreen()
    object CameraTest : AppScreen()
}

data class SlideshowState(
    val playlist: List<PlaylistItem> = emptyList(),
    val currentIndex: Int = 0,
    val isLoading: Boolean = true
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    val settings = SettingsRepository(application)
    private val supabase = SupabaseRepository()
    private val tcpWinServer = TcpWinServer(viewModelScope)

    private val _screen = MutableStateFlow<AppScreen>(AppScreen.Slideshow)
    val screen: StateFlow<AppScreen> = _screen.asStateFlow()

    private val _slideshow = MutableStateFlow(SlideshowState())
    val slideshow: StateFlow<SlideshowState> = _slideshow.asStateFlow()

    private val _winnerDuration = MutableStateFlow(SupabaseRepository.DEFAULT_WINNER_DURATION)
    val winnerDuration: StateFlow<Int> = _winnerDuration.asStateFlow()

    private val _totalBowlsGiven = MutableStateFlow(0)
    val totalBowlsGiven: StateFlow<Int> = _totalBowlsGiven.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _displayRotation = MutableStateFlow(settings.displayRotation)
    val displayRotation: StateFlow<Int> = _displayRotation.asStateFlow()

    fun setDisplayRotation(degrees: Int) {
        settings.displayRotation = degrees
        _displayRotation.value = degrees
    }

    private val _cameraZoom = MutableStateFlow(settings.cameraZoom)
    val cameraZoom: StateFlow<Float> = _cameraZoom.asStateFlow()

    fun setCameraZoom(zoom: Float) {
        // Round to one decimal so repeated +/- steps don't drift (1.2999 -> 1.3).
        val rounded = Math.round(zoom * 10f) / 10f
        settings.cameraZoom = rounded
        _cameraZoom.value = settings.cameraZoom
    }

    private var slideshowJob: Job? = null

    init {
        loadData()
        tcpWinServer.start()
        viewModelScope.launch {
            tcpWinServer.winEvents.collect { event ->
                if (_screen.value !is AppScreen.Celebration) {
                    pauseSlideshow()
                    _winnerDuration.value = supabase.fetchWinnerDuration()
                    // On failure keep showing the last known total rather than a wrong one.
                    supabase.incrementTotalBowlsGiven()?.let { _totalBowlsGiven.value = it }
                    _screen.value = AppScreen.Celebration(event.guessedWeight)
                }
            }
        }
    }

    private fun loadData() {
        viewModelScope.launch {
            _slideshow.value = SlideshowState(isLoading = true)
            val playlist = supabase.fetchPlaylist()
            val duration = supabase.fetchWinnerDuration()
            _winnerDuration.value = duration
            supabase.fetchTotalBowlsGiven()?.let { _totalBowlsGiven.value = it }
            _slideshow.value = SlideshowState(playlist = playlist, currentIndex = 0, isLoading = false)
            if (playlist.isNotEmpty()) startSlideshow()
        }
        // Download custom celebration sound in background — doesn't block app startup
        viewModelScope.launch {
            supabase.downloadCelebrationSound(getApplication())
        }
    }

    private fun startSlideshow() {
        slideshowJob?.cancel()
        slideshowJob = viewModelScope.launch {
            while (true) {
                val state = _slideshow.value
                if (state.playlist.isEmpty()) break
                val item = state.playlist[state.currentIndex]
                delay(item.durationSeconds * 1000L)
                _slideshow.value = state.copy(
                    currentIndex = (state.currentIndex + 1) % state.playlist.size
                )
            }
        }
    }

    private fun pauseSlideshow() {
        slideshowJob?.cancel()
        slideshowJob = null
    }

    private fun resumeSlideshow() {
        if (_slideshow.value.playlist.isNotEmpty()) startSlideshow()
    }

    fun onCelebrationComplete() {
        _screen.value = AppScreen.Slideshow
        resumeSlideshow()
    }

    fun navigateToSettings() {
        pauseSlideshow()
        _screen.value = AppScreen.Settings
    }

    fun navigateBack() {
        _screen.value = AppScreen.Slideshow
        resumeSlideshow()
    }

    fun navigateToCameraTest() {
        _screen.value = AppScreen.CameraTest
    }

    fun onCameraTestComplete() {
        _screen.value = AppScreen.Settings
    }

    fun testWin() {
        pauseSlideshow()
        _screen.value = AppScreen.Celebration(70.0)
    }

    fun syncData() {
        if (_isSyncing.value) return
        _isSyncing.value = true
        viewModelScope.launch {
            val playlist = supabase.fetchPlaylist()
            _winnerDuration.value = supabase.fetchWinnerDuration()
            supabase.fetchTotalBowlsGiven()?.let { _totalBowlsGiven.value = it }
            supabase.downloadCelebrationSound(getApplication())
            _slideshow.value = _slideshow.value.copy(playlist = playlist, currentIndex = 0)
            pauseSlideshow()
            if (playlist.isNotEmpty()) startSlideshow()
            _isSyncing.value = false
        }
    }

    fun onSettingsSaved() {
        loadData()
        _screen.value = AppScreen.Slideshow
    }

    override fun onCleared() {
        super.onCleared()
        tcpWinServer.stop()
    }
}
