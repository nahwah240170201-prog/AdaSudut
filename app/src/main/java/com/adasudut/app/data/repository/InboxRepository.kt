package com.adasudut.app.data.repository

import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.InboxItem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.tasks.await

/** Membaca pemberitahuan aktivitas milik pengguna saat ini (users/{uid}/notifikasi). */
class InboxRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Pemberitahuan yang dibuat setelah [since], terlama lebih dulu. Melempar exception jika gagal. */
    suspend fun getSince(since: Long): List<InboxItem> {
        val uid = auth.currentUser?.uid ?: return emptyList()
        val snapshot = db.collection(FirestoreCollections.USERS)
            .document(uid)
            .collection(FirestoreCollections.NOTIFICATIONS)
            .whereGreaterThan("dibuat", since)
            .orderBy("dibuat", Query.Direction.ASCENDING)
            .limit(MAX_ITEMS)
            .get()
            .await()
        return snapshot.documents.map { doc ->
            InboxItem(
                id = doc.id,
                tipe = doc.getString("tipe").orEmpty(),
                topicId = doc.getString("topicId").orEmpty(),
                argId = doc.getString("argId").orEmpty(),
                dari = doc.getString("dari").orEmpty(),
                klaim = doc.getString("klaim").orEmpty(),
                dibuat = doc.getLong("dibuat") ?: 0L
            )
        }
    }

    private companion object {
        const val MAX_ITEMS = 30L
    }
}