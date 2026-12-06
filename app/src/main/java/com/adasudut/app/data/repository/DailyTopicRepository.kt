package com.adasudut.app.data.repository

import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.Topic
import com.adasudut.app.util.Resource
import com.adasudut.app.util.toErrorRes
import com.google.firebase.firestore.FirebaseFirestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await


class DailyTopicRepository(
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Judul Topik Hari Ini (topik resmi dengan tanggalTampil hari ini), atau null jika tidak ada. */
    suspend fun getTodayTopicTitle(): Resource<String?> = try {
        val today = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val snapshot = db.collection(FirestoreCollections.TOPICS)
            .whereEqualTo("tipe", Topic.TYPE_OFFICIAL)
            .whereEqualTo("tanggalTampil", today)
            .limit(1)
            .get()
            .await()
        Resource.Success(snapshot.documents.firstOrNull()?.getString("judul"))
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }
}