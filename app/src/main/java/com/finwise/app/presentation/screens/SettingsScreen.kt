package com.finwise.app.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.navigation.Routes
import com.finwise.app.presentation.AppViewModelFactory
import com.finwise.app.presentation.components.*
import com.finwise.app.presentation.viewmodel.SettingsViewModel
import java.time.LocalDate

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(nav: NavController, vm: SettingsViewModel = viewModel(factory = AppViewModelFactory.Factory)) {
    val s by vm.settings.collectAsStateWithLifecycle()
    val msg by vm.message.collectAsStateWithLifecycle()
    val snack = remember { SnackbarHostState() }
    val ctx = LocalContext.current
    var pinDialog by remember { mutableStateOf(false) }
    var confirmRestore by remember { mutableStateOf<android.net.Uri?>(null) }
    val bioAvailable = remember { BiometricManager.from(ctx).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK) == BiometricManager.BIOMETRIC_SUCCESS }

    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { it?.let(vm::exportCsv) }
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { it?.let(vm::backup) }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { confirmRestore = it }

    LaunchedEffect(msg) { msg?.let { snack.showSnackbar(it); vm.clearMessage() } }

    Scaffold(topBar = { BackTopBar(stringResource(R.string.title_settings), nav) }, snackbarHost = { SnackbarHost(snack) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            AppCard {
                SectionTitle("Основная валюта")
                CurrencyChips(s.baseCurrency, vm::setCurrency)
                Text("Итоги считаются в основной валюте. Операции в других валютах учитываются отдельно — автоматической конвертации без актуального курса нет.",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            AppCard {
                SectionTitle(stringResource(R.string.theme))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("system" to "Системная", "light" to "Светлая", "dark" to "Тёмная").forEach { (k, l) -> FilterChip(s.theme == k, { vm.setTheme(k) }, { Text(l) }) }
                }
            }
            AppCard {
                SectionTitle(stringResource(R.string.language))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(s.language == "ru", { vm.setLanguage("ru") }, { Text("Русский") })
                    FilterChip(s.language == "en", { vm.setLanguage("en") }, { Text("English") })
                    FilterChip(false, {}, { Text("Кыргызча (скоро)") }, enabled = false)
                    FilterChip(false, {}, { Text("Türkçe (yakında)") }, enabled = false)
                }
            }
            AppCard {
                SectionTitle("Безопасность")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("PIN-код при входе", Modifier.weight(1f))
                    Switch(s.pinHash != null, { on -> if (on) pinDialog = true else vm.setPin(null) })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Вход по биометрии")
                        if (!bioAvailable) Text("Недоступно на этом устройстве", style = MaterialTheme.typography.bodySmall)
                        else if (s.pinHash == null) Text("Сначала включите PIN-код", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(s.biometric, vm::setBiometric, enabled = bioAvailable && s.pinHash != null)
                }
            }
            AppCard {
                SectionTitle("Данные")
                OutlinedButton(onClick = { csv.launch("finwise_${LocalDate.now()}.csv") }, Modifier.fillMaxWidth()) { Text("Экспорт истории в CSV") }
                OutlinedButton(onClick = { backup.launch("finwise_backup_${LocalDate.now()}.json") }, Modifier.fillMaxWidth()) { Text("Создать резервную копию") }
                OutlinedButton(onClick = { restore.launch(arrayOf("application/json", "*/*")) }, Modifier.fillMaxWidth()) { Text("Восстановить из копии") }
            }
            AppCard(onClick = { nav.navigate(Routes.RECURRING) }) { Text(stringResource(R.string.title_recurring)) }
            AppCard(onClick = { nav.navigate(Routes.CATEGORIES) }) { Text("Категории") }
            Text("FinWise 1.0 · данные хранятся только на этом устройстве", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (pinDialog) {
        var p1 by remember { mutableStateOf("") }; var p2 by remember { mutableStateOf("") }
        val ok = p1.length in 4..8 && p1 == p2
        AlertDialog(onDismissRequest = { pinDialog = false }, title = { Text("Новый PIN-код") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(p1, { v -> p1 = v.filter { it.isDigit() }.take(8) }, label = { Text("PIN (4–8 цифр)") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword))
                    OutlinedTextField(p2, { v -> p2 = v.filter { it.isDigit() }.take(8) }, label = { Text("Повторите PIN") }, singleLine = true,
                        visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = p2.isNotEmpty() && p1 != p2)
                }
            },
            confirmButton = { TextButton(enabled = ok, onClick = { vm.setPin(p1); pinDialog = false }) { Text("Сохранить") } },
            dismissButton = { TextButton(onClick = { pinDialog = false }) { Text("Отмена") } })
    }
    confirmRestore?.let { uri ->
        AlertDialog(onDismissRequest = { confirmRestore = null }, title = { Text("Восстановить данные?") },
            text = { Text("Все текущие операции, цели, категории и регулярные платежи будут заменены данными из резервной копии.") },
            confirmButton = { TextButton(onClick = { vm.restore(uri); confirmRestore = null }) { Text("Восстановить") } },
            dismissButton = { TextButton(onClick = { confirmRestore = null }) { Text("Отмена") } })
    }
}
