package com.mexxz.enhancer.core.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.mexxzDataStore by preferencesDataStore(name = "mexxz_user_prefs")

data class UserPreferences(
    val defaultExportRes: String = "1080p",
    val defaultExportFps: Int = 30,
    val defaultBitrateTier: String = "HIGH",
    val defaultCodec: String = "HEVC",
    val cacheLimitMb: Long = 250L,
    val remoteCatalogUrl: String = "",
    val onboardingCompleted: Boolean = false
)

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val EXPORT_RES = stringPreferencesKey("default_export_res")
        val EXPORT_FPS = intPreferencesKey("default_export_fps")
        val BITRATE_TIER = stringPreferencesKey("default_bitrate_tier")
        val CODEC = stringPreferencesKey("default_codec")
        val CACHE_LIMIT_MB = longPreferencesKey("cache_limit_mb")
        val CATALOG_URL = stringPreferencesKey("remote_catalog_url")
        val ONBOARDING = booleanPreferencesKey("onboarding_completed")
    }

    val preferences: Flow<UserPreferences> = context.mexxzDataStore.data.map { p ->
        UserPreferences(
            defaultExportRes = p[Keys.EXPORT_RES] ?: "1080p",
            defaultExportFps = p[Keys.EXPORT_FPS] ?: 30,
            defaultBitrateTier = p[Keys.BITRATE_TIER] ?: "HIGH",
            defaultCodec = p[Keys.CODEC] ?: "HEVC",
            cacheLimitMb = (p[Keys.CACHE_LIMIT_MB] ?: 250L).coerceIn(50L, 2048L),
            remoteCatalogUrl = p[Keys.CATALOG_URL] ?: "",
            onboardingCompleted = p[Keys.ONBOARDING] ?: false
        )
    }

    suspend fun updateExportDefaults(res: String, fps: Int, bitrateTier: String, codec: String) {
        context.mexxzDataStore.edit { p ->
            p[Keys.EXPORT_RES] = res
            p[Keys.EXPORT_FPS] = fps
            p[Keys.BITRATE_TIER] = bitrateTier
            p[Keys.CODEC] = codec
        }
    }

    suspend fun setCacheLimitMb(limitMb: Long) {
        context.mexxzDataStore.edit { p ->
            p[Keys.CACHE_LIMIT_MB] = limitMb.coerceIn(50L, 2048L)
        }
    }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.mexxzDataStore.edit { p -> p[Keys.ONBOARDING] = done }
    }
}
