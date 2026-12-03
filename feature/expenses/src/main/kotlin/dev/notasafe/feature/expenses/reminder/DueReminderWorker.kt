/**
 * Módulo `:feature:expenses` — Worker Hilt executado em segundo plano pelo WorkManager.
 *
 * Consulta o repositório local pelo ID da despesa e dispara o lembrete somente se
 * o registro ainda existir e permanecer marcado como pendente (`!isPaid`).
 *
 * Conteúdo:
 * - [DueReminderWorker]: implementação [CoroutineWorker] anotada com `@HiltWorker`.
 */
package dev.notasafe.feature.expenses.reminder

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import dev.notasafe.core.database.repository.ExpenseRepository

/**
 * Worker agendado para notificar o usuário sobre o vencimento de uma conta pendente.
 *
 * @property expenseRepository Repositório local Room consultado no momento da execução.
 * @property notificationManager Gerenciador responsável por emitir a notificação privada.
 */
@HiltWorker
class DueReminderWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val expenseRepository: ExpenseRepository,
    private val notificationManager: ExpenseNotificationManager,
) : CoroutineWorker(appContext, workerParams) {

    /**
     * Chaves de entrada e constantes auxiliares utilizadas no `Data` do Worker.
     */
    companion object {
        const val KEY_EXPENSE_ID: String = "expense_id"
        private const val INVALID_EXPENSE_ID: Long = -1L
    }

    /**
     * Executa o trabalho em segundo plano verificando o estado atual da despesa no Room.
     *
     * @return [Result.success] após processar ou ignorar despesas já quitadas/excluídas.
     */
    override suspend fun doWork(): Result {
        val expenseId = inputData.getLong(KEY_EXPENSE_ID, INVALID_EXPENSE_ID)
        if (expenseId <= 0L) {
            return Result.success()
        }

        val expense = expenseRepository.getExpenseById(expenseId) ?: return Result.success()
        if (!expense.isPaid && expense.dueDateEpochMillis != null) {
            notificationManager.showDueReminder(expense)
        }
        return Result.success()
    }
}
