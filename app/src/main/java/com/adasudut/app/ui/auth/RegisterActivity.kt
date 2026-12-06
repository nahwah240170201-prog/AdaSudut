package com.adasudut.app.ui.auth

import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import com.adasudut.app.databinding.ActivityRegisterBinding
import com.adasudut.app.ui.main.MainActivity
import com.adasudut.app.util.Resource
import com.adasudut.app.util.Validators
import com.adasudut.app.util.hideKeyboard
import com.adasudut.app.util.inputText
import com.adasudut.app.util.setErrorRes

class RegisterActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRegisterBinding
    private val viewModel: AuthViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRegisterBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnRegister.setOnClickListener { submit() }
        binding.tvGoLogin.setOnClickListener { finish() }
        binding.tilConfirmPassword.editText?.setOnEditorActionListener { _, actionId, _ ->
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
        val name = binding.tilName.inputText
        val username = binding.tilUsername.inputText
        val email = binding.tilEmail.inputText
        val password = binding.tilPassword.inputText
        val confirm = binding.tilConfirmPassword.inputText

        val errors = listOf(
            binding.tilName to Validators.name(name),
            binding.tilUsername to Validators.username(username),
            binding.tilEmail to Validators.email(email),
            binding.tilPassword to Validators.password(password),
            binding.tilConfirmPassword to Validators.confirmPassword(password, confirm)
        )
        errors.forEach { (layout, error) -> layout.setErrorRes(error) }
        if (errors.any { it.second != null }) return

        binding.root.hideKeyboard()
        viewModel.register(name, username, email, password)
    }

    private fun render(state: Resource<Unit>?) {
        val loading = state is Resource.Loading
        binding.progress.isVisible = loading
        binding.btnRegister.isEnabled = !loading
        binding.tvError.isVisible = state is Resource.Error

        when (state) {
            is Resource.Error -> binding.tvError.setText(state.messageRes)
            is Resource.Success -> {
                startActivity(
                    Intent(this, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
                finish()
            }
            else -> Unit
        }
    }
}