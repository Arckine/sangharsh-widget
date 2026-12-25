package com.joka.sangharshwidget.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.joka.sangharshwidget.MainActivity
import com.joka.sangharshwidget.data.LeaderboardEntry
import com.joka.sangharshwidget.data.MatchItem
import com.joka.sangharshwidget.data.SangharshApi
import com.joka.sangharshwidget.data.Snapshot
import com.joka.sangharshwidget.data.WidgetPrefs

private val BgDark = Color(0xFF120609)
private val SurfaceDark = Color(0xFF211016)
private val Gold = Color(0xFFC9A96A)
private val LiveRed = Color(0xFFE5534B)
private val TextPrimary = Color(0xFFF6EFE6)
private val TextMuted = Color(0xFFB5A59A)

class SangharshWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val prefs = WidgetPrefs.get(context)
        val snapshot = prefs.cachedJson?.let {
            runCatching { SangharshApi.parseSnapshot(it) }.getOrNull()
        }

        provideContent {
            WidgetContent(
                context = context,
                snapshot = snapshot,
                selectedSportIds = prefs.selectedSportIds,
                showLeaderboard = prefs.showLeaderboard,
                lastUpdated = prefs.lastUpdatedLabel,
            )
        }
    }
}

@Composable
private fun WidgetContent(
    context: Context,
    snapshot: Snapshot?,
    selectedSportIds: Set<String>,
    showLeaderboard: Boolean,
    lastUpdated: String,
) {
    val openAppIntent = Intent(context, MainActivity::class.java)

    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ColorProvider(BgDark))
            .cornerRadius(16.dp)
            .padding(12.dp)
            .clickable(actionStartActivity(openAppIntent))
    ) {
        // Header
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "SANGHARSH ’27 · IIM C",
                style = TextStyle(
                    color = ColorProvider(Gold),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            Text(
                text = "↻ Refresh",
                style = TextStyle(
                    color = ColorProvider(TextMuted),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                ),
                modifier = GlanceModifier
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .clickable(actionRunCallback<RefreshAction>()),
            )
        }

        Spacer(modifier = GlanceModifier.height(6.dp))

        if (snapshot == null) {
            Text(
                text = "Tap ↻ Refresh or open the app to load live scores.",
                style = TextStyle(color = ColorProvider(TextMuted), fontSize = 12.sp),
            )
            return@Column
        }

        // Optional overall leaderboard strip
        if (showLeaderboard && snapshot.leaderboard.isNotEmpty()) {
            LeaderboardStrip(snapshot.leaderboard, snapshot)
            Spacer(modifier = GlanceModifier.height(8.dp))
        }

        // IIM Calcutta matches filtered by user-selected sports
        val sportMap = snapshot.sports.associateBy { it.id }
        val iimcMatches = snapshot.matches
            .filter { it.involvesTeam(SangharshApi.IIMC_ID) }
            .filter { selectedSportIds.isEmpty() || it.sportId in selectedSportIds }
            .sortedWith(
                compareBy<MatchItem> { statusPriority(it.status) }
                    .thenBy { it.day }
                    .thenBy { it.startTime }
            )
            .take(if (showLeaderboard) 3 else 5)

        if (iimcMatches.isEmpty()) {
            Text(
                text = "No IIM Calcutta matches for the selected sports.",
                style = TextStyle(color = ColorProvider(TextMuted), fontSize = 11.sp),
            )
        } else {
            iimcMatches.forEach { match ->
                MatchRow(
                    sportName = sportMap[match.sportId]?.displayName ?: match.sportId,
                    match = match,
                )
                Spacer(modifier = GlanceModifier.height(4.dp))
            }
        }

        Spacer(modifier = GlanceModifier.defaultWeight())

        // Footer
        Row(
            modifier = GlanceModifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val filterLabel = if (selectedSportIds.isEmpty()) {
                "All IIM C sports"
            } else {
                "${selectedSportIds.size} sport${if (selectedSportIds.size == 1) "" else "s"} selected"
            }
            Text(
                text = filterLabel,
                style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp),
            )
            Spacer(modifier = GlanceModifier.defaultWeight())
            if (lastUpdated.isNotBlank()) {
                Text(
                    text = "Updated $lastUpdated",
                    style = TextStyle(color = ColorProvider(TextMuted), fontSize = 10.sp),
                )
            }
        }
    }
}

@Composable
private fun LeaderboardStrip(entries: List<LeaderboardEntry>, snapshot: Snapshot) {
    val shortMap = snapshot.colleges.associate { it.id to it.short }
    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ColorProvider(SurfaceDark))
            .cornerRadius(10.dp)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entries.take(4).forEachIndexed { idx, entry ->
            val isIimc = entry.collegeId == SangharshApi.IIMC_ID
            Column(
                modifier = GlanceModifier.defaultWeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = shortMap[entry.collegeId] ?: entry.collegeId,
                    style = TextStyle(
                        color = ColorProvider(if (isIimc) Gold else TextMuted),
                        fontSize = 10.sp,
                        fontWeight = if (isIimc) FontWeight.Bold else FontWeight.Normal,
                    ),
                )
                Text(
                    text = "${entry.points} pt",
                    style = TextStyle(
                        color = ColorProvider(if (isIimc) Gold else TextPrimary),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                )
            }
            if (idx < 3) {
                Spacer(modifier = GlanceModifier.width(4.dp))
            }
        }
    }
}

@Composable
private fun MatchRow(sportName: String, match: MatchItem) {
    val isLive = match.status.equals("live", ignoreCase = true)
    val opponent = match.opponentOf(SangharshApi.IIMC_ID)
    val scoreOrTime = when {
        match.summary.isNotBlank() -> match.summary
        match.startTime.isNotBlank() -> "D${match.day} ${match.startTime}"
        else -> match.status
    }

    Row(
        modifier = GlanceModifier
            .fillMaxWidth()
            .background(ColorProvider(SurfaceDark))
            .cornerRadius(8.dp)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = sportName,
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(TextPrimary),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                ),
            )
            Text(
                text = "vs $opponent · ${match.matchType}",
                maxLines = 1,
                style = TextStyle(
                    color = ColorProvider(TextMuted),
                    fontSize = 10.sp,
                ),
            )
        }
        Spacer(modifier = GlanceModifier.width(6.dp))
        Text(
            text = if (isLive) "LIVE $scoreOrTime" else scoreOrTime,
            style = TextStyle(
                color = ColorProvider(if (isLive) LiveRed else Gold),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
            ),
        )
    }
}

private fun statusPriority(status: String): Int = when (status.lowercase()) {
    "live" -> 0
    "completed", "final", "finished" -> 1
    else -> 2
}

class RefreshAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters,
    ) {
        RefreshWorker.triggerNow(context)
    }
}

class SangharshWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = SangharshWidget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        RefreshWorker.schedulePeriodic(context)
        RefreshWorker.triggerNow(context)
    }
}
