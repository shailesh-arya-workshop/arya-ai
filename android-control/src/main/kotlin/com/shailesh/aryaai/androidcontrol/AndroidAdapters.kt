package com.shailesh.aryaai.androidcontrol

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.AlarmClock
import android.provider.ContactsContract
import android.provider.MediaStore
import android.provider.Settings
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import com.shailesh.aryaai.core.DeviceSnapshot
import com.shailesh.aryaai.core.FuzzyMatcher
import com.shailesh.aryaai.security.BankingProtectionEngine

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val isProtectedFinancial: Boolean,
    val isSystemApp: Boolean
)

class AppDiscoveryAdapter(
    private val context: Context,
    private val bankingProtection: BankingProtectionEngine
) {
    private val pm: PackageManager = context.packageManager

    fun listLaunchableApps(includeSystem: Boolean = false): List<InstalledAppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolveInfos = pm.queryIntentActivities(intent, 0)
        return resolveInfos.mapNotNull { ri ->
            val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
            val label = ri.loadLabel(pm).toString()
            val isSystem = (ri.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            if (!includeSystem && isSystem) return@mapNotNull null
            val blocked = bankingProtection.evaluatePackage(pkg, label, "app_discovery").blocked
            InstalledAppInfo(pkg, label, blocked, isSystem)
        }.distinctBy { it.packageName }.sortedBy { it.label.lowercase() }
    }

    fun findAppByNameOrPackage(query: String): InstalledAppInfo? {
        val all = listLaunchableApps(includeSystem = true)
        return all.firstOrNull { it.packageName.equals(query, ignoreCase = true) }
            ?: all.firstOrNull { it.label.equals(query, ignoreCase = true) }
            ?: FuzzyMatcher.bestMatch(query, all, labelOf = { it.label }, threshold = 0.56)
    }

    fun openApp(appQuery: String, explicitPackage: String? = null): AryaResult<String> {
        val target = explicitPackage?.takeIf { it.contains('.') }?.let { pkg ->
            findAppByNameOrPackage(pkg) ?: InstalledAppInfo(pkg, appQuery, bankingProtection.evaluatePackage(pkg, appQuery, "intent").blocked, false)
        } ?: findAppByNameOrPackage(appQuery)
            ?: return AryaResult.Failure(AryaError.NotFound("App '$appQuery' device par nahi mila."))

        val decision = bankingProtection.evaluatePackage(target.packageName, target.label, "intent")
        if (decision.blocked) {
            return AryaResult.Failure(AryaError.BankingProtectionBlocked(target.packageName, decision.reason))
        }

        val launch = pm.getLaunchIntentForPackage(target.packageName)
            ?: return AryaResult.Failure(AryaError.NotFound("Launch intent unavailable for ${target.label}."))
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(launch)
        return AryaResult.Success("${target.label} open ho gaya.")
    }
}

