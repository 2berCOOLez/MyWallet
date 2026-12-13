package com.example.mywallet.ui.cards

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.example.mywallet.R
import com.example.mywallet.code.MlKitCardCodes
import com.example.mywallet.code.CardCodeFallback
import com.example.mywallet.code.ScannedCardCode
import com.example.mywallet.withWalletLanguage
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

class CardScannerActivity : ComponentActivity() {
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val scanner = MlKitCardCodes.newScanner()
    private var cameraProvider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null
    private var camera: Camera? = null
    private var previousCode: ScannedCardCode? = null
    private var matchingFrames = 0
    private var fallbackFrames = 0
    private var torchEnabled by mutableStateOf(false)
    private var hasTorch by mutableStateOf(false)
    private var statusMessage by mutableIntStateOf(R.string.scanner_hint)
    private lateinit var previewView: PreviewView
    @Volatile private var processing = false
    @Volatile private var destroyed = false
    private val permission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startCamera() else {
            setResult(RESULT_CANCELED, Intent().putExtra("MISSING_CAMERA_PERMISSION", true))
            finish()
        }
    }

    override fun attachBaseContext(newBase: Context) = super.attachBaseContext(newBase.withWalletLanguage())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT))
        previewView = PreviewView(this).apply {
            id = R.id.scanner_camera_preview
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        setContent {
            MyWalletTheme {
                WalletCameraScreen(
                    step = getString(R.string.scanner_title), heading = getString(R.string.scanner_heading),
                    instructions = getString(R.string.scanner_subtitle), backLabel = getString(R.string.scanner_back),
                    manualLabel = getString(R.string.scanner_manual),
                    torchLabel = getString(if (torchEnabled) R.string.scanner_torch_off else R.string.scanner_torch_on),
                    torchAvailable = hasTorch, controlsEnabled = true, onBack = ::finish,
                    onManual = { returnAction(MANUAL_ENTRY) },
                    onTorch = { camera?.let { it.cameraControl.enableTorch(!torchEnabled) } },
                    galleryLabel = if (intent.getBooleanExtra(ALLOW_GALLERY, true)) getString(R.string.scanner_gallery) else null, onGallery = { returnAction(SELECT_GALLERY) },
                    status = getString(statusMessage),
                    preview = { AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize()) }
                )
            }
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else permission.launch(Manifest.permission.CAMERA)
    }

    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    private fun startCamera() {
        val mainExecutor = ContextCompat.getMainExecutor(this)
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            if (destroyed || isFinishing) return@addListener
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analyzer = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .setResolutionSelector(ResolutionSelector.Builder().setResolutionStrategy(
                        ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER)
                    ).build()).build()
                analysis = analyzer
                analyzer.setAnalyzer(cameraExecutor) { proxy ->
                    val mediaImage = proxy.image
                    if (destroyed || isFinishing || mediaImage == null) {
                        proxy.close()
                    } else {
                        processing = true
                        try {
                            scanner.process(InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees))
                                .addOnCompleteListener(mainExecutor) { task ->
                                    val codes = if (task.isSuccessful) MlKitCardCodes.read(task.result) else emptyList()

                                    fallbackFrames++
                                    val retry = task.isSuccessful && codes.isEmpty() &&
                                        (fallbackFrames % 6 == 0 || previousCode != null)
                                    if (!destroyed && !isFinishing && retry) {
                                        cameraExecutor.execute {
                                            val recovered = runCatching { CardCodeFallback.scan(mediaImage) }.getOrDefault(emptyList())
                                            mainExecutor.execute { completeFrame(proxy, recovered, failed = false) }
                                        }
                                    } else completeFrame(proxy, codes, failed = !task.isSuccessful)
                                }
                        } catch (_: Exception) {
                            proxy.close()
                            processing = false
                            mainExecutor.execute { if (!destroyed) showStatus(R.string.scanner_read_failed) }
                        }
                    }
                }
                val selector = if (provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA))
                    CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                camera = provider.bindToLifecycle(this, selector, preview, analyzer)
                hasTorch = camera?.cameraInfo?.hasFlashUnit() == true
                camera?.cameraInfo?.torchState?.observe(this) { state ->
                    torchEnabled = state == androidx.camera.core.TorchState.ON
                }

            } catch (_: Exception) {
                showStatus(R.string.camera_open_failed)
            }
        }, mainExecutor)
    }

    private fun completeFrame(proxy: ImageProxy, codes: List<ScannedCardCode>, failed: Boolean) {
        try {
            if (!destroyed && !isFinishing && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                if (!failed) acceptCodes(codes) else {
                    previousCode = null
                    matchingFrames = 0
                    showStatus(R.string.scanner_read_failed)
                }
            }
        } finally {
            proxy.close()
            processing = false
            if (destroyed) scanner.close()
        }
    }

    private fun acceptCodes(codes: List<ScannedCardCode>) {
        val code = codes.singleOrNull()
        if (code == null) {
            previousCode = null
            matchingFrames = 0
            showStatus(if (codes.size > 1) R.string.multiple_codes_live else R.string.scanner_hint)
            return
        }
        matchingFrames = if (previousCode == code) matchingFrames + 1 else 1
        previousCode = code
        if (matchingFrames >= 3) {
            setResult(RESULT_OK, Intent().putExtra("SCAN_RESULT", code.value)
                .putExtra("SCAN_RESULT_FORMAT", code.format.barcodeFormat.name))
            finish()
        }
    }

    private fun showStatus(message: Int) { statusMessage = message }

    private fun returnAction(extra: String) {
        setResult(RESULT_CANCELED, Intent().putExtra(extra, true))
        finish()
    }

    override fun onStop() {
        previousCode = null
        matchingFrames = 0
        super.onStop()
    }

    override fun onDestroy() {
        destroyed = true
        analysis?.clearAnalyzer()
        cameraProvider?.let { provider -> analysis?.let { provider.unbind(it) } }
        camera = null
        if (!processing) scanner.close()
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val ALLOW_GALLERY = "com.example.mywallet.ALLOW_GALLERY"
        const val MANUAL_ENTRY = "com.example.mywallet.MANUAL_ENTRY"
        const val SELECT_GALLERY = "com.example.mywallet.SELECT_GALLERY"
    }
}
