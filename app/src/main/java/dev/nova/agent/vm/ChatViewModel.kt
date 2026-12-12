package dev.nova.agent.vm

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.nova.agent.ai.Tools
import dev.nova.agent.ai.Workspace
import dev.nova.agent.ai.makeClient
import dev.nova.agent.data.Block
import dev.nova.agent.data.Msg
import dev.nova.agent.data.Profile
import dev.nova.agent.data.Session
import dev.nova.agent.data.Settings
import dev.nova.agent.data.Store
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import okhttp3.OkHttpClient
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

private const val MAX_TURNS = 16

class ChatViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)
    private val http = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(300, TimeUnit.SECONDS)
        .build()
    private val ws = Workspace(File(app.filesDir, "workspace"))
    private var job: Job? = null

    var settings by mutableStateOf(store.loadSettings()); private set
    var sessions by mutableStateOf(store.loadSessions()); private set
    var currentId by mutableStateOf(UUID.randomUUID().toString()); private set
    var messages by mutableStateOf<List<Msg>>(emptyList()); private set
    var live by mutableStateOf(""); private set
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var partial by mutableStateOf<List<Block>>(emptyList()); private set
    var filesTick by mutableStateOf(0); private set

    val activeProfile: Profile?
        get() = settings.profiles.firstOrNull { it.id == settings.activeProfile } ?: settings.profiles.firstOrNull()

    // ------------------------------------------------------------ chat

    fun send(text: String) {
        if (busy || text.isBlank()) return
        val p = activeProfile
        if (p == null) {
            error = "Add a model profile in Settings first."
            return
        }
        if (p.apiKey.isBlank() && !p.baseUrl.startsWith("http://")) {
            error = "Add an API key for \"${p.name}\" in Settings."
            return
        }
        messages = messages + Msg("user", listOf(Block("text", text = text.trim())))
        persist()
        startRun(p)
    }

    fun retry() {
        val p = activeProfile ?: return
        if (busy || messages.lastOrNull()?.role != "user") return
        startRun(p)
    }

    fun stop() {
        job?.cancel()
    }

    fun dismissError() {
        error = null
    }

    private fun startRun(p: Profile) {
        error = null
        job = viewModelScope.launch { runAgent(p) }
    }

    private fun systemPrompt(): String =
        settings.systemPrompt + if (settings.agentMode) {
            "\n\nYou have tools that operate on a private sandboxed workspace folder on the phone (use relative paths). " +
                "Use them proactively, and tell the user the file names you created."
        } else ""

    private fun parseInput(s: String): JsonObject =
        try { Json.parseToJsonElement(s).jsonObject } catch (e: Exception) { JsonObject(emptyMap()) }

    private suspend fun runAgent(p: Profile) {
        busy = true
        try {
            val client = makeClient(http, p)
            val tools = if (settings.agentMode) Tools.defs else emptyList()
            var turn = 0
            while (turn++ < MAX_TURNS) {
                live = ""
                val res = client.stream(systemPrompt(), messages, tools) { live += it }
                live = ""
                if (res.blocks.isEmpty()) break
                messages = messages + Msg("assistant", res.blocks)
                persist()

                val uses = res.blocks.filter { it.type == "tool_use" }
                if (uses.isEmpty()) break

                partial = emptyList()
                for (u in uses) {
                    val (out, isErr) = Tools.run(ws, http, u.name, parseInput(u.input))
                    partial = partial + Block("tool_result", id = u.id, text = out, isError = isErr)
                    filesTick++
                }
                messages = messages + Msg("user", partial)
                partial = emptyList()
                persist()
            }
        } catch (e: CancellationException) {
            // user pressed stop
        } catch (e: Exception) {
            // a cancelled HTTP call surfaces as IOException("Canceled"); that's not an error to show
            if (currentCoroutineContext().isActive) error = e.message ?: e.javaClass.simpleName
        } finally {
            if (live.isNotBlank()) {
                messages = messages + Msg("assistant", listOf(Block("text", text = live)))
            }
            live = ""
            repairDangling()
            partial = emptyList()
            busy = false
            persist()
        }
    }

    /** If a run was cancelled between a tool call and its result, add synthetic results so the history stays valid. */
    private fun repairDangling() {
        val last = messages.lastOrNull() ?: return
        if (last.role != "assistant") return
        val uses = last.blocks.filter { it.type == "tool_use" }
        if (uses.isEmpty()) return
        val done = partial.associateBy { it.id }
        messages = messages + Msg(
            "user",
            uses.map { done[it.id] ?: Block("tool_result", id = it.id, text = "Cancelled by user", isError = true) },
        )
    }

    private fun persist() {
        if (messages.isEmpty()) return
        val firstText = messages.firstOrNull { it.role == "user" }
            ?.blocks?.firstOrNull { it.type == "text" }?.text.orEmpty()
        val title = firstText.lineSequence().firstOrNull().orEmpty().trim().take(48).ifEmpty { "New chat" }
        val s = Session(currentId, title, System.currentTimeMillis(), messages)
        sessions = listOf(s) + sessions.filter { it.id != currentId }
        store.saveSessions(sessions)
    }

    // ------------------------------------------------------------ sessions

    private fun switchSession(block: () -> Unit) {
        viewModelScope.launch {
            job?.cancelAndJoin()
            error = null
            block()
        }
    }

    fun newChat() = switchSession {
        currentId = UUID.randomUUID().toString()
        messages = emptyList()
    }

    fun openSession(id: String) = switchSession {
        val s = sessions.firstOrNull { it.id == id } ?: return@switchSession
        currentId = s.id
        messages = s.messages
    }

    fun deleteSession(id: String) = switchSession {
        sessions = sessions.filter { it.id != id }
        store.saveSessions(sessions)
        if (id == currentId) {
            currentId = UUID.randomUUID().toString()
            messages = emptyList()
        }
    }

    // ------------------------------------------------------------ settings

    private fun saveSettings(s: Settings) {
        settings = s
        store.saveSettings(s)
    }

    fun setActive(id: String) = saveSettings(settings.copy(activeProfile = id))

    fun upsertProfile(p: Profile) {
        val id = p.id.ifEmpty { UUID.randomUUID().toString() }
        val np = p.copy(id = id)
        val exists = settings.profiles.any { it.id == id }
        val list = if (exists) settings.profiles.map { if (it.id == id) np else it } else settings.profiles + np
        saveSettings(settings.copy(profiles = list, activeProfile = if (exists) settings.activeProfile else id))
    }

    fun deleteProfile(id: String) {
        val list = settings.profiles.filter { it.id != id }
        val active = if (settings.activeProfile == id) list.firstOrNull()?.id.orEmpty() else settings.activeProfile
        saveSettings(settings.copy(profiles = list, activeProfile = active))
    }

    fun setAgentMode(on: Boolean) = saveSettings(settings.copy(agentMode = on))
    fun setSystemPrompt(s: String) = saveSettings(settings.copy(systemPrompt = s))

    // ------------------------------------------------------------ workspace files

    fun listFiles(): List<Pair<String, Long>> = ws.files().map { ws.rel(it) to it.length() }.sortedBy { it.first }

    fun readFile(rel: String): String =
        try { ws.resolve(rel).readText().take(60000) } catch (e: Exception) { "Error: ${e.message}" }

    fun deleteFile(rel: String) {
        try { ws.resolve(rel).delete() } catch (_: Exception) {}
        filesTick++
    }
}
