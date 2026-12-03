/**
 * Módulo `:core:database` — Repositório local de despesas pessoais.
 *
 * Desacopla as features e Workers da implementação direta do Room, oferecendo
 * interface testável com fakes em memória.
 *
 * Conteúdo:
 * - [ExpenseRepository]: contrato público de leitura e persistência de despesas.
 * - [LocalExpenseRepository]: implementação padrão apoiada em [ExpenseDao].
 */
package dev.notasafe.core.database.repository

import dev.notasafe.core.database.dao.ExpenseDao
import dev.notasafe.core.database.mapper.toDomain
import dev.notasafe.core.database.mapper.toEntity
import dev.notasafe.core.model.Expense
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Contrato de acesso aos gastos armazenados localmente no dispositivo.
 */
interface ExpenseRepository {

    /**
     * Observa as despesas pertencentes ao intervalo `[startMillis, endMillis)`.
     *
     * @param startMillis Início inclusivo do mês em milissegundos Unix.
     * @param endMillis Fim exclusivo do mês em milissegundos Unix.
     * @return [Flow] reativo com a lista de [Expense] no domínio.
     */
    fun observeExpensesInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<Expense>>

    /**
     * Busca uma despesa pontual pelo seu identificador.
     *
     * @param expenseId Identificador da despesa no banco local.
     * @return Instância de [Expense] ou `null` se não encontrada.
     */
    suspend fun getExpenseById(expenseId: Long): Expense?

    /**
     * Insere ou atualiza uma despesa e retorna o identificador persistido.
     *
     * @param expense Despesa de domínio validada para gravação.
     * @return Identificador da despesa no banco local.
     */
    suspend fun saveExpense(expense: Expense): Long

    /**
     * Exclui uma despesa específica pelo seu identificador.
     *
     * @param expenseId Identificador da despesa a remover.
     * @return Sem retorno.
     */
    suspend fun deleteExpense(expenseId: Long)

    /**
     * Apaga todas as despesas armazenadas localmente (direito LGPD de eliminação).
     *
     * @return Sem retorno.
     */
    suspend fun clearAllExpenses()
}

/**
 * Implementação padrão de [ExpenseRepository] utilizando o [ExpenseDao] do Room.
 *
 * @property expenseDao DAO responsável pela persistência em SQLite.
 */
class LocalExpenseRepository @Inject constructor(
    private val expenseDao: ExpenseDao,
) : ExpenseRepository {

    /**
     * Observa despesas do período convertendo as entidades do Room para modelos de domínio.
     *
     * @param startMillis Início inclusivo do período em milissegundos.
     * @param endMillis Fim exclusivo do período em milissegundos.
     * @return [Flow] emitindo a lista de [Expense].
     */
    override fun observeExpensesInRange(
        startMillis: Long,
        endMillis: Long,
    ): Flow<List<Expense>> =
        expenseDao.observeExpensesInRange(startMillis = startMillis, endMillis = endMillis)
            .map { entities -> entities.map { entity -> entity.toDomain() } }

    /**
     * Recupera uma despesa por identificador convertendo para o domínio.
     *
     * @param expenseId Identificador único no banco local.
     * @return [Expense] encontrada ou `null`.
     */
    override suspend fun getExpenseById(expenseId: Long): Expense? =
        expenseDao.getExpenseById(expenseId)?.toDomain()

    /**
     * Salva ou atualiza uma despesa garantindo retorno de identificador consistente.
     *
     * @param expense Despesa validada a gravar no SQLite.
     * @return ID final persistido (mantém `expense.id` em atualizações).
     */
    override suspend fun saveExpense(expense: Expense): Long {
        val insertedId = expenseDao.upsertExpense(expense.toEntity())
        return if (expense.id > 0L) expense.id else insertedId
    }

    /**
     * Remove uma despesa específica do banco local.
     *
     * @param expenseId Identificador da despesa.
     * @return Sem retorno.
     */
    override suspend fun deleteExpense(expenseId: Long) {
        expenseDao.deleteExpenseById(expenseId)
    }

    /**
     * Remove todas as despesas gravadas no dispositivo.
     *
     * @return Sem retorno.
     */
    override suspend fun clearAllExpenses() {
        expenseDao.clearAllExpenses()
    }
}
