/**
 * Módulo `:core:model` — Motor heurístico em Kotlin puro para leitura de cupons fiscais.
 *
 * Extrai estabelecimento, valor total, data da compra e categoria sugerida a partir
 * do texto bruto reconhecido pelo ML Kit OCR em cupons brasileiros (NFC-e / SAT / recibos).
 *
 * Conteúdo:
 * - [ReceiptTextParser]: parser stateless de texto de cupons fiscais.
 */
package dev.notasafe.core.model

import java.math.BigDecimal
import java.math.RoundingMode

private const val TWO_DIGIT_YEAR_LENGTH: Int = 2
private const val ISO_FORMAT_TEMPLATE: String = "%04d-%02d-%02d"
private const val GROUP_DAY: Int = 1
private const val GROUP_MONTH: Int = 2
private const val GROUP_YEAR: Int = 3

/**
 * Parser stateless que transforma texto bruto de OCR em um [ParsedReceipt] estruturado.
 */
object ReceiptTextParser {

    private val priorityTotalLabels: List<String> = listOf(
        "VALOR A PAGAR",
        "VALOR TOTAL",
        "TOTAL A PAGAR",
        "TOTAL R$",
        "TOTAL",
    )

    private val excludedTotalLabels: List<String> = listOf("SUBTOTAL", "DESCONTO", "TROCO")

    private val ignoredHeaderKeywords: List<String> = listOf(
        "DANFE",
        "NFC-E",
        "NFCE",
        "CUPOM FISCAL",
        "DOCUMENTO AUXILIAR",
        "CNPJ",
        "INSCRICAO",
        "INSCRIÇÃO",
        "EXTRATO",
        "SAT",
        "SAT-",
        "AV.",
        "RUA ",
    )

    private val amountRegex: Regex = Regex("""(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})""")
    private val dateRegex: Regex = Regex("""\b(\d{2})/(\d{2})/(\d{2,4})\b""")

    private val categoryKeywords: Map<ExpenseCategory, List<String>> = mapOf(
        ExpenseCategory.MARKET to listOf(
            "SUPERMERCADO",
            "MERCADO",
            "ATACAD",
            "HORTIFRUTI",
            "CARREFOUR",
            "ASSAI",
            "EXTRA",
        ),
        ExpenseCategory.PHARMACY to listOf(
            "DROGARIA",
            "FARMACIA",
            "FARMÁCIA",
            "DROGASIL",
            "PAGUE MENOS",
            "PANVEL",
            "RAIA",
        ),
        ExpenseCategory.FOOD to listOf(
            "RESTAURANTE",
            "LANCHONETE",
            "PADARIA",
            "PIZZARIA",
            "CAFE",
            "CAFÉ",
            "BURGER",
            "IFOOD",
        ),
        ExpenseCategory.TRANSPORT to listOf(
            "POSTO",
            "COMBUST",
            "GASOLINA",
            "ETANOL",
            "UBER",
            "99POP",
            "ESTACIONAMENTO",
        ),
        ExpenseCategory.BILLS to listOf(
            "ENERGIA",
            "LUZ",
            "AGUA",
            "ÁGUA",
            "INTERNET",
            "TELEFONE",
            "CONDOMINIO",
            "CONDOMÍNIO",
            "BOLETO",
        ),
    )

    /**
     * Analisa o texto bruto reconhecido em um cupom e extrai os campos principais da despesa.
     *
     * @param rawText Texto integral devolvido pelo reconhecedor de texto (ML Kit).
     * @return [ParsedReceipt] com os campos extraídos e categoria sugerida.
     */
    fun parse(rawText: String): ParsedReceipt {
        val lines = rawText
            .lines()
            .map { line -> line.trim() }
            .filter { line -> line.isNotEmpty() }

        return ParsedReceipt(
            merchant = extractMerchant(lines),
            totalAmount = extractTotalAmount(lines),
            dateIso = extractDateIso(rawText),
            suggestedCategory = suggestCategory(rawText),
            rawText = rawText,
        )
    }

    /**
     * Identifica o valor total priorizando linhas rotuladas (como `VALOR A PAGAR`) e
     * evitando confusão com `SUBTOTAL` ou `DESCONTO`.
     *
     * @param lines Linhas não vazias do cupom fiscal.
     * @return Maior valor coerente encontrado nas linhas prioritárias ou em todo o texto.
     */
    private fun extractTotalAmount(lines: List<String>): BigDecimal? {
        for (label in priorityTotalLabels) {
            val matchedLine = lines.lastOrNull { line ->
                val upper = line.uppercase()
                val containsExcluded = excludedTotalLabels.any { excluded -> upper.contains(excluded) }
                upper.contains(label) && !containsExcluded && amountRegex.containsMatchIn(upper)
            }
            if (matchedLine != null) {
                val amountsInLine = extractAllAmounts(matchedLine)
                if (amountsInLine.isNotEmpty()) {
                    return amountsInLine.last()
                }
            }
        }

        return lines
            .flatMap { line -> extractAllAmounts(line) }
            .maxOrNull()
    }

