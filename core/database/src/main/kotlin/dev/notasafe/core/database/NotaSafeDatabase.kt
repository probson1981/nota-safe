/**
 * Módulo `:core:database` — Definição principal do banco local Room do NotaSafe.
 *
 * Registra as entidades armazenadas no armazenamento privado do aplicativo.
 *
 * Conteúdo:
 * - [NotaSafeDatabase]: classe abstrata `RoomDatabase`.
 */
package dev.notasafe.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.notasafe.core.database.dao.ExpenseDao
import dev.notasafe.core.database.entity.ExpenseEntity

/**
 * Banco SQLite privado gerenciado pelo Room para despesas pessoais.
 */
@Database(
    entities = [ExpenseEntity::class],
    version = DatabaseConstants.DATABASE_VERSION,
    exportSchema = false,
)
abstract class NotaSafeDatabase : RoomDatabase() {

    /**
     * Fornece o DAO gerado para operações sobre despesas pessoais.
     *
     * @return Instância concreta de [ExpenseDao].
     */
    abstract fun expenseDao(): ExpenseDao
}
