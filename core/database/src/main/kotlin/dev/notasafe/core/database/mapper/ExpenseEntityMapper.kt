/**
 * Módulo `:core:database` — Mappers entre entidades SQLite e modelos de domínio.
 *
 * Converte centavos inteiros (`Long`) para [BigDecimal] exato e resolve categorias
 * com fallback seguro para [ExpenseCategory.OTHER].
 *
 * Conteúdo:
 * - [toDomain]: converte [ExpenseEntity] para [Expense].
 * - [toEntity]: converte [Expense] para [ExpenseEntity].
 */
package dev.notasafe.core.database.mapper

import dev.notasafe.core.database.entity.ExpenseEntity
import dev.notasafe.core.model.Expense
import dev.notasafe.core.model.ExpenseCategory
import dev.notasafe.core.model.ExpenseConstants
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Converte uma entidade persistida [ExpenseEntity] no modelo imutável de domínio [Expense].
 *
 * @return Instância de [Expense] com valor reconstruído exatamente a partir dos centavos.
 */
fun ExpenseEntity.toDomain(): Expense {
    val parsedAmount = BigDecimal.valueOf(amountCents)
        .divide(
            BigDecimal.valueOf(ExpenseConstants.CENTS_MULTIPLIER),
            ExpenseConstants.CENTS_DECIMAL_PLACES,
            RoundingMode.HALF_UP,
        )
    val resolvedCategory = ExpenseCategory.entries
        .firstOrNull { category -> category.name == categoryName }
        ?: ExpenseCategory.OTHER

    return Expense(
        id = id,
        merchant = merchant,
        amount = parsedAmount,
        category = resolvedCategory,
        dateEpochMillis = dateEpochMillis,
        dueDateEpochMillis = dueDateEpochMillis,
        isPaid = isPaid,
        notes = notes,
    )
}

/**
 * Converte o modelo de domínio [Expense] em entidade [ExpenseEntity] armazenável no Room.
 *
 * @return Entidade pronta para inserção ou atualização transacional.
 */
fun Expense.toEntity(): ExpenseEntity {
    val cents = amount
        .setScale(ExpenseConstants.CENTS_DECIMAL_PLACES, RoundingMode.HALF_UP)
        .multiply(BigDecimal.valueOf(ExpenseConstants.CENTS_MULTIPLIER))
        .longValueExact()

    return ExpenseEntity(
        id = id,
        merchant = merchant,
        amountCents = cents,
        categoryName = category.name,
        dateEpochMillis = dateEpochMillis,
        dueDateEpochMillis = dueDateEpochMillis,
        isPaid = isPaid,
        notes = notes,
    )
}
