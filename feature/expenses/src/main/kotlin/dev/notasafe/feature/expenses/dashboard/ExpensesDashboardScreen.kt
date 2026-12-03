/**
 * Módulo `:feature:expenses` — Tela principal do dashboard mensal de gastos.
 *
 * Apresenta seletor de mês, gráfico Donut em Canvas, busca com debounce, chips por
 * categoria, lista de gastos com Snackbar de Desfazer, botão LGPD/Segurança e acesso
 * rápido ao scanner CameraX/OCR ou cadastro manual.
 *
 * Conteúdo:
 * - [ExpensesDashboardScreen]: ponto de entrada conectado ao [ExpensesDashboardViewModel].
 * - [ExpensesDashboardContent]: layout stateless reutilizável para renderização previsível.
 */
package dev.notasafe.feature.expenses.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.feature.expenses.dashboard.components.CategoryDonutChart
import dev.notasafe.feature.expenses.dashboard.components.ExpenseListItem
import dev.notasafe.feature.expenses.dashboard.components.PrivacySecurityDialog
import dev.notasafe.feature.expenses.format.ExpenseFormatter

private val SCREEN_PADDING = 16.dp
private val SECTION_SPACING = 12.dp
private val SMALL_SPACING = 8.dp
private val SEARCH_CORNER_RADIUS = 14.dp
private val FAB_BOTTOM_LIST_PADDING = 96.dp
private const val PREVIOUS_MONTH_OFFSET: Long = -1L
private const val NEXT_MONTH_OFFSET: Long = 1L

