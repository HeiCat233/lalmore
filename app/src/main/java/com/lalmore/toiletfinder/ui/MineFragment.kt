package com.lalmore.toiletfinder.ui

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatDelegate
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.lalmore.toiletfinder.R
import com.lalmore.toiletfinder.ToiletApp
import com.lalmore.toiletfinder.databinding.FragmentMineBinding
import com.lalmore.toiletfinder.util.SessionManager
import kotlinx.coroutines.launch

/**
 * 我的页：未登录显示登录引导；已登录显示头像/昵称 + 三格统计
 * （评价数 / 收藏数 / 获赞数）+ 我的收藏、我的评价、深色模式入口。
 */
class MineFragment : Fragment() {

    private var _binding: FragmentMineBinding? = null
    private val binding get() = _binding!!
    private lateinit var session: SessionManager

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMineBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())

        binding.profileArea.setOnClickListener {
            if (!session.isLoggedIn()) {
                startActivity(Intent(requireContext(), LoginActivity::class.java))
            }
        }
        binding.rowFavorites.setOnClickListener {
            if (requireLogin()) startActivity(Intent(requireContext(), FavoriteListActivity::class.java))
        }
        binding.rowMyReviews.setOnClickListener {
            if (requireLogin()) startActivity(Intent(requireContext(), MyReviewsActivity::class.java))
        }
        binding.rowDarkMode.setOnClickListener { showThemeDialog() }
        binding.rowDemo.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.demo_confirm_title)
                .setMessage(R.string.demo_confirm_msg)
                .setPositiveButton(R.string.do_generate) { _, _ ->
                    viewLifecycleOwner.lifecycleScope.launch {
                        val summary = com.lalmore.toiletfinder.util.DemoDataGenerator.generate(requireContext())
                        android.widget.Toast.makeText(requireContext(), summary, android.widget.Toast.LENGTH_LONG).show()
                        refresh()
                    }
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        binding.rowLogout.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle(R.string.logout_confirm_title)
                .setMessage(R.string.logout_confirm_msg)
                .setPositiveButton(R.string.logout) { _, _ ->
                    session.clearLogin()
                    refresh()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
    }

    private fun requireLogin(): Boolean {
        if (session.isLoggedIn()) return true
        android.widget.Toast.makeText(requireContext(), R.string.login_required, android.widget.Toast.LENGTH_SHORT).show()
        startActivity(Intent(requireContext(), LoginActivity::class.java))
        return false
    }

    private fun showThemeDialog() {
        val modes = intArrayOf(
            AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM,
            AppCompatDelegate.MODE_NIGHT_NO,
            AppCompatDelegate.MODE_NIGHT_YES
        )
        val labels = arrayOf(
            getString(R.string.dark_mode_follow),
            getString(R.string.dark_mode_light),
            getString(R.string.dark_mode_dark)
        )
        val checked = modes.indexOfFirst { it == session.getThemeMode() }.coerceAtLeast(0)
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.dark_mode)
            .setSingleChoiceItems(labels, checked) { dialog, which ->
                val mode = modes[which]
                session.saveThemeMode(mode)
                AppCompatDelegate.setDefaultNightMode(mode)
                updateThemeLabel()
                dialog.dismiss()
            }
            .show()
    }

    private fun updateThemeLabel() {
        binding.tvDarkModeValue.text = when (session.getThemeMode()) {
            AppCompatDelegate.MODE_NIGHT_NO -> getString(R.string.dark_mode_light)
            AppCompatDelegate.MODE_NIGHT_YES -> getString(R.string.dark_mode_dark)
            else -> getString(R.string.dark_mode_follow)
        }
    }

    private fun refresh() {
        val loggedIn = session.isLoggedIn()
        val nickname = session.getNickname()

        binding.tvNickname.text = if (loggedIn) nickname else getString(R.string.mine_not_logged_in)
        binding.tvSubTitle.text = if (loggedIn) {
            getString(R.string.mine_logged_in_tip, session.getUsername())
        } else {
            getString(R.string.mine_guest_tip)
        }
        binding.rowLogout.visibility = if (loggedIn) View.VISIBLE else View.GONE
        updateThemeLabel()

        if (!loggedIn) {
            binding.tvAvatar.text = "?"
            binding.tvStatReviews.text = "0"
            binding.tvStatFavorites.text = "0"
            binding.tvStatLikes.text = "0"
            binding.tvRowFavoriteCount.text = "0"
            return
        }

        // 头像取昵称首字
        binding.tvAvatar.text = nickname.take(1).uppercase()
        viewLifecycleOwner.lifecycleScope.launch {
            val db = (requireActivity().application as ToiletApp).database
            val uid = session.getUserId()
            val reviewCount = db.reviewDao().countByUserId(uid)
            val favoriteCount = db.favoriteDao().countByUser(uid)
            val likeCount = db.reviewLikeDao().receivedLikesByUser(uid)
            binding.tvStatReviews.text = reviewCount.toString()
            binding.tvStatFavorites.text = favoriteCount.toString()
            binding.tvStatLikes.text = likeCount.toString()
            binding.tvRowFavoriteCount.text = favoriteCount.toString()
        }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
