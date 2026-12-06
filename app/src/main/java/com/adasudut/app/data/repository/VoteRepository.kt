package com.adasudut.app.data.repository

import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.VoteSide
import com.adasudut.app.util.Resource
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class VoteRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private fun topicRef(topicId: String): DocumentReference =
        db.collection(FirestoreCollections.TOPICS).document(topicId)

    private fun voteRef(topicId: String, uid: String): DocumentReference =
        topicRef(topicId).collection(FirestoreCollections.VOTES).document(uid)

    /** Mengembalikan sisi suara pengguna saat ini, atau null jika belum memilih. */
    suspend fun getMyVote(topicId: String): Resource<VoteSide?> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val doc = voteRef(topicId, user.uid).get().await()
            val side = if (doc.exists()) VoteSide.fromValue(doc.getString("sisiAkhir")) else null
            Resource.Success(side)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /**
     * Menyimpan suara dan memperbarui penghitung topik dalam satu transaksi.
     * Memilih sisi yang sama dua kali tidak mengubah apa pun.
     */
    suspend fun castVote(topicId: String, side: VoteSide): Resource<VoteSide> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val voteRef = voteRef(topicId, user.uid)

            db.runTransaction(Transaction.Function<Boolean> { tx ->
                // Semua pembacaan harus dilakukan sebelum penulisan
                val topicSnap = tx.get(topicRef)
                val voteSnap = tx.get(voteRef)

                if (!topicSnap.exists()) {
                    throw FirebaseFirestoreException(
                        "Topik tidak ditemukan",
                        FirebaseFirestoreException.Code.NOT_FOUND
                    )
                }
                val active = topicSnap.getString("status") == Topic.STATUS_ACTIVE
                val closesAt = topicSnap.getLong("tanggalTutup") ?: 0L
                if (!active || closesAt <= System.currentTimeMillis()) {
                    throw FirebaseFirestoreException(
                        "Ruang sudah ditutup",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION
                    )
                }

                var pro = topicSnap.getLong("jumlahPro") ?: 0L
                var kontra = topicSnap.getLong("jumlahKontra") ?: 0L
                val previous = if (voteSnap.exists()) {
                    VoteSide.fromValue(voteSnap.getString("sisiAkhir"))
                } else {
                    null
                }

                if (previous != side) {
                    when (previous) {
                        VoteSide.PRO -> pro -= 1
                        VoteSide.KONTRA -> kontra -= 1
                        null -> Unit
                    }
                    when (side) {
                        VoteSide.PRO -> pro += 1
                        VoteSide.KONTRA -> kontra += 1
                    }

                    tx.update(
                        topicRef,
                        mapOf<String, Any>("jumlahPro" to pro, "jumlahKontra" to kontra)
                    )
                    if (voteSnap.exists()) {
                        tx.update(
                            voteRef,
                            mapOf<String, Any>(
                                "sisiAkhir" to side.value,
                                "waktu" to FieldValue.serverTimestamp()
                            )
                        )
                    } else {
                        tx.set(
                            voteRef,
                            mapOf<String, Any>(
                                "sisiAwal" to side.value,
                                "sisiAkhir" to side.value,
                                "waktu" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                true
            }).await()

            Resource.Success(side)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }
}