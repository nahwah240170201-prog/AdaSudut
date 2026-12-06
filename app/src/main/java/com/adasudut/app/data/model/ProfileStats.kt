package com.adasudut.app.data.model

/** Ringkasan aktivitas debat seorang pengguna, dihitung dari argumen yang ia tulis. */
data class ProfileStats(
    val argumentCount: Long,
    val convincingReceived: Long,
    val streak: Int,
    val rebuttalCount: Long = 0L
)