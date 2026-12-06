package com.adasudut.app.data.repository

import androidx.annotation.StringRes
import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.Argument
import com.adasudut.app.data.model.Participant
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.VoteSide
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

class ArgumentRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Hasil percobaan menulis argumen di dalam transaksi (tanpa melempar exception). */
    private sealed interface PostOutcome {
        data class Posted(val participant: Participant) : PostOutcome
        data class Rejected(@StringRes val messageRes: Int) : PostOutcome
    }

    private fun topicRef(topicId: String): DocumentReference =
        db.collection(FirestoreCollections.TOPICS).document(topicId)

    private fun participantRef(topicId: String, uid: String): DocumentReference =
        topicRef(topicId).collection(FirestoreCollections.PARTICIPANTS).document(uid)

    private fun argumentsRef(topicId: String) =
        topicRef(topicId).collection(FirestoreCollections.ARGUMENTS)

    suspend fun getArgument(topicId: String, argId: String): Resource<Argument> = try {
        val argument = argumentsRef(topicId).document(argId).get().await().toArgument()
        if (argument != null) {
            Resource.Success(argument)
        } else {
            Resource.Error(R.string.error_argument_not_found)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }
    suspend fun getArguments(topicId: String): Resource<List<Argument>> = try {
        val snapshot = argumentsRef(topicId)
            .orderBy("dibuat", Query.Direction.DESCENDING)
            .limit(MAX_ARGUMENTS)
            .get()
            .await()
        Resource.Success(snapshot.documents.mapNotNull { it.toArgument() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    /** Mengembalikan keikutsertaan pengguna saat ini, atau null jika belum bergabung. */
    suspend fun getMyParticipation(topicId: String): Resource<Participant?> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val doc = participantRef(topicId, user.uid).get().await()
            Resource.Success(if (doc.exists()) doc.toParticipant() else null)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /**
     * Menulis argumen dalam satu transaksi: memeriksa ruang masih aktif, kuota peserta,
     * dan jatah argumen, lalu membuat dokumen peserta (jika baru), memperbarui penghitung,
     * dan menyimpan argumennya.
     */
    suspend fun postArgument(
        topicId: String,
        side: VoteSide,
        klaim: String,
        alasan: String,
        sumber: String
    ): Resource<Participant> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val participantRef = participantRef(topicId, user.uid)
            val argumentRef = argumentsRef(topicId).document()

            val outcome: PostOutcome = db.runTransaction(Transaction.Function<PostOutcome> { tx ->
                attemptPost(
                    tx, topicRef, participantRef, argumentRef, user, side,
                    klaim.trim(), alasan.trim(), sumber.trim()
                )
            }).await()

            when (outcome) {
                is PostOutcome.Posted -> Resource.Success(outcome.participant)
                is PostOutcome.Rejected -> Resource.Error(outcome.messageRes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    private fun attemptPost(
        tx: Transaction,
        topicRef: DocumentReference,
        participantRef: DocumentReference,
        argumentRef: DocumentReference,
        user: FirebaseUser,
        side: VoteSide,
        klaim: String,
        alasan: String,
        sumber: String
    ): PostOutcome {
        // Semua pembacaan dilakukan sebelum penulisan
        val topicSnap = tx.get(topicRef)
        val participantSnap = tx.get(participantRef)

        if (!topicSnap.exists()) {
            return PostOutcome.Rejected(R.string.error_topic_not_found)
        }

        val active = topicSnap.getString("status") == Topic.STATUS_ACTIVE
        val closesAt = topicSnap.getLong("tanggalTutup") ?: 0L
        if (!active || closesAt <= System.currentTimeMillis()) {
            return PostOutcome.Rejected(R.string.error_topic_closed)
        }

        val argumentLimit = topicSnap.getLong("batasArgumen") ?: 1L
        val seatLimit = topicSnap.getLong("batasPeserta") ?: 0L
        val joined = topicSnap.getLong("jumlahPeserta") ?: 0L

        val participant: Participant
        if (participantSnap.exists()) {
            val used = participantSnap.getLong("jumlahArgumen") ?: 0L
            if (used >= argumentLimit) {
                return PostOutcome.Rejected(R.string.error_argument_limit)
            }
            participant = Participant(
                side = VoteSide.fromValue(participantSnap.getString("sisi")) ?: side,
                jumlahArgumen = used + 1,
                jumlahSanggahan = participantSnap.getLong("jumlahSanggahan") ?: 0L
            )
            tx.update(
                participantRef,
                mapOf<String, Any>("jumlahArgumen" to participant.jumlahArgumen)
            )
        } else {
            if (seatLimit > 0 && joined >= seatLimit) {
                return PostOutcome.Rejected(R.string.error_room_full)
            }
            participant = Participant(side = side, jumlahArgumen = 1L, jumlahSanggahan = 0L)
            tx.set(
                participantRef,
                mapOf<String, Any>(
                    "sisi" to side.value,
                    "jumlahArgumen" to 1L,
                    "jumlahSanggahan" to 0L,
                    "waktuGabung" to FieldValue.serverTimestamp()
                )
            )
            tx.update(topicRef, mapOf<String, Any>("jumlahPeserta" to joined + 1))
        }

        tx.set(
            argumentRef,
            mapOf<String, Any>(
                "penulisId" to user.uid,
                "penulisNama" to user.displayName.orEmpty(),
                "sisi" to participant.side.value,
                "klaim" to klaim,
                "alasan" to alasan,
                "sumber" to sumber,
                "jumlahMeyakinkan" to 0L,
                "dibuat" to System.currentTimeMillis()
            )
        )
        return PostOutcome.Posted(participant)
    }

        /** Mengubah isi argumen milik sendiri. Hanya bisa selama ruang masih aktif. */
    suspend fun updateArgument(
        topicId: String,
        argId: String,
        klaim: String,
        alasan: String,
        sumber: String
    ): Resource<Unit> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val argumentRef = argumentsRef(topicId).document(argId)
            val rejected: Int? = db.runTransaction(Transaction.Function<Int?> { tx ->
                val topicSnap = tx.get(topicRef)
                val argumentSnap = tx.get(argumentRef)
                when {
                    !topicSnap.exists() -> R.string.error_topic_not_found
                    !argumentSnap.exists() || argumentSnap.getBoolean("dihapus") == true ->
                        R.string.error_argument_not_found
                    argumentSnap.getString("penulisId") != user.uid -> R.string.error_argument_not_owner
                    !topicSnap.isOpenRoom() -> R.string.error_topic_closed
                    else -> {
                        tx.update(
                            argumentRef,
                            mapOf<String, Any>(
                                "klaim" to klaim.trim(),
                                "alasan" to alasan.trim(),
                                "sumber" to sumber.trim(),
                                "diedit" to System.currentTimeMillis()
                            )
                        )
                        null
                    }
                }
            }).await()
            if (rejected == null) Resource.Success(Unit) else Resource.Error(rejected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /**
     * Menghapus argumen milik sendiri (hapus lunak: ditandai dihapus, tidak dibuang dari Firestore,
     * sehingga sanggahan di dalamnya tidak menjadi yatim). Jatah argumen tidak dikembalikan.
     */
    suspend fun deleteArgument(topicId: String, argId: String): Resource<Unit> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val topicRef = topicRef(topicId)
            val argumentRef = argumentsRef(topicId).document(argId)
            val rejected: Int? = db.runTransaction(Transaction.Function<Int?> { tx ->
                val topicSnap = tx.get(topicRef)
                val argumentSnap = tx.get(argumentRef)
                when {
                    !topicSnap.exists() -> R.string.error_topic_not_found
                    !argumentSnap.exists() || argumentSnap.getBoolean("dihapus") == true ->
                        R.string.error_argument_not_found
                    argumentSnap.getString("penulisId") != user.uid -> R.string.error_argument_not_owner
                    !topicSnap.isOpenRoom() -> R.string.error_topic_closed
                    else -> {
                        tx.update(argumentRef, mapOf<String, Any>("dihapus" to true))
                        null
                    }
                }
            }).await()
            if (rejected == null) Resource.Success(Unit) else Resource.Error(rejected)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }
    private fun DocumentSnapshot.isOpenRoom(): Boolean =
        getString("status") == Topic.STATUS_ACTIVE &&
            (getLong("tanggalTutup") ?: 0L) > System.currentTimeMillis()


    private fun DocumentSnapshot.toArgument(): Argument? {
        // Argumen yang sudah dihapus penulisnya (hapus lunak) dianggap tidak ada
        if (!exists() || getBoolean("dihapus") == true) return null
        return Argument(
            id = id,
            penulisId = getString("penulisId").orEmpty(),
            penulisNama = getString("penulisNama").orEmpty(),
            sisi = getString("sisi").orEmpty(),
            klaim = getString("klaim").orEmpty(),
            alasan = getString("alasan").orEmpty(),
            sumber = getString("sumber").orEmpty(),
            jumlahMeyakinkan = getLong("jumlahMeyakinkan") ?: 0L,
            dibuat = getLong("dibuat") ?: 0L,
            diedit = getLong("diedit") ?: 0L
        )
    }

    private fun DocumentSnapshot.toParticipant(): Participant? {
        val side = VoteSide.fromValue(getString("sisi")) ?: return null
        return Participant(
            side = side,
            jumlahArgumen = getLong("jumlahArgumen") ?: 0L,
            jumlahSanggahan = getLong("jumlahSanggahan") ?: 0L
        )
    }

    private companion object {
        const val MAX_ARGUMENTS = 200L
    }
}