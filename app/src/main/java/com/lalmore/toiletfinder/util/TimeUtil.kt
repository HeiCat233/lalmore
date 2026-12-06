package com.lalmore.toiletfinder.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 相对时间格式化：评价列表里显示「刚刚 / 3 分钟前 / 2 小时前 / 3 天前」，
 * 超过一周回落到具体日期。比直接显示时间戳更符合点评类 App 的阅读习惯。
 */
object TimeUtil {

    private const val MINUTE = 60_000L
    private const val HOUR = 60 * MINUTE
    private const val DAY = 24 * HOUR

    fun relativeTime(timeMs: Long, now: Long = System.currentTimeMillis()): String {
        val diff = now - timeMs
        return when {
            diff < MINUTE -> "刚刚"
            diff < HOUR -> "${diff / MINUTE} 分钟前"
            diff < DAY -> "${diff / HOUR} 小时前"
            diff < 7 * DAY -> "${diff / DAY} 天前"
            else -> SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(Date(timeMs))
        }
    }
}
