/**
 * Módulo `:feature:expenses` — Gráfico Donut desenhado nativamente em Compose `Canvas`.
 *
 * Exibe a distribuição percentual dos gastos mensais por categoria com animação
 * progressiva de arco, legenda lateral colorida e total mensal em destaque.
 *
 * Conteúdo:
 * - [CategoryDonutChart]: componente Composable do gráfico e legenda.
 * - [colorForCategory]: resolve a cor consistente atribuída a cada categoria.
 * - [CategoryLegendList]: lista resumida de categorias com percentual e valor.
 */
package dev.notasafe.feature.expenses.dashboard.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.notasafe.core.model.CategoryTotal
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.core.model.MonthlySummary
import dev.notasafe.feature.expenses.format.ExpenseFormatter
import kotlin.math.roundToInt

private object DonutConstants {
    val CARD_CORNER_RADIUS = 18.dp
    val CARD_PADDING = 16.dp
    val DONUT_SIZE = 128.dp
    val DONUT_STROKE_WIDTH = 18.dp
    val LEGEND_DOT_SIZE = 10.dp
    val SECTION_SPACING = 16.dp
    val ROW_SPACING = 6.dp
    const val FULL_CIRCLE_DEGREES: Float = 360f
    const val START_ANGLE_TOP_DEGREES: Float = -90f
    const val SWEEP_GAP_DEGREES: Float = 3f
    const val PERCENT_DIVISOR: Float = 100f
    const val ZERO_FLOAT: Float = 0f
    const val FULL_PROGRESS: Float = 1f
    const val ANIMATION_DURATION_MILLIS: Int = 650

    const val COLOR_MARKET: Long = 0xFF0F766E
    const val COLOR_PHARMACY: Long = 0xFF0284C7
    const val COLOR_FOOD: Long = 0xFFD97706
    const val COLOR_TRANSPORT: Long = 0xFF7C3AED
    const val COLOR_BILLS: Long = 0xFFDC2626
    const val COLOR_OTHER: Long = 0xFF64748B
}

/**
 * Resolve a cor fixa associada a cada [ExpenseCategory] para manter coerência entre gráfico e lista.
 *
 * @param category Categoria de despesa avaliada.
 * @return [Color] correspondente.
 */
fun colorForCategory(category: ExpenseCategory): Color = when (category) {
    ExpenseCategory.MARKET -> Color(DonutConstants.COLOR_MARKET)
    ExpenseCategory.PHARMACY -> Color(DonutConstants.COLOR_PHARMACY)
    ExpenseCategory.FOOD -> Color(DonutConstants.COLOR_FOOD)
    ExpenseCategory.TRANSPORT -> Color(DonutConstants.COLOR_TRANSPORT)
    ExpenseCategory.BILLS -> Color(DonutConstants.COLOR_BILLS)
    ExpenseCategory.OTHER -> Color(DonutConstants.COLOR_OTHER)
}

/**
 * Exibe o cartão de resumo mensal contendo o gráfico Donut em Canvas e a legenda por categoria.
 *
 * @param summary Consolidação mensal calculada pelo domínio.
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun CategoryDonutChart(
    summary: MonthlySummary,
    modifier: Modifier = Modifier,
) {
    var targetProgress by remember(summary) { mutableStateOf(DonutConstants.ZERO_FLOAT) }
    LaunchedEffect(summary) {
        targetProgress = DonutConstants.FULL_PROGRESS
    }

    val sweepProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = DonutConstants.ANIMATION_DURATION_MILLIS),
        label = "donutRevealAnimation",
    )

    val emptyTrackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(DonutConstants.CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(DonutConstants.CARD_PADDING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(DonutConstants.SECTION_SPACING),
        ) {
            Box(
                modifier = Modifier.size(DonutConstants.DONUT_SIZE),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(DonutConstants.DONUT_SIZE)) {
                    val strokeWidthPx = DonutConstants.DONUT_STROKE_WIDTH.toPx()
                    if (summary.categoryTotals.isEmpty()) {
                        drawArc(
                            color = emptyTrackColor,
                            startAngle = DonutConstants.ZERO_FLOAT,
                            sweepAngle = DonutConstants.FULL_CIRCLE_DEGREES,
                            useCenter = false,
                            style = Stroke(width = strokeWidthPx),
                        )
                        return@Canvas
                    }

                    var startAngle = DonutConstants.START_ANGLE_TOP_DEGREES
                    val totalItems = summary.categoryTotals.size
                    summary.categoryTotals.forEach { item ->
                        val rawSweep = (item.percentage / DonutConstants.PERCENT_DIVISOR) *
                            DonutConstants.FULL_CIRCLE_DEGREES * sweepProgress
                        val gap = if (totalItems > 1) DonutConstants.SWEEP_GAP_DEGREES else DonutConstants.ZERO_FLOAT
                        val sweep = (rawSweep - gap).coerceAtLeast(DonutConstants.ZERO_FLOAT)
                        drawArc(
                            color = colorForCategory(item.category),
                            startAngle = startAngle,
                            sweepAngle = sweep,
                            useCenter = false,
                            style = Stroke(width = strokeWidthPx, cap = StrokeCap.Butt),
                        )
                        startAngle += rawSweep
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = "Total",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = ExpenseFormatter.formatBrl(summary.totalAmount),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            CategoryLegendList(
                items = summary.categoryTotals,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/**
 * Renderiza a legenda lateral com as categorias presentes no mês selecionado.
 *
 * @param items Distribuição ordenada por valor de [CategoryTotal].
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
private fun CategoryLegendList(
    items: List<CategoryTotal>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) {
        Text(
            text = "Sem gastos registrados neste mês.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = modifier,
        )
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(DonutConstants.ROW_SPACING),
    ) {
        items.forEach { item ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(DonutConstants.ROW_SPACING),
            ) {
                Box(
                    modifier = Modifier
                        .size(DonutConstants.LEGEND_DOT_SIZE)
                        .background(color = colorForCategory(item.category), shape = CircleShape),
                )
                Text(
                    text = item.category.label,
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = "${item.percentage.roundToInt()}%",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}
