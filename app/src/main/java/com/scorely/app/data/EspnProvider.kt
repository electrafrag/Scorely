package com.scorely.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap

/**
 * Free, key-less scoreboards from ESPN's public JSON feed (football + basketball).
 * This is an unofficial feed: it can change without notice, which is why [Repository]
 * falls back to demo data whenever it fails.
 */
object EspnProvider {
    private class Feed(val sport: Sport, val path: String, val leagueId: Int, val name: String, val country: String)

    private val feeds = listOf(
        Feed(Sport.FOOTBALL, "soccer/uefa.champions", 7001, "Champions League", "Europe"),
        Feed(Sport.FOOTBALL, "soccer/eng.1", 7002, "Premier League", "England"),
        Feed(Sport.FOOTBALL, "soccer/esp.1", 7003, "La Liga", "Spain"),
        Feed(Sport.FOOTBALL, "soccer/ita.1", 7004, "Serie A", "Italy"),
        Feed(Sport.FOOTBALL, "soccer/ger.1", 7005, "Bundesliga", "Germany"),
        Feed(Sport.FOOTBALL, "soccer/fra.1", 7006, "Ligue 1", "France"),
        Feed(Sport.FOOTBALL, "soccer/gre.1", 7007, "Super League Greece", "Greece"),
        Feed(Sport.BASKETBALL, "basketball/nba", 7101, "NBA", "USA"),
    )

    private val matchCache = ConcurrentHashMap<Int, Match>()
    private val eventCache = ConcurrentHashMap<Int, List<MatchEvent>>()
    private val origin = ConcurrentHashMap<Int, Pair<Feed, LocalDate>>()

    fun knows(id: Int) = matchCache.containsKey(id)

    internal suspend fun getJson(url: String): JSONObject = withContext(Dispatchers.IO) {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Scorely/0.2")
        try {
            if (c.responseCode !in 200..299) throw IOException("HTTP ${c.responseCode}")
            JSONObject(c.inputStream.bufferedReader().readText())
        } finally {
            c.disconnect()
        }
    }

    suspend fun matches(sport: Sport, date: LocalDate): List<Match> = coroutineScope {
        val results = feeds.filter { it.sport == sport }
            .map { f -> async { runCatching { fetch(f, date) } } }
            .awaitAll()
        if (results.isNotEmpty() && results.all { it.isFailure }) {
            throw results.first().exceptionOrNull() ?: IOException("No data")
        }
        results.flatMap { it.getOrDefault(emptyList()) }
            .sortedWith(compareBy({ it.leagueId }, { it.kickoffMillis }))
    }

    suspend fun detail(id: Int): MatchDetail {
        origin[id]?.let { (f, d) -> runCatching { fetch(f, d) } }
        val m = matchCache[id] ?: throw IOException("Match not found")
        var homeLineup: Lineup? = null
        var awayLineup: Lineup? = null
        val f = origin[id]?.first
        if (f != null && f.sport == Sport.FOOTBALL) {
            val root = runCatching {
                getJson("https://site.api.espn.com/apis/site/v2/sports/${f.path}/summary?event=$id")
            }.getOrNull()
            val rosters = root?.optJSONArray("rosters")
            for (i in 0 until (rosters?.length() ?: 0)) {
                val r = rosters!!.getJSONObject(i)
                val lineup = parseRoster(r) ?: continue
                if (r.optString("homeAway") == "home") homeLineup = lineup else awayLineup = lineup
            }
        }
        return MatchDetail(m, eventCache[id].orEmpty(), emptyList(), homeLineup, awayLineup, emptyList(), null, false)
    }

    private fun parseRoster(r: JSONObject): Lineup? {
        val arr = r.optJSONArray("roster") ?: return null
        val players = (0 until arr.length()).mapNotNull { i ->
            val p = arr.optJSONObject(i) ?: return@mapNotNull null
            if (!p.optBoolean("starter")) return@mapNotNull null
            LineupPlayer(
                p.optString("jersey").toIntOrNull() ?: 0,
                p.optJSONObject("athlete")?.optString("displayName").orEmpty(),
                p.optJSONObject("position")?.optString("abbreviation").orEmpty(),
            )
        }
        return if (players.isEmpty()) null else Lineup(r.optString("formation"), players)
    }

    private fun americanToDecimal(v: Double): Double? = when {
        v > 0 -> 1.0 + v / 100.0
        v < 0 -> 1.0 + 100.0 / -v
        else -> null
    }

    private fun moneyLine(o: JSONObject?): Double? {
        o ?: return null
        val v = when (val raw = o.opt("moneyLine")) {
            is Number -> raw.toDouble()
            is String -> raw.toDoubleOrNull()
            else -> null
        } ?: return null
        return americanToDecimal(v)?.let { Math.round(it * 100) / 100.0 }
    }

    private fun parseOdds(comp: JSONObject): Odds? {
        val od = comp.optJSONArray("odds")?.optJSONObject(0) ?: return null
        val home = moneyLine(od.optJSONObject("homeTeamOdds"))
        val away = moneyLine(od.optJSONObject("awayTeamOdds"))
        val draw = moneyLine(od.optJSONObject("drawOdds"))
        val ou = od.optDouble("overUnder").takeIf { !it.isNaN() }
        val line = od.optString("details").ifBlank { null }
        if (home == null && away == null && draw == null && ou == null && line == null) return null
        return Odds(od.optJSONObject("provider")?.optString("name").orEmpty().ifBlank { "Bookmaker" }, home, draw, away, line, ou)
    }

