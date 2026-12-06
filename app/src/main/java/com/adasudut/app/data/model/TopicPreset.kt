package com.adasudut.app.data.model

import androidx.annotation.StringRes
import com.adasudut.app.R

/** Preset aturan ruang. batasPeserta 0 berarti tanpa batas. */
enum class TopicPreset(
    @StringRes val labelRes: Int,
    val batasPeserta: Long,
    val batasArgumen: Long,
    val batasSanggahan: Long
) {
    SANTAI(R.string.preset_santai, 0L, 3L, 10L),
    STANDAR(R.string.preset_standar, 0L, 1L, 3L),
    ARENA(R.string.preset_arena, 10L, 1L, 2L);

    companion object {
        fun fromName(name: String): TopicPreset =
            entries.firstOrNull { it.name == name } ?: STANDAR
    }
}