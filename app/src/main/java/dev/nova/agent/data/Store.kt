package dev.nova.agent.data

import android.content.Context
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

/** Local persistence: settings in SharedPreferences, chat history in a JSON file. */
class Store(ctx: Context) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val prefs = ctx.getSharedPreferences("nova", Context.MODE_PRIVATE)
    private val file = File(ctx.filesDir, "sessions.json")

    fun loadSettings(): Settings = try {
        json.decodeFromString<Settings>(prefs.getString("settings", null) ?: error("none"))
    } catch (e: Exception) {
        Presets.defaultSettings()
    }

    fun saveSettings(s: Settings) {
        prefs.edit().putString("settings", json.encodeToString(s)).apply()
    }

    fun loadSessions(): List<Session> = try {
        json.decodeFromString<List<Session>>(file.readText())
    } catch (e: Exception) {
        emptyList()
    }

    fun saveSessions(list: List<Session>) {
        try {
            file.writeText(json.encodeToString(list))
        } catch (_: Exception) {
        }
    }
}
