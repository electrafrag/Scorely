package com.scorely.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scorely.app.data.LeagueInfo
import com.scorely.app.data.Match
import com.scorely.app.data.MatchDetail
import com.scorely.app.data.Prefs
import com.scorely.app.data.Repository
import com.scorely.app.data.StandingRow
import com.scorely.app.data.Team
import com.scorely.app.notify.NotificationScheduler
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    private var repo = Repository(prefs)

    var demo by mutableStateOf(repo.isDemo); private set
    var leagues by mutableStateOf(repo.leagues); private set

    var date by mutableStateOf(LocalDate.now()); private set
    var matches by mutableStateOf<List<Match>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    var followed by mutableStateOf(prefs.followed); private set

    var detail by mutableStateOf<MatchDetail?>(null); private set
    private var detailId: Int? = null

    var standings by mutableStateOf<List<StandingRow>>(emptyList()); private set
    var standingsLoading by mutableStateOf(false); private set
    var standingsError by mutableStateOf<String?>(null); private set

    fun selectDate(d: LocalDate) {
        date = d
        matches = emptyList()
    }

    fun loadMatches(silent: Boolean) {
        val requested = date
        viewModelScope.launch {
            if (!silent) loading = true
            try {
                val result = repo.matches(requested)
                if (requested == date) {
                    matches = result
                    error = null
                }
            } catch (e: Exception) {
                error = e.message ?: "Couldn't load matches"
            }
            loading = false
        }
    }

    fun openDetail(id: Int) {
        detailId = id
        detail = null
        loadDetail(id)
    }

    fun loadDetail(id: Int) {
        viewModelScope.launch {
            try {
                val d = repo.detail(id)
                if (detailId == id) detail = d
            } catch (e: Exception) {
                error = e.message
            }
        }
    }

    fun closeDetail() {
        detailId = null
        detail = null
    }

    fun loadStandings(league: LeagueInfo) {
        viewModelScope.launch {
            standingsLoading = true
            try {
                standings = repo.standings(league.id)
                standingsError = null
            } catch (e: Exception) {
                standings = emptyList()
                standingsError = e.message ?: "Couldn't load standings"
            }
            standingsLoading = false
        }
    }

    fun toggleFollow(team: Team) {
        val next = followed.toMutableMap()
        if (next.containsKey(team.id)) next.remove(team.id) else next[team.id] = team.name
        followed = next
        prefs.followed = next
    }

    fun saveSettings(apiKey: String, forceDemo: Boolean, notifications: Boolean) {
        prefs.apiKey = apiKey
        prefs.forceDemo = forceDemo
        prefs.notifications = notifications
        NotificationScheduler.apply(getApplication<Application>(), notifications)
        repo = Repository(prefs)
        demo = repo.isDemo
        leagues = repo.leagues
        matches = emptyList()
        standings = emptyList()
        loadMatches(false)
    }
}
