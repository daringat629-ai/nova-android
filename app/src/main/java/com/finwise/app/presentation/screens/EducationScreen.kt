package com.finwise.app.presentation.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.finwise.app.R
import com.finwise.app.navigation.Routes
import com.finwise.app.presentation.components.AppCard

@Composable
fun EducationScreen(nav: NavController) {
    Scaffold(topBar = { BackTopBar(stringResource(R.string.title_education), nav) }) { pad ->
        LazyColumn(Modifier.padding(pad), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(EducationContent.lessons) { i, l ->
                AppCard(onClick = { nav.navigate(Routes.lesson(i)) }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.primaryContainer) {
                            Text("${i + 1}", Modifier.padding(horizontal = 14.dp, vertical = 8.dp), fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column { Text(l.title, style = MaterialTheme.typography.titleMedium); Text(l.summary, style = MaterialTheme.typography.bodySmall) }
                    }
                }
            }
        }
    }
}

@Composable
fun LessonScreen(nav: NavController, index: Int) {
    val l = EducationContent.lessons.getOrNull(index) ?: return
    Scaffold(topBar = { BackTopBar(l.title, nav) }) { pad ->
        Column(Modifier.padding(pad).padding(20.dp).verticalScroll(rememberScrollState())) {
            Text(l.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(12.dp))
            Text(l.body, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.height(24.dp))
            if (index < EducationContent.lessons.lastIndex) Button(onClick = { nav.popBackStack(); nav.navigate(Routes.lesson(index + 1)) }) {
                Text("Следующий урок →")
            }
        }
    }
}
