package com.scorely.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scorely.app.ui.FollowingScreen
import com.scorely.app.ui.MatchScreen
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
        composable("home") { HomeScreen(vm) { nav.navigate("match/$it") } }
        composable(
            "match/{id}",
            arguments = listOf(navArgument("id") { type = NavType.IntType }),
        ) { entry ->
            MatchScreen(vm, entry.arguments!!.getInt("id")) { nav.popBackStack() }
        }
    }
}

@Composable
private fun HomeScreen(vm: AppViewModel, onOpenMatch: (Int) -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val items = listOf("⚽" to "Scores", "🏆" to "Tables", "★" to "Following", "⚙" to "Settings")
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
        Box(Modifier.padding(inner)) {
            when (tab) {
                0 -> ScoresScreen(vm, onOpenMatch)
                1 -> StandingsScreen(vm)
                2 -> FollowingScreen(vm)
                else -> SettingsScreen(vm)
            }
        }
    }
}
