package com.scorely.app.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage
import com.scorely.app.data.Fetched
import com.scorely.app.data.Match
import com.scorely.app.data.NoKeyException
import com.scorely.app.data.PlanException
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Navigation to the data pages (league / team / player / match). */
class Nav(val league: (Int) -> Unit, val team: (Int) -> Unit, val player: (Int) -> Unit, val match: (Int) -> Unit)

val LocalNav = staticCompositionLocalOf<Nav?> { null }

/** Names and logos only link to profiles when the match feed uses API-Sports ids. */
val LocalLinksOn = staticCompositionLocalOf { false }

@Composable
fun Modifier.link(action: (Nav) -> Unit): Modifier {
    val nav = LocalNav.current
    val on = LocalLinksOn.current
    return if (nav != null && on) this.pressClickable { action(nav) } else this
}

sealed interface LoadState<out T> {
    object Loading : LoadState<Nothing>
    class Ok<T>(val f: Fetched<T>) : LoadState<T>
    class Err(val msg: String, val needsKey: Boolean) : LoadState<Nothing>
}

private fun friendly(e: Exception): LoadState.Err = when (e) {
    is NoKeyException -> LoadState.Err(e.message ?: "", true)
    is PlanException -> LoadState.Err(
        "Your API-Sports plan doesn't include this data (${e.message}). Choose an earlier season or upgrade the plan.", false,
    )
    is java.net.UnknownHostException, is java.net.SocketTimeoutException ->
        LoadState.Err("No connection. Check your internet and try again.", false)
    else -> LoadState.Err(e.message ?: "Something went wrong.", false)
}

/** Loads [load] (cached by the API layer), showing a skeleton, an error with retry, or [content]. */
@Composable
fun <T> Loaded(key: Any?, load: suspend () -> Fetched<T>, content: @Composable (Fetched<T>) -> Unit) {
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(key, attempt) { mutableStateOf<LoadState<T>>(LoadState.Loading) }
    LaunchedEffect(key, attempt) {
        state = try {
            LoadState.Ok(load())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            friendly(e)
        }
    }
    androidx.compose.animation.Crossfade(state, animationSpec = tween(260), label = "loaded") { s ->
        when (s) {
            is LoadState.Loading -> SkeletonList()
            is LoadState.Ok -> content(s.f)
            is LoadState.Err -> ErrorBox(s.msg, s.needsKey) { attempt++ }
        }
    }
}

@Composable
fun Skeleton(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "sk")
    val a by t.animateFloat(0.25f, 0.6f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "a")
    Box(modifier.clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.14f)).alpha(a))
}

@Composable
fun SkeletonList(rows: Int = 6) {
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(rows) { Skeleton(Modifier.fillMaxWidth().height(54.dp)) }
    }
}

@Composable
fun ErrorBox(msg: String, needsKey: Boolean, onRetry: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(20.dp).clip(RoundedCornerShape(24.dp)).glassBg(RoundedCornerShape(24.dp)).padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(if (needsKey) "API key needed" else "Couldn't load this", fontWeight = FontWeight.Bold)
        Text(msg, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!needsKey) Button(onClick = onRetry) { Text("Retry") }
    }
}

@Composable
fun EmptyNote(text: String) {
    Text(
        text,
        Modifier.fillMaxWidth().padding(24.dp),
        textAlign = TextAlign.Center,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** "Source: API-Sports · updated 14:32 (cached copy)". */
@Composable
fun SourceLine(f: Fetched<*>, extra: String? = null) {
    val time = Instant.ofEpochMilli(f.at).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM HH:mm"))
    val parts = listOfNotNull(
        "Source: API-Sports", "updated $time",
        (f.season ?: null)?.let { "season $it/${(it + 1) % 100}" }, extra,
        if (f.stale) "offline copy" else null,
    )
    Text(
        parts.joinToString(" · "),
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
fun ProfileScaffold(title: String, onBack: () -> Unit, content: @Composable () -> Unit) {
    Scaffold(containerColor = Color.Transparent) { inner ->
        Column(Modifier.padding(inner).fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(CircleShape).pressClickable(onClick = onBack).padding(horizontal = 14.dp, vertical = 8.dp)) { Glyph(GlyphKind.BACK, MaterialTheme.colorScheme.onBackground, 24.dp) }
                Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
            }
            Box(Modifier.weight(1f)) { content() }
        }
    }
}

@Composable
fun Panel(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).glassBg(RoundedCornerShape(24.dp)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) { content() }
}

@Composable
fun SectionTitle(text: String) {
    Text(text, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
}

@Composable
fun TabChips(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, l ->
            val sel = i == selected
            Text(
                l,
                Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (sel) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.92f) else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.12f))
                    .pressClickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                color = if (sel) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun Avatar(url: String?, name: String, size: Dp) {
    if (url == null) {
        Crest(name, size)
    } else {
        SubcomposeAsyncImage(
            model = url,
            contentDescription = name,
            modifier = Modifier.size(size).clip(CircleShape),
            contentScale = ContentScale.Crop,
            loading = { Crest(name, size) },
            error = { Crest(name, size) },
        )
    }
}

/** One finished/scheduled match as a tappable line: date, home v away, score. */
@Composable
fun MatchLine(m: Match, perspectiveTeam: Int? = null) {
    val nav = LocalNav.current
    val zone = ZoneId.systemDefault()
    val date = Instant.ofEpochMilli(m.kickoffMillis).atZone(zone)
    val finished = m.homeScore != null && m.awayScore != null
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .glassBg(RoundedCornerShape(20.dp))
            .pressClickable { nav?.match?.invoke(m.id) }
            .padding(horizontal = 12.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.width(46.dp)) {
            Text(date.format(DateTimeFormatter.ofPattern("d MMM")), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (!finished) Text(date.format(DateTimeFormatter.ofPattern("HH:mm")), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(m.home to m.homeScore, m.away to m.awayScore).forEach { (t, sc) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TeamLogo(t, 20.dp)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        t.name, Modifier.weight(1f).link { it.team(t.id) }, maxLines = 1,
                        fontWeight = if (t.id == perspectiveTeam) FontWeight.Bold else FontWeight.Normal,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    if (finished) Text("${sc ?: 0}", fontWeight = FontWeight.Bold)
                }
            }
        }
        if (perspectiveTeam != null && finished) {
            val mine = if (m.home.id == perspectiveTeam) m.homeScore!! - m.awayScore!! else m.awayScore!! - m.homeScore!!
            Spacer(Modifier.width(10.dp))
            FormDot(if (mine > 0) 'W' else if (mine < 0) 'L' else 'D')
        }
    }
}

@Composable
fun FormDot(c: Char) {
    val col = when (c) {
        'W' -> Color(0xFF22C55E)
        'L' -> Color(0xFFEF4444)
        else -> Color(0xFF9CA3AF)
    }
    Box(Modifier.size(22.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
        Text(c.toString(), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun InfoRow(label: String, value: String?) {
    if (value.isNullOrBlank()) return
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.width(110.dp), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        Text(value, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ScrollBody(content: @Composable () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) { content() }
}
