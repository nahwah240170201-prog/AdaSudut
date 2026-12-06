package com.adasudut.app.ui.main

import com.adasudut.app.data.model.PointRules
import com.adasudut.app.data.model.ProfileStats
import com.adasudut.app.data.model.Topic

/** Data tambahan profil: statistik argumen dan topik buatan pengguna, beserta poin dan level turunannya. */
data class ProfileExtras(
    val stats: ProfileStats,
    val topics: List<Topic>
) {
    val topicCount: Long get() = topics.size.toLong()

    /** Poin dihitung dari data yang sudah divalidasi aturan Firestore, jadi tidak bisa diubah dari app. */
    val points: Long
        get() = PointRules.total(
            topicCount,
            stats.argumentCount,
            stats.convincingReceived,
            stats.rebuttalCount
        )

    val level: Int get() = PointRules.levelOf(points)
    val levelProgress: Int get() = PointRules.progressInLevel(points)
    val pointsToNextLevel: Long get() = PointRules.pointsToNext(points)
}