package ovh.dep.pam.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ovh.dep.pam.data.AppPrefs
import ovh.dep.pam.data.PairedDeviceRepository

/**
 * Receives system-level Wi-Fi availability callbacks from [WifiTriggerMonitor]
 * and starts [PamBioForegroundService] only when paired PCs exist and the
 * connected Wi-Fi matches the configured whitelist.
 */
class WifiTriggerReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "WifiTriggerReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != WifiTriggerMonitor.ACTION_WIFI_AVAILABLE) return

        val appContext = context.applicationContext
        val network = IntentCompat.getParcelableExtra(
            intent,
            ConnectivityManager.EXTRA_NETWORK,
            Network::class.java
        )
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = AppPrefs(appContext)
                if (!prefs.wifiFilterEnabled || !prefs.serviceEnabled) {
                    return@launch
                }
                if (WifiTriggerMonitor.isInScheduledOffWindow(prefs)) {
                    Log.d(TAG, "Skipping Wi-Fi auto-start inside scheduled off window")
                    return@launch
                }
                val hasDevices = PairedDeviceRepository(appContext).getAll().isNotEmpty()
                if (!hasDevices) {
                    WifiTriggerMonitor.unregister(appContext)
                    return@launch
                }
                if (!WifiTriggerMonitor.isAllowedNow(appContext, network)) {
                    Log.d(TAG, "Connected Wi-Fi is not in allowed list; keeping service stopped")
                    return@launch
                }
                if (!PamBioForegroundService.isRunning.value) {
                    val serviceIntent = Intent(appContext, PamBioForegroundService::class.java).apply {
                        action = PamBioForegroundService.ACTION_START
                        setPackage(appContext.packageName)
                    }
                    try {
                        ContextCompat.startForegroundService(appContext, serviceIntent)
                        Log.i(TAG, "Started foreground service on trusted Wi-Fi")
                    } catch (e: Exception) {
                        Log.w(TAG, "System blocked foreground service start on Wi-Fi: ${e.message}", e)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
