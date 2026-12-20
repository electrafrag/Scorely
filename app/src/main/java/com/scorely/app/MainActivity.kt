package com.scorely.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import com.scorely.app.ui.TabChips
import com.scorely.app.ui.UpdateDialog
import com.scorely.app.ui.ProfileTab
import com.scorely.app.ui.ProfileScaffold
import com.scorely.app.ui.OnboardingScreen
import com.scorely.app.ui.NotificationsScreen
import com.scorely.app.ui.HomeFeed
import com.scorely.app.ui.AppBackgroundLight
import com.scorely.app.ui.AppBackgroundDark
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.scorely.app.data.Match
import com.scorely.app.data.MatchStatus
import com.scorely.app.ui.AnimatedBackdrop
import com.scorely.app.ui.LeagueScreen
import com.scorely.app.ui.LocalLinksOn
import com.scorely.app.ui.LocalNav
import com.scorely.app.ui.Nav
import com.scorely.app.ui.PlayerScreen
import com.scorely.app.ui.SearchIcon
import com.scorely.app.ui.SearchScreen
import com.scorely.app.ui.TeamScreen
import com.scorely.app.ui.AppHeader
import com.scorely.app.ui.FollowingScreen
import com.scorely.app.ui.MatchScreen
import com.scorely.app.ui.NewsScreen
import com.scorely.app.ui.PaletteDialog
import com.scorely.app.ui.RacingOverview
import com.scorely.app.ui.RacingStandings
import com.scorely.app.ui.ScoresScreen
import com.scorely.app.ui.ScorelyTheme
import com.scorely.app.ui.SettingsScreen
import com.scorely.app.ui.SportChips
import com.scorely.app.ui.StandingsScreen

class MainActivity : ComponentActivity() {
    private val vm: AppViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { ScorelyTheme(vm.darkTheme) { App(vm) } }
    }
}

@Composable
private fun App(vm: AppViewModel) {
    val nav = rememberNavController()
    val links = remember(nav) {
        Nav(
            league = { nav.navigate("league/$it") }, team = { nav.navigate("team/$it") },
            player = { nav.navigate("player/$it") }, match = { nav.navigate("match/$it") },
        )
    }
    androidx.compose.runtime.LaunchedEffect(vm.onboarded) { if (vm.onboarded) vm.checkUpdate(false) }
    CompositionLocalProvider(LocalNav provides links, LocalLinksOn provides vm.profilesEnabled) {
    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = if (vm.darkTheme) AppBackgroundDark else AppBackgroundLight, contentColor = MaterialTheme.colorScheme.onBackground) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(380.dp)) {
            AnimatedBackdrop(vm.backdropColors, vm.darkTheme)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, if (vm.darkTheme) AppBackgroundDark else AppBackgroundLight))))
        }
        vm.update?.let { u -> UpdateDialog(vm, u) }
        if (!vm.onboarded) {
            OnboardingScreen(vm)
        } else NavHost(nav, startDestination = "home") {
            composable("home") { HomeScreen(vm, { nav.navigate("match/${it.id}") }, { nav.navigate("notifications") }, { nav.navigate("settings") }) }
            composable("notifications") { NotificationsScreen(vm) { nav.popBackStack() } }
            composable("settings") { ProfileScaffold("API keys & data sources", { nav.popBackStack() }) { SettingsScreen(vm) } }
            composable("league/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                LeagueScreen(vm, e.arguments!!.getInt("id")) { nav.popBackStack() }
            }
            composable("team/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                TeamScreen(vm, e.arguments!!.getInt("id")) { nav.popBackStack() }
            }
            composable("player/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { e ->
                PlayerScreen(vm, e.arguments!!.getInt("id")) { nav.popBackStack() }
            }
            composable(
                "match/{id}",
                arguments = listOf(navArgument("id") { type = NavType.IntType }),
            ) { entry ->
                MatchScreen(vm, entry.arguments!!.getInt("id")) { nav.popBackStack() }
            }
        }
    }
    }
    }
}

