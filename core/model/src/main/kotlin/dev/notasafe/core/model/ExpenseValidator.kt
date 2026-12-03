/**
 * Módulo `:core:model` — Validação e sanitização defensiva de despesas.
 *
 * Higieniza textos livres contra caracteres de controle e comprimentos abusivos,
 * além de converter valores digitados com vírgula ou ponto dentro dos limites válidos.
 *
 * Conteúdo:
 * - [ExpenseValidator]: rotinas puras de sanitização e validação numérica.
 */
package dev.notasafe.core.model

import java.math.BigDecimal
import java.math.RoundingMode

private const val COMMA_CHAR: Char = ','
private const val DOT_CHAR: Char = '.'

/**
 * Utilitário stateless para higienização e validação de campos do formulário de despesas.
 */
object ExpenseValidator {

    private val maxAllowedAmount: BigDecimal = BigDecimal(ExpenseConstants.MAX_EXPENSE_VALUE)

    /**
     * Higieniza o nome do estabelecimento removendo caracteres de controle ISO e limitando tamanho.
     *
     * @param rawMerchant Texto informado pelo usuário ou extraído via OCR.
     * @return Nome limpo e seguro, possivelmente vazio se nada válido permanecer.
     */
    fun sanitizeMerchant(rawMerchant: String): String =
        rawMerchant
            .filterNot { character -> character.isISOControl() }
            .trim()
            .take(ExpenseConstants.MAX_MERCHANT_LENGTH)

    /**
     * Higieniza observações opcionais removendo caracteres de controle e truncando no limite.
     *
     * @param rawNotes Texto livre digitado no campo de observações.
     * @return Texto seguro com até [ExpenseConstants.MAX_NOTES_LENGTH] caracteres.
     */
    fun sanitizeNotes(rawNotes: String): String =
        rawNotes
            .filterNot { character -> character.isISOControl() }
            .trim()
            .take(ExpenseConstants.MAX_NOTES_LENGTH)

    /**
     * Converte e valida uma string monetária brasileira/internacional garantindo valor positivo.
     *
     * @param rawAmount Texto representando o valor (ex.: `"149,90"` ou `"1.250,50"`).
     * @return [BigDecimal] ajustado para 2 casas decimais ou `null` se inválido/fora do limite.
     */
    fun parseValidAmount(rawAmount: String): BigDecimal? {
        val cleaned = rawAmount.trim()
        if (cleaned.isEmpty()) {
            return null
        }

        val normalized = normalizeDecimalText(cleaned)
        val parsed = normalized.toBigDecimalOrNull() ?: return null
        if (parsed <= BigDecimal.ZERO || parsed > maxAllowedAmount) {
            return null
        }
        return parsed.setScale(ExpenseConstants.CENTS_DECIMAL_PLACES, RoundingMode.HALF_UP)
    }

    /**
     * Normaliza separadores de milhar e decimal entre formatos brasileiro e ponto decimal.
     *
     * @param text String numérica limpa de espaços nas extremidades.
     * @return String compatível com o construtor de [BigDecimal].
     */
    private fun normalizeDecimalText(text: String): String {
        val hasComma = text.contains(COMMA_CHAR)
        val hasDot = text.contains(DOT_CHAR)
        return when {
            hasComma && hasDot -> text.replace(".", "").replace(COMMA_CHAR, DOT_CHAR)
            hasComma -> text.replace(COMMA_CHAR, DOT_CHAR)
            else -> text
        }
    }
}
