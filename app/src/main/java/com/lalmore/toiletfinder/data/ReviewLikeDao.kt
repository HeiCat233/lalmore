package com.lalmore.toiletfinder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

/** 点赞聚合结果：一次查出所有评价的点赞数，避免逐条 count 的 N+1 查询 */
data class ReviewLikeCount(
    val reviewId: Long,
    val count: Int
)

@Dao
interface ReviewLikeDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(like: ReviewLikeEntity)

    @Query("DELETE FROM review_likes WHERE reviewId = :reviewId AND userId = :userId")
    suspend fun delete(reviewId: Long, userId: Long)

    /** 当前用户点过赞的评价 id 集合（一次性取出，避免逐条查询） */
    @Query("SELECT reviewId FROM review_likes WHERE userId = :userId")
    suspend fun likedReviewIds(userId: Long): List<Long>

    @Query("SELECT COUNT(*) FROM review_likes WHERE reviewId = :reviewId")
    suspend fun countByReview(reviewId: Long): Int

    @Query("SELECT reviewId, COUNT(*) AS count FROM review_likes GROUP BY reviewId")
    suspend fun allCounts(): List<ReviewLikeCount>

    /** 我的获赞总数：别人给我的评价点的赞 */
    @Query(
        """
        SELECT COUNT(*) FROM review_likes l
        INNER JOIN reviews r ON r.id = l.reviewId
        WHERE r.userId = :userId
        """
    )
    suspend fun receivedLikesByUser(userId: Long): Int

    @Query("DELETE FROM review_likes")
    suspend fun deleteAll()
}
