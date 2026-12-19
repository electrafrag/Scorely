package com.scorely.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scorely.app.data.Match
import com.scorely.app.data.MatchStatus
import com.scorely.app.ui.AnimatedBackdrop
import com.scorely.app.ui.AppHeader
import com.scorely.app.ui.NewsScreen
import com.scorely.app.ui.PaletteDialog
import com.scorely.app.ui.StoriesRow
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
    Box(Modifier.fillMaxSize()) {
        AnimatedBackdrop(vm.backdropColors)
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
}

@Composable
private fun HomeScreen(vm: AppViewModel, onOpenMatch: (Match) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var showPalette by remember { mutableStateOf(false) }
    val racing = vm.sport.racing
    val icons = listOf(if (racing) "🏁" else "⚽", "📊", "📰", "⭐", "⚙")
    val liveCount = vm.matches.count { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            NavigationBar(containerColor = Color.Black.copy(alpha = 0.5f)) {
                icons.forEachIndexed { i, icon ->
                    NavigationBarItem(
                        selected = tab == i,
                        onClick = { tab = i },
                        icon = {
                            Text(
                                icon,
                                fontSize = if (tab == i) 26.sp else 22.sp,
                                modifier = Modifier.alpha(if (tab == i) 1f else 0.55f),
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(indicatorColor = Color.Transparent),
                    )
                }
            }
        },
    ) { inner ->
        Column(Modifier.padding(inner).fillMaxSize()) {
            if (tab <= 2) {
                AppHeader(if (racing) 0 else liveCount) { showPalette = true }
                StoriesRow(vm.sport, vm.backdropColors) { vm.selectSport(it) }
            }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> if (racing) RacingOverview(vm) else ScoresScreen(vm, onOpenMatch)
                    1 -> if (racing) RacingStandings(vm) else StandingsScreen(vm)
                    2 -> NewsScreen(vm)
                    3 -> FollowingScreen(vm)
                    else -> SettingsScreen(vm)
                }
            }
        }
    }
    if (showPalette) {
        PaletteDialog(vm.paletteIndex, vm.hue, { vm.setPalette(it) }, { vm.updateHue(it) }) { showPalette = false }
    }
}
