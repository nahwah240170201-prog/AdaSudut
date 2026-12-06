package com.adasudut.app.data.model

data class Topic(
    val id: String = "",
    val judul: String = "",
    val deskripsi: String = "",
    val kategori: String = "",
    val pembuatId: String = "",
    val pembuatNama: String = "",
    val tipe: String = TYPE_USER,
    val tanggalTampil: String = "",
    val tanggalTutup: Long = 0L,
    val status: String = STATUS_ACTIVE,
    val jumlahPro: Long = 0L,
    val jumlahKontra: Long = 0L,
    val preset: String = TopicPreset.STANDAR.name,
    val batasPeserta: Long = 0L,
    val batasArgumen: Long = 1L,
    val batasSanggahan: Long = 3L,
    val jumlahPeserta: Long = 0L,
    val dibuat: Long = 0L
) {
    val isOfficial: Boolean get() = tipe == TYPE_OFFICIAL

    /** Ruang masih aktif jika statusnya aktif dan waktu tutup belum lewat. */
    val isOpen: Boolean
        get() = status == STATUS_ACTIVE && tanggalTutup > System.currentTimeMillis()

    /** Kursi peserta habis (hanya berlaku jika ruang punya batas peserta). */
    val isFull: Boolean get() = batasPeserta > 0 && jumlahPeserta >= batasPeserta

    val totalVotes: Long get() = jumlahPro + jumlahKontra

    companion object {
        const val TYPE_USER = "pengguna"
        const val TYPE_OFFICIAL = "resmi"
        const val STATUS_ACTIVE = "aktif"
        const val STATUS_CLOSED = "selesai"
    }
}