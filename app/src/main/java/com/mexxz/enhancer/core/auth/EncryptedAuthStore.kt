package com.mexxz.enhancer.core.auth

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.mexxz.enhancer.BuildConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class EncryptedAuthStore @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val prefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                "mexxz_auth_secure",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            context.getSharedPreferences("mexxz_auth_fallback", Context.MODE_PRIVATE)
        }
    }

    fun loadSession(): AuthUserSession? {
        val raw = prefs.getString(KEY_SESSION, null) ?: return null
        return runCatching { json.decodeFromString<AuthUserSession>(raw) }.getOrNull()
    }

    fun saveSession(session: AuthUserSession) {
        prefs.edit().putString(KEY_SESSION, json.encodeToString(session)).apply()
    }

    fun clearSession() {
        prefs.edit().remove(KEY_SESSION).apply()
    }

    fun loadConfig(): OAuthClientConfig {
        val raw = prefs.getString(KEY_CONFIG, null)
        val saved = if (raw != null) {
            runCatching { json.decodeFromString<OAuthClientConfig>(raw) }.getOrNull()
        } else null
        return OAuthClientConfig(
            googleClientId = saved?.googleClientId?.takeIf { it.isNotBlank() } ?: BuildConfig.GOOGLE_OAUTH_CLIENT_ID,
            discordClientId = saved?.discordClientId?.takeIf { it.isNotBlank() } ?: BuildConfig.DISCORD_OAUTH_CLIENT_ID
        )
    }

    fun saveConfig(config: OAuthClientConfig) {
        prefs.edit().putString(KEY_CONFIG, json.encodeToString(config)).apply()
    }

    fun loadPendingRequest(): PendingOAuthRequest? {
        val raw = prefs.getString(KEY_PENDING, null) ?: return null
        return runCatching { json.decodeFromString<PendingOAuthRequest>(raw) }.getOrNull()
    }

    fun savePendingRequest(req: PendingOAuthRequest) {
        prefs.edit().putString(KEY_PENDING, json.encodeToString(req)).apply()
    }

    fun clearPendingRequest() {
        prefs.edit().remove(KEY_PENDING).apply()
    }

    private companion object {
        const val KEY_SESSION = "auth_session_json"
        const val KEY_CONFIG = "oauth_config_json"
        const val KEY_PENDING = "pending_oauth_req_json"
    }
}
