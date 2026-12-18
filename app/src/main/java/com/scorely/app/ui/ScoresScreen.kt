package com.scorely.app.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scorely.app.AppViewModel
import com.scorely.app.data.Match
import com.scorely.app.data.MatchStatus
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun ScoresScreen(vm: AppViewModel, onOpen: (Int) -> Unit) {
    var filter by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(vm.date) {
        vm.loadMatches(false)
        while (true) {
            delay(30_000)
            vm.loadMatches(true)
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
        DateBar(vm.date) { vm.selectDate(it) }
        Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(filter == 0, { filter = 0 }, { Text("All") })
            FilterChip(filter == 1, { filter = 1 }, { Text("Live") })
            FilterChip(filter == 2, { filter = 2 }, { Text("Following") })
        }
        if (vm.demo) {
            Text(
                "Demo data — add an API key in Settings for real matches",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
        }
        when {
            vm.loading && vm.matches.isEmpty() ->
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            vm.error != null && vm.matches.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text(vm.error ?: "", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            shown.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
                    Text("No matches here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            else -> LazyColumn(Modifier.fillMaxSize()) {
                shown.groupBy { it.leagueId }.forEach { (leagueId, list) ->
                    item(key = "league$leagueId") {
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                        ) {
                            Text(list.first().league, fontWeight = FontWeight.Bold)
                            if (list.first().country.isNotBlank()) {
                                Text(
                                    list.first().country,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    items(list, key = { it.id }) { m ->
                        MatchRow(m) { onOpen(m.id) }
                        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                    }
                }
            }
        }
    }
}

@Composable
private fun DateBar(date: LocalDate, onChange: (LocalDate) -> Unit) {
    val today = LocalDate.now()
    val label = when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        today.plusDays(1) -> "Tomorrow"
        else -> date.format(DateTimeFormatter.ofPattern("EEE d MMM"))
    }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        TextButton(onClick = { onChange(date.minusDays(1)) }) { Text("‹") }
        TextButton(onClick = { onChange(today) }) { Text(label, fontWeight = FontWeight.Bold) }
        TextButton(onClick = { onChange(date.plusDays(1)) }) { Text("›") }
    }
}

fun statusLabel(m: Match): String = when (m.status) {
    MatchStatus.LIVE -> "${m.minute ?: ""}'"
    MatchStatus.HALFTIME -> "HT"
    MatchStatus.FINISHED -> "FT"
    MatchStatus.SCHEDULED -> Instant.ofEpochMilli(m.kickoffMillis)
        .atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm"))
}

@Composable
private fun MatchRow(m: Match, onClick: () -> Unit) {
    val live = m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            statusLabel(m),
            modifier = Modifier.width(52.dp),
            color = if (live) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = if (live) FontWeight.Bold else FontWeight.Normal,
        )
        Column(Modifier.weight(1f)) {
            Text(m.home.name)
            Spacer(Modifier.height(6.dp))
            Text(m.away.name)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(m.homeScore?.toString() ?: "–", fontWeight = FontWeight.Bold, color = if (live) LiveRed else MaterialTheme.colorScheme.onSurface)
            Spacer(Modifier.height(6.dp))
            Text(m.awayScore?.toString() ?: "–", fontWeight = FontWeight.Bold, color = if (live) LiveRed else MaterialTheme.colorScheme.onSurface)
        }
    }
}
