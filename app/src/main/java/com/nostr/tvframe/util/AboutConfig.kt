package com.nostr.tvframe.util

/** Secondary QR card shown beside the Primal Nostr QR in the About tab. */
data class AboutSecondaryQr(
    val qrContent: String,
    val title: String,
    val subtitle: String,
    val contentDescription: String,
    val foregroundColorArgb: Int,
    val accentColorHex: Long
)

/**
 * Flavor-specific About tab copy and secondary QR card.
 * Implemented separately in `src/github` and `src/play` so GitHub-only Lightning Zap
 * strings never compile into the Play build.
 */
data class AboutFlavorCopy(
    val tabTitle: String,
    val headline: String,
    val headlineAccentHex: Long,
    val introText: String,
    val extraProfileLabel: String?,
    val extraProfileValue: String?,
    val privacyPolicyNote: String,
    val secondaryQr: AboutSecondaryQr?
)
