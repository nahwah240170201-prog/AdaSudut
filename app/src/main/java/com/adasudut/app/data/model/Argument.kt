package com.adasudut.app.data.model

data class Argument(
    val id: String = "",
    val penulisId: String = "",
    val penulisNama: String = "",
    val sisi: String = "",
    val klaim: String = "",
    val alasan: String = "",
    val sumber: String = "",
    val jumlahMeyakinkan: Long = 0L,
    val dibuat: Long = 0L,
    val diedit: Long = 0L
)