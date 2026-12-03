/**
 * Módulo `:feature:expenses` — Gerenciador nativo de notificações de vencimento.
 *
 * Cria o canal de notificações requerido a partir do Android 8.0, verifica permissão
 * `POST_NOTIFICATIONS` no Android 13+ e aplica `VISIBILITY_PRIVATE` para evitar
 * exposição de valores financeiros na tela bloqueada.
 *
 * Conteúdo:
 * - [ExpenseNotificationManager]: emissão segura de notificações de lembrete.
 */
package dev.notasafe.feature.expenses.reminder

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.notasafe.core.model.Expense
import dev.notasafe.feature.expenses.format.ExpenseFormatter
import javax.inject.Inject
import javax.inject.Singleton

private const val CHANNEL_ID: String = "nota_safe_due_reminders"
private const val CHANNEL_NAME: String = "Lembretes de Vencimento"
private const val CHANNEL_DESCRIPTION: String = "Alertas locais de contas pendentes cadastradas no NotaSafe"

/**
 * Responsável por configurar o canal e exibir notificações privadas de contas a vencer.
 *
 * @property context Contexto da aplicação injetado pelo Hilt.
 */
@Singleton
class ExpenseNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context,
) {

    /**
     * Garante a criação do canal e exibe o lembrete caso a permissão de notificação esteja ativa.
     *
     * @param expense Despesa pendente cujo vencimento está próximo.
     * @return Sem retorno.
     */
    fun showDueReminder(expense: Expense) {
        if (!hasNotificationPermission()) {
            return
        }
        ensureChannelExists()

        val publicVersion = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("NotaSafe")
            .setContentText("Você tem um lembrete de conta pendente.")
            .build()

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Conta próxima do vencimento")
            .setContentText("${expense.merchant} · ${ExpenseFormatter.formatBrl(expense.amount)}")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(expense.id.toInt(), notification)
    }

    /**
     * Cria ou atualiza o [NotificationChannel] no sistema operacional Android.
     *
     * @return Sem retorno.
     */
    private fun ensureChannelExists() {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_DEFAULT,
        ).apply {
            description = CHANNEL_DESCRIPTION
        }
        manager.createNotificationChannel(channel)
    }

    /**
     * Verifica se o aplicativo possui permissão para exibir notificações no Android 13+.
     *
     * @return `true` se autorizado ou em versões anteriores ao Android 13.
     */
    private fun hasNotificationPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
}
