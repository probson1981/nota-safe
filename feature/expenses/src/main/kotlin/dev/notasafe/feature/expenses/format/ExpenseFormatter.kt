/**
 * Módulo `:feature:expenses` — Formatadores monetários e temporais em `pt-BR`.
 *
 * Centraliza formatação de valores em Reais (`BigDecimal`), exibição de datas e
 * cálculo de intervalos mensais para consulta no Room e exibição na interface.
 *
 * Conteúdo:
 * - [ExpenseFormatter]: utilitário stateless de formatação e conversão temporal.
 */
package dev.notasafe.feature.expenses.format

import dev.notasafe.core.model.ExpenseConstants
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private const val LOCALE_LANGUAGE_PT: String = "pt"
private const val LOCALE_COUNTRY_BR: String = "BR"
private const val CURRENCY_PREFIX_BRL: String = "R$ "
private const val DATE_PATTERN_BR: String = "dd/MM/yyyy"
private const val MONTH_YEAR_PATTERN: String = "MMMM yyyy"
private const val MIDDAY_HOUR: Int = 12

/**
 * Utilitário stateless para formatação localizada e manipulação segura de datas.
 */
object ExpenseFormatter {

    private val brazilLocale: Locale = Locale(LOCALE_LANGUAGE_PT, LOCALE_COUNTRY_BR)
    private val dateFormatter: DateTimeFormatter = DateTimeFormatter.ofPattern(DATE_PATTERN_BR, brazilLocale)
    private val monthYearFormatter: DateTimeFormatter =
        DateTimeFormatter.ofPattern(MONTH_YEAR_PATTERN, brazilLocale)

    /**
     * Formata um valor monetário [BigDecimal] em Reais com duas casas decimais.
     *
     * @param amount Quantia monetária exata.
     * @return Texto formatado no padrão brasileiro (ex.: `"R$ 150,00"`).
     */
    fun formatBrl(amount: BigDecimal): String {
        val numberFormat = NumberFormat.getNumberInstance(brazilLocale).apply {
            minimumFractionDigits = ExpenseConstants.CENTS_DECIMAL_PLACES
            maximumFractionDigits = ExpenseConstants.CENTS_DECIMAL_PLACES
        }
        val scaled = amount.setScale(ExpenseConstants.CENTS_DECIMAL_PLACES, RoundingMode.HALF_UP)
        return "$CURRENCY_PREFIX_BRL${numberFormat.format(scaled)}"
    }

    /**
     * Formata um valor para preenchimento direto em campo editável sem o prefixo `R$`.
     *
     * @param amount Quantia monetária exata.
     * @return Texto numérico com vírgula decimal (ex.: `"150,00"`).
     */
    fun formatEditableAmount(amount: BigDecimal): String =
        amount.setScale(ExpenseConstants.CENTS_DECIMAL_PLACES, RoundingMode.HALF_UP)
            .toPlainString()
            .replace('.', ',')

    /**
     * Formata um instante Unix em milissegundos para `dd/MM/yyyy` no fuso local.
     *
     * @param epochMillis Milissegundos desde a época Unix.
     * @return Data formatada para exibição na interface.
     */
    fun formatDate(epochMillis: Long): String {
        val localDate = Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()).toLocalDate()
        return dateFormatter.format(localDate)
    }

    /**
     * Formata um [YearMonth] para rótulo amigável com inicial maiúscula (ex.: `"Dezembro 2026"`).
     *
     * @param yearMonth Mês e ano selecionados no dashboard.
     * @return Título formatado em Português.
     */
    fun formatMonthYear(yearMonth: YearMonth): String {
        val raw = monthYearFormatter.format(yearMonth)
        return raw.replaceFirstChar { character ->
            if (character.isLowerCase()) character.titlecase(brazilLocale) else character.toString()
        }
    }

    /**
     * Calcula os limites `[startMillis, endMillis)` correspondentes ao mês informado.
     *
     * @param yearMonth Mês/ano desejado.
     * @return Par contendo início inclusivo e fim exclusivo em milissegundos Unix.
     */
    fun monthBoundsEpochMillis(yearMonth: YearMonth): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        val start = yearMonth.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = yearMonth.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return start to end
    }

    /**
     * Converte uma data ISO `yyyy-MM-dd` (vinda do OCR) para milissegundos Unix ao meio-dia local.
     *
     * @param dateIso Data no formato ISO-8601.
     * @return Milissegundos correspondentes ou `null` se a string estiver inválida.
     */
    fun parseIsoDateToEpochMillis(dateIso: String): Long? =
        runCatching {
            LocalDate.parse(dateIso)
                .atTime(MIDDAY_HOUR, 0)
                .atZone(ZoneId.systemDefault())
                .toInstant()
                .toEpochMilli()
        }.getOrNull()

    /**
     * Converte milissegundos UTC devolvidos pelo `DatePicker` Material 3 para o meio-dia local
     * preservando exatamente o dia calendário selecionado pelo usuário.
     *
     * @param utcMillis Timestamp UTC meia-noite devolvido pelo `DatePickerState`.
     * @return Timestamp ajustado no fuso horário local.
     */
    fun normalizeDatePickerUtcMillis(utcMillis: Long): Long {
        val pickedDate = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        return pickedDate.atTime(MIDDAY_HOUR, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    }

    /**
     * Calcula quantos dias faltam até a data de vencimento em relação ao dia atual.
     *
     * @param dueDateEpochMillis Data de vencimento em milissegundos Unix.
     * @return Diferença em dias (negativo indica atrasado; `0` indica vence hoje).
     */
    fun daysUntilDue(dueDateEpochMillis: Long): Long {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val dueDate = Instant.ofEpochMilli(dueDateEpochMillis).atZone(zone).toLocalDate()
        return ChronoUnit.DAYS.between(today, dueDate)
    }
}
