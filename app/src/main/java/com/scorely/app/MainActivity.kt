package com.scorely.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scorely.app.data.Match
import com.scorely.app.data.MatchStatus
import com.scorely.app.data.Sport
import com.scorely.app.ui.AppHeader
import com.scorely.app.ui.FollowingScreen
import com.scorely.app.ui.MatchScreen
import com.scorely.app.ui.RacingOverview
import com.scorely.app.ui.RacingStandings
import com.scorely.app.ui.ScoresScreen
import com.scorely.app.ui.ScorelyTheme
import com.scorely.app.ui.SettingsScreen
import com.scorely.app.ui.StandingsScreen

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ScorelyTheme { App(vm) } }
    }
}

@Composable
private fun App(vm: AppViewModel) {
    val nav = rememberNavController()
    NavHost(nav, startDestination = "home") {
        composable("home") { HomeScreen(vm) { nav.navigate("match/${it.id}") } }
        composable(
            "match/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType }),
        ) { entry ->
            MatchScreen(vm, entry.arguments!!.getInt("id")) { nav.popBackStack() }
        }
    }
}

@Composable
private fun HomeScreen(vm: AppViewModel, onOpenMatch: (Match) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val racing = vm.sport.racing
    val items = listOf(
        (if (racing) "🏁" else "⚽") to (if (racing) "Races" else "Scores"),
        "🏆" to (if (racing) "Standings" else "Tables"),
        "★" to "Following",
        "⚙" to "Settings",
    )
    val liveCount = vm.matches.count { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    Scaffold(
        bottomBar = {
            NavigationBar {
                items.forEachIndexed { i, (icon, label) ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = { Text(icon) },
                        label = { Text(label) },
                    )
                }
            }
        },
    ) { inner ->
        Column(Modifier.padding(inner).fillMaxSize()) {
            if (tab <= 1) {
                AppHeader(if (racing) 0 else liveCount)
                SportPicker(vm)
            }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> if (racing) RacingOverview(vm) else ScoresScreen(vm, onOpenMatch)
                    1 -> if (racing) RacingStandings(vm) else StandingsScreen(vm)
                    2 -> FollowingScreen(vm)
                    else -> SettingsScreen(vm)
                }
            }
        }
    }
}

@Composable
private fun SportPicker(vm: AppViewModel) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(Sport.entries) { s ->
            val sel = s == vm.sport
            Row(
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                    .clickable { vm.selectSport(s) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(s.icon)
                Spacer(Modifier.width(6.dp))
                Text(
                    s.label,
                    fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                    color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}
