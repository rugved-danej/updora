package dev.rugved.updora

import dev.rugved.updora.core.AutoUpdatePolicy
import dev.rugved.updora.core.UpdateCallbacks
import dev.rugved.updora.core.UpdateCheckInterval
import dev.rugved.updora.core.UpdateConfig
import dev.rugved.updora.core.UpdateStage
import dev.rugved.updora.core.UpdateStrings
import dev.rugved.updora.source.JsonReleaseSource
import org.junit.Assert.assertEquals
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

    @Test
    fun monthlyIntervalAndCustomConfigFlexibilityWork() {
        assertEquals(43200L, UpdateCheckInterval.MONTHLY.minutes)
        assertEquals("Monthly", UpdateCheckInterval.MONTHLY.label)

        var seenStage: UpdateStage? = null
        val config = UpdateConfig(
            appName = "Demo",
            currentVersion = "1.0.0",
            fileProviderAuthority = "dev.demo.provider",
            releaseSource = JsonReleaseSource("https://example.com/latest.json"),
            customHeaders = mapOf("X-App-Client" to "demo"),
            enabled = false,
            intervalMinutesProvider = { 90L },
            strings = UpdateStrings(
                historyAction = "Release log",
                checkAgainAction = "Recheck",
                notConfiguredDescription = "Pending setup"
            ),
            callbacks = UpdateCallbacks(onStageChanged = { seenStage = it })
        )

        assertFalse(config.enabled)
        assertEquals("demo", config.customHeaders["X-App-Client"])
        assertEquals(90L, config.intervalMinutesProvider?.invoke())
        assertEquals("Release log", config.strings.historyAction)
        assertEquals("Recheck", config.strings.checkAgainAction)
        assertEquals("Pending setup", config.strings.notConfiguredDescription)
        config.callbacks.onStageChanged?.invoke(UpdateStage.UP_TO_DATE)
        assertEquals(UpdateStage.UP_TO_DATE, seenStage)
    }
}
