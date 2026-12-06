package com.adasudut.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.adasudut.app.data.repository.AuthRepository
import com.adasudut.app.databinding.ActivityLoginBinding
import com.adasudut.app.ui.main.MainActivity
import com.adasudut.app.util.Resource
import com.adasudut.app.util.Validators
import com.adasudut.app.util.hideKeyboard
import com.adasudut.app.util.inputText
import com.adasudut.app.util.setErrorRes

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Sesi tersimpan: langsung masuk tanpa login ulang
        if (AuthRepository().isLoggedIn) {
            openMain()
            return
        }

        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener { submit() }
        binding.tvGoRegister.setOnClickListener {
            startActivity(Intent(this, RegisterActivity::class.java))
        }
        binding.tilPassword.editText?.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                submit()
                true
            } else {
                false
            }
        }

        viewModel.state.observe(this) { render(it) }
    }

    private fun submit() {
        val email = binding.tilEmail.inputText
        val password = binding.tilPassword.inputText

        val emailError = Validators.email(email)
        val passwordError = Validators.password(password)
        binding.tilEmail.setErrorRes(emailError)
        binding.tilPassword.setErrorRes(passwordError)
        if (emailError != null || passwordError != null) return

        binding.root.hideKeyboard()
        viewModel.login(email, password)
    }

    private fun render(state: Resource<Unit>?) {
        val loading = state is Resource.Loading
        binding.progress.isVisible = loading
        binding.btnLogin.isEnabled = !loading
        binding.tvError.isVisible = state is Resource.Error

        when (state) {
            is Resource.Error -> binding.tvError.setText(state.messageRes)
            is Resource.Success -> openMain()
            else -> Unit
        }
    }

    private fun openMain() {
        startActivity(
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        )
        finish()
    }
}