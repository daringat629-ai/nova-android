package dev.nova.agent.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.nova.agent.data.Block
import dev.nova.agent.data.Msg
import dev.nova.agent.vm.ChatViewModel
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject

private sealed class UiItem {
    class User(val text: String) : UiItem()
    class Asst(val text: String) : UiItem()
    class Tool(val use: Block, val result: Block?) : UiItem()
    class Live(val text: String) : UiItem()
    object Thinking : UiItem()
}

private fun buildItems(messages: List<Msg>, partial: List<Block>, live: String, busy: Boolean): List<UiItem> {
    val results = HashMap<String, Block>()
    messages.forEach { m -> m.blocks.forEach { if (it.type == "tool_result") results[it.id] = it } }
    partial.forEach { results[it.id] = it }
    val out = ArrayList<UiItem>()
    for (m in messages) {
        for (b in m.blocks) {
            if (m.role == "user" && b.type == "text") out.add(UiItem.User(b.text))
            else if (m.role == "assistant" && b.type == "text") out.add(UiItem.Asst(b.text))
            else if (b.type == "tool_use") out.add(UiItem.Tool(b, results[b.id]))
        }
    }
    if (busy) {
        val pending = out.any { it is UiItem.Tool && it.result == null }
        if (live.isNotEmpty()) out.add(UiItem.Live(live)) else if (!pending) out.add(UiItem.Thinking)
    }
    return out
}

@Composable
fun ChatScreen(vm: ChatViewModel, onSettings: () -> Unit, onFiles: () -> Unit) {
    val drawer = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    BackHandler(enabled = drawer.isOpen) { scope.launch { drawer.close() } }

    ModalNavigationDrawer(
        drawerState = drawer,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = C.surface) {
                DrawerContent(
                    vm,
                    onClose = { scope.launch { drawer.close() } },
                    onSettings = { scope.launch { drawer.close() }; onSettings() },
                    onFiles = { scope.launch { drawer.close() }; onFiles() },
                )
            }
        },
    ) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding()) {
            TopBar(vm, onMenu = { scope.launch { drawer.open() } })
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val items = remember(vm.messages, vm.partial, vm.live, vm.busy) {
                    buildItems(vm.messages, vm.partial, vm.live, vm.busy)
                }
                if (items.isEmpty()) Hero(onPick = { vm.send(it) }) else MessageList(vm, items)
            }
            AnimatedVisibility(vm.error != null, enter = fadeIn() + expandVertically(), exit = fadeOut() + shrinkVertically()) {
                ErrorBanner(vm.error.orEmpty(), onRetry = { vm.retry() }, onDismiss = { vm.dismissError() })
            }
            Composer(busy = vm.busy, onSend = { vm.send(it) }, onStop = { vm.stop() })
        }
    }
}

// ------------------------------------------------------------------ top bar

@Composable
private fun TopBar(vm: ChatViewModel, onMenu: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val agentOn = vm.settings.agentMode
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMenu) { Icon(Icons.Default.Menu, "Menu", tint = C.text) }
        Column(Modifier.weight(1f)) {
            Text(
                "Nova",
                style = TextStyle(brush = NovaGradient, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold),
            )
            Box {
                Row(
                    Modifier.clip(RoundedCornerShape(8.dp)).clickable { menu = true },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        vm.activeProfile?.model ?: "no model",
                        color = C.dim,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 190.dp),
                    )
                    Icon(Icons.Default.KeyboardArrowDown, null, tint = C.dim, modifier = Modifier.size(16.dp))
                }
                DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.background(C.surface2)) {
                    vm.settings.profiles.forEach { p ->
                        DropdownMenuItem(
                            text = { Text("${p.name} · ${p.model}", color = if (p.id == vm.activeProfile?.id) C.cyan else C.text) },
                            onClick = { vm.setActive(p.id); menu = false },
                        )
                    }
                }
            }
        }
        val pillBg by animateColorAsState(if (agentOn) C.violet.copy(alpha = 0.30f) else C.surface2, label = "pill")
        Row(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(pillBg)
                .border(1.dp, if (agentOn) C.violet else C.line, RoundedCornerShape(50))
                .clickable { vm.setAgentMode(!agentOn) }
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.Build, null, tint = if (agentOn) C.cyan else C.dim, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(6.dp))
            Text("Agent", color = if (agentOn) C.text else C.dim, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
        IconButton(onClick = { vm.newChat() }) { Icon(Icons.Default.Add, "New chat", tint = C.text) }
    }
}

