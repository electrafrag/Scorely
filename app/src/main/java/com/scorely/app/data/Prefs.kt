package com.scorely.app.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("scorely", Context.MODE_PRIVATE)

    var apiKey: String
        get() = sp.getString("api_key", "") ?: ""
        set(v) = sp.edit().putString("api_key", v.trim()).apply()

    var sportmonksKey: String
        get() = sp.getString("sportmonks_key", "") ?: ""
        set(v) = sp.edit().putString("sportmonks_key", v.trim()).apply()

    var forceDemo: Boolean
        get() = sp.getBoolean("force_demo", false)
        set(v) = sp.edit().putBoolean("force_demo", v).apply()

    var palette: Int
        get() = sp.getInt("palette", 0)
        set(v) = sp.edit().putInt("palette", v).apply()

    var hue: Float
        get() = sp.getFloat("hue", 260f)
        set(v) = sp.edit().putFloat("hue", v).apply()

    var notifications: Boolean
        get() = sp.getBoolean("notifications", false)
        set(v) = sp.edit().putBoolean("notifications", v).apply()

    /** Followed teams by id. */
    var followed: Map<Int, Team>
        get() = (sp.getStringSet("followed", emptySet()) ?: emptySet()).mapNotNull { s ->
            val p = s.split('|', limit = 3)
            val id = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
            val name = p.getOrNull(1) ?: return@mapNotNull null
            id to Team(id, name, p.getOrNull(2)?.ifBlank { null })
        }.toMap()
        set(v) = sp.edit().putStringSet("followed", v.values.map { "${it.id}|${it.name}|${it.logo ?: ""}" }.toSet()).apply()

    /** Last seen "score|status" per match, used by the background worker to detect goals. */
    var lastStates: Map<Int, String>
        get() = (sp.getStringSet("last_states", emptySet()) ?: emptySet()).mapNotNull { s ->
            val i = s.indexOf('=')
            if (i < 0) null else s.substring(0, i).toIntOrNull()?.let { it to s.substring(i + 1) }
        }.toMap()
        set(v) = sp.edit().putStringSet("last_states", v.map { "${it.key}=${it.value}" }.toSet()).apply()

    /** Recent search queries, newest first. */
    var searchHistory: List<String>
        get() = (sp.getString("search_history", "") ?: "").split('\n').filter { it.isNotBlank() }
        set(v) = sp.edit().putString("search_history", v.take(8).joinToString("\n")).apply()
}
