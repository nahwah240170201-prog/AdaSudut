package com.adasudut.app.data.model

data class LeaderboardEntry(
    val uid: String,
    val name: String,
    val points: Long,
    val isMe: Boolean
)

data class RankedEntry(val rank: Int, val entry: LeaderboardEntry)

/** rows = lima besar, ditambah barismu sendiri jika di luar lima besar. */
data class LeaderboardData(
    val rows: List<RankedEntry>,
    val meRanked: Boolean
)