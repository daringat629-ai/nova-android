package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.navigation.Routes
import com.finwise.app.presentation.components.AppCard

@Composable
fun MoreScreen(nav: NavController) {
    val items = listOf(
        Triple(Icons.Filled.AutoAwesome, R.string.title_assistant, Routes.ASSISTANT) to "Анализ расходов и советы",
        Triple(Icons.Filled.School, R.string.title_education, Routes.EDUCATION) to "Финансовая грамотность",
        Triple(Icons.Filled.BarChart, R.string.title_stats, Routes.STATS) to "Месяцы, сравнение, категории",
        Triple(Icons.Filled.Repeat, R.string.title_recurring, Routes.RECURRING) to "Подписки, аренда, напоминания",
        Triple(Icons.Filled.Category, R.string.category, Routes.CATEGORIES) to "Свои категории и группы 50/30/20",
        Triple(Icons.Filled.Settings, R.string.title_settings, Routes.SETTINGS) to "Валюта, тема, PIN, экспорт, резервная копия",
    )
    Scaffold(topBar = { MainTopBar(stringResource(R.string.nav_more)) }) { pad ->
        Column(Modifier.padding(pad).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.forEach { (t, sub) ->
                AppCard(onClick = { nav.navigate(t.third) }) {
                    ListItemContent(t.first, stringResource(t.second), sub)
                }
            }
        }
    }
}

@Composable
private fun ListItemContent(icon: ImageVector, title: String, sub: String) {
    androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(sub, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
