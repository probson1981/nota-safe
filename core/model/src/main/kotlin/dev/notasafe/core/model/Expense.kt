/**
 * Módulo `:core:model` — Entidade principal de despesa pessoal e modelos auxiliares.
 *
 * Representa uma despesa financeira utilizando [BigDecimal] para exatidão monetária,
 * além de modelos imutáveis para resultado de OCR e preferências de segurança.
 *
 * Conteúdo:
 * - [Expense]: lançamento financeiro pessoal com vencimento opcional.
 * - [ParsedReceipt]: campos extraídos de um cupom fiscal pelo parser OCR.
 * - [SecurityPreferencesState]: estado das preferências de privacidade e proteção.
 */
package dev.notasafe.core.model

import java.math.BigDecimal

/**
 * Representa uma despesa pessoal armazenada exclusivamente no dispositivo.
 *
 * @property id Identificador único no banco local (`0L` para novo registro).
 * @property merchant Nome do estabelecimento ou descrição principal do gasto.
 * @property amount Valor monetário exato em [BigDecimal].
 * @property category Categoria atribuída ao gasto.
 * @property dateEpochMillis Data do gasto em milissegundos Unix.
 * @property dueDateEpochMillis Data opcional de vencimento para contas a pagar.
 * @property isPaid Indica se o gasto já foi quitado (`false` quando há vencimento pendente).
 * @property notes Observações opcionais digitadas pelo usuário.
 */
data class Expense(
    val id: Long = 0L,
    val merchant: String,
    val amount: BigDecimal,
    val category: ExpenseCategory,
    val dateEpochMillis: Long,
    val dueDateEpochMillis: Long? = null,
    val isPaid: Boolean = true,
    val notes: String = "",
)

/**
 * Resultado estruturado extraído a partir do texto bruto reconhecido pelo ML Kit OCR.
 *
 * @property merchant Nome provável do estabelecimento identificado no cabeçalho da nota.
 * @property totalAmount Valor total identificado em [BigDecimal], se encontrado.
 * @property dateIso Data da compra normalizada no padrão `yyyy-MM-dd`, se encontrada.
 * @property suggestedCategory Categoria sugerida por heurística de palavras-chave.
 * @property rawText Texto integral reconhecido pelo OCR para referência eventual.
 */
data class ParsedReceipt(
    val merchant: String?,
    val totalAmount: BigDecimal?,
    val dateIso: String?,
    val suggestedCategory: ExpenseCategory,
    val rawText: String,
)

/**
 * Preferências de segurança configuráveis pelo usuário no diálogo de Privacidade.
 *
 * @property isBiometricLockEnabled Indica se o app exige biometria/PIN ao abrir.
 * @property isScreenProtectionEnabled Indica se `FLAG_SECURE` bloqueia capturas e miniaturas.
 */
data class SecurityPreferencesState(
    val isBiometricLockEnabled: Boolean = false,
    val isScreenProtectionEnabled: Boolean = true,
)
