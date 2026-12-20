package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.database.BudgetGroup
import com.finwise.app.database.CategoryEntity
import com.finwise.app.database.TxType
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.CategoryBadge
import com.finwise.app.presentation.components.SectionTitle
import com.finwise.app.presentation.viewmodel.TransactionsViewModel
import com.finwise.app.utils.CategoryIcons

private val palette = listOf(0xFF4CAF50, 0xFF2196F3, 0xFFFF9800, 0xFF9C27B0, 0xFFE91E63, 0xFF009688, 0xFF795548, 0xFF607D8B, 0xFFF44336, 0xFF3F51B5)
private val groupNames = mapOf(BudgetGroup.NEED to "Необходимое", BudgetGroup.WANT to "Желания", BudgetGroup.SAVING to "Накопления")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(nav: NavController, vm: TransactionsViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    var editing by remember { mutableStateOf<CategoryEntity?>(null) }
    Scaffold(topBar = { BackTopBar("Категории", nav) }, floatingActionButton = {
        FloatingActionButton(onClick = { editing = CategoryEntity(name = "", type = TxType.EXPENSE, icon = "other", color = palette.first(), budgetGroup = BudgetGroup.WANT) }) { Icon(Icons.Filled.Add, null) }
    }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp, 0.dp, 16.dp, 96.dp)) {
            listOf(TxType.EXPENSE to "Расходы", TxType.INCOME to "Доходы").forEach { (t, title) ->
                item { SectionTitle(title) }
                items(cats.filter { it.type == t }, key = { it.id }) { c ->
                    ListItem(headlineContent = { Text(c.name) },
                        supportingContent = { if (t == TxType.EXPENSE) Text(groupNames[c.budgetGroup] ?: "") },
                        leadingContent = { CategoryBadge(c) }, modifier = Modifier.padding(0.dp),
                        trailingContent = { TextButton(onClick = { editing = c }) { Text("Изменить") } })
                }
            }
        }
    }
    editing?.let { c ->
        var name by remember(c) { mutableStateOf(c.name) }
        var type by remember(c) { mutableStateOf(c.type) }
        var icon by remember(c) { mutableStateOf(c.icon) }
        var color by remember(c) { mutableStateOf(c.color) }
        var group by remember(c) { mutableStateOf(c.budgetGroup) }
        AlertDialog(onDismissRequest = { editing = null }, title = { Text(if (c.id == 0L) "Новая категория" else "Категория") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(name, { name = it }, label = { Text("Название") }, singleLine = true)
                    if (c.id == 0L) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(type == TxType.EXPENSE, { type = TxType.EXPENSE }, { Text("Расход") })
                        FilterChip(type == TxType.INCOME, { type = TxType.INCOME }, { Text("Доход") })
                    }
                    if (type == TxType.EXPENSE) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BudgetGroup.entries.forEach { g -> FilterChip(group == g, { group = g }, { Text(groupNames[g]!!) }) }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CategoryIcons.all.keys.forEach { k ->
                            FilterChip(icon == k, { icon = k }, { Icon(CategoryIcons.get(k), null, Modifier.size(18.dp)) })
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        palette.forEach { p -> FilterChip(color == p, { color = p }, { CategoryBadge(c.copy(color = p, icon = icon), 20) }) }
                    }
                }
            },
            confirmButton = { TextButton(enabled = name.isNotBlank(), onClick = {
                vm.saveCategory(c.copy(name = name.trim(), type = type, icon = icon, color = color, budgetGroup = group)); editing = null
            }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { editing = null }) { Text("Отмена") } })
    }
}
