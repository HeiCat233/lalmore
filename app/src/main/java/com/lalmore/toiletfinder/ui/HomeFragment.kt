package com.lalmore.toiletfinder.ui

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.ArrayAdapter
import android.widget.PopupMenu
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.lalmore.toiletfinder.MainActivity
import com.lalmore.toiletfinder.R
import com.lalmore.toiletfinder.ToiletDetailActivity
import com.lalmore.toiletfinder.databinding.FragmentHomeBinding
import com.lalmore.toiletfinder.model.ToiletItem
import com.lalmore.toiletfinder.util.SessionManager
import com.lalmore.toiletfinder.util.ToiletRepository
import kotlinx.coroutines.launch

/**
 * 首页（点评式信息流）：
 * 冷启动先读 Room 缓存秒出列表，同时定位 → POI 周边搜索刷新最新数据。
 * 新增：骨架屏、下拉刷新、4 星筛选、三种排序、搜索历史记录/清空。
 */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!
    private lateinit var session: SessionManager
    private lateinit var adapter: HomeAdapter

    private var allItems: List<ToiletItem> = emptyList()
    private var userLat: Double = 0.0
    private var userLng: Double = 0.0

    /** 0=距离最近 1=评分最高 2=评价最多 */
    private var sortMode = 0
    private var onlyFourStar = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        session = SessionManager(requireContext())
        userLat = session.getLastLat()
        userLng = session.getLastLng()

        adapter = HomeAdapter(::openDetail)
        binding.recyclerHome.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerHome.adapter = adapter

        setupSearch()
        setupKongArea()
        setupFilterAndSort()

        // 1) 先用缓存秒出列表；2) 定位后发起最新搜索覆盖
        lifecycleScope.launch { refreshFromCache() }
        locateAndSearch()
    }

    private fun setupSearch() {
        binding.etSearch.addTextChangedListener(object : android.text.TextWatcher {
            override fun afterTextChanged(s: android.text.Editable?) = renderList()
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) = Unit
        })
        binding.etSearch.setOnEditorActionListener { _, actionId, event ->
            val isEnter = event?.keyCode == KeyEvent.KEYCODE_ENTER &&
                    event.action == KeyEvent.ACTION_DOWN
            if (actionId == EditorInfo.IME_ACTION_SEARCH || isEnter) {
                val keyword = binding.etSearch.text.toString().trim()
                if (keyword.isNotEmpty()) {
                    session.addSearchHistory(keyword)
                }
                renderList()
                true
            } else {
                false
            }
        }
        binding.btnHistory.setOnClickListener { showSearchHistory() }
    }

    private fun setupFilterAndSort() {
        binding.chipFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            onlyFourStar = checkedIds.contains(R.id.chip_four_star)
            renderList()
        }
        binding.tvSortBtn.setOnClickListener { showSortMenu() }
        binding.swipeRefresh.setOnRefreshListener { locateAndSearch() }
    }

    private fun showSortMenu() {
        val popup = PopupMenu(requireContext(), binding.tvSortBtn)
        popup.menu.add(0, 0, 0, R.string.sort_by_distance)
        popup.menu.add(0, 1, 1, R.string.sort_by_rating)
        popup.menu.add(0, 2, 2, R.string.sort_by_reviews)
        popup.setOnMenuItemClickListener { item ->
            sortMode = item.itemId
            binding.tvSortBtn.text = item.title
            renderList()
            true
        }
        popup.show()
    }

    private fun setupKongArea() {
        binding.kongMap.setOnClickListener {
            startActivity(Intent(requireContext(), MapActivity::class.java))
        }
        binding.kongRanking.setOnClickListener {
            (requireActivity() as MainActivity).switchToTabById(R.id.nav_ranking)
        }
        binding.kongHistory.setOnClickListener { showSearchHistory() }
    }

    private fun showSearchHistory() {
        val history = session.getSearchHistory()
        if (history.isEmpty()) {
            Toast.makeText(requireContext(), R.string.history_empty, Toast.LENGTH_SHORT).show()
            return
        }
        AlertDialog.Builder(requireContext())
            .setTitle(R.string.history_title)
            .setAdapter(
                ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, history)
            ) { _, which ->
                binding.etSearch.setText(history[which])
                binding.etSearch.setSelection(history[which].length)
            }
            .setNeutralButton(R.string.clear_history) { _, _ ->
                session.clearSearchHistory()
                Toast.makeText(requireContext(), R.string.history_cleared, Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun locateAndSearch() {
        if (allItems.isEmpty()) showSkeleton(true)
        ToiletRepository.locate(requireContext()) { lat, lng, city, district ->
            if (!isAdded) return@locate
            userLat = lat
            userLng = lng
            session.saveLocation(lat, lng, city, district)
            val cityText = listOf(city, district).filter { it.isNotEmpty() }.joinToString("·")
            binding.tvCity.text = cityText.ifEmpty { getString(R.string.city_unknown) }
            ToiletRepository.searchNearby(requireContext(), lat, lng) { items ->
                if (!isAdded) return@searchNearby
                allItems = items
                binding.swipeRefresh.isRefreshing = false
                showSkeleton(false)
                renderList()
                Log.d("HomeFragment", "首页数据刷新: ${items.size} 条")
            }
        }
    }

    /** 从 Room 聚合缓存刷新（返回首页时评价可能已变化） */
    private suspend fun refreshFromCache() {
        if (userLat == 0.0 && userLng == 0.0) return
        val cached = ToiletRepository.loadFromCache(requireContext(), userLat, userLng)
        if (cached.isNotEmpty() && isAdded) {
            allItems = cached
            showSkeleton(false)
            renderList()
        }
    }

    /**
     * 统一的列表渲染：搜索关键字 → 4 星筛选 → 排序，三个条件叠加后一次性 submitList。
     * 所有交互都只改状态再调用它，避免多套过滤逻辑各写一遍。
     */
    private fun renderList() {
        if (_binding == null) return
        val keyword = binding.etSearch.text.toString().trim()
        var list = allItems
        if (onlyFourStar) {
            list = list.filter { it.rating >= 4f }
        }
        if (keyword.isNotEmpty()) {
            list = list.filter { it.name.contains(keyword) || it.address.contains(keyword) }
        }
        list = when (sortMode) {
            1 -> list.sortedWith(compareByDescending<ToiletItem> { it.rating }.thenBy { it.distanceM })
            2 -> list.sortedByDescending { it.reviewCount }
            else -> list.sortedBy { it.distanceM }
        }
        adapter.submitList(list)
        binding.tvListTitle.text = getString(
            when (sortMode) {
                1 -> R.string.nearby_toilets_title_rating
                2 -> R.string.nearby_toilets_title_hot
                else -> R.string.nearby_toilets_title
            }
        )
        binding.tvEmptyFilter.visibility =
            if (list.isEmpty() && allItems.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun showSkeleton(show: Boolean) {
        if (_binding == null) return
        binding.skeleton.visibility = if (show) View.VISIBLE else View.GONE
    }

    private fun openDetail(item: ToiletItem) {
        startActivity(Intent(requireContext(), ToiletDetailActivity::class.java).apply {
            putExtra(ToiletDetailActivity.EXTRA_ID, item.id)
            putExtra(ToiletDetailActivity.EXTRA_NAME, item.name)
            putExtra(ToiletDetailActivity.EXTRA_ADDRESS, item.address)
            putExtra(ToiletDetailActivity.EXTRA_LAT, item.lat)
            putExtra(ToiletDetailActivity.EXTRA_LNG, item.lng)
        })
    }

    override fun onResume() {
        super.onResume()
        viewLifecycleOwner.lifecycleScope.launch { refreshFromCache() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
