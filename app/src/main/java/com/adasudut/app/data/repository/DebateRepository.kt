package com.adasudut.app.data.repository

import androidx.annotation.StringRes
import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.Rebuttal
import com.adasudut.app.data.model.Reply
import com.adasudut.app.data.model.Topic
import com.adasudut.app.util.Resource
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.AggregateSource
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Hasil menilai argumen: apakah sekarang dinilai meyakinkan, dan jumlah terbarunya. */
data class ConvincingResult(val convinced: Boolean, val count: Long)

/** Ringkasan sanggahan sebuah argumen: jumlah dan sanggahan terbaru. */
data class RebuttalPreview(val count: Long, val latest: Rebuttal?)
/** Operasi pada satu argumen: sanggahan dan penilaian "Meyakinkan". */
class DebateRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Hasil percobaan di dalam transaksi (tanpa melempar exception). */
    private sealed interface TxResult {
        data class Convinced(val result: ConvincingResult) : TxResult
        data object Posted : TxResult
        data class Rejected(@StringRes val messageRes: Int) : TxResult
    }

    private fun topicRef(topicId: String): DocumentReference =
        db.collection(FirestoreCollections.TOPICS).document(topicId)

    private fun argumentRef(topicId: String, argId: String): DocumentReference =
        topicRef(topicId).collection(FirestoreCollections.ARGUMENTS).document(argId)

    private fun participantRef(topicId: String, uid: String): DocumentReference =
        topicRef(topicId).collection(FirestoreCollections.PARTICIPANTS).document(uid)

    private fun rebuttalsRef(topicId: String, argId: String) =
        argumentRef(topicId, argId).collection(FirestoreCollections.REBUTTALS)

    private fun convincingRef(topicId: String, argId: String, uid: String): DocumentReference =
        argumentRef(topicId, argId).collection(FirestoreCollections.CONVINCING).document(uid)

    /**
     * Mengambil jumlah dan sanggahan terbaru untuk tiap argumen, secara paralel.
     * Bersifat tambahan: argumen yang gagal dimuat ringkasannya dilewati tanpa error.
     */
    suspend fun getRebuttalPreviews(
        topicId: String,
        argIds: List<String>
    ): Map<String, RebuttalPreview> = coroutineScope {
        argIds.take(MAX_PREVIEWS).map { argId ->
            async {
                try {
                    val collection = rebuttalsRef(topicId, argId)
                    val latest = collection
                        .orderBy("dibuat", Query.Direction.DESCENDING)
                        .limit(1)
                        .get()
                        .await()
                        .documents
                        .firstOrNull()
                        ?.toRebuttal()
                    val count = collection.count().get(AggregateSource.SERVER).await().count
                    argId to RebuttalPreview(count, latest)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull().toMap()
    }
    suspend fun getRebuttals(topicId: String, argId: String): Resource<List<Rebuttal>> = try {
        val snapshot = rebuttalsRef(topicId, argId)
            .orderBy("dibuat", Query.Direction.ASCENDING)
            .limit(MAX_REBUTTALS)
            .get()
            .await()
        Resource.Success(snapshot.documents.mapNotNull { it.toRebuttal() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    /** True jika pengguna saat ini sudah menilai argumen ini meyakinkan. */
    suspend fun hasConvinced(topicId: String, argId: String): Resource<Boolean> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val doc = convincingRef(topicId, argId, user.uid).get().await()
            Resource.Success(doc.exists())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /** Menilai atau membatalkan penilaian "Meyakinkan" dalam satu transaksi. */
    suspend fun toggleConvincing(topicId: String, argId: String): Resource<ConvincingResult> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val argumentRef = argumentRef(topicId, argId)
            val convincingRef = convincingRef(topicId, argId, user.uid)

            val outcome: TxResult = db.runTransaction(Transaction.Function<TxResult> { tx ->
                attemptToggle(tx, topicRef, argumentRef, convincingRef, user.uid)
            }).await()

            when (outcome) {
                is TxResult.Convinced -> Resource.Success(outcome.result)
                is TxResult.Rejected -> Resource.Error(outcome.messageRes)
                TxResult.Posted -> Resource.Error(R.string.error_unknown)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /**
     * Menulis sanggahan dalam satu transaksi: ruang harus aktif, penulis sudah bergabung,
     * sisinya berlawanan dengan argumen, dan jatah sanggahannya belum habis.
     */
    suspend fun postRebuttal(topicId: String, argId: String, isi: String): Resource<Unit> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val argumentRef = argumentRef(topicId, argId)
            val participantRef = participantRef(topicId, user.uid)
            val rebuttalRef = rebuttalsRef(topicId, argId).document()

            val outcome: TxResult = db.runTransaction(Transaction.Function<TxResult> { tx ->
                attemptRebuttal(tx, topicRef, argumentRef, participantRef, rebuttalRef, user, isi.trim())
            }).await()

            when (outcome) {
                TxResult.Posted -> Resource.Success(Unit)
                is TxResult.Rejected -> Resource.Error(outcome.messageRes)
                is TxResult.Convinced -> Resource.Error(R.string.error_unknown)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    private fun attemptToggle(
        tx: Transaction,
        topicRef: DocumentReference,
        argumentRef: DocumentReference,
        convincingRef: DocumentReference,
        uid: String
    ): TxResult {
        // Semua pembacaan dilakukan sebelum penulisan
        val topicSnap = tx.get(topicRef)
        val argumentSnap = tx.get(argumentRef)
        val convincingSnap = tx.get(convincingRef)

        if (!topicSnap.exists() || !argumentSnap.exists()) {
            return TxResult.Rejected(R.string.error_argument_not_found)
        }
        if (!topicSnap.isOpen()) {
            return TxResult.Rejected(R.string.error_topic_closed)
        }
        if (argumentSnap.getString("penulisId") == uid) {
            return TxResult.Rejected(R.string.error_convince_own)
        }

        val count = argumentSnap.getLong("jumlahMeyakinkan") ?: 0L
        return if (convincingSnap.exists()) {
            val newCount = (count - 1).coerceAtLeast(0L)
            tx.delete(convincingRef)
            tx.update(argumentRef, mapOf<String, Any>("jumlahMeyakinkan" to newCount))
            TxResult.Convinced(ConvincingResult(convinced = false, count = newCount))
        } else {
            val newCount = count + 1
            tx.set(convincingRef, mapOf<String, Any>("waktu" to FieldValue.serverTimestamp()))
            tx.update(argumentRef, mapOf<String, Any>("jumlahMeyakinkan" to newCount))
            TxResult.Convinced(ConvincingResult(convinced = true, count = newCount))
        }
    }

    private fun attemptRebuttal(
        tx: Transaction,
        topicRef: DocumentReference,
        argumentRef: DocumentReference,
        participantRef: DocumentReference,
        rebuttalRef: DocumentReference,
        user: FirebaseUser,
        isi: String
    ): TxResult {
        // Semua pembacaan dilakukan sebelum penulisan
        val topicSnap = tx.get(topicRef)
        val argumentSnap = tx.get(argumentRef)
        val participantSnap = tx.get(participantRef)

        if (!topicSnap.exists() || !argumentSnap.exists()) {
            return TxResult.Rejected(R.string.error_argument_not_found)
        }
        if (!topicSnap.isOpen()) {
            return TxResult.Rejected(R.string.error_topic_closed)
        }
        if (!participantSnap.exists()) {
            return TxResult.Rejected(R.string.error_rebuttal_not_joined)
        }

        val mySide = participantSnap.getString("sisi")
            ?: return TxResult.Rejected(R.string.error_rebuttal_not_joined)
        if (mySide == argumentSnap.getString("sisi")) {
            return TxResult.Rejected(R.string.error_rebuttal_same_side)
        }

        val limit = topicSnap.getLong("batasSanggahan") ?: 3L
        val used = participantSnap.getLong("jumlahSanggahan") ?: 0L
        if (used >= limit) {
            return TxResult.Rejected(R.string.error_rebuttal_limit)
        }

        tx.update(participantRef, mapOf<String, Any>("jumlahSanggahan" to used + 1))
        tx.set(
            rebuttalRef,
            mapOf<String, Any>(
                "penulisId" to user.uid,
                "penulisNama" to user.displayName.orEmpty(),
                "sisi" to mySide,
                "isi" to isi,
                "dibuat" to System.currentTimeMillis()
            )
        )

        // Beri tahu penulis argumen (kecuali menyanggah argumen sendiri, yang tidak mungkin)
        val authorId = argumentSnap.getString("penulisId").orEmpty()
        if (authorId.isNotBlank() && authorId != user.uid) {
            tx.set(
                inboxRef(authorId).document(),
                inboxItem(
                    type = NOTIF_REBUTTAL,
                    topicId = topicRef.id,
                    argId = argumentRef.id,
                    from = user.displayName.orEmpty(),
                    claim = argumentSnap.getString("klaim").orEmpty()
                )
            )
        }
        return TxResult.Posted
    }

    // ---- Balasan atas sanggahan ----

    private fun inboxRef(uid: String) =
        db.collection(FirestoreCollections.USERS)
            .document(uid)
            .collection(FirestoreCollections.NOTIFICATIONS)

    private fun inboxItem(
        type: String,
        topicId: String,
        argId: String,
        from: String,
        claim: String
    ): Map<String, Any> = mapOf(
        "tipe" to type,
        "topicId" to topicId,
        "argId" to argId,
        "dari" to from,
        "klaim" to claim.take(80),
        "dibuat" to System.currentTimeMillis()
    )

    /** Mengambil balasan untuk tiap sanggahan secara paralel. Yang gagal dimuat dilewati. */
    suspend fun getReplies(
        topicId: String,
        argId: String,
        rebuttalIds: List<String>
    ): Map<String, List<Reply>> = coroutineScope {
        rebuttalIds.take(MAX_PREVIEWS * 2).map { rebuttalId ->
            async {
                try {
                    val docs = rebuttalsRef(topicId, argId)
                        .document(rebuttalId)
                        .collection(FirestoreCollections.REPLIES)
                        .orderBy("dibuat", Query.Direction.ASCENDING)
                        .limit(MAX_REPLIES)
                        .get()
                        .await()
                        .documents
                    rebuttalId to docs.mapNotNull { it.toReply() }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    null
                }
            }
        }.awaitAll().filterNotNull().filter { it.second.isNotEmpty() }.toMap()
    }

    /**
     * Membalas sebuah sanggahan. Hanya penulis argumen dan penulis sanggahan itu yang boleh
     * membalas, sehingga terjadi debat dua arah. Pihak lainnya mendapat notifikasi.
     */
    suspend fun postReply(
        topicId: String,
        argId: String,
        rebuttalId: String,
        isi: String
    ): Resource<Unit> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val argumentRef = argumentRef(topicId, argId)
            val rebuttalRef = rebuttalsRef(topicId, argId).document(rebuttalId)
            val replyRef = rebuttalRef.collection(FirestoreCollections.REPLIES).document()

            val rejected: Int? = db.runTransaction(Transaction.Function<Int?> { tx ->
                val topicSnap = tx.get(topicRef)
                val argumentSnap = tx.get(argumentRef)
                val rebuttalSnap = tx.get(rebuttalRef)

                if (!topicSnap.exists() || !argumentSnap.exists() || !rebuttalSnap.exists()) {
                    return@Function R.string.error_argument_not_found
                }
                if (!topicSnap.isOpen()) return@Function R.string.error_topic_closed

                val authorId = argumentSnap.getString("penulisId").orEmpty()
                val rebutterId = rebuttalSnap.getString("penulisId").orEmpty()
                if (user.uid != authorId && user.uid != rebutterId) {
                    return@Function R.string.error_reply_not_allowed
                }

                tx.set(
                    replyRef,
                    mapOf<String, Any>(
                        "penulisId" to user.uid,
                        "penulisNama" to user.displayName.orEmpty(),
                        "isi" to isi.trim(),
                        "dibuat" to System.currentTimeMillis()
                    )
                )

                // Beri tahu pihak yang satunya lagi
                val target = if (user.uid == authorId) rebutterId else authorId
                if (target.isNotBlank() && target != user.uid) {
                    tx.set(
                        inboxRef(target).document(),
                        inboxItem(
                            type = NOTIF_REPLY,
                            topicId = topicId,
                            argId = argId,
                            from = user.displayName.orEmpty(),
                            claim = argumentSnap.getString("klaim").orEmpty()
                        )
                    )
                }
                null
            }).await()
            if (rejected == null) Resource.Success(Unit) else Resource.Error(rejected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    private fun DocumentSnapshot.toReply(): Reply? {
        if (!exists()) return null
        return Reply(
            id = id,
            penulisId = getString("penulisId").orEmpty(),
            penulisNama = getString("penulisNama").orEmpty(),
            isi = getString("isi").orEmpty(),
            dibuat = getLong("dibuat") ?: 0L
        )
    }

    private fun DocumentSnapshot.isOpen(): Boolean =
        getString("status") == Topic.STATUS_ACTIVE &&
            (getLong("tanggalTutup") ?: 0L) > System.currentTimeMillis()

    private fun DocumentSnapshot.toRebuttal(): Rebuttal? {
        if (!exists()) return null
        return Rebuttal(
            id = id,
            penulisId = getString("penulisId").orEmpty(),
            penulisNama = getString("penulisNama").orEmpty(),
            sisi = getString("sisi").orEmpty(),
            isi = getString("isi").orEmpty(),
            dibuat = getLong("dibuat") ?: 0L
        )
    }

    private companion object {
        const val MAX_REBUTTALS = 100L
        const val MAX_PREVIEWS = 40
        const val MAX_REPLIES = 50L
        const val NOTIF_REBUTTAL = "sanggahan"
        const val NOTIF_REPLY = "balasan"
    }
}