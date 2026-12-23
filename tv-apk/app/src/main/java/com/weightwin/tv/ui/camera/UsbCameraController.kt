package com.weightwin.tv.ui.camera

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer

private const val TAG = "UsbCamera"

/**
 * Keeps the USB camera streaming into [previewView] for as long as the app runs.
 *
 * The app runs all day, so the camera has to survive USB glitches, camera errors
 * and the camera being taken by another app. When the camera closes or errors, or
 * has not been open for a while, this finds the USB camera again (its ID can change
 * after a USB reconnect) and binds it again, retrying with backoff until it works.
 *
 * CameraX only lists the cameras that existed when it started. If the USB camera
 * comes back under an ID CameraX does not know, the only way to reach it is to
 * restart the app; that is done only when [canRestartApp] says it is safe.
 */
@OptIn(ExperimentalCamera2Interop::class)
class UsbCameraController(
    private val context: Context,
    private val lifecycleOwner: LifecycleOwner,
    private val previewView: PreviewView,
    private val canRestartApp: () -> Boolean,
) {
    private val handler = Handler(Looper.getMainLooper())
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager

    private var provider: ProcessCameraProvider? = null
    private var camera: Camera? = null
    private var boundCameraId: String? = null
    private var stateObserver: Observer<CameraState>? = null

    private var started = false
    private var retryDelayMs = INITIAL_RETRY_MS
    private var notOpenSinceMs: Long? = null
    private var unknownCameraFailures = 0

    private val rebindRunnable = Runnable { bind() }

    private val watchdog = object : Runnable {
        override fun run() {
            checkStillOpen()
            handler.postDelayed(this, WATCHDOG_INTERVAL_MS)
        }
    }

    private val availabilityCallback = object : CameraManager.AvailabilityCallback() {
        override fun onCameraAvailable(cameraId: String) {
            // A camera (re)appeared. If we have no camera, or it is a USB camera we
            // are not streaming from, try straight away instead of waiting.
            if (cameraId != boundCameraId && (boundCameraId == null || isExternal(cameraId))) {
                Log.i(TAG, "Camera $cameraId became available, binding now")
                scheduleRebind(immediate = true)
            }
        }
    }

    fun start() {
        if (started) return
        started = true
        cameraManager.registerAvailabilityCallback(availabilityCallback, handler)
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            if (!started) return@addListener
            provider = try {
                future.get()
            } catch (e: Exception) {
                Log.e(TAG, "Could not get the camera provider", e)
                null
            }
            bind()
        }, ContextCompat.getMainExecutor(context))
        handler.postDelayed(watchdog, WATCHDOG_INTERVAL_MS)
    }

    fun stop() {
        started = false
        handler.removeCallbacksAndMessages(null)
        cameraManager.unregisterAvailabilityCallback(availabilityCallback)
        detachStateObserver()
        provider?.unbindAll()
        camera = null
        boundCameraId = null
    }

    private fun bind() {
        if (!started) return
        val provider = provider ?: return scheduleRebind()
        handler.removeCallbacks(rebindRunnable)

        val externalId = findCameraId()
        if (externalId == null) {
            Log.w(TAG, "No camera found, retrying in ${retryDelayMs / 1000}s")
            unbind(provider)
            return scheduleRebind()
        }

        val knownToCameraX = provider.availableCameraInfos.any {
            Camera2CameraInfo.from(it).cameraId == externalId
        }
        if (!knownToCameraX) {
            unknownCameraFailures++
            Log.w(TAG, "USB camera $externalId is not in CameraX's camera list " +
                "(attempt $unknownCameraFailures)")
            unbind(provider)
            if (unknownCameraFailures >= RESTART_AFTER_FAILURES) restartAppIfAllowed()
            return scheduleRebind()
        }
        unknownCameraFailures = 0

        val selector = CameraSelector.Builder()
            .addCameraFilter { infos ->
                infos.filter { Camera2CameraInfo.from(it).cameraId == externalId }
            }
            .build()
        // Ask for a widescreen (16:9) picture: it matches the celebration window's
        // shape, so little is trimmed. Cameras without 16:9 fall back to the closest.
        val resolution = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
            .build()
        val preview = Preview.Builder().setResolutionSelector(resolution).build().also {
            it.setSurfaceProvider(previewView.surfaceProvider)
        }

        try {
            detachStateObserver()
            provider.unbindAll()
            val bound = provider.bindToLifecycle(lifecycleOwner, selector, preview)
            camera = bound
            boundCameraId = externalId
            notOpenSinceMs = null
            attachStateObserver(bound)
            Log.i(TAG, "Bound USB camera $externalId")
        } catch (e: Exception) {
            Log.e(TAG, "Binding USB camera $externalId failed", e)
            camera = null
            boundCameraId = null
            scheduleRebind()
        }
    }

    private fun attachStateObserver(camera: Camera) {
        val observer = Observer<CameraState> { state -> onCameraState(state) }
        camera.cameraInfo.cameraState.observeForever(observer)
        stateObserver = observer
    }

    private fun detachStateObserver() {
        val observer = stateObserver ?: return
        camera?.cameraInfo?.cameraState?.removeObserver(observer)
        stateObserver = null
    }

    private fun onCameraState(state: CameraState) {
        val error = state.error
        if (error != null) {
            Log.w(TAG, "Camera $boundCameraId state ${state.type}, error code ${error.code} " +
                "(${errorName(error.code)})", error.cause)
        } else {
            Log.d(TAG, "Camera $boundCameraId state ${state.type}")
        }

        when (state.type) {
            CameraState.Type.OPEN -> {
                notOpenSinceMs = null
                retryDelayMs = INITIAL_RETRY_MS
            }
            CameraState.Type.CLOSED -> {
                // A close is expected while the app is in the background; CameraX
                // reopens it when the app comes back. Any other close means the
                // camera dropped, so bind it again.
                if (isAppVisible()) {
                    Log.w(TAG, "Camera $boundCameraId closed unexpectedly, rebinding")
                    scheduleRebind()
                }
            }
            else -> Unit // PENDING_OPEN, OPENING, CLOSING: the watchdog covers getting stuck.
        }
    }

    /** Rebinds if the camera has not been open for [STUCK_AFTER_MS] while the app is visible. */
    private fun checkStillOpen() {
        if (!started || !isAppVisible()) {
            notOpenSinceMs = null
            return
        }
        val open = camera?.cameraInfo?.cameraState?.value?.type == CameraState.Type.OPEN
        if (open) {
            notOpenSinceMs = null
            return
        }
        val now = System.currentTimeMillis()
        val since = notOpenSinceMs ?: now.also { notOpenSinceMs = it }
        if (now - since >= STUCK_AFTER_MS && !handler.hasCallbacks(rebindRunnable)) {
            Log.w(TAG, "Camera not open for ${(now - since) / 1000}s, rebinding")
            notOpenSinceMs = now
            scheduleRebind(immediate = true)
        }
    }

    private fun scheduleRebind(immediate: Boolean = false) {
        if (!started) return
        handler.removeCallbacks(rebindRunnable)
        if (immediate) {
            retryDelayMs = INITIAL_RETRY_MS
            handler.postDelayed(rebindRunnable, INITIAL_RETRY_MS)
        } else {
            handler.postDelayed(rebindRunnable, retryDelayMs)
            retryDelayMs = (retryDelayMs * 2).coerceAtMost(MAX_RETRY_MS)
        }
    }

    private fun unbind(provider: ProcessCameraProvider) {
        detachStateObserver()
        provider.unbindAll()
        camera = null
        boundCameraId = null
    }

    /**
     * Prefers a camera Android labels as external (USB). Some TV boxes label a USB
     * camera as back or front instead, so if there is no external one, uses the
     * first camera listed, as the app did before.
     */
    private fun findCameraId(): String? = try {
        val ids = cameraManager.cameraIdList
        if (ids.isEmpty()) Log.w(TAG, "Android reports no cameras at all")
        else Log.d(TAG, "Cameras: " + ids.joinToString { "$it (${lensName(it)})" })
        ids.firstOrNull { isExternal(it) } ?: ids.firstOrNull()
    } catch (e: Exception) {
        Log.e(TAG, "Could not list cameras", e)
        null
    }

    private fun isExternal(cameraId: String): Boolean = try {
        cameraManager.getCameraCharacteristics(cameraId)
            .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_EXTERNAL
    } catch (e: Exception) {
        false
    }

    private fun lensName(cameraId: String): String = try {
        when (cameraManager.getCameraCharacteristics(cameraId).get(CameraCharacteristics.LENS_FACING)) {
            CameraCharacteristics.LENS_FACING_EXTERNAL -> "external"
            CameraCharacteristics.LENS_FACING_BACK -> "back"
            CameraCharacteristics.LENS_FACING_FRONT -> "front"
            else -> "unknown"
        }
    } catch (e: Exception) {
        "unreadable"
    }

    private fun isAppVisible(): Boolean =
        lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)

    private fun restartAppIfAllowed() {
        if (!canRestartApp()) {
            Log.w(TAG, "App restart needed to reach the USB camera, waiting for a safe moment")
            return
        }
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.component ?: return
        Log.w(TAG, "Restarting the app so CameraX can see the reconnected USB camera")
        context.startActivity(Intent.makeRestartActivityTask(launch))
        Runtime.getRuntime().exit(0)
    }

    private fun errorName(code: Int): String = when (code) {
        CameraState.ERROR_CAMERA_IN_USE -> "camera in use by another app"
        CameraState.ERROR_MAX_CAMERAS_IN_USE -> "too many cameras open"
        CameraState.ERROR_OTHER_RECOVERABLE_ERROR -> "recoverable error"
        CameraState.ERROR_STREAM_CONFIG -> "stream config error"
        CameraState.ERROR_CAMERA_DISABLED -> "camera disabled"
        CameraState.ERROR_CAMERA_FATAL_ERROR -> "camera fatal error"
        CameraState.ERROR_DO_NOT_DISTURB_MODE_ENABLED -> "do not disturb"
        else -> "unknown"
    }

    private companion object {
        const val INITIAL_RETRY_MS = 2_000L
        const val MAX_RETRY_MS = 30_000L
        const val WATCHDOG_INTERVAL_MS = 5_000L
        const val STUCK_AFTER_MS = 15_000L
        const val RESTART_AFTER_FAILURES = 3
    }
}
