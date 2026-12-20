package com.scorely.app.data

import java.time.LocalDate

enum class Sport(val label: String, val icon: String, val racing: Boolean = false) {
    FOOTBALL("Football", "football"),
    BASKETBALL("Basketball", "basketball"),
    VOLLEYBALL("Volleyball", "volleyball"),
    F1("Formula 1", "f1", true),
    MOTOGP("MotoGP", "motogp", true),
}

data class PeriodScore(val label: String, val home: Int, val away: Int)

enum class MatchStatus { SCHEDULED, LIVE, HALFTIME, FINISHED }
enum class Side { HOME, AWAY }

data class Team(val id: Int, val name: String, val logo: String? = null)
data class LeagueInfo(val id: Int, val name: String)

data class Match(
    val id: Int,
    val leagueId: Int,
    val league: String,
    val country: String,
    val home: Team,
    val away: Team,
    val homeScore: Int?,
    val awayScore: Int?,
    val status: MatchStatus,
    val minute: Int?,
    val kickoffMillis: Long,
    val leagueLogo: String? = null,
    val sport: Sport = Sport.FOOTBALL,
    val periods: List<PeriodScore> = emptyList(),
    val liveLabel: String? = null,
    val odds: Odds? = null,
)

/** Decimal odds. [draw] is null for two-way sports. */
data class Odds(
    val provider: String,
    val home: Double?,
    val draw: Double?,
    val away: Double?,
    val line: String? = null,
    val overUnder: Double? = null,
    val demo: Boolean = false,
)

data class NewsItem(
    val title: String,
    val summary: String,
    val url: String,
    val imageUrl: String?,
    val publishedMillis: Long,
    val source: String,
)

enum class EventType { GOAL, PENALTY_GOAL, OWN_GOAL, YELLOW, RED, SUB }

data class MatchEvent(
    val minute: Int,
    val type: EventType,
    val side: Side,
    val player: String,
    val detail: String = "",
    /** Links a goal to its entry in [MatchDetail.shots] when the provider has shot data. */
    val shotId: Int? = null,
)

data class StatLine(val label: String, val home: String, val away: String, val homeShare: Float)

data class LineupPlayer(val number: Int, val name: String, val pos: String, val id: Int = 0)
data class Lineup(val formation: String, val players: List<LineupPlayer>, val bench: List<LineupPlayer> = emptyList(), val coach: String? = null)

enum class ShotOutcome { GOAL, SAVED, POST, MISSED, BLOCKED }

/**
 * Coordinates are normalised and always from the SHOOTING team's point of view:
 *  x: 0 = own goal line, 1 = opponent goal line
 *  y: 0..1 across the pitch
 *  goalY: 0 = left post, 1 = right post as seen by the shooter (outside 0..1 = wide)
 *  goalZ: 0 = ground, 1 = crossbar (above 1 = over the bar)
 */
data class Shot(
    val id: Int,
    val minute: Int,
    val side: Side,
    val player: String,
    val x: Float,
    val y: Float,
    val goalY: Float?,
    val goalZ: Float?,
    val outcome: ShotOutcome,
    val xg: Float?,
    val situation: String,
)

enum class PitchKind(val label: String) {
    ATTACK("Attacking"),
    DANGEROUS("Dangerous attack"),
    SAFE("Ball safe"),
    THROW_IN("Throw-in"),
    CORNER("Corner"),
    FREE_KICK("Free kick"),
    GOAL_KICK("Goal kick"),
    PENALTY("Penalty"),
    GOAL("GOAL!"),
}

/** Absolute pitch position: x 0..1 left→right (home attacks right), y 0..1 top→bottom. */
data class PitchState(val side: Side, val kind: PitchKind, val x: Float, val y: Float)

data class MatchDetail(
    val match: Match,
    val events: List<MatchEvent>,
    val stats: List<StatLine>,
    val homeLineup: Lineup?,
    val awayLineup: Lineup?,
    val shots: List<Shot>,
    val pitch: PitchState?,
    val hasShotData: Boolean,
    val lineupsExpected: Boolean = false,
    val bookmakers: List<BookOdds> = emptyList(),
    /** Match rating per player id (API-Sports), only when the match has started. */
    val ratings: Map<Int, Double> = emptyMap(),
    val h2h: List<Match> = emptyList(),
    val markets: List<OddsMarket> = emptyList(),
    /** Explains where an expected lineup came from. */
    val lineupNote: String? = null,
)

/** Best available price per outcome across bookmakers. */
data class OddsMarket(val name: String, val outcomes: List<Pair<String, Double>>)

data class BookOdds(val name: String, val home: Double?, val draw: Double?, val away: Double?)

data class StandingRow(
    val rank: Int,
    val team: Team,
    val played: Int,
    val won: Int,
    val drawn: Int,
    val lost: Int,
    val gd: Int,
    val points: Int,
)

interface SportsProvider {
    suspend fun matches(date: LocalDate): List<Match>
    suspend fun detail(matchId: Int): MatchDetail
    suspend fun standings(leagueId: Int, season: Int): List<StandingRow>
}

// ---------- Racing (F1 / MotoGP) ----------

data class RaceSession(val name: String, val startMillis: Long)

data class RaceWeekend(
    val round: Int,
    val name: String,
    val circuit: String,
    val location: String,
    val country: String,
    val sessions: List<RaceSession>,
    val raceMillis: Long,
)

data class DriverStanding(
    val pos: Int, val name: String, val code: String, val team: String, val points: Float, val wins: Int,
)

data class TeamStanding(val pos: Int, val team: String, val points: Float, val wins: Int)

data class ResultRow(
    val pos: Int, val driver: String, val code: String, val team: String,
    val grid: Int, val time: String, val points: Float, val status: String,
)

data class RaceResult(val race: RaceWeekend, val rows: List<ResultRow>)

data class RacingData(
    val season: Int,
    val calendar: List<RaceWeekend>,
    val drivers: List<DriverStanding>,
    val teams: List<TeamStanding>,
    val lastResult: RaceResult?,
)

data class Loaded<T>(val data: T, val demo: Boolean, val note: String? = null)
