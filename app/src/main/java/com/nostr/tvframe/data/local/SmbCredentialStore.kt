package com.nostr.tvframe.data.local

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Hardware-backed EncryptedSharedPreferences for storing SMB / NAS Username, Password,
 * and Domain credentials on Android TV 11+.
 *
 * Recovers cleanly if the TV's Keystore/TEE loses or corrupts the master key instead of
 * crashing the app on tab open.
 */
data class SmbCredentials(
    val domain: String = "",
    val username: String = "",
    val password: String = ""
)

class SmbCredentialStore(context: Context) {

    private val appContext = context.applicationContext
    private val lock = Any()

    @Volatile
    private var cachedPrefs: SharedPreferences? = null

    private fun getOrCreateEncryptedPrefs(): SharedPreferences? {
        cachedPrefs?.let { return it }
        synchronized(lock) {
            cachedPrefs?.let { return it }
            val created = createEncryptedPrefs() ?: run {
                // Keystore/TEE corruption on some Android TV devices causes AEADBadTagException
                // or GeneralSecurityException. Wipe the unreadable prefs file and retry once.
                runCatching { appContext.deleteSharedPreferences(PREFS_NAME) }
                createEncryptedPrefs()
            }
            cachedPrefs = created
            return created
        }
    }

    private fun createEncryptedPrefs(): SharedPreferences? = runCatching {
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()

        EncryptedSharedPreferences.create(
            appContext,
            PREFS_NAME,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }.onFailure { err ->
        Log.w(TAG, "EncryptedSharedPreferences init failed: ${err.javaClass.simpleName}", err)
    }.getOrNull()

    fun saveCredentials(domain: String, username: String, password: String): Boolean {
        val prefs = getOrCreateEncryptedPrefs() ?: return false
        return runCatching {
            prefs.edit()
                .putString(KEY_DOMAIN, domain.trim())
                .putString(KEY_USERNAME, username.trim())
                .putString(KEY_PASSWORD, password)
                .apply()
            true
        }.onFailure { err ->
            Log.w(TAG, "Failed to save SMB credentials: ${err.javaClass.simpleName}", err)
        }.getOrDefault(false)
    }

    suspend fun saveCredentialsAsync(domain: String, username: String, password: String): Boolean =
        withContext(Dispatchers.IO) { saveCredentials(domain, username, password) }

    fun getCredentials(): SmbCredentials {
        val prefs = getOrCreateEncryptedPrefs() ?: return SmbCredentials()
        return runCatching {
            SmbCredentials(
                domain = prefs.getString(KEY_DOMAIN, "") ?: "",
                username = prefs.getString(KEY_USERNAME, "") ?: "",
                password = prefs.getString(KEY_PASSWORD, "") ?: ""
            )
        }.onFailure { err ->
            Log.w(TAG, "Failed to read SMB credentials: ${err.javaClass.simpleName}", err)
        }.getOrDefault(SmbCredentials())
    }

    suspend fun getCredentialsAsync(): SmbCredentials =
        withContext(Dispatchers.IO) { getCredentials() }

    fun clearCredentials() {
        val prefs = getOrCreateEncryptedPrefs() ?: return
        runCatching { prefs.edit().clear().apply() }
    }

    companion object {
        private const val TAG = "SmbCredentialStore"
        private const val PREFS_NAME = "smb_encrypted_credentials"
        private const val KEY_DOMAIN = "smb_domain"
        private const val KEY_USERNAME = "smb_username"
        private const val KEY_PASSWORD = "smb_password"
    }
}
