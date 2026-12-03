/**
 * Módulo `:feature:scanner` — Processador local de OCR com Google ML Kit On-Device.
 *
 * Executa reconhecimento de texto integralmente no aparelho, encaminha o resultado
 * para [ReceiptTextParser] e garante descarte imediato de fotos temporárias da câmera
 * para minimizar retenção de dados pessoais (LGPD).
 *
 * Conteúdo:
 * - [ReceiptOcrProcessor]: contrato para extração estruturada de cupons.
 * - [MlKitReceiptOcrProcessor]: implementação on-device apoiada no ML Kit Text Recognition.
 * - [ScannerModule]: módulo Hilt de vinculação da interface ao processador.
 */
package dev.notasafe.feature.scanner

import android.content.Context
import android.net.Uri
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.notasafe.core.model.ParsedReceipt
import dev.notasafe.core.model.ReceiptTextParser
import java.io.File
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Contrato de processamento óptico de cupons fiscais a partir de URI ou arquivo temporário.
 */
interface ReceiptOcrProcessor {

    /**
     * Executa o OCR sobre uma imagem selecionada da galeria pelo Photo Picker.
     *
     * @param imageUri URI concedida temporariamente pelo sistema operacional.
     * @return [Result] contendo [ParsedReceipt] estruturado ou a falha ocorrida.
     */
    suspend fun processUri(imageUri: Uri): Result<ParsedReceipt>

    /**
     * Executa o OCR sobre um arquivo temporário capturado pela câmera e o apaga ao finalizar.
     *
     * @param tempFile Arquivo temporário no diretório de cache privado do app.
     * @return [Result] contendo [ParsedReceipt] estruturado ou erro de leitura/reconhecimento.
     */
    suspend fun processTempFile(tempFile: File): Result<ParsedReceipt>
}

/**
 * Implementação on-device de [ReceiptOcrProcessor] usando ML Kit Text Recognition v2.
 *
 * @property context Contexto da aplicação utilizado para carregar a imagem de entrada.
 */
class MlKitReceiptOcrProcessor @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReceiptOcrProcessor {

    private val recognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }

    /**
     * Carrega a imagem a partir da [imageUri], reconhece o texto e aplica o parser heurístico.
     *
     * @param imageUri URI da imagem escolhida no Photo Picker.
     * @return [Result] com o cupom estruturado ou exceção capturada com segurança.
     */
    override suspend fun processUri(imageUri: Uri): Result<ParsedReceipt> =
        recognizeFromUri(imageUri)

    /**
     * Processa um arquivo temporário capturado pelo CameraX e garante sua remoção imediata
     * em bloco `finally` para não reter cópias de cupons no armazenamento.
     *
     * @param tempFile Arquivo temporário criado dentro do cache privado.
     * @return [Result] com o cupom estruturado ou erro ocorrido.
     */
    override suspend fun processTempFile(tempFile: File): Result<ParsedReceipt> =
        try {
            recognizeFromUri(Uri.fromFile(tempFile))
        } finally {
            if (tempFile.exists()) {
                tempFile.delete()
            }
        }

    /**
     * Realiza o reconhecimento de texto assíncrono no ML Kit convertendo o callback em corrotina.
     *
     * @param uri URI local da imagem a analisar.
     * @return [Result] contendo [ParsedReceipt] ou erro esperado de leitura/OCR.
     */
    private suspend fun recognizeFromUri(uri: Uri): Result<ParsedReceipt> = try {
        val inputImage = InputImage.fromFilePath(context, uri)
        val rawText = suspendCancellableCoroutine<String> { continuation ->
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    if (continuation.isActive) {
                        continuation.resume(visionText.text)
                    }
                }
                .addOnFailureListener { exception ->
                    if (continuation.isActive) {
                        continuation.resumeWith(Result.failure(exception))
                    }
                }
        }
        if (rawText.isBlank()) {
            Result.failure(IllegalStateException("Nenhum texto legível foi encontrado na imagem."))
        } else {
            Result.success(ReceiptTextParser.parse(rawText))
        }
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (ioException: IOException) {
        Result.failure(ioException)
    } catch (illegalState: IllegalStateException) {
        Result.failure(illegalState)
    }
}

/**
 * Módulo Hilt que registra [MlKitReceiptOcrProcessor] como provedor de OCR do aplicativo.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ScannerModule {

    /**
     * Vincula [MlKitReceiptOcrProcessor] ao contrato [ReceiptOcrProcessor].
     *
     * @param implementation Implementação on-device injetada pelo Hilt.
     * @return Contrato [ReceiptOcrProcessor].
     */
    @Binds
    @Singleton
    abstract fun bindReceiptOcrProcessor(
        implementation: MlKitReceiptOcrProcessor,
    ): ReceiptOcrProcessor
}
