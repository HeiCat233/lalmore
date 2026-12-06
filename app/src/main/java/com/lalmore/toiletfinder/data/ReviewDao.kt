package com.lalmore.toiletfinder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

@Dao
interface ReviewDao {

    @Insert
    suspend fun insert(review: ReviewEntity)

    /** 插入并返回自增主键，演示数据生成点赞关系时要用 */
    @Insert
    suspend fun insertAndGetId(review: ReviewEntity): Long

    @Insert
    suspend fun insertAll(reviews: List<ReviewEntity>)

    @Query("DELETE FROM reviews")
    suspend fun deleteAll()

    @Query("SELECT * FROM reviews ORDER BY createdAt DESC")
    suspend fun getAll(): List<ReviewEntity>

    @Query("SELECT * FROM reviews WHERE toiletId = :toiletId ORDER BY createdAt DESC")
    suspend fun getByToiletId(toiletId: String): List<ReviewEntity>

    @Query("SELECT * FROM reviews WHERE userId = :userId ORDER BY createdAt DESC")
    suspend fun getByUserId(userId: Long): List<ReviewEntity>

    @Query("SELECT COUNT(*) FROM reviews WHERE userId = :userId")
    suspend fun countByUserId(userId: Long): Int

    /** 删除自己的评价（带 userId 条件，防止误删他人） */
    @Query("DELETE FROM reviews WHERE id = :id AND userId = :userId")
    suspend fun deleteOwn(id: Long, userId: Long)

    /**
     * 按热度排序：点赞数降序，同赞数按时间降序。
     * LEFT JOIN 保证零赞评价也能出现，GROUP BY r.id 避免多赞行重复。
     */
    @Query(
        """
        SELECT r.* FROM reviews r
        LEFT JOIN review_likes l ON l.reviewId = r.id
        WHERE r.toiletId = :toiletId
        GROUP BY r.id
        ORDER BY COUNT(l.userId) DESC, r.createdAt DESC
        """
    )
    suspend fun getByToiletIdHot(toiletId: String): List<ReviewEntity>
}
