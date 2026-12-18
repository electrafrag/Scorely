package com.scorely.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scorely.app.AppViewModel
import com.scorely.app.data.EventType
import com.scorely.app.data.Lineup
import com.scorely.app.data.Match
import com.scorely.app.data.MatchDetail
import com.scorely.app.data.MatchEvent
import com.scorely.app.data.MatchStatus
import com.scorely.app.data.Shot
import com.scorely.app.data.Side
import com.scorely.app.data.Sport
import com.scorely.app.data.Team
import kotlinx.coroutines.delay

@Composable
fun MatchScreen(vm: AppViewModel, id: Int, onBack: () -> Unit) {
    LaunchedEffect(id) {
        vm.openDetail(id)
        while (true) {
            val live = vm.detail?.match?.status == MatchStatus.LIVE
            delay(if (live) 6_000 else 30_000)
            vm.loadDetail(id)
        }
    }
    DisposableEffect(id) { onDispose { vm.closeDetail() } }

    val d = vm.detail
    var tab by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(d?.match?.id) {
        if (d != null && tab == -1) {
            tab = if (d.match.sport == Sport.FOOTBALL && d.match.status != MatchStatus.LIVE) 1 else 0
        }
    }
    var selectedShot by remember { mutableStateOf<Pair<Shot, String>?>(null) }

    Scaffold { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            if (d == null) {
                TextButton(onClick = onBack) { Text("← Back") }
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            } else {
                MatchHeader(d.match, vm.followed, { vm.toggleFollow(it) }, onBack)
                val football = d.match.sport == Sport.FOOTBALL
                val titles = if (football) listOf("Live", "Events", "Shots", "Stats", "Lineups") else listOf("Score", "Stats")
                ScrollableTabRow(selectedTabIndex = tab.coerceIn(0, titles.size - 1), edgePadding = 8.dp) {
                    titles.forEachIndexed { i, t ->
                        Tab(selected = tab.coerceIn(0, titles.size - 1) == i, onClick = { tab = i }, text = { Text(t) })
                    }
                }
                if (football) {
                    when (tab.coerceAtLeast(0)) {
                        0 -> LiveTab(d)
                        1 -> EventsTab(d) { shot, team -> selectedShot = shot to team }
                        2 -> ShotMapTab(d)
                        3 -> StatsTab(d)
                        else -> LineupsTab(d)
                    }
                } else {
                    when (tab.coerceAtLeast(0)) {
                        0 -> ScoreTab(d)
                        else -> StatsTab(d)
                    }
                }
            }
        }
    }

    selectedShot?.let { (shot, team) ->
        AlertDialog(
            onDismissRequest = { selectedShot = null },
            confirmButton = { TextButton(onClick = { selectedShot = null }) { Text("Close") } },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { ShotDetailCard(shot, team) } },
        )
    }
}

