/**
 * Módulo `:feature:scanner` — Contrato UDF e ViewModel da tela de escaneamento OCR.
 *
 * Coordena o estado de processamento da imagem capturada via CameraX ou Photo Picker
 * até a entrega do [ParsedReceipt] para a tela de revisão de despesa.
 *
 * Conteúdo:
 * - [ReceiptScannerUiState]: estado único da tela do scanner.
 * - [ReceiptScannerEvent]: ações disparadas pela câmera ou seletor de galeria.
 * - [ReceiptScannerViewModel]: gerenciador UDF que invoca [ReceiptOcrProcessor].
 */
package dev.notasafe.feature.scanner

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.notasafe.core.model.ParsedReceipt
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val DEFAULT_OCR_ERROR_MESSAGE: String =
    "Não foi possível ler o cupom. Tente enquadrar melhor ou preencher manualmente."

/**
 * Estado imutável observado pela interface do scanner de cupons.
 *
 * @property isProcessing Verdadeiro enquanto o ML Kit analisa a imagem.
 * @property errorMessage Mensagem amigável caso o reconhecimento falhe.
 * @property parsedReceipt Resultado estruturado pronto para navegação ao formulário.
 */
data class ReceiptScannerUiState(
    val isProcessing: Boolean = false,
    val errorMessage: String? = null,
    val parsedReceipt: ParsedReceipt? = null,
)

/**
 * Eventos discretos disparados pela tela de scanner para o [ReceiptScannerViewModel].
 */
sealed interface ReceiptScannerEvent {
    /** Dispara OCR sobre o arquivo temporário capturado pela CameraX. */
    data class PhotoFileCaptured(val file: File) : ReceiptScannerEvent

    /** Dispara OCR sobre uma imagem selecionada via Android Photo Picker. */
    data class GalleryImageSelected(val uri: Uri) : ReceiptScannerEvent

    /** Informa falha capturada durante operação da câmera. */
    data class CameraCaptureFailed(val message: String) : ReceiptScannerEvent

    /** Limpa a mensagem de erro atual. */
    data object ErrorDismissed : ReceiptScannerEvent

    /** Marca o [ParsedReceipt] como consumido após a navegação para evitar reabertura. */
    data object ResultConsumed : ReceiptScannerEvent
}

/**
 * ViewModel responsável por executar o OCR em corrotina e expor [ReceiptScannerUiState].
 *
 * @property ocrProcessor Processador on-device que converte a imagem em [ParsedReceipt].
 */
@HiltViewModel
class ReceiptScannerViewModel @Inject constructor(
    private val ocrProcessor: ReceiptOcrProcessor,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReceiptScannerUiState())

    /**
     * Fluxo de estado observado pela tela do scanner.
     */
    val uiState: StateFlow<ReceiptScannerUiState> = _uiState.asStateFlow()

    /**
     * Processa os eventos enviados pela câmera, Photo Picker ou controles da tela.
     *
     * @param event Evento disparado pela interface.
     * @return Sem retorno.
     */
    fun onEvent(event: ReceiptScannerEvent) {
        when (event) {
            is ReceiptScannerEvent.PhotoFileCaptured -> {
                runOcr { ocrProcessor.processTempFile(event.file) }
            }
            is ReceiptScannerEvent.GalleryImageSelected -> {
                runOcr { ocrProcessor.processUri(event.uri) }
            }
            is ReceiptScannerEvent.CameraCaptureFailed -> {
                _uiState.update {
                    it.copy(isProcessing = false, errorMessage = event.message)
                }
            }
            ReceiptScannerEvent.ErrorDismissed -> {
                _uiState.update { it.copy(errorMessage = null) }
            }
            ReceiptScannerEvent.ResultConsumed -> {
                _uiState.update { it.copy(parsedReceipt = null) }
            }
        }
    }

    /**
     * Executa o reconhecimento em segundo plano atualizando os estados de processamento e erro.
     *
     * @param action Rotina suspensa que devolve um [Result] de [ParsedReceipt].
     * @return Sem retorno.
     */
    private fun runOcr(action: suspend () -> Result<ParsedReceipt>) {
        if (_uiState.value.isProcessing) {
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessing = true, errorMessage = null) }
            val result = action()
            _uiState.update { current ->
                result.fold(
                    onSuccess = { parsed ->
                        current.copy(isProcessing = false, parsedReceipt = parsed)
                    },
                    onFailure = { error ->
                        current.copy(
                            isProcessing = false,
                            errorMessage = error.message ?: DEFAULT_OCR_ERROR_MESSAGE,
                        )
                    },
                )
            }
        }
    }
}
