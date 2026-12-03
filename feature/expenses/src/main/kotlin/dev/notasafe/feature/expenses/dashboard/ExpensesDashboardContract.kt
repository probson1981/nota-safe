/**
 * Módulo `:feature:expenses` — Contrato UDF do dashboard mensal de gastos.
 *
 * Define constantes de fluxo, estado único e imutável da tela principal e eventos
 * de navegação temporal, filtros, exclusão com desfazer e controles LGPD.
 *
 * Conteúdo:
 * - [ExpensesDashboardConstants]: constantes de debounce e timeouts.
 * - [ExpensesDashboardUiState]: estado imutável consumido pelo dashboard.
 * - [ExpensesDashboardEvent]: ações enviadas pela UI ao [ExpensesDashboardViewModel].
 */
package dev.notasafe.feature.expenses.dashboard

import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.core.model.MonthlySummary
import dev.notasafe.core.model.SecurityPreferencesState
import java.time.YearMonth

/**
 * Constantes de comportamento reativo da tela principal de despesas.
 */
object ExpensesDashboardConstants {
    const val SEARCH_DEBOUNCE_MILLIS: Long = 300L
    const val FLOW_STOP_TIMEOUT_MILLIS: Long = 5_000L
}

/**
 * Estado imutável que governa toda a renderização do dashboard de gastos.
 *
 * @property selectedMonth Mês e ano atualmente exibidos.
 * @property expenses Lista filtrada de despesas do mês selecionado.
 * @property monthlySummary Total do mês e distribuição por categoria para o gráfico Donut.
 * @property searchQuery Texto atual digitado na barra de busca.
 * @property selectedCategory Categoria filtrada ou `null` para exibir todas.
 * @property securityPreferences Estado atual de biometria e proteção de tela (`FLAG_SECURE`).
 * @property isPrivacyDialogVisible Indica se o diálogo de Privacidade e Segurança está aberto.
 * @property pendingUndoExpense Última despesa excluída aguardando eventual ação de "Desfazer".
 */
data class ExpensesDashboardUiState(
    val selectedMonth: YearMonth = YearMonth.now(),
    val expenses: List<Expense> = emptyList(),
    val monthlySummary: MonthlySummary = MonthlySummary(),
    val searchQuery: String = "",
    val selectedCategory: ExpenseCategory? = null,
    val securityPreferences: SecurityPreferencesState = SecurityPreferencesState(),
    val isPrivacyDialogVisible: Boolean = false,
    val pendingUndoExpense: Expense? = null,
)

/**
 * Eventos discretos disparados pela interface do dashboard de gastos.
 */
sealed interface ExpensesDashboardEvent {
    /** Avança ou retrocede o mês exibido em [offsetMonths] (`-1` ou `+1`). */
    data class ChangeMonth(val offsetMonths: Long) : ExpensesDashboardEvent

    /** Atualiza o texto de busca por estabelecimento. */
    data class SearchQueryChanged(val query: String) : ExpensesDashboardEvent

    /** Seleciona ou limpa o filtro de categoria. */
    data class CategorySelected(val category: ExpenseCategory?) : ExpensesDashboardEvent

    /** Remove uma despesa mantendo referência temporária para Desfazer. */
    data class DeleteExpense(val expense: Expense) : ExpensesDashboardEvent

    /** Restaura a última despesa removida após clique em Desfazer. */
    data object UndoDelete : ExpensesDashboardEvent

    /** Limpa o estado de desfazer quando a Snackbar desaparece. */
    data object DismissUndo : ExpensesDashboardEvent

    /** Abre o diálogo de Privacidade (LGPD) e Segurança. */
    data object OpenPrivacyDialog : ExpensesDashboardEvent

    /** Fecha o diálogo de Privacidade e Segurança. */
    data object DismissPrivacyDialog : ExpensesDashboardEvent

    /** Alterna o bloqueio biométrico/PIN no DataStore. */
    data class ToggleBiometricLock(val enabled: Boolean) : ExpensesDashboardEvent

    /** Alterna a proteção contra capturas (`FLAG_SECURE`) no DataStore. */
    data class ToggleScreenProtection(val enabled: Boolean) : ExpensesDashboardEvent

    /** Apaga todas as despesas locais em conformidade com o direito LGPD de eliminação. */
    data object ClearAllLocalData : ExpensesDashboardEvent
}
