/**
 * Módulo `:core:model` — Categorias de despesas pessoais suportadas pelo NotaSafe.
 *
 * Define os grupos de classificação usados nos filtros, no gráfico Donut e na
 * sugestão automática pós-OCR.
 *
 * Conteúdo:
 * - [ExpenseCategory]: enumeração das categorias com rótulos em Português.
 */
package dev.notasafe.core.model

/**
 * Categorias disponíveis para organização e resumo mensal dos gastos.
 *
 * @property label Nome amigável exibido na interface do aplicativo.
 */
enum class ExpenseCategory(val label: String) {
    MARKET(label = "Mercado"),
    PHARMACY(label = "Farmácia"),
    FOOD(label = "Alimentação"),
    TRANSPORT(label = "Transporte"),
    BILLS(label = "Contas"),
    OTHER(label = "Outros"),
}
