package com.aven.feature.settings

import com.aven.core.network.update.compareAppVersions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateVersionCompareTest {

    @Test
    fun `release outranks prerelease of same core`() {
        assertTrue(compareAppVersions("1.0.0", "1.0.0-beta.1") > 0)
        assertTrue(compareAppVersions("1.0.0-beta.1", "1.0.0") < 0)
    }

    @Test
    fun `beta numbers compare numerically`() {
        assertTrue(compareAppVersions("1.0.0-beta.2", "1.0.0-beta.1") > 0)
        assertTrue(compareAppVersions("1.0.0-beta.10", "1.0.0-beta.2") > 0)
        assertTrue(compareAppVersions("1.0.0-beta.1", "1.0.0-beta.2") < 0)
    }

    @Test
    fun `equal versions compare zero`() {
        assertEquals(0, compareAppVersions("1.0.0-beta.1", "1.0.0-beta.1"))
        assertEquals(0, compareAppVersions("v1.0.0", "1.0.0"))
        assertEquals(0, compareAppVersions("1.0", "1.0.0"))
    }

    @Test
    fun `core version dominates prerelease`() {
        assertTrue(compareAppVersions("1.0.1-beta.1", "1.0.0") > 0)
        assertTrue(compareAppVersions("2.0.0-beta.1", "1.9.9") > 0)
        assertTrue(compareAppVersions("1.0.0-beta.1", "1.0.1") < 0)
    }

    @Test
    fun `shorter prerelease is lower when prefix equal`() {
        assertTrue(compareAppVersions("1.0.0-beta", "1.0.0-beta.1") < 0)
        assertTrue(compareAppVersions("1.0.0-beta.1", "1.0.0-beta") > 0)
    }

    @Test
    fun `numeric identifiers rank below alphanumeric`() {
        assertTrue(compareAppVersions("1.0.0-1", "1.0.0-alpha") < 0)
        assertTrue(compareAppVersions("1.0.0-alpha", "1.0.0-1") > 0)
    }
}
