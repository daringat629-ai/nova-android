package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.viewmodel.StatsViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money
import java.math.BigDecimal

@Composable
fun StatsScreen(nav: NavController, vm: StatsViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    val f = { v: BigDecimal -> Money.format(v, s.currency) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.title_stats), nav) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AppCard {
                    SectionTitle("Последние 6 месяцев")
                    IncomeExpenseBars(s.bars.map { Dates.monthShort(it.month) }, s.bars.map { it.income.toFloat() }, s.bars.map { it.expense.toFloat() })
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) { Legend(IncomeColor, "Доходы"); Legend(ExpenseColor, "Расходы") }
                }
            }
            item {
                AppCard {
                    SectionTitle("Текущий месяц vs прошлый")
                    CompareRow("Доходы", s.current?.income, s.previous?.income, s.incomeChange, f, goodWhenUp = true)
                    CompareRow("Расходы", s.current?.expense, s.previous?.expense, s.expenseChange, f, goodWhenUp = false)
                    val curSave = (s.current?.let { it.income - it.expense }) ?: BigDecimal.ZERO
                    val prevSave = (s.previous?.let { it.income - it.expense }) ?: BigDecimal.ZERO
                    CompareRow("Остаток", curSave, prevSave, com.finwise.app.domain.FinanceCalculator.changePercent(curSave, prevSave), f, goodWhenUp = true)
                }
            }
            item {
                AppCard {
                    SectionTitle("Анализ расходов за период")
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(1 to "Месяц", 3 to "3 месяца", 6 to "6 месяцев", 12 to "Год").forEach { (m, l) ->
                            FilterChip(s.periodMonths == m, { vm.setPeriod(m) }, { Text(l) })
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("Доходы ${f(s.periodIncome)} · Расходы ${f(s.periodExpense)}", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    if (s.periodByCategory.isEmpty()) EmptyState("Нет расходов за период")
                    else {
                        DonutChart(s.periodByCategory.map { Color(it.category.color) to it.amount.toFloat() }, Modifier.size(160.dp).align(Alignment.CenterHorizontally))
                        Spacer(Modifier.height(8.dp))
                        s.periodByCategory.forEach { ca ->
                            val pct = com.finwise.app.domain.FinanceCalculator.percent(ca.amount, s.periodExpense)
                            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                                CategoryBadge(ca.category, 28); Spacer(Modifier.width(8.dp))
                                Text(ca.category.name, Modifier.weight(1f)); Text("$pct% · ${f(ca.amount)}", fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
            if (s.compare.isNotEmpty()) {
                item { SectionTitle("Категории: этот месяц / прошлый") }
                items(s.compare) { c ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Legend(Color(c.color), c.name); Spacer(Modifier.weight(1f))
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${f(c.current)} / ${f(c.previous)}", style = MaterialTheme.typography.bodySmall)
                            c.change?.let { Text((if (it.signum() > 0) "+" else "") + it.toPlainString() + "%",
                                color = if (it.signum() > 0) ExpenseColor else IncomeColor, style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompareRow(label: String, cur: BigDecimal?, prev: BigDecimal?, ch: BigDecimal?, f: (BigDecimal) -> String, goodWhenUp: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Column(horizontalAlignment = Alignment.End) {
            Text(f(cur ?: BigDecimal.ZERO), fontWeight = FontWeight.SemiBold)
            Text("прошлый: ${f(prev ?: BigDecimal.ZERO)}" + (ch?.let { "  (" + (if (it.signum() > 0) "+" else "") + it.toPlainString() + "%)" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = when { ch == null || ch.signum() == 0 -> MaterialTheme.colorScheme.onSurfaceVariant
                    (ch.signum() > 0) == goodWhenUp -> IncomeColor; else -> ExpenseColor })
        }
    }
}
