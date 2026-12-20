package dev.akagiryohei.netspeed.core

import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Desktop OSes have no unified "give me the Wi-Fi RSSI" API, so this is best-effort: read the
 * kernel's own stats file on Linux, or shell out to netsh on Windows. Anything that fails
 * (command missing, parse miss, no Wi-Fi) just yields null — the UI already treats that as
 * "unknown" and keeps working.
 */
actual fun currentSignalStrengthDbm(): Int? {
    if (currentNetworkType() != NetworkType.WIFI) return null
    return readLinuxWirelessProc() ?: readWindowsNetsh()
}

private fun readLinuxWirelessProc(): Int? {
    val file = File("/proc/net/wireless")
    if (!file.exists()) return null
    return try {
        file.readLines()
            .drop(2) // header lines
            .firstNotNullOfOrNull { line ->
                val tokens = line.trim().split(Regex("\\s+"))
                // "<iface>: status quality level. noise ..." - level is the dBm signal
                if (tokens.size < 4) null else tokens[3].removeSuffix(".").toIntOrNull()
            }
    } catch (e: Exception) {
        null
    }
}

/** Label text is localized ("Signal" / "信号" / ...), so match the "<label>: NN%" shape instead. */
private val PERCENT_LINE = Regex(":\\s*(\\d{1,3})%\\s*$")

private fun readWindowsNetsh(): Int? {
    val osName = System.getProperty("os.name")?.lowercase() ?: return null
    if (!osName.contains("win")) return null

    return try {
        val process = ProcessBuilder("netsh", "wlan", "show", "interfaces")
            .redirectErrorStream(true)
            .start()
        val finished = process.waitFor(3, TimeUnit.SECONDS)
        if (!finished) {
            process.destroyForcibly()
            return null
        }
        val output = process.inputStream.bufferedReader().readText()
        val percent = output.lineSequence()
            .mapNotNull { line -> PERCENT_LINE.find(line)?.groupValues?.get(1)?.toIntOrNull() }
            .firstOrNull()
        percent?.let { percentToApproximateDbm(it) }
    } catch (e: Exception) {
        null
    }
}

/** Common rough conversion many Wi-Fi tools use: 100% ~ -50dBm, 0% ~ -100dBm. */
private fun percentToApproximateDbm(percent: Int): Int = (percent / 2) - 100
