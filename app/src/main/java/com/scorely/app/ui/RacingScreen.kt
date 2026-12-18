package com.scorely.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scorely.app.AppViewModel
import com.scorely.app.data.DriverStanding
import com.scorely.app.data.RaceResult
import com.scorely.app.data.RaceWeekend
import com.scorely.app.data.ResultRow
import com.scorely.app.data.Sport
import com.scorely.app.data.TeamStanding
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.math.abs

fun teamColor(name: String): Color {
    val n = name.lowercase()
    return when {
        "red bull" in n -> Color(0xFF3671C6)
        "ferrari" in n -> Color(0xFFE8002D)
        "mercedes" in n -> Color(0xFF27F4D2)
        "mclaren" in n -> Color(0xFFFF8000)
        "aston" in n -> Color(0xFF229971)
        "alpine" in n -> Color(0xFF0093CC)
        "williams" in n -> Color(0xFF64C4FF)
        "racing bulls" in n || "alphatauri" in n || n.startsWith("rb") -> Color(0xFF6692FF)
        "haas" in n -> Color(0xFFB6BABD)
        "sauber" in n || "audi" in n || "kick" in n -> Color(0xFF52E252)
        "cadillac" in n -> Color(0xFFAAAAAD)
        "ducati" in n -> Color(0xFFDC0000)
        "aprilia" in n -> Color(0xFF8B5CF6)
        "ktm" in n -> Color(0xFFFF6600)
        "yamaha" in n -> Color(0xFF1D4ED8)
        "honda" in n -> Color(0xFFE60012)
        "gresini" in n -> Color(0xFF38BDF8)
        else -> Color.hsv((abs(n.hashCode()) % 360).toFloat(), 0.55f, 0.8f)
    }
}

private fun accentOf(s: Sport) = if (s == Sport.MOTOGP) Color(0xFFF97316) else Color(0xFFE10600)

private fun fmt(ms: Long): String =
    Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("EEE d MMM · HH:mm"))

private fun pts(p: Float): String = if (p % 1f == 0f) p.toInt().toString() else p.toString()

@Composable
private fun Card(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}

@Composable
private fun Loading() = Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }

@Composable
private fun Message(text: String) = Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
    Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
}

@Composable
fun RacingOverview(vm: AppViewModel) {
    LaunchedEffect(vm.sport) { vm.loadRacing() }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }
    var showAll by remember { mutableStateOf(false) }
    val data = vm.racing
    when {
        data == null && vm.racingLoading -> Loading()
        data == null -> Message(vm.racingError ?: "No race data.")
        else -> LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            vm.racingNote?.let { n ->
                item {
                    Text(n, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            val next = data.calendar.firstOrNull { it.raceMillis + 3 * 3_600_000L > now }
            item {
                if (next != null) NextRaceCard(vm.sport, next, now)
                else Card { Text("${data.season} season complete 🏁", fontWeight = FontWeight.Bold); Text("The new calendar appears here once it's published.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            data.lastResult?.let { lr ->
                if (lr.rows.size >= 3) item { PodiumCard(lr) }
                item { ResultsCard(lr, showAll) { showAll = !showAll } }
            }
            val upcoming = data.calendar.filter { it !== next && it.raceMillis > now }.take(5)
            if (upcoming.isNotEmpty()) item { CalendarCard(upcoming) }
        }
    }
}

@Composable
private fun CountBox(value: Long, label: String) {
    Column(
        Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(value.toString().padStart(2, '0'), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
    }
}

@Composable
private fun NextRaceCard(sport: Sport, r: RaceWeekend, now: Long) {
    val accent = accentOf(sport)
    val remaining = (r.raceMillis - now).coerceAtLeast(0)
    val started = now >= r.raceMillis
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Brush.linearGradient(listOf(accent, accent.copy(alpha = 0.55f), MaterialTheme.colorScheme.surface)))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            if (started) "ROUND ${r.round} · RACE WEEKEND" else "ROUND ${r.round} · NEXT RACE",
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.8f),
            fontWeight = FontWeight.Bold,
        )
        Text(r.name, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color.White)
        Text("${r.circuit} · ${r.location}, ${r.country}", color = Color.White.copy(alpha = 0.85f))
        if (!started) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CountBox(remaining / 86_400_000, "DAYS")
                CountBox(remaining / 3_600_000 % 24, "HRS")
                CountBox(remaining / 60_000 % 60, "MIN")
            }
        }
        HorizontalDivider(color = Color.White.copy(alpha = 0.25f))
        r.sessions.forEach { s ->
            Row(Modifier.alpha(if (s.startMillis < now) 0.5f else 1f)) {
                Text(s.name, Modifier.weight(1f), color = Color.White, fontWeight = FontWeight.SemiBold)
                Text(fmt(s.startMillis), color = Color.White.copy(alpha = 0.9f))
            }
        }
    }
}

