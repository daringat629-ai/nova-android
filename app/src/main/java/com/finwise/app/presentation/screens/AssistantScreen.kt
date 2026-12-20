package com.finwise.app.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.finwise.app.analytics.AdvisorReport
import com.finwise.app.analytics.InsightLevel
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.theme.WarningColor
import com.finwise.app.presentation.viewmodel.AssistantViewModel
import com.finwise.app.utils.Money

private enum class Question(val label: String) { ALL("Общий анализ"), OVERSPEND("Где я трачу лишнее?"), SAVE("Сколько я могу накопить?"), SPLIT("Как распределить бюджет?") }

@Composable
fun AssistantScreen(nav: NavController, vm: AssistantViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    var q by remember { mutableStateOf(Question.ALL) }
    val r = s.report
    Scaffold(topBar = { BackTopBar(stringResource(R.string.title_assistant), nav) }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Question.entries.forEach { FilterChip(q == it, { q = it }, { Text(it.label) }) }
                }
            }
            if (r == null) item { Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator() } }
            else {
                item {
                    AppCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary); Spacer(Modifier.width(8.dp))
                            Text("Анализ на основе ваших данных", fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.height(6.dp)); Text(r.summary)
                    }
                }
                when (q) {
                    Question.ALL -> items(r.insights) { InsightCard(it) }
                    Question.OVERSPEND -> {
                        val l = r.insights.filter { it.level == InsightLevel.ALERT || it.level == InsightLevel.WARNING || it.title.startsWith("Рост") || it.title.startsWith("Возможность") }
                        if (l.isEmpty()) item { InsightCard(com.finwise.app.analytics.Insight(InsightLevel.GOOD, "Перерасхода не найдено", "Ваши траты выглядят сбалансированно.")) }
                        items(l) { InsightCard(it) }
                    }
                    Question.SAVE -> item { SavingsCard(r, s.currency) }
                    Question.SPLIT -> item { SplitCard(r, s.currency) }
                }
                item {
                    Text("Помощник работает локально по правилам и вашей статистике. Данные не покидают телефон.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun InsightCard(i: com.finwise.app.analytics.Insight) {
    val (icon, color) = when (i.level) {
        InsightLevel.ALERT -> Icons.Filled.Error to ExpenseColor
        InsightLevel.WARNING -> Icons.Filled.Warning to WarningColor
        InsightLevel.INFO -> Icons.Filled.Lightbulb to MaterialTheme.colorScheme.tertiary
        InsightLevel.GOOD -> Icons.Filled.CheckCircle to IncomeColor
    }
    Card(colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.10f)), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.padding(14.dp)) {
            Icon(icon, null, tint = color); Spacer(Modifier.width(12.dp))
            Column { Text(i.title, fontWeight = FontWeight.SemiBold); Text(i.text, style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun SavingsCard(r: AdvisorReport, cur: String) {
    AppCard {
        SectionTitle("Прогноз накоплений")
        Text("Средний свободный остаток: ${Money.format(r.monthlySavingPotential, cur)} в месяц (по последним 3 месяцам).")
        Spacer(Modifier.height(8.dp))
        r.projection.forEach { (m, v) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("Через $m мес.", Modifier.weight(1f)); Text(Money.format(v, cur), fontWeight = FontWeight.SemiBold)
            }
        }
        r.emergencyFundMonths?.let { Spacer(Modifier.height(8.dp)); Text("Текущий баланс покрывает ${it.toPlainString()} мес. расходов.", style = MaterialTheme.typography.bodySmall) }
        if (!r.hasData) Text("Нужно больше данных.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SplitCard(r: AdvisorReport, cur: String) {
    AppCard {
        SectionTitle("Распределение по правилу 50/30/20")
        if (r.allocation.isEmpty()) Text("Добавьте доходы за текущий месяц — и я покажу, как их распределить.")
        r.allocation.forEach { a ->
            val pct = com.finwise.app.domain.FinanceCalculator.percent(a.actual, a.recommended)
            Text(a.label, fontWeight = FontWeight.Medium)
            Text("Рекомендуется ${Money.format(a.recommended, cur)} · фактически ${Money.format(a.actual, cur)}", style = MaterialTheme.typography.bodySmall)
            AnimatedProgress(pct, if (a.label.startsWith("Накопления")) IncomeColor else if (pct > 100) ExpenseColor else MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(10.dp))
        }
    }
}
