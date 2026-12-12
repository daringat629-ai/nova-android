package dev.nova.agent.data

import kotlinx.serialization.Serializable
import java.util.UUID

const val DEFAULT_PROMPT =
    "You are Nova, a fast and capable AI coding and research agent running on the user's Android phone. " +
        "Be concise and direct. Use Markdown with fenced code blocks (with a language tag). " +
        "When asked to create or change files, use your tools to do it in the workspace instead of only printing code. " +
        "Verify your work by reading files back when it matters, and finish with a short summary. " +
        "Reply in the language the user writes in."

/** One piece of a message: plain text, a tool call made by the model, or the result of a tool call. */
@Serializable
data class Block(
    val type: String, // "text" | "tool_use" | "tool_result"
    val text: String = "",
    val id: String = "",
    val name: String = "",
    val input: String = "{}",
    val isError: Boolean = false,
)

@Serializable
data class Msg(val role: String, val blocks: List<Block>) // role: "user" | "assistant"

@Serializable
data class Session(
    val id: String,
    val title: String = "New chat",
    val updated: Long = 0L,
    val messages: List<Msg> = emptyList(),
)

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val kind: String, // "anthropic" | "openai"
    val baseUrl: String,
    val apiKey: String = "",
    val model: String,
)

@Serializable
data class Settings(
    val profiles: List<Profile> = emptyList(),
    val activeProfile: String = "",
    val systemPrompt: String = DEFAULT_PROMPT,
    val agentMode: Boolean = true,
)

object Presets {
    val all = listOf(
        Profile("", "Anthropic", "anthropic", "https://api.anthropic.com", "", "claude-sonnet-5-5"),
        Profile("", "OpenAI", "openai", "https://api.openai.com/v1", "", "gpt-4o"),
        Profile("", "OpenRouter", "openai", "https://openrouter.ai/api/v1", "", "openrouter/auto"),
        Profile("", "Groq", "openai", "https://api.groq.com/openai/v1", "", "llama-3.3-70b-versatile"),
        Profile("", "Ollama (LAN)", "openai", "http://192.168.1.10:11434/v1", "", "llama3.2"),
    )

    fun defaultSettings(): Settings {
        val ps = all.take(3).map { it.copy(id = UUID.randomUUID().toString()) }
        return Settings(profiles = ps, activeProfile = ps.first().id)
    }
}
