package com.adasudut.app.ui.main

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.os.bundleOf
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.core.widget.ImageViewCompat
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.AppBarConfiguration
import androidx.navigation.ui.navigateUp
import androidx.navigation.ui.setupActionBarWithNavController
import com.adasudut.app.R
import com.adasudut.app.data.repository.AuthRepository
import com.adasudut.app.databinding.ActivityMainBinding
import com.adasudut.app.notification.ActivityInboxScheduler
import com.adasudut.app.ui.auth.LoginActivity
import com.google.android.material.color.MaterialColors

class MainActivity : AppCompatActivity() {

    /** Satu tab pada navigasi bawah melayang. highlight = selalu tampil menonjol (tombol Buat). */
    private class NavTab(
        val destId: Int,
        val root: View,
        val icon: ImageView?,
        val label: TextView,
        val indicator: View?,
        val highlight: Boolean = false
    )

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var appBarConfiguration: AppBarConfiguration
    private lateinit var tabs: List<NavTab>

    private val topLevelIds = setOf(
        R.id.todayFragment,
        R.id.exploreFragment,
        R.id.createFragment,
        R.id.profileFragment
    )

    /** Layar yang menggambar header sendiri, sehingga header bawaan activity disembunyikan. */
    private val customHeaderIds = setOf(
        R.id.todayFragment,
        R.id.exploreFragment,
        R.id.topicDetailFragment,
        R.id.profileFragment
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Penjaga: tanpa sesi, kembali ke Login
        if (!AuthRepository().isLoggedIn) {
            startActivity(
                Intent(this, LoginActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        setSupportActionBar(binding.toolbar)

        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController

        appBarConfiguration = AppBarConfiguration(topLevelIds)
        setupActionBarWithNavController(navController, appBarConfiguration)
        setupFloatingNav()

        ActivityInboxScheduler.ensureScheduled(this)
        if (savedInstanceState == null) openArgumentFromIntent()
    }

    /** Dibuka dari notifikasi aktivitas: langsung ke layar detail argumen terkait. */
    private fun openArgumentFromIntent() {
        val topicId = intent.getStringExtra(EXTRA_TOPIC_ID).orEmpty()
        val argId = intent.getStringExtra(EXTRA_ARG_ID).orEmpty()
        if (topicId.isBlank() || argId.isBlank()) return
        navController.navigate(
            R.id.argumentDetailFragment,
            bundleOf("topicId" to topicId, "argId" to argId)
        )
    }

    private fun setupFloatingNav() {
        tabs = listOf(
            NavTab(
                R.id.todayFragment, binding.navToday, binding.ivNavToday,
                binding.tvNavToday, binding.indicatorToday
            ),
            NavTab(
                R.id.exploreFragment, binding.navExplore, binding.ivNavExplore,
                binding.tvNavExplore, binding.indicatorExplore
            ),
            NavTab(
                R.id.createFragment, binding.navCreate, null,
                binding.tvNavCreate, null, highlight = true
            ),
            NavTab(
                R.id.profileFragment, binding.navProfile, binding.ivNavProfile,
                binding.tvNavProfile, binding.indicatorProfile
            )
        )
        tabs.forEach { tab -> tab.root.setOnClickListener { navController.goToTab(tab.destId) } }

        // Navigasi bawah hanya tampil di layar utama; layar detail dan form memakai tombol kembali
        navController.addOnDestinationChangedListener { _, destination, _ ->
            val topLevel = destination.id in topLevelIds
            binding.floatingNav.isVisible = topLevel
            binding.headerContainer.isVisible = destination.id !in customHeaderIds
            if (topLevel) selectTab(destination.id)
        }
    }

    private fun selectTab(destId: Int) {
        val active = MaterialColors.getColor(
            binding.floatingNav,
            com.google.android.material.R.attr.colorPrimary
        )
        val inactive = MaterialColors.getColor(
            binding.floatingNav,
            com.google.android.material.R.attr.colorOnSurfaceVariant
        )
        tabs.forEach { tab ->
            val selected = tab.destId == destId
            val color = if (selected || tab.highlight) active else inactive
            tab.icon?.let { ImageViewCompat.setImageTintList(it, ColorStateList.valueOf(color)) }
            tab.label.setTextColor(color)
            tab.label.setTypeface(
                null,
                if (selected || tab.highlight) Typeface.BOLD else Typeface.NORMAL
            )
            tab.indicator?.isInvisible = !selected
        }
    }

    override fun onSupportNavigateUp(): Boolean =
        navController.navigateUp(appBarConfiguration) || super.onSupportNavigateUp()

    companion object {
        const val EXTRA_TOPIC_ID = "extra_topic_id"
        const val EXTRA_ARG_ID = "extra_arg_id"
    }
}