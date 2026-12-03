/**
 * Módulo `:feature:expenses` — Tela de cadastro, revisão pós-OCR e edição de despesa.
 *
 * Permite revisar campos extraídos pelo ML Kit ou preencher um gasto manualmente,
 * selecionar categoria e datas em `DatePickerDialog` Material 3 e agendar lembretes
 * de vencimento solicitando `POST_NOTIFICATIONS` no Android 13+.
 *
 * Conteúdo:
 * - [ExpenseFormScreen]: ponto de entrada conectado ao [ExpenseFormViewModel].
 * - [ExpenseFormContent]: layout stateless da tela de formulário.
 */
package dev.notasafe.feature.expenses.form

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.feature.expenses.format.ExpenseFormatter

private val SCREEN_PADDING = 16.dp
private val SECTION_SPACING = 14.dp
private val SMALL_SPACING = 8.dp
private val INPUT_CORNER_RADIUS = 14.dp
private const val NOTES_MAX_LINES: Int = 3

/**
 * Tela stateful do formulário conectada ao [ExpenseFormViewModel] via Hilt.
 *
 * @param onBackClick Callback acionado ao voltar sem salvar.
 * @param onSaved Callback acionado após gravar a despesa com sucesso.
 * @param modifier Modificador Compose opcional.
 * @param viewModel Instância de [ExpenseFormViewModel] gerenciada pelo Hilt.
 * @return Sem retorno (componente visual Composable).
 */
@Composable
fun ExpenseFormScreen(
    onBackClick: () -> Unit,
    onSaved: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ExpenseFormViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) {
            onSaved()
        }
    }

    ExpenseFormContent(
        uiState = uiState,
        onEvent = viewModel::onEvent,
        onBackClick = onBackClick,
        modifier = modifier,
    )
}

