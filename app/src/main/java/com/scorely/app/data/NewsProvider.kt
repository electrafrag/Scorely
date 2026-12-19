package com.scorely.app.data

import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import org.json.JSONObject
import java.io.IOException
import java.time.OffsetDateTime

/** Headlines from ESPN's public news feed. Articles open in the browser. */
object NewsProvider {
    private fun paths(sport: Sport): List<String> = when (sport) {
        Sport.FOOTBALL -> listOf("soccer/eng.1", "soccer/esp.1", "soccer/ita.1", "soccer/ger.1", "soccer/uefa.champions")
        Sport.BASKETBALL -> listOf("basketball/nba")
        Sport.F1 -> listOf("racing/f1")
        Sport.MOTOGP -> listOf("racing/motogp")
        Sport.VOLLEYBALL -> emptyList()
    }

    suspend fun load(sport: Sport): List<NewsItem> = coroutineScope {
        val p = paths(sport)
        if (p.isEmpty()) return@coroutineScope emptyList()
        val results = p.map { path -> async { runCatching { fetch(path) } } }.awaitAll()
        if (results.all { it.isFailure }) throw results.first().exceptionOrNull() ?: IOException("No news")
        results.flatMap { it.getOrDefault(emptyList()) }
            .distinctBy { it.url }
            .sortedByDescending { it.publishedMillis }
            .take(40)
    }

    private suspend fun fetch(path: String): List<NewsItem> {
        val root: JSONObject = EspnProvider.getJson("https://site.api.espn.com/apis/site/v2/sports/$path/news?limit=15")
        val articles = root.optJSONArray("articles") ?: return emptyList()
        return (0 until articles.length()).mapNotNull { i ->
            val a = articles.optJSONObject(i) ?: return@mapNotNull null
            val url = a.optJSONObject("links")?.optJSONObject("web")?.optString("href").orEmpty()
            val title = a.optString("headline")
            if (url.isBlank() || title.isBlank()) return@mapNotNull null
            NewsItem(
                title = title,
                summary = a.optString("description"),
                url = url,
                imageUrl = a.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.ifBlank { null },
                publishedMillis = runCatching { OffsetDateTime.parse(a.optString("published")).toInstant().toEpochMilli() }.getOrDefault(0L),
                source = "ESPN",
            )
        }
    }
}
