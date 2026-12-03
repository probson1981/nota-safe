/**
 * Módulo `:core:database` — Entidade Room de despesa pessoal.
 *
 * Armazena valores financeiros em centavos (`Long`) para eliminar erros de
 * arredondamento em operações SQL e conversões para o domínio.
 *
 * Conteúdo:
 * - [ExpenseEntity]: tabela `expenses` persistida exclusivamente no aparelho.
 */
package dev.notasafe.core.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.notasafe.core.database.DatabaseConstants

/**
 * Registro persistido de uma despesa pessoal no banco SQLite privado.
 *
 * @property id Chave primária autogerada pelo SQLite.
 * @property merchant Nome sanitizado do estabelecimento ou título do gasto.
 * @property amountCents Valor total em centavos inteiros (`Long`).
 * @property categoryName Nome da enum [dev.notasafe.core.model.ExpenseCategory].
 * @property dateEpochMillis Data do gasto em milissegundos Unix.
 * @property dueDateEpochMillis Data opcional de vencimento em milissegundos Unix.
 * @property isPaid Indica se a despesa já foi paga.
 * @property notes Observações opcionais cadastradas pelo usuário.
 */
@Entity(tableName = DatabaseConstants.TABLE_EXPENSES)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true)
    @ColumnInfo(name = DatabaseConstants.COL_ID)
    val id: Long = 0L,
    @ColumnInfo(name = DatabaseConstants.COL_MERCHANT)
    val merchant: String,
    @ColumnInfo(name = DatabaseConstants.COL_AMOUNT_CENTS)
    val amountCents: Long,
    @ColumnInfo(name = DatabaseConstants.COL_CATEGORY_NAME)
    val categoryName: String,
    @ColumnInfo(name = DatabaseConstants.COL_DATE_EPOCH_MILLIS)
    val dateEpochMillis: Long,
    @ColumnInfo(name = DatabaseConstants.COL_DUE_DATE_EPOCH_MILLIS)
    val dueDateEpochMillis: Long?,
    @ColumnInfo(name = DatabaseConstants.COL_IS_PAID)
    val isPaid: Boolean,
    @ColumnInfo(name = DatabaseConstants.COL_NOTES)
    val notes: String,
)
