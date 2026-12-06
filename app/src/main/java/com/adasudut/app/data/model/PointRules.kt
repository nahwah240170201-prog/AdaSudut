package com.adasudut.app.data.model

/** Aturan poin dan level. Semua poin dihitung dari data, tidak pernah disimpan. */
object PointRules {
    const val PER_TOPIC = 5L
    const val PER_ARGUMENT = 10L
    const val PER_CONVINCING = 3L
    const val PER_REBUTTAL = 2L
    const val PER_LEVEL = 100L

    fun total(topics: Long, arguments: Long, convincing: Long, rebuttals: Long = 0L): Long =
        topics * PER_TOPIC + arguments * PER_ARGUMENT +
            convincing * PER_CONVINCING + rebuttals * PER_REBUTTAL

    fun levelOf(points: Long): Int = (points / PER_LEVEL).toInt() + 1

    fun progressInLevel(points: Long): Int = (points % PER_LEVEL).toInt()

    fun pointsToNext(points: Long): Long = PER_LEVEL - points % PER_LEVEL
}