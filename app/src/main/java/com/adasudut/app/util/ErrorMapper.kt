package com.adasudut.app.util

import androidx.annotation.StringRes
import com.adasudut.app.R
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.firestore.FirebaseFirestoreException

/** Mengubah exception Firebase menjadi pesan yang jelas untuk pengguna. */
@StringRes
fun Throwable.toErrorRes(): Int = when (this) {
    // WeakPassword adalah turunan InvalidCredentials, jadi harus dicek lebih dulu
    is FirebaseAuthWeakPasswordException -> R.string.error_weak_password
    is FirebaseAuthUserCollisionException -> R.string.error_email_in_use
    is FirebaseAuthInvalidUserException -> R.string.error_user_not_found
    is FirebaseAuthInvalidCredentialsException -> R.string.error_invalid_credentials
    is FirebaseTooManyRequestsException -> R.string.error_too_many_requests
    is FirebaseNetworkException -> R.string.error_network
    is FirebaseFirestoreException -> when (code) {
        FirebaseFirestoreException.Code.UNAVAILABLE,
        FirebaseFirestoreException.Code.DEADLINE_EXCEEDED -> R.string.error_network
        FirebaseFirestoreException.Code.PERMISSION_DENIED -> R.string.error_permission
        FirebaseFirestoreException.Code.FAILED_PRECONDITION -> R.string.error_topic_closed
        FirebaseFirestoreException.Code.NOT_FOUND -> R.string.error_topic_not_found
        else -> R.string.error_unknown
    }
    else -> R.string.error_unknown
}