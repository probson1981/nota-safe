/**
 * Testes `:core:model` — Suíte unitária com 10 cenários reais para [ReceiptTextParser].
 *
 * Valida extração de estabelecimento, total prioritário vs subtotal, data em 2 e 4 dígitos,
 * separador de milhar brasileiro, ruído de OCR e classificação automática de categoria.
 *
 * Conteúdo:
 * - [ReceiptTextParserTest]: testes JVM puros do motor de parsing de cupons fiscais.
 */
package dev.notasafe.core.model

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Suíte de testes validando as heurísticas do [ReceiptTextParser].
 */
class ReceiptTextParserTest {

    /**
     * Garante que `VALOR A PAGAR` vence sobre `SUBTOTAL` em cupom de supermercado.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse supermarket receipt prioritizes valor a pagar over subtotal`() {
        val ocrText = """
            DANFE NFC-e - Documento Auxiliar
            SUPERMERCADO BOM PRECO LTDA
            CNPJ: 12.345.678/0001-99
            SUBTOTAL R$ 158,90
            DESCONTO R$ 8,90
            VALOR A PAGAR R$ 150,00
            Emissao: 02/12/2026 14:32:10
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals("SUPERMERCADO BOM PRECO LTDA", parsed.merchant)
        assertEquals(BigDecimal("150.00"), parsed.totalAmount)
        assertEquals("2026-12-02", parsed.dateIso)
        assertEquals(ExpenseCategory.MARKET, parsed.suggestedCategory)
    }

    /**
     * Garante reconhecimento de farmácia mesmo após cabeçalho de cupom fiscal.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse pharmacy receipt extracts store total and pharmacy category`() {
        val ocrText = """
            CUPOM FISCAL ELETRONICO SAT
            DROGARIA SAO PAULO S.A.
            CNPJ 61.412.110/0001-00
            DATA 15/11/2026
            TOTAL R$ 89,45
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals("DROGARIA SAO PAULO S.A.", parsed.merchant)
        assertEquals(BigDecimal("89.45"), parsed.totalAmount)
        assertEquals("2026-11-15", parsed.dateIso)
        assertEquals(ExpenseCategory.PHARMACY, parsed.suggestedCategory)
    }

    /**
     * Garante suporte a separador de milhar brasileiro (`1.234,56`) em valores altos.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse receipt with thousand separator preserves exact BigDecimal`() {
        val ocrText = """
            ATACADAO CENTRAL
            VALOR TOTAL R$ 1.234,56
            01/12/2026
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals(BigDecimal("1234.56"), parsed.totalAmount)
        assertEquals(ExpenseCategory.MARKET, parsed.suggestedCategory)
    }

    /**
     * Garante conversão de ano com dois dígitos (`02/12/26` -> `2026-12-02`).
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse receipt with two digit year normalizes to full ISO year`() {
        val ocrText = """
            PADARIA PAO QUENTE
            02/12/26
            TOTAL 24,50
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals("PADARIA PAO QUENTE", parsed.merchant)
        assertEquals("2026-12-02", parsed.dateIso)
        assertEquals(BigDecimal("24.50"), parsed.totalAmount)
        assertEquals(ExpenseCategory.FOOD, parsed.suggestedCategory)
    }

    /**
     * Garante classificação correta para abastecimento e transporte.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse fuel receipt detects transport category`() {
        val ocrText = """
            POSTO AVENIDA COMBUSTIVEIS
            GASOLINA ADITIVADA
            TOTAL A PAGAR 210.80
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals("POSTO AVENIDA COMBUSTIVEIS", parsed.merchant)
        assertEquals(BigDecimal("210.80"), parsed.totalAmount)
        assertEquals(ExpenseCategory.TRANSPORT, parsed.suggestedCategory)
    }

    /**
     * Garante classificação de contas de consumo/energia e fallback para maior valor quando falta rótulo.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse utility bill without total keyword falls back to highest amount`() {
        val ocrText = """
            COMPANHIA ENERGIA ELETRICA
            TAXA ILUMINACAO 18,20
            CONSUMO 194,75
            VENCIMENTO 10/12/2026
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals(BigDecimal("194.75"), parsed.totalAmount)
        assertEquals("2026-12-10", parsed.dateIso)
        assertEquals(ExpenseCategory.BILLS, parsed.suggestedCategory)
    }

    /**
     * Garante resiliência quando o OCR traz texto ruidoso e sem data reconhecível.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse noisy receipt without date returns null date safely`() {
        val ocrText = """
            123456
            LIVRARIA CULTURA
            TOTAL 79,90
            OBRIGADO PELA PREFERENCIA
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals("LIVRARIA CULTURA", parsed.merchant)
        assertEquals(BigDecimal("79.90"), parsed.totalAmount)
        assertNull(parsed.dateIso)
        assertEquals(ExpenseCategory.OTHER, parsed.suggestedCategory)
    }

    /**
     * Garante rejeição de datas semanticamente impossíveis como mês 19 ou dia 45.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse invalid date numbers returns null date`() {
        val ocrText = """
            LOJA EXEMPLO
            45/19/2026
            TOTAL 10,00
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertNull(parsed.dateIso)
    }

    /**
     * Garante tratamento seguro para texto completamente vazio sem lançar exceções.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse blank OCR text returns empty structured result safely`() {
        val parsed = ReceiptTextParser.parse("   \n   ")

        assertNull(parsed.merchant)
        assertNull(parsed.totalAmount)
        assertNull(parsed.dateIso)
        assertEquals(ExpenseCategory.OTHER, parsed.suggestedCategory)
    }

    /**
     * Garante que linha `TROCO` ou `DESCONTO` não seja escolhida no lugar de `TOTAL`.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `parse ignores troco line when looking for total label`() {
        val ocrText = """
            RESTAURANTE SABOR CASEIRO
            TOTAL 45,00
            DINHEIRO 100,00
            TROCO TOTAL 55,00
        """.trimIndent()

        val parsed = ReceiptTextParser.parse(ocrText)

        assertEquals(BigDecimal("45.00"), parsed.totalAmount)
        assertEquals(ExpenseCategory.FOOD, parsed.suggestedCategory)
    }
}
