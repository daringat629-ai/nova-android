package dev.nova.agent.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nova.agent.vm.ChatViewModel

@Composable
fun FilesScreen(vm: ChatViewModel, onBack: () -> Unit) {
    val files = remember(vm.filesTick) { vm.listFiles() }
    var open by remember { mutableStateOf<String?>(null) }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Workspace", onBack)
        if (files.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    "No files yet. Turn on Agent and ask Nova to create something — files it writes appear here.",
                    color = C.dim, fontSize = 14.sp,
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(files, key = { it.first }) { f ->
                    Row(
                        Modifier.fillMaxWidth().glass(14.dp).clickable { open = f.first }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            f.first, color = C.text, fontFamily = FontFamily.Monospace, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        Text("${f.second} B", color = C.dim, fontSize = 12.sp)
                    }
                }
            }
        }
    }

    open?.let { path ->
        val content = remember(path) { vm.readFile(path) }
        AlertDialog(
            onDismissRequest = { open = null },
            containerColor = C.surface2,
            title = { Text(path, color = C.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                Box(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                    Text(content, color = C.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp, softWrap = false)
                }
            },
            confirmButton = { TextButton(onClick = { open = null }) { Text("Close", color = C.cyan) } },
            dismissButton = { TextButton(onClick = { vm.deleteFile(path); open = null }) { Text("Delete", color = C.err) } },
        )
    }
}
