package dev.akagiryohei.netspeed.core

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import dev.akagiryohei.netspeed.NetSpeedApplication

actual fun currentSignalStrengthDbm(): Int? {
    val context = NetSpeedApplication.appContext
    return when (currentNetworkType()) {
        NetworkType.WIFI -> wifiRssi(context)
        NetworkType.CELLULAR -> cellularDbm(context)
        else -> null
    }
}

/** Wi-Fi RSSI needs location permission on modern Android, since SSID/BSSID/RSSI can reveal location. */
private fun wifiRssi(context: Context): Int? {
    val hasLocationPermission = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.ACCESS_FINE_LOCATION,
    ) == PackageManager.PERMISSION_GRANTED
    if (!hasLocationPermission) return null

    return try {
        val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        wifiManager?.connectionInfo?.rssi?.takeIf { it != Int.MIN_VALUE && it != -127 }
    } catch (e: SecurityException) {
        null
    }
}

private fun cellularDbm(context: Context): Int? = try {
    val telephonyManager = context.applicationContext.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
    val signalStrength = telephonyManager?.signalStrength
    if (signalStrength == null) {
        null
    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        signalStrength.cellSignalStrengths.firstOrNull()?.dbm
    } else {
        levelToApproximateDbm(signalStrength.level)
    }
} catch (e: SecurityException) {
    null
}

/** Pre-API 29 devices only expose a coarse 0-4 bar level; map it to a rough dBm midpoint. */
private fun levelToApproximateDbm(level: Int): Int = when (level) {
    0 -> -110
    1 -> -105
    2 -> -97
    3 -> -90
    else -> -75
}
