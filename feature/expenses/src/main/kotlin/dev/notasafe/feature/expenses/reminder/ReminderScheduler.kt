/**
 * Módulo `:feature:expenses` — Agendamento de lembretes locais via WorkManager.
 *
 * Desacopla os ViewModels da API concreta do [WorkManager] permitindo uso de fakes
 * nos testes unitários e garantindo agendamento único e cancelável por despesa.
 *
 * Conteúdo:
 * - [ReminderScheduler]: contrato de agendamento e cancelamento de lembretes.
 * - [WorkManagerReminderScheduler]: implementação apoiada em [WorkManager].
 * - [ReminderModule]: módulo Hilt de vinculação da interface à implementação.
 */
package dev.notasafe.feature.expenses.reminder

import android.content.Context
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

private const val WORK_NAME_PREFIX: String = "due_reminder_"
private const val MIN_REMINDER_DELAY_MILLIS: Long = 5_000L

/**
 * Contrato para agendar ou cancelar notificações futuras associadas a uma despesa.
 */
interface ReminderScheduler {

    /**
     * Agenda um lembrete único para a data de vencimento informada.
     *
     * @param expenseId Identificador da despesa no banco local.
     * @param dueDateEpochMillis Instante de vencimento desejado em milissegundos Unix.
     * @return Sem retorno.
     */
    fun scheduleReminder(
        expenseId: Long,
        dueDateEpochMillis: Long,
    )

    /**
     * Cancela qualquer lembrete pendente associado à despesa informada.
     *
     * @param expenseId Identificador da despesa.
     * @return Sem retorno.
     */
    fun cancelReminder(expenseId: Long)
}

/**
 * Implementação de [ReminderScheduler] utilizando trabalhos únicos no [WorkManager].
 *
 * @property context Contexto da aplicação utilizado para obter a instância de [WorkManager].
 */
class WorkManagerReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
) : ReminderScheduler {

    /**
     * Enfileira um [DueReminderWorker] exclusivo por `expenseId` substituindo agendamentos antigos.
     *
     * @param expenseId Identificador da despesa no banco local.
     * @param dueDateEpochMillis Data/hora de vencimento em milissegundos Unix.
     * @return Sem retorno.
     */
    override fun scheduleReminder(
        expenseId: Long,
        dueDateEpochMillis: Long,
    ) {
        val rawDelay = dueDateEpochMillis - System.currentTimeMillis()
        val safeDelayMillis = rawDelay.coerceAtLeast(MIN_REMINDER_DELAY_MILLIS)

        val inputData = Data.Builder()
            .putLong(DueReminderWorker.KEY_EXPENSE_ID, expenseId)
            .build()

        val request = OneTimeWorkRequestBuilder<DueReminderWorker>()
            .setInitialDelay(safeDelayMillis, TimeUnit.MILLISECONDS)
            .setInputData(inputData)
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            "$WORK_NAME_PREFIX$expenseId",
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }

    /**
     * Cancela o trabalho único agendado no [WorkManager] para a despesa especificada.
     *
     * @param expenseId Identificador da despesa.
     * @return Sem retorno.
     */
    override fun cancelReminder(expenseId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("$WORK_NAME_PREFIX$expenseId")
    }
}

/**
 * Módulo Hilt que registra [WorkManagerReminderScheduler] como implementação de [ReminderScheduler].
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class ReminderModule {

    /**
     * Vincula [WorkManagerReminderScheduler] ao contrato [ReminderScheduler].
     *
     * @param implementation Implementação WorkManager gerenciada pelo Hilt.
     * @return Contrato [ReminderScheduler].
     */
    @Binds
    @Singleton
    abstract fun bindReminderScheduler(
        implementation: WorkManagerReminderScheduler,
    ): ReminderScheduler
}
