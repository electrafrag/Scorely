package com.scorely.app.data

import java.time.LocalDate
import java.time.ZoneId
import kotlin.random.Random

/** Simulated basketball and volleyball games. Live games progress in real time from app start. */
object DemoOther {
    private class L(val id: Int, val name: String, val country: String, val teams: List<String>)

    private val basketball = listOf(
        L(1001, "NBA", "USA", listOf("Lakers", "Celtics", "Warriors", "Bucks", "Nuggets", "Suns", "Heat", "Knicks")),
        L(1002, "EuroLeague", "Europe", listOf("Olympiacos", "Panathinaikos", "Real Madrid", "Barcelona", "Fenerbahce", "Partizan", "Maccabi", "Monaco")),
        L(1003, "Greek Basket League", "Greece", listOf("AEK", "PAOK", "Aris", "Peristeri", "Promitheas", "Lavrio", "Kolossos", "Ionikos")),
    )
    private val volleyball = listOf(
        L(2001, "Nations League", "World", listOf("Poland", "Italy", "Brazil", "USA", "France", "Japan", "Slovenia", "Serbia")),
        L(2002, "SuperLega", "Italy", listOf("Trento", "Perugia", "Civitanova", "Modena", "Piacenza", "Verona", "Milano", "Monza")),
        L(2003, "Greek Volley League", "Greece", listOf("Olympiacos", "Panathinaikos", "Foinikas", "PAOK", "Iraklis", "AEK", "Kifisia", "Orestiada")),
    )

    private val anchor = System.currentTimeMillis()
    private val zone: ZoneId = ZoneId.systemDefault()

    private fun all(sport: Sport) = if (sport == Sport.BASKETBALL) basketball else volleyball
    private fun sportOf(leagueId: Int) = if (leagueId < 2000) Sport.BASKETBALL else Sport.VOLLEYBALL
    private fun periodLen(s: Sport) = if (s == Sport.BASKETBALL) 25 else 20

    fun leaguesOf(sport: Sport): List<LeagueInfo> = all(sport).map { LeagueInfo(it.id, it.name) }
    fun isDemoId(id: Int) = id / 1_000_000 in (basketball + volleyball).map { it.id }

    private fun kickoff(day: Long, pair: Int, leagueId: Int): Long {
        val today = LocalDate.now(zone).toEpochDay()
        return if (day == today) {
            val offsetMin: Long = when (pair) {
                0 -> -(30L + leagueId % 7)
                1 -> -(65L + leagueId % 9)
                2 -> -300L
                else -> 90L + leagueId % 40
            }
            anchor + offsetMin * 60_000
        } else {
            LocalDate.ofEpochDay(day).atTime(17 + pair, 30).atZone(zone).toInstant().toEpochMilli()
        }
    }

    private fun simulate(sport: Sport, id: Int): List<Pair<Int, Int>> {
        val r = Random(id)
        if (sport == Sport.BASKETBALL) return List(4) { Pair(r.nextInt(20, 34), r.nextInt(20, 34)) }
        val sets = mutableListOf<Pair<Int, Int>>()
        var h = 0
        var a = 0
        while (h < 3 && a < 3) {
            val homeWins = r.nextInt(100) < 52
            val loser = r.nextInt(14, 24)
            sets += if (homeWins) Pair(25, loser) else Pair(loser, 25)
            if (homeWins) h++ else a++
        }
        return sets
    }

    private class Built(val match: Match, val progress: Float)

