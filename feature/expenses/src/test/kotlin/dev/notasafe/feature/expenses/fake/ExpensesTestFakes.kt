/**
 * Testes `:feature:expenses` — Fakes em memória para repositório, preferências e lembretes.
 *
 * Isolam os testes unitários dos ViewModels de Room, DataStore e WorkManager reais.
 *
 * Conteúdo:
 * - [FakeExpenseRepository]: repositório em memória com emissão reativa por intervalo.
 * - [FakeSecurityPreferencesRepository]: estado em memória de biometria e `FLAG_SECURE`.
 * - [FakeReminderScheduler]: registrador em memória de agendamentos e cancelamentos.
 */
package dev.notasafe.feature.expenses.fake

import dev.notasafe.core.database.preferences.SecurityPreferencesRepository
import dev.notasafe.core.database.repository.ExpenseRepository
import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.SecurityPreferencesState
import dev.notasafe.feature.expenses.reminder.ReminderScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/**
 * Repositório simulado em memória para testes dos ViewModels de despesas.
 */
class FakeExpenseRepository : ExpenseRepository {

    private var nextId: Long = 1L
    val expensesFlow = MutableStateFlow<List<Expense>>(emptyList())

    /**
     * Observa as despesas em memória compreendidas no intervalo informado.
     *
     * @param startMillis Início inclusivo do período.
     * @param endMillis Fim exclusivo do período.
     * @return [Flow] filtrando e ordenando a lista em memória.
     */
    override fun observeExpensesInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<Expense>> =
        expensesFlow.map { items ->
            items
                .filter { it.dateEpochMillis >= startMillis && it.dateEpochMillis < endMillis }
                .sortedByDescending { it.dateEpochMillis }
        }

    /**
     * Busca uma despesa pelo identificador na lista em memória.
     *
     * @param expenseId Identificador desejado.
     * @return [Expense] encontrada ou `null`.
     */
    override suspend fun getExpenseById(expenseId: Long): Expense? =
        expensesFlow.value.firstOrNull { it.id == expenseId }

    /**
     * Insere ou atualiza a despesa na lista em memória atribuindo ID sequencial quando novo.
     *
     * @param expense Despesa a persistir.
     * @return ID final persistido.
     */
    override suspend fun saveExpense(expense: Expense): Long {
        val assignedId = if (expense.id > 0L) expense.id else nextId++
        val saved = expense.copy(id = assignedId)
        val remaining = expensesFlow.value.filterNot { it.id == assignedId }
        expensesFlow.value = remaining + saved
        return assignedId
    }

    /**
     * Remove a despesa correspondente da lista em memória.
     *
     * @param expenseId Identificador da despesa a remover.
     * @return Sem retorno.
     */
    override suspend fun deleteExpense(expenseId: Long) {
        expensesFlow.value = expensesFlow.value.filterNot { it.id == expenseId }
    }

    /**
     * Remove todas as despesas da lista em memória.
     *
     * @return Sem retorno.
     */
    override suspend fun clearAllExpenses() {
        expensesFlow.value = emptyList()
    }
}

/**
 * Implementação em memória de [SecurityPreferencesRepository] para testes unitários.
 */
class FakeSecurityPreferencesRepository : SecurityPreferencesRepository {

    val preferencesFlow = MutableStateFlow(SecurityPreferencesState())

    /**
     * Observa o estado atual das preferências de segurança.
     *
     * @return [Flow] emitindo [SecurityPreferencesState].
     */
    override fun observePreferences(): Flow<SecurityPreferencesState> = preferencesFlow

    /**
     * Atualiza a preferência de bloqueio biométrico em memória.
     *
     * @param enabled Novo estado booleano.
     * @return Sem retorno.
     */
    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        preferencesFlow.value = preferencesFlow.value.copy(isBiometricLockEnabled = enabled)
    }

    /**
     * Atualiza a preferência de proteção de tela em memória.
     *
     * @param enabled Novo estado booleano.
     * @return Sem retorno.
     */
    override suspend fun setScreenProtectionEnabled(enabled: Boolean) {
        preferencesFlow.value = preferencesFlow.value.copy(isScreenProtectionEnabled = enabled)
    }
}

/**
 * Agendador fake que registra chamadas de agendamento e cancelamento para asserções.
 */
class FakeReminderScheduler : ReminderScheduler {

    val scheduledReminders: MutableMap<Long, Long> = mutableMapOf()
    val cancelledIds: MutableList<Long> = mutableListOf()

    /**
     * Registra o agendamento de lembrete em memória.
     *
     * @param expenseId Identificador da despesa.
     * @param dueDateEpochMillis Data de vencimento configurada.
     * @return Sem retorno.
     */
    override fun scheduleReminder(
        expenseId: Long,
        dueDateEpochMillis: Long,
    ) {
        scheduledReminders[expenseId] = dueDateEpochMillis
    }

    /**
     * Registra o cancelamento de lembrete em memória.
     *
     * @param expenseId Identificador da despesa.
     * @return Sem retorno.
     */
    override fun cancelReminder(expenseId: Long) {
        scheduledReminders.remove(expenseId)
        cancelledIds.add(expenseId)
    }
}
