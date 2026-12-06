package com.adasudut.app.util

import com.google.android.gms.tasks.Task
import com.google.firebase.FirebaseNetworkException
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

private const val WRITE_TIMEOUT_MS = 20_000L

/**
 * Menunggu Task selesai paling lama [timeoutMs]. Tanpa batas waktu, penulisan Firestore
 * saat offline bisa membuat layar memutar loading selamanya.
 */
suspend fun Task<*>.awaitWithTimeout(timeoutMs: Long = WRITE_TIMEOUT_MS) {
    val finished = withTimeoutOrNull(timeoutMs) {
        await()
        true
    }
    if (finished != true) throw FirebaseNetworkException("Waktu tunggu habis")
}