/**
 * Conteúdo stateless do formulário de despesa facilitando validação e composição limpa.
 *
 * @param uiState Estado atual do formulário.
 * @param onEvent Despachante de eventos para o ViewModel.
 * @param onBackClick Callback de retorno à tela anterior.
 * @param modifier Modificador Compose opcional.
 * @return Sem retorno (componente visual Composable).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseFormContent(
    uiState: ExpenseFormUiState,
    onEvent: (ExpenseFormEvent) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showExpenseDatePicker by remember { mutableStateOf(false) }
    var showDueDatePicker by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            onEvent(ExpenseFormEvent.DueReminderToggled(true))
        }
    }

    if (showExpenseDatePicker) {
        DatePickerModal(
            initialMillis = uiState.dateEpochMillis,
            onDateSelected = { millis ->
                onEvent(ExpenseFormEvent.DateSelected(millis))
                showExpenseDatePicker = false
            },
            onDismiss = { showExpenseDatePicker = false },
        )
    }

    if (showDueDatePicker) {
        DatePickerModal(
            initialMillis = uiState.dueDateEpochMillis,
            onDateSelected = { millis ->
                onEvent(ExpenseFormEvent.DueDateSelected(millis))
                showDueDatePicker = false
            },
            onDismiss = { showDueDatePicker = false },
        )
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (uiState.isEditing) "Editar Gasto" else "Registrar Gasto",
                        fontWeight = FontWeight.Bold,
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Voltar",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(SECTION_SPACING),
        ) {
            if (uiState.isFromOcr) {
                Surface(
                    shape = RoundedCornerShape(INPUT_CORNER_RADIUS),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                ) {
                    Text(
                        text = "Dados extraídos localmente via ML Kit OCR. Confira os valores antes de salvar.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(SECTION_SPACING),
                    )
                }
            }

            OutlinedTextField(
                value = uiState.merchant,
                onValueChange = { onEvent(ExpenseFormEvent.MerchantChanged(it)) },
                label = { Text("Estabelecimento ou descrição") },
                singleLine = true,
                shape = RoundedCornerShape(INPUT_CORNER_RADIUS),
                modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
                value = uiState.amountInput,
                onValueChange = { onEvent(ExpenseFormEvent.AmountChanged(it)) },
                label = { Text("Valor (R$)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                shape = RoundedCornerShape(INPUT_CORNER_RADIUS),
                modifier = Modifier.fillMaxWidth(),
            )

            CategoryDropdown(
                selectedCategory = uiState.category,
                onCategorySelected = { onEvent(ExpenseFormEvent.CategorySelected(it)) },
            )

            OutlinedButton(
                onClick = { showExpenseDatePicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarToday,
                    contentDescription = null,
                    modifier = Modifier.padding(end = SMALL_SPACING),
                )
                Text("Data da compra: ${ExpenseFormatter.formatDate(uiState.dateEpochMillis)}")
            }

            Surface(
                shape = RoundedCornerShape(INPUT_CORNER_RADIUS),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(SECTION_SPACING),
                    verticalArrangement = Arrangement.spacedBy(SMALL_SPACING),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Lembrete de vencimento",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "Agenda notificação local via WorkManager.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = uiState.hasDueReminder,
                            onCheckedChange = { wantEnabled ->
                                if (!wantEnabled) {
                                    onEvent(ExpenseFormEvent.DueReminderToggled(false))
                                } else if (
                                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                    ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) != PackageManager.PERMISSION_GRANTED
                                ) {
                                    notificationPermissionLauncher.launch(
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    )
                                } else {
                                    onEvent(ExpenseFormEvent.DueReminderToggled(true))
                                }
                            },
                        )
                    }

                    if (uiState.hasDueReminder) {
                        OutlinedButton(
                            onClick = { showDueDatePicker = true },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                modifier = Modifier.padding(end = SMALL_SPACING),
                            )
                            Text("Vencimento: ${ExpenseFormatter.formatDate(uiState.dueDateEpochMillis)}")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = uiState.notes,
                onValueChange = { onEvent(ExpenseFormEvent.NotesChanged(it)) },
                label = { Text("Observações (opcional)") },
                maxLines = NOTES_MAX_LINES,
                shape = RoundedCornerShape(INPUT_CORNER_RADIUS),
                modifier = Modifier.fillMaxWidth(),
            )

            uiState.validationError?.let { error ->
                Text(
                    text = error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }

            Button(
                onClick = { onEvent(ExpenseFormEvent.SaveClicked) },
                enabled = !uiState.isSaving,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(if (uiState.isSaving) "Salvando..." else "Salvar Gasto")
            }
        }
    }
}

/**
 * Menu suspenso Material 3 para seleção da categoria do gasto.
 *
 * @param selectedCategory Categoria atualmente selecionada.
 * @param onCategorySelected Callback disparado ao escolher outra categoria.
 * @return Sem retorno (componente visual Composable).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategoryDropdown(
    selectedCategory: ExpenseCategory,
    onCategorySelected: (ExpenseCategory) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selectedCategory.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Categoria") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = RoundedCornerShape(INPUT_CORNER_RADIUS),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ExpenseCategory.entries.forEach { category ->
                DropdownMenuItem(
                    text = { Text(category.label) },
                    onClick = {
                        onCategorySelected(category)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * Diálogo Material 3 de seleção de data convertendo o retorno UTC para fuso horário local.
 *
 * @param initialMillis Data inicial pré-selecionada em milissegundos Unix.
 * @param onDateSelected Callback com o timestamp normalizado após confirmação.
 * @param onDismiss Callback para fechar o seletor sem alterações.
 * @return Sem retorno (componente visual Composable).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DatePickerModal(
    initialMillis: Long,
    onDateSelected: (Long) -> Unit,
    onDismiss: () -> Unit,
) {
    val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val selected = datePickerState.selectedDateMillis
                    if (selected != null) {
                        onDateSelected(ExpenseFormatter.normalizeDatePickerUtcMillis(selected))
                    } else {
                        onDismiss()
                    }
                },
            ) {
                Text("Confirmar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        },
    ) {
        DatePicker(state = datePickerState)
    }
}