@Composable
private fun MatchHeader(m: Match, followed: Map<Int, Team>, onFollow: (Team) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF22335C), MaterialTheme.colorScheme.background)))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("←") }
            LeagueLogo(m.leagueLogo, 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                "${m.league} · ${m.country}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamBlock(m.home, followed.containsKey(m.home.id), { onFollow(m.home) }, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val live = m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
                Text(
                    "${m.homeScore ?: "-"} : ${m.awayScore ?: "-"}",
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (live) LiveRed.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (live) {
                        LiveDot()
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        statusLabel(m),
                        color = if (live) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            TeamBlock(m.away, followed.containsKey(m.away.id), { onFollow(m.away) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TeamBlock(team: Team, isFollowed: Boolean, onFollow: () -> Unit, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamLogo(team, 60.dp)
        Spacer(Modifier.height(8.dp))
        Text(team.name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        TextButton(onClick = onFollow) {
            Text(if (isFollowed) "★ Following" else "☆ Follow", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun LiveTab(d: MatchDetail) {
    val live = d.match.status == MatchStatus.LIVE
    val pitch = d.pitch
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            pitch != null -> {
                LivePitch(d.match, pitch)
                PitchHint("Updates every few seconds while the match is live.")
            }
            live -> PitchHint(
                "Live ball position isn't available from your data provider. " +
                    "Switch to demo data in Settings to preview the live pitch.",
            )
            else -> PitchHint("The live pitch view is shown while a match is being played.")
        }
        d.events.takeLast(3).reversed().forEach { EventRow(d, it, null) }
    }
}

private fun eventIcon(t: EventType) = when (t) {
    EventType.GOAL, EventType.PENALTY_GOAL -> "⚽"
    EventType.OWN_GOAL -> "⚽ (OG)"
    EventType.YELLOW -> "🟨"
    EventType.RED -> "🟥"
    EventType.SUB -> "🔁"
}

@Composable
private fun EventRow(d: MatchDetail, e: MatchEvent, onGoal: ((Shot, String) -> Unit)?) {
    val shot = e.shotId?.let { id -> d.shots.firstOrNull { it.id == id } }
    val home = e.side == Side.HOME
    val team = if (home) d.match.home.name else d.match.away.name
    val tappable = onGoal != null && shot != null
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = tappable) { if (shot != null) onGoal?.invoke(shot, team) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (home) Text("${e.minute}'", Modifier.width(40.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            "${eventIcon(e.type)} ${e.player}" + if (tappable) "  📍" else "",
            Modifier.weight(1f),
            textAlign = if (home) TextAlign.Start else TextAlign.End,
        )
        if (!home) Text("${e.minute}'", Modifier.width(40.dp), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EventsTab(d: MatchDetail, onGoal: (Shot, String) -> Unit) {
    if (d.events.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text("No events yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        if (d.hasShotData) {
            item {
                PitchHint("Tap a goal marked 📍 to see where it was shot from and where it went in.")
            }
        }
        items(d.events.reversed()) { EventRow(d, it, onGoal) }
    }
}

@Composable
private fun StatsTab(d: MatchDetail) {
    if (d.stats.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text("No stats yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        d.stats.forEach { s ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.home, fontWeight = FontWeight.Bold)
                    Text(s.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(s.away, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { s.homeShare },
                    modifier = Modifier.fillMaxWidth(),
                    color = HomeColor,
                    trackColor = AwayColor,
                )
            }
        }
    }
}

@Composable
private fun LineupsTab(d: MatchDetail) {
    if (d.homeLineup == null && d.awayLineup == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text("Lineups aren't available yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Row(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        LineupColumn(d.match.home.name, d.homeLineup, Modifier.weight(1f))
        LineupColumn(d.match.away.name, d.awayLineup, Modifier.weight(1f))
    }
}

@Composable
private fun LineupColumn(name: String, lineup: Lineup?, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(name, fontWeight = FontWeight.Bold)
        if (lineup == null) {
            Text("—", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            if (lineup.formation.isNotBlank()) {
                Text(lineup.formation, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
            }
            lineup.players.forEach { Text("${it.number}  ${it.name}  ${it.pos}", style = MaterialTheme.typography.bodyMedium) }
        }
    }
}

@Composable
private fun ScoreTab(d: MatchDetail) {
    val m = d.match
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (m.periods.isEmpty()) {
            PitchHint("The scoreboard appears when the game starts.")
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f))
                    m.periods.forEach {
                        Text(it.label, Modifier.width(40.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("T", Modifier.width(40.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
                ScoreLine(m.home, m.periods.map { it.home }, m.periods.map { it.away }, m.homeScore)
                ScoreLine(m.away, m.periods.map { it.away }, m.periods.map { it.home }, m.awayScore)
            }
            m.liveLabel?.let { Text(it, color = LiveRed, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ScoreLine(team: Team, cells: List<Int>, other: List<Int>, total: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(team, 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(team.name, maxLines = 1)
        }
        cells.forEachIndexed { i, c ->
            Text(
                "$c",
                Modifier.width(40.dp),
                textAlign = TextAlign.Center,
                fontWeight = if (c > other[i]) FontWeight.Bold else FontWeight.Normal,
                color = if (c > other[i]) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("${total ?: "-"}", Modifier.width(40.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
    }
}
