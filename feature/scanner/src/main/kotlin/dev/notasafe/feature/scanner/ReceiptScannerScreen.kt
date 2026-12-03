/**
 * Módulo `:feature:scanner` — Tela completa de escaneamento de notas fiscais (OCR).
 *
 * Gerencia permissão de câmera com justificativa clara, integra o preview CameraX
 * e oferece acesso direto ao Android Photo Picker para selecionar fotos da galeria
 * sem exigir permissão de armazenamento (ideal também para testes em emuladores).
 *
 * Conteúdo:
 * - [ReceiptScannerScreen]: ponto de entrada conectado ao [ReceiptScannerViewModel].
 */
package dev.notasafe.feature.scanner

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.notasafe.core.model.ParsedReceipt

private val SCREEN_PADDING = 16.dp
private val SECTION_SPACING = 12.dp
private val BUTTON_SPACING = 8.dp
private val OVERLAY_CARD_CORNER = 16.dp
private const val PROCESSING_OVERLAY_ALPHA: Float = 0.65f
private const val PACKAGE_URI_SCHEME: String = "package"

/**
 * Tela de escaneamento que captura cupom por CameraX ou Photo Picker e retorna [ParsedReceipt].
 *
 * @param onBackClick Callback acionado ao voltar para o dashboard de despesas.
 * @param onReceiptParsed Callback disparado assim que o OCR conclui a extração com sucesso.
 * @param modifier Modificador Compose opcional.
 * @param viewModel Instância de [ReceiptScannerViewModel] gerenciada pelo Hilt.
 * @return Sem retorno (componente visual Composable).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptScannerScreen(
    onBackClick: () -> Unit,
    onReceiptParsed: (ParsedReceipt) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReceiptScannerViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED,
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { selectedUri ->
        if (selectedUri != null) {
            viewModel.onEvent(ReceiptScannerEvent.GalleryImageSelected(selectedUri))
        }
    }

    LaunchedEffect(uiState.parsedReceipt) {
        val parsed = uiState.parsedReceipt
        if (parsed != null) {
            viewModel.onEvent(ReceiptScannerEvent.ResultConsumed)
            onReceiptParsed(parsed)
        }
    }

    LaunchedEffect(uiState.errorMessage) {
        val message = uiState.errorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            viewModel.onEvent(ReceiptScannerEvent.ErrorDismissed)
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("Escanear Nota Fiscal", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    if (hasCameraPermission) {
                        CameraPreviewBox(
                            isProcessing = uiState.isProcessing,
                            onImageCaptured = { tempFile ->
                                viewModel.onEvent(ReceiptScannerEvent.PhotoFileCaptured(tempFile))
                            },
                            onCaptureError = { message ->
                                viewModel.onEvent(ReceiptScannerEvent.CameraCaptureFailed(message))
                            },
                        )
                    } else {
                        CameraPermissionRationale(
                            onRequestPermission = {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                            onOpenSettings = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.fromParts(PACKAGE_URI_SCHEME, context.packageName, null)
                                }
                                context.startActivity(intent)
                            },
                        )
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    tonalElevation = SECTION_SPACING,
                ) {
                    Column(
                        modifier = Modifier.padding(SCREEN_PADDING),
                        verticalArrangement = Arrangement.spacedBy(BUTTON_SPACING),
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                            enabled = !uiState.isProcessing,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.padding(end = BUTTON_SPACING),
                            )
                            Text("Escolher foto da Galeria")
                        }
                        Text(
                            text = "Processamento 100% local via ML Kit. Fotos da câmera são " +
                                "descartadas imediatamente após a leitura.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            if (uiState.isProcessing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = PROCESSING_OVERLAY_ALPHA)),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(OVERLAY_CARD_CORNER),
                        color = MaterialTheme.colorScheme.surface,
                    ) {
                        Column(
                            modifier = Modifier.padding(SCREEN_PADDING),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
                        ) {
                            CircularProgressIndicator()
                            Text("Lendo cupom no dispositivo...")
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exibe explicação transparente quando a permissão de câmera ainda não foi concedida.
 *
 * @param onRequestPermission Callback que dispara a solicitação nativa de permissão.
 * @param onOpenSettings Callback para abrir as configurações do app caso negada permanentemente.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
private fun CameraPermissionRationale(
    onRequestPermission: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(SCREEN_PADDING),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(SECTION_SPACING, Alignment.CenterVertically),
    ) {
        Text(
            text = "Permissão de câmera necessária para fotografar notas fiscais",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Você também pode usar o botão abaixo para selecionar uma foto já salva na galeria " +
                "sem conceder permissão de câmera.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(onClick = onRequestPermission) {
            Text("Permitir câmera")
        }
        OutlinedButton(onClick = onOpenSettings) {
            Text("Abrir Configurações")
        }
    }
}
