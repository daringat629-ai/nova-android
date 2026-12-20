package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.database.RecurringEntity
import com.finwise.app.database.TxType
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.viewmodel.RecurringViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money
import java.math.BigDecimal
import java.time.YearMonth

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringScreen(nav: NavController, vm: RecurringViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val items by vm.items.collectAsStateWithLifecycle()
    val cats by vm.categories.collectAsStateWithLifecycle()
    val base by vm.baseCurrency.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<RecurringEntity?>(null) }
    Scaffold(topBar = { BackTopBar(stringResource(R.string.title_recurring), nav) }, floatingActionButton = {
        FloatingActionButton(onClick = { editing = RecurringEntity(title = "", type = TxType.EXPENSE, amount = BigDecimal.ZERO, currency = base,
            categoryId = 0, dayOfMonth = 1, startMonth = YearMonth.now().toString()) }) { Icon(Icons.Filled.Add, null) }
    }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item { Text("Регулярные операции создаются автоматически в указанный день месяца. За день до расхода придёт напоминание.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (items.isEmpty()) item { EmptyState("Добавьте аренду, связь, подписки или зарплату") }
            items(items, key = { it.r.id }) { it2 ->
                val r = it2.r
                AppCard(onClick = { editing = r }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (r.remind) Icons.Filled.NotificationsActive else Icons.Filled.Repeat, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, fontWeight = FontWeight.SemiBold)
                            Text("${it2.categoryName} · каждое ${r.dayOfMonth}-е число" + if (r.active) " · след.: ${Dates.day(it2.next)}" else " · приостановлено",
                                style = MaterialTheme.typography.bodySmall)
                        }
                        Text(Money.formatSigned(r.amount, r.currency, r.type == TxType.INCOME), color = if (r.type == TxType.INCOME) IncomeColor else ExpenseColor, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
    editing?.let { r ->
        var title by remember(r) { mutableStateOf(r.title) }
        var type by remember(r) { mutableStateOf(r.type) }
        var amount by remember(r) { mutableStateOf(if (r.amount.signum() > 0) r.amount.toPlainString() else "") }
        var cur by remember(r) { mutableStateOf(r.currency) }
        var cat by remember(r) { mutableStateOf(r.categoryId) }
        var day by remember(r) { mutableStateOf(r.dayOfMonth.toString()) }
        var remind by remember(r) { mutableStateOf(r.remind) }
        var active by remember(r) { mutableStateOf(r.active) }
        var confirmDel by remember(r) { mutableStateOf(false) }
        val a = Money.parse(amount); val d = day.toIntOrNull()
        val ok = title.isNotBlank() && a != null && a.signum() > 0 && d != null && d in 1..31 && cats.any { it.id == cat && it.type == type }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(if (r.id == 0L) "Новый регулярный платёж" else "Регулярный платёж") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(title, { title = it }, label = { Text("Название") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(type == TxType.EXPENSE, { type = TxType.EXPENSE }, { Text("Расход") })
                        FilterChip(type == TxType.INCOME, { type = TxType.INCOME }, { Text("Доход") })
                    }
                    MoneyField(amount, { amount = it }, "Сумма", cur)
                    CurrencyChips(cur) { cur = it }
                    OutlinedTextField(day, { v -> day = v.filter { it.isDigit() }.take(2) }, label = { Text("День месяца (1–31)") }, singleLine = true,
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number))
                    Text("Категория", style = MaterialTheme.typography.labelLarge)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        cats.filter { it.type == type }.forEach { c -> FilterChip(cat == c.id, { cat = c.id }, { Text(c.name) }) }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Напоминать", Modifier.weight(1f)); Switch(remind, { remind = it }) }
                    Row(verticalAlignment = Alignment.CenterVertically) { Text("Активен", Modifier.weight(1f)); Switch(active, { active = it }) }
                    if (r.id != 0L) TextButton(onClick = { confirmDel = true }) { Text("Удалить", color = ExpenseColor) }
                    if (confirmDel) Text("Нажмите «Удалить» ещё раз для подтверждения. Уже созданные операции останутся.", style = MaterialTheme.typography.bodySmall)
                    if (confirmDel) Button(onClick = { vm.delete(r); editing = null }) { Text("Удалить окончательно") }
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = {
                vm.save(r.copy(title = title.trim(), type = type, amount = a!!, currency = cur, categoryId = cat, dayOfMonth = d!!, remind = remind, active = active))
                editing = null
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } })
    }
}
