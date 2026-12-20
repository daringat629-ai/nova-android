package com.finwise.app.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.navigation.Routes
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.viewmodel.DashboardViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money
import java.math.BigDecimal
import java.time.YearMonth

@Composable
fun DashboardScreen(nav: NavController, vm: DashboardViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { MainTopBar("FinWise") {
            IconButton(onClick = { nav.navigate(Routes.ASSISTANT) }) { Icon(Icons.Filled.AutoAwesome, "Помощник") }
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(Icons.Filled.Settings, "Настройки") }
        } },
        floatingActionButton = {
            ExtendedFloatingActionButton(onClick = { nav.navigate(Routes.txEdit()) }, icon = { Icon(Icons.Filled.Add, null) }, text = { Text(stringResource(R.string.add)) })
        }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { BalanceCard(s.balance, s.currency, s.otherCurrencies) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    MiniStat(stringResource(R.string.income_month), Money.format(s.monthIncome, s.currency), IncomeColor, Icons.Filled.ArrowDownward, Modifier.weight(1f)) {
                        nav.navigate(Routes.txEdit(type = "INCOME"))
                    }
                    MiniStat(stringResource(R.string.expense_month), Money.format(s.monthExpense, s.currency), ExpenseColor, Icons.Filled.ArrowUpward, Modifier.weight(1f)) {
                        nav.navigate(Routes.txEdit(type = "EXPENSE"))
                    }
                }
            }
            item {
                AppCard(onClick = { nav.navigate(Routes.BUDGET) }) {
                    Text(stringResource(R.string.available), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Money.format(s.available, s.currency), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
                        color = if (s.available.signum() < 0) ExpenseColor else MaterialTheme.colorScheme.onSurface)
                    Text(if (s.availableFromBudget) "Остаток месячного бюджета" else "Доходы минус расходы за ${Dates.month(YearMonth.now()).lowercase()}",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    s.expenseChange?.let { ch ->
                        Spacer(Modifier.height(4.dp))
                        val up = ch.signum() > 0
                        Text((if (up) "▲ " else "▼ ") + ch.abs().toPlainString() + "% расходов к прошлому месяцу",
                            color = if (up) ExpenseColor else IncomeColor, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item {
                AppCard(onClick = { nav.navigate(Routes.STATS) }) {
                    SectionTitle(stringResource(R.string.expenses_chart))
                    if (s.byCategory.isEmpty()) EmptyState("Расходов в этом месяце пока нет")
                    else Row(verticalAlignment = Alignment.CenterVertically) {
                        DonutChart(s.byCategory.map { Color(it.category.color) to it.amount.toFloat() }, Modifier.size(140.dp)) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Всего", style = MaterialTheme.typography.labelSmall)
                                Text(Money.format(s.monthExpense, s.currency), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.width(16.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            s.byCategory.take(5).forEach { ca ->
                                val pct = if (s.monthExpense.signum() > 0) ca.amount.multiply(BigDecimal(100)).divide(s.monthExpense, 0, java.math.RoundingMode.HALF_UP) else BigDecimal.ZERO
                                Legend(Color(ca.category.color), "${ca.category.name} · $pct%")
                            }
                        }
                    }
                }
            }
            item { SectionTitle(stringResource(R.string.recent)) { TextButton(onClick = { nav.navigate(Routes.TXS) }) { Text(stringResource(R.string.see_all)) } } }
            if (s.loaded && s.recent.isEmpty()) item { EmptyState("Добавьте первую операцию кнопкой «Добавить»") }
            items(s.recent, key = { it.tx.id }) { TransactionRow(it) { nav.navigate(Routes.txEdit(it.tx.id)) } }
        }
    }
}

@Composable
private fun BalanceCard(balance: BigDecimal, currency: String, others: List<Pair<String, BigDecimal>>) {
    val g = Brush.linearGradient(listOf(Color(0xFF1B8A5A), Color(0xFF0E5E8A)))
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(g).padding(20.dp)) {
        Column {
            Text(stringResource(R.string.balance), color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
            Spacer(Modifier.height(4.dp))
            Text(Money.format(balance, currency), color = Color.White, style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
            if (others.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                Text("Другие валюты: " + others.joinToString { Money.format(it.second, it.first) }, color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun MiniStat(title: String, value: String, color: Color, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    AppCard(modifier, onClick = onClick) {
        Icon(icon, null, tint = color)
        Spacer(Modifier.height(6.dp))
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color, maxLines = 1)
    }
}
