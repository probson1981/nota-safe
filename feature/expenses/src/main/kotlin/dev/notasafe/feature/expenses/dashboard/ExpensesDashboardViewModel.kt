/**
 * Módulo `:feature:expenses` — ViewModel do dashboard mensal de despesas.
 *
 * Coordena consultas mensais reativas no Room, gráfico de resumo, busca com debounce,
 * exclusão com suporte a "Desfazer", preferências DataStore e limpeza LGPD.
 *
 * Conteúdo:
 * - [ExpensesDashboardViewModel]: gerenciador UDF do estado do dashboard.
 */
package dev.notasafe.feature.expenses.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.notasafe.core.database.preferences.SecurityPreferencesRepository
import dev.notasafe.core.database.repository.ExpenseRepository
import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.core.model.MonthlySummaryCalculator
import dev.notasafe.feature.expenses.format.ExpenseFormatter
import dev.notasafe.feature.expenses.reminder.ReminderScheduler
import java.time.YearMonth
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsável pelo estado consolidado da tela principal de gastos.
 *
 * @property expenseRepository Repositório local Room de despesas.
 * @property securityPreferencesRepository Repositório DataStore de segurança e privacidade.
 * @property reminderScheduler Agendador WorkManager para cancelar/restaurar lembretes.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExpensesDashboardViewModel @Inject constructor(
    private val expenseRepository: ExpenseRepository,
    private val securityPreferencesRepository: SecurityPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val selectedMonthFlow = MutableStateFlow(YearMonth.now())
    private val searchQueryFlow = MutableStateFlow("")
    private val selectedCategoryFlow = MutableStateFlow<ExpenseCategory?>(null)
    private val controlStateFlow = MutableStateFlow(DashboardControlState())

    private val debouncedQueryFlow = searchQueryFlow
        .drop(1)
        .debounce(ExpensesDashboardConstants.SEARCH_DEBOUNCE_MILLIS)
        .onStart { emit(searchQueryFlow.value) }

    private val monthWithExpensesFlow = selectedMonthFlow.flatMapLatest { month ->
        val (startMillis, endMillis) = ExpenseFormatter.monthBoundsEpochMillis(month)
        expenseRepository.observeExpensesInRange(startMillis = startMillis, endMillis = endMillis)
            .map { expenses -> month to expenses }
    }

    private val filterSnapshotFlow = combine(
        searchQueryFlow,
        debouncedQueryFlow,
        selectedCategoryFlow,
    ) { rawQuery, debouncedQuery, category ->
        FilterSnapshot(
            rawQuery = rawQuery,
            debouncedQuery = debouncedQuery,
            selectedCategory = category,
        )
    }

    /**
     * Fluxo de estado observado pela interface do dashboard de gastos.
     */
    val uiState: StateFlow<ExpensesDashboardUiState> = combine(
        monthWithExpensesFlow,
        filterSnapshotFlow,
        securityPreferencesRepository.observePreferences(),
        controlStateFlow,
    ) { monthAndExpenses, filterSnapshot, securityPrefs, control ->
        val (month, allMonthExpenses) = monthAndExpenses
        val filtered = applyFilters(
            expenses = allMonthExpenses,
            query = filterSnapshot.debouncedQuery,
            category = filterSnapshot.selectedCategory,
        )
        ExpensesDashboardUiState(
            selectedMonth = month,
            expenses = filtered,
            monthlySummary = MonthlySummaryCalculator.calculate(allMonthExpenses),
            searchQuery = filterSnapshot.rawQuery,
            selectedCategory = filterSnapshot.selectedCategory,
            securityPreferences = securityPrefs,
            isPrivacyDialogVisible = control.isPrivacyDialogVisible,
            pendingUndoExpense = control.pendingUndoExpense,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(ExpensesDashboardConstants.FLOW_STOP_TIMEOUT_MILLIS),
        initialValue = ExpensesDashboardUiState(),
    )

    /**
     * Processa eventos enviados pela tela de dashboard.
     *
     * @param event Ação disparada pelo usuário.
     * @return Sem retorno.
     */
    fun onEvent(event: ExpensesDashboardEvent) {
        when (event) {
            is ExpensesDashboardEvent.ChangeMonth -> {
                selectedMonthFlow.update { current -> current.plusMonths(event.offsetMonths) }
            }
            is ExpensesDashboardEvent.SearchQueryChanged -> {
                searchQueryFlow.value = event.query
            }
            is ExpensesDashboardEvent.CategorySelected -> {
                selectedCategoryFlow.value = event.category
            }
            is ExpensesDashboardEvent.DeleteExpense -> deleteWithUndo(event.expense)
            ExpensesDashboardEvent.UndoDelete -> restoreLastDeleted()
            ExpensesDashboardEvent.DismissUndo -> {
                controlStateFlow.update { it.copy(pendingUndoExpense = null) }
            }
            ExpensesDashboardEvent.OpenPrivacyDialog -> {
                controlStateFlow.update { it.copy(isPrivacyDialogVisible = true) }
            }
            ExpensesDashboardEvent.DismissPrivacyDialog -> {
                controlStateFlow.update { it.copy(isPrivacyDialogVisible = false) }
            }
            is ExpensesDashboardEvent.ToggleBiometricLock -> {
                viewModelScope.launch {
                    securityPreferencesRepository.setBiometricLockEnabled(event.enabled)
                }
            }
            is ExpensesDashboardEvent.ToggleScreenProtection -> {
                viewModelScope.launch {
                    securityPreferencesRepository.setScreenProtectionEnabled(event.enabled)
                }
            }
            ExpensesDashboardEvent.ClearAllLocalData -> clearAllLocalData()
        }
    }

    /**
     * Remove uma despesa e cancela seu lembrete, preservando cópia em memória para Desfazer.
     *
     * @param expense Despesa selecionada para exclusão.
     * @return Sem retorno.
     */
    private fun deleteWithUndo(expense: Expense) {
        viewModelScope.launch {
            reminderScheduler.cancelReminder(expense.id)
            expenseRepository.deleteExpense(expense.id)
            controlStateFlow.update { it.copy(pendingUndoExpense = expense) }
        }
    }

    /**
     * Reinsere a última despesa removida e reagenda seu lembrete caso aplicável.
     *
     * @return Sem retorno.
     */
    private fun restoreLastDeleted() {
        val toRestore = controlStateFlow.value.pendingUndoExpense ?: return
        viewModelScope.launch {
            val savedId = expenseRepository.saveExpense(toRestore)
            val dueDate = toRestore.dueDateEpochMillis
            if (!toRestore.isPaid && dueDate != null) {
                reminderScheduler.scheduleReminder(expenseId = savedId, dueDateEpochMillis = dueDate)
            }
            controlStateFlow.update { it.copy(pendingUndoExpense = null) }
        }
    }

    /**
     * Apaga todas as despesas locais em conformidade com a LGPD e fecha o diálogo.
     *
     * @return Sem retorno.
     */
    private fun clearAllLocalData() {
        viewModelScope.launch {
            expenseRepository.clearAllExpenses()
            controlStateFlow.update {
                it.copy(isPrivacyDialogVisible = false, pendingUndoExpense = null)
            }
        }
    }

    /**
     * Aplica filtros de categoria e texto de busca sobre as despesas do mês.
     *
     * @param expenses Lista completa do mês consultada no Room.
     * @param query Termo de busca após debounce.
     * @param category Categoria filtrada ou `null` para todas.
     * @return Sublista filtrada pronta para renderização.
     */
    private fun applyFilters(
        expenses: List<Expense>,
        query: String,
        category: ExpenseCategory?,
    ): List<Expense> {
        val byCategory = if (category == null) {
            expenses
        } else {
            expenses.filter { item -> item.category == category }
        }
        val normalizedQuery = query.trim()
        return if (normalizedQuery.isEmpty()) {
            byCategory
        } else {
            byCategory.filter { item ->
                item.merchant.contains(normalizedQuery, ignoreCase = true) ||
                    item.notes.contains(normalizedQuery, ignoreCase = true)
            }
        }
    }

    /**
     * Agrupa o estado de filtro textual e categoria para combinar em um único fluxo.
     */
    private data class FilterSnapshot(
        val rawQuery: String,
        val debouncedQuery: String,
        val selectedCategory: ExpenseCategory?,
    )

    /**
     * Estado interno auxiliar para diálogo de privacidade e restauração de exclusão.
     */
    private data class DashboardControlState(
        val isPrivacyDialogVisible: Boolean = false,
        val pendingUndoExpense: Expense? = null,
    )
}
