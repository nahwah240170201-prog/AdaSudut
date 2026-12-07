package com.adasudut.app.ui.main

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.os.bundleOf
import androidx.core.view.isVisible
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.adasudut.app.R
import com.adasudut.app.data.model.LeaderboardData
import com.adasudut.app.data.model.UserProfile
import com.adasudut.app.databinding.FragmentProfileBinding
import com.adasudut.app.databinding.ItemLeaderboardRowBinding
import com.adasudut.app.notification.DailyReminderScheduler
import com.adasudut.app.ui.auth.LoginActivity
import com.adasudut.app.util.NotificationHelper
import com.adasudut.app.util.NotificationPrefs
import com.adasudut.app.util.Resource
import com.adasudut.app.util.ThemePrefs
import com.adasudut.app.util.displayHandle
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.snackbar.Snackbar

class ProfileFragment : Fragment() {

    private enum class PendingAction { ENABLE_DAILY, SEND_TEST }

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private val viewModel: ProfileViewModel by viewModels()

    // Aksi yang menunggu hasil dialog izin notifikasi
    private var pendingAction: PendingAction? = null

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> onPermissionResult(granted) }

    private val myTopicsAdapter = TopicAdapter { topic ->
        findNavController().navigate(
            R.id.topicDetailFragment,
            bundleOf("topicId" to topic.id)
        )
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.rvMyTopics.layoutManager = LinearLayoutManager(requireContext())
        binding.rvMyTopics.adapter = myTopicsAdapter
        binding.rvMyTopics.isNestedScrollingEnabled = false

        binding.btnRetry.setOnClickListener { viewModel.reloadAll() }
        binding.leaderboardCard.btnRetryLeaderboard.setOnClickListener {
            viewModel.loadLeaderboard()
        }
        binding.btnLogout.setOnClickListener { showLogoutDialog() }
        binding.btnTestNotification.setOnClickListener { requestOrRun(PendingAction.SEND_TEST) }

        // Status saklar selalu dibaca dari penyimpanan, bukan dari state layar
        setDailySwitchSilently(NotificationPrefs.isDailyEnabled(requireContext()))
        binding.switchDarkMode.setCheckedSilently(ThemePrefs.isDarkEnabled(requireContext())) { isChecked ->
            ThemePrefs.setDarkEnabled(requireContext(), isChecked)
        }

        renderProfile(null)
        viewModel.profile.observe(viewLifecycleOwner) { renderProfile(it) }
        viewModel.extras.observe(viewLifecycleOwner) { renderExtras(it) }
        viewModel.leaderboard.observe(viewLifecycleOwner) { renderLeaderboard(it) }

        // Muat ulang tiap kali tab dibuka, karena argumen baru mungkin sudah ditulis
        viewModel.loadExtras()
        viewModel.loadLeaderboard()
    }

    // ---- Header dan statistik ----

    private fun renderProfile(state: Resource<UserProfile>?) {
        val profile = (state as? Resource.Success)?.data
        val name = profile?.nama.orEmpty().ifBlank { viewModel.authName }
        val username = profile?.username.orEmpty()

        binding.tvInitial.text = name.trim().take(1).uppercase()
        binding.tvName.text = name
        binding.tvUsername.text = getString(R.string.profile_username, username)
        binding.tvUsername.isVisible = username.isNotBlank()
        binding.tvEmail.text = viewModel.authEmail

        updateErrorBlock()
    }

    private fun renderExtras(state: Resource<ProfileExtras>?) {
        binding.progressExtras.isVisible = state is Resource.Loading
        binding.layoutStats.isVisible = state is Resource.Success
        binding.layoutMyTopics.isVisible = state is Resource.Success

        if (state is Resource.Success) bindExtras(state.data)
        updateErrorBlock()
    }

    private fun updateErrorBlock() {
        val profileError = viewModel.profile.value as? Resource.Error
        val extrasError = viewModel.extras.value as? Resource.Error
        val error = extrasError ?: profileError
        binding.layoutError.isVisible = error != null
        if (error != null) binding.tvErrorMessage.setText(error.messageRes)
    }

    private fun bindExtras(extras: ProfileExtras) {
        val stats = extras.stats

        binding.tvPointsValue.text = extras.points.toString()
        binding.tvStreakValue.text = stats.streak.toString()
        binding.tvArgumentsValue.text = stats.argumentCount.toString()

        val names = resources.getStringArray(R.array.level_names)
        val levelName = names[(extras.level - 1).coerceIn(0, names.lastIndex)]
        binding.levelRing.setProgressCompat(extras.levelProgress, true)
        binding.tvLevelBadge.text = getString(R.string.level_label, extras.level)
        binding.tvLevelTitle.text = levelName
        binding.tvLevelNext.text = getString(
            R.string.level_next,
            extras.pointsToNextLevel,
            extras.level + 1
        )

        setBadge(binding.badgeOpener, R.string.badge_opener, stats.argumentCount >= 1)
        setBadge(binding.badgeCreator, R.string.badge_creator, extras.topicCount >= 1)
        setBadge(binding.badgeConvincing, R.string.badge_convincing, stats.convincingReceived >= 10)
        setBadge(binding.badgeStreak, R.string.badge_streak, stats.streak >= 3)

        binding.tvMyTopicsTitle.text = getString(R.string.my_topics_title, extras.topicCount)
        binding.tvMyTopicsEmpty.isVisible = extras.topics.isEmpty()
        myTopicsAdapter.submitList(extras.topics)
    }

    /** Lencana yang belum diraih tampil pudar. */
    private fun setBadge(view: View, labelRes: Int, earned: Boolean) {
        view.alpha = if (earned) 1f else 0.4f
        val label = getString(labelRes)
        view.contentDescription = getString(
            if (earned) R.string.badge_desc_earned else R.string.badge_desc_locked,
            label
        )
    }

    // ---- Peringkat mingguan ----

    private fun renderLeaderboard(state: Resource<LeaderboardData>?) {
        val card = binding.leaderboardCard
        card.progressLeaderboard.isVisible = state is Resource.Loading
        card.btnRetryLeaderboard.isVisible = state is Resource.Error
        card.rowsContainer.removeAllViews()

        var messageRes: Int? = null
        when (state) {
            is Resource.Error -> messageRes = state.messageRes
            is Resource.Success -> {
                if (state.data.rows.isEmpty()) {
                    messageRes = R.string.leaderboard_empty
                } else {
                    addLeaderboardRows(state.data)
                    if (!state.data.meRanked) messageRes = R.string.leaderboard_not_ranked
                }
            }
            else -> Unit
        }
        card.tvLeaderboardMessage.isVisible = messageRes != null
        if (messageRes != null) card.tvLeaderboardMessage.setText(messageRes)
    }

    private fun addLeaderboardRows(data: LeaderboardData) {
        val container = binding.leaderboardCard.rowsContainer
        data.rows.forEach { ranked ->
            val row = ItemLeaderboardRowBinding.inflate(layoutInflater, container, false)
            val entry = ranked.entry

            row.tvRank.text = ranked.rank.toString()
            val handle = displayHandle(entry.name)
            row.tvName.text = if (entry.isMe) {
                // Tampilkan username sendiri; "Kamu" hanya jadi cadangan jika nama kosong
                handle.ifBlank { getString(R.string.leaderboard_you) }
            } else {
                handle.ifBlank { getString(R.string.topic_creator_unknown) }
            }
            row.tvPoints.text = getString(R.string.leaderboard_points, entry.points)
            if (entry.isMe) row.root.setBackgroundResource(R.drawable.bg_leaderboard_me)

            container.addView(row.root)
        }
    }

    // ---- Notifikasi harian ----

    /** Mengubah posisi saklar tanpa memicu aksi, lalu memasang kembali pendengarnya. */
    private fun MaterialSwitch.setCheckedSilently(checked: Boolean, onChanged: (Boolean) -> Unit) {
        setOnCheckedChangeListener(null)
        isChecked = checked
        setOnCheckedChangeListener { _, isChecked -> onChanged(isChecked) }
    }

    private fun setDailySwitchSilently(checked: Boolean) {
        binding.switchDaily.setCheckedSilently(checked) { isChecked ->
            if (isChecked) requestOrRun(PendingAction.ENABLE_DAILY) else disableDaily()
        }
    }

    /** Meminta izin notifikasi jika perlu (Android 13+), lalu menjalankan aksinya. */
    private fun requestOrRun(action: PendingAction) {
        if (NotificationHelper.needsRuntimePermission(requireContext())) {
            pendingAction = action
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            run(action)
        }
    }

    private fun run(action: PendingAction) {
        when (action) {
            PendingAction.ENABLE_DAILY -> enableDaily()
            PendingAction.SEND_TEST -> sendTest()
        }
    }

    private fun onPermissionResult(granted: Boolean) {
        if (_binding == null) return
        val action = pendingAction
        pendingAction = null

        if (granted && action != null) {
            run(action)
        } else {
            // Izin ditolak: saklar kembali sesuai pilihan tersimpan, app tetap berjalan normal
            setDailySwitchSilently(NotificationPrefs.isDailyEnabled(requireContext()))
            Snackbar.make(binding.root, R.string.notif_permission_denied, Snackbar.LENGTH_LONG)
                .setAction(R.string.action_open_settings) { openNotificationSettings() }
                .show()
        }
    }

    private fun enableDaily() {
        val context = requireContext()
        NotificationPrefs.setDailyEnabled(context, true)
        DailyReminderScheduler.enable(context)
        setDailySwitchSilently(true)
        Toast.makeText(context, R.string.notif_enabled, Toast.LENGTH_SHORT).show()
    }

    private fun disableDaily() {
        val context = requireContext()
        NotificationPrefs.setDailyEnabled(context, false)
        DailyReminderScheduler.disable(context)
        Toast.makeText(context, R.string.notif_disabled, Toast.LENGTH_SHORT).show()
    }

    private fun sendTest() {
        DailyReminderScheduler.sendNow(requireContext())
        Toast.makeText(requireContext(), R.string.notif_test_sent, Toast.LENGTH_SHORT).show()
    }

    private fun openNotificationSettings() {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, requireContext().packageName)
        startActivity(intent)
    }

    // ---- Keluar ----

    private fun showLogoutDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.logout_title)
            .setMessage(R.string.logout_message)
            .setNegativeButton(R.string.action_cancel, null)
            .setPositiveButton(R.string.action_logout) { _, _ ->
                viewModel.logout()
                startActivity(
                    Intent(requireContext(), LoginActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                )
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}