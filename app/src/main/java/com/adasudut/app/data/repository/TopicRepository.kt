package com.adasudut.app.data.repository

import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.Topic
import com.adasudut.app.data.model.TopicPreset
import com.adasudut.app.util.Resource
import com.adasudut.app.util.awaitWithTimeout
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.Transaction
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class TopicRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    private val topics get() = db.collection(FirestoreCollections.TOPICS)

    val currentUid: String?
        get() = auth.currentUser?.uid

    /** Mengambil topik terbaru. Pencarian dan filter dilakukan di sisi aplikasi. */
    suspend fun getTopics(): Resource<List<Topic>> = try {
        val snapshot = topics
            .orderBy("dibuat", Query.Direction.DESCENDING)
            .limit(MAX_TOPICS)
            .get()
            .await()
        Resource.Success(snapshot.documents.mapNotNull { it.toTopic() })
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    /** Topik yang dibuat pengguna saat ini, terbaru di atas (diurutkan di aplikasi, tanpa indeks tambahan). */
    suspend fun getMyTopics(): Resource<List<Topic>> {
        val uid = auth.currentUser?.uid ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val snapshot = topics
                .whereEqualTo("pembuatId", uid)
                .limit(MAX_TOPICS)
                .get()
                .await()
            Resource.Success(
                snapshot.documents
                    .mapNotNull { it.toTopic() }
                    .sortedByDescending { it.dibuat }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    suspend fun getTopic(id: String): Resource<Topic> = try {
        val topic = topics.document(id).get().await().toTopic()
        if (topic != null) {
            Resource.Success(topic)
        } else {
            Resource.Error(R.string.error_topic_not_found)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    /**
     * Mengembalikan id dokumen topik yang baru dibuat. Memakai transaksi karena transaksi
     * langsung gagal saat offline, sedangkan penulisan biasa menunggu tanpa batas.
     */
    suspend fun createTopic(
        judul: String,
        deskripsi: String,
        kategori: String,
        durasiJam: Int,
        preset: TopicPreset
    ): Resource<String> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val now = System.currentTimeMillis()
            val data = hashMapOf<String, Any>(
                "judul" to judul.trim(),
                "deskripsi" to deskripsi.trim(),
                "kategori" to kategori,
                "pembuatId" to user.uid,
                "pembuatNama" to user.displayName.orEmpty(),
                "tipe" to Topic.TYPE_USER,
                "tanggalTampil" to "",
                "tanggalTutup" to now + durasiJam * 3_600_000L,
                "status" to Topic.STATUS_ACTIVE,
                "jumlahPro" to 0L,
                "jumlahKontra" to 0L,
                "preset" to preset.name,
                "batasPeserta" to preset.batasPeserta,
                "batasArgumen" to preset.batasArgumen,
                "batasSanggahan" to preset.batasSanggahan,
                "jumlahPeserta" to 0L,
                "dibuat" to now
            )
            val ref = topics.document()
            db.runTransaction(Transaction.Function<Boolean> { tx ->
                tx.set(ref, data)
                true
            }).awaitWithTimeout()
            Resource.Success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    /** Hanya judul, deskripsi, dan kategori yang boleh diubah setelah topik dibuat. */
    suspend fun updateTopic(
        id: String,
        judul: String,
        deskripsi: String,
        kategori: String
    ): Resource<Unit> = try {
        val ref = topics.document(id)
        val changes = mapOf<String, Any>(
            "judul" to judul.trim(),
            "deskripsi" to deskripsi.trim(),
            "kategori" to kategori
        )
        db.runTransaction(Transaction.Function<Boolean> { tx ->
            tx.update(ref, changes)
            true
        }).awaitWithTimeout()
        Resource.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    suspend fun deleteTopic(id: String): Resource<Unit> = try {
        val ref = topics.document(id)
        db.runTransaction(Transaction.Function<Boolean> { tx ->
            tx.delete(ref)
            true
        }).awaitWithTimeout()
        Resource.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    private fun DocumentSnapshot.toTopic(): Topic? {
        if (!exists()) return null
        return Topic(
            id = id,
            judul = getString("judul").orEmpty(),
            deskripsi = getString("deskripsi").orEmpty(),
            kategori = getString("kategori").orEmpty(),
            pembuatId = getString("pembuatId").orEmpty(),
            pembuatNama = getString("pembuatNama").orEmpty(),
            tipe = getString("tipe") ?: Topic.TYPE_USER,
            tanggalTampil = getString("tanggalTampil").orEmpty(),
            tanggalTutup = getLong("tanggalTutup") ?: 0L,
            status = getString("status") ?: Topic.STATUS_ACTIVE,
            jumlahPro = getLong("jumlahPro") ?: 0L,
            jumlahKontra = getLong("jumlahKontra") ?: 0L,
            preset = getString("preset") ?: TopicPreset.STANDAR.name,
            batasPeserta = getLong("batasPeserta") ?: 0L,
            batasArgumen = getLong("batasArgumen") ?: 1L,
            batasSanggahan = getLong("batasSanggahan") ?: 3L,
            jumlahPeserta = getLong("jumlahPeserta") ?: 0L,
            dibuat = getLong("dibuat") ?: 0L
        )
    }

    private companion object {
        const val MAX_TOPICS = 200L
    }
}