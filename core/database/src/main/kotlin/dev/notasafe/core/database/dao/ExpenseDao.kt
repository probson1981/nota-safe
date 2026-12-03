/**
 * Módulo `:core:database` — DAO Room para consultas reativas e CRUD de despesas.
 *
 * Fornece fluxos ordenados por data para intervalos mensais, busca individual
 * para edição/lembretes e exclusão completa atendendo à LGPD.
 *
 * Conteúdo:
 * - [ExpenseDao]: interface de acesso ao SQLite local gerenciada pelo Room.
 */
package dev.notasafe.core.database.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.notasafe.core.database.DatabaseConstants
import dev.notasafe.core.database.entity.ExpenseEntity
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de acesso aos registros locais de despesas no banco Room.
 */
@Dao
interface ExpenseDao {

    /**
     * Observa todas as despesas compreendidas no intervalo `[startMillis, endMillis)`.
     *
     * @param startMillis Início inclusivo do período em milissegundos Unix.
     * @param endMillis Fim exclusivo do período em milissegundos Unix.
     * @return [Flow] emitindo a lista ordenada da despesa mais recente para a mais antiga.
     */
    @Query(
        """
        SELECT * FROM ${DatabaseConstants.TABLE_EXPENSES}
        WHERE ${DatabaseConstants.COL_DATE_EPOCH_MILLIS} >= :startMillis
            AND ${DatabaseConstants.COL_DATE_EPOCH_MILLIS} < :endMillis
        ORDER BY ${DatabaseConstants.COL_DATE_EPOCH_MILLIS} DESC, ${DatabaseConstants.COL_ID} DESC
        """,
    )
    fun observeExpensesInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<ExpenseEntity>>

    /**
     * Observa continuamente uma despesa específica pelo seu identificador.
     *
     * @param expenseId Identificador da despesa no SQLite.
     * @return [Flow] emitindo a entidade encontrada ou `null` se removida.
     */
    @Query(
        """
        SELECT * FROM ${DatabaseConstants.TABLE_EXPENSES}
        WHERE ${DatabaseConstants.COL_ID} = :expenseId
        LIMIT 1
        """,
    )
    fun observeExpenseById(expenseId: Long): Flow<ExpenseEntity?>

    /**
     * Busca pontualmente uma despesa pelo identificador para uso em Workers em segundo plano.
     *
     * @param expenseId Identificador da despesa no SQLite.
     * @return [ExpenseEntity] encontrada ou `null` caso não exista mais.
     */
    @Query(
        """
        SELECT * FROM ${DatabaseConstants.TABLE_EXPENSES}
        WHERE ${DatabaseConstants.COL_ID} = :expenseId
        LIMIT 1
        """,
    )
    suspend fun getExpenseById(expenseId: Long): ExpenseEntity?

    /**
     * Insere uma nova despesa ou atualiza um registro existente mantendo o ID.
     *
     * @param expense Entidade a persistir no banco local.
     * @return ID do registro gravado (útil para agendamento imediato de lembrete).
     */
    @Upsert
    suspend fun upsertExpense(expense: ExpenseEntity): Long

    /**
     * Remove uma despesa específica do banco local pelo seu identificador.
     *
     * @param expenseId Identificador da despesa a excluir.
     * @return Sem retorno.
     */
    @Query(
        """
        DELETE FROM ${DatabaseConstants.TABLE_EXPENSES}
        WHERE ${DatabaseConstants.COL_ID} = :expenseId
        """,
    )
    suspend fun deleteExpenseById(expenseId: Long)

    /**
     * Apaga todas as despesas armazenadas no banco local (direito de eliminação LGPD).
     *
     * @return Sem retorno.
     */
    @Query("DELETE FROM ${DatabaseConstants.TABLE_EXPENSES}")
    suspend fun clearAllExpenses()
}
