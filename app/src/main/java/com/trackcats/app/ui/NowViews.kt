package com.trackcats.app.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.trackcats.app.core.EventInfo
import com.trackcats.app.core.Game
import com.trackcats.app.core.GameClock
import com.trackcats.app.core.Rarity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

private val clockDate = DateTimeFormatter.ofPattern("EEEE, MMMM d, yyyy", Locale.ENGLISH)
private val clockTime = DateTimeFormatter.ofPattern("hh:mm:ss a", Locale.ENGLISH)

/**
 * Today's date and the time to the second, in Philippine time, ticking live. Also tells the app
 * when the schedule day rolls over (11:00 AM) so open banners update without reopening the app.
 */
@Composable
fun LiveClock(onGameDay: (LocalDate) -> Unit, modifier: Modifier = Modifier) {
    var now by remember { mutableStateOf(GameClock.now()) }
    val report by rememberUpdatedState(onGameDay)
    LaunchedEffect(Unit) {
        while (true) {
            now = GameClock.now()
            report(GameClock.gameDay(now))
            // Wake just after the next full second. The wait runs off the UI clock on purpose.
            val wait = 1000L - now.nano / 1_000_000L + 10L
            withContext(Dispatchers.Default) { delay(wait) }
        }
    }
    SectionCard(modifier) {
        Text(
            now.format(clockTime),
            // System digits with equal widths, so the time does not wobble as seconds change.
            style = MaterialTheme.typography.headlineMedium.copy(fontFamily = FontFamily.Default, fontWeight = FontWeight.Black, fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.primary,
        )
        Text(now.format(clockDate), style = MaterialTheme.typography.titleMedium)
        Text("Philippine time · banners change at 11:00 AM", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** "2d 5h", "5h 12m" or "12m": how long until [until]. */
fun timeLeft(now: ZonedDateTime, until: ZonedDateTime): String {
    val d = Duration.between(now, until)
    if (d.isNegative) return "0m"
    val days = d.toDays()
    val hours = d.toHours() % 24
    val minutes = d.toMinutes() % 60
    return when {
        days > 0 -> "${days}d ${hours}h"
        hours > 0 -> "${hours}h ${minutes}m"
        else -> "${minutes}m"
    }
}

/** When a banner starts or stops, with the time of day and how long is left. */
fun bannerCountdown(event: EventInfo, today: LocalDate, now: ZonedDateTime): String = when {
    event.p != null -> "Always available"
    event.isUpcoming(today) -> "Starts ${prettyDate(event.s)}, 11:00 AM · in ${timeLeft(now, GameClock.changeover(event.start))}"
    event.isActive(today) -> if (event.end.year >= 2030) "No end date" else "Ends ${prettyDate(event.e)}, 11:00 AM · ${timeLeft(now, GameClock.changeover(event.end))} left"
    else -> "Ended ${prettyDate(event.e)}"
}

/**
 * Swipe sideways through the banners that are open right now. The banner in view is the one the
 * roll list below is shown for. [onAll] opens the full list, including upcoming banners.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BannerCarousel(
    pages: List<EventInfo>, selected: EventInfo, game: Game, today: LocalDate,
    onSelect: (EventInfo) -> Unit, onAll: () -> Unit, modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val index = pages.indexOfFirst { it.k == selected.k }.coerceAtLeast(0)
    val pager = rememberPagerState(initialPage = index) { pages.size }
    val current by rememberUpdatedState(selected)
    val select by rememberUpdatedState(onSelect)
    val list by rememberUpdatedState(pages)
    // A banner chosen elsewhere (the full list, the Banners tab) scrolls the carousel to it.
    LaunchedEffect(index, pages.size) { if (pager.currentPage != index && index < pages.size) pager.animateScrollToPage(index) }
    // Swiping to a banner selects it.
    LaunchedEffect(pager) {
        snapshotFlow { pager.settledPage }.collect { p -> list.getOrNull(p)?.let { if (it.k != current.k) select(it) } }
    }
    val now by produceState(GameClock.now()) {
        while (true) {
            withContext(Dispatchers.Default) { delay(20_000) }
            value = GameClock.now()
        }
    }
    val open = pages.count { it.p == null && it.isActive(today) }
    SectionCard(modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Open right now", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    "${plural(open, "banner")} · swipe to switch · ${pager.currentPage + 1} of ${pages.size}",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "All banners", Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onAll).padding(6.dp),
                color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge,
            )
        }
        HorizontalPager(state = pager, pageSpacing = 12.dp, modifier = Modifier.fillMaxWidth()) { p ->
            val e = pages[p]
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                BannerArt(e, game)
                // One line each, so every page is the same height.
                Text(Sets.name(context, game, e), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(bannerTitle(e), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(bannerCountdown(e, today, now), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    when {
                        e.p != null -> Tag("SPECIAL TICKET", rarityColor(Rarity.LEGEND))
                        e.isUpcoming(today) -> Tag("NOT OPEN YET", MaterialTheme.colorScheme.outline)
                        else -> Tag("OPEN NOW", MaterialTheme.colorScheme.tertiary)
                    }
                    if (e.g) Tag("GUARANTEED 11-DRAW", rarityColor(Rarity.UBER))
                    if (e.st) Tag("STEP-UP", rarityColor(Rarity.SUPER))
                }
            }
        }
        if (pages.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            for (i in pages.indices) Box(
                Modifier.padding(horizontal = 3.dp).size(if (i == pager.currentPage) 9.dp else 7.dp).clip(CircleShape)
                    .background(if (i == pager.currentPage) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant),
            )
        }
    }
}