class SystemControlAdapter(private val context: Context) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
    private var torchEnabled = false

    fun setFlashlight(enabled: Boolean): AryaResult<String> = runCatching {
        val camId = cameraManager.cameraIdList.firstOrNull { id ->
            cameraManager.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
        } ?: return AryaResult.Failure(AryaError.UnsupportedOnDevice("Flashlight not available on this device."))
        cameraManager.setTorchMode(camId, enabled)
        torchEnabled = enabled
        AryaResult.Success(if (enabled) "Flashlight ON ho gayi." else "Flashlight OFF ho gayi.")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Flashlight toggle failed: ${it.message}", it)) }

    fun isTorchEnabled(): Boolean = torchEnabled

    fun adjustVolume(streamType: Int = AudioManager.STREAM_MUSIC, direction: String): AryaResult<String> {
        val flag = AudioManager.FLAG_SHOW_UI
        when (direction.lowercase()) {
            "up" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_RAISE, flag)
            "down" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_LOWER, flag)
            "mute" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_MUTE, flag)
            "unmute" -> audioManager.adjustStreamVolume(streamType, AudioManager.ADJUST_UNMUTE, flag)
            else -> return AryaResult.Failure(AryaError.Validation("Unknown volume direction: $direction"))
        }
        val current = audioManager.getStreamVolume(streamType)
        val max = audioManager.getStreamMaxVolume(streamType)
        return AryaResult.Success("Volume adjusted ($direction): $current / $max")
    }

    fun setBrightness(percent: Int): AryaResult<String> {
        if (!Settings.System.canWrite(context)) {
            openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
            return AryaResult.Failure(
                AryaError.PermissionDenied("WRITE_SETTINGS", "Brightness badalne ke liye 'Modify system settings' permission allow karein.")
            )
        }
        val value = ((percent.coerceIn(0, 100) / 100f) * 255).toInt()
        Settings.System.putInt(context.contentResolver, Settings.System.SCREEN_BRIGHTNESS, value)
        return AryaResult.Success("Brightness set to ${percent.coerceIn(0, 100)}%.")
    }

    fun setAutoRotate(enabled: Boolean): AryaResult<String> {
        if (!Settings.System.canWrite(context)) {
            openSettings(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:${context.packageName}"))
            return AryaResult.Failure(AryaError.PermissionDenied("WRITE_SETTINGS", "Auto-rotate permission needed."))
        }
        Settings.System.putInt(context.contentResolver, Settings.System.ACCELEROMETER_ROTATION, if (enabled) 1 else 0)
        return AryaResult.Success("Screen rotation ${if (enabled) "AUTO" else "LOCKED"}.")
    }

    fun openSettings(action: String, dataUri: Uri? = null): AryaResult<String> = runCatching {
        val intent = Intent(action).apply {
            if (dataUri != null) data = dataUri
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        AryaResult.Success("Opened settings.")
    }.getOrElse { AryaResult.Failure(AryaError.UnsupportedOnDevice("Settings screen unavailable: $action")) }

    fun openWifiPanel(): AryaResult<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) openSettings(Settings.Panel.ACTION_WIFI)
        else openSettings(Settings.ACTION_WIFI_SETTINGS)

    fun openBluetoothSettings(): AryaResult<String> = openSettings(Settings.ACTION_BLUETOOTH_SETTINGS)
    fun openMobileDataSettings(): AryaResult<String> = openSettings(Settings.ACTION_DATA_ROAMING_SETTINGS)
    fun openAirplaneSettings(): AryaResult<String> = openSettings(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
    fun openDisplaySettings(): AryaResult<String> = openSettings(Settings.ACTION_DISPLAY_SETTINGS)
    fun openBatterySettings(): AryaResult<String> = openSettings(Settings.ACTION_BATTERY_SAVER_SETTINGS)
    fun openStorageSettings(): AryaResult<String> = openSettings(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
    fun openSoundSettings(): AryaResult<String> = openSettings(Settings.ACTION_SOUND_SETTINGS)
    fun openDndSettings(): AryaResult<String> = openSettings(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
    fun openAccessibilitySettings(): AryaResult<String> = openSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)
    fun openNotificationListenerSettings(): AryaResult<String> = openSettings(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
    fun openLanguageSettings(): AryaResult<String> = openSettings(Settings.ACTION_LOCALE_SETTINGS)
    fun openKeyboardSettings(): AryaResult<String> = openSettings(Settings.ACTION_INPUT_METHOD_SETTINGS)
    fun openDefaultAppsSettings(): AryaResult<String> = openSettings(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    fun openBatteryOptimizationSettings(): AryaResult<String> = openSettings(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)

    fun openCamera(): AryaResult<String> = openSettings(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
    fun setAlarmIntent(hour: Int, minute: Int, label: String): AryaResult<String> = runCatching {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        AryaResult.Success("Alarm intent prepared for %02d:%02d.".format(hour, minute))
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Alarm intent failed: ${it.message}", it)) }

    fun openWebUrl(url: String): AryaResult<String> = runCatching {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        AryaResult.Success("Opening $url")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Cannot open URL: ${it.message}", it)) }

    fun openMapsSearch(query: String): AryaResult<String> = runCatching {
        val q = Uri.encode(query.trim())
        val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")).apply {
            setPackage("com.google.android.apps.maps")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(mapIntent)
        } catch (_: Exception) {
            val fallback = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/maps/search/?api=1&query=$q"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(fallback)
        }
        AryaResult.Success("Google Maps opened for '$query'.")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Maps error: ${it.message}", it)) }
}

class CommunicationAdapter(private val context: Context) {
    data class ContactEntry(val name: String, val phoneNumber: String)

    fun searchContacts(query: String): List<ContactEntry> {
        val results = mutableListOf<ContactEntry>()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        runCatching {
            context.contentResolver.query(
                uri, projection,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?",
                arrayOf("%$query%"),
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { cursor ->
                while (cursor.moveToNext() && results.size < 20) {
                    val name = cursor.getString(0).orEmpty()
                    val num = cursor.getString(1).orEmpty()
                    if (name.isNotBlank()) results.add(ContactEntry(name, num))
                }
            }
        }
        return results
    }

    fun dialNumber(phone: String): AryaResult<String> = runCatching {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(phone)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
        AryaResult.Success("Dialer opened for $phone")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Dialer failed: ${it.message}", it)) }

    fun draftSms(phone: String, message: String): AryaResult<String> = runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phone)}")).apply {
            putExtra("sms_body", message)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        AryaResult.Success("SMS draft prepared.")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("SMS draft failed: ${it.message}", it)) }

    fun draftWhatsAppMessage(phoneDigits: String?, message: String): AryaResult<String> = runCatching {
        val cleanDigits = phoneDigits?.filter { it.isDigit() }.orEmpty()
        val normalizedPhone = when {
            cleanDigits.length == 10 -> "91$cleanDigits" // Default India country code
            cleanDigits.length > 10 -> cleanDigits
            else -> ""
        }
        val intent = when {
            normalizedPhone.isNotEmpty() -> {
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://wa.me/$normalizedPhone?text=${Uri.encode(message)}")
                ).apply {
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            message.isNotBlank() -> {
                // Native WhatsApp Share Intent avoids "Couldn't open this chat link" error 100%!
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, message)
                    setPackage("com.whatsapp")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            else -> {
                context.packageManager.getLaunchIntentForPackage("com.whatsapp")
                    ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    ?: return AryaResult.Failure(AryaError.NotFound("WhatsApp device par nahi mila."))
            }
        }
        context.startActivity(intent)
        AryaResult.Success(
            if (normalizedPhone.isNotEmpty()) "WhatsApp chat khol diya!"
            else if (message.isNotBlank()) "WhatsApp contact picker mein message bhar diya — sirf contact tap karke send dabao!"
            else "WhatsApp open ho gaya!"
        )
    }.getOrElse { AryaResult.Failure(AryaError.Execution("WhatsApp open failed: ${it.message}", it)) }

    fun draftEmail(to: String, subject: String, body: String): AryaResult<String> = runCatching {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).apply {
            putExtra(Intent.EXTRA_EMAIL, arrayOf(to))
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        AryaResult.Success("Email draft prepared.")
    }.getOrElse { AryaResult.Failure(AryaError.Execution("Email client unavailable: ${it.message}", it)) }
}

class DeviceIntelligenceAdapter(private val context: Context) {
    fun captureSnapshot(): DeviceSnapshot {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100 / scale) else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL

        val stat = StatFs(Environment.getDataDirectory().path)
        val totalGb = stat.totalBytes / (1024.0 * 1024.0 * 1024.0)
        val freeGb = stat.availableBytes / (1024.0 * 1024.0 * 1024.0)

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val caps = cm.getNetworkCapabilities(cm.activeNetwork)
        val netType = when {
            caps == null -> "Offline"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }

        return DeviceSnapshot(
            manufacturer = Build.MANUFACTURER,
            model = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            batteryPercent = batteryPct,
            isCharging = charging,
            storageFreeGb = Math.round(freeGb * 10.0) / 10.0,
            storageTotalGb = Math.round(totalGb * 10.0) / 10.0,
            ramFreeMb = mi.availMem / (1024L * 1024L),
            ramTotalMb = mi.totalMem / (1024L * 1024L),
            networkType = netType
        )
    }
}
