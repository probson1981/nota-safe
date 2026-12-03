/**
 * Módulo `:app` — Classe Application raiz da aplicação NotaSafe.
 *
 * Inicializa o contêiner Hilt e configura o WorkManager manualmente com
 * [HiltWorkerFactory] para suportar injeção de dependências em `@HiltWorker`.
 *
 * Conteúdo:
 * - [NotaSafeApp]: classe Application implementando [Configuration.Provider].
 */
package dev.notasafe

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Ponto de entrada de processo responsável por configurar Hilt e WorkManager.
 */
@HiltAndroidApp
class NotaSafeApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    /**
     * Fornece a configuração customizada do WorkManager com suporte a injeção Hilt.
     */
    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()
}