// ------------------------------------------------------------------ drawer

@Composable
private fun DrawerContent(vm: ChatViewModel, onClose: () -> Unit, onSettings: () -> Unit, onFiles: () -> Unit) {
    Column(Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            NovaOrb(44.dp)
            Spacer(Modifier.width(10.dp))
            Text("Nova", style = TextStyle(brush = NovaGradient, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold))
        }
        Spacer(Modifier.height(18.dp))
        GradientButton("＋  New chat", Modifier.fillMaxWidth()) { vm.newChat(); onClose() }
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("Workspace files", false, onFiles)
            Pill("Settings", false, onSettings)
        }
        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = C.line)
        Text("Recent", color = C.dim, fontSize = 12.sp, modifier = Modifier.padding(vertical = 10.dp))
        if (vm.sessions.isEmpty()) Text("No chats yet", color = C.dim, fontSize = 14.sp)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(vm.sessions, key = { it.id }) { s ->
                val sel = s.id == vm.currentId
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (sel) C.violet.copy(alpha = 0.22f) else Color.Transparent)
                        .clickable { vm.openSession(s.id); onClose() }
                        .padding(start = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(s.title, color = C.text, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.deleteSession(s.id) }) {
                        Icon(Icons.Default.Delete, "Delete", tint = C.dim, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ empty state

@Composable
private fun Hero(onPick: (String) -> Unit) {
    val suggestions = listOf(
        "Build a to-do web app in a single HTML file" to "Creates index.html in the workspace",
        "Write a Python script that renames files by date" to "Code you can copy anywhere",
        "Fetch news.ycombinator.com and summarize the top stories" to "Agent browses the web for you",
        "Explain how Android runs on top of the Linux kernel" to "Plain-language deep dive",
    )
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Appear { NovaOrb(128.dp) }
        Spacer(Modifier.height(16.dp))
        Appear(delayMs = 120) {
            Text(
                "What shall we build?",
                style = TextStyle(brush = NovaGradient, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center),
            )
        }
        Spacer(Modifier.height(6.dp))
        Appear(delayMs = 200) {
            Text("Chat, code and automate — right on your phone.", color = C.dim, fontSize = 15.sp, textAlign = TextAlign.Center)
        }
        Spacer(Modifier.height(26.dp))
        suggestions.forEachIndexed { i, (title, sub) ->
            Appear(delayMs = 300 + i * 90) {
                Column(
                    Modifier
                        .padding(vertical = 5.dp)
                        .fillMaxWidth()
                        .glass(16.dp)
                        .clickable { onPick(title) }
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    Text(title, color = C.text, fontSize = 14.5.sp, fontWeight = FontWeight.Medium)
                    Text(sub, color = C.dim, fontSize = 12.sp)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ messages

@Composable
private fun MessageList(vm: ChatViewModel, items: List<UiItem>) {
    val state = rememberLazyListState()
    val rev = remember(items) { items.asReversed() }
    LaunchedEffect(items.size) { state.animateScrollToItem(0) }
    LazyColumn(
        state = state,
        reverseLayout = true,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        itemsIndexed(rev, key = { i, _ -> items.size - 1 - i }) { i, item ->
            val fresh = i < 3
            when (item) {
                is UiItem.User -> Appear(fresh) { UserBubble(item.text) }
                is UiItem.Asst -> Appear(fresh) { AssistantRow { Markdown(item.text) } }
                is UiItem.Tool -> Appear(fresh) { ToolCard(item.use, item.result) }
                is UiItem.Live -> AssistantRow { Markdown(item.text + " ▍") }
                UiItem.Thinking -> AssistantRow { ThinkingDots() }
            }
        }
    }
}

@Composable
private fun UserBubble(text: String) {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
        Text(
            text,
            color = Color.White,
            fontSize = 15.5.sp,
            lineHeight = 22.sp,
            modifier = Modifier
                .widthIn(max = 320.dp)
                .clip(RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF6D28D9), Color(0xFF4F46E5), Color(0xFF0891B2))))
                .padding(horizontal = 16.dp, vertical = 11.dp),
        )
    }
}

@Composable
private fun AssistantRow(content: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            Modifier.padding(top = 4.dp).size(26.dp).clip(CircleShape).background(NovaGradient),
            contentAlignment = Alignment.Center,
        ) { Text("✦", color = Color.White, fontSize = 13.sp) }
        Spacer(Modifier.width(10.dp))
        Box(Modifier.weight(1f)) { content() }
    }
}

