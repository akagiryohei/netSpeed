package dev.akagiryohei.netspeed.core

/** A guess at *why* the connection reads slow right now, ranked by how confident we are. */
enum class SlowdownCause {
    WEAK_SIGNAL,
    VPN_OVERHEAD,
    LATENCY_BOUND,
    THROUGHPUT_CAPPED,
    UNSTABLE_CONNECTION,
}

private const val JITTER_RATIO_THRESHOLD = 0.5

/**
 * Rule-based guess at what's causing a non-excellent reading, built only from numbers this app
 * already measures (plus signal strength where available). Returns null when things look fine or
 * there isn't enough data yet to guess.
 */
fun diagnoseSlowdown(
    rating: SpeedRating,
    networkType: NetworkType,
    signalStrengthDbm: Int?,
    latencyMs: Long?,
    downloadMbps: Double?,
    goodLatencyMs: Long,
    fairLatencyMs: Long,
    fairMbps: Double,
    recentHistory: List<Double>,
): SlowdownCause? {
    if (rating == SpeedRating.EXCELLENT || rating == SpeedRating.UNKNOWN) return null

    val quality = signalQualityFor(networkType, signalStrengthDbm)
    if (quality == SignalQuality.WEAK) return SlowdownCause.WEAK_SIGNAL

    val highLatency = latencyMs != null && latencyMs > fairLatencyMs
    val lowThroughput = downloadMbps != null && downloadMbps < fairMbps
    val goodLatency = latencyMs != null && latencyMs <= goodLatencyMs

    if (networkType == NetworkType.VPN && highLatency) return SlowdownCause.VPN_OVERHEAD
    if (highLatency && !lowThroughput) return SlowdownCause.LATENCY_BOUND
    if (goodLatency && lowThroughput) return SlowdownCause.THROUGHPUT_CAPPED

    if (recentHistory.size >= 4) {
        val avg = recentHistory.average()
        val range = (recentHistory.max() - recentHistory.min())
        if (avg > 0.0 && range / avg > JITTER_RATIO_THRESHOLD) return SlowdownCause.UNSTABLE_CONNECTION
    }

    return if (highLatency || lowThroughput) SlowdownCause.LATENCY_BOUND else null
}
