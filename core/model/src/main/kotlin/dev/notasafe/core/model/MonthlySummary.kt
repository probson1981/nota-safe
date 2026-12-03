/**
 * Módulo `:core:model` — Cálculo de resumo mensal e distribuição por categoria.
 *
 * Agrega despesas de um mês em total geral e percentuais exatos para alimentar
 * os cards de resumo e o gráfico Donut desenhado em Compose `Canvas`.
 *
 * Conteúdo:
 * - [CategoryTotal]: soma e percentual de uma categoria no mês.
 * - [MonthlySummary]: consolidado mensal com total e lista ordenada por valor.
 * - [MonthlySummaryCalculator]: rotina pura de agregação mensal.
 */
package dev.notasafe.core.model

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Total gasto em uma categoria específica e sua fatia percentual no mês.
 *
 * @property category Categoria agregada.
 * @property amount Soma total em [BigDecimal] na categoria.
 * @property percentage Proporção percentual (`0f..100f`) em relação ao total do mês.
 */
data class CategoryTotal(
    val category: ExpenseCategory,
    val amount: BigDecimal,
    val percentage: Float,
)

/**
 * Consolidação financeira dos gastos filtrados em um mês.
 *
 * @property totalAmount Soma total de todas as despesas do mês.
 * @property categoryTotals Distribuição por categoria ordenada da maior para a menor.
 */
data class MonthlySummary(
    val totalAmount: BigDecimal = BigDecimal.ZERO,
    val categoryTotals: List<CategoryTotal> = emptyList(),
)

/**
 * Calculador stateless que agrega listas de [Expense] em um [MonthlySummary].
 */
object MonthlySummaryCalculator {

    /**
     * Calcula o total mensal e os percentuais por categoria mantendo precisão com [BigDecimal].
     *
     * @param expenses Lista de despesas pertencentes ao mês selecionado.
     * @return [MonthlySummary] consolidado e ordenado de forma decrescente por valor.
     */
    fun calculate(expenses: List<Expense>): MonthlySummary {
        if (expenses.isEmpty()) {
            return MonthlySummary()
        }

        val total = expenses.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.amount) }
        val grouped = expenses.groupBy { it.category }

        val categoryTotals = grouped.map { (category, items) ->
            val categorySum = items.fold(BigDecimal.ZERO) { acc, item -> acc.add(item.amount) }
            val percentage = if (total > BigDecimal.ZERO) {
                categorySum
                    .divide(total, ExpenseConstants.PERCENTAGE_DIVISION_SCALE, RoundingMode.HALF_UP)
                    .multiply(BigDecimal.valueOf(ExpenseConstants.PERCENTAGE_MULTIPLIER.toLong()))
                    .toFloat()
            } else {
                0f
            }
            CategoryTotal(
                category = category,
                amount = categorySum,
                percentage = percentage,
            )
        }.sortedByDescending { it.amount }

        return MonthlySummary(
            totalAmount = total,
            categoryTotals = categoryTotals,
        )
    }
}
