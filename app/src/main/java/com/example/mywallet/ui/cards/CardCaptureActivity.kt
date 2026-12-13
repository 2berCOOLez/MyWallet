package com.example.mywallet.ui.cards

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Size
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.*
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.mywallet.ui.theme.MyWalletTheme
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.core.TorchState
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.mywallet.R
import com.example.mywallet.code.CardPhotoScanner
import com.example.mywallet.code.combineCardSides
import com.example.mywallet.data.CardPhotoStorage
import com.example.mywallet.withWalletLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.Executors

class CardCaptureActivity : ComponentActivity() {
    private var frontUri: String? = null
    private var backUri: String? = null
    private var delivered = false
    private var busy by mutableStateOf(false)
    private var isFront by mutableStateOf(true)
    private var cameraReady by mutableStateOf(false)
    private var processingPhotos by mutableStateOf(false)
    private var controlsEnabled by mutableStateOf(true)
    private var hasTorch by mutableStateOf(false)
    private var torchOn by mutableStateOf(false)
    private var errorMessage by mutableStateOf<Int?>(null)
    private var canRetry by mutableStateOf(false)
    private lateinit var previewView: PreviewView
    private var provider: ProcessCameraProvider? = null
    private var preview: Preview? = null
    private var imageCapture: ImageCapture? = null
    private var camera: Camera? = null
    private val ownedFiles = mutableSetOf<String>()
    private val fileExecutor = Executors.newSingleThreadExecutor()
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else showError(R.string.camera_permission_denied, retry = true)
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.withWalletLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        frontUri = savedInstanceState?.getString("front")
        backUri = savedInstanceState?.getString("back")
        ownedFiles.addAll(savedInstanceState?.getStringArrayList("owned").orEmpty())
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        previewView = PreviewView(this).apply {
            id = R.id.capture_camera_preview
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goBack()
        })
        setContent {
            MyWalletTheme {
                WalletCameraScreen(
                    step = getString(if (isFront) R.string.capture_step_front else R.string.capture_step_back),
                    heading = getString(if (processingPhotos) R.string.capture_processing else if (isFront) R.string.card_front else R.string.card_back),
                    instructions = getString(if (processingPhotos) R.string.capture_processing_hint else if (isFront) R.string.capture_front_hint else R.string.capture_back_hint),
                    backLabel = getString(R.string.scanner_back), manualLabel = getString(R.string.scanner_manual),
                    torchLabel = getString(if (torchOn) R.string.scanner_torch_off else R.string.scanner_torch_on),
                    torchAvailable = hasTorch, controlsEnabled = controlsEnabled,
                    primaryLabel = getString(if (isFront) R.string.capture_take_front else R.string.capture_take_back),
                    primaryEnabled = cameraReady, onPrimary = ::takeSide, onBack = ::goBack,
                    onManual = { returnDraft(CardCaptureResult(frontUri, backUri, manualEntry = true)) },
                    onTorch = { camera?.let { it.cameraControl.enableTorch(!torchOn) } },
                    processing = processingPhotos, error = errorMessage?.let { getString(it) },
                    retryLabel = if (canRetry) getString(R.string.retry) else null, onRetry = ::requestCamera,
                    preview = { AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize()) }
                )
            }
        }
        updateStep()
        if (frontUri != null && backUri != null) processPhotos() else requestCamera()
    }

    private fun requestCamera() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) startCamera()
        else permission.launch(Manifest.permission.CAMERA)
    }

    private fun startCamera() {
        val future = ProcessCameraProvider.getInstance(this)
        future.addListener({
            if (isDestroyed || isFinishing || busy) return@addListener
            try {
                val activeProvider = future.get()
                provider = activeProvider
                unbindCamera()
                val view = previewView
                val newPreview = Preview.Builder().build().also { it.surfaceProvider = view.surfaceProvider }
                val capture = ImageCapture.Builder()
                    .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                    .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
                        ResolutionStrategy(Size(1600, 1200), ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER)
                    ).build()).build()
                preview = newPreview
                imageCapture = capture
                val selector = if (activeProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                    CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                camera = activeProvider.bindToLifecycle(this, selector, newPreview, capture)
                canRetry = false
                errorMessage = null
                cameraReady = true
                hasTorch = camera?.cameraInfo?.hasFlashUnit() == true
                camera?.cameraInfo?.torchState?.observe(this) { state -> torchOn = state == TorchState.ON }

            } catch (_: Exception) { showError(R.string.camera_open_failed, retry = true) }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun takeSide() {
        val capture = imageCapture ?: return
        if (busy) return
        busy = true
        updateControlsEnabled(false)
        lifecycleScope.launch {
            try {
                val file = withContext(Dispatchers.IO) {
                    val directory = File(filesDir, "card_photos").apply { check(isDirectory || mkdirs()) }
                    File(directory, "capture_${UUID.randomUUID()}.jpg")
                }
                val value = Uri.fromFile(file).toString()
                ownedFiles += value
                capture.targetRotation = previewView.display?.rotation ?: android.view.Surface.ROTATION_0
                capture.takePicture(ImageCapture.OutputFileOptions.Builder(file).build(), ContextCompat.getMainExecutor(this@CardCaptureActivity),
                    object : ImageCapture.OnImageSavedCallback {
                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                            if (isDestroyed || isFinishing) {
                                if (isFinishing) file.delete()
                                return
                            }
                            busy = false
                            if (frontUri == null) {
                                frontUri = value
                                updateStep()
                                updateControlsEnabled(true)
                            } else {
                                backUri = value
                                processPhotos()
                            }
                        }
                        override fun onError(exception: ImageCaptureException) {
                            file.delete()
                            if (!isDestroyed && !isFinishing) {
                                busy = false
                                updateControlsEnabled(true)
                                showError(R.string.capture_photo_failed)
                            }
                        }
                    })
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                busy = false
                updateControlsEnabled(true)
                showError(R.string.capture_photo_failed)
            }
        }
    }

    private fun processPhotos() {
        val front = frontUri ?: return
        val back = backUri ?: return
        busy = true
        updateControlsEnabled(false)
        processingPhotos = true
        unbindCamera()
        lifecycleScope.launch {
            val recognition = withContext(Dispatchers.IO) {
                val first = runCatching { CardPhotoScanner.recognize(this@CardCaptureActivity, Uri.parse(front)) }.getOrNull()
                ensureActive()
                val second = runCatching { CardPhotoScanner.recognize(this@CardCaptureActivity, Uri.parse(back)) }.getOrNull()
                ensureActive()
                combineCardSides(first, second)
            }
            returnDraft(CardCaptureResult(front, back, recognition.storeName, recognition.codes))
        }
    }

    private fun updateStep() {
        isFront = frontUri == null
        errorMessage = null
    }

    private fun goBack() {
        if (frontUri != null && backUri == null && !busy) {
            val discarded = frontUri
            frontUri = null
            discarded?.let { value -> fileExecutor.execute { CardPhotoStorage.discardDraft(this, listOf(value)) } }
            updateStep()
        } else finish()
    }

    private fun updateControlsEnabled(enabled: Boolean) { controlsEnabled = enabled }

    private fun showError(message: Int, retry: Boolean = false) {
        errorMessage = message
        canRetry = retry
        if (retry) cameraReady = false
    }

    private fun unbindCamera() {
        preview?.let { provider?.unbind(it) }
        imageCapture?.let { provider?.unbind(it) }
        preview = null
        imageCapture = null
        camera = null
    }

    private fun returnDraft(result: CardCaptureResult) {
        delivered = true
        val abandoned = ownedFiles - listOfNotNull(result.frontPhotoUri, result.backPhotoUri).toSet()
        if (abandoned.isNotEmpty()) fileExecutor.execute { CardPhotoStorage.discardDraft(applicationContext, abandoned.toList()) }
        setResult(RESULT_OK, result.toIntent())
        finish()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putString("front", frontUri)
        outState.putString("back", backUri)
        outState.putStringArrayList("owned", ArrayList(ownedFiles))
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        unbindCamera()
        if (isFinishing && !delivered) {
            val abandoned = ownedFiles.toList()
            fileExecutor.execute { CardPhotoStorage.discardDraft(applicationContext, abandoned) }
        }
        fileExecutor.shutdown()
        super.onDestroy()
    }
}
