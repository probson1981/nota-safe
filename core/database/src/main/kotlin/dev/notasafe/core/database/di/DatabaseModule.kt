/**
 * Módulo `:core:database` — Módulos Hilt para provimento do Room, DataStore e Repositórios.
 *
 * Registra em escopo singleton o banco SQLite privado, o DataStore de segurança e os
 * bindings dos contratos públicos consumidos pelas features e pela camada `:app`.
 *
 * Conteúdo:
 * - [DatabaseModule]: provê `NotaSafeDatabase`, `ExpenseDao` e `DataStore<Preferences>`.
 * - [DatabaseBindingsModule]: vincula `ExpenseRepository` e `SecurityPreferencesRepository`.
 */
package dev.notasafe.core.database.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStoreFile
import androidx.room.Room
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.notasafe.core.database.DatabaseConstants
import dev.notasafe.core.database.NotaSafeDatabase
import dev.notasafe.core.database.dao.ExpenseDao
import dev.notasafe.core.database.preferences.DataStoreSecurityPreferencesRepository
import dev.notasafe.core.database.preferences.SecurityPreferencesRepository
import dev.notasafe.core.database.repository.ExpenseRepository
import dev.notasafe.core.database.repository.LocalExpenseRepository
import javax.inject.Singleton

/**
 * Módulo Dagger Hilt que constrói as instâncias singleton de Room e DataStore.
 */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    /**
     * Constrói o banco local [NotaSafeDatabase] dentro do armazenamento privado do aplicativo.
     *
     * @param context Contexto da aplicação fornecido pelo Hilt.
     * @return Instância singleton de [NotaSafeDatabase].
     */
    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
    ): NotaSafeDatabase = Room.databaseBuilder(
        context,
        NotaSafeDatabase::class.java,
        DatabaseConstants.DATABASE_NAME,
    ).build()

    /**
     * Expõe o DAO [ExpenseDao] associado ao banco [NotaSafeDatabase].
     *
     * @param database Banco local previamente inicializado.
     * @return Implementação gerada de [ExpenseDao].
     */
    @Provides
    @Singleton
    fun provideExpenseDao(database: NotaSafeDatabase): ExpenseDao = database.expenseDao()

    /**
     * Cria o arquivo singleton de preferências no Jetpack DataStore.
     *
     * @param context Contexto da aplicação fornecido pelo Hilt.
     * @return Instância singleton de [DataStore] para preferências de segurança.
     */
    @Provides
    @Singleton
    fun provideSecurityDataStore(
        @ApplicationContext context: Context,
    ): DataStore<Preferences> = PreferenceDataStoreFactory.create(
        produceFile = { context.preferencesDataStoreFile(DatabaseConstants.PREFERENCES_FILE_NAME) },
    )
}

/**
 * Módulo Dagger Hilt que vincula as interfaces de repositório às suas implementações locais.
 */
@Module
@InstallIn(SingletonComponent::class)
abstract class DatabaseBindingsModule {

    /**
     * Vincula [LocalExpenseRepository] ao contrato [ExpenseRepository].
     *
     * @param implementation Implementação Room injetada pelo Hilt.
     * @return Contrato [ExpenseRepository].
     */
    @Binds
    @Singleton
    abstract fun bindExpenseRepository(
        implementation: LocalExpenseRepository,
    ): ExpenseRepository

    /**
     * Vincula [DataStoreSecurityPreferencesRepository] ao contrato [SecurityPreferencesRepository].
     *
     * @param implementation Implementação DataStore injetada pelo Hilt.
     * @return Contrato [SecurityPreferencesRepository].
     */
    @Binds
    @Singleton
    abstract fun bindSecurityPreferencesRepository(
        implementation: DataStoreSecurityPreferencesRepository,
    ): SecurityPreferencesRepository
}
