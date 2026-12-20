package com.scorely.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.time.LocalDate
import java.time.ZoneId

// ---------------------------------------------------------------- models (real API data only)

class PlanException(val maxSeason: Int?, msg: String) : IOException(msg)
class NoKeyException : IOException("Add your API-Sports key in Settings to load this page.")

/** [at] is when the data was fetched from the API; [stale] means an expired cache entry was served because a refresh failed. */
data class Fetched<T>(val data: T, val at: Long, val stale: Boolean = false, val season: Int? = null)

data class TableRow(
    val rank: Int, val team: Team, val played: Int, val won: Int, val drawn: Int, val lost: Int,
    val gf: Int, val ga: Int, val points: Int, val form: String, val description: String,
    val group: String? = null,
)
data class TableGroup(val name: String, val rows: List<TableRow>)

data class PlayerStat(
    val id: Int, val name: String, val photo: String?, val team: Team,
    val value: Int, val appearances: Int?,
)

data class LeagueDetail(
    val id: Int, val name: String, val logo: String?, val country: String, val flag: String?,
    val type: String, val seasons: List<Int>, val currentSeason: Int?,
)

data class VenueInfo(val name: String?, val city: String?, val capacity: Int?, val image: String?)
data class TeamInfo(
    val team: Team, val code: String?, val country: String?, val founded: Int?, val national: Boolean,
    val venue: VenueInfo,
)
data class CoachInfo(val name: String, val photo: String?, val nationality: String?, val age: Int?)
data class SquadPlayer(val id: Int, val name: String, val age: Int?, val number: Int?, val position: String, val photo: String?)

data class PlayerSeasonStat(
    val team: Team, val league: String, val leagueLogo: String?,
    val appearances: Int?, val minutes: Int?, val rating: Double?, val position: String?,
    val goals: Int?, val assists: Int?, val shots: Int?, val passes: Int?, val yellow: Int?, val red: Int?,
)
data class PlayerProfile(
    val id: Int, val name: String, val firstName: String?, val lastName: String?, val age: Int?,
    val birthDate: String?, val birthPlace: String?, val birthCountry: String?, val nationality: String?,
    val height: String?, val injured: Boolean, val photo: String?,
    val stats: List<PlayerSeasonStat>,
)
data class TransferRow(val date: String, val type: String?, val from: Team?, val to: Team?)
data class InjuryRow(val type: String, val reason: String, val date: String, val team: String)

data class TeamHit(val team: Team, val country: String?)
data class PlayerHit(val id: Int, val name: String, val age: Int?, val nationality: String?, val photo: String?)
data class LeagueHit(val id: Int, val name: String, val logo: String?, val country: String?)
data class Popular(val teams: List<Team>, val players: List<PlayerStat>)
data class SearchResults(val teams: List<TeamHit>, val players: List<PlayerHit>, val leagues: List<LeagueHit>)

// ---------------------------------------------------------------- client

private fun JSONObject.s(k: String): String? = if (isNull(k)) null else optString(k).ifBlank { null }
private fun JSONObject.i(k: String): Int? = if (isNull(k)) null else optString(k).toDoubleOrNull()?.toInt()
private fun JSONObject.d(k: String): Double? = if (isNull(k)) null else optString(k).toDoubleOrNull()
private fun JSONObject.o(k: String): JSONObject = optJSONObject(k) ?: JSONObject()
private fun JSONArray?.list(): List<JSONObject> = if (this == null) emptyList() else (0 until length()).mapNotNull { optJSONObject(it) }

/**
 * API-Sports (API-Football v3) client for the league / team / player / search pages.
 * Built for the free plan: every response is cached on disk with a TTL, expired entries are reused
 * when a refresh fails, a local daily budget stops us burning the 100 requests/day, and plan
 * restrictions (e.g. "free plans only get seasons 2021-2023") surface as a readable message.
 */
class ApiSports(context: Context, private val key: String) {
    private val dir = File(context.applicationContext.cacheDir, "apisports").apply { mkdirs() }
    private val sp = context.applicationContext.getSharedPreferences("apisports_quota", Context.MODE_PRIVATE)
    private val matchParser = ApiFootballProvider(key)

    val hasKey get() = key.isNotBlank()

    /** Requests the API told us are left today (from its response headers), or null if unknown. */
    val remaining: Int? get() = if (sp.getString("day", "") == LocalDate.now().toString() && sp.contains("remaining")) sp.getInt("remaining", 0) else null

    /** Newest season the plan allows, learned from plan errors. */
    private var maxSeason: Int?
        get() = sp.getInt("max_season", 0).takeIf { it > 0 }
        set(v) { if (v != null) sp.edit().putInt("max_season", v).apply() }

    fun defaultSeason(): Int {
        val n = LocalDate.now()
        val calendar = if (n.monthValue >= 7) n.year else n.year - 1
        return maxSeason?.let { minOf(it, calendar) } ?: calendar
    }

