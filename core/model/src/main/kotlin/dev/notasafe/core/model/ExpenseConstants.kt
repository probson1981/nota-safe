/**
 * Módulo `:core:model` — Constantes de domínio e limites de validação do NotaSafe.
 *
 * Centraliza escalas monetárias, limites seguros de entrada contra corrupção de dados
 * e parâmetros utilizados pelo motor heurístico de leitura de cupons fiscais.
 *
 * Conteúdo:
 * - [ExpenseConstants]: constantes globais do domínio financeiro pessoal.
 */
package dev.notasafe.core.model

/**
 * Constantes compartilhadas entre modelos, validadores e parser de cupons fiscais.
 */
object ExpenseConstants {
    const val CENTS_DECIMAL_PLACES: Int = 2
    const val CENTS_MULTIPLIER: Long = 100L
    const val MAX_MERCHANT_LENGTH: Int = 60
    const val MAX_NOTES_LENGTH: Int = 200
    const val MAX_EXPENSE_VALUE: String = "9999999.99"
    const val MIN_YEAR_VALID: Int = 2000
    const val MAX_YEAR_VALID: Int = 2100
    const val CENTURY_BASE_YEAR: Int = 2000
    const val TWO_DIGIT_YEAR_LIMIT: Int = 99
    const val PERCENTAGE_MULTIPLIER: Int = 100
    const val PERCENTAGE_DIVISION_SCALE: Int = 4
    const val MAX_DAY_OF_MONTH: Int = 31
    const val MAX_MONTH_OF_YEAR: Int = 12
    const val MIN_MERCHANT_ALPHA_COUNT: Int = 3
    const val HEADER_SCAN_LINE_LIMIT: Int = 6
}
