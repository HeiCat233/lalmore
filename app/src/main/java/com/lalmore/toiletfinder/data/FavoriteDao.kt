package com.lalmore.toiletfinder.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query

@Dao
interface FavoriteDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE userId = :userId AND toiletId = :toiletId")
    suspend fun delete(userId: Long, toiletId: String)

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE userId = :userId AND toiletId = :toiletId)")
    suspend fun isFavorite(userId: Long, toiletId: String): Boolean

    @Query("SELECT COUNT(*) FROM favorites WHERE userId = :userId")
    suspend fun countByUser(userId: Long): Int

    /** 收藏列表：INNER JOIN 厕所表，拿到名称/地址/坐标，按收藏时间倒序 */
    @Query(
        """
        SELECT t.id AS id, t.name AS name, t.address AS address,
               t.lat AS lat, t.lng AS lng, f.createdAt AS createdAt
        FROM favorites f
        INNER JOIN toilets t ON t.id = f.toiletId
        WHERE f.userId = :userId
        ORDER BY f.createdAt DESC
        """
    )
    suspend fun listByUser(userId: Long): List<FavoriteToilet>

    @Query("DELETE FROM favorites")
    suspend fun deleteAll()
}
