/**
 * Módulo `:core:database` — Constantes de esquema Room e preferências DataStore.
 *
 * Centraliza nomes de banco, tabelas, colunas e chaves de configuração de segurança
 * para manter consistência entre DAOs, entidades e repositórios.
 *
 * Conteúdo:
 * - [DatabaseConstants]: constantes estruturais do Room e do Jetpack DataStore.
 */
package dev.notasafe.core.database

/**
 * Constantes estruturais da camada de persistência local do NotaSafe.
 */
object DatabaseConstants {
    const val DATABASE_NAME: String = "nota_safe.db"
    const val DATABASE_VERSION: Int = 1
    const val TABLE_EXPENSES: String = "expenses"

    const val COL_ID: String = "id"
    const val COL_MERCHANT: String = "merchant"
    const val COL_AMOUNT_CENTS: String = "amount_cents"
    const val COL_CATEGORY_NAME: String = "category_name"
    const val COL_DATE_EPOCH_MILLIS: String = "date_epoch_millis"
    const val COL_DUE_DATE_EPOCH_MILLIS: String = "due_date_epoch_millis"
    const val COL_IS_PAID: String = "is_paid"
    const val COL_NOTES: String = "notes"

    const val PREFERENCES_FILE_NAME: String = "nota_safe_security_prefs"
    const val KEY_BIOMETRIC_LOCK_ENABLED: String = "biometric_lock_enabled"
    const val KEY_SCREEN_PROTECTION_ENABLED: String = "screen_protection_enabled"
}
