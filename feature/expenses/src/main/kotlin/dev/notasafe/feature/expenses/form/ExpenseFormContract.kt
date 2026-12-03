/**
 * Módulo `:feature:expenses` — Contrato UDF do formulário de despesa (OCR, manual e edição).
 *
 * Define chaves de argumentos de navegação, estado completo do formulário e eventos
 * discretos enviados pela interface ao [ExpenseFormViewModel].
 *
 * Conteúdo:
 * - [ExpenseFormConstants]: nomes de parâmetros de rota e limites de entrada.
 * - [ExpenseFormUiState]: estado imutável exibido na tela de cadastro/revisão.
 * - [ExpenseFormEvent]: ações do usuário sobre campos, datas e salvamento.
 */
package dev.notasafe.feature.expenses.form

import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.core.model.ExpenseConstants

/**
 * Constantes de argumentos de navegação e valores padrão do formulário.
 */
object ExpenseFormConstants {
    const val ARG_EXPENSE_ID: String = "expenseId"
    const val ARG_PREFILL_MERCHANT: String = "prefillMerchant"
    const val ARG_PREFILL_AMOUNT: String = "prefillAmount"
    const val ARG_PREFILL_DATE_ISO: String = "prefillDateIso"
    const val ARG_PREFILL_CATEGORY_NAME: String = "prefillCategoryName"
    const val ARG_FROM_OCR: String = "fromOcr"
    const val DEFAULT_REMINDER_DAYS_AHEAD: Long = 3L
    const val MAX_AMOUNT_INPUT_LENGTH: Int = 12
    const val MILLIS_PER_DAY: Long = 86_400_000L
    const val MAX_MERCHANT_LENGTH: Int = ExpenseConstants.MAX_MERCHANT_LENGTH
    const val MAX_NOTES_LENGTH: Int = ExpenseConstants.MAX_NOTES_LENGTH
}

/**
 * Estado imutável que governa todos os campos e validações da tela de formulário.
 *
 * @property isEditing Indica se está editando um registro já existente no Room.
 * @property isFromOcr Indica se os campos foram pré-preenchidos pelo scanner OCR.
 * @property merchant Nome do estabelecimento digitado ou extraído.
 * @property amountInput Valor monetário textual digitado no formulário.
 * @property category Categoria selecionada para a despesa.
 * @property dateEpochMillis Data da despesa em milissegundos Unix.
 * @property hasDueReminder Indica se a despesa é uma conta pendente com lembrete agendado.
 * @property dueDateEpochMillis Data de vencimento do lembrete em milissegundos Unix.
 * @property notes Observações adicionais opcionais.
 * @property validationError Mensagem de erro de validação exibida ao tentar salvar dados inválidos.
 * @property isSaving Verdadeiro durante persistência no Room e agendamento no WorkManager.
 * @property isSaved Verdadeiro após concluir o salvamento para acionar o retorno na navegação.
 */
data class ExpenseFormUiState(
    val isEditing: Boolean = false,
    val isFromOcr: Boolean = false,
    val merchant: String = "",
    val amountInput: String = "",
    val category: ExpenseCategory = ExpenseCategory.OTHER,
    val dateEpochMillis: Long = System.currentTimeMillis(),
    val hasDueReminder: Boolean = false,
    val dueDateEpochMillis: Long =
        System.currentTimeMillis() +
            (ExpenseFormConstants.DEFAULT_REMINDER_DAYS_AHEAD * ExpenseFormConstants.MILLIS_PER_DAY),
    val notes: String = "",
    val validationError: String? = null,
    val isSaving: Boolean = false,
    val isSaved: Boolean = false,
)

/**
 * Eventos discretos disparados pelos campos e botões do formulário de despesa.
 */
sealed interface ExpenseFormEvent {
    /** Atualiza o nome do estabelecimento. */
    data class MerchantChanged(val value: String) : ExpenseFormEvent

    /** Atualiza o texto do valor monetário. */
    data class AmountChanged(val value: String) : ExpenseFormEvent

    /** Seleciona uma categoria para a despesa. */
    data class CategorySelected(val category: ExpenseCategory) : ExpenseFormEvent

    /** Atualiza a data do gasto a partir do `DatePicker`. */
    data class DateSelected(val epochMillis: Long) : ExpenseFormEvent

    /** Habilita ou desabilita o lembrete de vencimento via WorkManager. */
    data class DueReminderToggled(val enabled: Boolean) : ExpenseFormEvent

    /** Atualiza a data de vencimento do lembrete a partir do `DatePicker`. */
    data class DueDateSelected(val epochMillis: Long) : ExpenseFormEvent

    /** Atualiza o campo de observações. */
    data class NotesChanged(val value: String) : ExpenseFormEvent

    /** Valida e persiste a despesa no banco local. */
    data object SaveClicked : ExpenseFormEvent
}
