package com.joka.sangharshwidget.data

data class Snapshot(
    val updatedAt: String,
    val colleges: List<College>,
    val sports: List<Sport>,
    val matches: List<MatchItem>,
    val leaderboard: List<LeaderboardEntry>,
)

data class College(
    val id: String,
    val name: String,
    val short: String,
    val colorHex: String,
)

data class Sport(
    val id: String,
    val name: String,
    val gender: String,
) {
    val displayName: String
        get() = if (gender.isBlank()) name else "$name ($gender)"
}

data class MatchItem(
    val id: String,
    val sportId: String,
    val day: Int,
    val startTime: String,
    val label: String,
    val teamA: String,
    val teamB: String,
    val matchType: String,
    val status: String,
    val summary: String,
    val winner: String?,
) {
    fun involvesTeam(teamId: String): Boolean = teamA == teamId || teamB == teamId

    fun opponentOf(teamId: String): String = when (teamId) {
        teamA -> teamB
        teamB -> teamA
        else -> "$teamA vs $teamB"
    }
}

data class LeaderboardEntry(
    val collegeId: String,
    val gold: Int,
    val silver: Int,
    val bronze: Int,
    val fourth: Int,
    val points: Int,
)
