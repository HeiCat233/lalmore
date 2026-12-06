package com.lalmore.toiletfinder.data

import androidx.room.Entity

/**
 * 评价点赞表：一个用户对一条评价点一次赞。
 * 复合主键 (reviewId, userId) 保证「一人一赞」，取消点赞就是删掉这一行。
 */
@Entity(tableName = "review_likes", primaryKeys = ["reviewId", "userId"])
data class ReviewLikeEntity(
    val reviewId: Long,
    val userId: Long,
    val createdAt: Long
)
