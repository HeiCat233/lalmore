package com.lalmore.toiletfinder.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.lalmore.toiletfinder.R
import com.lalmore.toiletfinder.data.ReviewEntity
import com.lalmore.toiletfinder.databinding.ItemReviewBinding
import com.lalmore.toiletfinder.util.TimeUtil

/**
 * 评价列表适配器：详情页 / 我的评价页共用。
 * 支持点赞（图标 + 计数）、相对时间、长按回调（用于删除自己的评价）。
 */
class ReviewAdapter(
    private val onLikeClick: (ReviewEntity) -> Unit = {},
    private val onLongClick: ((ReviewEntity) -> Unit)? = null
) :
    ListAdapter<ReviewEntity, ReviewAdapter.ViewHolder>(DIFF) {

    inner class ViewHolder(val binding: ItemReviewBinding) :
        RecyclerView.ViewHolder(binding.root)

    /** reviewId -> 点赞数；由页面在加载评价后一次性灌入 */
    var likeCounts: Map<Long, Int> = emptyMap()
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    /** 当前用户已点赞的评价 id 集合 */
    var likedIds: Set<Long> = emptySet()
        set(value) {
            field = value
            notifyItemRangeChanged(0, itemCount)
        }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemReviewBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val review = getItem(position)
        val context = holder.itemView.context
        holder.binding.tvReviewer.text = review.userName
        holder.binding.ratingBar.rating = review.rating.toFloat()
        holder.binding.tvContent.text = review.content
        holder.binding.tvTime.text = TimeUtil.relativeTime(review.createdAt)
        // 昵称首字作为圆形头像的文字
        holder.binding.tvAvatar.text = review.userName.take(1).uppercase()

        val liked = review.id in likedIds
        val tint = ContextCompat.getColor(context, if (liked) R.color.brand_primary else R.color.text_gray)
        holder.binding.btnLike.setImageResource(
            if (liked) R.drawable.ic_thumb_up else R.drawable.ic_thumb_up_outline
        )
        holder.binding.btnLike.setColorFilter(tint)
        holder.binding.tvLikeCount.text = (likeCounts[review.id] ?: 0).toString()
        holder.binding.tvLikeCount.setTextColor(tint)
        holder.binding.btnLike.setOnClickListener { onLikeClick(review) }

        holder.binding.root.setOnLongClickListener {
            onLongClick?.let {
                it.invoke(review)
                true
            } ?: false
        }
    }

    companion object {
        private val DIFF = object : DiffUtil.ItemCallback<ReviewEntity>() {
            override fun areItemsTheSame(oldItem: ReviewEntity, newItem: ReviewEntity) =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: ReviewEntity, newItem: ReviewEntity) =
                oldItem == newItem
        }
    }
}
