package com.scorely.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.offset
import androidx.compose.animation.togetherWith
import androidx.compose.animation.scaleOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.AnimatedContent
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
import com.scorely.app.ui.pressClickable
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
        com.scorely.app.notify.UpdateWorker.schedule(applicationContext)
        setContent {
            val d = androidx.compose.ui.platform.LocalDensity.current
            // Slightly more compact than the system size so more fits on screen.
            CompositionLocalProvider(androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(d.density * 0.86f, d.fontScale * 0.92f)) {
                ScorelyTheme(vm.darkTheme) { App(vm) }
            }
        }
    }
}

@Composable
private fun App(vm: AppViewModel) {
    val nav = rememberNavController()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val reduce = remember {
        android.provider.Settings.Global.getFloat(ctx.contentResolver, android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
    }
    val links = remember(nav) {
        Nav(
            league = { nav.navigate("league/$it") }, team = { nav.navigate("team/$it") },
            player = { nav.navigate("player/$it") }, match = { nav.navigate("match/$it") },
        )
    }
    val notifPermission = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { }
    androidx.compose.runtime.LaunchedEffect(vm.onboarded) {
        if (vm.onboarded) {
            vm.checkUpdate(false)
            if (android.os.Build.VERSION.SDK_INT >= 33 &&
                androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
            ) notifPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    CompositionLocalProvider(LocalNav provides links, LocalLinksOn provides vm.profilesEnabled, com.scorely.app.ui.LocalReduceMotion provides reduce) {
    androidx.compose.material3.Surface(Modifier.fillMaxSize(), color = if (vm.darkTheme) AppBackgroundDark else AppBackgroundLight, contentColor = MaterialTheme.colorScheme.onBackground) {
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            AnimatedBackdrop(vm.backdropColors, vm.darkTheme)
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, (if (vm.darkTheme) Color.Black else Color.White).copy(alpha = 0.4f)))))
        }
        vm.update?.let { u -> UpdateDialog(vm, u) }
        if (!vm.onboarded) {
            OnboardingScreen(vm)
        } else NavHost(
            nav, startDestination = "home",
            enterTransition = { if (reduce) EnterTransition.None else fadeIn(tween(260)) + scaleIn(spring(dampingRatio = 0.9f, stiffness = 380f), initialScale = 0.93f) },
            exitTransition = { if (reduce) ExitTransition.None else fadeOut(tween(160)) + scaleOut(tween(220), targetScale = 0.985f) },
            popEnterTransition = { if (reduce) EnterTransition.None else fadeIn(tween(240)) + scaleIn(tween(260), initialScale = 0.985f) },
            popExitTransition = { if (reduce) ExitTransition.None else fadeOut(tween(180)) + scaleOut(tween(220), targetScale = 0.94f) },
        ) {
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
                AnimatedContent(
                    tab,
                    transitionSpec = { fadeIn(tween(240)) + scaleIn(tween(240), initialScale = 0.985f) togetherWith fadeOut(tween(120)) },
                    label = "tabs",
                ) { t ->
                    when (t) {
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
    }
    if (showPalette) {
        PaletteDialog(vm.paletteIndex, vm.hue, { vm.setPalette(it) }, { vm.updateHue(it) }) { showPalette = false }
    }
}

/** Floating glass pill with a spring-animated selection indicator. */
@Composable
private fun FloatingBar(selected: Int, onSelect: (Int) -> Unit) {
    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 10.dp),
    ) {
        val itemW = (maxWidth - 12.dp) / 5
        val x by androidx.compose.animation.core.animateDpAsState(
            itemW * selected + 6.dp,
            spring(dampingRatio = 0.78f, stiffness = 420f), label = "indicator",
        )
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(36.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF2A2D35).copy(alpha = 0.86f), Color(0xFF14161B).copy(alpha = 0.9f))))
                .drawBehind {
                    drawLine(
                        Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.4f), Color.Transparent)),
                        Offset(size.width * 0.08f, 1.dp.toPx()), Offset(size.width * 0.92f, 1.dp.toPx()), 1.6.dp.toPx(),
                    )
                }
                .padding(vertical = 6.dp),
        ) {
            Box(
                Modifier
                    .offset(x = x - 6.dp)
                    .padding(start = 6.dp)
                    .width(itemW)
                    .height(52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.26f), Color.White.copy(alpha = 0.10f)))),
            )
            Row(Modifier.padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(5) { i ->
                    val sel = i == selected
                    val sc by androidx.compose.animation.core.animateFloatAsState(if (sel) 1.12f else 1f, spring(dampingRatio = 0.6f, stiffness = 500f), label = "icon")
                    Box(
                        Modifier
                            .weight(1f)
                            .height(52.dp)
                            .pressClickable {
                                if (i != selected) haptic.performHapticFeedback(androidx.compose.ui.hapticfeedback.HapticFeedbackType.TextHandleMove)
                                onSelect(i)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        val tint = if (sel) Color.White else Color.White.copy(alpha = 0.66f)
                        Box(Modifier.graphicsLayer { scaleX = sc; scaleY = sc }) {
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
