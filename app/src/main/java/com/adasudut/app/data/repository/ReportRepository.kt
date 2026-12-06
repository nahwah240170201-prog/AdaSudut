package com.adasudut.app.data.repository

import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.util.Resource
import com.adasudut.app.util.awaitWithTimeout
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException

/** Laporan konten (argumen atau sanggahan) untuk ditinjau moderator lewat Firebase Console. */
class ReportRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /**
     * Mengirim laporan. Id dokumen dibuat dari pelapor dan konten yang dilaporkan, jadi satu
     * pengguna hanya bisa melaporkan satu konten satu kali (melapor lagi hanya menimpa).
     */
    suspend fun report(
        topicId: String,
        argId: String,
        rebuttalId: String?,
        reason: String
    ): Resource<Unit> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val docId = listOfNotNull(user.uid, argId, rebuttalId).joinToString("_")
            val data = mapOf<String, Any>(
                "pelaporId" to user.uid,
                "topicId" to topicId,
                "argId" to argId,
                "rebuttalId" to rebuttalId.orEmpty(),
                "jenis" to if (rebuttalId == null) "argumen" else "sanggahan",
                "alasan" to reason,
                "status" to "baru",
                "dibuat" to System.currentTimeMillis()
            )
            db.collection(FirestoreCollections.REPORTS).document(docId).set(data).awaitWithTimeout()
            Resource.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }
}