@Composable
private fun Badge(code: String, team: String, size: Int = 44) {
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(teamColor(team)),
        contentAlignment = Alignment.Center,
    ) {
        Text(code, color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun PodiumCard(lr: RaceResult) {
    val top = lr.rows.take(3)
    Card {
        Text("Last race · ${lr.race.name}", fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
            listOf(1, 0, 2).forEach { i ->
                val row = top[i]
                Column(Modifier.weight(1f).padding(horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Badge(row.code, row.team)
                    Spacer(Modifier.height(6.dp))
                    Text(row.driver.substringAfterLast(' '), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(row.team, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(if (i == 0) 84.dp else if (i == 1) 62.dp else 46.dp)
                            .clip(RoundedCornerShape(topStart = 10.dp, topEnd = 10.dp))
                            .background(teamColor(row.team).copy(alpha = 0.35f)),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Text("${row.pos}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultsCard(lr: RaceResult, showAll: Boolean, onToggle: () -> Unit) {
    val rows = if (showAll) lr.rows else lr.rows.take(10)
    Card {
        Text("Results", fontWeight = FontWeight.Bold)
        rows.forEach { ResultLine(it) }
        if (lr.rows.size > 10) {
            Text(
                if (showAll) "Show less" else "Show all ${lr.rows.size}",
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onToggle).padding(vertical = 4.dp),
            )
        }
    }
}

@Composable
private fun ResultLine(r: ResultRow) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("${r.pos}", Modifier.width(26.dp), fontWeight = FontWeight.Bold)
        Box(Modifier.width(4.dp).height(30.dp).clip(RoundedCornerShape(2.dp)).background(teamColor(r.team)))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(r.driver, maxLines = 1)
            Text(r.team, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(r.time, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            if (r.points > 0) Text("+${pts(r.points)} pts", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
        }
    }
}

@Composable
private fun CalendarCard(races: List<RaceWeekend>) {
    Card {
        Text("Upcoming", fontWeight = FontWeight.Bold)
        races.forEach { r ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("R${r.round}", Modifier.width(36.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, fontWeight = FontWeight.Bold)
                Column(Modifier.weight(1f)) {
                    Text(r.name, maxLines = 1)
                    Text("${r.location}, ${r.country}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                }
                Text(
                    Instant.ofEpochMilli(r.raceMillis).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM")),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
fun RacingStandings(vm: AppViewModel) {
    LaunchedEffect(vm.sport) { vm.loadRacing() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val data = vm.racing
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(tab == 0, { tab = 0 }, { Text(if (vm.sport == Sport.MOTOGP) "Riders" else "Drivers") })
            FilterChip(tab == 1, { tab = 1 }, { Text("Teams") })
        }
        when {
            data == null && vm.racingLoading -> Loading()
            data == null -> Message(vm.racingError ?: "No standings yet.")
            tab == 0 && data.drivers.isEmpty() || tab == 1 && data.teams.isEmpty() ->
                Message("Standings appear after the first race of the season.")
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                vm.racingNote?.let { n ->
                    item { Text(n, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                if (tab == 0) {
                    items(data.drivers.size) { DriverLine(data.drivers[it]) }
                } else {
                    items(data.teams.size) { TeamLine(data.teams[it]) }
                }
            }
        }
    }
}

@Composable
private fun DriverLine(d: DriverStanding) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${d.pos}", Modifier.width(28.dp), fontWeight = FontWeight.Bold)
        Badge(d.code, d.team, 36)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(d.name, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                d.team + if (d.wins > 0) " · ${d.wins} win${if (d.wins > 1) "s" else ""}" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
        Text(pts(d.points), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun TeamLine(t: TeamStanding) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${t.pos}", Modifier.width(28.dp), fontWeight = FontWeight.Bold)
        Box(Modifier.width(5.dp).height(30.dp).clip(RoundedCornerShape(3.dp)).background(teamColor(t.team)))
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.team, fontWeight = FontWeight.SemiBold, maxLines = 1)
            if (t.wins > 0) Text("${t.wins} win${if (t.wins > 1) "s" else ""}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(pts(t.points), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
    }
}
