package com.lalmore.toiletfinder.ui

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.lalmore.toiletfinder.R
import com.lalmore.toiletfinder.ToiletApp
import com.lalmore.toiletfinder.data.ReviewEntity
import com.lalmore.toiletfinder.databinding.ActivityMyReviewsBinding
import com.lalmore.toiletfinder.util.SessionManager
import kotlinx.coroutines.launch

/**
 * 我的评价：当前账号发布过的全部评价，长按弹确认框删除。
 * 删除只带 userId 条件（ReviewDao.deleteOwn），防止误删他人数据。
 */
class MyReviewsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMyReviewsBinding
    private lateinit var adapter: ReviewAdapter
    private lateinit var session: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMyReviewsBinding.inflate(layoutInflater)
        setContentView(binding.root)
        session = SessionManager(this)

        binding.btnBack.setOnClickListener { finish() }
        adapter = ReviewAdapter(onLongClick = ::confirmDelete)
        binding.recyclerMyReviews.layoutManager = LinearLayoutManager(this)
        binding.recyclerMyReviews.adapter = adapter
        load()
    }

    private fun load() {
        lifecycleScope.launch {
            val db = (application as ToiletApp).database
            val uid = session.getUserId()
            val reviews = if (uid > 0) db.reviewDao().getByUserId(uid) else emptyList()
            adapter.submitList(reviews)
            binding.tvEmpty.visibility = if (reviews.isEmpty()) View.VISIBLE else View.GONE
        }
    }

    private fun confirmDelete(review: ReviewEntity) {
        AlertDialog.Builder(this)
            .setTitle(R.string.delete_review)
            .setMessage(R.string.delete_review_confirm)
            .setPositiveButton(R.string.delete_review) { _, _ ->
                lifecycleScope.launch {
                    (application as ToiletApp).database.reviewDao()
                        .deleteOwn(review.id, session.getUserId())
                    Toast.makeText(this@MyReviewsActivity, R.string.review_deleted, Toast.LENGTH_SHORT).show()
                    load()
                }
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
