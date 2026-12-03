/**
 * Módulo `:feature:expenses` — Cartão individual de despesa e diálogo LGPD/Segurança.
 *
 * Contém o card exibido na lista do dashboard (com indicador de categoria, vencimento
 * pendente e exclusão) e o modal de Privacidade e Segurança com controles DataStore.
 *
 * Conteúdo:
 * - [ExpenseListItem]: card interativo de uma despesa pessoal.
 * - [PrivacySecurityDialog]: diálogo de transparência LGPD, biometria, `FLAG_SECURE` e exclusão total.
 */
package dev.notasafe.feature.expenses.dashboard.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.SecurityPreferencesState
import dev.notasafe.feature.expenses.format.ExpenseFormatter

private val CARD_CORNER_RADIUS = 16.dp
private val BADGE_CORNER_RADIUS = 8.dp
private val CARD_PADDING = 14.dp
private val SMALL_SPACING = 4.dp
private val MEDIUM_SPACING = 10.dp
private val CATEGORY_DOT_SIZE = 12.dp
private val BADGE_HORIZONTAL_PADDING = 8.dp
private val BADGE_VERTICAL_PADDING = 2.dp
private val DIALOG_SPACING = 12.dp

/**
 * Renderiza o cartão individual de uma despesa com abertura para edição e botão de exclusão.
 *
 * @param expense Despesa de domínio [Expense] exibida no cartão.
 * @param onClick Callback disparado ao tocar no cartão para editar o lançamento.
 * @param onDeleteClick Callback disparado ao tocar no ícone de lixeira (com suporte a Desfazer).
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun ExpenseListItem(
    expense: Expense,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(CARD_CORNER_RADIUS),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        ),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = CARD_PADDING, top = CARD_PADDING, bottom = CARD_PADDING, end = SMALL_SPACING),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(MEDIUM_SPACING),
        ) {
            Box(
                modifier = Modifier
                    .size(CATEGORY_DOT_SIZE)
                    .background(color = colorForCategory(expense.category), shape = CircleShape),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(SMALL_SPACING),
            ) {
                Text(
                    text = expense.merchant,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${expense.category.label} · ${ExpenseFormatter.formatDate(expense.dateEpochMillis)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val dueMillis = expense.dueDateEpochMillis
                if (!expense.isPaid && dueMillis != null) {
                    DueStatusBadge(dueDateEpochMillis = dueMillis)
                }
            }

            Text(
                text = ExpenseFormatter.formatBrl(expense.amount),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )

            IconButton(onClick = onDeleteClick) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir gasto ${expense.merchant}",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Exibe um selo destacando o prazo restante de vencimento de uma conta pendente.
 *
 * @param dueDateEpochMillis Data de vencimento em milissegundos Unix.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
private fun DueStatusBadge(dueDateEpochMillis: Long) {
    val daysLeft = ExpenseFormatter.daysUntilDue(dueDateEpochMillis)
    val label = when {
        daysLeft < 0L -> "Venceu há ${-daysLeft} dia(s)"
        daysLeft == 0L -> "Vence hoje"
        else -> "Vence em $daysLeft dia(s)"
    }
    val containerColor = if (daysLeft <= 0L) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (daysLeft <= 0L) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }

    Surface(
        shape = RoundedCornerShape(BADGE_CORNER_RADIUS),
        color = containerColor,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            modifier = Modifier.padding(
                horizontal = BADGE_HORIZONTAL_PADDING,
                vertical = BADGE_VERTICAL_PADDING,
            ),
        )
    }
}

/**
 * Diálogo modal com controles de segurança (Biometria e FLAG_SECURE) e direitos LGPD.
 *
 * @param preferences Preferências atuais salvas no DataStore.
 * @param isBiometricAvailable Indica se o dispositivo possui biometria ou PIN configurados.
 * @param onToggleBiometric Callback acionado ao alterar o switch de bloqueio biométrico.
 * @param onToggleScreenProtection Callback acionado ao alterar o switch de `FLAG_SECURE`.
 * @param onClearAllData Callback acionado para apagar todos os gastos locais.
 * @param onDismiss Callback para fechar o diálogo.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun PrivacySecurityDialog(
    preferences: SecurityPreferencesState,
    isBiometricAvailable: Boolean,
    onToggleBiometric: (Boolean) -> Unit,
    onToggleScreenProtection: (Boolean) -> Unit,
    onClearAllData: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Privacidade & Segurança",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(DIALOG_SPACING),
            ) {
                Text(
                    text = "LGPD (100% On-Device): o NotaSafe não solicita permissão de internet " +
                        "e não envia fotos nem dados financeiros para fora do aparelho. Fotos da câmera " +
                        "são apagadas imediatamente após a leitura OCR.",
                    style = MaterialTheme.typography.bodySmall,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Exigir biometria ou PIN",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (isBiometricAvailable) {
                                "Solicita autenticação ao abrir o cofre."
                            } else {
                                "Configure uma digital ou PIN no Android para ativar."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = preferences.isBiometricLockEnabled,
                        onCheckedChange = onToggleBiometric,
                        enabled = isBiometricAvailable,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Proteger tela (FLAG_SECURE)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "Oculta miniatura em apps recentes e bloqueia prints.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = preferences.isScreenProtectionEnabled,
                        onCheckedChange = onToggleScreenProtection,
                    )
                }

                OutlinedButton(
                    onClick = onClearAllData,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Apagar todos os gastos")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        },
    )
}
