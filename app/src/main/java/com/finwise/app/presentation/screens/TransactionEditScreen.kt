package com.finwise.app.presentation.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.database.TransactionEntity
import com.finwise.app.database.TxType
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.viewmodel.TransactionsViewModel
import com.finwise.app.utils.Dates
import com.finwise.app.utils.Money
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TransactionEditScreen(nav: NavController, id: Long, initialType: String, vm: TransactionsViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val cats by vm.categories.collectAsStateWithLifecycle()
    val base by vm.baseCurrency.collectAsStateWithLifecycle()
    var original by remember { mutableStateOf<TransactionEntity?>(null) }
    var type by remember { mutableStateOf(TxType.valueOf(initialType)) }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf<String?>(null) }
    var categoryId by remember { mutableStateOf<Long?>(null) }
    var date by remember { mutableStateOf(LocalDate.now()) }
    var note by remember { mutableStateOf("") }
    var showDate by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var tried by remember { mutableStateOf(false) }

    LaunchedEffect(id) {
        if (id != 0L) vm.load(id)?.let { t ->
            original = t; type = t.type; amount = t.amount.toPlainString().replace('.', ','); currency = t.currency
            categoryId = t.categoryId; date = LocalDate.ofEpochDay(t.date); note = t.note
        }
    }
    val cur = currency ?: base
    val parsed = Money.parse(amount)
    val visibleCats = cats.filter { it.type == type }
    val amountOk = parsed != null && parsed.signum() > 0

    Scaffold(topBar = {
        BackTopBar(stringResource(if (id == 0L) R.string.new_tx else R.string.edit_tx), nav) {
            if (original != null) IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, stringResource(R.string.delete)) }
        }
    }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(TxType.EXPENSE to R.string.expense, TxType.INCOME to R.string.income).forEachIndexed { i, (t, label) ->
                    SegmentedButton(selected = type == t, onClick = { if (type != t) { type = t; categoryId = null } },
                        shape = SegmentedButtonDefaults.itemShape(i, 2)) { Text(stringResource(label)) }
                }
            }
            MoneyField(amount, { amount = it }, stringResource(R.string.amount), cur, isError = tried && !amountOk)
            if (tried && !amountOk) Text("Введите сумму больше нуля", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            Text(stringResource(R.string.currency), style = MaterialTheme.typography.labelLarge)
            CurrencyChips(cur) { currency = it }
            Text(stringResource(R.string.category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                visibleCats.forEach { c ->
                    FilterChip(categoryId == c.id, { categoryId = c.id }, { Text(c.name) }, leadingIcon = { CategoryBadge(c, 22) })
                }
            }
            if (tried && categoryId == null) Text("Выберите категорию", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(Dates.day(date), {}, readOnly = true, label = { Text(stringResource(R.string.date)) },
                trailingIcon = { IconButton(onClick = { showDate = true }) { Icon(Icons.Filled.CalendarMonth, null) } },
                modifier = Modifier.fillMaxWidth().clickable { showDate = true })
            OutlinedTextField(note, { note = it }, label = { Text(stringResource(R.string.note)) }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
            Button(onClick = {
                tried = true
                val cid = categoryId
                if (amountOk && cid != null) {
                    val t = (original ?: TransactionEntity(type = type, amount = parsed!!, currency = cur, categoryId = cid, date = date.toEpochDay()))
                        .copy(type = type, amount = parsed!!, currency = cur, categoryId = cid, date = date.toEpochDay(), note = note.trim())
                    vm.save(t) { nav.popBackStack() }
                }
            }, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text(stringResource(R.string.save)) }
        }
    }

    if (showDate) {
        val st = rememberDatePickerState(initialSelectedDateMillis = date.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli())
        DatePickerDialog(onDismissRequest = { showDate = false },
            confirmButton = { TextButton(onClick = {
                st.selectedDateMillis?.let { date = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }; showDate = false
            }) { Text("OK") } },
            dismissButton = { TextButton(onClick = { showDate = false }) { Text(stringResource(R.string.cancel)) } }) { DatePicker(st) }
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Удалить операцию?") },
        text = { Text("Это действие нельзя отменить.") },
        confirmButton = { TextButton(onClick = { original?.let { vm.delete(it) { nav.popBackStack() } }; confirmDelete = false }) { Text(stringResource(R.string.delete)) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) } })
}