    /**
     * Extrai todos os valores monetários válidos presentes em uma linha textual.
     *
     * @param line Linha individual do cupom fiscal.
     * @return Lista de valores convertidos para [BigDecimal] em ordem de leitura.
     */
    private fun extractAllAmounts(line: String): List<BigDecimal> =
        amountRegex.findAll(line)
            .mapNotNull { match -> parseBrazilianAmount(match.value) }
            .toList()

    /**
     * Converte uma string monetária extraída do cupom para [BigDecimal] positivo.
     *
     * @param rawValue Texto monetário capturado pela expressão regular.
     * @return Valor convertido com 2 casas decimais ou `null` se for zero ou inválido.
     */
    private fun parseBrazilianAmount(rawValue: String): BigDecimal? {
        val normalized = if (rawValue.contains(",")) {
            rawValue.replace(".", "").replace(",", ".")
        } else {
            rawValue
        }
        val value = normalized.toBigDecimalOrNull() ?: return null
        return value
            .takeIf { it > BigDecimal.ZERO }
            ?.setScale(ExpenseConstants.CENTS_DECIMAL_PLACES, RoundingMode.HALF_UP)
    }

    /**
     * Procura uma data no formato `dd/MM/yyyy` ou `dd/MM/yy` e normaliza para ISO `yyyy-MM-dd`.
     *
     * @param rawText Texto integral do cupom fiscal.
     * @return Data normalizada em ISO-8601 ou `null` se nenhuma data válida existir.
     */
    private fun extractDateIso(rawText: String): String? {
        val match = dateRegex.find(rawText) ?: return null
        val day = match.groupValues[GROUP_DAY].toIntOrNull() ?: return null
        val month = match.groupValues[GROUP_MONTH].toIntOrNull() ?: return null
        val rawYear = match.groupValues[GROUP_YEAR]
        val parsedYear = rawYear.toIntOrNull() ?: return null
        val fullYear = if (rawYear.length == TWO_DIGIT_YEAR_LENGTH &&
            parsedYear <= ExpenseConstants.TWO_DIGIT_YEAR_LIMIT
        ) {
            ExpenseConstants.CENTURY_BASE_YEAR + parsedYear
        } else {
            parsedYear
        }

        val isDateValid = day in 1..ExpenseConstants.MAX_DAY_OF_MONTH &&
            month in 1..ExpenseConstants.MAX_MONTH_OF_YEAR &&
            fullYear in ExpenseConstants.MIN_YEAR_VALID..ExpenseConstants.MAX_YEAR_VALID

        return if (isDateValid) {
            String.format(ISO_FORMAT_TEMPLATE, fullYear, month, day)
        } else {
            null
        }
    }

    /**
     * Seleciona o nome provável do estabelecimento nas primeiras linhas ignorando termos fiscais.
     *
     * @param lines Linhas não vazias extraídas do cupom.
     * @return Nome sanitizado do estabelecimento ou `null` quando não identificado.
     */
    private fun extractMerchant(lines: List<String>): String? {
        val candidate = lines
            .take(ExpenseConstants.HEADER_SCAN_LINE_LIMIT)
            .firstOrNull { line -> isLikelyMerchantLine(line) }
            ?: return null

        return ExpenseValidator.sanitizeMerchant(candidate).ifEmpty { null }
    }

    /**
     * Avalia se uma linha de cabeçalho tem características de nome comercial legível.
     *
     * @param line Linha candidata do topo do cupom.
     * @return `true` se possuir letras suficientes e não corresponder a rótulos fiscais.
     */
    private fun isLikelyMerchantLine(line: String): Boolean {
        val upper = line.uppercase()
        val hasIgnoredPrefix = ignoredHeaderKeywords.any { keyword -> upper.contains(keyword) }
        val alphaCount = line.count { character -> character.isLetter() }
        val looksLikeAmount = amountRegex.matches(line)
        return !hasIgnoredPrefix &&
            !looksLikeAmount &&
            alphaCount >= ExpenseConstants.MIN_MERCHANT_ALPHA_COUNT
    }

    /**
     * Sugere a categoria inicial da despesa pesquisando palavras-chave conhecidas no cupom.
     *
     * @param rawText Texto integral reconhecido pelo OCR.
     * @return Categoria sugerida em [ExpenseCategory] ou [ExpenseCategory.OTHER].
     */
    private fun suggestCategory(rawText: String): ExpenseCategory {
        val upper = rawText.uppercase()
        return categoryKeywords.entries
            .firstOrNull { (_, keywords) -> keywords.any { keyword -> upper.contains(keyword) } }
            ?.key
            ?: ExpenseCategory.OTHER
    }
}
