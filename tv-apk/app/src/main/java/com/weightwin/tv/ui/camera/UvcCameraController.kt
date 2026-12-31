package com.weightwin.tv.ui.camera

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.TextureView
import com.herohan.uvcapp.CameraException
import com.herohan.uvcapp.CameraHelper
import com.herohan.uvcapp.ICameraHelper
import com.serenegiant.usb.Size
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "UvcCamera"

/**
 * Whether to drive the USB webcam directly (UVC) instead of through Android's camera
 * system. Many tablets and phones, Xiaomi's included, do not list USB webcams in
 * Android's camera system, so CameraX never sees them. TV boxes usually do, and keep
 * using CameraX. Decided once at startup so the app never switches mid-run.
 *
 * Once a device has listed a USB camera it is remembered, so a box whose webcam
 * happens to be missing at startup still stays on CameraX.
 */
fun shouldUseUvcCamera(context: Context): Boolean {
    val prefs = context.getSharedPreferences("camera_mode", Context.MODE_PRIVATE)
    if (prefs.getBoolean(KEY_SYSTEM_LISTS_USB_CAMERA, false)) return false
    val systemListsUsbCamera =
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_EXTERNAL) ||
            hasExternalCamera(context)
    if (systemListsUsbCamera) {
        prefs.edit().putBoolean(KEY_SYSTEM_LISTS_USB_CAMERA, true).apply()
        return false
    }
    return true
}

private const val KEY_SYSTEM_LISTS_USB_CAMERA = "system_lists_usb_camera"

private fun hasExternalCamera(context: Context): Boolean {
    val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    return try {
        manager.cameraIdList.any {
            manager.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) ==
                CameraCharacteristics.LENS_FACING_EXTERNAL
        }
    } catch (e: Exception) {
        false
    }
}

/**
 * Streams a USB webcam into [textureView] through the UVCAndroid library, which talks
 * to the webcam over USB itself. Survives unplugging: when the webcam comes back it is
 * opened again. Android asks once for permission to use the webcam; ticking "always"
 * in that dialog makes it permanent.
 */
class UvcCameraController(private val textureView: TextureView) {

    companion object {
        private val _status = MutableStateFlow<String?>(null)

        /** One-line progress of the USB webcam, shown on Test Camera. Null when not in use. */
        val status: StateFlow<String?> = _status.asStateFlow()
    }

    private var stage = "Starting"
    private var frames = 0L

    private fun setStage(text: String) {
        stage = text
        Log.i(TAG, text)
        publishStatus()
    }

    private fun publishStatus() {
        val surface = if (surfaceTexture != null) "screen ready" else "screen not ready"
        _status.value = "USB webcam: $stage · $surface · frames $frames"
    }

    private val statusTicker = object : Runnable {
        override fun run() {
            if (!started) return
            publishStatus()
            handler.postDelayed(this, 1000L)
        }
    }

    private val handler = Handler(Looper.getMainLooper())
    private var helper: CameraHelper? = null
    private var device: UsbDevice? = null
    private var surfaceTexture: SurfaceTexture? = null
    private var previewSize: Size? = null
    private var cameraOpen = false
    private var started = false

