package com.scorely.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scorely.app.data.Odds
import com.scorely.app.AppViewModel
import com.scorely.app.R
import com.scorely.app.data.Match
import com.scorely.app.data.MatchStatus
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ScoresScreen(vm: AppViewModel, onOpen: (Match) -> Unit) {
    var filter by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(vm.date, vm.sport) {
        vm.loadMatches(false)
        while (true) {
            delay(60_000)
            if (vm.matches.any { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }) vm.loadMatches(true)
        }
    }

    val shown = vm.matches.filter { m ->
        when (filter) {
            1 -> m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
            2 -> vm.followed.containsKey(m.home.id) || vm.followed.containsKey(m.away.id)
            else -> true
        }
    }

    Column(Modifier.fillMaxSize()) {
        DateStrip(vm.date) { vm.selectDate(it) }
        Row(
            Modifier.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(filter == 0, { filter = 0 }, { Text("All") })
            FilterChip(filter == 1, { filter = 1 }, { Text("Live") })
            FilterChip(filter == 2, { filter = 2 }, { Text("Following") })
        }
        vm.note?.let { n ->
            Text(
                n,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
            )
        }
        when {
            vm.loading && vm.matches.isEmpty() ->
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            vm.error != null && vm.matches.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text(vm.error ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            shown.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text("No matches here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            else -> LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                shown.groupBy { it.leagueId }.forEach { (leagueId, list) ->
                    item(key = "league$leagueId") { LeagueCard(list, onOpen) }
                }
            }
        }
    }
}

@Composable
fun AppHeader(liveCount: Int, unread: Int, onBell: () -> Unit, onPalette: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.ic_logo), contentDescription = "Scored", modifier = Modifier.size(34.dp))
        Spacer(Modifier.width(10.dp))
        Text("Scored", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (liveCount > 0) {
            Row(
                Modifier.clip(RoundedCornerShape(50)).background(LiveRed.copy(alpha = 0.18f)).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                LiveDot()
                Spacer(Modifier.width(6.dp))
                Text("$liveCount live", color = LiveRed, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelMedium)
            }
        }
        Box(Modifier.pressClickable(onClick = onBell).padding(start = 12.dp, top = 4.dp, bottom = 4.dp)) {
            Glyph(GlyphKind.BELL, MaterialTheme.colorScheme.onBackground, 24.dp)
            if (unread > 0) Box(Modifier.size(9.dp).clip(CircleShape).background(LiveRed).align(Alignment.TopEnd))
        }
        Box(Modifier.pressClickable(onClick = onPalette).padding(start = 14.dp, top = 4.dp, bottom = 4.dp)) { Glyph(GlyphKind.DROP, MaterialTheme.colorScheme.onBackground, 24.dp) }
    }
}

@Composable
private fun DateStrip(selected: LocalDate, onChange: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val days = (-7..7).map { today.plusDays(it.toLong()) }
    val state = rememberLazyListState(initialFirstVisibleItemIndex = 4)
    LazyRow(
        state = state,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(days) { d ->
            val sel = d == selected
            Column(
                Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .pressClickable { onChange(d) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .width(34.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (d == today) "Today" else d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(
                    d.dayOfMonth.toString(),
                    fontWeight = FontWeight.Bold,
                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

@Composable
private fun LeagueCard(list: List<Match>, onOpen: (Match) -> Unit) {
    val liveCount = list.count { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .glassBg(RoundedCornerShape(24.dp)),
    ) {
        Row(
            Modifier.fillMaxWidth().link { it.league(list.first().leagueId) }.padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LeagueLogo(list.first().leagueLogo, 26.dp)
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(list.first().league, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
                if (list.first().country.isNotBlank()) {
                    Text(
                        list.first().country,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (liveCount > 0) {
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(LiveRed.copy(alpha = 0.16f))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveDot()
                    Spacer(Modifier.width(6.dp))
                    Text("$liveCount LIVE", color = LiveRed, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Text(
                    "${list.size} MATCH${if (list.size == 1) "" else "ES"}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
        list.forEach { m ->
            HorizontalDivider(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.8f),
                thickness = 1.dp,
            )
            MatchRow(m) { onOpen(m) }
        }
    }
}

fun statusLabel(m: Match): String = when (m.status) {
    MatchStatus.LIVE -> m.liveLabel ?: "${m.minute ?: ""}'"
    MatchStatus.HALFTIME -> "HT"
    MatchStatus.FINISHED -> "FT"
    MatchStatus.SCHEDULED -> Instant.ofEpochMilli(m.kickoffMillis)
        .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
}

@Composable
fun LiveDot() {
    val t = rememberInfiniteTransition(label = "live")
    val a by t.animateFloat(0.25f, 1f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "pulse")
    Box(Modifier.size(8.dp).alpha(a).clip(CircleShape).background(LiveRed))
}

@Composable
fun MatchRow(m: Match, onClick: () -> Unit) {
    val live = m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
    val scoreColor = if (live) LiveRed else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier
            .fillMaxWidth()
            .pressClickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            Modifier.width(58.dp),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.Center,
        ) {
            if (live) {
                LiveDot()
                Spacer(Modifier.height(4.dp))
            }
            Text(
                statusLabel(m),
                color = if (live) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = if (live) FontWeight.Bold else FontWeight.Medium,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 2,
            )
        }
        Column(
            Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(11.dp),
        ) {
            Row(Modifier.link { it.team(m.home.id) }, verticalAlignment = Alignment.CenterVertically) {
                TeamLogo(m.home, 27.dp)
                Spacer(Modifier.width(11.dp))
                Text(
                    m.home.name,
                    maxLines = 1,
                    fontWeight = if ((m.homeScore ?: -1) > (m.awayScore ?: -1)) FontWeight.Bold else FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Row(Modifier.link { it.team(m.away.id) }, verticalAlignment = Alignment.CenterVertically) {
                TeamLogo(m.away, 27.dp)
                Spacer(Modifier.width(11.dp))
                Text(
                    m.away.name,
                    maxLines = 1,
                    fontWeight = if ((m.awayScore ?: -1) > (m.homeScore ?: -1)) FontWeight.Bold else FontWeight.Medium,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            m.odds?.let { if (m.status != MatchStatus.FINISHED) OddsChips(it) }
        }
        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Text(m.homeScore?.toString() ?: "–", fontWeight = FontWeight.Bold, color = scoreColor, style = MaterialTheme.typography.titleMedium)
            Text(m.awayScore?.toString() ?: "–", fontWeight = FontWeight.Bold, color = scoreColor, style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun OddsChips(o: Odds) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        o.home?.let { OddChip("1", it) }
        o.draw?.let { OddChip("X", it) }
        o.away?.let { OddChip("2", it) }
    }
}

@Composable
private fun OddChip(label: String, v: Double) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Text("%.2f".format(v), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
    }
}
