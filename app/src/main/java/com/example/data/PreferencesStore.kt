package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONObject

private val Context.uniMasterPrefs by preferencesDataStore(name = "unimaster_preferences")

class PreferencesStore(private val context: Context) {
    private val keyProfile = stringPreferencesKey("student_profile_json")
    private val keyTheme = stringPreferencesKey("theme_mode")

    val profileFlow: Flow<StudentProfile?> = context.uniMasterPrefs.data.map { prefs ->
        val raw = prefs[keyProfile] ?: return@map null
        parseProfile(raw)
    }

    val themeModeFlow: Flow<ThemeMode> = context.uniMasterPrefs.data.map { prefs ->
        val raw = prefs[keyTheme] ?: ThemeMode.SYSTEM.name
        ThemeMode.entries.firstOrNull { it.name == raw } ?: ThemeMode.SYSTEM
    }

    suspend fun saveProfile(profile: StudentProfile?) {
        context.uniMasterPrefs.edit { prefs ->
            if (profile == null) {
                prefs.remove(keyProfile)
            } else {
                prefs[keyProfile] = encodeProfile(profile)
            }
        }
    }

    suspend fun saveThemeMode(mode: ThemeMode) {
        context.uniMasterPrefs.edit { prefs ->
            prefs[keyTheme] = mode.name
        }
    }

    private fun encodeProfile(profile: StudentProfile): String =
        JSONObject()
            .put("id", profile.id)
            .put("name", profile.name)
            .put("email", profile.email)
            .put("program", profile.program)
            .put("level", profile.level.name)
            .put("createdAt", profile.createdAt)
            .toString()

    private fun parseProfile(raw: String): StudentProfile? = runCatching {
        val obj = JSONObject(raw)
        StudentProfile(
            id = obj.getString("id"),
            name = obj.getString("name"),
            email = obj.getString("email"),
            program = obj.optString("program", "General Studies"),
            level = AcademicLevel.entries.firstOrNull { it.name == obj.optString("level") }
                ?: AcademicLevel.FINAL_YEAR,
            createdAt = obj.optLong("createdAt", System.currentTimeMillis())
        )
    }.getOrNull()
}
