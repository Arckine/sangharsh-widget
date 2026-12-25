package com.joka.sangharshwidget.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object SangharshApi {
    const val SNAPSHOT_URL = "https://sangharsh-2027.sangharsh-iimcal.workers.dev/api/snapshot"
    const val IIMC_ID = "IIMC"

    suspend fun fetchRawSnapshot(): String = withContext(Dispatchers.IO) {
        val conn = (URL(SNAPSHOT_URL).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 10_000
            setRequestProperty("Accept", "application/json")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code from Sangharsh API")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    fun parseSnapshot(rawJson: String): Snapshot {
        val root = JSONObject(rawJson)

        val colleges = buildList {
            val arr = root.optJSONArray("colleges") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    College(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        short = obj.optString("short"),
                        colorHex = obj.optString("color", "#c9a96a"),
                    )
                )
            }
        }

        val sports = buildList {
            val arr = root.optJSONArray("sports") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    Sport(
                        id = obj.optString("id"),
                        name = obj.optString("name"),
                        gender = obj.optString("gender"),
                    )
                )
            }
        }

        val matches = buildList {
            val arr = root.optJSONArray("matches") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    MatchItem(
                        id = obj.optString("id"),
                        sportId = obj.optString("sport_id"),
                        day = obj.optInt("day", 1),
                        startTime = obj.optString("start_time"),
                        label = obj.optString("label"),
                        teamA = obj.optString("team_a"),
                        teamB = obj.optString("team_b"),
                        matchType = obj.optString("match_type"),
                        status = obj.optString("status", "pending"),
                        summary = obj.optString("summary"),
                        winner = obj.optString("winner").takeIf { it.isNotBlank() && it != "null" },
                    )
                )
            }
        }

        val leaderboard = buildList {
            val lbObj = root.optJSONObject("leaderboard") ?: return@buildList
            val arr = lbObj.optJSONArray("colleges") ?: return@buildList
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                add(
                    LeaderboardEntry(
                        collegeId = obj.optString("college_id"),
                        gold = obj.optInt("gold", 0),
                        silver = obj.optInt("silver", 0),
                        bronze = obj.optInt("bronze", 0),
                        fourth = obj.optInt("fourth", 0),
                        points = obj.optInt("points", 0),
                    )
                )
            }
        }.sortedWith(
            compareByDescending<LeaderboardEntry> { it.points }
                .thenByDescending { it.gold }
                .thenByDescending { it.silver }
                .thenByDescending { it.bronze }
        )

        return Snapshot(
            updatedAt = root.optString("at"),
            colleges = colleges,
            sports = sports,
            matches = matches,
            leaderboard = leaderboard,
        )
    }
}
