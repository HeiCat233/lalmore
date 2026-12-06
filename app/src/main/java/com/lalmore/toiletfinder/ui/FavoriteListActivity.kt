package com.lalmore.toiletfinder.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.lalmore.toiletfinder.ToiletApp
import com.lalmore.toiletfinder.ToiletDetailActivity
import com.lalmore.toiletfinder.databinding.ActivityFavoriteListBinding
import com.lalmore.toiletfinder.model.ToiletItem
import com.lalmore.toiletfinder.util.DistanceUtil
import com.lalmore.toiletfinder.util.SessionManager
import kotlinx.coroutines.launch

/**
 * 我的收藏：按收藏时间倒序展示，点击卡片进详情。
 * 数据来自 favorites INNER JOIN toilets，评分从 toilets 聚合查询补齐。
 */
class FavoriteListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFavoriteListBinding
    private lateinit var adapter: HomeAdapter
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFavoriteListBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        binding.btnBack.setOnClickListener { finish() }
        adapter = HomeAdapter(::openDetail)
        binding.recyclerFavorites.layoutManager = LinearLayoutManager(this)
        binding.recyclerFavorites.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            val uid = session.getUserId()
            val lat = session.getLastLat()
            val lng = session.getLastLng()
            val favorites = if (uid > 0) db.favoriteDao().listByUser(uid) else emptyList()
            val stats = db.toiletDao().getAllWithStats().associateBy { it.id }

            val items = favorites.map { favorite ->
                val stat = stats[favorite.id]
                ToiletItem(
                    id = favorite.id,
                    name = favorite.name,
                    address = favorite.address,
                    lat = favorite.lat,
                    lng = favorite.lng,
                    distanceM = DistanceUtil.haversineMeters(lat, lng, favorite.lat, favorite.lng),
                    rating = (stat?.avgRating ?: 0.0).toFloat(),
                    reviewCount = stat?.reviewCount ?: 0
                )
            }
            adapter.submitList(items)
            binding.tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun openDetail(item: ToiletItem) {
        startActivity(Intent(this, ToiletDetailActivity::class.java).apply {
            putExtra(ToiletDetailActivity.EXTRA_ID, item.id)
            putExtra(ToiletDetailActivity.EXTRA_NAME, item.name)
            putExtra(ToiletDetailActivity.EXTRA_ADDRESS, item.address)
            putExtra(ToiletDetailActivity.EXTRA_LAT, item.lat)
            putExtra(ToiletDetailActivity.EXTRA_LNG, item.lng)
        })
    }
}
