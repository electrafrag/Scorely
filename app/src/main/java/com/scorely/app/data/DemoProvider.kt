package com.scorely.app.data

import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.exp
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Offline demo data so every screen (live pitch, shot map, goal placement) works without an API key.
 * Everything is deterministic per match id; live matches progress in real time from app start.
 */
object DemoProvider : SportsProvider {
    private val anchor = System.currentTimeMillis()
    private val zone: ZoneId = ZoneId.systemDefault()

    val leagues = listOf(
        LeagueInfo(39, "Premier League"),
        LeagueInfo(140, "La Liga"),
        LeagueInfo(135, "Serie A"),
        LeagueInfo(197, "Super League Greece"),
    )
    private val countries = mapOf(39 to "England", 140 to "Spain", 135 to "Italy", 197 to "Greece")
    private val teams = mapOf(
        39 to listOf("Arsenal", "Chelsea", "Liverpool", "Man City", "Tottenham", "Newcastle", "Aston Villa", "Brighton"),
        140 to listOf("Real Madrid", "Barcelona", "Atletico", "Sevilla", "Valencia", "Villarreal", "Betis", "Girona"),
        135 to listOf("Inter", "Milan", "Juventus", "Napoli", "Roma", "Lazio", "Atalanta", "Fiorentina"),
        197 to listOf("Olympiacos", "Panathinaikos", "AEK", "PAOK", "Aris", "OFI", "Volos", "Atromitos"),
    )
    private val surnames = listOf(
        "Silva", "Costa", "Martin", "Novak", "Rossi", "Keller", "Haddad", "Ivanov", "Okafor", "Mendes",
        "Larsen", "Duarte", "Moreau", "Petrov", "Alonso", "Bianchi", "Kovac", "Santos", "Nielsen", "Papas",
        "Yilmaz", "Romero", "Fischer", "Diallo", "Santoro", "Weber", "Ortiz", "Lindqvist", "Pereira", "Demir",
        "Vargas", "Jensen", "Marino", "Castro", "Horvat", "Stavros", "Moretti", "Becker", "Ramos", "Dimitriou",
    )
    private val numbers = listOf(1, 2, 4, 5, 3, 6, 8, 10, 7, 9, 11)
    private val positions = listOf("GK", "DF", "DF", "DF", "DF", "MF", "MF", "MF", "FW", "FW", "FW")

    private data class Goal(val minute: Int, val scorer: String, val penalty: Boolean)
    private class Sim(
        val homeGoals: List<Goal>,
        val awayGoals: List<Goal>,
        val shots: List<Shot>,
        val events: List<MatchEvent>,
        val homePossession: Int,
    )

    private class Built(val match: Match, val sim: Sim, val hi: Int, val ai: Int)

    fun isDemoId(id: Int) = id / 1_000_000 in setOf(39, 140, 135, 197)

    private fun teamId(league: Int, idx: Int) = league * 100 + idx
    private fun matchId(league: Int, day: Long, pair: Int) = league * 1_000_000 + (day % 100_000).toInt() * 10 + pair
    private fun squad(league: Int, idx: Int): List<String> = surnames.shuffled(Random(teamId(league, idx))).take(11)
    private fun pickScorer(names: List<String>, r: Random) =
        names[if (r.nextInt(10) < 7) r.nextInt(7, 11) else r.nextInt(1, 11)]

    private fun kickoff(league: Int, day: Long, pair: Int): Long {
        val today = LocalDate.now(zone).toEpochDay()
        return if (day == today) {
            val offsetMin: Long = when (pair) {
                0 -> -(20L + league % 15)
                1 -> -(62L + league % 10)
                2 -> -240L
                else -> 120L + league % 30
            }
            anchor + offsetMin * 60_000
        } else {
            LocalDate.ofEpochDay(day).atTime(13 + pair * 2, 0).atZone(zone).toInstant().toEpochMilli()
        }
    }

