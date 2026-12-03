/**
 * Módulo `:core:database` — Contrato e implementação DataStore das preferências de segurança.
 *
 * Persiste de forma assíncrona as configurações de bloqueio biométrico e proteção
 * de tela (`FLAG_SECURE`) utilizando Jetpack DataStore Preferences.
 *
 * Conteúdo:
 * - [SecurityPreferencesRepository]: interface reativa observada pela UI e `MainActivity`.
 * - [DataStoreSecurityPreferencesRepository]: implementação apoiada em `DataStore<Preferences>`.
 */
package dev.notasafe.core.database.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import dev.notasafe.core.database.DatabaseConstants
import dev.notasafe.core.model.SecurityPreferencesState
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Contrato de leitura e atualização das preferências locais de privacidade e segurança.
 */
interface SecurityPreferencesRepository {

    /**
     * Observa continuamente as preferências de segurança salvas no DataStore.
     *
     * @return [Flow] emitindo [SecurityPreferencesState] atualizado.
     */
    fun observePreferences(): Flow<SecurityPreferencesState>

    /**
     * Habilita ou desabilita a exigência de biometria/PIN ao abrir o aplicativo.
     *
     * @param enabled `true` para exigir desbloqueio; `false` para abrir diretamente.
     * @return Sem retorno.
     */
    suspend fun setBiometricLockEnabled(enabled: Boolean)

    /**
     * Habilita ou desabilita `FLAG_SECURE` na janela principal do aplicativo.
     *
     * @param enabled `true` para proteger capturas e miniaturas; `false` para liberar.
     * @return Sem retorno.
     */
    suspend fun setScreenProtectionEnabled(enabled: Boolean)
}

/**
 * Implementação padrão de [SecurityPreferencesRepository] utilizando Jetpack DataStore.
 *
 * @property dataStore Instância singleton de preferências gerenciada pelo Hilt.
 */
class DataStoreSecurityPreferencesRepository @Inject constructor(
    private val dataStore: DataStore<Preferences>,
) : SecurityPreferencesRepository {

    private companion object {
        val KEY_BIOMETRIC_LOCK = booleanPreferencesKey(DatabaseConstants.KEY_BIOMETRIC_LOCK_ENABLED)
        val KEY_SCREEN_PROTECTION = booleanPreferencesKey(DatabaseConstants.KEY_SCREEN_PROTECTION_ENABLED)
    }

    /**
     * Observa as chaves de biometria e proteção de tela com valores padrão seguros.
     *
     * @return [Flow] emitindo o estado consolidado de [SecurityPreferencesState].
     */
    override fun observePreferences(): Flow<SecurityPreferencesState> =
        dataStore.data.map { prefs ->
            SecurityPreferencesState(
                isBiometricLockEnabled = prefs[KEY_BIOMETRIC_LOCK] ?: false,
                isScreenProtectionEnabled = prefs[KEY_SCREEN_PROTECTION] ?: true,
            )
        }

    /**
     * Persiste a escolha do usuário quanto ao bloqueio por biometria/PIN.
     *
     * @param enabled Novo estado booleano desejado.
     * @return Sem retorno.
     */
    override suspend fun setBiometricLockEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_BIOMETRIC_LOCK] = enabled
        }
    }

    /**
     * Persiste a escolha do usuário quanto à proteção de capturas via `FLAG_SECURE`.
     *
     * @param enabled Novo estado booleano desejado.
     * @return Sem retorno.
     */
    override suspend fun setScreenProtectionEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[KEY_SCREEN_PROTECTION] = enabled
        }
    }
}
