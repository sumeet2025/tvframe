package com.nostr.tvframe

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.nostr.tvframe.ui.MainViewModel
import com.nostr.tvframe.ui.screens.MainTvScreen
import com.nostr.tvframe.ui.theme.TVFrameTheme
import com.nostr.tvframe.util.AllFilesAccessHelper

/**
 * Main Android TV Leanback Launcher Activity (`android.intent.category.LEANBACK_LAUNCHER`).
 * Integrates Storage Access Framework (`OpenDocumentTree`), flavor-gated All-Files Access
 * (GitHub build only), and system Screensaver settings launcher.
 */
class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    private val usbTreePickerLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            val takeFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching {
                contentResolver.takePersistableUriPermission(treeUri, takeFlags)
            }
            viewModel.onUsbSafTreeSelected(treeUri.toString())
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TVFrameTheme {
                MainTvScreen(
                    viewModel = viewModel,
                    onRequestUsbSafPicker = {
                        runCatching { usbTreePickerLauncher.launch(null) }
                            .onFailure { viewModel.onUsbSafPickerUnavailable() }
                    },
                    onRequestAllFilesPermission = {
                        AllFilesAccessHelper.openSettings(this)
                    },
                    onOpenSystemDreamSettings = {
                        openAndroidTvDreamSettings()
                    }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshUsbAndCacheMetrics()
    }

    private fun openAndroidTvDreamSettings() {
        runCatching {
            startActivity(Intent(Settings.ACTION_DREAM_SETTINGS))
        }.onFailure {
            runCatching {
                startActivity(Intent(Settings.ACTION_SETTINGS))
            }.onFailure {
                viewModel.showNotice(
                    "Couldn't open TV Settings directly. Open Settings → System → Screen saver on your TV."
                )
            }
        }
    }
}