    private fun budgetLeft(): Boolean {
        val today = LocalDate.now().toString()
        if (sp.getString("day", "") != today) sp.edit().putString("day", today).putInt("used", 0).remove("remaining").apply()
        val remainingHdr = if (sp.contains("remaining")) sp.getInt("remaining", 100) else null
        return sp.getInt("used", 0) < 95 && (remainingHdr == null || remainingHdr > 2)
    }

    private fun file(path: String) = File(dir, MessageDigest.getInstance("MD5").digest(path.toByteArray()).joinToString("") { "%02x".format(it) })

    private suspend fun call(path: String): JSONObject = withContext(Dispatchers.IO) {
        val c = URL("https://v3.football.api-sports.io/$path").openConnection() as HttpURLConnection
        c.setRequestProperty("x-apisports-key", key)
        c.connectTimeout = 10_000
        c.readTimeout = 20_000
        try {
            val used = sp.getInt("used", 0) + 1
            val e = sp.edit().putInt("used", used)
            c.getHeaderField("x-ratelimit-requests-remaining")?.toIntOrNull()?.let { e.putInt("remaining", it) }
            e.apply()
            if (c.responseCode !in 200..299) throw IOException("API error ${c.responseCode}")
            val obj = JSONObject(c.inputStream.bufferedReader().readText())
            c.getHeaderField("x-ratelimit-requests-remaining")?.toIntOrNull()?.let { sp.edit().putInt("remaining", it).apply() }
            val errors = obj.opt("errors")
            if (errors is JSONObject && errors.length() > 0) {
                val msg = errors.keys().asSequence().joinToString(" ") { errors.optString(it) }
                if (errors.has("plan")) {
                    val years = Regex("(\\d{4})").findAll(msg).map { it.value.toInt() }.toList()
                    throw PlanException(years.maxOrNull(), msg)
                }
                throw IOException(msg)
            }
            obj
        } finally {
            c.disconnect()
        }
    }

    /** Cached GET. Returns the body, when it was fetched and whether it is stale. */
    private suspend fun raw(path: String, ttlMs: Long): Triple<JSONObject, Long, Boolean> {
        val f = file(path)
        var cached: Pair<JSONObject, Long>? = null
        if (f.exists()) {
            runCatching {
                val j = JSONObject(f.readText())
                cached = j.getJSONObject("body") to j.getLong("t")
            }
        }
        val c = cached
        if (c != null && System.currentTimeMillis() - c.second < ttlMs) return Triple(c.first, c.second, false)
        if (!hasKey) {
            if (c != null) return Triple(c.first, c.second, true)
            throw NoKeyException()
        }
        if (!budgetLeft()) {
            if (c != null) return Triple(c.first, c.second, true)
            throw IOException("Daily free-plan request limit reached. Cached pages still work; try again tomorrow.")
        }
        return try {
            val body = call(path)
            val now = System.currentTimeMillis()
            runCatching { f.writeText(JSONObject().put("t", now).put("body", body).toString()) }
            Triple(body, now, false)
        } catch (p: PlanException) {
            p.maxSeason?.let { maxSeason = it }
            throw p
        } catch (e: IOException) {
            if (c != null) Triple(c.first, c.second, true) else throw e
        } catch (e: Exception) {
            if (c != null) Triple(c.first, c.second, true) else throw IOException(e.message ?: "Could not parse response")
        }
    }

    /** Runs [block] for [season]; if the plan rejects that season, retries once with the newest allowed one. */
    private suspend fun <T> seasoned(season: Int?, block: suspend (Int) -> Fetched<T>): Fetched<T> {
        val s = season ?: defaultSeason()
        return try {
            block(s).copy(season = s)
        } catch (p: PlanException) {
            val m = p.maxSeason
            if (season == null && m != null && m != s) block(m).copy(season = m) else throw p
        }
    }

    private companion object {
        const val H = 3_600_000L
        const val DAY = 24 * H
    }

    private suspend fun <T> get(path: String, ttl: Long, parse: (JSONArray) -> T): Fetched<T> {
        val (body, at, stale) = raw(path, ttl)
        return Fetched(parse(body.optJSONArray("response") ?: JSONArray()), at, stale)
    }

    private fun q(s: String) = URLEncoder.encode(s.trim(), "UTF-8")

    // ------------------------------------------------------------ league

    suspend fun league(id: Int): Fetched<LeagueDetail?> = get("leagues?id=$id", 7 * DAY) { r ->
        r.list().firstOrNull()?.let { o ->
            val lg = o.o("league")
            val country = o.o("country")
            val seasons = o.optJSONArray("seasons").list()
            LeagueDetail(
                id, lg.s("name") ?: "League", lg.s("logo"), country.s("name") ?: "", country.s("flag"), lg.s("type") ?: "",
                seasons.mapNotNull { it.i("year") }.sortedDescending(),
                seasons.firstOrNull { it.optBoolean("current") }?.i("year"),
            )
        }
    }

