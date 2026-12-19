package com.scorely.app.data

import java.time.LocalDate

/**
 * Chooses a data source per sport. Live sources are tried first; if one fails (offline, feed
 * changed, rate limit) the call falls back to demo data and says so in [Loaded.note].
 */
class Repository(private val prefs: Prefs) {
    private val forceDemo = prefs.forceDemo
    private val sm: SportmonksProvider? = prefs.sportmonksKey.takeIf { it.isNotBlank() }?.let { SportmonksProvider(it) }
    private var smProblem: String? = null
    private val api: ApiFootballProvider? = prefs.apiKey.takeIf { it.isNotBlank() }?.let { ApiFootballProvider(it) }

    private fun season(): Int {
        val d = LocalDate.now()
        return if (d.monthValue >= 7) d.year else d.year - 1
    }

    fun leagues(sport: Sport): List<LeagueInfo> = when (sport) {
        Sport.FOOTBALL -> when {
            forceDemo -> DemoProvider.leagues
            sm != null -> SportmonksProvider.LEAGUES
            api != null -> ApiFootballProvider.LEAGUES
            else -> DemoProvider.leagues
        }
        Sport.BASKETBALL, Sport.VOLLEYBALL -> DemoOther.leaguesOf(sport)
        else -> emptyList()
    }

    private suspend fun <T> pick(
        live: (suspend () -> T)?,
        demo: suspend () -> T,
        demoNote: String? = null,
    ): Loaded<T> {
        if (forceDemo || live == null) return Loaded(demo(), true, if (forceDemo) null else demoNote)
        return try {
            Loaded(live(), false)
        } catch (e: Exception) {
            Loaded(demo(), true, "Couldn't reach live data (${e.message ?: "network"}) — showing demo data")
        }
    }

    suspend fun matches(sport: Sport, date: LocalDate): Loaded<List<Match>> {
        smProblem = null
        val l = loadMatches(sport, date)
        return when {
            l.demo -> l.copy(data = l.data.map { DemoOdds.attach(it) })
            smProblem != null -> l.copy(note = "Sportmonks: $smProblem — showing free data instead")
            else -> l
        }
    }

    private suspend fun loadMatches(sport: Sport, date: LocalDate): Loaded<List<Match>> = when (sport) {
        Sport.FOOTBALL -> pick(
            {
                val fromSm = if (sm == null) emptyList() else try {
                    sm.matches(date)
                } catch (e: Exception) {
                    smProblem = e.message ?: "error"
                    emptyList()
                }
                when {
                    fromSm.isNotEmpty() -> fromSm
                    api != null -> api.matches(date)
                    else -> EspnProvider.matches(Sport.FOOTBALL, date)
                }
            },
            { DemoProvider.matches(date) },
        )
        Sport.BASKETBALL -> pick(
            { EspnProvider.matches(Sport.BASKETBALL, date) },
            { DemoOther.matches(Sport.BASKETBALL, date) },
        )
        Sport.VOLLEYBALL -> pick(
            null,
            { DemoOther.matches(Sport.VOLLEYBALL, date) },
            "Live volleyball data isn't available yet — showing demo matches",
        )
        else -> Loaded(emptyList(), false)
    }

    suspend fun detail(id: Int): Loaded<MatchDetail> = when {
        DemoOther.isDemoId(id) -> DemoOther.detail(id).let {
            val m = DemoOdds.attach(it.match)
            Loaded(it.copy(match = m, bookmakers = DemoOdds.books(m)), true)
        }
        DemoProvider.isDemoId(id) -> DemoProvider.detail(id).let {
            val m = DemoOdds.attach(it.match)
            Loaded(
                it.copy(match = m, lineupsExpected = it.match.status == MatchStatus.SCHEDULED, bookmakers = DemoOdds.books(m)),
                true,
            )
        }
        sm != null && sm.knows(id) -> Loaded(sm.detail(id), false)
        EspnProvider.knows(id) -> Loaded(EspnProvider.detail(id), false)
        api != null -> Loaded(api.detail(id), false)
        else -> throw IllegalStateException("Match not found")
    }

    suspend fun standings(sport: Sport, leagueId: Int): Loaded<List<StandingRow>> = when (sport) {
        Sport.FOOTBALL -> when {
            sm != null && !forceDemo && SportmonksProvider.LEAGUES.any { it.id == leagueId } ->
                pick({ sm.standings(leagueId) }, { DemoProvider.standings(leagueId, season()) })
            api != null && !forceDemo && sm == null && ApiFootballProvider.LEAGUES.any { it.id == leagueId } ->
                pick({ api.standings(leagueId, season()) }, { DemoProvider.standings(leagueId, season()) })
            else -> Loaded(DemoProvider.standings(leagueId, season()), true)
        }
        Sport.BASKETBALL, Sport.VOLLEYBALL -> Loaded(DemoOther.standings(leagueId, season()), true)
        else -> Loaded(emptyList(), false)
    }

    suspend fun racing(sport: Sport): Loaded<RacingData> = when (sport) {
        Sport.F1 -> pick({ JolpicaProvider.load() }, { DemoRacing.load(Sport.F1) })
        else -> Loaded(
            DemoRacing.load(sport), true,
            if (forceDemo) null else "Live MotoGP data isn't available yet — showing demo data",
        )
    }

    suspend fun news(sport: Sport): List<NewsItem> = NewsProvider.load(sport)
}
