package ovh.dep.pam.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat

data class WifiConnectionState(
    val isOnWifi: Boolean,
    val ssid: String?
)

object WifiStateHelper {

    fun hasFineLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasBackgroundLocationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_BACKGROUND_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun extractSsidFromCapabilities(capabilities: NetworkCapabilities?): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val wifiInfo = capabilities?.transportInfo as? WifiInfo
            return WifiFilterPolicy.normalizeSsid(wifiInfo?.ssid)
        }
        return null
    }

    @Suppress("DEPRECATION")
    fun readFallbackWifiSsid(context: Context): String? {
        return try {
            val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            WifiFilterPolicy.normalizeSsid(wifiManager?.connectionInfo?.ssid)
        } catch (_: Exception) {
            null
        }
    }

    fun getCurrentWifiState(context: Context): WifiConnectionState {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return WifiConnectionState(isOnWifi = false, ssid = null)
            val activeNetwork = cm.activeNetwork
                ?: return WifiConnectionState(isOnWifi = false, ssid = null)
            val caps = cm.getNetworkCapabilities(activeNetwork)
                ?: return WifiConnectionState(isOnWifi = false, ssid = null)
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val ssid = extractSsidFromCapabilities(caps) ?: readFallbackWifiSsid(context)
                WifiConnectionState(isOnWifi = true, ssid = ssid)
            } else {
                WifiConnectionState(isOnWifi = false, ssid = null)
            }
        } catch (_: Exception) {
            WifiConnectionState(isOnWifi = false, ssid = null)
        }
    }
}
