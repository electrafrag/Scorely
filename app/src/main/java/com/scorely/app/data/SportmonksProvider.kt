package com.scorely.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

/**
 * Football data from Sportmonks (https://www.sportmonks.com), API v3.
 * Which leagues you get depends on your Sportmonks plan; odds need their odds add-on.
 */
class SportmonksProvider(private val token: String) {

    companion object {
        val LEAGUES = listOf(
            LeagueInfo(2, "Champions League"),
            LeagueInfo(8, "Premier League"),
            LeagueInfo(564, "La Liga"),
            LeagueInfo(384, "Serie A"),
            LeagueInfo(82, "Bundesliga"),
            LeagueInfo(301, "Ligue 1"),
            LeagueInfo(271, "Superliga (Denmark)"),
            LeagueInfo(501, "Scottish Premiership"),
        )
    }

    private val seen = ConcurrentHashMap.newKeySet<Int>()
    fun knows(id: Int) = seen.contains(id)

    private suspend fun get(path: String, include: String? = null, extra: String = ""): JSONObject =
        withContext(Dispatchers.IO) {
            val q = buildString {
                append("api_token=").append(URLEncoder.encode(token, "UTF-8"))
                if (include != null) append("&include=").append(include)
                if (extra.isNotEmpty()) append("&").append(extra)
            }
            val c = URL("https://api.sportmonks.com/v3/football/$path?$q").openConnection() as HttpURLConnection
            c.connectTimeout = 10_000
            c.readTimeout = 20_000
            try {
                val code = c.responseCode
                val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
                if (code == 401 || code == 403) throw IOException("key rejected ($code)")
                if (code !in 200..299) throw IOException("HTTP $code")
                JSONObject(body)
            } finally {
                c.disconnect()
            }
        }