    private fun phase(kick: Long, now: Long): Pair<MatchStatus, Int?> {
        if (now < kick) return MatchStatus.SCHEDULED to null
        val m = ((now - kick) / 60_000).toInt()
        return when {
            m < 45 -> MatchStatus.LIVE to (m + 1)
            m < 60 -> MatchStatus.HALFTIME to 45
            m < 105 -> MatchStatus.LIVE to (m - 14)
            else -> MatchStatus.FINISHED to 90
        }
    }

    private fun makeShot(
        id: Int, side: Side, minute: Int, player: String, situation: String,
        outcome: ShotOutcome, penalty: Boolean, r: Random,
    ): Shot {
        val x = if (penalty) 0.895f else 0.76f + r.nextFloat() * 0.2f
        val y = if (penalty) 0.5f
        else (0.5f + (r.nextFloat() - 0.5f) * (0.35f + r.nextFloat() * 0.4f)).coerceIn(0.12f, 0.88f)
        val dx = (1f - x) * 105f
        val dy = (y - 0.5f) * 68f
        val dist = sqrt(dx * dx + dy * dy)
        val xg = if (penalty) 0.76f else (0.8f * exp(-0.11f * dist)).coerceIn(0.01f, 0.7f)
        val placement: Pair<Float?, Float?> = when (outcome) {
            ShotOutcome.GOAL -> {
                val gy = when (r.nextInt(5)) {
                    0, 1 -> 0.05f + r.nextFloat() * 0.25f
                    2, 3 -> 0.7f + r.nextFloat() * 0.25f
                    else -> 0.35f + r.nextFloat() * 0.3f
                }
                Pair(gy, 0.06f + r.nextFloat() * 0.8f)
            }
            ShotOutcome.SAVED -> Pair(0.2f + r.nextFloat() * 0.6f, 0.05f + r.nextFloat() * 0.65f)
            ShotOutcome.POST ->
                if (r.nextBoolean()) Pair(if (r.nextBoolean()) 0.0f else 1.0f, r.nextFloat() * 0.95f)
                else Pair(0.1f + r.nextFloat() * 0.8f, 1.0f)
            ShotOutcome.MISSED ->
                if (r.nextBoolean()) Pair(
                    if (r.nextBoolean()) -0.1f - r.nextFloat() * 0.35f else 1.1f + r.nextFloat() * 0.35f,
                    r.nextFloat(),
                ) else Pair(r.nextFloat(), 1.1f + r.nextFloat() * 0.4f)
            ShotOutcome.BLOCKED -> Pair(null, null)
        }
        return Shot(id, minute, side, player, x, y, placement.first, placement.second, outcome, xg, situation)
    }

    private fun simulate(id: Int, league: Int, hi: Int, ai: Int): Sim {
        val r = Random(id)
        val hs = squad(league, hi)
        val asq = squad(league, ai)
        fun goals(names: List<String>): List<Goal> {
            val n = listOf(0, 0, 1, 1, 1, 2, 2, 3).random(r)
            return List(n) { Goal(r.nextInt(3, 90), pickScorer(names, r), r.nextInt(10) == 0) }.sortedBy { it.minute }
        }
        val hg = goals(hs)
        val ag = goals(asq)
        var sid = 0
        val shots = mutableListOf<Shot>()
        val events = mutableListOf<MatchEvent>()
        fun add(side: Side, names: List<String>, gs: List<Goal>) {
            gs.forEach { g ->
                val s = makeShot(
                    sid++, side, g.minute, g.scorer,
                    if (g.penalty) "Penalty" else "Open play", ShotOutcome.GOAL, g.penalty, r,
                )
                shots += s
                events += MatchEvent(
                    g.minute, if (g.penalty) EventType.PENALTY_GOAL else EventType.GOAL,
                    side, g.scorer, if (g.penalty) "Penalty" else "", s.id,
                )
            }
            repeat(r.nextInt(4, 10)) {
                val outcome = listOf(
                    ShotOutcome.SAVED, ShotOutcome.SAVED, ShotOutcome.MISSED, ShotOutcome.MISSED,
                    ShotOutcome.MISSED, ShotOutcome.BLOCKED, ShotOutcome.BLOCKED, ShotOutcome.POST,
                ).random(r)
                shots += makeShot(sid++, side, r.nextInt(1, 91), pickScorer(names, r), "Open play", outcome, false, r)
            }
            repeat(r.nextInt(0, 4)) {
                events += MatchEvent(r.nextInt(8, 90), EventType.YELLOW, side, names[r.nextInt(1, 11)])
            }
        }
        add(Side.HOME, hs, hg)
        add(Side.AWAY, asq, ag)
        return Sim(hg, ag, shots.sortedBy { it.minute }, events.sortedBy { it.minute }, 42 + r.nextInt(17))
    }

