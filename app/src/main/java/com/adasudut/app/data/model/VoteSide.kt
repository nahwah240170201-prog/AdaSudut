package com.adasudut.app.data.model

import androidx.annotation.StringRes
import com.adasudut.app.R

enum class VoteSide(val value: String, @StringRes val labelRes: Int) {
    PRO("pro", R.string.vote_pro),
    KONTRA("kontra", R.string.vote_kontra);

    companion object {
        fun fromValue(value: String?): VoteSide? = entries.firstOrNull { it.value == value }
    }
}