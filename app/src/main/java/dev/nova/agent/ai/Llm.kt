package dev.nova.agent.ai

import dev.nova.agent.data.Block
import dev.nova.agent.data.Msg
import dev.nova.agent.data.Profile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.TreeMap

class LlmResult(val blocks: List<Block>, val stop: String)

interface LlmClient {
    suspend fun stream(system: String, msgs: List<Msg>, tools: List<ToolDef>, onText: (String) -> Unit): LlmResult
}

fun makeClient(http: OkHttpClient, p: Profile): LlmClient =
    if (p.kind == "anthropic") AnthropicClient(http, p) else OpenAiClient(http, p)

private val J = Json { ignoreUnknownKeys = true }
private val JSON_MT = "application/json".toMediaType()

private fun parseObj(s: String): JsonObject =
    try { J.parseToJsonElement(s).jsonObject } catch (e: Exception) { JsonObject(emptyMap()) }

private fun JsonObject.s(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull

/** Executes the request and calls [onData] for every SSE `data:` line. Cancelling the coroutine aborts the HTTP call. */
private suspend fun sseStream(http: OkHttpClient, req: Request, onData: (String) -> Unit) {
    withContext(Dispatchers.IO) {
        val call = http.newCall(req)
        val reg = this.coroutineContext[Job]!!.invokeOnCompletion { if (it != null) call.cancel() }
        try {
            call.execute().use { resp ->
                if (!resp.isSuccessful) {
                    throw IOException("HTTP ${resp.code}: ${resp.body?.string().orEmpty().take(500)}")
                }
                val src = resp.body!!.source()
                while (true) {
                    val line = src.readUtf8Line() ?: break
                    if (line.startsWith("data:")) onData(line.removePrefix("data:").trim())
                }
            }
        } finally {
            reg.dispose()
        }
    }
}

// ---------------------------------------------------------------- Anthropic

class AnthropicClient(private val http: OkHttpClient, private val p: Profile) : LlmClient {

    private fun msgJson(m: Msg): JsonObject = buildJsonObject {
        put("role", m.role)
        putJsonArray("content") {
            for (b in m.blocks) {
                if (b.type == "text" && b.text.isBlank()) continue
                addJsonObject {
                    when (b.type) {
                        "text" -> {
                            put("type", "text")
                            put("text", b.text)
                        }
                        "tool_use" -> {
                            put("type", "tool_use")
                            put("id", b.id)
                            put("name", b.name)
                            put("input", parseObj(b.input))
                        }
                        "tool_result" -> {
                            put("type", "tool_result")
                            put("tool_use_id", b.id)
                            put("content", b.text)
                            if (b.isError) put("is_error", true)
                        }
                    }
                }
            }
        }
    }

    override suspend fun stream(
        system: String,
        msgs: List<Msg>,
        tools: List<ToolDef>,
        onText: (String) -> Unit,
    ): LlmResult {
        val body = buildJsonObject {
            put("model", p.model)
            put("max_tokens", 8192)
            put("stream", true)
            if (system.isNotBlank()) put("system", system)
            putJsonArray("messages") { msgs.forEach { add(msgJson(it)) } }
            if (tools.isNotEmpty()) {
                putJsonArray("tools") {
                    tools.forEach { t ->
                        addJsonObject {
                            put("name", t.name)
                            put("description", t.description)
                            put("input_schema", t.schema)
                        }
                    }
                }
            }
        }
        val base = p.baseUrl.trimEnd('/').removeSuffix("/v1")
        val req = Request.Builder()
            .url("$base/v1/messages")
            .header("x-api-key", p.apiKey)
            .header("anthropic-version", "2023-06-01")
            .post(body.toString().toRequestBody(JSON_MT))
            .build()

        val blocks = mutableListOf<Block>()
        var curType = ""
        var curId = ""
        var curName = ""
        val buf = StringBuilder()
        var stop = ""

        sseStream(http, req) { data ->
            val ev = parseObj(data)
            when (ev.s("type")) {
                "content_block_start" -> {
                    val cb = ev["content_block"]?.jsonObject ?: JsonObject(emptyMap())
                    curType = cb.s("type") ?: ""
                    curId = cb.s("id") ?: ""
                    curName = cb.s("name") ?: ""
                    buf.clear()
                }
                "content_block_delta" -> {
                    val d = ev["delta"]?.jsonObject ?: JsonObject(emptyMap())
                    when (d.s("type")) {
                        "text_delta" -> {
                            val t = d.s("text").orEmpty()
                            buf.append(t)
                            onText(t)
                        }
                        "input_json_delta" -> buf.append(d.s("partial_json").orEmpty())
                    }
                }
                "content_block_stop" -> {
                    if (curType == "text" && buf.isNotBlank()) {
                        blocks += Block("text", text = buf.toString())
                    } else if (curType == "tool_use") {
                        blocks += Block("tool_use", id = curId, name = curName, input = buf.toString().ifBlank { "{}" })
                    }
                    buf.clear()
                    curType = ""
                }
                "message_delta" -> {
                    ev["delta"]?.jsonObject?.s("stop_reason")?.let { stop = it }
                }
                "error" -> throw IOException(ev["error"]?.toString() ?: data)
            }
        }
        return LlmResult(blocks, stop)
    }
}

// ---------------------------------------------------------------- OpenAI-compatible

class OpenAiClient(private val http: OkHttpClient, private val p: Profile) : LlmClient {

    private class Acc(var id: String = "", var name: String = "", val args: StringBuilder = StringBuilder())

    private fun messages(system: String, msgs: List<Msg>): JsonArray {
        val list = mutableListOf<JsonObject>()
        if (system.isNotBlank()) {
            list += buildJsonObject {
                put("role", "system")
                put("content", system)
            }
        }
        for (m in msgs) {
            if (m.role == "assistant") {
                val text = m.blocks.filter { it.type == "text" }.joinToString("") { it.text }
                val calls = m.blocks.filter { it.type == "tool_use" }
                list += buildJsonObject {
                    put("role", "assistant")
                    if (text.isBlank() && calls.isNotEmpty()) put("content", JsonNull) else put("content", text)
                    if (calls.isNotEmpty()) {
                        putJsonArray("tool_calls") {
                            calls.forEach { c ->
                                addJsonObject {
                                    put("id", c.id)
                                    put("type", "function")
                                    putJsonObject("function") {
                                        put("name", c.name)
                                        put("arguments", c.input)
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                for (b in m.blocks.filter { it.type == "tool_result" }) {
                    list += buildJsonObject {
                        put("role", "tool")
                        put("tool_call_id", b.id)
                        put("content", b.text)
                    }
                }
                val text = m.blocks.filter { it.type == "text" }.joinToString("\n") { it.text }
                if (text.isNotBlank()) {
                    list += buildJsonObject {
                        put("role", "user")
                        put("content", text)
                    }
                }
            }
        }
        return JsonArray(list)
    }

    override suspend fun stream(
        system: String,
        msgs: List<Msg>,
        tools: List<ToolDef>,
        onText: (String) -> Unit,
    ): LlmResult {
        val body = buildJsonObject {
            put("model", p.model)
            put("stream", true)
            put("messages", messages(system, msgs))
            if (tools.isNotEmpty()) {
                putJsonArray("tools") {
                    tools.forEach { t ->
                        addJsonObject {
                            put("type", "function")
                            putJsonObject("function") {
                                put("name", t.name)
                                put("description", t.description)
                                put("parameters", t.schema)
                            }
                        }
                    }
                }
            }
        }
        val rb = Request.Builder()
            .url(p.baseUrl.trimEnd('/') + "/chat/completions")
            .post(body.toString().toRequestBody(JSON_MT))
        if (p.apiKey.isNotBlank()) rb.header("Authorization", "Bearer ${p.apiKey}")

        val text = StringBuilder()
        val calls = TreeMap<Int, Acc>()
        var stop = ""

        sseStream(http, rb.build()) { data ->
            if (data == "[DONE]" || data.isEmpty()) return@sseStream
            val ev = parseObj(data)
            val ch = ev["choices"]?.jsonArray?.firstOrNull()?.jsonObject ?: return@sseStream
            ch.s("finish_reason")?.let { stop = it }
            val delta = ch["delta"]?.jsonObject ?: return@sseStream
            delta.s("content")?.let {
                if (it.isNotEmpty()) {
                    text.append(it)
                    onText(it)
                }
            }
            delta["tool_calls"]?.jsonArray?.forEach { tc ->
                val o = tc.jsonObject
                val idx = (o["index"] as? JsonPrimitive)?.int ?: 0
                val acc = calls.getOrPut(idx) { Acc() }
                o.s("id")?.let { if (it.isNotEmpty()) acc.id = it }
                val fn = o["function"]?.jsonObject
                fn?.s("name")?.let { if (it.isNotEmpty()) acc.name = it }
                fn?.s("arguments")?.let { acc.args.append(it) }
            }
        }

        val blocks = mutableListOf<Block>()
        if (text.isNotBlank()) blocks += Block("text", text = text.toString())
        for ((idx, a) in calls) {
            if (a.name.isEmpty()) continue
            blocks += Block(
                "tool_use",
                id = a.id.ifEmpty { "call_$idx" },
                name = a.name,
                input = a.args.toString().ifBlank { "{}" },
            )
        }
        return LlmResult(blocks, stop)
    }
}
