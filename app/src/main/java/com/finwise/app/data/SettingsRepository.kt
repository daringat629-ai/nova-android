package com.finwise.app.data

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.math.BigDecimal

private val Context.dataStore by preferencesDataStore("finwise_settings")

data class AppSettings(
    val baseCurrency: String = "KGS",
    val theme: String = "system", // system | light | dark
    val language: String = "ru",
    val pinHash: String? = null,
    val biometric: Boolean = false,
    val monthlyBudget: BigDecimal? = null,
)

class SettingsRepository(private val context: Context) {
    private object K {
        val currency = stringPreferencesKey("currency")
        val theme = stringPreferencesKey("theme")
        val language = stringPreferencesKey("language")
        val pin = stringPreferencesKey("pin_hash")
        val bio = booleanPreferencesKey("biometric")
        val budget = stringPreferencesKey("monthly_budget")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            baseCurrency = p[K.currency] ?: "KGS",
            theme = p[K.theme] ?: "system",
            language = p[K.language] ?: "ru",
            pinHash = p[K.pin],
            biometric = p[K.bio] ?: false,
            monthlyBudget = p[K.budget]?.let { BigDecimal(it) },
        )
    }

    suspend fun setCurrency(v: String) = context.dataStore.edit { it[K.currency] = v }
    suspend fun setTheme(v: String) = context.dataStore.edit { it[K.theme] = v }
    suspend fun setLanguage(v: String) = context.dataStore.edit { it[K.language] = v }
    suspend fun setPinHash(v: String?) = context.dataStore.edit { if (v == null) { it.remove(K.pin); it[K.bio] = false } else it[K.pin] = v }
    suspend fun setBiometric(v: Boolean) = context.dataStore.edit { it[K.bio] = v }
    suspend fun setMonthlyBudget(v: BigDecimal?) = context.dataStore.edit { if (v == null) it.remove(K.budget) else it[K.budget] = v.toPlainString() }
}