    private fun build(leagueId: Int, day: Long, pair: Int, now: Long): Built {
        val rot = (day % 2).toInt()
        val hi = 2 * pair + rot
        val ai = 2 * pair + 1 - rot
        val id = matchId(leagueId, day, pair)
        val (status, minute) = phase(kickoff(leagueId, day, pair), now)
        val names = teams.getValue(leagueId)
        val sim = simulate(id, leagueId, hi, ai)
        val limit = minute ?: 0
        val hsc = if (status == MatchStatus.SCHEDULED) null else sim.homeGoals.count { it.minute <= limit }
        val asc = if (status == MatchStatus.SCHEDULED) null else sim.awayGoals.count { it.minute <= limit }
        val league = leagues.first { it.id == leagueId }
        val match = Match(
            id, leagueId, league.name, countries.getValue(leagueId),
            Team(teamId(leagueId, hi), names[hi]), Team(teamId(leagueId, ai), names[ai]),
            hsc, asc, status, minute, kickoff(leagueId, day, pair),
        )
        return Built(match, sim, hi, ai)
    }

    override suspend fun matches(date: LocalDate): List<Match> {
        val day = date.toEpochDay()
        val now = System.currentTimeMillis()
        return leagues.flatMap { l -> (0..3).map { p -> build(l.id, day, p, now).match } }
    }

    override suspend fun detail(matchId: Int): MatchDetail {
        val leagueId = matchId / 1_000_000
        val rem = matchId % 1_000_000
        val day = (rem / 10).toLong()
        val pair = rem % 10
        val now = System.currentTimeMillis()
        val b = build(leagueId, day, pair, now)
        val m = b.match
        val limit = if (m.status == MatchStatus.SCHEDULED) -1 else (m.minute ?: 90)
        val shots = b.sim.shots.filter { it.minute <= limit }
        val events = b.sim.events.filter { it.minute <= limit }
        return MatchDetail(
            match = m,
            events = events,
            stats = stats(b.sim, shots, events),
            homeLineup = lineup(leagueId, b.hi),
            awayLineup = lineup(leagueId, b.ai),
            shots = shots,
            pitch = pitch(m, events, now),
            hasShotData = true,
        )
    }

    private fun lineup(league: Int, idx: Int) = Lineup(
        "4-3-3",
        squad(league, idx).mapIndexed { i, n -> LineupPlayer(numbers[i], n, positions[i]) },
    )

    private fun stats(sim: Sim, shots: List<Shot>, events: List<MatchEvent>): List<StatLine> {
        fun line(label: String, h: Int, a: Int) =
            StatLine(label, h.toString(), a.toString(), if (h + a == 0) 0.5f else h.toFloat() / (h + a))
        val hs = shots.filter { it.side == Side.HOME }
        val aw = shots.filter { it.side == Side.AWAY }
        val xgH = hs.sumOf { (it.xg ?: 0f).toDouble() }
        val xgA = aw.sumOf { (it.xg ?: 0f).toDouble() }
        fun onTarget(l: List<Shot>) = l.count { it.outcome == ShotOutcome.GOAL || it.outcome == ShotOutcome.SAVED }
        return listOf(
            StatLine("Possession", "${sim.homePossession}%", "${100 - sim.homePossession}%", sim.homePossession / 100f),
            line("Shots", hs.size, aw.size),
            line("Shots on target", onTarget(hs), onTarget(aw)),
            StatLine(
                "Expected goals", String.format("%.2f", xgH), String.format("%.2f", xgA),
                if (xgH + xgA == 0.0) 0.5f else (xgH / (xgH + xgA)).toFloat(),
            ),
            line("Yellow cards", events.count { it.type == EventType.YELLOW && it.side == Side.HOME },
                events.count { it.type == EventType.YELLOW && it.side == Side.AWAY }),
        )
    }

