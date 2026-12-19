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
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Real data from API-Football (https://www.api-football.com / api-sports.io).
 *
 * Note: the API provides scores, events, stats, lineups and standings. It does NOT provide
 * shot coordinates or a live "ball position / who is attacking" feed, so [MatchDetail.shots] is
 * empty and [MatchDetail.pitch] is only derived from recent events. To get the full shot map with
 * real data, plug a shot-tracking provider in here (see README).
 */
class ApiFootballProvider(private val key: String) : SportsProvider {

    companion object {
        /** Short-lived response cache shared by all instances; protects the free plan's daily quota. */
        private val memo = java.util.concurrent.ConcurrentHashMap<String, Pair<Long, JSONObject>>()

        /** Most-watched competitions first (API-Football league ids). */
        private val FAMOUS = listOf(2, 3, 848, 39, 140, 135, 78, 61, 1, 4, 5, 9, 45, 48, 143, 137, 81, 66, 94, 88, 203, 197, 253, 71, 128, 13, 11)
        fun famousRank(id: Int): Int = FAMOUS.indexOf(id).let { if (it < 0) 1000 else it }

        val LEAGUES = listOf(
            LeagueInfo(2, "Champions League"),
            LeagueInfo(3, "Europa League"),
            LeagueInfo(39, "Premier League"),
            LeagueInfo(140, "La Liga"),
            LeagueInfo(135, "Serie A"),
            LeagueInfo(78, "Bundesliga"),
            LeagueInfo(61, "Ligue 1"),
            LeagueInfo(94, "Primeira Liga"),
            LeagueInfo(88, "Eredivisie"),
            LeagueInfo(197, "Super League Greece"),
        )
    }

    private suspend fun get(path: String, ttlMs: Long = 0): JSONObject {
        if (ttlMs > 0) memo[path]?.let { if (System.currentTimeMillis() - it.first < ttlMs) return it.second }
        val r = fetch(path)
        if (ttlMs > 0) memo[path] = System.currentTimeMillis() to r
        return r
    }

    private suspend fun fetch(path: String): JSONObject = withContext(Dispatchers.IO) {
        val c = URL("https://v3.football.api-sports.io/$path").openConnection() as HttpURLConnection
        c.setRequestProperty("x-apisports-key", key)
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        try {
            if (c.responseCode !in 200..299) throw IOException("API error ${c.responseCode}")
            val obj = JSONObject(c.inputStream.bufferedReader().readText())
            val errors = obj.opt("errors")
            if (errors is JSONObject && errors.length() > 0) {
                throw IOException(errors.keys().asSequence().map { errors.optString(it) }.first())
            }
            obj
        } finally {
            c.disconnect()
        }
    }

    private fun JSONArray?.objects(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

    internal fun status(short: String) = when (short) {
        "1H", "2H", "ET", "P", "LIVE", "INT" -> MatchStatus.LIVE
        "HT", "BT" -> MatchStatus.HALFTIME
        "FT", "AET", "PEN" -> MatchStatus.FINISHED
        else -> MatchStatus.SCHEDULED
    }

    internal fun parseMatch(o: JSONObject): Match {
        val fx = o.getJSONObject("fixture")
        val lg = o.getJSONObject("league")
        val teams = o.getJSONObject("teams")
        val goals = o.getJSONObject("goals")
        val st = fx.getJSONObject("status")
        val home = teams.getJSONObject("home")
        val away = teams.getJSONObject("away")
        return Match(
            id = fx.getInt("id"),
            leagueId = lg.getInt("id"),
            league = lg.getString("name"),
            country = lg.optString("country", ""),
            home = Team(home.getInt("id"), home.getString("name"), home.optString("logo").ifBlank { null }),
            away = Team(away.getInt("id"), away.getString("name"), away.optString("logo").ifBlank { null }),
            homeScore = if (goals.isNull("home")) null else goals.getInt("home"),
            awayScore = if (goals.isNull("away")) null else goals.getInt("away"),
            status = status(st.optString("short")),
            minute = if (st.isNull("elapsed")) null else st.getInt("elapsed"),
            kickoffMillis = fx.getLong("timestamp") * 1000,
            leagueLogo = lg.optString("logo").ifBlank { null },
        )
    }

    override suspend fun matches(date: LocalDate): List<Match> {
        val tz = ZoneId.systemDefault().id
        return get("fixtures?date=$date&timezone=$tz", 60_000).getJSONArray("response").objects()
            .map { parseMatch(it) }
            .sortedWith(compareBy({ famousRank(it.leagueId) }, { it.country }, { it.league }, { it.kickoffMillis }))
    }

    override suspend fun detail(matchId: Int): MatchDetail = coroutineScope {
        val first = get("fixtures?id=$matchId", 20_000)
        val match0 = parseMatch(first.getJSONArray("response").getJSONObject(0))
        val live = match0.status == MatchStatus.LIVE || match0.status == MatchStatus.HALFTIME
        val done = match0.status == MatchStatus.FINISHED
        val ttl = if (live) 25_000L else if (done) 24 * 3_600_000L else 30 * 60_000L
        val started = live || done

        val events = async { get("fixtures/events?fixture=$matchId", ttl) }
        val stats = async { runCatching { get("fixtures/statistics?fixture=$matchId", ttl) }.getOrNull() }
        val lineups = async { runCatching { get("fixtures/lineups?fixture=$matchId", if (live) 60_000 else ttl) }.getOrNull() }
        val oddsCall = async { runCatching { get("odds?fixture=$matchId", 30 * 60_000) }.getOrNull() }
        val ratingsCall = async { if (started) runCatching { get("fixtures/players?fixture=$matchId", if (live) 60_000 else ttl) }.getOrNull() else null }
        val h2hCall = async { runCatching { get("fixtures/headtohead?h2h=${match0.home.id}-${match0.away.id}&last=6", 24 * 3_600_000L) }.getOrNull() }

        val match = match0
        val evList = events.await().getJSONArray("response").objects().mapNotNull { parseEvent(it, match) }
        var lines = lineups.await()?.getJSONArray("response")?.objects().orEmpty()
        var note: String? = null
        var expected = false
        if (lines.isEmpty() && match.status == MatchStatus.SCHEDULED) {
            // No official lineup yet: use each team's most recent starting XI as a "likely" lineup.
            val likely = listOf(match.home, match.away).map { t ->
                async {
                    runCatching {
                        val last = get("fixtures?team=${t.id}&last=1", 6 * 3_600_000L).getJSONArray("response").objects().firstOrNull()
                        val fid = last?.getJSONObject("fixture")?.getInt("id") ?: return@runCatching null
                        get("fixtures/lineups?fixture=$fid", 24 * 3_600_000L).getJSONArray("response").objects()
                            .firstOrNull { it.getJSONObject("team").getInt("id") == t.id }
                    }.getOrNull()
                }
            }.mapNotNull { it.await() }
            if (likely.isNotEmpty()) {
                lines = likely
                expected = true
                note = "Likely XI: each team's starting lineup from its previous match. Not official; the real lineup appears about an hour before kick-off."
            }
        }
        fun lineupFor(teamId: Int): Lineup? = lines.firstOrNull { it.getJSONObject("team").getInt("id") == teamId }?.let {
            fun pl(arr: JSONArray?) = arr.objects().map { p ->
                val pl = p.getJSONObject("player")
                LineupPlayer(pl.optInt("number"), pl.optString("name"), pl.optString("pos"), pl.optInt("id"))
            }
            Lineup(
                it.optString("formation", ""),
                pl(it.optJSONArray("startXI")),
                pl(it.optJSONArray("substitutes")),
                it.optJSONObject("coach")?.optString("name")?.ifBlank { null },
            )
        }
        val ratings = HashMap<Int, Double>()
        ratingsCall.await()?.optJSONArray("response").objects().forEach { team ->
            team.optJSONArray("players").objects().forEach { p ->
                val id = p.getJSONObject("player").optInt("id")
                val r = p.optJSONArray("statistics")?.optJSONObject(0)?.optJSONObject("games")?.optString("rating")?.toDoubleOrNull()
                if (r != null) ratings[id] = r
            }
        }
        val h2h = h2hCall.await()?.optJSONArray("response").objects().mapNotNull { runCatching { parseMatch(it) }.getOrNull() }
            .filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.kickoffMillis }
        val oddsRoot = oddsCall.await()
        val books = parseBooks(oddsRoot)
        val shown = if (match.odds == null && books.isNotEmpty()) {
            match.copy(odds = Odds(books[0].name, books[0].home, books[0].draw, books[0].away))
        } else match
        MatchDetail(
            match = shown,
            events = evList,
            stats = parseStats(stats.await(), match),
            homeLineup = lineupFor(match.home.id),
            awayLineup = lineupFor(match.away.id),
            shots = emptyList(),
            pitch = pitchFromEvents(match, evList),
            hasShotData = false,
            lineupsExpected = expected,
            bookmakers = books,
            ratings = ratings,
            h2h = h2h,
            markets = parseMarkets(oddsRoot),
            lineupNote = note,
        )
    }

    /** Over/under 2.5, both teams to score and double chance: best price across bookmakers. */
    private fun parseMarkets(root: JSONObject?): List<OddsMarket> {
        val books = root?.optJSONArray("response")?.optJSONObject(0)?.optJSONArray("bookmakers") ?: return emptyList()
        val wanted = mapOf(5 to "Goals Over/Under 2.5", 8 to "Both teams to score", 12 to "Double chance")
        val best = LinkedHashMap<Int, LinkedHashMap<String, Double>>()
        books.objects().forEach { b ->
            b.optJSONArray("bets").objects().forEach { bet ->
                val id = bet.optInt("id")
                if (id !in wanted) return@forEach
                bet.optJSONArray("values").objects().forEach { v ->
                    val label = v.optString("value")
                    if (id == 5 && label != "Over 2.5" && label != "Under 2.5") return@forEach
                    val odd = v.optString("odd").toDoubleOrNull() ?: return@forEach
                    val m = best.getOrPut(id) { LinkedHashMap() }
                    if (odd > (m[label] ?: 0.0)) m[label] = odd
                }
            }
        }
        return wanted.mapNotNull { (id, name) -> best[id]?.takeIf { it.isNotEmpty() }?.let { OddsMarket(name, it.toList()) } }
    }

    private fun parseBooks(root: JSONObject?): List<BookOdds> {
        val list = root?.optJSONArray("response")?.optJSONObject(0)?.optJSONArray("bookmakers") ?: return emptyList()
        return (0 until list.length()).mapNotNull { i ->
            val b = list.getJSONObject(i)
            val bets = b.optJSONArray("bets") ?: return@mapNotNull null
            for (j in 0 until bets.length()) {
                val bet = bets.getJSONObject(j)
                if (bet.optInt("id") != 1) continue
                val vals = bet.optJSONArray("values") ?: continue
                fun odd(label: String): Double? {
                    for (k in 0 until vals.length()) {
                        val v = vals.getJSONObject(k)
                        if (v.optString("value") == label) return v.optString("odd").toDoubleOrNull()
                    }
                    return null
                }
                return@mapNotNull BookOdds(b.optString("name"), odd("Home"), odd("Draw"), odd("Away"))
            }
            null
        }
    }

    private fun parseEvent(o: JSONObject, m: Match): MatchEvent? {
        val minute = o.getJSONObject("time").optInt("elapsed")
        val side = if (o.getJSONObject("team").getInt("id") == m.home.id) Side.HOME else Side.AWAY
        val player = o.getJSONObject("player").optString("name", "")
        val detail = o.optString("detail", "")
        val type = when (o.optString("type")) {
            "Goal" -> when {
                detail.contains("Own", true) -> EventType.OWN_GOAL
                detail.contains("Missed", true) -> return null
                detail.contains("Penalty", true) -> EventType.PENALTY_GOAL
                else -> EventType.GOAL
            }
            "Card" -> if (detail.contains("Red", true)) EventType.RED else EventType.YELLOW
            "subst" -> EventType.SUB
            else -> return null
        }
        return MatchEvent(minute, type, side, player, detail)
    }

    private fun parseStats(root: JSONObject?, m: Match): List<StatLine> {
        val teams = root?.getJSONArray("response")?.objects().orEmpty()
        if (teams.size < 2) return emptyList()
        fun valuesFor(teamId: Int): Map<String, String> {
            val t = teams.firstOrNull { it.getJSONObject("team").getInt("id") == teamId } ?: return emptyMap()
            return t.getJSONArray("statistics").objects().associate {
                it.getString("type") to (if (it.isNull("value")) "0" else it.get("value").toString())
            }
        }
        fun num(s: String?) = s?.replace("%", "")?.toFloatOrNull() ?: 0f
        val h = valuesFor(m.home.id)
        val a = valuesFor(m.away.id)
        return listOf("Ball Possession", "Total Shots", "Shots on Goal", "Corner Kicks", "Fouls", "Yellow Cards")
            .filter { h.containsKey(it) || a.containsKey(it) }
            .map {
                val hv = num(h[it])
                val av = num(a[it])
                StatLine(it, h[it] ?: "0", a[it] ?: "0", if (hv + av == 0f) 0.5f else hv / (hv + av))
            }
    }

    /** The API has no ball-position feed; only show a pitch state right after a goal. */
    private fun pitchFromEvents(m: Match, events: List<MatchEvent>): PitchState? {
        if (m.status != MatchStatus.LIVE) return null
        val minute = m.minute ?: return null
        val goal = events.lastOrNull {
            (it.type == EventType.GOAL || it.type == EventType.PENALTY_GOAL) && minute - it.minute <= 1
        } ?: return null
        return PitchState(goal.side, PitchKind.GOAL, if (goal.side == Side.HOME) 0.985f else 0.015f, 0.5f)
    }

    override suspend fun standings(leagueId: Int, season: Int): List<StandingRow> {
        val resp = get("standings?league=$leagueId&season=$season").getJSONArray("response")
        if (resp.length() == 0) return emptyList()
        val table = resp.getJSONObject(0).getJSONObject("league").getJSONArray("standings").getJSONArray(0)
        return table.let { arr ->
            (0 until arr.length()).map { arr.getJSONObject(it) }.map {
                val all = it.getJSONObject("all")
                val t = it.getJSONObject("team")
                StandingRow(
                    it.getInt("rank"), Team(t.getInt("id"), t.getString("name"), t.optString("logo").ifBlank { null }),
                    all.getInt("played"), all.getInt("win"), all.getInt("draw"), all.getInt("lose"),
                    it.getInt("goalsDiff"), it.getInt("points"),
                )
            }
        }
    }
}
