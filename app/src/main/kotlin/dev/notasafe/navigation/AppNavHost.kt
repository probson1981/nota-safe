/**
 * Módulo `:app` — Grafo de navegação principal conectando Dashboard, Scanner e Formulário.
 *
 * Integra `:feature:expenses` e `:feature:scanner` em um `NavHost` type-safe.
 *
 * Conteúdo:
 * - [AppNavHost]: navegador raiz da aplicação NotaSafe.
 */
package dev.notasafe.navigation

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.notasafe.feature.expenses.dashboard.ExpensesDashboardScreen
import dev.notasafe.feature.expenses.form.ExpenseFormScreen
import dev.notasafe.feature.scanner.ReceiptScannerScreen

/**
 * Coordena as transições entre Dashboard, Scanner CameraX/OCR e Formulário de Gastos.
 *
 * @param isBiometricAvailable Indica ao dashboard se o dispositivo suporta bloqueio biométrico.
 * @param modifier Modificador Compose opcional.
 * @param navController Controlador de navegação gerenciado pelo Compose.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun AppNavHost(
    isBiometricAvailable: Boolean,
    modifier: Modifier = Modifier,
    navController: NavHostController = rememberNavController(),
) {
    NavHost(
        navController = navController,
        startDestination = ExpensesRoute,
        modifier = modifier,
    ) {
        composable<ExpensesRoute> {
            ExpensesDashboardScreen(
                isBiometricAvailable = isBiometricAvailable,
                onScanReceiptClick = {
                    navController.navigate(ScannerRoute)
                },
                onAddManualClick = {
                    navController.navigate(ExpenseFormRoute())
                },
                onExpenseClick = { expenseId ->
                    navController.navigate(ExpenseFormRoute(expenseId = expenseId))
                },
            )
        }

        composable<ScannerRoute> {
            ReceiptScannerScreen(
                onBackClick = { navController.navigateUp() },
                onReceiptParsed = { parsed ->
                    navController.navigate(
                        ExpenseFormRoute(
                            prefillMerchant = parsed.merchant,
                            prefillAmount = parsed.totalAmount?.toPlainString(),
                            prefillDateIso = parsed.dateIso,
                            prefillCategoryName = parsed.suggestedCategory.name,
                            fromOcr = true,
                        ),
                    ) {
                        popUpTo<ScannerRoute> { inclusive = true }
                    }
                },
            )
        }

        composable<ExpenseFormRoute> {
            ExpenseFormScreen(
                onBackClick = { navController.navigateUp() },
                onSaved = { navController.navigateUp() },
            )
        }
    }
}
