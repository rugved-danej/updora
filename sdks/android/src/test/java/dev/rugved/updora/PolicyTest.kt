package dev.rugved.updora

import dev.rugved.updora.core.AutoUpdatePolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PolicyTest {

    @Test
    fun autoUpdatePolicyFlagsMatchExpectedBehavior() {
        assertTrue(AutoUpdatePolicy.DOWNLOAD.downloadsOnLaunch(isMetered = true))
        assertTrue(AutoUpdatePolicy.WIFI_ONLY.downloadsOnLaunch(isMetered = false))
        assertFalse(AutoUpdatePolicy.WIFI_ONLY.downloadsOnLaunch(isMetered = true))
        assertTrue(AutoUpdatePolicy.WIFI_ONLY.sparesMobileData)
        assertFalse(AutoUpdatePolicy.CHECK_ONLY.downloadsOnLaunch(isMetered = false))
        assertTrue(AutoUpdatePolicy.CHECK_ONLY.checksOnLaunch)
        assertFalse(AutoUpdatePolicy.OFF.checksOnLaunch)
    }
}
