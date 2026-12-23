package com.nostr.tvframe.util

import android.content.Context
import com.nostr.tvframe.R

/**
 * GitHub build: keeps the About & Zaps tab with Primal Nostr profile and Lightning Zap QR.
 */
object FlavorAboutConfig {
    const val tabTitle: String = "⚡ About & Zaps"

    fun copy(context: Context): AboutFlavorCopy {
        val lightningAddress = context.getString(R.string.nostr_lightning_address)
        return AboutFlavorCopy(
            tabTitle = tabTitle,
            headline = "⚡ Enjoying TVFrame? Connect & Zap on Nostr!",
            headlineAccentHex = 0xFFF59E0B,
            introText = "TVFrame is built for big-screen photography lovers. Follow or message me on " +
                "Nostr — an open, decentralized social network with no ads or tracking — via Primal, " +
                "or send a Lightning Zap if you enjoy the app!",
            extraProfileLabel = "⚡ Lightning Zap Address:",
            extraProfileValue = lightningAddress,
            privacyPolicyNote = "Full privacy policy: github.com/sumeet2025/tvframe/blob/main/PRIVACY.md",
            secondaryQr = AboutSecondaryQr(
                qrContent = "lightning:$lightningAddress",
                title = "⚡ Send a Zap",
                subtitle = lightningAddress,
                contentDescription = "Scan to Send Lightning Zap",
                foregroundColorArgb = 0xFFFDE047.toInt(),
                accentColorHex = 0xFFF59E0B
            )
        )
    }
}
