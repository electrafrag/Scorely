package com.scorely.app.ui

import android.Manifest
import android.os.Build
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.scorely.app.AppViewModel

@Composable
fun StandingsScreen(vm: AppViewModel) {
    var selected by remember { mutableStateOf(vm.leagues.first()) }
    LaunchedEffect(selected, vm.demo) {
        if (selected !in vm.leagues) selected = vm.leagues.first()
        vm.loadStandings(selected)
    }
    Column(Modifier.fillMaxSize()) {
        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(vm.leagues) { l ->
                FilterChip(selected = l == selected, onClick = { selected = l }, label = { Text(l.name) })
            }
        }
        when {
            vm.standingsLoading && vm.standings.isEmpty() ->
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            vm.standingsError != null && vm.standings.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text(vm.standingsError ?: "") }
            vm.standings.isEmpty() ->
                Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) { Text("No table available.") }
            else -> {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                    Text("#", Modifier.width(28.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Team", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    listOf("P", "W", "D", "L", "GD", "Pts").forEach {
                        Text(it, Modifier.width(34.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider()
                LazyColumn(Modifier.fillMaxSize()) {
                    items(vm.standings, key = { it.team.id }) { r ->
                        val bar = when {
                            r.rank <= 4 -> Color(0xFF22C55E)
                            r.rank > vm.standings.size - 3 -> Color(0xFFEF4444)
                            else -> Color.Transparent
                        }
                        Row(Modifier.fillMaxWidth().padding(end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.width(4.dp).height(40.dp).background(bar))
                            Text("${r.rank}", Modifier.width(32.dp).padding(start = 12.dp))
                            Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                TeamLogo(r.team, 22.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(r.team.name, maxLines = 1)
                            }
                            listOf(r.played, r.won, r.drawn, r.lost, r.gd).forEach { Text("$it", Modifier.width(34.dp)) }
                            Text("${r.points}", Modifier.width(34.dp), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FollowingScreen(vm: AppViewModel) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Following", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        if (vm.followed.isEmpty()) {
            Text(
                "Open a match and tap ☆ Follow under a team. Followed teams get goal notifications " +
                    "(enable them in Settings) and show up under the Following filter on Scores.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp),
            )
        } else {
            LazyColumn(Modifier.padding(top = 8.dp)) {
                items(vm.followed.entries.toList(), key = { it.key }) { e ->
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Row(Modifier.weight(1f).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                            TeamLogo(e.value, 34.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(e.value.name, fontWeight = FontWeight.SemiBold)
                        }
                        TextButton(onClick = { vm.toggleFollow(e.value) }) { Text("Remove") }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.surfaceVariant)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: AppViewModel) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(vm.prefs.apiKey) }
    var demo by remember { mutableStateOf(vm.prefs.forceDemo) }
    var notif by remember { mutableStateOf(vm.prefs.notifications) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> notif = granted }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        Text(
            if (vm.demo) "Currently using demo data." else "Currently using live data from API-Football.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = key,
            onValueChange = { key = it },
            label = { Text("API-Football key") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Always use demo data", Modifier.weight(1f))
            Switch(checked = demo, onCheckedChange = { demo = it })
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Goal notifications for followed teams", Modifier.weight(1f))
            Switch(
                checked = notif,
                onCheckedChange = { on ->
                    if (on && Build.VERSION.SDK_INT >= 33 &&
                        ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                    ) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else notif = on
                },
            )
        }
        Button(onClick = { vm.saveSettings(key, demo, notif) }) { Text("Save") }
        Text(
            "Get a key at api-football.com (free tier available). Live ball position and shot maps need " +
                "data the API doesn't provide, so those views are fully populated in demo mode only.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
