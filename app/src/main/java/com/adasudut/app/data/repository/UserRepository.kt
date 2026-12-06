package com.adasudut.app.data.repository

import com.adasudut.app.R
import com.adasudut.app.data.FirestoreCollections
import com.adasudut.app.data.model.UserProfile
import com.adasudut.app.util.Resource
import com.adasudut.app.util.toErrorRes
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

class UserRepository(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance(),
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance()
) {

    suspend fun getProfile(): Resource<UserProfile> {
        val user = auth.currentUser ?: return Resource.Error(R.string.error_session_expired)
        return try {
            val doc = db.collection(FirestoreCollections.USERS).document(user.uid).get().await()
            Resource.Success(
                UserProfile(
                    uid = user.uid,
                    nama = doc.getString("nama") ?: user.displayName.orEmpty(),
                    username = doc.getString("username").orEmpty(),
                    email = user.email.orEmpty(),
                    poin = doc.getLong("poin") ?: 0L,
                    streak = doc.getLong("streak") ?: 0L,
                    badge = (doc.get("badge") as? List<*>)?.filterIsInstance<String>().orEmpty()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Resource.Error(e.toErrorRes())
        }
    }

    fun logout() = auth.signOut()
}