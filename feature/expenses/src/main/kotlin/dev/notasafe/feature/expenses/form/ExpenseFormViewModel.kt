/**
 * Módulo `:feature:expenses` — ViewModel do formulário de despesa e revisão pós-OCR.
 *
 * Carrega uma despesa existente para edição ou pré-preenche dados extraídos via OCR,
 * valida entradas com [ExpenseValidator], grava no Room e agenda/cancela lembretes
 * no WorkManager por meio de [ReminderScheduler].
 *
 * Conteúdo:
 * - [ExpenseFormViewModel]: gerenciador UDF de edição, validação e persistência.
 */
package dev.notasafe.feature.expenses.form

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dev.notasafe.core.database.repository.ExpenseRepository
import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.core.model.ExpenseValidator
import dev.notasafe.feature.expenses.format.ExpenseFormatter
import dev.notasafe.feature.expenses.reminder.ReminderScheduler
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel responsável pelo ciclo de vida completo de criação e edição de uma despesa.
 *
 * @property savedStateHandle Argumentos tipados recebidos da rota de navegação.
 * @property expenseRepository Repositório local Room de despesas.
 * @property reminderScheduler Agendador de notificações de vencimento via WorkManager.
 */
@HiltViewModel
class ExpenseFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val expenseRepository: ExpenseRepository,
    private val reminderScheduler: ReminderScheduler,
) : ViewModel() {

    private val editingExpenseId: Long =
        savedStateHandle.get<Long>(ExpenseFormConstants.ARG_EXPENSE_ID) ?: 0L

    private val _uiState = MutableStateFlow(buildInitialState(savedStateHandle))

    /**
     * Fluxo de estado observado pela tela de formulário.
     */
    val uiState: StateFlow<ExpenseFormUiState> = _uiState.asStateFlow()

    init {
        if (editingExpenseId > 0L) {
            loadExistingExpense(editingExpenseId)
        }
    }

    /**
     * Processa eventos do formulário de cadastro, revisão ou edição.
     *
     * @param event Evento disparado pelos controles da tela.
     * @return Sem retorno.
     */
    fun onEvent(event: ExpenseFormEvent) {
        when (event) {
            is ExpenseFormEvent.MerchantChanged -> {
                _uiState.update {
                    it.copy(
                        merchant = event.value.take(ExpenseFormConstants.MAX_MERCHANT_LENGTH),
                        validationError = null,
                    )
                }
            }
            is ExpenseFormEvent.AmountChanged -> {
                _uiState.update {
                    it.copy(
                        amountInput = event.value.take(ExpenseFormConstants.MAX_AMOUNT_INPUT_LENGTH),
                        validationError = null,
                    )
                }
            }
            is ExpenseFormEvent.CategorySelected -> {
                _uiState.update { it.copy(category = event.category) }
            }
            is ExpenseFormEvent.DateSelected -> {
                _uiState.update { it.copy(dateEpochMillis = event.epochMillis) }
            }
            is ExpenseFormEvent.DueReminderToggled -> {
                _uiState.update { it.copy(hasDueReminder = event.enabled) }
            }
            is ExpenseFormEvent.DueDateSelected -> {
                _uiState.update { it.copy(dueDateEpochMillis = event.epochMillis) }
            }
            is ExpenseFormEvent.NotesChanged -> {
                _uiState.update {
                    it.copy(notes = event.value.take(ExpenseFormConstants.MAX_NOTES_LENGTH))
                }
            }
            ExpenseFormEvent.SaveClicked -> saveExpense()
        }
    }

    /**
     * Constrói o estado inicial a partir de eventual pré-preenchimento vindo do scanner OCR.
     *
     * @param handle [SavedStateHandle] preenchido pelo Navigation Compose.
     * @return Estado inicial [ExpenseFormUiState] pronto para exibição.
     */
    private fun buildInitialState(handle: SavedStateHandle): ExpenseFormUiState {
        val rawMerchant = handle.get<String>(ExpenseFormConstants.ARG_PREFILL_MERCHANT).orEmpty()
        val rawAmount = handle.get<String>(ExpenseFormConstants.ARG_PREFILL_AMOUNT).orEmpty()
        val rawDateIso = handle.get<String>(ExpenseFormConstants.ARG_PREFILL_DATE_ISO)
        val rawCategory = handle.get<String>(ExpenseFormConstants.ARG_PREFILL_CATEGORY_NAME)
        val isFromOcr = handle.get<Boolean>(ExpenseFormConstants.ARG_FROM_OCR) ?: false

        val parsedDateMillis = rawDateIso
            ?.let { ExpenseFormatter.parseIsoDateToEpochMillis(it) }
            ?: System.currentTimeMillis()

        val resolvedCategory = ExpenseCategory.entries
            .firstOrNull { category -> category.name == rawCategory }
            ?: ExpenseCategory.OTHER

        val formattedAmount = rawAmount
            .takeIf { it.isNotBlank() }
            ?.replace('.', ',')
            .orEmpty()

        return ExpenseFormUiState(
            isEditing = editingExpenseId > 0L,
            isFromOcr = isFromOcr,
            merchant = ExpenseValidator.sanitizeMerchant(rawMerchant),
            amountInput = formattedAmount,
            category = resolvedCategory,
            dateEpochMillis = parsedDateMillis,
        )
    }

    /**
     * Carrega os dados de uma despesa existente do Room quando aberta em modo de edição.
     *
     * @param expenseId Identificador do registro no SQLite.
     * @return Sem retorno.
     */
    private fun loadExistingExpense(expenseId: Long) {
        viewModelScope.launch {
            val existing = expenseRepository.getExpenseById(expenseId) ?: return@launch
            _uiState.update { current ->
                current.copy(
                    isEditing = true,
                    merchant = existing.merchant,
                    amountInput = ExpenseFormatter.formatEditableAmount(existing.amount),
                    category = existing.category,
                    dateEpochMillis = existing.dateEpochMillis,
                    hasDueReminder = !existing.isPaid && existing.dueDateEpochMillis != null,
                    dueDateEpochMillis = existing.dueDateEpochMillis ?: current.dueDateEpochMillis,
                    notes = existing.notes,
                )
            }
        }
    }

    /**
     * Valida os campos do formulário, grava no Room e atualiza o WorkManager conforme vencimento.
     *
     * @return Sem retorno.
     */
    private fun saveExpense() {
        val current = _uiState.value
        val sanitizedMerchant = ExpenseValidator.sanitizeMerchant(current.merchant)
        val parsedAmount = ExpenseValidator.parseValidAmount(current.amountInput)

        if (sanitizedMerchant.isEmpty()) {
            _uiState.update { it.copy(validationError = "Informe o nome do estabelecimento ou descrição.") }
            return
        }
        if (parsedAmount == null) {
            _uiState.update { it.copy(validationError = "Informe um valor válido maior que zero.") }
            return
        }

        val dueMillis = if (current.hasDueReminder) current.dueDateEpochMillis else null
        val expense = Expense(
            id = editingExpenseId,
            merchant = sanitizedMerchant,
            amount = parsedAmount,
            category = current.category,
            dateEpochMillis = current.dateEpochMillis,
            dueDateEpochMillis = dueMillis,
            isPaid = !current.hasDueReminder,
            notes = ExpenseValidator.sanitizeNotes(current.notes),
        )

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, validationError = null) }
            val savedId = expenseRepository.saveExpense(expense)
            if (dueMillis != null) {
                reminderScheduler.scheduleReminder(
                    expenseId = savedId,
                    dueDateEpochMillis = dueMillis,
                )
            } else if (editingExpenseId > 0L) {
                reminderScheduler.cancelReminder(editingExpenseId)
            }
            _uiState.update { it.copy(isSaving = false, isSaved = true) }
        }
    }
}
