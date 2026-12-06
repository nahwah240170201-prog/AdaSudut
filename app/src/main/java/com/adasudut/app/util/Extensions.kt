package com.adasudut.app.util

import android.content.Context
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.annotation.StringRes
import com.google.android.material.textfield.TextInputLayout

/** Teks yang diketik pada TextInputLayout. */
val TextInputLayout.inputText: String
    get() = editText?.text?.toString().orEmpty()

/** Menampilkan pesan error pada TextInputLayout, atau menghapusnya jika null. */
fun TextInputLayout.setErrorRes(@StringRes res: Int?) {
    error = res?.let { context.getString(it) }
}

fun View.hideKeyboard() {
    val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.hideSoftInputFromWindow(windowToken, 0)
}