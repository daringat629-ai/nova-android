package com.finwise.app.analytics

import com.finwise.app.database.BudgetGroup
import com.finwise.app.database.TxType
import com.finwise.app.domain.FinanceCalculator as C
import com.finwise.app.utils.Money
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.YearMonth

class RuleBasedAdvisor : Advisor {

    override suspend fun analyze(input: AdvisorInput): AdvisorReport {
        val cur = input.currency
        val txs = C.inCurrency(input.transactions, cur)
        val month = YearMonth.from(input.today)
        val thisM = C.inMonth(txs, month)
        val prevM = C.inMonth(txs, month.minusMonths(1))
        val income = C.sum(thisM, TxType.INCOME)
        val expense = C.sum(thisM, TxType.EXPENSE)
        val prevExpense = C.sum(prevM, TxType.EXPENSE)
        val cats = input.categories.associateBy { it.id }
        val f = { v: BigDecimal -> Money.format(v, cur) }

        if (txs.isEmpty()) {
            return AdvisorReport("Добавьте доходы и расходы — и я проанализирую ваши финансы.", listOf(
                Insight(InsightLevel.INFO, "Начните с учёта", "Записывайте все траты хотя бы 2–3 недели. Это основа любого финансового плана.")),
                emptyList(), BigDecimal.ZERO, emptyList(), null, false)
        }

        val insights = mutableListOf<Insight>()

        // 1. Норма сбережений
        val rate = C.savingsRate(income, expense)
        when {
            income.signum() == 0 -> insights += Insight(InsightLevel.INFO, "Нет доходов в этом месяце", "Добавьте доходы за месяц, чтобы я мог оценить норму сбережений.")
            expense > income -> insights += Insight(InsightLevel.ALERT, "Расходы больше доходов",
                "В этом месяце вы потратили на ${f(expense - income)} больше, чем заработали. Сократите необязательные траты.")
            rate >= 20 -> insights += Insight(InsightLevel.GOOD, "Отличная норма сбережений: $rate%", "Вы откладываете не меньше рекомендуемых 20% дохода.")
            else -> insights += Insight(InsightLevel.WARNING, "Норма сбережений: $rate%", "Рекомендуется откладывать 20% дохода. Это ещё ${f(income.multiply(BigDecimal("0.20")) - (income - expense))} в месяц.")
        }

        // 2. Категории с чрезмерными расходами
        val byCat = C.expensesByCategory(thisM)
        val prevByCat = C.expensesByCategory(prevM)
        byCat.entries.sortedByDescending { it.value }.forEach { (id, amount) ->
            val cat = cats[id] ?: return@forEach
            val share = C.percent(amount, expense)
            val limit = cat.limitAmount
            if (limit != null && amount > limit) {
                insights += Insight(InsightLevel.ALERT, "Превышен лимит: ${cat.name}", "Потрачено ${f(amount)} при лимите ${f(limit)}.")
            } else if (share >= 30 && cat.budgetGroup == BudgetGroup.WANT) {
                insights += Insight(InsightLevel.WARNING, "Много трат на «${cat.name}»", "$share% всех расходов месяца (${f(amount)}). Это необязательная категория.")
            }
            val prev = prevByCat[id]
            val ch = prev?.let { C.changePercent(amount, it) }
            if (prev != null && ch != null && ch >= BigDecimal(25) && amount - prev > BigDecimal.ZERO && cat.budgetGroup != BudgetGroup.SAVING) {
                insights += Insight(InsightLevel.INFO, "Рост расходов: ${cat.name}", "+${ch.toPlainString()}% к прошлому месяцу (${f(prev)} → ${f(amount)}).")
            }
        }

        // 3. Сравнение с прошлым месяцем
        C.changePercent(expense, prevExpense)?.let { ch ->
            if (ch.signum() < 0) insights += Insight(InsightLevel.GOOD, "Расходы снизились", "На ${ch.abs().toPlainString()}% меньше, чем в прошлом месяце.")
            else if (ch > BigDecimal(10)) insights += Insight(InsightLevel.WARNING, "Расходы выросли", "На ${ch.toPlainString()}% больше, чем в прошлом месяце.")
        }

        // 4. Бюджет
        input.monthlyBudget?.let { b ->
            val u = C.budgetUsage(expense, b)
            val daysLeft = month.lengthOfMonth() - input.today.dayOfMonth + 1
            if (u.remaining.signum() > 0) {
                val perDay = u.remaining.divide(BigDecimal(daysLeft), 2, RoundingMode.DOWN)
                insights += Insight(if (u.percent >= 80) InsightLevel.WARNING else InsightLevel.INFO, "Бюджет использован на ${u.percent}%",
                    "Осталось ${f(u.remaining)} — это примерно ${f(perDay)} в день до конца месяца.")
            } else insights += Insight(InsightLevel.ALERT, "Месячный бюджет превышен", "Перерасход: ${f(u.remaining.abs())}.")
        }

        // 5. Потенциал экономии: 20% от трат на «желания»
        val wantsSpent = byCat.filterKeys { cats[it]?.budgetGroup == BudgetGroup.WANT }.values.fold(BigDecimal.ZERO, BigDecimal::add)
        val cutPotential = C.money(wantsSpent.multiply(BigDecimal("0.20")))
        if (cutPotential.signum() > 0) insights += Insight(InsightLevel.INFO, "Возможность экономии",
            "Если сократить необязательные траты на 20%, можно сэкономить ${f(cutPotential)} в месяц или ${f(cutPotential.multiply(BigDecimal(12)))} в год.")

        // 6. Цели
        input.goals.filter { it.currency == cur && it.saved < it.target }.forEach { g ->
            val months = C.monthsToGoal(g.target, g.saved, g.monthlyContribution)
            if (months == null) {
                val free = (income - expense).max(BigDecimal.ZERO)
                if (free.signum() > 0) {
                    val est = C.monthsToGoal(g.target, g.saved, free)
                    insights += Insight(InsightLevel.INFO, "Цель «${g.name}»", "Если откладывать весь свободный остаток (${f(free)}), цель будет достигнута примерно через $est мес.")
                }
            }
        }

        // 7. 50/30/20
        val split = C.split503020(income)
        fun actual(g: BudgetGroup) = byCat.filterKeys { (cats[it]?.budgetGroup ?: BudgetGroup.WANT) == g }.values.fold(BigDecimal.ZERO, BigDecimal::add)
        val actualSaving = actual(BudgetGroup.SAVING) + (income - expense).max(BigDecimal.ZERO)
        val allocation = if (income.signum() > 0) listOf(
            AllocationLine("Необходимое (50%)", split.needs, actual(BudgetGroup.NEED)),
            AllocationLine("Желания (30%)", split.wants, actual(BudgetGroup.WANT)),
            AllocationLine("Накопления (20%)", split.savings, C.money(actualSaving)),
        ) else emptyList()

        // 8. Прогноз накоплений
        val avgExpense = C.averageMonthlyExpense(txs, input.today, 3)
        val avgIncome = (1..3).fold(BigDecimal.ZERO) { a, i -> a + C.sum(C.inMonth(txs, month.minusMonths(i.toLong())), TxType.INCOME) }
            .divide(BigDecimal(3), 2, RoundingMode.HALF_UP)
        val monthlySaving = if (avgIncome.signum() > 0) (avgIncome - avgExpense).max(BigDecimal.ZERO) else (income - expense).max(BigDecimal.ZERO)
        val balance = C.balance(txs)
        val projection = listOf(3, 6, 12, 24).map { it to C.projectedSavings(balance.max(BigDecimal.ZERO), monthlySaving, it) }

        // 9. Финансовая подушка
        val cushion = if (avgExpense.signum() > 0) balance.divide(avgExpense, 1, RoundingMode.HALF_UP) else null
        cushion?.let {
            if (it < BigDecimal(3)) insights += Insight(InsightLevel.WARNING, "Подушка безопасности: ${it.toPlainString()} мес.",
                "Рекомендуется иметь запас на 3–6 месяцев расходов: ${f(avgExpense.multiply(BigDecimal(3)))} – ${f(avgExpense.multiply(BigDecimal(6)))}.")
            else insights += Insight(InsightLevel.GOOD, "Подушка безопасности: ${it.toPlainString()} мес.", "Хороший запас на случай непредвиденных ситуаций.")
        }

        val summary = buildString {
            append("В этом месяце: доходы ${f(income)}, расходы ${f(expense)}.")
            if (income.signum() > 0) append(" Норма сбережений — $rate%.")
        }
        val order = mapOf(InsightLevel.ALERT to 0, InsightLevel.WARNING to 1, InsightLevel.INFO to 2, InsightLevel.GOOD to 3)
        return AdvisorReport(summary, insights.sortedBy { order[it.level] }, allocation, C.money(monthlySaving), projection, cushion, true)
    }
}
