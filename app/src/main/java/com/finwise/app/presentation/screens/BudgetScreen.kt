package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.finwise.app.R
import com.finwise.app.database.CategoryEntity
import com.finwise.app.domain.BudgetStatus
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.WarningColor
import com.finwise.app.presentation.viewmodel.BudgetViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money

@Composable
fun BudgetScreen(vm: BudgetViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    var editMonthly by remember { mutableStateOf(false) }
    var editCat by remember { mutableStateOf<CategoryEntity?>(null) }
    val f = { v: java.math.BigDecimal -> Money.format(v, s.currency) }

    Scaffold(topBar = { MainTopBar(stringResource(R.string.nav_budget) + " · " + Dates.month(s.month)) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AppCard(onClick = { editMonthly = true }) {
                    Text("Месячный бюджет", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val u = s.usage
                    if (u == null) {
                        Text("Не задан", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Нажмите, чтобы установить лимит расходов на месяц. Потрачено: ${f(s.spent)}", style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("${f(u.spent)} из ${f(u.limit)}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(8.dp))
                        AnimatedProgress(u.percent, statusColor(u.status))
                        Spacer(Modifier.height(6.dp))
                        Text("Использовано ${u.percent}% · " + if (u.remaining.signum() >= 0) "осталось ${f(u.remaining)}" else "перерасход ${f(u.remaining.abs())}",
                            style = MaterialTheme.typography.bodySmall, color = statusColor(u.status))
                    }
                }
            }
            val alerts = s.categories.filter { it.usage?.status == BudgetStatus.EXCEEDED || it.usage?.status == BudgetStatus.WARNING }
            if (alerts.isNotEmpty() || s.usage?.status == BudgetStatus.EXCEEDED) item {
                Card(colors = CardDefaults.cardColors(containerColor = ExpenseColor.copy(alpha = 0.12f))) {
                    Column(Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, null, tint = ExpenseColor); Spacer(Modifier.width(8.dp))
                            Text("Предупреждения", fontWeight = FontWeight.SemiBold)
                        }
                        if (s.usage?.status == BudgetStatus.EXCEEDED) Text("• Месячный бюджет превышен")
                        alerts.forEach { a ->
                            Text("• ${a.category.name}: " + if (a.usage!!.status == BudgetStatus.EXCEEDED) "лимит превышен (${a.usage.percent}%)" else "использовано ${a.usage.percent}% лимита")
                        }
                    }
                }
            }
            s.split?.let { sp ->
                item {
                    AppCard {
                        SectionTitle("Правило 50/30/20")
                        Text("Доход за месяц: ${f(s.income)}", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("50% Необходимое — ${f(sp.needs)}"); Text("30% Желания — ${f(sp.wants)}"); Text("20% Накопления — ${f(sp.savings)}")
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { vm.apply503020(s.income) }) { Text("Установить бюджет по правилу (${f(sp.needs + sp.wants)})") }
                    }
                }
            }
            item { SectionTitle("Бюджет по категориям") }
            items(s.categories, key = { it.category.id }) { cb ->
                AppCard(onClick = { editCat = cb.category }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CategoryBadge(cb.category, 36); Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cb.category.name, fontWeight = FontWeight.Medium)
                            Text(if (cb.usage == null) "Потрачено ${f(cb.spent)} · лимит не задан" else "${f(cb.spent)} из ${f(cb.usage.limit)}",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        cb.usage?.let { Text("${it.percent}%", color = statusColor(it.status), fontWeight = FontWeight.Bold) }
                    }
                    cb.usage?.let { Spacer(Modifier.height(8.dp)); AnimatedProgress(it.percent, statusColor(it.status)) }
                }
            }
        }
    }
    if (editMonthly) AmountDialog("Месячный бюджет", s.currency, s.monthlyBudget?.toPlainString() ?: "", allowClear = s.monthlyBudget != null,
        onDismiss = { editMonthly = false }) { vm.setMonthlyBudget(it); editMonthly = false }
    editCat?.let { c ->
        AmountDialog("Лимит: ${c.name}", s.currency, c.limitAmount?.toPlainString() ?: "", allowClear = c.limitAmount != null,
            onDismiss = { editCat = null }) { vm.setLimit(c, it); editCat = null }
    }
}
