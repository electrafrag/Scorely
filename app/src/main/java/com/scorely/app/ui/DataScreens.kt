package com.scorely.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.text.KeyboardOptions
import com.scorely.app.AppViewModel
import com.scorely.app.data.ApiFootballProvider
import com.scorely.app.data.MatchStatus
import com.scorely.app.data.PlayerSeasonStat
import com.scorely.app.data.Team
import com.scorely.app.data.TableRow
import kotlinx.coroutines.delay

private fun String.seasonLabel(): String = this

// ================================================================= LEAGUE

@Composable
fun LeagueScreen(vm: AppViewModel, id: Int, onBack: () -> Unit) {
    val api = vm.api
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var season by rememberSaveable { mutableStateOf<Int?>(null) }
    Loaded(id, { api.league(id) }, { lf ->
        val d = lf.data
        ProfileScaffold(d?.name ?: "League", onBack) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    LeagueLogo(d?.logo, 54.dp)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text(d?.name ?: "League #$id", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Text(d?.country.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                val cal = java.time.LocalDate.now().let { if (it.monthValue >= 7) it.year else it.year - 1 }
                val seasons = (d?.seasons ?: emptyList()).filter { it <= cal }.take(6)
                if (seasons.isNotEmpty()) {
                    val shown = season ?: api.defaultSeason()
                    TabChips(seasons.map { "${it}/${(it + 1) % 100}" }, seasons.indexOf(shown)) { season = seasons[it] }
                }
                TabChips(listOf("Table", "Results", "Fixtures", "Top scorers", "Top assists"), tab) { tab = it }
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        0 -> LeagueTable(vm, id, season)
                        1 -> LeagueMatches(vm, id, season, finished = true)
                        2 -> LeagueMatches(vm, id, season, finished = false)
                        3 -> LeagueRanking(vm, id, season, assists = false)
                        else -> LeagueRanking(vm, id, season, assists = true)
                    }
                }
            }
        }
    })
}

private fun zoneColor(desc: String): Color? {
    val d = desc.lowercase()
    return when {
        "champions league" in d || "promotion" in d && "play" !in d -> Color(0xFF3B82F6)
        "europa" in d -> Color(0xFFF59E0B)
        "conference" in d -> Color(0xFF14B8A6)
        "relegation" in d && "play" !in d -> Color(0xFFEF4444)
        d.isNotBlank() -> Color(0xFF9CA3AF)
        else -> null
    }
}

