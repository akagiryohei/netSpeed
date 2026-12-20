package dev.akagiryohei.netspeed.core

/**
 * Current radio signal strength in dBm for whichever transport is active (Wi-Fi RSSI or cellular
 * signal strength), or null when it can't be read — permission not granted, transport has no
 * meaningful signal concept (Ethernet, VPN riding over something we didn't resolve), or the
 * platform gives us no way to ask (most desktop setups).
 */
expect fun currentSignalStrengthDbm(): Int?

enum class SignalQuality { STRONG, MODERATE, WEAK, UNKNOWN }

/** Wi-Fi and cellular use different dBm scales, so the weak/strong cut points differ by transport. */
fun signalQualityFor(networkType: NetworkType, dbm: Int?): SignalQuality {
    if (dbm == null) return SignalQuality.UNKNOWN
    return when (networkType) {
        NetworkType.CELLULAR -> when {
            dbm >= -85 -> SignalQuality.STRONG
            dbm >= -100 -> SignalQuality.MODERATE
            else -> SignalQuality.WEAK
        }
        else -> when {
            dbm >= -60 -> SignalQuality.STRONG
            dbm >= -75 -> SignalQuality.MODERATE
            else -> SignalQuality.WEAK
        }
    }
}
