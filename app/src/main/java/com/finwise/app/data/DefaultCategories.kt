package com.finwise.app.data

import com.finwise.app.database.BudgetGroup
import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.TxType

object DefaultCategories {
    fun list(): List<CategoryEntity> = listOf(
        CategoryEntity(name = "Продукты", type = TxType.EXPENSE, icon = "food", color = 0xFF4CAF50, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Транспорт", type = TxType.EXPENSE, icon = "transport", color = 0xFF2196F3, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Жильё и аренда", type = TxType.EXPENSE, icon = "home", color = 0xFF795548, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Коммунальные услуги", type = TxType.EXPENSE, icon = "bills", color = 0xFF607D8B, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Связь и интернет", type = TxType.EXPENSE, icon = "phone", color = 0xFF00BCD4, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Здоровье", type = TxType.EXPENSE, icon = "health", color = 0xFFE91E63, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Образование", type = TxType.EXPENSE, icon = "education", color = 0xFF3F51B5, budgetGroup = BudgetGroup.NEED),
        CategoryEntity(name = "Кафе и рестораны", type = TxType.EXPENSE, icon = "cafe", color = 0xFFFF9800, budgetGroup = BudgetGroup.WANT),
        CategoryEntity(name = "Развлечения", type = TxType.EXPENSE, icon = "fun", color = 0xFF9C27B0, budgetGroup = BudgetGroup.WANT),
        CategoryEntity(name = "Покупки", type = TxType.EXPENSE, icon = "shopping", color = 0xFFFF5722, budgetGroup = BudgetGroup.WANT),
        CategoryEntity(name = "Одежда", type = TxType.EXPENSE, icon = "clothes", color = 0xFFCDDC39, budgetGroup = BudgetGroup.WANT),
        CategoryEntity(name = "Подарки", type = TxType.EXPENSE, icon = "gift", color = 0xFFF44336, budgetGroup = BudgetGroup.WANT),
        CategoryEntity(name = "Накопления", type = TxType.EXPENSE, icon = "savings", color = 0xFF009688, budgetGroup = BudgetGroup.SAVING),
        CategoryEntity(name = "Другое", type = TxType.EXPENSE, icon = "other", color = 0xFF9E9E9E, budgetGroup = BudgetGroup.WANT),
        CategoryEntity(name = "Зарплата", type = TxType.INCOME, icon = "salary", color = 0xFF1B8A5A),
        CategoryEntity(name = "Фриланс", type = TxType.INCOME, icon = "work", color = 0xFF26A69A),
        CategoryEntity(name = "Подарки и помощь", type = TxType.INCOME, icon = "gift", color = 0xFFAB47BC),
        CategoryEntity(name = "Прочие доходы", type = TxType.INCOME, icon = "other", color = 0xFF78909C),
    )
}
