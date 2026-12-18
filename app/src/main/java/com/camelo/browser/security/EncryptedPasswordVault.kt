package com.camelo.browser.security

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.autofill.AutofillManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.File
import java.util.UUID

@Serializable
data class SavedCredential(
    val id: String = UUID.randomUUID().toString(),
    val site: String,
    val username: String,
    val password: String,
    val updatedAtMs: Long = System.currentTimeMillis(),
)

/**
 * Local-only encrypted credential vault backed by Android Keystore AES-256-GCM.
 * Stored inside noBackupFilesDir so secrets are excluded from Android cloud backups.
 * Never logs usernames or passwords and fails closed if decryption fails.
 */
class EncryptedPasswordVault(
    private val context: Context,
    private val crypto: CameloKeystoreCrypto = CameloKeystoreCrypto(),
    private val vaultFileOverride: File? = null,
) {
    private val mutex = Mutex()
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val vaultFile: File
        get() = vaultFileOverride ?: File(context.noBackupFilesDir, VAULT_FILE_NAME)

    private val _credentials = MutableStateFlow<List<SavedCredential>>(emptyList())
    val credentials: StateFlow<List<SavedCredential>> = _credentials.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    suspend fun load(): Result<List<SavedCredential>> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val file = vaultFile
            if (!file.exists()) {
                _credentials.value = emptyList()
                _lastError.value = null
                return@withLock Result.success(emptyList())
            }
            runCatching {
                val envelope = file.readBytes()
                val decrypted = crypto.decrypt(envelope)
                val decoded = json.decodeFromString<List<SavedCredential>>(String(decrypted, Charsets.UTF_8))
                decrypted.fill(0)
                val sorted = decoded.sortedByDescending { it.updatedAtMs }
                _credentials.value = sorted
                _lastError.value = null
                sorted
            }.onFailure { err ->
                _credentials.value = emptyList()
                _lastError.value = err.javaClass.simpleName
            }
        }
    }

    suspend fun saveCredential(site: String, username: String, password: String): Result<SavedCredential> =
        withContext(Dispatchers.IO) {
            val cleanSite = site.trim()
            val cleanUser = username.trim()
            if (cleanSite.isEmpty() || cleanUser.isEmpty() || password.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Site, username, and password are required"))
            }
            mutex.withLock {
                val current = loadInternalUnlocked()
                val entry = SavedCredential(
                    site = cleanSite,
                    username = cleanUser,
                    password = password,
                    updatedAtMs = System.currentTimeMillis(),
                )
                val updated = listOf(entry) + current.filterNot {
                    it.site.equals(cleanSite, ignoreCase = true) && it.username.equals(cleanUser, ignoreCase = true)
                }
                persistUnlocked(updated).map { entry }
            }
        }

    suspend fun deleteCredential(id: String): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            val updated = loadInternalUnlocked().filterNot { it.id == id }
            persistUnlocked(updated)
        }
    }

    suspend fun clearAll(): Result<Unit> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                val file = vaultFile
                if (file.exists()) {
                    file.delete()
                }
                _credentials.value = emptyList()
                _lastError.value = null
            }
        }
    }

    private fun loadInternalUnlocked(): List<SavedCredential> {
        val file = vaultFile
        if (!file.exists()) return emptyList()
        return runCatching {
            val decrypted = crypto.decrypt(file.readBytes())
            val list = json.decodeFromString<List<SavedCredential>>(String(decrypted, Charsets.UTF_8))
            decrypted.fill(0)
            list
        }.getOrDefault(_credentials.value)
    }

    private fun persistUnlocked(list: List<SavedCredential>): Result<Unit> = runCatching {
        val file = vaultFile
        file.parentFile?.mkdirs()
        val encoded = json.encodeToString(list).toByteArray(Charsets.UTF_8)
        val encrypted = crypto.encrypt(encoded)
        encoded.fill(0)
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeBytes(encrypted)
        if (!tmp.renameTo(file)) {
            file.writeBytes(encrypted)
            tmp.delete()
        }
        _credentials.value = list.sortedByDescending { it.updatedAtMs }
        _lastError.value = null
    }.onFailure { err ->
        _lastError.value = err.javaClass.simpleName
    }

    companion object {
        private const val VAULT_FILE_NAME = "camelo_vault.enc"
    }
}

data class AutofillStatus(
    val isSupported: Boolean,
    val isEnabled: Boolean,
    val hasEnabledServices: Boolean,
)

object AutofillSupportHelper {
    fun inspect(context: Context): AutofillStatus {
        val manager = runCatching { context.getSystemService(AutofillManager::class.java) }.getOrNull()
            ?: return AutofillStatus(isSupported = false, isEnabled = false, hasEnabledServices = false)
        return runCatching {
            AutofillStatus(
                isSupported = manager.isAutofillSupported,
                isEnabled = manager.isEnabled,
                hasEnabledServices = manager.hasEnabledAutofillServices(),
            )
        }.getOrDefault(AutofillStatus(isSupported = false, isEnabled = false, hasEnabledServices = false))
    }

    fun openSystemAutofillSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_REQUEST_SET_AUTOFILL_SERVICE).apply {
            data = Uri.parse("package:${context.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrElse {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
                true
            }.getOrDefault(false)
        }
    }
}
