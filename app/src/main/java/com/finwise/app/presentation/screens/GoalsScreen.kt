package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.finwise.app.R
import com.finwise.app.database.GoalEntity
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.viewmodel.GoalsViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money
import java.math.BigDecimal
import java.time.YearMonth

@Composable
fun GoalsScreen(vm: GoalsViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val goals by vm.goals.collectAsStateWithLifecycle()
    val base by vm.baseCurrency.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<GoalEntity?>(null) }
    var depositTo by remember { mutableStateOf<Pair<GoalEntity, Boolean>?>(null) }
    var deleting by remember { mutableStateOf<GoalEntity?>(null) }

    Scaffold(topBar = { MainTopBar(stringResource(R.string.nav_goals)) }, floatingActionButton = {
        ExtendedFloatingActionButton(onClick = { editing = GoalEntity(name = "", target = BigDecimal.ZERO, saved = BigDecimal.ZERO, currency = base, createdAt = System.currentTimeMillis()) },
            icon = { Icon(Icons.Filled.Add, null) }, text = { Text("Новая цель") })
    }) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 4.dp, 16.dp, 96.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (goals.isEmpty()) item { EmptyState("Создайте цель накопления: например, «Подушка безопасности» или «Новый телефон»") }
            items(goals, key = { it.goal.id }) { gi ->
                val g = gi.goal
                val f = { v: BigDecimal -> Money.format(v, g.currency) }
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (gi.progress >= 100) Icons.Filled.EmojiEvents else Icons.Filled.Flag, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        Text(g.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        IconButton(onClick = { editing = g }) { Icon(Icons.Filled.Edit, "Изменить") }
                        IconButton(onClick = { deleting = g }) { Icon(Icons.Filled.Delete, "Удалить") }
                    }
                    Text("${f(g.saved)} из ${f(g.target)}", style = MaterialTheme.typography.bodyLarge)
                    Spacer(Modifier.height(8.dp))
                    AnimatedProgress(gi.progress, IncomeColor)
                    Spacer(Modifier.height(6.dp))
                    Text("${gi.progress}% · осталось ${f((g.target - g.saved).max(BigDecimal.ZERO))}", style = MaterialTheme.typography.bodySmall)
                    Text(when {
                        gi.monthsLeft == 0 -> "Цель достигнута! 🎉"
                        gi.monthsLeft == null -> "Укажите ежемесячный взнос, чтобы рассчитать срок"
                        else -> "Взнос ${f(g.monthlyContribution)}/мес → ещё ${gi.monthsLeft} мес. (≈ ${Dates.month(YearMonth.from(gi.eta!!))})"
                    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { depositTo = g to true }) { Text("Пополнить") }
                        OutlinedButton(onClick = { depositTo = g to false }) { Text("Снять") }
                    }
                }
            }
        }
    }

    depositTo?.let { (g, add) ->
        AmountDialog(if (add) "Пополнить «${g.name}»" else "Снять с «${g.name}»", g.currency, onDismiss = { depositTo = null }) { v ->
            if (v != null) vm.deposit(g, if (add) v else v.negate()); depositTo = null
        }
    }
    deleting?.let { g ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Удалить цель «${g.name}»?") },
            confirmButton = { TextButton(onClick = { vm.delete(g); deleting = null }) { Text("Удалить") } },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Отмена") } })
    }
    editing?.let { g ->
        var name by remember(g) { mutableStateOf(g.name) }
        var target by remember(g) { mutableStateOf(if (g.target.signum() > 0) g.target.toPlainString() else "") }
        var saved by remember(g) { mutableStateOf(if (g.saved.signum() > 0) g.saved.toPlainString() else "") }
        var monthly by remember(g) { mutableStateOf(if (g.monthlyContribution.signum() > 0) g.monthlyContribution.toPlainString() else "") }
        var cur by remember(g) { mutableStateOf(g.currency) }
        val t = Money.parse(target); val sv = Money.parse(saved.ifBlank { "0" }); val m = Money.parse(monthly.ifBlank { "0" })
        val ok = name.isNotBlank() && t != null && t.signum() > 0 && sv != null && m != null
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(if (g.id == 0L) "Новая цель" else "Изменить цель") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Название цели") }, singleLine = true)
                    CurrencyChips(cur) { cur = it }
                    MoneyField(target, { target = it }, "Необходимая сумма", cur)
                    MoneyField(saved, { saved = it }, "Уже накоплено", cur)
                    MoneyField(monthly, { monthly = it }, "Ежемесячный взнос", cur)
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = {
                vm.save(g.copy(name = name.trim(), target = t!!, saved = sv!!, monthlyContribution = m!!, currency = cur)); editing = null
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } })
    }
}
