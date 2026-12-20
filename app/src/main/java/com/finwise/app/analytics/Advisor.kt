package com.finwise.app.analytics

import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.GoalEntity
import com.finwise.app.database.TransactionEntity
import java.math.BigDecimal
import java.time.LocalDate

data class AdvisorInput(
    val transactions: List<TransactionEntity>,
    val categories: List<CategoryEntity>,
    val goals: List<GoalEntity>,
    val currency: String,
    val monthlyBudget: BigDecimal?,
    val today: LocalDate,
)

enum class InsightLevel { GOOD, INFO, WARNING, ALERT }

data class Insight(val level: InsightLevel, val title: String, val text: String)

data class AllocationLine(val label: String, val recommended: BigDecimal, val actual: BigDecimal)

data class AdvisorReport(
    val summary: String,
    val insights: List<Insight>,
    val allocation: List<AllocationLine>,
    val monthlySavingPotential: BigDecimal,
    val projection: List<Pair<Int, BigDecimal>>, // месяцев -> сумма
    val emergencyFundMonths: BigDecimal?,
    val hasData: Boolean,
)

/**
 * Абстракция помощника. Сейчас работает [RuleBasedAdvisor] — локальные правила и статистика.
 * Для интеграции настоящего AI API достаточно реализовать этот интерфейс (например, отправлять
 * агрегированную статистику без личных описаний) и подменить реализацию в AppContainer.
 */
interface Advisor {
    suspend fun analyze(input: AdvisorInput): AdvisorReport
}
