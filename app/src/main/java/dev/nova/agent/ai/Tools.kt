package dev.nova.agent.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File

class ToolDef(val name: String, val description: String, val schema: JsonObject)

/** A sandboxed folder the agent is allowed to touch. */
class Workspace(val root: File) {
    init {
        root.mkdirs()
    }

    private val rootPath: String = root.canonicalPath

    fun resolve(path: String): File {
        val f = File(root, path.trim().trimStart('/')).canonicalFile
        require(f.path == rootPath || f.path.startsWith(rootPath + File.separator)) { "Path escapes workspace: $path" }
        return f
    }

    fun rel(f: File): String = f.canonicalPath.removePrefix(rootPath).trimStart('/').ifEmpty { "." }

    fun files(): List<File> = root.walkTopDown().filter { it.isFile }.toList()
}

object Tools {
    private fun schema(vararg props: Pair<String, String>): JsonObject = buildJsonObject {
        put("type", "object")
        putJsonObject("properties") {
            props.forEach { (k, d) ->
                putJsonObject(k) {
                    put("type", "string")
                    put("description", d)
                }
            }
        }
        putJsonArray("required") { props.forEach { add(JsonPrimitive(it.first)) } }
    }

    val defs: List<ToolDef> = listOf(
        ToolDef("list_files", "List files and folders in a workspace directory (not recursive).", schema("path" to "Directory path, '.' for the workspace root")),
        ToolDef("read_file", "Read a text file from the workspace.", schema("path" to "File path")),
        ToolDef("write_file", "Create or overwrite a file. Parent folders are created automatically.", schema("path" to "File path", "content" to "Complete file content")),
        ToolDef("edit_file", "Replace exactly one occurrence of a text snippet inside a file.", schema("path" to "File path", "old" to "Exact text to find (must occur once)", "new" to "Replacement text")),
        ToolDef("delete_file", "Delete a file or folder in the workspace.", schema("path" to "Path to delete")),
        ToolDef("search_files", "Case-insensitive text search through all workspace files.", schema("query" to "Text to look for")),
        ToolDef("fetch_url", "Download a web page or API response with HTTP GET and return its text.", schema("url" to "http(s) URL")),
    )

    private fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.req(k: String): String = str(k) ?: throw IllegalArgumentException("Missing argument '$k'")

    /** Returns (output, isError). */
    suspend fun run(ws: Workspace, http: OkHttpClient, name: String, input: JsonObject): Pair<String, Boolean> =
        withContext(Dispatchers.IO) {
            try {
                Pair(exec(ws, http, name, input), false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Pair("Error: ${e.message ?: e.javaClass.simpleName}", true)
            }
        }

    private fun exec(ws: Workspace, http: OkHttpClient, name: String, input: JsonObject): String {
        when (name) {
            "list_files" -> {
                val d = ws.resolve(input.str("path") ?: ".")
                require(d.isDirectory) { "Not a directory" }
                val list = (d.listFiles() ?: emptyArray()).sortedWith(compareBy({ !it.isDirectory }, { it.name }))
                return list.joinToString("\n") { if (it.isDirectory) it.name + "/" else "${it.name}  (${it.length()} bytes)" }
                    .ifEmpty { "(empty)" }
            }
            "read_file" -> {
                val f = ws.resolve(input.req("path"))
                require(f.isFile) { "File not found" }
                val t = f.readText()
                return if (t.length > 20000) t.take(20000) + "\n…[truncated, ${t.length} chars total]" else t
            }
            "write_file" -> {
                val f = ws.resolve(input.req("path"))
                val c = input.req("content")
                f.parentFile?.mkdirs()
                f.writeText(c)
                return "Wrote ${c.length} chars to ${ws.rel(f)}"
            }
            "edit_file" -> {
                val f = ws.resolve(input.req("path"))
                require(f.isFile) { "File not found" }
                val old = input.req("old")
                require(old.isNotEmpty()) { "'old' must not be empty" }
                val t = f.readText()
                val n = t.split(old).size - 1
                require(n == 1) { "Expected exactly 1 match for 'old', found $n" }
                f.writeText(t.replace(old, input.req("new")))
                return "Edited ${ws.rel(f)}"
            }
            "delete_file" -> {
                val f = ws.resolve(input.req("path"))
                require(f.canonicalPath != ws.root.canonicalPath) { "Cannot delete the workspace root" }
                require(f.exists()) { "Not found" }
                f.deleteRecursively()
                return "Deleted ${ws.rel(f)}"
            }
            "search_files" -> {
                val q = input.req("query")
                val out = ArrayList<String>()
                for (f in ws.files()) {
                    if (f.length() > 500_000) continue
                    val lines = try { f.readLines() } catch (e: Exception) { continue }
                    for ((i, l) in lines.withIndex()) {
                        if (l.contains(q, ignoreCase = true)) out += "${ws.rel(f)}:${i + 1}: ${l.trim().take(200)}"
                        if (out.size >= 60) break
                    }
                    if (out.size >= 60) break
                }
                return if (out.isEmpty()) "No matches" else out.joinToString("\n")
            }
            "fetch_url" -> {
                val url = input.req("url")
                require(url.startsWith("http://") || url.startsWith("https://")) { "URL must start with http(s)://" }
                val req = Request.Builder().url(url).header("User-Agent", "Nova-Agent/1.0").build()
                http.newCall(req).execute().use { r ->
                    val ct = r.header("Content-Type").orEmpty()
                    var body = r.body?.string().orEmpty()
                    if (ct.contains("html")) {
                        body = body
                            .replace(Regex("(?is)<(script|style)[^>]*>.*?</\\1>"), " ")
                            .replace(Regex("(?s)<[^>]+>"), " ")
                            .replace(Regex("[ \\t]+"), " ")
                            .replace(Regex("\\n\\s*\\n+"), "\n")
                    }
                    val head = "HTTP ${r.code}\n"
                    return head + if (body.length > 15000) body.take(15000) + "\n…[truncated]" else body
                }
            }
            else -> throw IllegalArgumentException("Unknown tool: $name")
        }
    }
}
