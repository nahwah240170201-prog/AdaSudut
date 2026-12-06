package com.adasudut.app.data.model

/** Balasan atas sebuah sanggahan, ditulis oleh penulis argumen atau penulis sanggahan. */
data class Reply(
    val id: String = "",
    val penulisId: String = "",
    val penulisNama: String = "",
    val isi: String = "",
    val dibuat: Long = 0L
)