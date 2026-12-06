package com.adasudut.app.data.repository

import android.util.Log
import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.ProfileStats
import com.adasudut.app.util.Resource
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.AggregateSource
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class ProfileStatsRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Menghitung statistik dari semua argumen milik pengguna (query lintas topik). */
    suspend fun getStats(): Resource<ProfileStats> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val snapshot = db.collectionGroup(FirestoreCollections.ARGUMENTS)
                .whereEqualTo("penulisId", user.uid)
                .limit(MAX_ARGUMENTS)
                .get()
                .await()

            var convincing = 0L
            var argumentCount = 0L
            val days = HashSet<Long>()
            snapshot.documents.forEach { doc ->
                // Argumen yang sudah dihapus penulisnya tidak dihitung
                if (doc.getBoolean("dihapus") == true) return@forEach
                argumentCount++
                convincing += doc.getLong("jumlahMeyakinkan") ?: 0L
                val created = doc.getLong("dibuat") ?: 0L
                if (created > 0L) days.add(localDay(created))
            }

            Resource.Success(
                ProfileStats(
                    argumentCount = argumentCount,
                    convincingReceived = convincing,
                    streak = streakOf(days),
                    rebuttalCount = countMyRebuttals(user.uid)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            // Pesan lengkapnya (termasuk tautan pembuatan indeks) bisa dilihat lewat adb logcat
            Log.w(TAG, "Gagal memuat statistik profil", e)
            if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                Resource.Error(R.string.error_stats_index)
            } else {
                Resource.Error(e.toErrorRes())
            }
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /**
     * Jumlah sanggahan yang ditulis pengguna (untuk poin). Bersifat tambahan: jika gagal
     * (misalnya indeks Firestore belum dibuat), dianggap 0 supaya statistik lain tetap tampil.
     */
    private suspend fun countMyRebuttals(uid: String): Long = try {
        db.collectionGroup(FirestoreCollections.REBUTTALS)
            .whereEqualTo("penulisId", uid)
            .count()
            .get(AggregateSource.SERVER)
            .await()
            .count
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Gagal menghitung sanggahan (cek indeks collection group 'rebuttals')", e)
        0L
    }

    private fun localDay(millis: Long): Long =
        Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate().toEpochDay()

    /** Jumlah hari berturut-turut yang berakhir hari ini (atau kemarin, jika hari ini belum menulis). */
    private fun streakOf(days: Set<Long>): Int {
        val today = LocalDate.now().toEpochDay()
        var cursor = when {
            today in days -> today
            (today - 1) in days -> today - 1
            else -> return 0
        }
        var count = 0
        while (cursor in days) {
            count++
            cursor--
        }
        return count
    }

    private companion object {
        const val TAG = "ProfileStats"
        const val MAX_ARGUMENTS = 500L
    }
}