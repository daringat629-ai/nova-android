package com.finwise.app.presentation.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.database.TxType
import com.finwise.app.navigation.Routes
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.theme.ExpenseColor
import com.finwise.app.presentation.theme.IncomeColor
import com.finwise.app.presentation.viewmodel.Period
import com.finwise.app.presentation.viewmodel.TransactionsViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money

@Composable
fun TransactionsScreen(nav: NavController, vm: TransactionsViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val s by vm.state.collectAsStateWithLifecycle()
    Scaffold(
        topBar = { MainTopBar(stringResource(R.string.nav_transactions)) {
            IconButton(onClick = { nav.navigate(Routes.CATEGORIES) }) { Icon(Icons.Filled.Category, "Категории") }
        } },
        floatingActionButton = { FloatingActionButton(onClick = { nav.navigate(Routes.txEdit()) }) { Icon(Icons.Filled.Add, stringResource(R.string.add)) } }
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp)) {
            item {
                OutlinedTextField(s.filter.query, vm::setQuery, Modifier.fillMaxWidth(), placeholder = { Text(stringResource(R.string.search)) },
                    leadingIcon = { Icon(Icons.Filled.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp),
                    trailingIcon = { if (s.filter.query.isNotEmpty()) IconButton(onClick = { vm.setQuery("") }) { Icon(Icons.Filled.Close, null) } })
                Spacer(Modifier.height(8.dp))
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(s.filter.type == null, { vm.setType(null) }, { Text("Все") })
                    FilterChip(s.filter.type == TxType.INCOME, { vm.setType(TxType.INCOME) }, { Text("Доходы") })
                    FilterChip(s.filter.type == TxType.EXPENSE, { vm.setType(TxType.EXPENSE) }, { Text("Расходы") })
                    Period.entries.forEach { p -> FilterChip(s.filter.period == p, { vm.setPeriod(p) }, { Text(p.label) }) }
                }
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    s.categories.filter { s.filter.type == null || it.type == s.filter.type }.forEach { c ->
                        FilterChip(s.filter.categoryId == c.id, { vm.setCategory(if (s.filter.categoryId == c.id) null else c.id) }, { Text(c.name) })
                    }
                }
                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Доходы: " + Money.format(s.totalIncome, s.currency), color = IncomeColor, style = MaterialTheme.typography.bodyMedium)
                    Text("Расходы: " + Money.format(s.totalExpense, s.currency), color = ExpenseColor, style = MaterialTheme.typography.bodyMedium)
                }
            }
            if (s.groups.isEmpty()) item { EmptyState(stringResource(R.string.empty)) }
            s.groups.forEach { (date, list) ->
                item(key = "h$date") {
                    Text(Dates.day(date), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 12.dp, bottom = 2.dp))
                }
                items(list, key = { it.tx.id }) { TransactionRow(it) { nav.navigate(Routes.txEdit(it.tx.id)) } }
            }
        }
    }
}