    private val callback = object : ICameraHelper.StateCallback {
        override fun onAttach(device: UsbDevice) {
            if (!isWebcam(device)) return
            if (this@UvcCameraController.device != null) return
            setStage("found ${describe(device)}, asking permission")
            this@UvcCameraController.device = device
            helper?.selectDevice(device) // asks for USB permission if needed
        }

        override fun onDeviceOpen(device: UsbDevice, isFirstOpen: Boolean) {
            val h = helper ?: return
            val size = pickSize(h.supportedSizeList)
            setStage("permission OK, opening at ${size?.let { "${it.width}x${it.height}" } ?: "default size"}")
            if (size != null) h.openCamera(size) else h.openCamera()
        }

        override fun onCameraOpen(device: UsbDevice) {
            val h = helper ?: return
            cameraOpen = true
            h.startPreview()
            previewSize = h.previewSize
            setStage("open, streaming ${previewSize?.width}x${previewSize?.height}")
            surfaceTexture?.let { h.addSurface(it, false) }
            applyFillTransform()
        }

        override fun onCameraClose(device: UsbDevice) {
            setStage("closed")
            cameraOpen = false
            surfaceTexture?.let { helper?.removeSurface(it) }
        }

        override fun onDeviceClose(device: UsbDevice) {
            setStage("connection closed")
        }

        override fun onDetach(device: UsbDevice) {
            if (device.deviceName != this@UvcCameraController.device?.deviceName) return
            setStage("unplugged, waiting")
            this@UvcCameraController.device = null
            cameraOpen = false
        }

        override fun onCancel(device: UsbDevice) {
            setStage("permission refused, asking again in 30s")
            retrySelect(device, 30_000L)
        }

        override fun onError(device: UsbDevice, e: CameraException) {
            Log.e(TAG, "Webcam error", e)
            setStage("error ${e.code}: ${e.message}, retrying")
            cameraOpen = false
            retrySelect(device, 3_000L)
        }
    }

    private val surfaceListener = object : TextureView.SurfaceTextureListener {
        override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
            surfaceTexture = surface
            if (cameraOpen) helper?.addSurface(surface, false)
            publishStatus()
            applyFillTransform()
        }

        override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
            applyFillTransform()
        }

        override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
            helper?.removeSurface(surface)
            surfaceTexture = null
            return true
        }

        override fun onSurfaceTextureUpdated(surface: SurfaceTexture) {
            frames++
        }
    }

    fun start() {
        if (started) return
        started = true
        textureView.surfaceTextureListener = surfaceListener
        if (textureView.isAvailable) surfaceTexture = textureView.surfaceTexture
        helper = CameraHelper().also { it.setStateCallback(callback) }
        setStage("waiting for webcam (plug it in)")
        handler.post(statusTicker)
    }

    fun stop() {
        started = false
        handler.removeCallbacksAndMessages(null)
        surfaceTexture?.let { helper?.removeSurface(it) }
        helper?.release()
        helper = null
        device = null
        cameraOpen = false
        _status.value = null
    }

    private fun retrySelect(device: UsbDevice, delayMs: Long) {
        handler.postDelayed({
            if (started && this.device?.deviceName == device.deviceName && !cameraOpen) {
                helper?.selectDevice(device)
            }
        }, delayMs)
    }

    /** Prefers 1280x720, then the largest 16:9 size up to 1920 wide, then the largest. */
    private fun pickSize(sizes: List<Size>?): Size? {
        if (sizes.isNullOrEmpty()) return null
        sizes.firstOrNull { it.width == 1280 && it.height == 720 }?.let { return it }
        val wide = sizes.filter { it.width <= 1920 && it.width * 9 == it.height * 16 }
        return (wide.ifEmpty { sizes.filter { it.width <= 1920 } }.ifEmpty { sizes })
            .maxByOrNull { it.width * it.height }
    }

    /** Scales the picture to cover the view and crops the overflow, like PreviewView's FILL_CENTER. */
    private fun applyFillTransform() {
        textureView.post {
            val size = previewSize ?: return@post
            val viewW = textureView.width.toFloat()
            val viewH = textureView.height.toFloat()
            if (viewW <= 0f || viewH <= 0f || size.width <= 0 || size.height <= 0) return@post
            // TextureView stretches the frame to the view; undo that, then scale to cover.
            val scale = maxOf(viewW / size.width, viewH / size.height)
            val sx = size.width * scale / viewW
            val sy = size.height * scale / viewH
            textureView.setTransform(Matrix().apply { setScale(sx, sy, viewW / 2f, viewH / 2f) })
        }
    }

    private fun isWebcam(device: UsbDevice): Boolean {
        if (device.deviceClass == UsbConstants.USB_CLASS_VIDEO) return true
        return (0 until device.interfaceCount).any {
            device.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_VIDEO
        }
    }

    private fun describe(device: UsbDevice) =
        "${device.productName ?: "unknown"} (${device.vendorId}:${device.productId})"
}
