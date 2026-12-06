package com.adasudut.app.util

/** Username ditulis dengan awalan @; nama lengkap yang mengandung spasi dibiarkan apa adanya. */
fun displayHandle(name: String): String = when {
    name.isBlank() -> ""
    name.any { it.isWhitespace() } -> name
    else -> "@$name"
}

fun initialOf(name: String): String = name.trim().take(1).uppercase()