    /** Live "where is the ball / who is attacking" state; changes every ~6 seconds. */
    private fun pitch(m: Match, events: List<MatchEvent>, now: Long): PitchState? {
        if (m.status != MatchStatus.LIVE) return null
        val minute = m.minute ?: return null
        events.lastOrNull {
            it.minute == minute && (it.type == EventType.GOAL || it.type == EventType.PENALTY_GOAL)
        }?.let {
            val x = if (it.side == Side.HOME) 0.985f else 0.015f
            return PitchState(it.side, PitchKind.GOAL, x, 0.5f)
        }
        val r = Random(m.id.toLong() * 7919 + now / 6000)
        val side = if (r.nextBoolean()) Side.HOME else Side.AWAY
        fun along(a: Float) = if (side == Side.HOME) a else 1f - a
        fun rnd(lo: Float, hi: Float) = lo + r.nextFloat() * (hi - lo)
        val roll = r.nextInt(100)
        val kind = when {
            roll < 30 -> PitchKind.ATTACK
            roll < 44 -> PitchKind.DANGEROUS
            roll < 66 -> PitchKind.SAFE
            roll < 78 -> PitchKind.THROW_IN
            roll < 84 -> PitchKind.CORNER
            roll < 91 -> PitchKind.FREE_KICK
            roll < 98 -> PitchKind.GOAL_KICK
            else -> PitchKind.PENALTY
        }
        val edge = if (r.nextBoolean()) 0.03f else 0.97f
        return when (kind) {
            PitchKind.ATTACK -> PitchState(side, kind, along(rnd(0.55f, 0.75f)), rnd(0.2f, 0.8f))
            PitchKind.DANGEROUS -> PitchState(side, kind, along(rnd(0.78f, 0.92f)), rnd(0.25f, 0.75f))
            PitchKind.SAFE -> PitchState(side, kind, along(rnd(0.15f, 0.5f)), rnd(0.2f, 0.8f))
            PitchKind.THROW_IN -> PitchState(side, kind, along(rnd(0.2f, 0.9f)), edge)
            PitchKind.CORNER -> PitchState(side, kind, along(0.985f), edge)
            PitchKind.FREE_KICK -> PitchState(side, kind, along(rnd(0.4f, 0.85f)), rnd(0.2f, 0.8f))
            PitchKind.GOAL_KICK -> PitchState(side, kind, along(0.06f), rnd(0.42f, 0.58f))
            PitchKind.PENALTY -> PitchState(side, kind, along(0.895f), 0.5f)
            PitchKind.GOAL -> PitchState(side, kind, along(0.985f), 0.5f)
        }
    }

    override suspend fun standings(leagueId: Int, season: Int): List<StandingRow> {
        val r = Random(leagueId * 31 + season)
        val rows = (teams[leagueId] ?: teams.getValue(39)).mapIndexed { i, name ->
            val played = 15
            val won = r.nextInt(2, 11)
            val drawn = r.nextInt(0, minOf(6, played - won) + 1)
            StandingRow(
                0, Team(teamId(leagueId, i), name), played, won, drawn, played - won - drawn,
                r.nextInt(-12, 25), won * 3 + drawn,
            )
        }
        return rows.sortedWith(compareByDescending<StandingRow> { it.points }.thenByDescending { it.gd })
            .mapIndexed { i, row -> row.copy(rank = i + 1) }
    }
}
