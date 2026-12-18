package com.scorely.app.data

import java.time.LocalDate

class Repository(prefs: Prefs) {
    val isDemo: Boolean = prefs.apiKey.isBlank() || prefs.forceDemo
    private val provider: SportsProvider = if (isDemo) DemoProvider else ApiFootballProvider(prefs.apiKey)

    val leagues: List<LeagueInfo> = if (isDemo) DemoProvider.leagues else ApiFootballProvider.LEAGUES

    private fun season(): Int {
        val d = LocalDate.now()
        return if (d.monthValue >= 7) d.year else d.year - 1
    }

    suspend fun matches(date: LocalDate) = provider.matches(date)
    suspend fun detail(id: Int) = provider.detail(id)
    suspend fun standings(leagueId: Int) = provider.standings(leagueId, season())
}