@Composable
private fun HomeScreen(vm: AppViewModel, onOpenMatch: (Match) -> Unit, onNotifications: () -> Unit, onSettings: () -> Unit) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var scoresMode by rememberSaveable { mutableIntStateOf(0) }
    var showPalette by remember { mutableStateOf(false) }
    val racing = vm.sport.racing
    val liveCount = vm.matches.count { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = { FloatingBar(tab) { tab = it } },
    ) { inner ->
        Column(Modifier.padding(inner).fillMaxSize()) {
            if (tab != 2 && tab != 4) {
                AppHeader(if (racing) 0 else liveCount, vm.unread, onNotifications) { showPalette = true }
            }
            if (tab == 1 || tab == 3) SportChips(vm.sport) { vm.selectSport(it) }
            if (tab == 1) TabChips(listOf("Matches", "Tables"), scoresMode) { scoresMode = it }
            Box(Modifier.weight(1f)) {
                when (tab) {
                    0 -> HomeFeed(vm, onOpenMatch)
                    1 -> if (scoresMode == 0) {
                        if (racing) RacingOverview(vm) else ScoresScreen(vm, onOpenMatch)
                    } else {
                        if (racing) RacingStandings(vm)
                        else if (vm.sport == com.scorely.app.data.Sport.FOOTBALL && vm.api.hasKey) com.scorely.app.ui.FootballLeaguesTab()
                        else StandingsScreen(vm)
                    }
                    2 -> SearchScreen(vm)
                    3 -> NewsScreen(vm)
                    else -> ProfileTab(vm, onNotifications, onSettings) { showPalette = true }
                }
            }
        }
    }
    if (showPalette) {
        PaletteDialog(vm.paletteIndex, vm.hue, { vm.setPalette(it) }, { vm.updateHue(it) }) { showPalette = false }
    }
}

/** Floating pill bar with a highlighted selected tab. */
@Composable
private fun FloatingBar(selected: Int, onSelect: (Int) -> Unit) {
    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp)) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(Color(0xFF16181D).copy(alpha = 0.94f))
                .padding(6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            repeat(5) { i ->
                val sel = i == selected
                Box(
                    Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(if (sel) Color.White.copy(alpha = 0.16f) else Color.Transparent)
                        .clickable { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) {
                    val tint = if (sel) Color.White else Color.White.copy(alpha = 0.7f)
                    when (i) {
                        0 -> Icon(if (sel) Icons.Filled.Home else Icons.Outlined.Home, "Home", tint = tint)
                        1 -> BarsIcon(sel, tint)
                        2 -> SearchIcon(tint)
                        3 -> NewsIcon(sel, tint)
                        else -> PersonIcon(sel, tint)
                    }
                }
            }
        }
    }
}

@Composable
private fun BarsIcon(selected: Boolean, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val bw = w * 0.22f
        val stroke = 2.dp.toPx()
        listOf(0.5f, 0.9f, 0.7f).forEachIndexed { i, f ->
            val x = w * (0.1f + i * 0.31f)
            val top = h * (1f - f)
            if (selected) {
                drawRoundRect(color, Offset(x, top), Size(bw, h * f), CornerRadius(bw / 3))
            } else {
                drawRoundRect(
                    color, Offset(x + stroke / 2, top + stroke / 2), Size(bw - stroke, h * f - stroke),
                    CornerRadius(bw / 3), style = Stroke(stroke),
                )
            }
        }
    }
}

@Composable
private fun NewsIcon(selected: Boolean, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        if (selected) {
            drawRoundRect(color, Offset(w * 0.1f, h * 0.12f), Size(w * 0.8f, h * 0.76f), CornerRadius(w * 0.12f))
        } else {
            drawRoundRect(
                color, Offset(w * 0.1f + stroke / 2, h * 0.12f + stroke / 2),
                Size(w * 0.8f - stroke, h * 0.76f - stroke), CornerRadius(w * 0.12f), style = Stroke(stroke),
            )
        }
        val lineColor = if (selected) Color(0xFF16181D) else color
        listOf(0.35f, 0.5f, 0.65f).forEach { y ->
            drawLine(lineColor, Offset(w * 0.27f, h * y), Offset(w * 0.73f, h * y), stroke * 0.8f, StrokeCap.Round)
        }
    }
}

@Composable
private fun PersonIcon(selected: Boolean, color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val w = size.width
        val h = size.height
        val stroke = 2.dp.toPx()
        val style = if (selected) androidx.compose.ui.graphics.drawscope.Fill else Stroke(stroke)
        drawCircle(color, radius = w * 0.2f, center = Offset(w * 0.5f, h * 0.32f), style = style)
        drawRoundRect(color, Offset(w * 0.18f, h * 0.62f), Size(w * 0.64f, h * 0.3f), CornerRadius(w * 0.2f), style = style)
    }
}
