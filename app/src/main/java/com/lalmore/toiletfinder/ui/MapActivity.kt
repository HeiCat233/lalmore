package com.lalmore.toiletfinder.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.amap.api.maps.AMap
import com.amap.api.maps.CameraUpdateFactory
import com.amap.api.maps.model.BitmapDescriptorFactory
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.Marker
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.maps.model.MyLocationStyle
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.PoiItem
import com.amap.api.services.poisearch.PoiResult
import com.amap.api.services.poisearch.PoiSearch
import com.lalmore.toiletfinder.R
import com.lalmore.toiletfinder.ToiletApp
import com.lalmore.toiletfinder.ToiletDetailActivity
import com.lalmore.toiletfinder.data.ToiletEntity
import com.lalmore.toiletfinder.databinding.ActivityMapBinding
import com.lalmore.toiletfinder.model.ToiletItem
import com.lalmore.toiletfinder.util.DistanceUtil
import com.lalmore.toiletfinder.util.SessionManager
import com.lalmore.toiletfinder.util.ToiletRepository
import kotlinx.coroutines.launch

/**
 * 地图找厕所（独立地图页）：定位蓝点 + 3km POI 周边搜索 + Marker 渲染 + 跳详情。
 * 由首页金刚区进入；首页信息流同样走 ToiletRepository，两处数据同源。
 */
class MapActivity : AppCompatActivity(), PoiSearch.OnPoiSearchListener {

    private lateinit var binding: ActivityMapBinding
    private lateinit var amap: AMap
    private lateinit var session: SessionManager

