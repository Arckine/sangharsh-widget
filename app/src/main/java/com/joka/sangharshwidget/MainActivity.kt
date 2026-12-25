package com.joka.sangharshwidget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import com.joka.sangharshwidget.data.SangharshApi
import com.joka.sangharshwidget.data.WidgetPrefs
import com.joka.sangharshwidget.data.WidgetSettings
import com.joka.sangharshwidget.widget.RefreshWorker
import com.joka.sangharshwidget.widget.SangharshWidget
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val BgDark = Color(0xFF120609)
private val SurfaceDark = Color(0xFF211016)
private val Gold = Color(0xFFC9A96A)
private val TextPrimary = Color(0xFFF6EFE6)
private val TextMuted = Color(0xFFB5A59A)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        RefreshWorker.schedulePeriodic(this)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Gold,
                    background = BgDark,
                    surface = SurfaceDark,
                    onBackground = TextPrimary,
                    onSurface = TextPrimary,
                )
            ) {
                SettingsScreen()
            }
        }
    }
}

@Composable
private fun SettingsScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val settings by WidgetPrefs.observe(context).collectAsState(initial = WidgetSettings())

    var statusText by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }

    val snapshot = remember(settings.cachedJson) {
        settings.cachedJson?.let { runCatching { SangharshApi.parseSnapshot(it) }.getOrNull() }
    }

    suspend fun refreshNow() {
        isRefreshing = true
        statusText = "Fetching live scores..."
        try {
            val raw = SangharshApi.fetchRawSnapshot()
            val stamp = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
            WidgetPrefs.saveSnapshot(context, raw, stamp)
            SangharshWidget().updateAll(context)
            statusText = "Updated at $stamp"
        } catch (e: Exception) {
            statusText = "Failed: ${e.message ?: "network error"}"
        } finally {
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        if (settings.cachedJson == null) {
            refreshNow()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark)
            .padding(16.dp),
    ) {
        Text(
            text = "Sangharsh ’27 · IIM Calcutta",
            color = Gold,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
        )
        Text(
            text = "Choose which IIM C sports appear on your home screen widget.",
            color = TextMuted,
            fontSize = 13.sp,
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Leaderboard toggle
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceDark, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Show overall leaderboard", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                Text("Displays IIM A / B / C / L points at top of widget", color = TextMuted, fontSize = 12.sp)
            }
            Switch(
                checked = settings.showLeaderboard,
                onCheckedChange = { checked ->
                    scope.launch {
                        WidgetPrefs.setShowLeaderboard(context, checked)
                        SangharshWidget().updateAll(context)
                    }
                },
                colors = SwitchDefaults.colors(checkedTrackColor = Gold, checkedThumbColor = BgDark),
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Refresh button + status
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = { scope.launch { refreshNow() } },
                enabled = !isRefreshing,
                colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = BgDark),
            ) {
                Text(if (isRefreshing) "Refreshing..." else "Refresh now", fontWeight = FontWeight.Bold)
            }
            if (statusText.isNotBlank()) {
                Text(statusText, color = TextMuted, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Sports filter header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = if (settings.selectedSportIds.isEmpty()) "IIM C Sports (All)" else "IIM C Sports (${settings.selectedSportIds.size})",
                color = Gold,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
            )
            TextButton(
                onClick = {
                    scope.launch {
                        WidgetPrefs.setSelectedSports(context, emptySet())
                        SangharshWidget().updateAll(context)
                    }
                }
            ) {
                Text("Clear (All)", color = TextMuted)
            }
        }

        val sports = snapshot?.sports.orEmpty()
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            items(sports, key = { it.id }) { sport ->
                val checked = sport.id in settings.selectedSportIds
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SurfaceDark, RoundedCornerShape(10.dp))
                        .clickable {
                            scope.launch {
                                val next = settings.selectedSportIds.toMutableSet().apply {
                                    if (checked) remove(sport.id) else add(sport.id)
                                }
                                WidgetPrefs.setSelectedSports(context, next)
                                SangharshWidget().updateAll(context)
                            }
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { isChecked ->
                            scope.launch {
                                val next = settings.selectedSportIds.toMutableSet().apply {
                                    if (isChecked) add(sport.id) else remove(sport.id)
                                }
                                WidgetPrefs.setSelectedSports(context, next)
                                SangharshWidget().updateAll(context)
                            }
                        },
                        colors = CheckboxDefaults.colors(checkedColor = Gold, checkmarkColor = BgDark),
                    )
                    Text(sport.displayName, color = TextPrimary, fontSize = 14.sp)
                }
            }
        }
    }
}
