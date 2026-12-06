package com.lalmore.toiletfinder

import com.lalmore.toiletfinder.util.TimeUtil
import org.junit.Assert.assertEquals
import org.junit.Test

/** 相对时间的边界测试：59 秒 / 60 秒 / 1 小时 / 24 小时 / 7 天。 */
class TimeUtilTest {

    private val now = 1_700_000_000_000L

    @Test
    fun underOneMinuteIsJustNow() {
        assertEquals("刚刚", TimeUtil.relativeTime(now - 59_000, now))
    }

    @Test
    fun oneMinuteShowsMinutes() {
        assertEquals("1 分钟前", TimeUtil.relativeTime(now - 60_000, now))
    }

    @Test
    fun oneHourShowsHours() {
        assertEquals("1 小时前", TimeUtil.relativeTime(now - 3_600_000, now))
    }

    @Test
    fun oneDayShowsDays() {
        assertEquals("1 天前", TimeUtil.relativeTime(now - 86_400_000, now))
    }

    @Test
    fun sevenDaysFallsBackToDate() {
        val text = TimeUtil.relativeTime(now - 8 * 86_400_000L, now)
        assertEquals(10, text.length) // yyyy-MM-dd
    }
}