    private var userLat: Double = 0.0
    private var userLng: Double = 0.0
    private var latestItems: List<ToiletItem> = emptyList()
    private val markerIndex = mutableMapOf<String, Marker>()
    private var selectedItem: ToiletItem? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMapBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        binding.mapView.onCreate(savedInstanceState)
        amap = binding.mapView.map
        binding.btnBack.setOnClickListener { finish() }
        binding.fabMyLocation.setOnClickListener {
            if (userLat != 0.0) {
                amap.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(userLat, userLng), 16f))
            }
        }
        binding.btnMarkerDetail.setOnClickListener {
            selectedItem?.let { openDetail(it) }
        }
        binding.btnMarkerNavigate.setOnClickListener {
            selectedItem?.let { navigateOnFoot(it) }
        }

        requestLocationPermissionThenEnableBlueDot()
    }

    private fun requestLocationPermissionThenEnableBlueDot() {
        val granted = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            enableMyLocationBlueDot()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ),
                REQ_LOCATION
            )
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_LOCATION) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                enableMyLocationBlueDot()
            } else {
                Toast.makeText(this, R.string.location_denied, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun enableMyLocationBlueDot() {
        val style = MyLocationStyle().apply {
            myLocationType(MyLocationStyle.LOCATION_TYPE_LOCATION_ROTATE_NO_CENTER)
            interval(2000)
        }
        amap.myLocationStyle = style
        amap.isMyLocationEnabled = true

        // 初始视野：先用首页缓存坐标（昆明）落图，避免定位未完成时地图停在默认位置
        val cachedLat = session.getLastLat()
        val cachedLng = session.getLastLng()
        if (cachedLat != 0.0 && cachedLng != 0.0) {
            userLat = cachedLat
            userLng = cachedLng
            amap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(cachedLat, cachedLng), 15f))
            searchNearbyToilets()
        }

        // 复用 Repository 的三级降级定位：高德 → 系统 → 演示坐标，
        // 并拦截模拟器/海外网络的境外 IP 定位，避免 POI 检索被海外限额拦截。
        ToiletRepository.locate(this) { lat, lng, _, _ ->
            if (isFinishing || isDestroyed) return@locate
            userLat = lat
            userLng = lng
            session.saveLocation(lat, lng, session.getCity(), session.getDistrict())
            Log.i(TAG, "定位成功: lat=$lat, lng=$lng")
            amap.moveCamera(CameraUpdateFactory.newLatLngZoom(LatLng(lat, lng), 15f))
            searchNearbyToilets()
        }
    }

    private fun searchNearbyToilets() {
        val query = PoiSearch.Query("公共厕所", "", "")
        query.pageSize = 20
        query.pageNum = 1
        val poiSearch = PoiSearch(this, query)
        poiSearch.bound = PoiSearch.SearchBound(LatLonPoint(userLat, userLng), 3000)
        poiSearch.setOnPoiSearchListener(this)
        poiSearch.searchPOIAsyn()
    }

    override fun onPoiSearched(result: PoiResult?, code: Int) {
        if (code != 1000 || result == null) {
            Log.e(TAG, "POI 搜索失败: code=$code，降级本地缓存")
            // 网络异常 / 海外限额时退回 Room 缓存，保证课堂演示地图上始终有 Marker
            lifecycleScope.launch {
                val cached = ToiletRepository.loadFromCache(this@MapActivity, userLat, userLng)
                if (cached.isNotEmpty()) {
                    renderMarkers(cached)
                    cacheAndShow(cached)
                } else {
                    Toast.makeText(this@MapActivity, R.string.search_failed, Toast.LENGTH_SHORT).show()
                }
            }
            return
        }
        val pois = result.pois.orEmpty().filter { it.latLonPoint != null }
        val items = pois.map { poi ->
            ToiletItem(
                id = poi.poiId,
                name = poi.title,
                address = poi.snippet,
                lat = poi.latLonPoint.latitude,
                lng = poi.latLonPoint.longitude,
                distanceM = DistanceUtil.haversineMeters(userLat, userLng, poi.latLonPoint.latitude, poi.latLonPoint.longitude),
                rating = 0f
            )
        }.sortedBy { it.distanceM }

        renderMarkers(items)
        cacheAndShow(items)
    }

    override fun onPoiItemSearched(poiItem: PoiItem?, code: Int) = Unit

    private fun renderMarkers(items: List<ToiletItem>) {
        amap.clear(true)
        markerIndex.clear()
        latestItems = items
        items.forEach { item ->
            val marker = amap.addMarker(
                MarkerOptions()
                    .position(LatLng(item.lat, item.lng))
                    .title(item.name)
                    .snippet(item.address)
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE))
            )
            markerIndex[item.id] = marker
        }
        amap.setOnMarkerClickListener { marker ->
            markerIndex.entries.firstOrNull { it.value.id == marker.id }?.let { (uid, _) ->
                latestItems.firstOrNull { it.id == uid }?.let { showMarkerCard(it) }
            }
            true
        }
        amap.setOnMapClickListener { hideMarkerCard() }
    }

    /** Marker 点击：显示底部卡片（不直接跳详情，给用户一个中间确认层） */
    private fun showMarkerCard(item: ToiletItem) {
        selectedItem = item
        binding.cardMarker.visibility = View.VISIBLE
        binding.tvMarkerName.text = item.name
        binding.tvMarkerAddress.text = item.address.ifEmpty { getString(R.string.address_unknown) }
        binding.tvMarkerDistance.text = formatDistance(item.distanceM)
    }

    private fun hideMarkerCard() {
        selectedItem = null
        binding.cardMarker.visibility = View.GONE
    }

    private fun formatDistance(m: Int): String =
        if (m >= 1000) String.format("%.1fkm", m / 1000.0) else "${m}m"

    /** 卡片上的步行导航：优先唤起高德 App，未安装则回退网页版 */
    private fun navigateOnFoot(item: ToiletItem) {
        val name = Uri.encode(item.name.ifEmpty { getString(R.string.default_destination) })
        val amapUri = Uri.parse(
            "amapuri://route/plan/?dlat=${item.lat}&dlon=${item.lng}&dname=$name&dev=0&t=2"
        )
        val intent = Intent(Intent.ACTION_VIEW, amapUri).apply { setPackage("com.autonavi.minimap") }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "未检测到高德地图App，回退网页版导航", e)
            val webUri = Uri.parse(
                "https://uri.amap.com/navigation?to=${item.lng},${item.lat},$name&mode=walk&src=lalmore"
            )
            try {
                startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (e2: Exception) {
                Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun cacheAndShow(items: List<ToiletItem>) {
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            db.toiletDao().insertAll(
                items.map { ToiletEntity(it.id, it.name, it.address, it.lat, it.lng, System.currentTimeMillis()) }
            )
            val rated = items.map { item ->
                val ratings = db.reviewDao().getByToiletId(item.id).map { it.rating }
                val avg = if (ratings.isEmpty()) 0.0 else ratings.average()
                item.copy(rating = avg.toFloat())
            }
            latestItems = rated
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

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        binding.mapView.onPause()
        super.onPause()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        binding.mapView.onSaveInstanceState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        binding.mapView.onDestroy()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MapActivity"
        private const val REQ_LOCATION = 1002
    }
}
