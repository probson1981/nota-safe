/**
 * Módulo `:feature:scanner` — Componente visual da pré-visualização CameraX.
 *
 * Integra `PreviewView` e `ImageCapture` ao ciclo de vida do Compose, exibindo
 * uma moldura guia para enquadramento de cupons fiscais e capturando fotos em
 * arquivo temporário no diretório de cache privado do aplicativo.
 *
 * Conteúdo:
 * - [CameraPreviewBox]: pré-visualização ao vivo com botão de captura.
 * - [createTempReceiptFile]: cria arquivo temporário seguro dentro de `cacheDir`.
 */
package dev.notasafe.feature.scanner

import android.content.Context
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.io.File

private val GUIDE_FRAME_HEIGHT = 280.dp
private val GUIDE_FRAME_PADDING = 28.dp
private val GUIDE_BORDER_WIDTH = 2.dp
private val GUIDE_CORNER_RADIUS = 18.dp
private val CAPTURE_BUTTON_MARGIN = 20.dp
private const val GUIDE_BORDER_ALPHA: Float = 0.85f
private const val TEMP_FILE_PREFIX: String = "receipt_scan_"
private const val TEMP_FILE_SUFFIX: String = ".jpg"

/**
 * Renderiza o preview ao vivo da câmera traseira via CameraX com moldura guia e botão de foto.
 *
 * @param isProcessing Bloqueia novas capturas enquanto o OCR anterior estiver em andamento.
 * @param onImageCaptured Callback acionado quando a foto temporária é gravada com sucesso.
 * @param onCaptureError Callback acionado se houver falha ao inicializar ou capturar com a câmera.
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun CameraPreviewBox(
    isProcessing: Boolean,
    onImageCaptured: (File) -> Unit,
    onCaptureError: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(context) }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    DisposableEffect(lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        val executor = ContextCompat.getMainExecutor(context)

        cameraProviderFuture.addListener(
            {
                runCatching {
                    val cameraProvider = cameraProviderFuture.get()
                    val preview = Preview.Builder().build().apply {
                        surfaceProvider = previewView.surfaceProvider
                    }
                    cameraProvider.unbindAll()
                    cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        imageCapture,
                    )
                }.onFailure { error ->
                    onCaptureError(error.message ?: "Câmera indisponível neste dispositivo.")
                }
            },
            executor,
        )

        onDispose {
            runCatching {
                if (cameraProviderFuture.isDone) {
                    cameraProviderFuture.get().unbindAll()
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .padding(horizontal = GUIDE_FRAME_PADDING)
                .height(GUIDE_FRAME_HEIGHT)
                .border(
                    width = GUIDE_BORDER_WIDTH,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = GUIDE_BORDER_ALPHA),
                    shape = RoundedCornerShape(GUIDE_CORNER_RADIUS),
                ),
        )

        FloatingActionButton(
            onClick = {
                if (!isProcessing) {
                    capturePhotoToCache(
                        context = context,
                        imageCapture = imageCapture,
                        onImageCaptured = onImageCaptured,
                        onCaptureError = onCaptureError,
                    )
                }
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = CAPTURE_BUTTON_MARGIN),
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = "Capturar foto da nota",
            )
        }
    }
}

/**
 * Executa a captura de imagem com CameraX gravando em arquivo temporário dentro do cache privado.
 *
 * @param context Contexto usado para resolver o executor principal e o `cacheDir`.
 * @param imageCapture Caso de uso `ImageCapture` vinculado à câmera ativa.
 * @param onImageCaptured Callback chamado com o arquivo gravado após captura bem-sucedida.
 * @param onCaptureError Callback chamado em erro de captura.
 * @return Sem retorno.
 */
private fun capturePhotoToCache(
    context: Context,
    imageCapture: ImageCapture,
    onImageCaptured: (File) -> Unit,
    onCaptureError: (String) -> Unit,
) {
    val tempFile = createTempReceiptFile(context)
    val outputOptions = ImageCapture.OutputFileOptions.Builder(tempFile).build()
    imageCapture.takePicture(
        outputOptions,
        ContextCompat.getMainExecutor(context),
        object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                onImageCaptured(tempFile)
            }

            override fun onError(exception: ImageCaptureException) {
                tempFile.delete()
                onCaptureError(exception.message ?: "Falha ao capturar foto.")
            }
        },
    )
}

/**
 * Cria um arquivo temporário único no diretório de cache privado para leitura OCR imediata.
 *
 * @param context Contexto da aplicação.
 * @return Referência [File] dentro de `context.cacheDir`.
 */
private fun createTempReceiptFile(context: Context): File =
    File.createTempFile(TEMP_FILE_PREFIX, TEMP_FILE_SUFFIX, context.cacheDir)
