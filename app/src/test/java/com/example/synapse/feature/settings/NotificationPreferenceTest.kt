package com.example.synapse.feature.settings

import com.example.synapse.feature.discovery.DiscoverySource
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationPreferenceTest {
    @Test
    fun smsDiscoveryAlertsRequireBothIndependentSwitches() {
        assertTrue(shouldPublishDiscoveryAlert(DiscoverySource.Sms, discoveriesEnabled = true, smsEnabled = true, kakaoEnabled = false))
        assertFalse(shouldPublishDiscoveryAlert(DiscoverySource.Sms, discoveriesEnabled = false, smsEnabled = true, kakaoEnabled = true))
        assertFalse(shouldPublishDiscoveryAlert(DiscoverySource.Sms, discoveriesEnabled = true, smsEnabled = false, kakaoEnabled = true))
    }

    @Test
    fun kakaoSwitchIsIndependentForFutureKakaoDiscoveries() {
        assertTrue(shouldPublishDiscoveryAlert(DiscoverySource.KakaoTalk, discoveriesEnabled = true, smsEnabled = false, kakaoEnabled = true))
        assertFalse(shouldPublishDiscoveryAlert(DiscoverySource.KakaoTalk, discoveriesEnabled = true, smsEnabled = true, kakaoEnabled = false))
    }

    @Test
    fun otherDiscoverySourcesUseGeneralDiscoverySwitchOnly() {
        assertTrue(shouldPublishDiscoveryAlert(DiscoverySource.TestMessage, discoveriesEnabled = true, smsEnabled = false, kakaoEnabled = false))
        assertFalse(shouldPublishDiscoveryAlert(DiscoverySource.TestMessage, discoveriesEnabled = false, smsEnabled = true, kakaoEnabled = true))
        assertTrue(shouldPublishDiscoveryAlert(DiscoverySource.Example, discoveriesEnabled = true, smsEnabled = true, kakaoEnabled = true))
    }
}
