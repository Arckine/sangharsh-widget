package com.joka.sangharshwidget.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "sangharsh_widget_prefs")

data class WidgetSettings(
    val selectedSportIds: Set<String> = emptySet(),
    val showLeaderboard: Boolean = true,
    val cachedJson: String? = null,
    val lastUpdatedLabel: String = "",
)

object WidgetPrefs {
    private val KEY_SPORTS = stringSetPreferencesKey("selected_sport_ids")
    private val KEY_SHOW_LEADERBOARD = booleanPreferencesKey("show_leaderboard")
    private val KEY_CACHED_JSON = stringPreferencesKey("cached_snapshot_json")
    private val KEY_LAST_UPDATED = stringPreferencesKey("last_updated_label")

    fun observe(context: Context): Flow<WidgetSettings> =
        context.dataStore.data.map { prefs ->
            WidgetSettings(
                selectedSportIds = prefs[KEY_SPORTS] ?: emptySet(),
                showLeaderboard = prefs[KEY_SHOW_LEADERBOARD] ?: true,
                cachedJson = prefs[KEY_CACHED_JSON],
                lastUpdatedLabel = prefs[KEY_LAST_UPDATED] ?: "",
            )
        }

    suspend fun get(context: Context): WidgetSettings = observe(context).first()

    suspend fun setSelectedSports(context: Context, sportIds: Set<String>) {
        context.dataStore.edit { it[KEY_SPORTS] = sportIds }
    }

    suspend fun setShowLeaderboard(context: Context, show: Boolean) {
        context.dataStore.edit { it[KEY_SHOW_LEADERBOARD] = show }
    }

    suspend fun saveSnapshot(context: Context, rawJson: String, updatedLabel: String) {
        context.dataStore.edit {
            it[KEY_CACHED_JSON] = rawJson
            it[KEY_LAST_UPDATED] = updatedLabel
        }
    }
}
