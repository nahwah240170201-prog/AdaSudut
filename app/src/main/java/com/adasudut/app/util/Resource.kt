package com.adasudut.app.util

import androidx.annotation.StringRes

/** Pembungkus status operasi: loading, berhasil, atau gagal (dengan pesan dari strings.xml). */
sealed class Resource<out T> {
    data object Loading : Resource<Nothing>()
    data class Success<T>(val data: T) : Resource<T>()
    data class Error(@StringRes val messageRes: Int) : Resource<Nothing>()
}