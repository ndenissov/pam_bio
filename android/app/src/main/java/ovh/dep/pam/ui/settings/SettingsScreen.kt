package ovh.dep.pam.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import ovh.dep.pam.R
import ovh.dep.pam.data.PairedDeviceRepository
import ovh.dep.pam.service.WifiFilterPolicy
import ovh.dep.pam.service.WifiStateHelper
import ovh.dep.pam.service.WifiTriggerMonitor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAbout: () -> Unit
) {
    val context = LocalContext.current
    var showLangMenu by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        val prefs = remember { ovh.dep.pam.data.AppPrefs(context) }
        var requireBiometric by remember { mutableStateOf(prefs.requireBiometricOnStart) }
        var disableScreenshots by remember { mutableStateOf(prefs.disableScreenshots) }
        var autoStartOnBoot by remember { mutableStateOf(prefs.autoStartOnBoot) }
        var enableTimer by remember { mutableStateOf(prefs.enableServiceTimer) }
        var startHour by remember { mutableStateOf(prefs.timerStartHour) }
        var startMinute by remember { mutableStateOf(prefs.timerStartMinute) }
        var stopHour by remember { mutableStateOf(prefs.timerStopHour) }
        var stopMinute by remember { mutableStateOf(prefs.timerStopMinute) }
        var wifiFilterEnabled by remember { mutableStateOf(prefs.wifiFilterEnabled) }
        var allowedSsids by remember { mutableStateOf(prefs.allowedWifiSsids.sorted()) }
        var hasFineLocation by remember { mutableStateOf(WifiStateHelper.hasFineLocationPermission(context)) }
        var hasBgLocation by remember { mutableStateOf(WifiStateHelper.hasBackgroundLocationPermission(context)) }
        var showAddSsidDialog by remember { mutableStateOf(false) }
        var manualSsidInput by remember { mutableStateOf("") }
        var wifiStatusHint by remember { mutableStateOf<String?>(null) }

        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    hasFineLocation = WifiStateHelper.hasFineLocationPermission(context)
                    hasBgLocation = WifiStateHelper.hasBackgroundLocationPermission(context)
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        val locationPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestMultiplePermissions()
        ) {
            hasFineLocation = WifiStateHelper.hasFineLocationPermission(context)
            hasBgLocation = WifiStateHelper.hasBackgroundLocationPermission(context)
            if (hasFineLocation) {
                wifiStatusHint = null
                notifyWifiFilterChanged(context)
            }
        }

        val powerManager = remember { context.getSystemService(Context.POWER_SERVICE) as PowerManager }
        val isIgnoringBatteryOpt = remember { powerManager.isIgnoringBatteryOptimizations(context.packageName) }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            
            SwitchSettingsItem(
                icon = Icons.Filled.Lock,
                title = stringResource(R.string.settings_bio_title),
                subtitle = stringResource(R.string.settings_bio_desc),
                checked = requireBiometric,
                onCheckedChange = { 
                    requireBiometric = it
                    prefs.requireBiometricOnStart = it 
                }
            )

            SwitchSettingsItem(
                icon = Icons.Filled.VisibilityOff,
                title = stringResource(R.string.settings_screenshots_title),
                subtitle = stringResource(R.string.settings_screenshots_desc),
                checked = disableScreenshots,
                onCheckedChange = { 
                    disableScreenshots = it
                    prefs.disableScreenshots = it 
                }
            )

            HorizontalDivider()

            SwitchSettingsItem(
                icon = Icons.Filled.PowerSettingsNew,
                title = stringResource(R.string.settings_autostart_title),
                subtitle = stringResource(R.string.settings_autostart_desc),
                checked = autoStartOnBoot,
                onCheckedChange = {
                    autoStartOnBoot = it
                    prefs.autoStartOnBoot = it
                }
            )

            SettingsItem(
                icon = Icons.Filled.BatteryChargingFull,
                title = stringResource(R.string.settings_battery_title),
                subtitle = if (isIgnoringBatteryOpt) {
                    stringResource(R.string.settings_battery_unrestricted)
                } else {
                    stringResource(R.string.settings_battery_restricted)
                },
                onClick = {
                    val batteryIntent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    try {
                        context.startActivity(batteryIntent)
                    } catch (_: Exception) {
                        val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.parse("package:${context.packageName}")
                        }
                        context.startActivity(detailsIntent)
                    }
                }
            )

            HorizontalDivider()

            SwitchSettingsItem(
                icon = Icons.Filled.Schedule,
                title = stringResource(R.string.settings_timer_title),
                subtitle = stringResource(R.string.settings_timer_desc),
                checked = enableTimer,
                onCheckedChange = { 
                    enableTimer = it
                    prefs.enableServiceTimer = it
                    ovh.dep.pam.service.ServiceScheduler.updateSchedule(context)
                }
            )

            if (enableTimer) {
                Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                    TimePickerButton(
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        label = stringResource(R.string.settings_timer_start),
                        hour = startHour,
                        minute = startMinute,
                        onTimeSelected = { h, m ->
                            startHour = h
                            startMinute = m
                            prefs.timerStartHour = h
                            prefs.timerStartMinute = m
                            ovh.dep.pam.service.ServiceScheduler.updateSchedule(context)
                        }
                    )
                    TimePickerButton(
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                        label = stringResource(R.string.settings_timer_stop),
                        hour = stopHour,
                        minute = stopMinute,
                        onTimeSelected = { h, m ->
                            stopHour = h
                            stopMinute = m
                            prefs.timerStopHour = h
                            prefs.timerStopMinute = m
                            ovh.dep.pam.service.ServiceScheduler.updateSchedule(context)
                        }
                    )
                }
            }

            HorizontalDivider()

            SwitchSettingsItem(
                icon = Icons.Filled.Wifi,
                title = stringResource(R.string.settings_wifi_filter_title),
                subtitle = stringResource(R.string.settings_wifi_filter_desc),
                checked = wifiFilterEnabled,
                onCheckedChange = { enabled ->
                    wifiFilterEnabled = enabled
                    prefs.wifiFilterEnabled = enabled
                    wifiStatusHint = null
                    notifyWifiFilterChanged(context)
                    if (enabled && !hasFineLocation) {
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                }
            )

            if (wifiFilterEnabled) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 56.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!hasFineLocation) {
                        Text(
                            text = stringResource(R.string.settings_wifi_location_required),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        TextButton(
                            onClick = {
                                locationPermissionLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.grant_permission))
                        }
                    } else if (!hasBgLocation && allowedSsids.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_wifi_bg_location_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        TextButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                    data = Uri.parse("package:${context.packageName}")
                                }
                                context.startActivity(intent)
                            },
                            contentPadding = PaddingValues(horizontal = 0.dp, vertical = 4.dp)
                        ) {
                            Text(stringResource(R.string.open_settings))
                        }
                    }

                    if (allowedSsids.isEmpty()) {
                        Text(
                            text = stringResource(R.string.settings_wifi_empty_hint),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        allowedSsids.forEach { ssid ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Wifi,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = ssid,
                                        style = MaterialTheme.typography.bodyMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            val updated = allowedSsids.filterNot { it == ssid }.toSet()
                                            prefs.allowedWifiSsids = updated
                                            allowedSsids = updated.sorted()
                                            notifyWifiFilterChanged(context)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.delete),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    wifiStatusHint?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val unavailableMsg = stringResource(R.string.settings_wifi_current_unavailable)
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                if (!hasFineLocation) {
                                    locationPermissionLauncher.launch(
                                        arrayOf(
                                            Manifest.permission.ACCESS_FINE_LOCATION,
                                            Manifest.permission.ACCESS_COARSE_LOCATION
                                        )
                                    )
                                    return@OutlinedButton
                                }
                                val currentSsid = WifiStateHelper.getCurrentWifiState(context).ssid
                                if (currentSsid != null) {
                                    val updated = (allowedSsids + currentSsid).toSet()
                                    prefs.allowedWifiSsids = updated
                                    allowedSsids = updated.sorted()
                                    wifiStatusHint = null
                                    notifyWifiFilterChanged(context)
                                } else {
                                    wifiStatusHint = unavailableMsg
                                }
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.settings_wifi_add_current),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                manualSsidInput = ""
                                wifiStatusHint = null
                                showAddSsidDialog = true
                            }
                        ) {
                            Text(
                                text = stringResource(R.string.settings_wifi_add_manual),
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            if (showAddSsidDialog) {
                AlertDialog(
                    onDismissRequest = { showAddSsidDialog = false },
                    title = { Text(stringResource(R.string.settings_wifi_manual_dialog_title)) },
                    text = {
                        OutlinedTextField(
                            value = manualSsidInput,
                            onValueChange = { manualSsidInput = it },
                            singleLine = true,
                            placeholder = { Text(stringResource(R.string.settings_wifi_manual_dialog_hint)) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                val normalized = WifiFilterPolicy.normalizeSsid(manualSsidInput)
                                if (normalized != null) {
                                    val updated = (allowedSsids + normalized).toSet()
                                    prefs.allowedWifiSsids = updated
                                    allowedSsids = updated.sorted()
                                    notifyWifiFilterChanged(context)
                                }
                                showAddSsidDialog = false
                            }
                        ) {
                            Text(stringResource(R.string.settings_wifi_add_btn))
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showAddSsidDialog = false }) {
                            Text(stringResource(R.string.cancel))
                        }
                    }
                )
            }

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Filled.Notifications,
                title = stringResource(R.string.settings_notifications_title),
                subtitle = stringResource(R.string.settings_notifications_desc),
                onClick = {
                    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    }
                    context.startActivity(intent)
                }
            )

            HorizontalDivider()

            Box {
                SettingsItem(
                    icon = Icons.Filled.Language,
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_desc),
                    onClick = { showLangMenu = true }
                )
                
                DropdownMenu(
                    expanded = showLangMenu,
                    onDismissRequest = { showLangMenu = false },
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    DropdownMenuItem(
                        text = { Text("English") },
                        onClick = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("en"))
                            showLangMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Русский") },
                        onClick = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("ru"))
                            showLangMenu = false
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("中文") },
                        onClick = {
                            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags("zh"))
                            showLangMenu = false
                        }
                    )
                }
            }

            HorizontalDivider()

            SettingsItem(
                icon = Icons.Filled.Info,
                title = stringResource(R.string.about_title),
                subtitle = stringResource(R.string.settings_about_desc),
                onClick = onNavigateToAbout
            )
        }
    }
}

@Composable
private fun TimePickerButton(modifier: Modifier = Modifier, label: String, hour: Int, minute: Int, onTimeSelected: (Int, Int) -> Unit) {
    val context = LocalContext.current
    OutlinedButton(
        modifier = modifier,
        onClick = {
            android.app.TimePickerDialog(
                context,
                { _, h, m -> onTimeSelected(h, m) },
                hour,
                minute,
                true // 24-hour format
            ).show()
        }
    ) {
        Text(
            text = "$label:\n~${String.format("%02d:%02d", hour, minute)}",
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun SwitchSettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange
        )
    }
}

private fun notifyWifiFilterChanged(context: Context) {
    val appContext = context.applicationContext
    CoroutineScope(Dispatchers.IO).launch {
        val hasDevices = PairedDeviceRepository(appContext).getAll().isNotEmpty()
        WifiTriggerMonitor.evaluateAndSyncService(appContext, hasPairedDevices = hasDevices)
    }
}

@Composable
private fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
