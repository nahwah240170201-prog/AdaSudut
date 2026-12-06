package com.adasudut.app.data.repository

import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.util.Resource
import com.adasudut.app.util.awaitWithTimeout
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class AuthRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    /** Firebase menyimpan sesi otomatis, jadi pengguna tidak perlu login ulang. */
    val isLoggedIn: Boolean
        get() = auth.currentUser != null

    
    /** Nama tampilan pengguna saat ini (kosong jika belum diatur). */
    val displayName: String
        get() = auth.currentUser?.displayName.orEmpty()

    suspend fun login(email: String, password: String): Resource<Unit> = try {
        auth.signInWithEmailAndPassword(email.trim(), password).await()
        Resource.Success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Resource.Error(e.toErrorRes())
    }

    suspend fun register(
        name: String,
        username: String,
        email: String,
        password: String
    ): Resource<Unit> {
        var createdUser: FirebaseUser? = null
        return try {
            val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
            val user = result.user ?: return Resource.Error(R.string.error_unknown)
            createdUser = user

            val request = UserProfileChangeRequest.Builder()
                .setDisplayName(name.trim())
                .build()
            user.updateProfile(request).await()

            val profile = hashMapOf(
                "nama" to name.trim(),
                "username" to username.trim(),
                "email" to email.trim(),
                "poin" to 0L,
                "streak" to 0L,
                "badge" to emptyList<String>(),
                "dibuat" to FieldValue.serverTimestamp()
            )
            db.collection(FirestoreCollections.USERS)
                .document(user.uid)
                .set(profile)
                .awaitWithTimeout()

            Resource.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Jika akun sudah terbuat tapi profil gagal disimpan, batalkan akunnya
            // supaya tidak ada akun "setengah jadi".
            runCatching { createdUser?.delete()?.await() }
            Resource.Error(e.toErrorRes())
        }
    }
}