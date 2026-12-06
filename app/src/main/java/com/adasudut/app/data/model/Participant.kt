package com.adasudut.app.data.model

/** Keikutsertaan seorang pengguna di sebuah ruang: sisi debat dan pemakaian jatahnya. */
data class Participant(
    val side: VoteSide,
    val jumlahArgumen: Long,
    val jumlahSanggahan: Long
)