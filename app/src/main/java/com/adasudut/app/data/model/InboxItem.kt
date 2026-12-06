package com.adasudut.app.data.model

/** Satu pemberitahuan aktivitas debat: argumenmu disanggah, atau sanggahan dibalas. */
data class InboxItem(
    val id: String = "",
    val tipe: String = "",
    val topicId: String = "",
    val argId: String = "",
    val dari: String = "",
    val klaim: String = "",
    val dibuat: Long = 0L
) {
    companion object {
        const val TYPE_REBUTTAL = "sanggahan"
        const val TYPE_REPLY = "balasan"
    }
}