    private suspend fun fetch(f: Feed, date: LocalDate): List<Match> {
        val day = date.format(DateTimeFormatter.BASIC_ISO_DATE)
        val root = getJson("https://site.api.espn.com/apis/site/v2/sports/${f.path}/scoreboard?dates=$day")
        val logo = root.optJSONArray("leagues")?.optJSONObject(0)
            ?.optJSONArray("logos")?.optJSONObject(0)?.optString("href")?.ifBlank { null }
        val events = root.optJSONArray("events") ?: return emptyList()
        return (0 until events.length()).mapNotNull { i ->
            runCatching { parse(f, events.getJSONObject(i), logo, date) }.getOrNull()
        }
    }

    private fun parse(f: Feed, ev: JSONObject, leagueLogo: String?, date: LocalDate): Match {
        val comp = ev.getJSONArray("competitions").getJSONObject(0)
        val cs = comp.getJSONArray("competitors")
        var home: JSONObject? = null
        var away: JSONObject? = null
        for (i in 0 until cs.length()) {
            val c = cs.getJSONObject(i)
            if (c.optString("homeAway") == "home") home = c else away = c
        }
        val h = home ?: throw IllegalStateException("no home team")
        val a = away ?: throw IllegalStateException("no away team")

        val st = ev.getJSONObject("status")
        val type = st.getJSONObject("type")
        val state = type.optString("state")
        val statusName = type.optString("name")
        val status = when {
            state == "pre" -> MatchStatus.SCHEDULED
            state == "post" -> MatchStatus.FINISHED
            statusName.contains("HALF", ignoreCase = true) -> MatchStatus.HALFTIME
            else -> MatchStatus.LIVE
        }
        val basketball = f.sport == Sport.BASKETBALL

        fun team(c: JSONObject): Team {
            val t = c.getJSONObject("team")
            val tid = t.optString("id").toIntOrNull() ?: 0
            val name = t.optString("displayName").ifBlank { t.optString("name") }
            return Team(if (basketball) tid + 1_000_000 else tid, name, t.optString("logo").ifBlank { null })
        }

        fun score(c: JSONObject): Int? = if (status == MatchStatus.SCHEDULED) null else c.optString("score").toIntOrNull()

        val clock = st.optString("displayClock")
        val minute = when {
            basketball -> null
            status == MatchStatus.HALFTIME -> 45
            status == MatchStatus.LIVE -> Regex("\\d+").find(clock)?.value?.toIntOrNull()
            else -> null
        }
        val liveLabel = if (basketball && status == MatchStatus.LIVE) type.optString("shortDetail").ifBlank { null } else null

        val periods = if (basketball && status != MatchStatus.SCHEDULED) {
            val hl = h.optJSONArray("linescores")
            val al = a.optJSONArray("linescores")
            val n = minOf(hl?.length() ?: 0, al?.length() ?: 0)
            (0 until n).map { i ->
                PeriodScore(
                    if (i < 4) "Q${i + 1}" else "OT${i - 3}",
                    hl!!.getJSONObject(i).optDouble("value", 0.0).toInt(),
                    al!!.getJSONObject(i).optDouble("value", 0.0).toInt(),
                )
            }
        } else emptyList()

        val id = ev.getString("id").toLong().toInt()
        val ht = team(h)
        val match = Match(
            id = id,
            leagueId = f.leagueId,
            league = f.name,
            country = f.country,
            home = ht,
            away = team(a),
            homeScore = score(h),
            awayScore = score(a),
            status = status,
            minute = minute,
            kickoffMillis = OffsetDateTime.parse(ev.getString("date")).toInstant().toEpochMilli(),
            leagueLogo = leagueLogo,
            sport = f.sport,
            periods = periods,
            liveLabel = liveLabel,
            odds = parseOdds(comp),
        )
        matchCache[id] = match
        origin[id] = f to date
        if (!basketball) eventCache[id] = parseEvents(comp, h.getJSONObject("team").optString("id"))
        return match
    }

    private fun parseEvents(comp: JSONObject, homeTeamId: String): List<MatchEvent> {
        val details = comp.optJSONArray("details") ?: return emptyList()
        return (0 until details.length()).mapNotNull { i ->
            val d = details.optJSONObject(i) ?: return@mapNotNull null
            val text = d.optJSONObject("type")?.optString("text").orEmpty()
            val scoring = d.optBoolean("scoringPlay")
            val type = when {
                text.contains("Own", true) -> EventType.OWN_GOAL
                scoring && text.contains("Penalty", true) -> EventType.PENALTY_GOAL
                scoring || text.contains("Goal", true) -> EventType.GOAL
                text.contains("Yellow", true) -> EventType.YELLOW
                text.contains("Red", true) -> EventType.RED
                else -> return@mapNotNull null
            }
            val minute = Regex("\\d+").find(d.optJSONObject("clock")?.optString("displayValue").orEmpty())
                ?.value?.toIntOrNull() ?: 0
            val side = if (d.optJSONObject("team")?.optString("id") == homeTeamId) Side.HOME else Side.AWAY
            val player = d.optJSONArray("athletesInvolved")?.optJSONObject(0)?.optString("displayName").orEmpty()
            MatchEvent(minute, type, side, player, text)
        }.sortedBy { it.minute }
    }
}
