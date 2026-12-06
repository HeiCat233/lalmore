package com.lalmore.toiletfinder

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.chip.Chip
import com.lalmore.toiletfinder.data.FavoriteEntity
import com.lalmore.toiletfinder.data.ReviewEntity
import com.lalmore.toiletfinder.data.ReviewLikeEntity
import com.lalmore.toiletfinder.databinding.ActivityToiletDetailBinding
import com.lalmore.toiletfinder.databinding.SheetPublishReviewBinding
import com.lalmore.toiletfinder.ui.LoginActivity
import com.lalmore.toiletfinder.ui.ReviewAdapter
import com.lalmore.toiletfinder.ui.ToiletBlockColors
import com.lalmore.toiletfinder.util.DistanceUtil
import com.lalmore.toiletfinder.util.SessionManager
import kotlinx.coroutines.launch

/**
 * 厕所详情页（点评商家页结构）：
 *   头图 + 信息白卡（星级/分数/评价数/距离/标签）+ 收藏 + 步行导航 + 评价流。
 *   新增：收藏星标、标签点击筛选、最新/最热排序、评价点赞、分享、长按复制地址。
 */
class ToiletDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivityToiletDetailBinding
    private lateinit var reviewAdapter: ReviewAdapter
    private lateinit var session: SessionManager

    private lateinit var toiletId: String
    private var toiletLat: Double = 0.0
    private var toiletLng: Double = 0.0
    private var toiletName: String = ""
    private var toiletAddress: String = ""

    private var allReviews: List<ReviewEntity> = emptyList()
    private var sortByHot = false
    private var tagFilter: String? = null
    private var isFavorite = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityToiletDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        toiletId = intent.getStringExtra(EXTRA_ID) ?: ""
        toiletName = intent.getStringExtra(EXTRA_NAME).orEmpty()
        toiletAddress = intent.getStringExtra(EXTRA_ADDRESS).orEmpty()
        toiletLat = intent.getDoubleExtra(EXTRA_LAT, 0.0)
        toiletLng = intent.getDoubleExtra(EXTRA_LNG, 0.0)

        binding.tvToiletName.text = toiletName.ifEmpty { getString(R.string.default_toilet_name) }
        binding.tvToiletAddress.text = getString(
            R.string.address_line,
            toiletAddress.ifEmpty { getString(R.string.address_unknown) },
            DistanceUtil.haversineMeters(session.getLastLat(), session.getLastLng(), toiletLat, toiletLng)
        )
        // 头图与首页列表色块同色：列表里认准颜色，点进来颜色一致
        binding.headBanner.setBackgroundResource(ToiletBlockColors.blockFor(toiletId))
        binding.btnBack.setOnClickListener { finish() }

        reviewAdapter = ReviewAdapter(onLikeClick = ::toggleLike)
        binding.recyclerReviews.layoutManager = LinearLayoutManager(this)
        binding.recyclerReviews.adapter = reviewAdapter

        binding.btnNavigate.setOnClickListener { navigateOnFoot() }
        binding.btnFavorite.setOnClickListener { toggleFavorite() }
        binding.btnShare.setOnClickListener { shareToilet() }
        binding.tvToiletAddress.setOnLongClickListener {
            copyAddress()
            true
        }
        binding.tvSortLatest.setOnClickListener { switchSort(false) }
        binding.tvSortHot.setOnClickListener { switchSort(true) }
        binding.fabWriteReview.setOnClickListener { onWriteReviewClicked() }

        refreshFavoriteState()
        loadReviews()
    }

    override fun onResume() {
        super.onResume()
        // 从登录页返回后，收藏状态可能需要刷新
        refreshFavoriteState()
    }

    // ---------- 收藏 ----------

    private fun refreshFavoriteState() {
        if (!session.isLoggedIn()) {
            updateFavoriteUi(false)
            return
        }
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            isFavorite = db.favoriteDao().isFavorite(session.getUserId(), toiletId)
            updateFavoriteUi(isFavorite)
        }
    }

    private fun updateFavoriteUi(favorite: Boolean) {
        binding.btnFavorite.text = getString(if (favorite) R.string.favorited else R.string.favorite)
        binding.btnFavorite.setIconResource(if (favorite) R.drawable.ic_star else R.drawable.ic_star_border)
    }

    private fun toggleFavorite() {
        if (!session.isLoggedIn()) {
            Toast.makeText(this, R.string.login_required, Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            val uid = session.getUserId()
            if (isFavorite) {
                db.favoriteDao().delete(uid, toiletId)
                isFavorite = false
                Toast.makeText(this@ToiletDetailActivity, R.string.favorite_removed, Toast.LENGTH_SHORT).show()
            } else {
                db.favoriteDao().insert(FavoriteEntity(uid, toiletId, System.currentTimeMillis()))
                isFavorite = true
                Toast.makeText(this@ToiletDetailActivity, R.string.favorite_added, Toast.LENGTH_SHORT).show()
            }
            updateFavoriteUi(isFavorite)
        }
    }

    // ---------- 分享 / 复制地址 ----------

    private fun shareToilet() {
        val text = getString(
            R.string.share_text,
            toiletName.ifEmpty { getString(R.string.default_toilet_name) },
            toiletAddress.ifEmpty { getString(R.string.address_unknown) }
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.share_chooser)))
    }

    private fun copyAddress() {
        val address = toiletAddress.ifEmpty { getString(R.string.address_unknown) }
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("toilet_address", address))
        Toast.makeText(this, R.string.address_copied, Toast.LENGTH_SHORT).show()
    }

    // ---------- 评价系统 ----------

    private fun switchSort(hot: Boolean) {
        if (sortByHot == hot) return
        sortByHot = hot
        binding.tvSortLatest.setTextColor(
            ContextCompat.getColor(this, if (hot) R.color.text_gray else R.color.brand_primary)
        )
        binding.tvSortHot.setTextColor(
            ContextCompat.getColor(this, if (hot) R.color.brand_primary else R.color.text_gray)
        )
        loadReviews()
    }

    private fun loadReviews() {
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            allReviews = if (sortByHot) {
                db.reviewDao().getByToiletIdHot(toiletId)
            } else {
                db.reviewDao().getByToiletId(toiletId)
            }

            val uid = session.getUserId()
            val likedIds = if (uid > 0) db.reviewLikeDao().likedReviewIds(uid).toSet() else emptySet()
            val counts = db.reviewLikeDao().allCounts().associate { it.reviewId to it.count }
            reviewAdapter.likedIds = likedIds
            reviewAdapter.likeCounts = counts

            applyFilterAndShow()
            updateSummary(allReviews)
            showMetrics(allReviews)
            renderTagChips(allReviews)
        }
    }

    /** 标签筛选后的列表渲染；tagFilter 为空时显示全部 */
    private fun applyFilterAndShow() {
        val shown = tagFilter?.let { tag ->
            allReviews.filter { review ->
                review.tags.split(",").map { it.trim() }.contains(tag)
            }
        } ?: allReviews
        reviewAdapter.submitList(shown)
        binding.tvEmptyReviews.visibility = if (shown.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateSummary(reviews: List<ReviewEntity>) {
        if (reviews.isEmpty()) {
            binding.ratingOverall.rating = 0f
            binding.tvScore.text = getString(R.string.score_none)
            binding.tvReviewSummary.text = getString(R.string.review_summary_empty)
        } else {
            val avg = reviews.map { it.rating }.average().toFloat()
            binding.ratingOverall.rating = avg
            binding.tvScore.text = String.format("%.1f", avg)
            binding.tvReviewSummary.text = getString(R.string.review_count_fmt, reviews.size)
        }
    }

    /** 厕所指标卡（购房软件式三格）：结论取最近一条评价，统计来自所有人 */
    private fun showMetrics(reviews: List<ReviewEntity>) {
        val paperReviews = reviews.filter { it.paperStatus >= 0 }
        val sinkReviews = reviews.filter { it.sinkType >= 0 }
        val cleanReviews = reviews.filter { it.cleaned >= 0 }

        if (paperReviews.isEmpty() && sinkReviews.isEmpty() && cleanReviews.isEmpty()) {
            binding.cardMetrics.visibility = View.GONE
            return
        }
        binding.cardMetrics.visibility = View.VISIBLE
        binding.tvMetricsSource.text = getString(R.string.metrics_source_fmt, reviews.size)

        val paperLatest = paperReviews.firstOrNull()?.paperStatus ?: -1
        binding.tvMetricPaper.text = paperLabel(paperLatest)
        binding.tvMetricPaperStat.text = getString(
            R.string.metric_stat_fmt,
            paperReviews.count { it.paperStatus == 2 },
            paperReviews.size
        )
        val sinkLatest = sinkReviews.firstOrNull()?.sinkType ?: -1
        binding.tvMetricSink.text = sinkLabel(sinkLatest)
        binding.tvMetricSinkStat.text = getString(
            R.string.metric_stat_fmt,
            sinkReviews.count { it.sinkType == 1 },
            sinkReviews.size
        )
        val cleanLatest = cleanReviews.firstOrNull()?.cleaned ?: -1
        binding.tvMetricClean.text = cleanLabel(cleanLatest)
        binding.tvMetricCleanStat.text = getString(
            R.string.metric_stat_fmt,
            cleanReviews.count { it.cleaned == 1 },
            cleanReviews.size
        )
    }

    private fun paperLabel(v: Int) = getString(
        when (v) {
            2 -> R.string.paper_2
            1 -> R.string.paper_1
            0 -> R.string.paper_0
            else -> R.string.score_none
        }
    )

    private fun sinkLabel(v: Int) = getString(
        when (v) {
            2 -> R.string.sink_2
            1 -> R.string.sink_1
            0 -> R.string.sink_0
            else -> R.string.score_none
        }
    )

    private fun cleanLabel(v: Int) = getString(
        when (v) {
            1 -> R.string.clean_1
            0 -> R.string.clean_0
            else -> R.string.score_none
        }
    )

    /**
     * 「大家都在说」标签：统计所有评价勾选的标签，取前 5 个生成可点击 Chip。
     * 点一下筛选评价，再点一下取消——纯本地过滤，不查库。
     */
    private fun renderTagChips(reviews: List<ReviewEntity>) {
        val counts = reviews
            .flatMap { it.tags.split(",").map { t -> t.trim() } }
            .filter { it.isNotEmpty() }
            .groupBy { it }
            .mapValues { it.value.size }

        binding.chipTags.removeAllViews()
        if (counts.isEmpty()) {
            binding.chipTags.visibility = View.GONE
            return
        }
        binding.chipTags.visibility = View.VISIBLE
        counts.entries.sortedByDescending { it.value }.take(5).forEach { (tag, count) ->
            val chip = Chip(this).apply {
                text = "$tag ×$count"
                isCheckable = true
                isChecked = tag == tagFilter
                setOnClickListener {
                    tagFilter = if (tagFilter == tag) null else tag
                    renderTagChips(allReviews)
                    applyFilterAndShow()
                }
            }
            binding.chipTags.addView(chip)
        }
    }

    private fun toggleLike(review: ReviewEntity) {
        if (!session.isLoggedIn()) {
            Toast.makeText(this, R.string.login_required, Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            val uid = session.getUserId()
            val alreadyLiked = db.reviewLikeDao().likedReviewIds(uid).contains(review.id)
            if (alreadyLiked) {
                db.reviewLikeDao().delete(review.id, uid)
            } else {
                db.reviewLikeDao().insert(ReviewLikeEntity(review.id, uid, System.currentTimeMillis()))
            }
            loadReviews()
        }
    }

    private fun onWriteReviewClicked() {
        if (!session.isLoggedIn()) {
            // 未登录：引导去登录（登录成功返回后自动带上身份）
            Toast.makeText(this, R.string.login_required, Toast.LENGTH_SHORT).show()
            startActivity(Intent(this, LoginActivity::class.java))
            return
        }
        showPublishSheet()
    }

    private fun showPublishSheet() {
        val sheet = BottomSheetDialog(this)
        val sheetBinding = SheetPublishReviewBinding.inflate(LayoutInflater.from(this))
        sheet.setContentView(sheetBinding.root)

        // 指标默认选中第一项（演示时不易空值）
        sheetBinding.tgPaper.check(R.id.btn_paper_ok)
        sheetBinding.tgSink.check(R.id.btn_sink_public)
        sheetBinding.tgClean.check(R.id.btn_clean_yes)

        sheetBinding.tvIdentity.text = getString(R.string.publish_identity, session.getNickname())
        sheetBinding.btnSubmit.setOnClickListener {
            val content = sheetBinding.etContent.text.toString().trim()
            if (content.isEmpty()) {
                sheetBinding.etContent.error = getString(R.string.review_content_required)
                return@setOnClickListener
            }
            // 勾选的标签取文字，逗号拼接入库（ChipGroup 只回传 id，需反查文本）
            val tags = sheetBinding.chipGroupTags.checkedChipIds
                .mapNotNull { id ->
                    sheetBinding.root.findViewById<com.google.android.material.chip.Chip>(id)?.text?.toString()
                }
                .joinToString(",")
            // 三项指标：ToggleGroup 单选 → 映射数值入库
            val paper = when (sheetBinding.tgPaper.checkedButtonId) {
                R.id.btn_paper_ok -> 2
                R.id.btn_paper_mid -> 1
                R.id.btn_paper_no -> 0
                else -> -1
            }
            val sink = when (sheetBinding.tgSink.checkedButtonId) {
                R.id.btn_sink_public -> 1
                R.id.btn_sink_private -> 2
                R.id.btn_sink_none -> 0
                else -> -1
            }
            val clean = when (sheetBinding.tgClean.checkedButtonId) {
                R.id.btn_clean_yes -> 1
                R.id.btn_clean_no -> 0
                else -> -1
            }

            val review = ReviewEntity(
                toiletId = toiletId,
                userName = session.getNickname(),
                rating = sheetBinding.rbStars.progress.takeIf { it > 0 } ?: 5,
                content = content,
                createdAt = System.currentTimeMillis(),
                userId = session.getUserId(),
                tags = tags,
                paperStatus = paper,
                sinkType = sink,
                cleaned = clean
            )
            lifecycleScope.launch {
                (application as ToiletApp).database.reviewDao().insert(review)
                sheet.dismiss()
                Toast.makeText(this@ToiletDetailActivity, R.string.review_published, Toast.LENGTH_SHORT).show()
                loadReviews()
            }
        }
        sheet.show()
    }

    // ---------- 步行导航（URL Scheme + 网页回退） ----------

    private fun navigateOnFoot() {
        val name = Uri.encode(toiletName.ifEmpty { getString(R.string.default_destination) })
        val amapUri = Uri.parse(
            "amapuri://route/plan/?dlat=$toiletLat&dlon=$toiletLng&dname=$name&dev=0&t=2"
        )
        val intent = Intent(Intent.ACTION_VIEW, amapUri).apply { setPackage("com.autonavi.minimap") }
        try {
            startActivity(intent)
        } catch (e: Exception) {
            Log.w(TAG, "未检测到高德地图App，回退网页版导航", e)
            val webUri = Uri.parse("https://uri.amap.com/navigation?to=$toiletLng,$toiletLat,$name&mode=walk&src=lalmore")
            try {
                startActivity(Intent(Intent.ACTION_VIEW, webUri))
            } catch (e2: Exception) {
                Toast.makeText(this, R.string.no_browser, Toast.LENGTH_SHORT).show()
            }
        }
    }

    companion object {
        private const val TAG = "ToiletDetail"
        const val EXTRA_ID = "extra_id"
        const val EXTRA_NAME = "extra_name"
        const val EXTRA_ADDRESS = "extra_address"
        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LNG = "extra_lng"
    }
}
