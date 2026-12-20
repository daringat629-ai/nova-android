package com.finwise.app.presentation.viewmodel

import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.finwise.app.AppContainer
import com.finwise.app.data.AppSettings
import com.finwise.app.data.BackupManager
import com.finwise.app.data.CsvExporter
import com.finwise.app.utils.Security
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsViewModel(private val c: AppContainer) : ViewModel() {
    val settings = c.settings.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message
    fun clearMessage() { _message.value = null }

    fun setCurrency(v: String) = viewModelScope.launch { c.settings.setCurrency(v) }
    fun setTheme(v: String) = viewModelScope.launch { c.settings.setTheme(v) }
    fun setLanguage(v: String) = viewModelScope.launch {
        c.settings.setLanguage(v)
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(v))
    }
    fun setPin(pin: String?) = viewModelScope.launch {
        c.settings.setPinHash(pin?.let { Security.hashPin(it) })
        _message.value = if (pin == null) "PIN-код отключён" else "PIN-код установлен"
    }
    fun setBiometric(v: Boolean) = viewModelScope.launch { c.settings.setBiometric(v) }

    fun exportCsv(uri: Uri) = viewModelScope.launch {
        runCatching {
            val d = c.repository.snapshot()
            val text = CsvExporter.export(d.transactions, d.categories)
            withContext(Dispatchers.IO) { c.appContext.contentResolver.openOutputStream(uri)!!.use { it.write(text.toByteArray()) } }
            d.transactions.size
        }.onSuccess { _message.value = "Экспортировано операций: $it" }.onFailure { _message.value = "Ошибка экспорта: ${it.message}" }
    }

    fun backup(uri: Uri) = viewModelScope.launch {
        runCatching {
            val json = BackupManager.toJson(c.repository.snapshot())
            withContext(Dispatchers.IO) { c.appContext.contentResolver.openOutputStream(uri)!!.use { it.write(json.toByteArray()) } }
        }.onSuccess { _message.value = "Резервная копия сохранена" }.onFailure { _message.value = "Ошибка: ${it.message}" }
    }

    fun restore(uri: Uri) = viewModelScope.launch {
        runCatching {
            val json = withContext(Dispatchers.IO) { c.appContext.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            c.repository.restore(BackupManager.fromJson(json))
        }.onSuccess { _message.value = "Данные восстановлены" }.onFailure { _message.value = "Не удалось восстановить: ${it.message}" }
    }
}
