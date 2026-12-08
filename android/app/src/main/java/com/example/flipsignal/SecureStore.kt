package com.example.flipsignal

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores provider values with a device-bound Android Keystore key. Nothing is written to logs. */
class SecureStore(context: Context) {
    private val prefs = context.getSharedPreferences("provider_vault", Context.MODE_PRIVATE)
    private val keyAlias = "flipsignal_device_key"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(keyAlias, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        generator.init(
            KeyGenParameterSpec.Builder(
                keyAlias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return generator.generateKey()
    }

    fun put(name: String, value: String) {
        if (value.isBlank()) {
            prefs.edit().remove(name).apply()
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(value.trim().toByteArray(Charsets.UTF_8))
        val payload = Base64.encodeToString(cipher.iv, Base64.NO_WRAP) + ":" +
            Base64.encodeToString(encrypted, Base64.NO_WRAP)
        prefs.edit().putString(name, payload).apply()
    }

    fun get(name: String): String {
        val payload = prefs.getString(name, null) ?: return ""
        return try {
            val parts = payload.split(":", limit = 2)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(
                Cipher.DECRYPT_MODE,
                key(),
                GCMParameterSpec(128, Base64.decode(parts[0], Base64.NO_WRAP))
            )
            String(cipher.doFinal(Base64.decode(parts[1], Base64.NO_WRAP)), Charsets.UTF_8)
        } catch (_: Exception) {
            ""
        }
    }

    fun clear() = prefs.edit().clear().apply()
}

object CredentialKeys {
    const val EBAY_CLIENT_ID = "ebay_client_id"
    const val EBAY_CLIENT_SECRET = "ebay_client_secret"
    const val EBAY_API_BASE = "ebay_api_base"
    const val AMAZON_CLIENT_ID = "amazon_client_id"
    const val AMAZON_CLIENT_SECRET = "amazon_client_secret"
    const val AMAZON_REFRESH_TOKEN = "amazon_refresh_token"
    const val AMAZON_SELLER_ID = "amazon_seller_id"
    const val AMAZON_LWA_BASE = "amazon_lwa_base"
    const val AMAZON_API_BASE = "amazon_api_base"
    const val COMPS_API_KEY = "comps_api_key"
    const val COMPS_API_BASE = "comps_api_base"
}

class SettingsStore(context: Context) {
    private val app = context.applicationContext
    private val prefs = app.getSharedPreferences("analysis_settings", Context.MODE_PRIVATE)
    val secure = SecureStore(app)
    private val gson = com.google.gson.Gson()

    fun settings(): AppSettings = gson.fromJson(
        prefs.getString("settings", null), AppSettings::class.java
    ) ?: AppSettings()

    fun save(settings: AppSettings) = prefs.edit().putString("settings", gson.toJson(settings)).apply()

    fun ebayActiveReady() = has(CredentialKeys.EBAY_CLIENT_ID, CredentialKeys.EBAY_CLIENT_SECRET, CredentialKeys.EBAY_API_BASE)
    fun amazonReady() = has(CredentialKeys.AMAZON_CLIENT_ID, CredentialKeys.AMAZON_CLIENT_SECRET, CredentialKeys.AMAZON_REFRESH_TOKEN, CredentialKeys.AMAZON_LWA_BASE, CredentialKeys.AMAZON_API_BASE)
    fun compsReady() = has(CredentialKeys.COMPS_API_KEY, CredentialKeys.COMPS_API_BASE)

    private fun has(vararg names: String) = names.all { secure.get(it).isNotBlank() }
}

class ReportStore(context: Context) {
    private val file = java.io.File(context.filesDir, "last_analysis.json")
    private val gson = com.google.gson.Gson()
    fun save(report: AnalysisReport) = file.writeText(gson.toJson(report))
    fun load(): AnalysisReport? = try {
        if (file.exists()) gson.fromJson(file.readText(), AnalysisReport::class.java) else null
    } catch (_: Exception) { null }
}
