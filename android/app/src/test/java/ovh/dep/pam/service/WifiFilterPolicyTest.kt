package ovh.dep.pam.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiFilterPolicyTest {

    @Test
    fun normalizeSsidHandlesQuotesPlaceholdersAndWhitespace() {
        assertNull(WifiFilterPolicy.normalizeSsid(null))
        assertNull(WifiFilterPolicy.normalizeSsid(""))
        assertNull(WifiFilterPolicy.normalizeSsid("   "))
        assertNull(WifiFilterPolicy.normalizeSsid("\"\""))
        assertNull(WifiFilterPolicy.normalizeSsid("\"   \""))
        assertNull(WifiFilterPolicy.normalizeSsid("<unknown ssid>"))
        assertNull(WifiFilterPolicy.normalizeSsid("\"<unknown ssid>\""))
        assertNull(WifiFilterPolicy.normalizeSsid("0x"))
        assertNull(WifiFilterPolicy.normalizeSsid("\"0X\""))

        assertEquals("HomeWiFi", WifiFilterPolicy.normalizeSsid("HomeWiFi"))
        assertEquals("HomeWiFi", WifiFilterPolicy.normalizeSsid("\"HomeWiFi\""))
        assertEquals("Home WiFi 5G", WifiFilterPolicy.normalizeSsid("  \" Home WiFi 5G \"  "))
        assertEquals("我的路由器", WifiFilterPolicy.normalizeSsid("\"我的路由器\""))
    }

    @Test
    fun shouldRunNetworkingWhenFilterDisabled() {
        assertTrue(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = false,
                allowedSsids = setOf("HomeWiFi"),
                isOnWifi = false,
                currentSsid = null
            )
        )
        assertTrue(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = false,
                allowedSsids = setOf("HomeWiFi"),
                isOnWifi = true,
                currentSsid = "OfficeWiFi"
            )
        )
    }

    @Test
    fun shouldRunNetworkingWhenOffWifi() {
        assertFalse(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = emptySet(),
                isOnWifi = false,
                currentSsid = null
            )
        )
        assertFalse(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = setOf("HomeWiFi"),
                isOnWifi = false,
                currentSsid = "HomeWiFi"
            )
        )
    }

    @Test
    fun shouldRunNetworkingWithEmptyWhitelistAllowsAnyWifi() {
        assertTrue(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = emptySet(),
                isOnWifi = true,
                currentSsid = null
            )
        )
        assertTrue(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = setOf("  ", "<unknown ssid>"),
                isOnWifi = true,
                currentSsid = "<unknown ssid>"
            )
        )
    }

    @Test
    fun shouldRunNetworkingMatchesAllowedSsids() {
        val allowed = setOf("\"HomeWiFi\"", "Lab-5G")
        assertTrue(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = allowed,
                isOnWifi = true,
                currentSsid = "HomeWiFi"
            )
        )
        assertTrue(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = allowed,
                isOnWifi = true,
                currentSsid = "\"Lab-5G\""
            )
        )
        assertFalse(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = allowed,
                isOnWifi = true,
                currentSsid = "CoffeeShop"
            )
        )
        assertFalse(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = allowed,
                isOnWifi = true,
                currentSsid = "<unknown ssid>"
            )
        )
        assertFalse(
            WifiFilterPolicy.shouldRunNetworking(
                filterEnabled = true,
                allowedSsids = allowed,
                isOnWifi = true,
                currentSsid = null
            )
        )
    }
}
