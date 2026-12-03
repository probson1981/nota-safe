/**
 * Testes `:feature:expenses` — Suíte unitária com Turbine para [ExpenseFormViewModel].
 *
 * Valida pré-preenchimento pós-OCR, validação de campos obrigatórios, salvamento
 * no repositório e agendamento de lembrete no [FakeReminderScheduler].
 *
 * Conteúdo:
 * - [ExpenseFormViewModelTest]: testes reativos do formulário de despesa.
 */
package dev.notasafe.feature.expenses

import androidx.lifecycle.SavedStateHandle
import app.cash.turbine.test
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.feature.expenses.fake.FakeExpenseRepository
import dev.notasafe.feature.expenses.fake.FakeReminderScheduler
import dev.notasafe.feature.expenses.form.ExpenseFormConstants
import dev.notasafe.feature.expenses.form.ExpenseFormEvent
import dev.notasafe.feature.expenses.form.ExpenseFormViewModel
import java.math.BigDecimal
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Testes unitários verificando pré-preenchimento OCR, validação e lembretes no [ExpenseFormViewModel].
 */
class ExpenseFormViewModelTest {

    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /**
     * Garante que dados vindos do OCR pré-preenchem o formulário e agendam lembrete ao salvar.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `ocr prefill populates fields and saves expense with scheduled reminder`() = runTest {
        val repository = FakeExpenseRepository()
        val scheduler = FakeReminderScheduler()
        val handle = SavedStateHandle(
            mapOf(
                ExpenseFormConstants.ARG_PREFILL_MERCHANT to "Drogaria Central",
                ExpenseFormConstants.ARG_PREFILL_AMOUNT to "89.50",
                ExpenseFormConstants.ARG_PREFILL_DATE_ISO to "2026-12-01",
                ExpenseFormConstants.ARG_PREFILL_CATEGORY_NAME to ExpenseCategory.PHARMACY.name,
                ExpenseFormConstants.ARG_FROM_OCR to true,
            ),
        )
        val viewModel = ExpenseFormViewModel(
            savedStateHandle = handle,
            expenseRepository = repository,
            reminderScheduler = scheduler,
        )

        viewModel.uiState.test {
            val initial = awaitItem()
            assertTrue(initial.isFromOcr)
            assertEquals("Drogaria Central", initial.merchant)
            assertEquals("89,50", initial.amountInput)
            assertEquals(ExpenseCategory.PHARMACY, initial.category)

            viewModel.onEvent(ExpenseFormEvent.DueReminderToggled(true))
            viewModel.onEvent(ExpenseFormEvent.SaveClicked)

            val savedState = expectMostRecentItem()
            assertTrue(savedState.isSaved)
            assertEquals(1, repository.expensesFlow.value.size)
            assertEquals(BigDecimal("89.50"), repository.expensesFlow.value.first().amount)
            assertEquals(1, scheduler.scheduledReminders.size)

            cancelAndIgnoreRemainingEvents()
        }
    }

    /**
     * Garante rejeição de salvamento quando estabelecimento ou valor forem inválidos.
     *
     * @return Sem retorno (validação por asserções).
     */
    @Test
    fun `save with blank merchant or invalid amount exposes validation error`() = runTest {
        val repository = FakeExpenseRepository()
        val viewModel = ExpenseFormViewModel(
            savedStateHandle = SavedStateHandle(),
            expenseRepository = repository,
            reminderScheduler = FakeReminderScheduler(),
        )

        viewModel.uiState.test {
            awaitItem()
            viewModel.onEvent(ExpenseFormEvent.SaveClicked)
            val merchantError = expectMostRecentItem()
            assertNotNull(merchantError.validationError)

            viewModel.onEvent(ExpenseFormEvent.MerchantChanged("Padaria"))
            viewModel.onEvent(ExpenseFormEvent.AmountChanged("0"))
            viewModel.onEvent(ExpenseFormEvent.SaveClicked)
            val amountError = expectMostRecentItem()
            assertNotNull(amountError.validationError)
            assertTrue(repository.expensesFlow.value.isEmpty())

            cancelAndIgnoreRemainingEvents()
        }
    }
}