    private fun build(leagueId: Int, day: Long, pair: Int): Built {
        val sport = sportOf(leagueId)
        val l = all(sport).first { it.id == leagueId }
        val rot = (day % 2).toInt()
        val hi = 2 * pair + rot
        val ai = 2 * pair + 1 - rot
        val id = leagueId * 1_000_000 + (day % 100_000).toInt() * 10 + pair
        val full = simulate(sport, id)
        val kick = kickoff(day, pair, leagueId)
        val elapsed = (System.currentTimeMillis() - kick) / 60_000.0
        val len = periodLen(sport)
        val total = full.size * len
        val labels = if (sport == Sport.BASKETBALL) listOf("Q1", "Q2", "Q3", "Q4") else listOf("S1", "S2", "S3", "S4", "S5")

        var status = MatchStatus.SCHEDULED
        var periods = emptyList<PeriodScore>()
        var live: String? = null
        when {
            elapsed < 0 -> Unit
            elapsed >= total -> {
                status = MatchStatus.FINISHED
                periods = full.mapIndexed { i, p -> PeriodScore(labels[i], p.first, p.second) }
            }
            else -> {
                status = MatchStatus.LIVE
                val idx = (elapsed / len).toInt()
                val frac = ((elapsed % len) / len).toFloat()
                val done = full.take(idx).mapIndexed { i, p -> PeriodScore(labels[i], p.first, p.second) }
                val cur = full[idx]
                val ph = (cur.first * frac).toInt()
                val pa = (cur.second * frac).toInt()
                periods = done + PeriodScore(labels[idx], ph, pa)
                live = if (sport == Sport.BASKETBALL) {
                    val secs = ((1 - frac) * 720).toInt()
                    "Q${idx + 1} %d:%02d".format(secs / 60, secs % 60)
                } else {
                    "Set ${idx + 1} · $ph-$pa"
                }
            }
        }

        val hs: Int?
        val asc: Int?
        if (status == MatchStatus.SCHEDULED) {
            hs = null
            asc = null
        } else if (sport == Sport.BASKETBALL) {
            hs = periods.sumOf { it.home }
            asc = periods.sumOf { it.away }
        } else {
            val completed = if (status == MatchStatus.FINISHED) periods else periods.dropLast(1)
            hs = completed.count { it.home > it.away }
            asc = completed.count { it.away > it.home }
        }

        val match = Match(
            id = id,
            leagueId = leagueId,
            league = l.name,
            country = l.country,
            home = Team(leagueId * 100 + hi, l.teams[hi]),
            away = Team(leagueId * 100 + ai, l.teams[ai]),
            homeScore = hs,
            awayScore = asc,
            status = status,
            minute = null,
            kickoffMillis = kick,
            sport = sport,
            periods = periods,
            liveLabel = live,
        )
        val progress = if (status == MatchStatus.SCHEDULED) 0f else minOf(1f, (elapsed / total).toFloat())
        return Built(match, progress)
    }

    suspend fun matches(sport: Sport, date: LocalDate): List<Match> {
        val day = date.toEpochDay()
        return all(sport).flatMap { l -> (0..3).map { p -> build(l.id, day, p).match } }
    }

    suspend fun detail(id: Int): MatchDetail {
        val leagueId = id / 1_000_000
        val rem = id % 1_000_000
        val b = build(leagueId, (rem / 10).toLong(), rem % 10)
        val m = b.match
        val r = Random(id + 99)
        fun line(label: String, lo: Int, hi: Int, suffix: String = ""): StatLine {
            val h = (r.nextInt(lo, hi + 1) * b.progress).toInt()
            val a = (r.nextInt(lo, hi + 1) * b.progress).toInt()
            return StatLine(label, "$h$suffix", "$a$suffix", if (h + a == 0) 0.5f else h.toFloat() / (h + a))
        }
        val stats = if (m.status == MatchStatus.SCHEDULED) emptyList() else if (m.sport == Sport.BASKETBALL) listOf(
            line("3-pointers made", 6, 16),
            line("Rebounds", 32, 50),
            line("Assists", 14, 30),
            line("Steals", 4, 11),
            line("Turnovers", 6, 16),
        ) else listOf(
            line("Aces", 2, 9),
            line("Blocks", 5, 14),
            line("Attack points", 35, 60),
            line("Serve errors", 6, 15),
        )
        return MatchDetail(m, emptyList(), stats, null, null, emptyList(), null, false)
    }

    suspend fun standings(leagueId: Int, season: Int): List<StandingRow> {
        val sport = sportOf(leagueId)
        val l = all(sport).first { it.id == leagueId }
        val r = Random(leagueId * 31 + season)
        val rows = l.teams.mapIndexed { i, name ->
            val played = 20
            val won = r.nextInt(4, 17)
            val gd = if (sport == Sport.BASKETBALL) r.nextInt(-150, 300) else r.nextInt(-12, 30)
            StandingRow(0, Team(leagueId * 100 + i, name), played, won, 0, played - won, gd, if (sport == Sport.BASKETBALL) won else won * 3)
        }
        return rows.sortedWith(compareByDescending<StandingRow> { it.points }.thenByDescending { it.gd })
            .mapIndexed { i, row -> row.copy(rank = i + 1) }
    }
}