    private fun JSONArray?.objs(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    suspend fun matches(date: LocalDate): List<Match> {
        val out = mutableListOf<Match>()
        var page = 1
        while (page <= 4) {
            val root = get(
                "fixtures/date/$date",
                "participants;scores;state;league.country;periods",
                "per_page=50&page=$page",
            )
            root.optJSONArray("data").objs().forEach { o -> parse(o)?.let { out += it } }
            val more = root.optJSONObject("pagination")?.optBoolean("has_more") ?: false
            if (!more) break
            page++
        }
        out.forEach { seen += it.id }
        return out.sortedWith(compareBy({ it.country }, { it.league }, { it.kickoffMillis }))
    }

    private fun parse(o: JSONObject): Match? {
        val parts = o.optJSONArray("participants").objs()
        val h = parts.firstOrNull { it.optJSONObject("meta")?.optString("location") == "home" } ?: return null
        val a = parts.firstOrNull { it.optJSONObject("meta")?.optString("location") == "away" } ?: return null
        val short = o.optJSONObject("state")?.optString("short_name").orEmpty()
        val status = when (short) {
            "HT" -> MatchStatus.HALFTIME
            "FT", "AET", "FT_PEN", "AWARDED", "WO" -> MatchStatus.FINISHED
            "1H", "2H", "ET", "BREAK", "INT", "ET_BREAK", "PEN_BREAK", "LIVE" -> MatchStatus.LIVE
            else -> MatchStatus.SCHEDULED
        }
        var hs = 0
        var asc = 0
        o.optJSONArray("scores").objs().filter { it.optString("description") == "CURRENT" }.forEach { s ->
            val sc = s.optJSONObject("score") ?: return@forEach
            when (sc.optString("participant")) {
                "home" -> hs += sc.optInt("goals")
                "away" -> asc += sc.optInt("goals")
            }
        }
        val minute = when (status) {
            MatchStatus.LIVE -> o.optJSONArray("periods").objs().firstOrNull { it.optBoolean("ticking") }
                ?.optInt("minutes")?.takeIf { it > 0 }
            MatchStatus.HALFTIME -> 45
            else -> null
        }
        val kick = o.optLong("starting_at_timestamp").takeIf { it > 0 }?.let { it * 1000 }
            ?: runCatching {
                LocalDateTime.parse(o.optString("starting_at").replace(' ', 'T')).toInstant(ZoneOffset.UTC).toEpochMilli()
            }.getOrDefault(0L)
        val league = o.optJSONObject("league")
        fun team(p: JSONObject) = Team(p.optInt("id"), p.optString("name"), p.optString("image_path").ifBlank { null })
        return Match(
            id = o.optInt("id"),
            leagueId = o.optInt("league_id"),
            league = league?.optString("name").orEmpty().ifBlank { "League" },
            country = league?.optJSONObject("country")?.optString("name").orEmpty(),
            home = team(h),
            away = team(a),
            homeScore = if (status == MatchStatus.SCHEDULED) null else hs,
            awayScore = if (status == MatchStatus.SCHEDULED) null else asc,
            status = status,
            minute = minute,
            kickoffMillis = kick,
            leagueLogo = league?.optString("image_path")?.ifBlank { null },
        )
    }

    suspend fun detail(id: Int): MatchDetail = coroutineScope {
        val fx = async {
            get(
                "fixtures/$id",
                "participants;scores;state;league.country;periods;events;lineups;statistics;formations",
            )
        }
        val odds = async { runCatching { get("odds/pre-match/fixtures/$id", "bookmaker") }.getOrNull() }

        val data = fx.await().getJSONObject("data")
        val match = parse(data) ?: throw IOException("Match not found")
        val homeId = match.home.id

        val events = data.optJSONArray("events").objs().mapNotNull { e ->
            val type = when (e.optInt("type_id")) {
                14 -> EventType.GOAL
                15 -> EventType.OWN_GOAL
                16 -> EventType.PENALTY_GOAL
                19 -> EventType.YELLOW
                20, 21 -> EventType.RED
                else -> return@mapNotNull null
            }
            MatchEvent(
                e.optInt("minute"), type,
                if (e.optInt("participant_id") == homeId) Side.HOME else Side.AWAY,
                e.optString("player_name"), e.optString("info"),
            )
        }.sortedBy { it.minute }

        val formations = data.optJSONArray("formations").objs()
            .associate { it.optInt("participant_id") to it.optString("formation") }
        val lineups = data.optJSONArray("lineups").objs()
        fun lineupFor(teamId: Int): Lineup? {
            val starters = lineups.filter { it.optInt("team_id") == teamId && it.optInt("type_id") == 11 }
                .sortedBy { it.optInt("formation_position", 99) }
            if (starters.isEmpty()) return null
            return Lineup(
                formations[teamId].orEmpty(),
                starters.map {
                    LineupPlayer(
                        it.optInt("jersey_number"),
                        it.optString("player_name"),
                        when (it.optInt("position_id")) { 24 -> "GK"; 25 -> "DF"; 26 -> "MF"; 27 -> "FW"; else -> "" },
                    )
                },
            )
        }

        val stats = data.optJSONArray("statistics").objs()
        fun statLine(label: String, typeId: Int, suffix: String = ""): StatLine? {
            fun value(teamId: Int): Double? = stats
                .firstOrNull { it.optInt("type_id") == typeId && it.optInt("participant_id") == teamId }
                ?.optJSONObject("data")?.optDouble("value")?.takeIf { !it.isNaN() }
            val hv = value(homeId)
            val av = value(match.away.id)
            if (hv == null && av == null) return null
            val h = hv ?: 0.0
            val a = av ?: 0.0
            return StatLine(label, "${h.toInt()}$suffix", "${a.toInt()}$suffix", if (h + a == 0.0) 0.5f else (h / (h + a)).toFloat())
        }
        val statLines = listOfNotNull(
            statLine("Possession", 45, "%"),
            statLine("Shots", 42),
            statLine("Shots on target", 86),
            statLine("Corners", 34),
        )

        val books = parseBooks(odds.await())
        val shown = if (books.isNotEmpty()) {
            match.copy(odds = Odds(books[0].name, books[0].home, books[0].draw, books[0].away))
        } else match

        seen += id
        MatchDetail(
            match = shown,
            events = events,
            stats = statLines,
            homeLineup = lineupFor(homeId),
            awayLineup = lineupFor(match.away.id),
            shots = emptyList(),
            pitch = null,
            hasShotData = false,
            bookmakers = books,
        )
    }

    private fun parseBooks(root: JSONObject?): List<BookOdds> {
        val rows = root?.optJSONArray("data").objs().filter { it.optInt("market_id") == 1 }
        return rows.groupBy { it.optInt("bookmaker_id") }.mapNotNull { (_, list) ->
            val name = list.firstNotNullOfOrNull { it.optJSONObject("bookmaker")?.optString("name")?.ifBlank { null } }
                ?: return@mapNotNull null
            fun price(vararg labels: String): Double? = list
                .firstOrNull { it.optString("label").lowercase() in labels }
                ?.optString("value")?.toDoubleOrNull()
            BookOdds(name, price("home", "1"), price("draw", "x"), price("away", "2"))
        }.filter { it.home != null || it.away != null }.sortedBy { it.name }
    }

    suspend fun standings(leagueId: Int): List<StandingRow> {
        val league = get("leagues/$leagueId", "currentSeason").optJSONObject("data")
        val season = (league?.optJSONObject("currentseason") ?: league?.optJSONObject("currentSeason"))?.optInt("id") ?: 0
        if (season == 0) return emptyList()
        val rows = get("standings/seasons/$season", "participant;details").optJSONArray("data").objs()
        return rows.map { r ->
            val p = r.optJSONObject("participant")
            val details = r.optJSONArray("details").objs()
            fun d(typeId: Int): Int = details.firstOrNull { it.optInt("type_id") == typeId }?.optInt("value") ?: 0
            StandingRow(
                r.optInt("position"),
                Team(p?.optInt("id") ?: r.optInt("participant_id"), p?.optString("name").orEmpty(), p?.optString("image_path")?.ifBlank { null }),
                d(129), d(130), d(131), d(132), d(179), r.optInt("points"),
            )
        }.sortedBy { it.rank }
    }
}
