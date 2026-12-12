package dev.nova.agent.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nova.agent.data.Presets
import dev.nova.agent.data.Profile
import dev.nova.agent.vm.ChatViewModel

@Composable
fun SettingsScreen(vm: ChatViewModel, onBack: () -> Unit) {
    var editing by remember { mutableStateOf<Profile?>(null) }
    var adding by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().systemBarsPadding()) {
        ScreenHeader("Settings", onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item { SectionTitle("Models") }
            items(vm.settings.profiles, key = { it.id }) { p ->
                Row(
                    Modifier.fillMaxWidth().glass(16.dp).padding(start = 6.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = p.id == vm.activeProfile?.id,
                        onClick = { vm.setActive(p.id) },
                        colors = RadioButtonDefaults.colors(selectedColor = C.cyan, unselectedColor = C.dim),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(p.name, color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            "${p.model} · ${if (p.apiKey.isBlank()) "no key" else "key set"}",
                            color = C.dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(onClick = { editing = p }) { Icon(Icons.Default.Edit, "Edit", tint = C.dim, modifier = Modifier.size(20.dp)) }
                    IconButton(onClick = { vm.deleteProfile(p.id) }) { Icon(Icons.Default.Delete, "Delete", tint = C.dim, modifier = Modifier.size(20.dp)) }
                }
            }
            item { GradientButton("Add model profile", Modifier.fillMaxWidth()) { adding = true } }

            item { SectionTitle("Agent") }
            item {
                Row(
                    Modifier.fillMaxWidth().glass(16.dp).padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text("Agent tools", color = C.text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                        Text(
                            "Lets the model read, write and search files in a private workspace and fetch web pages.",
                            color = C.dim, fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Switch(
                        checked = vm.settings.agentMode,
                        onCheckedChange = { vm.setAgentMode(it) },
                        colors = SwitchDefaults.colors(checkedTrackColor = C.violet, checkedThumbColor = androidx.compose.ui.graphics.Color.White),
                    )
                }
            }
            item {
                OutlinedTextField(
                    value = vm.settings.systemPrompt,
                    onValueChange = { vm.setSystemPrompt(it) },
                    label = { Text("System prompt") },
                    colors = fieldColors(),
                    minLines = 4,
                    maxLines = 10,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item { SectionTitle("About") }
            item {
                Text(
                    "Nova 1.0 · API keys are stored only on this device, in the app's private storage, and sent only to the provider you configure.",
                    color = C.dim, fontSize = 12.sp,
                )
            }
        }
    }

    if (adding) {
        ProfileDialog(null, onDismiss = { adding = false }, onSave = { vm.upsertProfile(it); adding = false })
    }
    editing?.let { p ->
        ProfileDialog(p, onDismiss = { editing = null }, onSave = { vm.upsertProfile(it); editing = null })
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text.uppercase(), color = C.dim, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 8.dp))
}

@Composable
private fun ProfileDialog(initial: Profile?, onDismiss: () -> Unit, onSave: (Profile) -> Unit) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var kind by remember { mutableStateOf(initial?.kind ?: "openai") }
    var url by remember { mutableStateOf(initial?.baseUrl ?: "") }
    var key by remember { mutableStateOf(initial?.apiKey ?: "") }
    var model by remember { mutableStateOf(initial?.model ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.surface2,
        title = { Text(if (initial == null) "New profile" else "Edit profile", color = C.text) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (initial == null) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Presets.all.forEach { pr ->
                            Pill(pr.name, selected = false) {
                                name = pr.name; kind = pr.kind; url = pr.baseUrl; model = pr.model
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Pill("Anthropic API", kind == "anthropic") { kind = "anthropic" }
                    Pill("OpenAI-compatible", kind == "openai") { kind = "openai" }
                }
                OutlinedTextField(name, { name = it }, label = { Text("Name") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(url, { url = it }, label = { Text("Base URL") }, singleLine = true, colors = fieldColors())
                OutlinedTextField(
                    key, { key = it }, label = { Text("API key") }, singleLine = true, colors = fieldColors(),
                    visualTransformation = PasswordVisualTransformation(),
                )
                OutlinedTextField(model, { model = it }, label = { Text("Model") }, singleLine = true, colors = fieldColors())
                Spacer(Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.isNotBlank() && model.isNotBlank(),
                onClick = {
                    onSave(Profile(initial?.id ?: "", name.trim(), kind, url.trim(), key.trim(), model.trim()))
                },
            ) { Text("Save", color = C.cyan) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = C.dim) } },
    )
}
