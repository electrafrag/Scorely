package com.scorely.app.data

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.applicationContext.getSharedPreferences("scorely", Context.MODE_PRIVATE)

    /** Key typed by the user, or the one baked in at build time (from the API_SPORTS_KEY CI secret). */
    var apiKey: String
        get() = (sp.getString("api_key", "") ?: "").ifBlank { com.scorely.app.BuildConfig.DEFAULT_API_KEY }
        set(v) = sp.edit().putString("api_key", v.trim()).apply()

    /** Only what the user typed; never the built-in key. */
    val storedApiKey: String get() = sp.getString("api_key", "") ?: ""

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

    /** Optional GitHub token (read access to this repo's contents) so a private repo's releases can be checked. */
    var githubToken: String
        get() = sp.getString("github_token", "") ?: ""
        set(v) = sp.edit().putString("github_token", v.trim()).apply()

    var onboarded: Boolean
        get() = sp.getBoolean("onboarded", false)
        set(v) = sp.edit().putBoolean("onboarded", v).apply()

    var userName: String
        get() = sp.getString("user_name", "") ?: ""
        set(v) = sp.edit().putString("user_name", v.trim()).apply()

    var darkTheme: Boolean
        get() = sp.getBoolean("dark_theme", true)
        set(v) = sp.edit().putBoolean("dark_theme", v).apply()

    /** Favourite sports as enum names. */
    var favSports: Set<String>
        get() = sp.getStringSet("fav_sports", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("fav_sports", v).apply()

    var favLeagues: List<FavItem>
        get() = readItems("fav_leagues")
        set(v) = writeItems("fav_leagues", v)

    var favPlayers: List<FavItem>
        get() = readItems("fav_players")
        set(v) = writeItems("fav_players", v)

    private fun readItems(key: String): List<FavItem> = (sp.getString(key, "") ?: "").split('\n').mapNotNull { l ->
        val p = l.split('|', limit = 3)
        val id = p.getOrNull(0)?.toIntOrNull() ?: return@mapNotNull null
        FavItem(id, p.getOrNull(1) ?: return@mapNotNull null, p.getOrNull(2)?.ifBlank { null })
    }

    private fun writeItems(key: String, v: List<FavItem>) =
        sp.edit().putString(key, v.joinToString("\n") { "${it.id}|${it.name.replace('|', ' ').replace('\n', ' ')}|${it.image ?: ""}" }).apply()

    /** In-app notification history, newest first: "millis|title|text". */
    var notifLog: List<NotifEntry>
        get() = (sp.getString("notif_log", "") ?: "").split('\n').mapNotNull { l ->
            val p = l.split('|', limit = 3)
            val t = p.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            NotifEntry(t, p.getOrNull(1) ?: "", p.getOrNull(2) ?: "")
        }
        set(v) = sp.edit().putString("notif_log", v.take(60).joinToString("\n") { "${it.at}|${it.title.replace('|', ' ').replace('\n', ' ')}|${it.text.replace('|', ' ').replace('\n', ' ')}" }).apply()

    var notifSeen: Long
        get() = sp.getLong("notif_seen", 0L)
        set(v) = sp.edit().putLong("notif_seen", v).apply()

    fun logNotification(title: String, text: String) {
        notifLog = listOf(NotifEntry(System.currentTimeMillis(), title, text)) + notifLog
    }
}

data class FavItem(val id: Int, val name: String, val image: String?)
data class NotifEntry(val at: Long, val title: String, val text: String)
