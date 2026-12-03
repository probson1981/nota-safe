/**
 * Módulo `:app` — Definição das rotas type-safe do Navigation Compose no NotaSafe.
 *
 * Centraliza os destinos da aplicação com serialização tipada para evitar strings soltas.
 *
 * Conteúdo:
 * - [ExpensesRoute]: rota inicial do dashboard mensal de gastos.
 * - [ScannerRoute]: rota de captura CameraX / Photo Picker e leitura OCR.
 * - [ExpenseFormRoute]: rota do formulário de revisão OCR, cadastro manual ou edição.
 */
package dev.notasafe.navigation

import kotlinx.serialization.Serializable

/**
 * Destino inicial exibindo o resumo mensal em Donut e a lista de gastos.
 */
@Serializable
data object ExpensesRoute

/**
 * Destino da tela de escaneamento de notas fiscais (CameraX + ML Kit).
 */
@Serializable
data object ScannerRoute

/**
 * Destino do formulário de despesa com suporte a edição e pré-preenchimento pós-OCR.
 *
 * @property expenseId Identificador existente quando aberto para edição (`0L` para novo).
 * @property prefillMerchant Estabelecimento extraído pelo OCR.
 * @property prefillAmount Valor monetário extraído pelo OCR em formato textual.
 * @property prefillDateIso Data ISO extraída pelo OCR (`yyyy-MM-dd`).
 * @property prefillCategoryName Categoria sugerida pelo parser OCR.
 * @property fromOcr Verdadeiro quando o usuário acabou de escanear uma nota.
 */
@Serializable
data class ExpenseFormRoute(
    val expenseId: Long = 0L,
    val prefillMerchant: String? = null,
    val prefillAmount: String? = null,
    val prefillDateIso: String? = null,
    val prefillCategoryName: String? = null,
    val fromOcr: Boolean = false,
)