// ------------------------------------------------------------------ tool card

private fun toolSummary(input: String): String {
    val o: JsonObject = try { Json.parseToJsonElement(input).jsonObject } catch (e: Exception) { return "" }
    for (k in listOf("path", "query", "url")) {
        ((o[k]) as? JsonPrimitive)?.contentOrNull?.let { return it }
    }
    return ""
}

@Composable
private fun ToolCard(use: Block, result: Block?) {
    var open by remember { mutableStateOf(false) }
    val state = if (result == null) 0 else if (result.isError) 2 else 1
    val borderColor = when (state) {
        0 -> {
            val t = rememberInfiniteTransition(label = "tool")
            val a by t.animateFloat(0.25f, 0.95f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "a")
            C.violet.copy(alpha = a)
        }
        1 -> C.ok.copy(alpha = 0.40f)
        else -> C.err.copy(alpha = 0.60f)
    }
    val arrow by animateFloatAsState(if (open) 180f else 0f, label = "arrow")
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(C.surface.copy(alpha = 0.85f))
            .border(1.dp, borderColor, shape)
            .clickable { open = !open }
            .animateContentSize()
            .padding(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            when (state) {
                0 -> CircularProgressIndicator(Modifier.size(16.dp), color = C.violet, strokeWidth = 2.dp)
                1 -> Text("✓", color = C.ok, fontWeight = FontWeight.Bold)
                else -> Text("✕", color = C.err, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(10.dp))
            Text(use.name, color = C.text, fontFamily = FontFamily.Monospace, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.width(8.dp))
            Text(
                toolSummary(use.input),
                color = C.dim,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            Icon(Icons.Default.KeyboardArrowDown, null, tint = C.dim, modifier = Modifier.size(18.dp).rotate(arrow))
        }
        if (open) {
            Spacer(Modifier.height(8.dp))
            Text("INPUT", color = C.dim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(use.input.take(1500), color = C.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            if (result != null) {
                Spacer(Modifier.height(8.dp))
                Text(if (result.isError) "ERROR" else "RESULT", color = if (result.isError) C.err else C.dim, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(result.text.take(1500), color = C.text, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
            }
        }
    }
}

// ------------------------------------------------------------------ bottom

@Composable
private fun ErrorBanner(msg: String, onRetry: () -> Unit, onDismiss: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(C.err.copy(alpha = 0.16f))
            .border(1.dp, C.err.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(msg, color = C.text, fontSize = 13.sp, maxLines = 4, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Text("Retry", color = C.cyan, fontWeight = FontWeight.SemiBold, fontSize = 13.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onRetry() }.padding(8.dp))
        Text("✕", color = C.dim, fontSize = 14.sp,
            modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { onDismiss() }.padding(8.dp))
    }
}

@Composable
private fun Composer(busy: Boolean, onSend: (String) -> Unit, onStop: () -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val canSend = text.isNotBlank()
    val active = canSend || busy
    val scale by animateFloatAsState(if (active) 1f else 0.9f, spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "send")
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.Bottom) {
        val shape = RoundedCornerShape(26.dp)
        Box(
            Modifier
                .weight(1f)
                .clip(shape)
                .background(C.surface.copy(alpha = 0.92f))
                .border(1.dp, if (canSend) C.violet.copy(alpha = 0.7f) else C.line, shape)
                .padding(horizontal = 18.dp, vertical = 13.dp),
        ) {
            if (text.isEmpty()) Text("Message Nova…", color = C.dim, fontSize = 16.sp)
            BasicTextField(
                value = text,
                onValueChange = { text = it },
                textStyle = TextStyle(color = C.text, fontSize = 16.sp),
                cursorBrush = SolidColor(C.cyan),
                maxLines = 6,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.width(8.dp))
        Box(
            Modifier
                .size(50.dp)
                .scale(scale)
                .clip(CircleShape)
                .background(if (active) NovaGradient else SolidColor(C.surface2), CircleShape)
                .clickable {
                    if (busy) onStop()
                    else if (canSend) {
                        onSend(text.trim())
                        text = ""
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Crossfade(busy, label = "sendicon") { b ->
                if (b) Box(Modifier.size(16.dp).background(Color.White, RoundedCornerShape(4.dp)))
                else Icon(Icons.AutoMirrored.Filled.Send, "Send", tint = Color.White, modifier = Modifier.size(22.dp))
            }
        }
    }
}
