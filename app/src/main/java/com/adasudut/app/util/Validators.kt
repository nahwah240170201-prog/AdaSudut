package com.adasudut.app.util

import android.util.Patterns
import androidx.annotation.StringRes
import com.adasudut.app.R

/** Semua fungsi mengembalikan id string pesan error, atau null jika input valid. */
object Validators {

    private val USERNAME_REGEX = Regex("^[a-zA-Z0-9_]{3,20}$")
    private const val MIN_PASSWORD = 6
    private const val MIN_TOPIC_TITLE = 5
    private const val MIN_TOPIC_DESCRIPTION = 10

    @StringRes
    fun name(value: String): Int? = when {
        value.isBlank() -> R.string.error_name_empty
        value.trim().length < 3 -> R.string.error_name_short
        else -> null
    }

    @StringRes
    fun username(value: String): Int? = when {
        value.isBlank() -> R.string.error_username_empty
        !USERNAME_REGEX.matches(value.trim()) -> R.string.error_username_invalid
        else -> null
    }

    @StringRes
    fun email(value: String): Int? = when {
        value.isBlank() -> R.string.error_email_empty
        !Patterns.EMAIL_ADDRESS.matcher(value.trim()).matches() -> R.string.error_email_invalid
        else -> null
    }

    @StringRes
    fun password(value: String): Int? = when {
        value.isEmpty() -> R.string.error_password_empty
        value.length < MIN_PASSWORD -> R.string.error_password_short
        else -> null
    }

    @StringRes
    fun confirmPassword(password: String, confirm: String): Int? = when {
        confirm.isEmpty() -> R.string.error_confirm_empty
        password != confirm -> R.string.error_confirm_mismatch
        else -> null
    }

    @StringRes
    fun topicTitle(value: String): Int? = when {
        value.isBlank() -> R.string.error_topic_title_empty
        value.trim().length < MIN_TOPIC_TITLE -> R.string.error_topic_title_short
        else -> null
    }

    @StringRes
    fun topicDescription(value: String): Int? = when {
        value.isBlank() -> R.string.error_topic_description_empty
        value.trim().length < MIN_TOPIC_DESCRIPTION -> R.string.error_topic_description_short
        else -> null
    }

    @StringRes
    fun category(value: String): Int? =
        if (value.isBlank()) R.string.error_category_empty else null

    @StringRes
    fun claim(value: String): Int? = when {
        value.isBlank() -> R.string.error_claim_empty
        value.trim().length < 10 -> R.string.error_claim_short
        else -> null
    }

    @StringRes
    fun reason(value: String): Int? = when {
        value.isBlank() -> R.string.error_reason_empty
        value.trim().length < 20 -> R.string.error_reason_short
        else -> null
    }

    @StringRes
    fun reply(value: String): Int? = when {
        value.isBlank() -> R.string.error_reply_empty
        value.trim().length < 5 -> R.string.error_reply_short
        else -> null
    }

    @StringRes
    fun rebuttal(value: String): Int? = when {
        value.isBlank() -> R.string.error_rebuttal_empty
        value.trim().length < 10 -> R.string.error_rebuttal_short
        else -> null
    }
}