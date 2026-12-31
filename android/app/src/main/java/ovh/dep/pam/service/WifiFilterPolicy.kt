package ovh.dep.pam.service

/**
 * Pure-Kotlin Wi-Fi SSID normalization and filtering policy shared by
 * [PamBioForegroundService], settings UI, and [ovh.dep.pam.data.AppPrefs].
 */
object WifiFilterPolicy {
    /**
     * Normalizes a raw SSID reported by Android APIs or entered by the user.
     * Strips a single pair of surrounding double quotes and treats blank,
     * `<unknown ssid>`, and `0x` placeholders as unavailable (`null`).
     */
    fun normalizeSsid(raw: String?): String? {
        if (raw == null) return null
        var value = raw.trim()
        if (value.length >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length - 1).trim()
        }
        if (value.isBlank()) return null
        if (value.equals("<unknown ssid>", ignoreCase = true)) return null
        if (value.equals("0x", ignoreCase = true)) return null
        return value
    }

    /**
     * Returns a normalized set of allowed SSIDs with invalid/blank entries removed.
     */
    fun normalizeAllowedSsids(rawSsids: Collection<String>): Set<String> {
        val result = LinkedHashSet<String>()
        for (raw in rawSsids) {
            normalizeSsid(raw)?.let { result.add(it) }
        }
        return result
    }

    /**
     * Determines whether networking/discovery should be active given the current
     * Wi-Fi filter configuration and network state.
     *
     * Rules:
     * - Filter disabled -> always allow.
     * - Filter enabled and not on Wi-Fi -> pause.
     * - Filter enabled, on Wi-Fi, empty whitelist -> allow any Wi-Fi.
     * - Filter enabled, on Wi-Fi, non-empty whitelist -> allow only if current SSID matches.
     */
    fun shouldRunNetworking(
        filterEnabled: Boolean,
        allowedSsids: Set<String>,
        isOnWifi: Boolean,
        currentSsid: String?
    ): Boolean {
        if (!filterEnabled) return true
        if (!isOnWifi) return false
        val allowed = normalizeAllowedSsids(allowedSsids)
        if (allowed.isEmpty()) return true
        val ssid = normalizeSsid(currentSsid) ?: return false
        return ssid in allowed
    }
}
