package com.lalmore.toiletfinder

import com.lalmore.toiletfinder.util.PasswordUtil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** 密码加盐哈希的单元测试：验证「同密码不同盐 → 不同哈希」这一核心安全性质。 */
class PasswordUtilTest {

    @Test
    fun sameSaltSameHash() {
        val salt = PasswordUtil.newSalt()
        assertEquals(
            PasswordUtil.hash("123456", salt),
            PasswordUtil.hash("123456", salt)
        )
    }

    @Test
    fun differentSaltDifferentHash() {
        assertNotEquals(
            PasswordUtil.hash("123456", PasswordUtil.newSalt()),
            PasswordUtil.hash("123456", PasswordUtil.newSalt())
        )
    }

    @Test
    fun hashIsSha256Hex() {
        assertEquals(64, PasswordUtil.hash("123456", "salt").length)
    }

    @Test
    fun saltIs128BitHex() {
        assertEquals(32, PasswordUtil.newSalt().length)
    }
}
