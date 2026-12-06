package com.adasudut.app.ui.main

import com.adasudut.app.data.model.Argument
import com.adasudut.app.data.model.Rebuttal

/** Argumen beserta ringkasan sanggahannya (null = belum dimuat atau gagal dimuat). */
data class ArgumentUi(
    val argument: Argument,
    val rebuttalCount: Long? = null,
    val latestRebuttal: Rebuttal? = null,
    /** True jika pengguna saat ini boleh menyanggah argumen ini (tombol Sanggah tampil). */
    val canRebut: Boolean = false
)