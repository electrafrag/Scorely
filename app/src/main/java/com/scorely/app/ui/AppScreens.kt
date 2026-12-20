package com.scorely.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scorely.app.AppViewModel
import com.scorely.app.data.ApiFootballProvider
import com.scorely.app.data.FavItem
import com.scorely.app.data.Match
import com.scorely.app.data.MatchStatus
import com.scorely.app.data.SearchResults
import com.scorely.app.data.Sport
import com.scorely.app.data.Team
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

// ================================================================= ONBOARDING (7 steps)

private const val STEPS = 7

@Composable
fun OnboardingScreen(vm: AppViewModel) {
    var step by rememberSaveable { mutableIntStateOf(0) }
    var name by rememberSaveable { mutableStateOf(vm.userName) }
    var key by rememberSaveable { mutableStateOf(vm.prefs.storedApiKey) }
    val ctx = LocalContext.current
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.setNotifications(granted) }

    fun finish() {
        vm.saveUserName(name)
        vm.finishOnboarding()
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LinearProgressIndicator(progress = { (step + 1f) / STEPS }, Modifier.weight(1f).height(6.dp).clip(RoundedCornerShape(3.dp)))
            TextButton(onClick = { vm.saveUserName(name); vm.finishOnboarding() }) { Text("Skip") }
        }
        Text("Step ${step + 1} of $STEPS", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(10.dp))
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            when (step) {
                0 -> {
                    Text("Welcome to Scored", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text("Live scores, lineups, odds and stats. Let's personalise it in a few taps.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("What should we call you?") }, singleLine = true)
                    OutlinedTextField(
                        key, { key = it; vm.setApiKey(it) }, Modifier.fillMaxWidth(),
                        label = { Text("API-Sports key (optional)") }, singleLine = true,
                        supportingText = { Text("Needed for league, team and player pages and search. You can add it later in Profile.") },
                    )
                }
                1 -> {
                    Text("Which sports do you follow?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Sport.entries.forEach { s ->
                        ChoiceRow(s.label, s.name in vm.favSports, { SportGlyph(s, MaterialTheme.colorScheme.onSurface, 24.dp) }) { vm.toggleFavSport(s) }
                    }
                }
                2 -> {
                    Text("Pick your leagues", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    ApiFootballProvider.LEAGUES.forEach { l ->
                        val item = FavItem(l.id, l.name, "https://media.api-sports.io/football/leagues/${l.id}.png")
                        ChoiceRow(l.name, vm.favLeagues.any { it.id == l.id }, { LeagueLogo(item.image, 26.dp) }) { vm.toggleFavLeague(item) }
                    }
                }
                3 -> {
                    Text("Follow your teams", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    SearchPicker(vm, wantTeams = true)
                }
                4 -> {
                    Text("Favourite players", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    SearchPicker(vm, wantTeams = false)
                }
                5 -> {
                    Text("Match alerts", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text("Get a notification for goals and full time in your followed teams' matches.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Goal & full-time alerts", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                        Switch(vm.notificationsOn, { on ->
                            if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setNotifications(on)
                        })
                    }
                }
                else -> {
                    Text("Choose your look", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    ChoiceRow("Dark", vm.darkTheme) { vm.setDark(true) }
                    ChoiceRow("Light", !vm.darkTheme) { vm.setDark(false) }
                    Text("You can change the theme and background colour any time from Profile.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (step > 0) step-- }, enabled = step > 0) { Text("Back") }
            Button(onClick = { if (step < STEPS - 1) step++ else finish() }) { Text(if (step < STEPS - 1) "Next" else "Finish") }
        }
    }
}

@Composable
private fun ChoiceRow(label: String, selected: Boolean, icon: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp))
            .background(if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else MaterialTheme.colorScheme.surface)
            .pressClickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon?.let { it(); Spacer(Modifier.width(12.dp)) }
        Text(label, Modifier.weight(1f), fontWeight = FontWeight.Medium)
        if (selected) Glyph(GlyphKind.CHECK, MaterialTheme.colorScheme.primary, 20.dp)
    }
}

/** Search box that picks real teams or players from the API. */
@Composable
private fun SearchPicker(vm: AppViewModel, wantTeams: Boolean) {
    var q by rememberSaveable(wantTeams) { mutableStateOf("") }
    var result by remember { mutableStateOf<SearchResults?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    LaunchedEffect(q) {
        result = null; error = null
        if (q.trim().length < 3) return@LaunchedEffect
        delay(600)
        busy = true
        try {
            result = vm.api.search(q.trim()).data
        } catch (e: Exception) {
            error = e.message ?: "Search failed"
        }
        busy = false
    }
    OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), label = { Text(if (wantTeams) "Search teams" else "Search players") }, singleLine = true)
    if (!vm.api.hasKey) Text("Search needs an API-Sports key. Add it in step 1 or later in Profile, or skip this step.", color = MaterialTheme.colorScheme.onSurfaceVariant)
    error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
    if (busy) SkeletonList(3)
    if (wantTeams) {
        vm.followed.values.forEach { t -> ChoiceRow(t.name, true, { TeamLogo(t, 28.dp) }) { vm.toggleFollow(t) } }
        result?.teams?.filter { !vm.followed.containsKey(it.team.id) }?.take(8)?.forEach { h ->
            ChoiceRow(h.team.name + (h.country?.let { " · $it" } ?: ""), false, { TeamLogo(h.team, 28.dp) }) { vm.toggleFollow(h.team) }
        }
    } else {
        vm.favPlayers.forEach { p -> ChoiceRow(p.name, true, { Avatar(p.image, p.name, 30.dp) }) { vm.toggleFavPlayer(p) } }
        result?.players?.filter { h -> vm.favPlayers.none { it.id == h.id } }?.take(8)?.forEach { h ->
            ChoiceRow(h.name + (h.nationality?.let { " · $it" } ?: ""), false, { Avatar(h.photo, h.name, 30.dp) }) {
                vm.toggleFavPlayer(FavItem(h.id, h.name, h.photo))
            }
        }
    }
}

// ================================================================= HOME

@Composable
fun HomeFeed(vm: AppViewModel, onOpenMatch: (Match) -> Unit) {
    val nav = LocalNav.current
    LaunchedEffect(Unit) {
        if (vm.date != LocalDate.now()) vm.selectDate(LocalDate.now())
        vm.loadMatches(false)
    }
    val today = vm.matches
    val live = today.filter { it.status == MatchStatus.LIVE || it.status == MatchStatus.HALFTIME }
    val mine = today.filter {
        vm.followed.containsKey(it.home.id) || vm.followed.containsKey(it.away.id) || vm.favLeagues.any { l -> l.id == it.leagueId }
    }
    val top = today.filter { it !in mine }.take(6)
    val hour = java.time.LocalTime.now().hour
    val greet = if (hour < 12) "Good morning" else if (hour < 18) "Good afternoon" else "Good evening"
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            if (vm.userName.isBlank()) greet else "$greet, ${vm.userName}",
            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
        )
        if (vm.loading && today.isEmpty()) SkeletonList(4)
        vm.error?.let { if (today.isEmpty()) Text(it, color = MaterialTheme.colorScheme.error) }
        if (live.isNotEmpty()) {
            SectionTitle("Live now")
            live.take(8).forEach { MatchRow(it) { onOpenMatch(it) } }
        }
        if (mine.isNotEmpty()) {
            SectionTitle("Your teams & leagues today")
            mine.take(10).forEach { MatchRow(it) { onOpenMatch(it) } }
        } else if (vm.followed.isNotEmpty() || vm.favLeagues.isNotEmpty()) {
            Text("None of your teams or leagues play today.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Follow teams and pick leagues in Profile to see them here.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (vm.favPlayers.isNotEmpty()) {
            SectionTitle("Your players")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                vm.favPlayers.forEach { p ->
                    Column(Modifier.width(72.dp).pressClickable { nav?.player?.invoke(p.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Avatar(p.image, p.name, 56.dp)
                        Text(p.name.substringAfterLast(' '), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
        if (top.isNotEmpty()) {
            SectionTitle("More matches today")
            top.forEach { MatchRow(it) { onOpenMatch(it) } }
        }
        Spacer(Modifier.height(96.dp))
    }
}

// ================================================================= PROFILE

@Composable
fun ProfileTab(vm: AppViewModel, onNotifications: () -> Unit, onSettings: () -> Unit, onPalette: () -> Unit) {
    val nav = LocalNav.current
    var editing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf(vm.userName) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                Text((vm.userName.firstOrNull() ?: 'S').uppercase(), color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                if (editing) {
                    OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Your name") })
                } else {
                    Text(vm.userName.ifBlank { "Scored fan" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text("${vm.followed.size} teams · ${vm.favPlayers.size} players · ${vm.favLeagues.size} leagues", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                }
            }
            TextButton(onClick = { if (editing) vm.saveUserName(name); editing = !editing }) { Text(if (editing) "Save" else "Edit") }
        }

        Panel(Modifier.staggerIn(0)) {
            SectionTitle("Appearance")
            TabChips(listOf("Dark", "Light"), if (vm.darkTheme) 0 else 1) { vm.setDark(it == 0) }
            TextButton(onClick = onPalette) { Glyph(GlyphKind.DROP, MaterialTheme.colorScheme.primary, 18.dp); Spacer(Modifier.width(8.dp)); Text("Background colour") }
        }

        Panel(Modifier.staggerIn(1)) {
            Row(Modifier.fillMaxWidth().pressClickable(onClick = onNotifications), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Notifications", fontWeight = FontWeight.SemiBold)
                    Text(if (vm.notificationsOn) "Goal alerts on" else "Alerts off", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (vm.unread > 0) Text("${vm.unread} new", color = LiveRed, fontWeight = FontWeight.Bold)
                Spacer(Modifier.width(6.dp)); Glyph(GlyphKind.CHEVRON, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp)
            }
        }

        Panel(Modifier.staggerIn(2)) {
            SectionTitle("Favourite sports")
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Sport.entries.forEach { s ->
                    val sel = s.name in vm.favSports
                    Row(
                        Modifier.clip(RoundedCornerShape(50))
                            .background(if (sel) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surfaceVariant)
                            .pressClickable { vm.toggleFavSport(s) }.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SportGlyph(s, MaterialTheme.colorScheme.onSurface, 18.dp)
                        Spacer(Modifier.width(6.dp))
                        Text(s.label)
                    }
                }
            }
        }

        Panel(Modifier.staggerIn(3)) {
            SectionTitle("Followed teams")
            if (vm.followed.isEmpty()) Text("Follow teams from a match or a team page, or via Search.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            vm.followed.values.forEach { t ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).link { it.team(t.id) }, verticalAlignment = Alignment.CenterVertically) {
                        TeamLogo(t, 28.dp); Spacer(Modifier.width(10.dp)); Text(t.name, fontWeight = FontWeight.Medium)
                    }
                    TextButton({ vm.toggleFollow(t) }) { Text("Remove") }
                }
            }
        }

        Panel(Modifier.staggerIn(4)) {
            SectionTitle("Favourite leagues")
            if (vm.favLeagues.isEmpty()) Text("Pick leagues from the list below.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            ApiFootballProvider.LEAGUES.forEach { l ->
                val item = FavItem(l.id, l.name, "https://media.api-sports.io/football/leagues/${l.id}.png")
                val sel = vm.favLeagues.any { it.id == l.id }
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).pressClickable { vm.toggleFavLeague(item) }.padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LeagueLogo(item.image, 24.dp); Spacer(Modifier.width(10.dp))
                    Text(l.name, Modifier.weight(1f)); Glyph(GlyphKind.STAR, MaterialTheme.colorScheme.primary, 22.dp, filled = sel)
                }
            }
        }

        Panel(Modifier.staggerIn(5)) {
            SectionTitle("Favourite players")
            if (vm.favPlayers.isEmpty()) Text("Search for a player and open their page, or add them during setup.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            vm.favPlayers.forEach { p ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).pressClickable { nav?.player?.invoke(p.id) }, verticalAlignment = Alignment.CenterVertically) {
                        Avatar(p.image, p.name, 32.dp); Spacer(Modifier.width(10.dp)); Text(p.name, fontWeight = FontWeight.Medium)
                    }
                    TextButton({ vm.toggleFavPlayer(p) }) { Text("Remove") }
                }
            }
        }

        UpdatePanel(vm)

        Panel(Modifier.staggerIn(6)) {
            Row(Modifier.fillMaxWidth().pressClickable(onClick = onSettings), verticalAlignment = Alignment.CenterVertically) {
                Text("API keys & data sources", Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                Glyph(GlyphKind.CHEVRON, MaterialTheme.colorScheme.onSurfaceVariant, 18.dp)
            }
        }
        Spacer(Modifier.height(96.dp))
    }
}

// ================================================================= NOTIFICATIONS CENTRE

@Composable
fun NotificationsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted -> vm.setNotifications(granted) }
    LaunchedEffect(Unit) {
        vm.refreshNotifLog()
        vm.markNotificationsSeen()
    }
    ProfileScaffold("Notifications", onBack) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Goal & full-time alerts", fontWeight = FontWeight.SemiBold)
                        Text("For matches of teams you follow. Checked about every 15 minutes in the background.", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(vm.notificationsOn, { on ->
                        if (on && Build.VERSION.SDK_INT >= 33) permission.launch(Manifest.permission.POST_NOTIFICATIONS) else vm.setNotifications(on)
                    })
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle("History")
                Spacer(Modifier.weight(1f))
                if (vm.notifLog.isNotEmpty()) TextButton({ vm.clearNotifLog() }) { Text("Clear") }
            }
            if (vm.notifLog.isEmpty()) {
                EmptyNote("No notifications yet. Follow a team and turn alerts on.")
            } else {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val fmt = DateTimeFormatter.ofPattern("d MMM HH:mm")
                    vm.notifLog.forEach { n ->
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).glassBg(RoundedCornerShape(20.dp)).padding(12.dp)) {
                            Text(n.title, fontWeight = FontWeight.Bold)
                            Text(n.text)
                            Text(Instant.ofEpochMilli(n.at).atZone(ZoneId.systemDefault()).format(fmt), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UpdateDialog(vm: AppViewModel, u: com.scorely.app.data.UpdateInfo) {
    androidx.compose.material3.AlertDialog(
        onDismissRequest = { if (vm.updateProgress == null) vm.dismissUpdate() },
        title = { Text("Update available") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Build ${u.build} is ready (you have ${com.scorely.app.BuildConfig.BUILD_NUMBER}).")
                vm.updateProgress?.let { LinearProgressIndicator(progress = { it }, Modifier.fillMaxWidth()) }
                vm.updateMessage?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = { Button(onClick = { vm.installUpdate() }, enabled = vm.updateProgress == null) { Text("Download & install") } },
        dismissButton = { TextButton(onClick = { vm.dismissUpdate() }, enabled = vm.updateProgress == null) { Text("Later") } },
    )
}

@Composable
private fun UpdatePanel(vm: AppViewModel) {
    var token by remember { mutableStateOf(vm.githubToken) }
    Panel {
        SectionTitle("App updates")
        Text("Installed build ${com.scorely.app.BuildConfig.BUILD_NUMBER}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
        Button(onClick = { vm.checkUpdate(true) }, enabled = !vm.checkingUpdate) { Text(if (vm.checkingUpdate) "Checking…" else "Check for updates") }
        vm.updateMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        OutlinedTextField(
            token, { token = it; vm.saveGithubToken(it) }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("GitHub token (private repo only)") },
            supportingText = { Text("Not needed if the repository is public.") },
        )
    }
}
