package com.adasudut.app.data.model

data class UserProfile(
    val uid: String,
    val nama: String,
    val username: String,
    val email: String,
    val poin: Long,
    val streak: Long,
    val badge: List<String>
)