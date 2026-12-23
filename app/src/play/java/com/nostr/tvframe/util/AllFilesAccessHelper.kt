package com.nostr.tvframe.util

import android.content.Context

/**
 * Play build: All-Files Access is not declared or referenced in the binary.
 */
object AllFilesAccessHelper {
    const val isSupported: Boolean = false

    fun hasPermission(): Boolean = false

    fun openSettings(context: Context) = Unit
}
