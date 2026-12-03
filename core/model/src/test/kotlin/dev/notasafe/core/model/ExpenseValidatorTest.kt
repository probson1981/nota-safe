/**
 * Testes `:core:model` — Suíte unitária de validação em [ExpenseValidator] e [MonthlySummaryCalculator].
 *
 * Verifica sanitização contra caracteres de controle, limites monetários e cálculo
 * exato de distribuição percentual por categoria.
 *
 * Conteúdo:
 * - [ExpenseValidatorTest]: testes JVM puros para regras de validação e resumo mensal.
 */
package dev.notasafe.core.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Testes unitários para [ExpenseValidator] e [MonthlySummaryCalculator].
 */
class ExpenseValidatorTest {

    /**
     * Garante remoção de caracteres de controle ISO e truncamento ao limite máximo do estabelecimento.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `sanitizeMerchant removes control characters and enforces max length`() {
        val raw = "Mercado\u0000 Central\n"
        assertEquals("Mercado Central", ExpenseValidator.sanitizeMerchant(raw))

        val oversized = "X".repeat(ExpenseConstants.MAX_MERCHANT_LENGTH + 20)
        assertEquals(
            ExpenseConstants.MAX_MERCHANT_LENGTH,
            ExpenseValidator.sanitizeMerchant(oversized).length,
        )
    }

    /**
     * Garante parse seguro com vírgula/ponto e rejeição de valores negativos, zero ou excessivos.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parseValidAmount handles brazilian format and rejects out of bounds values`() {
        assertEquals(BigDecimal("1250.50"), ExpenseValidator.parseValidAmount("1.250,50"))
        assertEquals(BigDecimal("99.90"), ExpenseValidator.parseValidAmount("99,9"))
        assertNull(ExpenseValidator.parseValidAmount("0"))
        assertNull(ExpenseValidator.parseValidAmount("-15.00"))
        assertNull(ExpenseValidator.parseValidAmount("99999999.00"))
        assertNull(ExpenseValidator.parseValidAmount("abc"))
    }

    /**
     * Garante cálculo correto de soma total e percentuais por categoria no mês.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `monthly summary calculates totals and sorts categories descending`() {
        val expenses = listOf(
            Expense(
                id = 1L,
                merchant = "Mercado",
                amount = BigDecimal("300.00"),
                category = ExpenseCategory.MARKET,
                dateEpochMillis = 1000L,
            ),
            Expense(
                id = 2L,
                merchant = "Farmácia",
                amount = BigDecimal("100.00"),
                category = ExpenseCategory.PHARMACY,
                dateEpochMillis = 2000L,
            ),
        )

        val summary = MonthlySummaryCalculator.calculate(expenses)

        assertEquals(BigDecimal("400.00"), summary.totalAmount)
        assertEquals(ExpenseCategory.MARKET, summary.categoryTotals.first().category)
        assertEquals(75.0f, summary.categoryTotals.first().percentage, 0.01f)
        assertEquals(25.0f, summary.categoryTotals.last().percentage, 0.01f)
    }
}
