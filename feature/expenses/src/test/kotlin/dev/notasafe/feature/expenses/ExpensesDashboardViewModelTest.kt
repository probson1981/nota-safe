/**
 * Testes `:feature:expenses` — Suíte unitária com Turbine para [ExpensesDashboardViewModel].
 *
 * Valida cálculo de resumo mensal, filtro por categoria/busca, exclusão com Desfazer,
 * alternância de preferências DataStore e limpeza completa LGPD.
 *
 * Conteúdo:
 * - [ExpensesDashboardViewModelTest]: testes reativos do dashboard de gastos.
 */
package dev.notasafe.feature.expenses

import app.cash.turbine.test
import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.feature.expenses.dashboard.ExpensesDashboardConstants
import dev.notasafe.feature.expenses.dashboard.ExpensesDashboardEvent
import dev.notasafe.feature.expenses.dashboard.ExpensesDashboardViewModel
import dev.notasafe.feature.expenses.fake.FakeExpenseRepository
import dev.notasafe.feature.expenses.fake.FakeReminderScheduler
import dev.notasafe.feature.expenses.fake.FakeSecurityPreferencesRepository
import java.math.BigDecimal
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Testes reativos garantindo todas as interações do [ExpensesDashboardViewModel].
 */
@OptIn(ExperimentalCoroutinesApi::class)
class ExpensesDashboardViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val currentMonthTimestamp: Long =
        YearMonth.now().atDay(1).atTime(12, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    /**
     * Garante atualização reativa do total mensal, filtros de busca/categoria e Undo na exclusão.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `dashboard filters expenses and supports undo after deletion`() = runTest {
        val repository = FakeExpenseRepository().apply {
            expensesFlow.value = listOf(
                Expense(
                    id = 1L,
                    merchant = "Mercado Central",
                    amount = BigDecimal("120.00"),
                    category = ExpenseCategory.MARKET,
                    dateEpochMillis = currentMonthTimestamp,
                ),
                Expense(
                    id = 2L,
                    merchant = "Drogaria Vida",
                    amount = BigDecimal("80.00"),
                    category = ExpenseCategory.PHARMACY,
                    dateEpochMillis = currentMonthTimestamp,
                ),
            )
        }
        val scheduler = FakeReminderScheduler()
        val viewModel = ExpensesDashboardViewModel(
            expenseRepository = repository,
            securityPreferencesRepository = FakeSecurityPreferencesRepository(),
            reminderScheduler = scheduler,
        )

        viewModel.uiState.test {
            val loaded = awaitItem()
            assertEquals(2, loaded.expenses.size)
            assertEquals(BigDecimal("200.00"), loaded.monthlySummary.totalAmount)

            viewModel.onEvent(ExpensesDashboardEvent.SearchQueryChanged("drogaria"))
            advanceTimeBy(ExpensesDashboardConstants.SEARCH_DEBOUNCE_MILLIS + 50L)
            val searched = expectMostRecentItem()
            assertEquals(1, searched.expenses.size)
            assertEquals("Drogaria Vida", searched.expenses.first().merchant)

            viewModel.onEvent(ExpensesDashboardEvent.SearchQueryChanged(""))
            advanceTimeBy(ExpensesDashboardConstants.SEARCH_DEBOUNCE_MILLIS + 50L)
            val resetSearch = expectMostRecentItem()
            assertEquals(2, resetSearch.expenses.size)

            viewModel.onEvent(ExpensesDashboardEvent.DeleteExpense(resetSearch.expenses.first()))
            val afterDelete = expectMostRecentItem()
            assertEquals(1, afterDelete.expenses.size)
            assertNotNull(afterDelete.pendingUndoExpense)
            assertTrue(scheduler.cancelledIds.isNotEmpty())

            viewModel.onEvent(ExpensesDashboardEvent.UndoDelete)
            val afterUndo = expectMostRecentItem()
            assertEquals(2, afterUndo.expenses.size)

            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Garante alternância das preferências de segurança e exclusão total LGPD.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `privacy controls toggle preferences and clear all expenses`() = runTest {
        val repository = FakeExpenseRepository().apply {
            expensesFlow.value = listOf(
                Expense(
                    id = 1L,
                    merchant = "Padaria",
                    amount = BigDecimal("25.00"),
                    category = ExpenseCategory.FOOD,
                    dateEpochMillis = currentMonthTimestamp,
                ),
            )
        }
        val viewModel = ExpensesDashboardViewModel(
            expenseRepository = repository,
            securityPreferencesRepository = FakeSecurityPreferencesRepository(),
            reminderScheduler = FakeReminderScheduler(),
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assertFalse(initial.securityPreferences.isBiometricLockEnabled)
            assertTrue(initial.securityPreferences.isScreenProtectionEnabled)

            viewModel.onEvent(ExpensesDashboardEvent.ToggleBiometricLock(true))
            viewModel.onEvent(ExpensesDashboardEvent.ToggleScreenProtection(false))
            val prefsUpdated = expectMostRecentItem()
            assertTrue(prefsUpdated.securityPreferences.isBiometricLockEnabled)
            assertFalse(prefsUpdated.securityPreferences.isScreenProtectionEnabled)

            viewModel.onEvent(ExpensesDashboardEvent.ClearAllLocalData)
            val cleared = expectMostRecentItem()
            assertTrue(cleared.expenses.isEmpty())
            assertFalse(cleared.isPrivacyDialogVisible)

            cancelAndIgnoreRemainingEvents()
        }
    }
}