@Composable
private fun LeagueTable(vm: AppViewModel, id: Int, season: Int?) {
    Loaded(listOf(id, season), { vm.api.standings(id, season) }, { f ->
        if (f.data.isEmpty()) {
            EmptyNote("No table published for this season.")
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                f.data.forEach { g ->
                    item {
                        if (g.name.isNotBlank()) Text(g.name, Modifier.padding(top = 10.dp, bottom = 4.dp), fontWeight = FontWeight.Bold)
                        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp)) {
                            Text("#", Modifier.width(30.dp), style = MaterialTheme.typography.labelSmall)
                            Text("Team", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall)
                            listOf("P", "W", "D", "L", "GD", "Pts").forEach {
                                Text(it, Modifier.width(if (it == "GD" || it == "Pts") 34.dp else 26.dp), style = MaterialTheme.typography.labelSmall, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                    items(g.rows) { r -> TableLine(r) }
                }
                item { SourceLine(f) }
            }
        }
    })
}

@Composable
private fun TableLine(r: TableRow) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).glassBg(RoundedCornerShape(10.dp)).padding(horizontal = 4.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(4.dp).height(22.dp).background(zoneColor(r.description) ?: Color.Transparent))
        Text("${r.rank}", Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.weight(1f).link { it.team(r.team.id) }, verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(r.team, 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(r.team.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium)
        }
        listOf(r.played, r.won, r.drawn, r.lost).forEach {
            Text("$it", Modifier.width(26.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        }
        val gd = r.gf - r.ga
        Text(if (gd > 0) "+$gd" else "$gd", Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.bodySmall)
        Text("${r.points}", Modifier.width(34.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LeagueMatches(vm: AppViewModel, id: Int, season: Int?, finished: Boolean) {
    Loaded(listOf(id, season), { vm.api.leagueFixtures(id, season) }, { f ->
        val list = if (finished) f.data.filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.kickoffMillis }.take(40)
        else f.data.filter { it.status == MatchStatus.SCHEDULED }.take(40)
        if (list.isEmpty()) {
            EmptyNote(if (finished) "No finished matches for this season yet." else "No upcoming fixtures in this season.")
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(list) { MatchLine(it) }
                item { SourceLine(f) }
            }
        }
    })
}

@Composable
private fun LeagueRanking(vm: AppViewModel, id: Int, season: Int?, assists: Boolean) {
    Loaded(listOf(id, season, assists), { if (assists) vm.api.topAssists(id, season) else vm.api.topScorers(id, season) }, { f ->
        if (f.data.isEmpty()) {
            EmptyNote("No ${if (assists) "assist" else "scoring"} data for this season.")
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(f.data.size) { i ->
                    val p = f.data[i]
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).glassBg(RoundedCornerShape(20.dp)).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("${i + 1}", Modifier.width(26.dp), fontWeight = FontWeight.Bold)
                        Avatar(p.photo, p.name, 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(p.name, Modifier.link { it.player(p.id) }, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            Row(Modifier.link { it.team(p.team.id) }, verticalAlignment = Alignment.CenterVertically) {
                                TeamLogo(p.team, 14.dp)
                                Spacer(Modifier.width(5.dp))
                                Text(p.team.name, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("${p.value}", fontWeight = FontWeight.Bold, fontSize = 20.sp)
                            p.appearances?.let { Text("$it apps", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                        }
                    }
                }
                item { SourceLine(f) }
            }
        }
    })
}

// ================================================================= TEAM

@Composable
fun TeamScreen(vm: AppViewModel, id: Int, onBack: () -> Unit) {
    val api = vm.api
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Loaded(id, { api.team(id) }, { tf ->
        val info = tf.data
        val team = info?.team ?: Team(id, "Team #$id", null)
        ProfileScaffold(team.name, onBack) {
            Column(Modifier.fillMaxSize()) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    TeamLogo(team, 62.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(team.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                        Text(info?.country.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    val following = vm.followed.containsKey(id)
                    TextButton(onClick = { vm.toggleFollow(team) }) { Glyph(GlyphKind.STAR, MaterialTheme.colorScheme.primary, 16.dp, filled = following); Spacer(Modifier.width(6.dp)); Text(if (following) "Following" else "Follow") }
                }
                TabChips(listOf("Overview", "Squad", "Fixtures"), tab) { tab = it }
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        0 -> TeamOverview(vm, id, info)
                        1 -> TeamSquad(vm, id)
                        else -> TeamFixtures(vm, id)
                    }
                }
            }
        }
    })
}

@Composable
private fun TeamOverview(vm: AppViewModel, id: Int, info: com.scorely.app.data.TeamInfo?) {
    ScrollBody {
        Panel(Modifier.staggerIn(0)) {
            SectionTitle("Club")
            InfoRow("Founded", info?.founded?.toString())
            InfoRow("Stadium", info?.venue?.name)
            InfoRow("City", info?.venue?.city)
            InfoRow("Capacity", info?.venue?.capacity?.let { "%,d".format(it) })
            Loaded(listOf("coach", id), { vm.api.coach(id) }, { cf ->
                val c = cf.data
                if (c != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Avatar(c.photo, c.name, 36.dp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(c.name, fontWeight = FontWeight.SemiBold)
                            Text("Coach" + (c.nationality?.let { " · $it" } ?: ""), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Text("Coach: not listed by the data source.", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                }
            })
        }
        Loaded(listOf("fx", id), { vm.api.teamFixtures(id, null) }, { f ->
            val done = f.data.filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.kickoffMillis }
            if (done.isEmpty()) {
                EmptyNote("No finished matches found for this season.")
            } else {
                val results = done.map { m ->
                    val mine = if (m.home.id == id) (m.homeScore ?: 0) - (m.awayScore ?: 0) else (m.awayScore ?: 0) - (m.homeScore ?: 0)
                    mine
                }
                val gf = done.sumOf { m -> if (m.home.id == id) m.homeScore ?: 0 else m.awayScore ?: 0 }
                val ga = done.sumOf { m -> if (m.home.id == id) m.awayScore ?: 0 else m.homeScore ?: 0 }
                Panel(Modifier.staggerIn(1)) {
                    SectionTitle("Form (last 5)")
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        results.take(5).reversed().forEach { FormDot(if (it > 0) 'W' else if (it < 0) 'L' else 'D') }
                    }
                    InfoRow("Record", "${results.count { it > 0 }}W ${results.count { it == 0 }}D ${results.count { it < 0 }}L in ${done.size} matches")
                    InfoRow("Goals", "$gf scored, $ga conceded")
                    Text("Computed from this season's finished fixtures across all competitions.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                SourceLine(f)
            }
        })
    }
}

@Composable
private fun TeamSquad(vm: AppViewModel, id: Int) {
    Loaded(listOf("squad", id), { vm.api.squad(id) }, { f ->
        if (f.data.isEmpty()) {
            EmptyNote("Squad not available from the data source.")
        } else {
            val order = listOf("Goalkeeper", "Defender", "Midfielder", "Attacker")
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                (order + f.data.map { it.position }.filter { it !in order }.distinct()).forEach { pos ->
                    val group = f.data.filter { it.position == pos }
                    if (group.isNotEmpty()) {
                        item { Text(if (pos.isBlank()) "Other" else pos + "s", Modifier.padding(top = 8.dp), fontWeight = FontWeight.Bold) }
                        items(group) { p ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).glassBg(RoundedCornerShape(20.dp))
                                    .link { it.player(p.id) }.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Avatar(p.photo, p.name, 38.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(p.name, Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 1)
                                p.age?.let { Text("$it y", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium) }
                                p.number?.let { Text("#$it", Modifier.padding(start = 10.dp), fontWeight = FontWeight.Bold) }
                            }
                        }
                    }
                }
                item { SourceLine(f) }
            }
        }
    })
}

@Composable
private fun TeamFixtures(vm: AppViewModel, id: Int) {
    Loaded(listOf("fx", id), { vm.api.teamFixtures(id, null) }, { f ->
        val up = f.data.filter { it.status == MatchStatus.SCHEDULED }.take(10)
        val done = f.data.filter { it.status == MatchStatus.FINISHED }.sortedByDescending { it.kickoffMillis }.take(15)
        if (up.isEmpty() && done.isEmpty()) {
            EmptyNote("No fixtures found for this season.")
        } else {
            LazyColumn(contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (up.isNotEmpty()) item { SectionTitle("Upcoming") }
                items(up) { MatchLine(it, id) }
                if (done.isNotEmpty()) item { SectionTitle("Recent results") }
                items(done) { MatchLine(it, id) }
                item { SourceLine(f) }
            }
        }
    })
}

// ================================================================= PLAYER

@Composable
fun PlayerScreen(vm: AppViewModel, id: Int, onBack: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    Loaded(id, {
        var f = vm.api.player(id, null)
        var tries = 0
        while ((f.data == null || f.data!!.stats.isEmpty()) && tries < 2) {
            tries++
            f = vm.api.player(id, (f.season ?: vm.api.defaultSeason()) - 1)
        }
        f
    }, { pf ->
        val p = pf.data
        ProfileScaffold(p?.name ?: "Player", onBack) {
            if (p == null) {
                EmptyNote("The data source has no profile for this player in the available season.")
            } else {
                Column(Modifier.fillMaxSize()) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.photo, p.name, 70.dp)
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(p.name, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                            val main = p.stats.firstOrNull()
                            if (main != null) Row(Modifier.link { it.team(main.team.id) }, verticalAlignment = Alignment.CenterVertically) {
                                TeamLogo(main.team, 18.dp); Spacer(Modifier.width(6.dp))
                                Text(main.team.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    TabChips(listOf("Overview", "Transfers", "Injuries"), tab) { tab = it }
                    Box(Modifier.weight(1f)) {
                        when (tab) {
                            0 -> PlayerOverview(p, pf)
                            1 -> PlayerTransfers(vm, id)
                            else -> PlayerInjuries(vm, id, pf.season)
                        }
                    }
                }
            }
        }
    })
}

@Composable
private fun PlayerOverview(p: com.scorely.app.data.PlayerProfile, pf: com.scorely.app.data.Fetched<*>) {
    ScrollBody {
        Panel(Modifier.staggerIn(0)) {
            SectionTitle("Personal info")
            InfoRow("Full name", listOfNotNull(p.firstName, p.lastName).joinToString(" "))
            InfoRow("Age", p.age?.toString())
            InfoRow("Born", listOfNotNull(p.birthDate, p.birthPlace, p.birthCountry).joinToString(", "))
            InfoRow("Nationality", p.nationality)
            InfoRow("Height", p.height)
            InfoRow("Position", p.stats.firstOrNull()?.position)
            if (p.injured) Text("Listed as currently injured by the data source.", color = Color(0xFFF59E0B), style = MaterialTheme.typography.bodySmall)
        }
        val played = p.stats.filter { (it.appearances ?: 0) > 0 }
        if (played.isEmpty()) {
            EmptyNote("No appearances recorded this season.")
        } else {
            Panel(Modifier.staggerIn(1)) {
                SectionTitle("Goals & assists by competition")
                val max = played.maxOf { maxOf(it.goals ?: 0, it.assists ?: 0, 1) }
                played.forEach { s ->
                    Text(s.league, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Bar("Goals", s.goals ?: 0, max, Color(0xFF22C55E))
                    Bar("Assists", s.assists ?: 0, max, Color(0xFF3B82F6))
                }
            }
            played.forEach { StatCard(it) }
        }
        Text(
            "Market value and wages aren't provided by API-Sports, so they aren't shown.",
            style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SourceLine(pf)
    }
}

@Composable
private fun Bar(label: String, v: Int, max: Int, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.width(56.dp), style = MaterialTheme.typography.labelSmall)
        var go by remember { mutableStateOf(false) }
        LaunchedEffect(Unit) { go = true }
        val frac by androidx.compose.animation.core.animateFloatAsState(
            if (go) (v.toFloat() / max).coerceIn(0f, 1f) else 0f,
            androidx.compose.animation.core.tween(800, easing = androidx.compose.animation.core.FastOutSlowInEasing), label = "bar",
        )
        Box(Modifier.weight(1f).height(10.dp).clip(RoundedCornerShape(5.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.1f))) {
            Box(Modifier.fillMaxWidth(frac).height(10.dp).clip(RoundedCornerShape(5.dp)).background(color))
        }
        Text("$v", Modifier.width(30.dp).padding(start = 6.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun StatCard(s: PlayerSeasonStat) {
    Panel {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeagueLogo(s.leagueLogo, 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(s.league, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
            s.rating?.let { Text("%.2f".format(it), fontWeight = FontWeight.Bold, color = Color(0xFF22C55E)) }
        }
        InfoRow("Club", s.team.name)
        InfoRow("Appearances", s.appearances?.toString())
        InfoRow("Minutes", s.minutes?.toString())
        InfoRow("Goals", s.goals?.toString())
        InfoRow("Assists", s.assists?.toString())
        InfoRow("Shots", s.shots?.toString())
        InfoRow("Passes", s.passes?.toString())
        InfoRow("Cards", if (s.yellow != null || s.red != null) "${s.yellow ?: 0} yellow, ${s.red ?: 0} red" else null)
    }
}

@Composable
private fun PlayerTransfers(vm: AppViewModel, id: Int) {
    Loaded(listOf("tr", id), { vm.api.transfers(id) }, { f ->
        ScrollBody {
            if (f.data.isEmpty()) EmptyNote("No transfers recorded by the data source.")
            f.data.forEach { t ->
                Panel {
                    Text(t.date, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        t.from?.let { TeamLogo(it, 22.dp); Spacer(Modifier.width(6.dp)); Text(it.name, Modifier.link { n -> n.team(it.id) }) }
                        Spacer(Modifier.width(6.dp)); Glyph(GlyphKind.ARROW, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp); Spacer(Modifier.width(6.dp))
                        t.to?.let { TeamLogo(it, 22.dp); Spacer(Modifier.width(6.dp)); Text(it.name, Modifier.link { n -> n.team(it.id) }) }
                    }
                    Text(t.type ?: "Fee not disclosed", fontWeight = FontWeight.SemiBold)
                }
            }
            Text("Fees are shown exactly as reported by the data source.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            SourceLine(f)
        }
    })
}

@Composable
private fun PlayerInjuries(vm: AppViewModel, id: Int, season: Int?) {
    Loaded(listOf("inj", id, season), { vm.api.injuries(id, season) }, { f ->
        ScrollBody {
            if (f.data.isEmpty()) EmptyNote("No injuries recorded for this season.")
            f.data.forEach { i ->
                Panel {
                    Text(i.type.ifBlank { "Injury" }, fontWeight = FontWeight.Bold)
                    InfoRow("Reason", i.reason)
                    InfoRow("Date", i.date)
                    InfoRow("Club", i.team)
                }
            }
            SourceLine(f)
        }
    })
}

// ================================================================= SEARCH

@Composable
fun SearchScreen(vm: AppViewModel) {
    val nav = LocalNav.current
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableIntStateOf(0) }
    var history by remember { mutableStateOf(vm.prefs.searchHistory) }
    LaunchedEffect(query) {
        delay(600)
        submitted = if (query.trim().length >= 3) query.trim() else ""
        if (submitted.isNotEmpty()) {
            history = (listOf(submitted) + history.filter { !it.equals(submitted, true) }).take(8)
            vm.prefs.searchHistory = history
        }
    }
    Column(Modifier.fillMaxSize()) {
        Text("Search", Modifier.padding(start = 20.dp, top = 14.dp), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.headlineSmall)
        OutlinedTextField(
            query, { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Players, teams, leagues") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = RoundedCornerShape(50),
            trailingIcon = if (query.isNotEmpty()) ({ Box(Modifier.pressClickable { query = "" }.padding(12.dp)) { Glyph(GlyphKind.CLOSE, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp) } }) else null,
        )
        if (submitted.isEmpty()) {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (query.isNotEmpty()) Text("Type at least 3 characters.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (history.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Recent")
                        Spacer(Modifier.weight(1f))
                        TextButton({ history = emptyList(); vm.prefs.searchHistory = emptyList() }) { Text("Clear") }
                    }
                    history.forEach { h ->
                        Text(h, Modifier.fillMaxWidth().pressClickable { query = h }.padding(vertical = 8.dp))
                    }
                }
                if (vm.api.hasKey) PopularSections(vm)
                SectionTitle("Top leagues")
                TopLeagues()
                Spacer(Modifier.height(90.dp))
            }
        } else {
            TabChips(listOf("All", "Teams", "Players", "Leagues"), filter) { filter = it }
            Loaded(submitted, { vm.api.search(submitted) }, { f ->
                val r = f.data
                val empty = r.teams.isEmpty() && r.players.isEmpty() && r.leagues.isEmpty()
                if (empty) {
                    EmptyNote("Nothing found for \"$submitted\".")
                } else {
                    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 100.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        if ((filter == 0 || filter == 1) && r.teams.isNotEmpty()) {
                            item { SectionTitle("Teams") }
                            items(r.teams.take(if (filter == 0) 5 else 30)) { h ->
                                HitRow({ nav?.team?.invoke(h.team.id) }, h.team.name, h.country) { TeamLogo(h.team, 34.dp) }
                            }
                        }
                        if ((filter == 0 || filter == 2) && r.players.isNotEmpty()) {
                            item { SectionTitle("Players") }
                            items(r.players.take(if (filter == 0) 6 else 30)) { h ->
                                HitRow({ nav?.player?.invoke(h.id) }, h.name, listOfNotNull(h.nationality, h.age?.let { "$it y" }).joinToString(" · ")) { Avatar(h.photo, h.name, 34.dp) }
                            }
                        }
                        if ((filter == 0 || filter == 3) && r.leagues.isNotEmpty()) {
                            item { SectionTitle("Leagues") }
                            items(r.leagues.take(if (filter == 0) 5 else 30)) { h ->
                                HitRow({ nav?.league?.invoke(h.id) }, h.name, h.country) { LeagueLogo(h.logo, 34.dp) }
                            }
                        }
                        item { SourceLine(f) }
                    }
                }
            })
        }
    }
}

@Composable
private fun HitRow(onClick: () -> Unit, title: String, sub: String?, icon: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).glassBg(RoundedCornerShape(20.dp)).pressClickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!sub.isNullOrBlank()) Text(sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun SearchIcon(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val stroke = 2.2.dp.toPx()
        drawCircle(color, radius = w * 0.3f, center = Offset(w * 0.43f, w * 0.43f), style = Stroke(stroke))
        drawLine(color, Offset(w * 0.66f, w * 0.66f), Offset(w * 0.9f, w * 0.9f), stroke, StrokeCap.Round)
    }
}

@Composable
fun TopLeagues() {
    val nav = LocalNav.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ApiFootballProvider.LEAGUES.forEach { l ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).glassBg(RoundedCornerShape(20.dp))
                    .pressClickable { nav?.league?.invoke(l.id) }.padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LeagueLogo("https://media.api-sports.io/football/leagues/${l.id}.png", 28.dp)
                Spacer(Modifier.width(12.dp))
                Text(l.name, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
fun FootballLeaguesTab() {
    androidx.compose.foundation.rememberScrollState().let { st ->
        Column(Modifier.fillMaxSize().verticalScroll(st).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Top leagues")
            TopLeagues()
            Spacer(Modifier.height(90.dp))
        }
    }
}

@Composable
private fun PopularSections(vm: AppViewModel) {
    val nav = LocalNav.current
    Loaded("popular", { vm.api.popular() }, { f ->
        if (f.data.teams.isNotEmpty()) {
            SectionTitle("Popular teams")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                f.data.teams.distinctBy { it.id }.forEach { t ->
                    Column(Modifier.width(72.dp).pressClickable { nav?.team?.invoke(t.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        TeamLogo(t, 52.dp)
                        Text(t.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (f.data.players.isNotEmpty()) {
            SectionTitle("Popular players")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                f.data.players.distinctBy { it.id }.forEach { p ->
                    Column(Modifier.width(72.dp).pressClickable { nav?.player?.invoke(p.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Avatar(p.photo, p.name, 56.dp)
                        Text(p.name.substringAfterLast(' '), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        SourceLine(f)
    })
}