/**
 * Tela stateful do dashboard conectada ao [ExpensesDashboardViewModel] via Hilt.
 *
 * @param isBiometricAvailable Indica se o aparelho suporta autenticação biométrica ou PIN.
 * @param onScanReceiptClick Callback de navegação para a tela de câmera/OCR.
 * @param onAddManualClick Callback de navegação para cadastro manual de despesa.
 * @param onExpenseClick Callback de navegação para edição da despesa selecionada.
 * @param modifier Modificador Compose opcional.
 * @param viewModel Instância de [ExpensesDashboardViewModel] gerenciada pelo Hilt.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun ExpensesDashboardScreen(
    isBiometricAvailable: Boolean,
    onScanReceiptClick: () -> Unit,
    onAddManualClick: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExpensesDashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    ExpensesDashboardContent(
        uiState = uiState,
        isBiometricAvailable = isBiometricAvailable,
        onEvent = viewModel::onEvent,
        onScanReceiptClick = onScanReceiptClick,
        onAddManualClick = onAddManualClick,
        onExpenseClick = onExpenseClick,
        modifier = modifier,
    )
}

/**
 * Conteúdo stateless do dashboard mensal facilitando previsibilidade e composição limpa.
 *
 * @param uiState Estado atual do dashboard de gastos.
 * @param isBiometricAvailable Indica disponibilidade de biometria ou credencial no dispositivo.
 * @param onEvent Despachante de eventos para o ViewModel.
 * @param onScanReceiptClick Callback para iniciar escaneamento de cupom fiscal.
 * @param onAddManualClick Callback para abrir formulário vazio.
 * @param onExpenseClick Callback para editar um gasto existente.
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensesDashboardContent(
    uiState: ExpensesDashboardUiState,
    isBiometricAvailable: Boolean,
    onEvent: (ExpensesDashboardEvent) -> Unit,
    onScanReceiptClick: () -> Unit,
    onAddManualClick: () -> Unit,
    onExpenseClick: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.pendingUndoExpense) {
        val deleted = uiState.pendingUndoExpense ?: return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Gasto \"${deleted.merchant}\" removido",
            actionLabel = "Desfazer",
            duration = SnackbarDuration.Short,
        )
        if (result == SnackbarResult.ActionPerformed) {
            onEvent(ExpensesDashboardEvent.UndoDelete)
        } else {
            onEvent(ExpensesDashboardEvent.DismissUndo)
        }
    }

    if (uiState.isPrivacyDialogVisible) {
        PrivacySecurityDialog(
            preferences = uiState.securityPreferences,
            isBiometricAvailable = isBiometricAvailable,
            onToggleBiometric = { enabled ->
                onEvent(ExpensesDashboardEvent.ToggleBiometricLock(enabled))
            },
            onToggleScreenProtection = { enabled ->
                onEvent(ExpensesDashboardEvent.ToggleScreenProtection(enabled))
            },
            onClearAllData = { onEvent(ExpensesDashboardEvent.ClearAllLocalData) },
            onDismiss = { onEvent(ExpensesDashboardEvent.DismissPrivacyDialog) },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text("NotaSafe", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = { onEvent(ExpensesDashboardEvent.OpenPrivacyDialog) }) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = "Privacidade e Segurança",
                        )
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
            ) {
                SmallFloatingActionButton(onClick = onAddManualClick) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Adicionar gasto manual",
                    )
                }
                ExtendedFloatingActionButton(
                    onClick = onScanReceiptClick,
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                        )
                    },
                    text = { Text("Escanear Nota") },
                )
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = SCREEN_PADDING,
                end = SCREEN_PADDING,
                bottom = FAB_BOTTOM_LIST_PADDING,
            ),
            verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
        ) {
            item(key = "monthSelector") {
                MonthSelectorRow(
                    monthLabel = ExpenseFormatter.formatMonthYear(uiState.selectedMonth),
                    onPreviousMonth = {
                        onEvent(ExpensesDashboardEvent.ChangeMonth(PREVIOUS_MONTH_OFFSET))
                    },
                    onNextMonth = {
                        onEvent(ExpensesDashboardEvent.ChangeMonth(NEXT_MONTH_OFFSET))
                    },
                )
            }

            item(key = "donutSummary") {
                CategoryDonutChart(summary = uiState.monthlySummary)
            }

            item(key = "searchField") {
                OutlinedTextField(
                    value = uiState.searchQuery,
                    onValueChange = { onEvent(ExpensesDashboardEvent.SearchQueryChanged(it)) },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Buscar estabelecimento ou observação") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (uiState.searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onEvent(ExpensesDashboardEvent.SearchQueryChanged("")) },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Limpar busca",
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(SEARCH_CORNER_RADIUS),
                )
            }

            item(key = "categoryChips") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(SMALL_SPACING)) {
                    item(key = "ALL") {
                        FilterChip(
                            selected = uiState.selectedCategory == null,
                            onClick = { onEvent(ExpensesDashboardEvent.CategorySelected(null)) },
                            label = { Text("Todas") },
                        )
                    }
                    items(ExpenseCategory.entries, key = { it.name }) { category ->
                        FilterChip(
                            selected = uiState.selectedCategory == category,
                            onClick = {
                                val next = if (uiState.selectedCategory == category) null else category
                                onEvent(ExpensesDashboardEvent.CategorySelected(next))
                            },
                            label = { Text(category.label) },
                        )
                    }
                }
            }

            if (uiState.expenses.isEmpty()) {
                item(key = "emptyState") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = SCREEN_PADDING),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Nenhum gasto encontrado neste mês. Toque em \"Escanear Nota\" " +
                                "ou \"+\" para registrar.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                items(
                    items = uiState.expenses,
                    key = { it.id },
                ) { expense ->
                    ExpenseListItem(
                        expense = expense,
                        onClick = { onExpenseClick(expense.id) },
                        onDeleteClick = { onEvent(ExpensesDashboardEvent.DeleteExpense(expense)) },
                    )
                }
            }
        }
    }
}

/**
 * Barra compacta para navegar entre os meses anteriores e posteriores do histórico.
 *
 * @param monthLabel Rótulo formatado do mês atualmente selecionado.
 * @param onPreviousMonth Callback para recuar um mês.
 * @param onNextMonth Callback para avançar um mês.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
private fun MonthSelectorRow(
    monthLabel: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPreviousMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                contentDescription = "Mês anterior",
            )
        }
        Text(
            text = monthLabel,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
        )
        IconButton(onClick = onNextMonth) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Próximo mês",
            )
        }
    }
}
