package com.scorely.app.ui

import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.scorely.app.AppViewModel
import com.scorely.app.data.EventType
import com.scorely.app.data.Lineup
import com.scorely.app.data.LineupPlayer
import com.scorely.app.data.Match
import com.scorely.app.data.MatchDetail
import com.scorely.app.data.MatchEvent
import com.scorely.app.data.MatchStatus
import com.scorely.app.data.Shot
import com.scorely.app.data.Side
import com.scorely.app.data.Sport
import com.scorely.app.data.Team
import kotlinx.coroutines.delay

@Composable
fun MatchScreen(vm: AppViewModel, id: Int, onBack: () -> Unit) {
    LaunchedEffect(id) {
        vm.openDetail(id)
        while (true) {
            val st = vm.detail?.match?.status
            val live = st == MatchStatus.LIVE || st == MatchStatus.HALFTIME
            delay(if (live) 30_000 else 120_000)
            if (live || vm.detail == null) vm.loadDetail(id)
        }
    }
    DisposableEffect(id) { onDispose { vm.closeDetail() } }

    val d = vm.detail
    var tab by rememberSaveable { mutableIntStateOf(-1) }
    LaunchedEffect(d?.match?.id) {
        if (d != null && tab == -1) {
            tab = if (d.match.sport == Sport.FOOTBALL && d.match.status != MatchStatus.LIVE) 1 else 0
        }
    }
    var selectedShot by remember { mutableStateOf<Pair<Shot, String>?>(null) }

    Scaffold(containerColor = Color.Transparent) { inner ->
        Column(Modifier.fillMaxSize().padding(inner)) {
            if (d == null) {
                TextButton(onClick = onBack) { Glyph(GlyphKind.BACK, MaterialTheme.colorScheme.onBackground); Spacer(Modifier.width(6.dp)); Text("Back") }
                Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
            } else {
                MatchHeader(d.match, vm.followed, { vm.toggleFollow(it) }, onBack)
                val football = d.match.sport == Sport.FOOTBALL
                val titles = if (football) listOf("Live", "Events", "Shots", "Stats", "Lineups", "H2H", "Odds") else listOf("Score", "Stats", "Odds")
                ScrollableTabRow(selectedTabIndex = tab.coerceIn(0, titles.size - 1), edgePadding = 8.dp, containerColor = Color.Transparent, contentColor = MaterialTheme.colorScheme.onBackground) {
                    titles.forEachIndexed { i, t ->
                        Tab(selected = tab.coerceIn(0, titles.size - 1) == i, onClick = { tab = i }, text = { Text(t) })
                    }
                }
                if (football) {
                    when (tab.coerceAtLeast(0)) {
                        0 -> LiveTab(d)
                        1 -> EventsTab(d) { shot, team -> selectedShot = shot to team }
                        2 -> ShotMapTab(d)
                        3 -> StatsTab(d)
                        4 -> LineupsTab(d)
                        5 -> H2HTab(d)
                        else -> OddsTab(d)
                    }
                } else {
                    when (tab.coerceAtLeast(0)) {
                        0 -> ScoreTab(d)
                        1 -> StatsTab(d)
                        else -> OddsTab(d)
                    }
                }
            }
        }
    }

    selectedShot?.let { (shot, team) ->
        AlertDialog(
            onDismissRequest = { selectedShot = null },
            confirmButton = { TextButton(onClick = { selectedShot = null }) { Text("Close") } },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { ShotDetailCard(shot, team) } },
        )
    }
}