    suspend fun standings(league: Int, season: Int?): Fetched<List<TableGroup>> = seasoned(season) { s ->
        get("standings?league=$league&season=$s", 3 * H) { r ->
            val groups = r.list().firstOrNull()?.o("league")?.optJSONArray("standings")
            (0 until (groups?.length() ?: 0)).mapNotNull { gi ->
                val rows = groups!!.optJSONArray(gi).list().map { row ->
                    val t = row.o("team")
                    val all = row.o("all")
                    val goals = all.o("goals")
                    TableRow(
                        row.i("rank") ?: 0, Team(t.optInt("id"), t.optString("name"), t.s("logo")),
                        all.i("played") ?: 0, all.i("win") ?: 0, all.i("draw") ?: 0, all.i("lose") ?: 0,
                        goals.i("for") ?: 0, goals.i("against") ?: 0, row.i("points") ?: 0,
                        row.s("form") ?: "", row.s("description") ?: "", row.s("group"),
                    )
                }
                if (rows.isEmpty()) null else TableGroup(rows.first().group ?: "", rows)
            }
        }
    }

    /** All fixtures of a league season (one request). */
    suspend fun leagueFixtures(league: Int, season: Int?): Fetched<List<Match>> = seasoned(season) { s ->
        get("fixtures?league=$league&season=$s&timezone=${ZoneId.systemDefault().id}", H) { r ->
            r.list().map { matchParser.parseMatch(it) }.sortedBy { it.kickoffMillis }
        }
    }

    suspend fun topScorers(league: Int, season: Int?) = playerRanking("players/topscorers", league, season) { it.i("total") }
    suspend fun topAssists(league: Int, season: Int?) = playerRanking("players/topassists", league, season) { it.i("assists") }

    private suspend fun playerRanking(ep: String, league: Int, season: Int?, value: (JSONObject) -> Int?): Fetched<List<PlayerStat>> =
        seasoned(season) { s ->
            get("$ep?league=$league&season=$s", 6 * H) { r ->
                r.list().mapNotNull { o ->
                    val p = o.o("player")
                    val st = o.optJSONArray("statistics").list().firstOrNull() ?: return@mapNotNull null
                    val t = st.o("team")
                    PlayerStat(
                        p.optInt("id"), p.optString("name"), p.s("photo"),
                        Team(t.optInt("id"), t.optString("name"), t.s("logo")),
                        value(st.o("goals")) ?: 0, st.o("games").i("appearences"),
                    )
                }
            }
        }

    // ------------------------------------------------------------ team

    suspend fun team(id: Int): Fetched<TeamInfo?> = get("teams?id=$id", 7 * DAY) { r ->
        r.list().firstOrNull()?.let { o ->
            val t = o.o("team")
            val v = o.o("venue")
            TeamInfo(
                Team(id, t.optString("name"), t.s("logo")), t.s("code"), t.s("country"), t.i("founded"), t.optBoolean("national"),
                VenueInfo(v.s("name"), v.s("city"), v.i("capacity"), v.s("image")),
            )
        }
    }

    suspend fun coach(teamId: Int): Fetched<CoachInfo?> = get("coachs?team=$teamId", 3 * DAY) { r ->
        val list = r.list()
        val current = list.firstOrNull { c ->
            c.optJSONArray("career").list().any { it.o("team").optInt("id") == teamId && it.isNull("end") }
        }
        current?.let { c -> CoachInfo(c.optString("name"), c.s("photo"), c.s("nationality"), c.i("age")) }
    }

    suspend fun squad(teamId: Int): Fetched<List<SquadPlayer>> = get("players/squads?team=$teamId", DAY) { r ->
        r.list().firstOrNull()?.optJSONArray("players").list().map { p ->
            SquadPlayer(p.optInt("id"), p.optString("name"), p.i("age"), p.i("number"), p.s("position") ?: "", p.s("photo"))
        }
    }

    suspend fun teamFixtures(teamId: Int, season: Int?): Fetched<List<Match>> = seasoned(season) { s ->
        get("fixtures?team=$teamId&season=$s&timezone=${ZoneId.systemDefault().id}", H) { r ->
            r.list().map { matchParser.parseMatch(it) }.sortedBy { it.kickoffMillis }
        }
    }

    // ------------------------------------------------------------ player

