package com.adasudut.app.data.repository

import android.util.Log
import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.LeaderboardData
import com.adasudut.app.data.model.LeaderboardEntry
import com.adasudut.app.data.model.PointRules
import com.adasudut.app.data.model.RankedEntry
import com.adasudut.app.data.model.Topic
import com.adasudut.app.util.Resource
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.tasks.await

class LeaderboardRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private class Score(var name: String, var points: Long = 0L)

    /** Peringkat 7 hari terakhir, dihitung dari argumen, sanggahan, dan topik yang dibuat dalam rentang itu. */
    suspend fun getWeekly(): Resource<LeaderboardData> {
        val me = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val since = System.currentTimeMillis() - WEEK_MILLIS

            val (arguments, topics, rebuttals) = coroutineScope {
                val argumentsJob = async {
                    db.collectionGroup(FirestoreCollections.ARGUMENTS)
                        .whereGreaterThanOrEqualTo("dibuat", since)
                        .limit(MAX_DOCS)
                        .get()
                        .await()
                }
                val topicsJob = async {
                    db.collection(FirestoreCollections.TOPICS)
                        .whereGreaterThanOrEqualTo("dibuat", since)
                        .limit(MAX_DOCS)
                        .get()
                        .await()
                }
                // Tambahan: kegagalannya (mis. indeks belum ada) tidak boleh merusak peringkat
                val rebuttalsJob = async {
                    try {
                        db.collectionGroup(FirestoreCollections.REBUTTALS)
                            .whereGreaterThanOrEqualTo("dibuat", since)
                            .limit(MAX_DOCS)
                            .get()
                            .await()
                            .documents
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Log.w(TAG, "Sanggahan tidak ikut peringkat (cek indeks 'rebuttals')", e)
                        emptyList<DocumentSnapshot>()
                    }
                }
                Triple(argumentsJob.await(), topicsJob.await(), rebuttalsJob.await())
            }

            val scores = HashMap<String, Score>()

            arguments.documents.forEach { doc ->
                if (doc.getBoolean("dihapus") == true) return@forEach
                val uid = doc.getString("penulisId")?.takeIf { it.isNotBlank() }
                    ?: return@forEach
                val score = scores.getOrPut(uid) { Score(doc.getString("penulisNama").orEmpty()) }
                score.points += PointRules.PER_ARGUMENT +
                    PointRules.PER_CONVINCING * (doc.getLong("jumlahMeyakinkan") ?: 0L)
            }

            rebuttals.forEach { doc ->
                val uid = doc.getString("penulisId")?.takeIf { it.isNotBlank() }
                    ?: return@forEach
                val score = scores.getOrPut(uid) { Score(doc.getString("penulisNama").orEmpty()) }
                score.points += PointRules.PER_REBUTTAL
            }

            topics.documents.forEach { doc ->
                // Topik resmi dibuat oleh AdaSudut, bukan pengguna, jadi tidak ikut peringkat
                if (doc.getString("tipe") == Topic.TYPE_OFFICIAL) return@forEach
                val uid = doc.getString("pembuatId")?.takeIf { it.isNotBlank() }
                    ?: return@forEach
                val score = scores.getOrPut(uid) { Score(doc.getString("pembuatNama").orEmpty()) }
                score.points += PointRules.PER_TOPIC
            }

            val ranked = scores
                .map { (uid, score) ->
                    LeaderboardEntry(uid, score.name, score.points, uid == me.uid)
                }
                .filter { it.points > 0L }
                .sortedWith(
                    compareByDescending<LeaderboardEntry> { it.points }
                        .thenBy { it.name.lowercase() }
                )
                .mapIndexed { index, entry -> RankedEntry(index + 1, entry) }

            val top = ranked.take(TOP_COUNT)
            val mine = ranked.firstOrNull { it.entry.isMe }
            val rows = if (mine != null && mine !in top) top + mine else top

            Resource.Success(LeaderboardData(rows, mine != null))
        } catch (e: CancellationException) {
            throw e
        } catch (e: FirebaseFirestoreException) {
            // Pesan lengkapnya (termasuk tautan pembuatan indeks) bisa dilihat lewat adb logcat
            Log.w(TAG, "Gagal memuat peringkat", e)
            if (e.code == FirebaseFirestoreException.Code.FAILED_PRECONDITION) {
                Resource.Error(R.string.error_leaderboard_index)
            } else {
                Resource.Error(e.toErrorRes())
            }
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    private companion object {
        const val TAG = "Leaderboard"
        const val WEEK_MILLIS = 7L * 24 * 60 * 60 * 1000
        const val MAX_DOCS = 500L
        const val TOP_COUNT = 5
    }
}