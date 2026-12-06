package com.lalmore.toiletfinder.data

import androidx.room.Entity

/**
 * 收藏关系表：一个用户收藏一间厕所。
 * 复合主键 (userId, toiletId) —— 同一用户重复收藏会被 REPLACE，天然幂等，
 * 也不需要额外写"是否已收藏"的判断列。
 */
@Entity(tableName = "favorites", primaryKeys = ["userId", "toiletId"])
data class FavoriteEntity(
    val userId: Long,
    val toiletId: String,
    val createdAt: Long
)

/** 收藏列表的 JOIN 结果：收藏时间 + 厕所卡片信息，一次查询直接喂给 RecyclerView */
data class FavoriteToilet(
    val id: String,
    val name: String,
    val address: String,
    val lat: Double,
    val lng: Double,
    val createdAt: Long
)