    suspend fun player(id: Int, season: Int?): Fetched<PlayerProfile?> = seasoned(season) { s ->
        get("players?id=$id&season=$s", DAY) { r ->
            r.list().firstOrNull()?.let { o ->
                val p = o.o("player")
                val b = p.o("birth")
                PlayerProfile(
                    id, p.optString("name"), p.s("firstname"), p.s("lastname"), p.i("age"),
                    b.s("date"), b.s("place"), b.s("country"), p.s("nationality"),
                    p.s("height"), p.optBoolean("injured"), p.s("photo"),
                    o.optJSONArray("statistics").list().map { st ->
                        val t = st.o("team"); val l = st.o("league"); val g = st.o("games")
                        PlayerSeasonStat(
                            Team(t.optInt("id"), t.optString("name"), t.s("logo")), l.s("name") ?: "", l.s("logo"),
                            g.i("appearences"), g.i("minutes"), g.d("rating"), g.s("position"),
                            st.o("goals").i("total"), st.o("goals").i("assists"), st.o("shots").i("total"),
                            st.o("passes").i("total"), st.o("cards").i("yellow"), st.o("cards").i("red"),
                        )
                    },
                )
            }
        }
    }

    suspend fun transfers(playerId: Int): Fetched<List<TransferRow>> = get("transfers?player=$playerId", 3 * DAY) { r ->
        r.list().firstOrNull()?.optJSONArray("transfers").list().map { t ->
            val teams = t.o("teams")
            fun tm(k: String) = teams.o(k).takeIf { it.has("id") }?.let { Team(it.optInt("id"), it.optString("name"), it.s("logo")) }
            TransferRow(t.optString("date"), t.s("type"), tm("out"), tm("in"))
        }.sortedByDescending { it.date }
    }

    suspend fun injuries(playerId: Int, season: Int?): Fetched<List<InjuryRow>> = seasoned(season) { s ->
        get("injuries?player=$playerId&season=$s", 12 * H) { r ->
            r.list().map { i ->
                val p = i.o("player")
                InjuryRow(p.s("type") ?: "", p.s("reason") ?: "", i.o("fixture").s("date")?.take(10) ?: "", i.o("team").optString("name"))
            }.distinctBy { it.date + it.reason }
        }
    }

    // ------------------------------------------------------------ search

    /** Teams, players and leagues in parallel; a part that fails is left empty unless all three fail. */
    suspend fun search(query: String): Fetched<SearchResults> = coroutineScope {
        val term = q(query)
        val teams = async { runCatching { get("teams?search=$term", DAY) { r -> r.list().map { o ->
            val t = o.o("team"); TeamHit(Team(t.optInt("id"), t.optString("name"), t.s("logo")), t.s("country"))
        } } } }
        val players = async { runCatching { get("players/profiles?search=$term", DAY) { r -> r.list().mapNotNull { o ->
            val p = o.o("player"); if (!p.has("id")) null else PlayerHit(p.optInt("id"), p.optString("name"), p.i("age"), p.s("nationality"), p.s("photo"))
        } } } }
        val leagues = async { runCatching { get("leagues?search=$term", DAY) { r -> r.list().map { o ->
            val l = o.o("league"); LeagueHit(l.optInt("id"), l.optString("name"), l.s("logo"), o.o("country").s("name"))
        } } } }
        val t = teams.await(); val p = players.await(); val l = leagues.await()
        if (t.isFailure && p.isFailure && l.isFailure) throw (t.exceptionOrNull() ?: IOException("Search failed"))
        val at = listOfNotNull(t.getOrNull()?.at, p.getOrNull()?.at, l.getOrNull()?.at).min()
        Fetched(
            SearchResults(t.getOrNull()?.data.orEmpty(), p.getOrNull()?.data.orEmpty(), l.getOrNull()?.data.orEmpty()),
            at, listOfNotNull(t.getOrNull(), p.getOrNull(), l.getOrNull()).any { it.stale },
        )
    }

    /** Top clubs and top scorers of the big leagues, built from cached standings and scorer lists. */
    suspend fun popular(): Fetched<Popular> = coroutineScope {
        val tables = listOf(39, 140, 135, 78, 61).map { id -> async { runCatching { standings(id, null) } } }
        val scorers = listOf(39, 140, 135).map { id -> async { runCatching { topScorers(id, null) } } }
        val t = tables.map { it.await() }
        val p = scorers.map { it.await() }
        val ok = t.mapNotNull { it.getOrNull() } + emptyList()
        val okP = p.mapNotNull { it.getOrNull() }
        if (ok.isEmpty() && okP.isEmpty()) throw (t.firstOrNull()?.exceptionOrNull() ?: IOException("Nothing to show"))
        val teams = ok.flatMap { f -> f.data.firstOrNull()?.rows?.take(4)?.map { it.team }.orEmpty() }
        val players = okP.flatMap { it.data.take(5) }
        val at = (ok.map { it.at } + okP.map { it.at }).min()
        Fetched(Popular(teams, players), at, (ok.map { it.stale } + okP.map { it.stale }).any { it })
    }
}
