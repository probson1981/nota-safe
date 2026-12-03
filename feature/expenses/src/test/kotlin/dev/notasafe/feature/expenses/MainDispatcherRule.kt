/**
 * Testes `:feature:expenses` — Regra JUnit para substituir `Dispatchers.Main`.
 *
 * Garante execução determinística do `viewModelScope` usando [UnconfinedTestDispatcher].
 *
 * Conteúdo:
 * - [MainDispatcherRule]: regra JUnit aplicada nos testes de ViewModels.
 */
package dev.notasafe.feature.expenses

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.rules.TestWatcher
import org.junit.runner.Description

/**
 * Regra JUnit que configura e restaura `Dispatchers.Main` em torno de cada teste.
 *
 * @property testDispatcher Dispatcher de teste utilizado durante a execução.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    val testDispatcher: TestDispatcher = UnconfinedTestDispatcher(),
) : TestWatcher() {

    /**
     * Define [testDispatcher] como dispatcher principal antes de cada teste.
     *
     * @param description Metadados JUnit do caso de teste.
     * @return Sem retorno.
     */
    override fun starting(description: Description) {
        Dispatchers.setMain(testDispatcher)
    }

    /**
     * Restaura o dispatcher principal original após o término do teste.
     *
     * @param description Metadados JUnit do caso de teste.
     * @return Sem retorno.
     */
    override fun finished(description: Description) {
        Dispatchers.resetMain()
    }
}
