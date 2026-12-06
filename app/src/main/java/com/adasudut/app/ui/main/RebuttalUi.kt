package com.adasudut.app.ui.main

import com.adasudut.app.data.model.Rebuttal
import com.adasudut.app.data.model.Reply

/** Sanggahan beserta balasannya dan aksi apa saja yang boleh dilakukan pengguna saat ini. */
data class RebuttalUi(
    val rebuttal: Rebuttal,
    val replies: List<Reply> = emptyList(),
    val canReply: Boolean = false,
    val canReport: Boolean = false
)