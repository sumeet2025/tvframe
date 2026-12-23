package com.nostr.tvframe.util

import android.content.Context
import com.nostr.tvframe.R

/**
 * Play build: promotes Nostr as the primary community & contact channel alongside a
 * Google Play Store QR card, with no Lightning Zap strings or payment links compiled in.
 */
object FlavorAboutConfig {
    const val tabTitle: String = "ℹ About & Nostr"

    fun copy(context: Context): AboutFlavorCopy {
        val playStoreUrl = context.getString(R.string.play_store_url)
        return AboutFlavorCopy(
            tabTitle = tabTitle,
            headline = "Connect & Follow on Nostr!",
            headlineAccentHex = 0xFF38BDF8,
            introText = "TVFrame is built for big-screen photography lovers. Reach me anytime for " +
                "feedback, feature ideas, or updates on Nostr — an open, decentralized social " +
                "network with no ads, no algorithms, and no tracking.",
            extraProfileLabel = null,
            extraProfileValue = null,
            privacyPolicyNote = "The full privacy policy is linked on TVFrame's Google Play Store page.",
            secondaryQr = AboutSecondaryQr(
                qrContent = playStoreUrl,
                title = "TVFrame on Google Play",
                subtitle = "Rate or share the app",
                contentDescription = "Scan to view TVFrame on Google Play",
                foregroundColorArgb = 0xFF7DD3FC.toInt(),
                accentColorHex = 0xFF38BDF8
            )
        )
    }
}
