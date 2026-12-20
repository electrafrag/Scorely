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
import com.scorely.app.data.NewsItem
import com.scorely.app.data.Prefs
import com.scorely.app.data.RacingData
import com.scorely.app.data.Repository
import com.scorely.app.data.Sport
import com.scorely.app.data.StandingRow
import com.scorely.app.data.Team
import com.scorely.app.notify.NotificationScheduler
import com.scorely.app.ui.Palettes
import kotlinx.coroutines.launch
import java.time.LocalDate

class AppViewModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    private var repo = Repository(prefs)
    var api by mutableStateOf(com.scorely.app.data.ApiSports(app, prefs.apiKey)); private set

    /** Team/league/player links only work when football data comes from API-Sports (ids match). */
    val profilesEnabled get() = prefs.apiKey.isNotBlank() && prefs.sportmonksKey.isBlank() && !prefs.forceDemo && !demo

    var sport by mutableStateOf(Sport.FOOTBALL); private set
    var leagues by mutableStateOf(repo.leagues(Sport.FOOTBALL)); private set

    var date by mutableStateOf(LocalDate.now()); private set
    var matches by mutableStateOf<List<Match>>(emptyList()); private set
    var loading by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var demo by mutableStateOf(false); private set
    var note by mutableStateOf<String?>(null); private set

    var followed by mutableStateOf(prefs.followed); private set

    var onboarded by mutableStateOf(prefs.onboarded); private set
    var userName by mutableStateOf(prefs.userName); private set
    var darkTheme by mutableStateOf(prefs.darkTheme); private set
    var favSports by mutableStateOf(prefs.favSports); private set
    var favLeagues by mutableStateOf(prefs.favLeagues); private set
    var favPlayers by mutableStateOf(prefs.favPlayers); private set
    var notifLog by mutableStateOf(prefs.notifLog); private set
    var notifSeen by mutableStateOf(prefs.notifSeen); private set
    var notificationsOn by mutableStateOf(prefs.notifications); private set
    val unread get() = notifLog.count { it.at > notifSeen }

    fun refreshNotifLog() { notifLog = prefs.notifLog }
    fun markNotificationsSeen() { notifSeen = System.currentTimeMillis(); prefs.notifSeen = notifSeen }
    fun clearNotifLog() { prefs.notifLog = emptyList(); notifLog = emptyList() }
    fun setNotifications(on: Boolean) {
        prefs.notifications = on
        notificationsOn = on
        NotificationScheduler.apply(getApplication<Application>(), on)
    }
    fun setDark(v: Boolean) { darkTheme = v; prefs.darkTheme = v }
    fun saveUserName(v: String) { prefs.userName = v; userName = prefs.userName }
    fun toggleFavSport(s: Sport) {
        val n = if (s.name in favSports) favSports - s.name else favSports + s.name
        favSports = n; prefs.favSports = n
    }
    fun toggleFavLeague(item: com.scorely.app.data.FavItem) {
        val n = if (favLeagues.any { it.id == item.id }) favLeagues.filter { it.id != item.id } else favLeagues + item
        favLeagues = n; prefs.favLeagues = n
    }
    fun toggleFavPlayer(item: com.scorely.app.data.FavItem) {
        val n = if (favPlayers.any { it.id == item.id }) favPlayers.filter { it.id != item.id } else favPlayers + item
        favPlayers = n; prefs.favPlayers = n
    }
    fun setApiKey(key: String) {
        prefs.apiKey = key
        repo = Repository(prefs)
        api = com.scorely.app.data.ApiSports(getApplication<Application>(), prefs.apiKey)
        leagues = repo.leagues(sport)
    }
    var update by mutableStateOf<com.scorely.app.data.UpdateInfo?>(null); private set
    var updateMessage by mutableStateOf<String?>(null); private set
    var updateProgress by mutableStateOf<Float?>(null); private set
    var checkingUpdate by mutableStateOf(false); private set
    private var checkedOnce = false

    fun checkUpdate(manual: Boolean) {
        if (!manual && checkedOnce) return
        checkedOnce = true
        viewModelScope.launch {
            checkingUpdate = true
            try {
                val u = com.scorely.app.data.Updater.check(prefs.githubToken)
                update = u
                if (manual) updateMessage = if (u == null) "You're on the latest build (${com.scorely.app.BuildConfig.BUILD_NUMBER})." else null
            } catch (e: Exception) {
                if (manual) updateMessage = e.message ?: "Couldn't check for updates."
            }
            checkingUpdate = false
        }
    }

    fun dismissUpdate() { update = null }
    fun saveGithubToken(t: String) { prefs.githubToken = t }
    val githubToken get() = prefs.githubToken

    fun installUpdate() {
        val u = update ?: return
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            updateProgress = 0f
            updateMessage = null
            try {
                val f = com.scorely.app.data.Updater.download(ctx, u, prefs.githubToken) { updateProgress = it }
                updateProgress = null
                if (!com.scorely.app.data.Updater.install(ctx, f)) {
                    updateMessage = "Allow Scorely to install apps in the screen that just opened, then tap Update again."
                }
            } catch (e: Exception) {
                updateProgress = null
                updateMessage = e.message ?: "Download failed."
            }
        }
    }

    fun finishOnboarding() { prefs.onboarded = true; onboarded = true }

    var detail by mutableStateOf<MatchDetail?>(null); private set
    private var detailId: Int? = null

    var standings by mutableStateOf<List<StandingRow>>(emptyList()); private set
    var standingsLoading by mutableStateOf(false); private set
    var standingsError by mutableStateOf<String?>(null); private set

    var racing by mutableStateOf<RacingData?>(null); private set
    var racingLoading by mutableStateOf(false); private set
    var racingError by mutableStateOf<String?>(null); private set
    var racingNote by mutableStateOf<String?>(null); private set

    var news by mutableStateOf<List<NewsItem>>(emptyList()); private set
    var newsLoading by mutableStateOf(false); private set
    var newsError by mutableStateOf<String?>(null); private set

    var paletteIndex by mutableStateOf(prefs.palette); private set
    var hue by mutableStateOf(prefs.hue); private set
    val backdropColors get() = Palettes.colors(paletteIndex, hue)

    fun setPalette(i: Int) {
        paletteIndex = i
        prefs.palette = i
    }

    fun updateHue(h: Float) {
        hue = h
        paletteIndex = Palettes.CUSTOM
        prefs.hue = h
        prefs.palette = Palettes.CUSTOM
    }

    fun loadNews() {
        val s = sport
        viewModelScope.launch {
            newsLoading = true
            try {
                val r = repo.news(s)
                if (s == sport) {
                    news = r
                    newsError = null
                }
            } catch (e: Exception) {
                if (s == sport) newsError = "Couldn't load news (${e.message ?: "network"})"
            }
            newsLoading = false
        }
    }

    fun selectSport(s: Sport) {
        if (s == sport) return
        sport = s
        leagues = repo.leagues(s)
        matches = emptyList()
        standings = emptyList()
        racing = null
        error = null
        note = null
        racingError = null
        racingNote = null
        news = emptyList()
        newsError = null
    }

    fun selectDate(d: LocalDate) {
        date = d
        matches = emptyList()
    }

    fun loadMatches(silent: Boolean) {
        val requested = date
        val forSport = sport
        if (forSport.racing) return
        viewModelScope.launch {
            if (!silent) loading = true
            try {
                val r = repo.matches(forSport, requested)
                if (requested == date && forSport == sport) {
                    matches = r.data
                    demo = r.demo
                    note = r.note ?: if (r.demo) "Demo data" else null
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
                val d = repo.detail(id).data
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
        val forSport = sport
        viewModelScope.launch {
            standingsLoading = true
            try {
                val r = repo.standings(forSport, league.id)
                if (forSport == sport) {
                    standings = r.data
                    standingsError = if (r.demo) "demo" else null
                }
            } catch (e: Exception) {
                standings = emptyList()
                standingsError = e.message ?: "Couldn't load standings"
            }
            standingsLoading = false
        }
    }

    fun loadRacing() {
        val s = sport
        if (!s.racing) return
        viewModelScope.launch {
            racingLoading = true
            try {
                val r = repo.racing(s)
                if (s == sport) {
                    racing = r.data
                    racingNote = r.note ?: if (r.demo) "Demo data" else null
                    racingError = null
                }
            } catch (e: Exception) {
                racingError = e.message ?: "Couldn't load race data"
            }
            racingLoading = false
        }
    }

    fun toggleFollow(team: Team) {
        val next = followed.toMutableMap()
        if (next.containsKey(team.id)) next.remove(team.id) else next[team.id] = team
        followed = next
        prefs.followed = next
    }

    fun saveSettings(apiKey: String, sportmonksKey: String, forceDemo: Boolean, notifications: Boolean) {
        prefs.apiKey = apiKey
        prefs.sportmonksKey = sportmonksKey
        prefs.forceDemo = forceDemo
        prefs.notifications = notifications
        notificationsOn = notifications
        NotificationScheduler.apply(getApplication<Application>(), notifications)
        repo = Repository(prefs)
        api = com.scorely.app.data.ApiSports(getApplication<Application>(), prefs.apiKey)
        leagues = repo.leagues(sport)
        matches = emptyList()
        standings = emptyList()
        racing = null
        loadMatches(false)
        loadRacing()
    }
}