@Composable
private fun MatchHeader(m: Match, followed: Map<Int, Team>, onFollow: (Team) -> Unit, onBack: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Glyph(GlyphKind.BACK, MaterialTheme.colorScheme.onBackground, 24.dp) }
            LeagueLogo(m.leagueLogo, 20.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                "${m.league} · ${m.country}",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            TeamBlock(m.home, followed.containsKey(m.home.id), { onFollow(m.home) }, Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                val live = m.status == MatchStatus.LIVE || m.status == MatchStatus.HALFTIME
                androidx.compose.animation.AnimatedContent(
                    "${m.homeScore ?: "-"} : ${m.awayScore ?: "-"}",
                    transitionSpec = {
                        (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(stiffness = 300f)) { -it } + androidx.compose.animation.fadeIn()) togetherWith
                            (androidx.compose.animation.slideOutVertically { it } + androidx.compose.animation.fadeOut())
                    },
                    label = "score",
                ) { score ->
                    Text(score, style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (live) LiveRed.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant)
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (live) {
                        LiveDot()
                        Spacer(Modifier.width(6.dp))
                    }
                    Text(
                        statusLabel(m),
                        color = if (live) LiveRed else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
            TeamBlock(m.away, followed.containsKey(m.away.id), { onFollow(m.away) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun TeamBlock(team: Team, isFollowed: Boolean, onFollow: () -> Unit, modifier: Modifier) {
    Column(modifier.link { it.team(team.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamLogo(team, 60.dp)
        Spacer(Modifier.height(8.dp))
        Text(team.name, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        TextButton(onClick = onFollow) {
            Glyph(GlyphKind.STAR, MaterialTheme.colorScheme.primary, 16.dp, filled = isFollowed); Spacer(Modifier.width(6.dp)); Text(if (isFollowed) "Following" else "Follow", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun LiveTab(d: MatchDetail) {
    val live = d.match.status == MatchStatus.LIVE
    val pitch = d.pitch
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            pitch != null -> {
                LivePitch(d.match, pitch)
                PitchHint("Updates every few seconds while the match is live.")
            }
            live -> PitchHint(
                "Live ball position isn't available from your data provider. " +
                    "Switch to demo data in Settings to preview the live pitch.",
            )
            else -> PitchHint("The live pitch view is shown while a match is being played.")
        }
        d.events.takeLast(3).reversed().forEach { EventRow(d, it, null) }
    }
}

@Composable
private fun EventGlyph(t: EventType) {
    val dim = MaterialTheme.colorScheme.onSurface
    when (t) {
        EventType.GOAL, EventType.PENALTY_GOAL -> Glyph(GlyphKind.BALL, dim, 18.dp)
        EventType.OWN_GOAL -> Glyph(GlyphKind.BALL, Color(0xFFEF4444), 18.dp)
        EventType.YELLOW -> Glyph(GlyphKind.CARD, Color(0xFFFACC15), 18.dp)
        EventType.RED -> Glyph(GlyphKind.CARD, Color(0xFFEF4444), 18.dp)
        EventType.SUB -> Glyph(GlyphKind.SWAP, Color(0xFF22C55E), 18.dp)
    }
}

@Composable
private fun EventRow(d: MatchDetail, e: MatchEvent, onGoal: ((Shot, String) -> Unit)?) {
    val shot = e.shotId?.let { id -> d.shots.firstOrNull { it.id == id } }
    val home = e.side == Side.HOME
    val team = if (home) d.match.home.name else d.match.away.name
    val tappable = onGoal != null && shot != null
    Row(
        Modifier
            .fillMaxWidth()
            .pressClickable(enabled = tappable) { if (shot != null) onGoal?.invoke(shot, team) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (home) Text("${e.minute}'", Modifier.width(40.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(
            Modifier.weight(1f),
            horizontalArrangement = if (home) Arrangement.Start else Arrangement.End,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            EventGlyph(e.type)
            Spacer(Modifier.width(8.dp))
            Text(e.player + if (e.type == EventType.OWN_GOAL) " (OG)" else "", maxLines = 1)
            if (tappable) { Spacer(Modifier.width(8.dp)); Glyph(GlyphKind.PIN, MaterialTheme.colorScheme.primary, 16.dp) }
        }
        if (!home) Text("${e.minute}'", Modifier.width(40.dp), textAlign = TextAlign.End, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun EventsTab(d: MatchDetail, onGoal: (Shot, String) -> Unit) {
    if (d.events.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text("No events yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    LazyColumn(Modifier.fillMaxSize()) {
        if (d.hasShotData) {
            item {
                PitchHint("Tap a goal marked with a pin to see where it was shot from and where it went in.")
            }
        }
        items(d.events.reversed()) { EventRow(d, it, onGoal) }
    }
}

@Composable
private fun StatsTab(d: MatchDetail) {
    if (d.stats.isEmpty()) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text("No stats yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        d.stats.forEach { s ->
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(s.home, fontWeight = FontWeight.Bold)
                    Text(s.label, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(s.away, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { s.homeShare },
                    modifier = Modifier.fillMaxWidth(),
                    color = HomeColor,
                    trackColor = AwayColor,
                )
            }
        }
    }
}

private val defPos = setOf("DF", "D", "CB", "LB", "RB", "LWB", "RWB", "SW", "LCB", "RCB", "CD")
private val midPos = setOf("MF", "M", "DM", "CDM", "CM", "AM", "CAM", "LM", "RM", "LCM", "RCM", "LDM", "RDM")
private val fwdPos = setOf("FW", "F", "ST", "CF", "LW", "RW", "SS", "LF", "RF", "FWD")

private fun groupLines(l: Lineup): List<List<LineupPlayer>> {
    fun cls(pos: String): Int {
        val p = pos.uppercase().substringBefore('-')
        return when {
            p == "G" || p.startsWith("GK") -> 0
            p in defPos -> 1
            p in midPos -> 2
            p in fwdPos -> 3
            else -> -1
        }
    }
    val classes = l.players.map { cls(it.pos) }
    if (classes.none { it < 0 } && classes.any { it == 0 }) {
        return (0..3).map { c -> l.players.filterIndexed { i, _ -> classes[i] == c } }.filter { it.isNotEmpty() }
    }
    val parts = l.formation.split('-').mapNotNull { it.trim().toIntOrNull() }
    val result = mutableListOf<List<LineupPlayer>>()
    result += l.players.take(1)
    var idx = 1
    for (n in parts) {
        result += l.players.drop(idx).take(n)
        idx += n
    }
    if (idx < l.players.size) result += l.players.drop(idx)
    return result.filter { it.isNotEmpty() }
}

@Composable
private fun LineupsTab(d: MatchDetail) {
    if (d.homeLineup == null && d.awayLineup == null) {
        Box(Modifier.fillMaxSize().padding(24.dp), Alignment.Center) {
            Text(
                "Lineups aren't available yet. They usually appear about an hour before kick-off.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        return
    }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            if (d.lineupsExpected) (d.lineupNote ?: "Expected lineups (predicted, not confirmed)") else "Starting XI",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.labelMedium,
        )
        BothTeamsPitch(d)
        listOf(d.match.home to d.homeLineup, d.match.away to d.awayLineup).forEach { (t, l) ->
            if (l != null && (l.bench.isNotEmpty() || l.coach != null)) BenchPanel(t, l, d.ratings)
        }
    }
}

private fun TeamHeader(team: Team, formation: String?): @Composable () -> Unit = {
    Row(verticalAlignment = Alignment.CenterVertically) {
        TeamLogo(team, 22.dp)
        Spacer(Modifier.width(8.dp))
        Text(team.name, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(formation.orEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** One SofaScore-style pitch: away team in the top half (keeper at the top), home team in the bottom half. */
@Composable
private fun BothTeamsPitch(d: MatchDetail) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF16191F)),
    ) {
        Box(Modifier.padding(14.dp)) { TeamHeader(d.match.away, d.awayLineup?.formation)() }
        val line = Color.White.copy(alpha = 0.22f)
        Column(
            Modifier
                .fillMaxWidth()
                .height(780.dp)
                .drawBehind {
                    val st = Stroke(2.dp.toPx())
                    val w = size.width
                    val h = size.height
                    drawRect(line, style = st)
                    drawLine(line, Offset(0f, h / 2), Offset(w, h / 2), st.width)
                    drawCircle(line, radius = w * 0.17f, center = Offset(w / 2, h / 2), style = st)
                    val bw = w * 0.6f
                    val bh = h * 0.16f
                    drawRect(line, Offset((w - bw) / 2, 0f), Size(bw, bh), style = st)
                    drawRect(line, Offset((w - bw) / 2, h - bh), Size(bw, bh), style = st)
                    val gw = w * 0.3f
                    val gh = h * 0.06f
                    drawRect(line, Offset((w - gw) / 2, 0f), Size(gw, gh), style = st)
                    drawRect(line, Offset((w - gw) / 2, h - gh), Size(gw, gh), style = st)
                },
        ) {
            Box(Modifier.weight(1f).fillMaxWidth()) { d.awayLineup?.let { HalfPitch(groupLines(it), d.ratings) } }
            Box(Modifier.weight(1f).fillMaxWidth()) { d.homeLineup?.let { HalfPitch(groupLines(it).reversed(), d.ratings) } }
        }
        Box(Modifier.padding(14.dp)) { TeamHeader(d.match.home, d.homeLineup?.formation)() }
    }
}

@Composable
private fun HalfPitch(lines: List<List<LineupPlayer>>, ratings: Map<Int, Double>) {
    Column(Modifier.fillMaxSize().padding(vertical = 14.dp), verticalArrangement = Arrangement.SpaceEvenly) {
        lines.forEach { line ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                line.forEach { p -> PlayerDot(p, ratings[p.id]) }
            }
        }
    }
}

@Composable
private fun PlayerDot(p: LineupPlayer, rating: Double?) {
    Column(Modifier.width(74.dp).link { if (p.id > 0) it.player(p.id) }, horizontalAlignment = Alignment.CenterHorizontally) {
        val numberDot: @Composable () -> Unit = {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
                Text("${p.number}", color = Color(0xFF16191F), fontWeight = FontWeight.Bold)
            }
        }
        Box(Modifier.padding(bottom = if (rating != null) 8.dp else 0.dp)) {
            if (p.id > 0) {
                coil.compose.SubcomposeAsyncImage(
                    model = "https://media.api-sports.io/football/players/${p.id}.png",
                    contentDescription = p.name,
                    modifier = Modifier.size(46.dp).clip(CircleShape).background(Color.White),
                    contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                    loading = { numberDot() },
                    error = { numberDot() },
                )
            } else {
                numberDot()
            }
            if (rating != null) RatingBadge(rating, Modifier.align(Alignment.BottomCenter).offset(y = 9.dp))
        }
        val parts = p.name.split(' ').filter { it.isNotBlank() }
        val short = if (parts.size >= 2) "${parts.first().first()}. ${parts.drop(1).joinToString(" ")}" else p.name
        Text(
            "${p.number} $short",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun OddBox(label: String, value: Double, modifier: Modifier) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .glassBg(RoundedCornerShape(16.dp))
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text("%.2f".format(value), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun OddsTab(d: MatchDetail) {
    val o = d.match.odds
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (o == null) {
            if (d.markets.isEmpty()) PitchHint("Odds aren't available for this match from the data source.") else MarketsPanel(d)
            return@Column
        }
        Text(if (o.demo) "Demo odds · ${o.provider}" else "Odds · ${o.provider}", fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            o.home?.let { OddBox(d.match.home.name, it, Modifier.weight(1f)) }
            o.draw?.let { OddBox("Draw", it, Modifier.weight(1f)) }
            o.away?.let { OddBox(d.match.away.name, it, Modifier.weight(1f)) }
        }
        val prices = listOf(o.home, o.draw, o.away)
        val probs = prices.map { it?.let { v -> 1.0 / v } }
        val sum = probs.filterNotNull().sum()
        if (sum > 0) {
            Text("Implied chances", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(6.dp))) {
                val colors = listOf(HomeColor, Color(0xFF94A3B8), AwayColor)
                probs.forEachIndexed { i, p ->
                    if (p != null) Box(Modifier.weight((p / sum).toFloat().coerceAtLeast(0.02f)).fillMaxSize().background(colors[i]))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                probs.forEach { p -> if (p != null) Text("${Math.round(p / sum * 100)}%", fontWeight = FontWeight.SemiBold) }
            }
        }
        if (d.bookmakers.isNotEmpty()) BookmakerTable(d)
        MarketsPanel(d)
        o.line?.let { Text("Line: $it") }
        o.overUnder?.let { Text("Over/under: $it") }
        Text(
            "Odds are shown for information only, may be out of date, and no bets can be placed in this app. 18+ · Gamble responsibly.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ScoreTab(d: MatchDetail) {
    val m = d.match
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (m.periods.isEmpty()) {
            PitchHint("The scoreboard appears when the game starts.")
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .glassBg(RoundedCornerShape(20.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f))
                    m.periods.forEach {
                        Text(it.label, Modifier.width(40.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelMedium)
                    }
                    Text("T", Modifier.width(40.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
                }
                ScoreLine(m.home, m.periods.map { it.home }, m.periods.map { it.away }, m.homeScore)
                ScoreLine(m.away, m.periods.map { it.away }, m.periods.map { it.home }, m.awayScore)
            }
            m.liveLabel?.let { Text(it, color = LiveRed, fontWeight = FontWeight.Bold) }
        }
    }
}

@Composable
private fun ScoreLine(team: Team, cells: List<Int>, other: List<Int>, total: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(team, 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(team.name, maxLines = 1)
        }
        cells.forEachIndexed { i, c ->
            Text(
                "$c",
                Modifier.width(40.dp),
                textAlign = TextAlign.Center,
                fontWeight = if (c > other[i]) FontWeight.Bold else FontWeight.Normal,
                color = if (c > other[i]) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text("${total ?: "-"}", Modifier.width(40.dp), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun BookmakerTable(d: MatchDetail) {
    val books = d.bookmakers
    val bestHome = books.mapNotNull { it.home }.maxOrNull()
    val bestDraw = books.mapNotNull { it.draw }.maxOrNull()
    val bestAway = books.mapNotNull { it.away }.maxOrNull()
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .glassBg(RoundedCornerShape(20.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Bookmakers", fontWeight = FontWeight.Bold)
        Row {
            Text("", Modifier.weight(1f))
            listOf("1", "X", "2").forEach {
                Text(it, Modifier.width(52.dp), textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        books.forEach { b ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(b.name, Modifier.weight(1f), maxLines = 1)
                listOf(b.home to bestHome, b.draw to bestDraw, b.away to bestAway).forEach { (v, best) ->
                    Text(
                        v?.let { "%.2f".format(it) } ?: "–",
                        Modifier.width(52.dp),
                        textAlign = TextAlign.Center,
                        fontWeight = if (v != null && v == best) FontWeight.Bold else FontWeight.Normal,
                        color = if (v != null && v == best) Color(0xFF22C55E) else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
        Text("Best price in green.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun RatingBadge(r: Double, modifier: Modifier = Modifier) {
    val c = when {
        r >= 7.0 -> Color(0xFF16A34A)
        r >= 6.0 -> Color(0xFFD97706)
        else -> Color(0xFFDC2626)
    }
    Text(
        "%.1f".format(r), modifier.clip(RoundedCornerShape(5.dp)).background(c).padding(horizontal = 6.dp, vertical = 1.dp),
        color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun BenchPanel(team: Team, l: Lineup, ratings: Map<Int, Double>) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color(0xFF16191F)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TeamLogo(team, 20.dp); Spacer(Modifier.width(8.dp)); Text("${team.name} · substitutes", fontWeight = FontWeight.Bold)
        }
        l.coach?.let { Text("Coach: $it", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
        l.bench.forEach { p ->
            Row(Modifier.fillMaxWidth().link { if (p.id > 0) it.player(p.id) }, verticalAlignment = Alignment.CenterVertically) {
                Text("${p.number}", Modifier.width(30.dp), fontWeight = FontWeight.Bold)
                Text(p.name, Modifier.weight(1f), maxLines = 1)
                ratings[p.id]?.let { RatingBadge(it) }
            }
        }
    }
}

@Composable
private fun H2HTab(d: MatchDetail) {
    Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (d.h2h.isEmpty()) {
            PitchHint("No previous meetings found.")
            return@Column
        }
        val hid = d.match.home.id
        var hw = 0; var dr = 0; var aw = 0
        d.h2h.forEach { m ->
            val diff = (m.homeScore ?: 0) - (m.awayScore ?: 0)
            val homeWon = (diff > 0 && m.home.id == hid) || (diff < 0 && m.away.id == hid)
            val awayWon = (diff > 0 && m.home.id != hid) || (diff < 0 && m.away.id != hid)
            if (homeWon) hw++ else if (awayWon) aw++ else dr++
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            listOf(d.match.home.name to hw, "Draws" to dr, d.match.away.name to aw).forEach { (n, v) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$v", fontWeight = FontWeight.Bold, fontSize = 28.sp)
                    Text(n, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        Text("Last ${d.h2h.size} meetings", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        d.h2h.forEach { MatchLine(it) }
    }
}

@Composable
private fun MarketsPanel(d: MatchDetail) {
    d.markets.forEach { m ->
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).glassBg(RoundedCornerShape(20.dp)).padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(m.name, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                m.outcomes.forEach { (label, odd) -> OddBox(label, odd, Modifier.weight(1f)) }
            }
            Text("Best price across bookmakers", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
