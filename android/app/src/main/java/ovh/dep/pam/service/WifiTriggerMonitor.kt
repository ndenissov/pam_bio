package ovh.dep.pam.service

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import ovh.dep.pam.data.AppPrefs
import java.util.Calendar

/**
 * Registers a system-level Wi-Fi [PendingIntent] callback with [ConnectivityManager]
 * so the app can start [PamBioForegroundService] when connecting to a trusted Wi-Fi
 * network without keeping a foreground service alive while disconnected.
 */
object WifiTriggerMonitor {
    private const val TAG = "WifiTriggerMonitor"
    const val ACTION_WIFI_AVAILABLE = "ovh.dep.pam.action.WIFI_AVAILABLE"
    private const val REQUEST_CODE = 1001

    private fun createPendingIntent(context: Context): PendingIntent {
        val appContext = context.applicationContext
        val intent = Intent(appContext, WifiTriggerReceiver::class.java).apply {
            action = ACTION_WIFI_AVAILABLE
            setPackage(appContext.packageName)
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(appContext, REQUEST_CODE, intent, flags)
    }

    fun register(context: Context) {
        val appContext = context.applicationContext
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            val request = NetworkRequest.Builder()
                .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
                .build()
            cm.registerNetworkCallback(request, createPendingIntent(appContext))
            Log.d(TAG, "Registered system Wi-Fi trigger callback")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to register Wi-Fi trigger callback: ${e.message}")
        }
    }

    fun unregister(context: Context) {
        val appContext = context.applicationContext
        try {
            val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return
            cm.unregisterNetworkCallback(createPendingIntent(appContext))
            Log.d(TAG, "Unregistered system Wi-Fi trigger callback")
        } catch (e: Exception) {
            Log.d(TAG, "Unregister Wi-Fi trigger callback skipped: ${e.message}")
        }
    }

    fun syncRegistration(context: Context, hasPairedDevices: Boolean = true) {
        val appContext = context.applicationContext
        val prefs = AppPrefs(appContext)
        if (prefs.wifiFilterEnabled && prefs.serviceEnabled && hasPairedDevices) {
            register(appContext)
        } else {
            unregister(appContext)
        }
    }

    fun isAllowedNow(context: Context, network: Network? = null): Boolean {
        val appContext = context.applicationContext
        val prefs = AppPrefs(appContext)
        if (!prefs.wifiFilterEnabled) return true

        val wifiState = if (network != null) {
            try {
                val cm = appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                val caps = cm?.getNetworkCapabilities(network)
                if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) {
                    val ssid = WifiStateHelper.extractSsidFromCapabilities(caps)
                        ?: WifiStateHelper.readFallbackWifiSsid(appContext)
                    WifiConnectionState(isOnWifi = true, ssid = ssid)
                } else {
                    WifiStateHelper.getCurrentWifiState(appContext)
                }
            } catch (_: Exception) {
                WifiStateHelper.getCurrentWifiState(appContext)
            }
        } else {
            WifiStateHelper.getCurrentWifiState(appContext)
        }

        return WifiFilterPolicy.shouldRunNetworking(
            filterEnabled = prefs.wifiFilterEnabled,
            allowedSsids = prefs.allowedWifiSsids,
            isOnWifi = wifiState.isOnWifi,
            currentSsid = wifiState.ssid
        )
    }

    fun isInScheduledOffWindow(prefs: AppPrefs): Boolean {
        if (!prefs.enableServiceTimer) return false
        val now = Calendar.getInstance()
        return BootStartPolicy.isInScheduledOffWindow(
            nowHour = now.get(Calendar.HOUR_OF_DAY),
            nowMinute = now.get(Calendar.MINUTE),
            offHour = prefs.timerStartHour,
            offMinute = prefs.timerStartMinute,
            onHour = prefs.timerStopHour,
            onMinute = prefs.timerStopMinute
        )
    }

    fun evaluateAndSyncService(context: Context, hasPairedDevices: Boolean) {
        val appContext = context.applicationContext
        syncRegistration(appContext, hasPairedDevices)

        val prefs = AppPrefs(appContext)
        if (!prefs.serviceEnabled || !hasPairedDevices || isInScheduledOffWindow(prefs)) {
            stopServiceIfRunning(appContext)
            return
        }

        if (isAllowedNow(appContext)) {
            if (PamBioForegroundService.isRunning.value) {
                val intent = Intent(appContext, PamBioForegroundService::class.java).apply {
                    action = PamBioForegroundService.ACTION_NUDGE
                    setPackage(appContext.packageName)
                }
                try {
                    appContext.startService(intent)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to nudge service: ${e.message}")
                }
            } else {
                val intent = Intent(appContext, PamBioForegroundService::class.java).apply {
                    action = PamBioForegroundService.ACTION_START
                    setPackage(appContext.packageName)
                }
                try {
                    ContextCompat.startForegroundService(appContext, intent)
                } catch (e: Exception) {
                    Log.w(TAG, "Failed to start foreground service: ${e.message}")
                }
            }
        } else {
            stopServiceIfRunning(appContext)
        }
    }

    private fun stopServiceIfRunning(context: Context) {
        if (!PamBioForegroundService.isRunning.value) return
        val intent = Intent(context, PamBioForegroundService::class.java).apply {
            action = PamBioForegroundService.ACTION_STOP
            setPackage(context.packageName)
        }
        try {
            context.startService(intent)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to stop service: ${e.message}")
        }
    }
}
