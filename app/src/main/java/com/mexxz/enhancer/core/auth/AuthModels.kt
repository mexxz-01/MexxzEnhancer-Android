package com.mexxz.enhancer.core.auth

import androidx.compose.runtime.Immutable
import com.mexxz.enhancer.BuildConfig
import kotlinx.serialization.Serializable

@Serializable
enum class AuthProvider(val label: String) {
    GOOGLE("Google"),
    DISCORD("Discord"),
    GUEST("Guest")
}

@Immutable
@Serializable
data class AuthUserSession(
    val provider: AuthProvider,
    val userId: String,
    val displayName: String,
    val username: String = "",
    val email: String = "",
    val avatarUrl: String? = null,
    val accessToken: String = "",
    val refreshToken: String = "",
    val idToken: String = "",
    val expiresAtMs: Long = 0L,
    val signedInAtMs: Long = System.currentTimeMillis()
) {
    val isGuest: Boolean get() = provider == AuthProvider.GUEST
    val isExpired: Boolean get() = expiresAtMs > 0L && System.currentTimeMillis() >= expiresAtMs
}

@Immutable
@Serializable
data class OAuthClientConfig(
    val googleClientId: String = BuildConfig.GOOGLE_OAUTH_CLIENT_ID,
    val discordClientId: String = BuildConfig.DISCORD_OAUTH_CLIENT_ID
)

@Immutable
@Serializable
data class PendingOAuthRequest(
    val provider: AuthProvider,
    val state: String,
    val codeVerifier: String,
    val redirectUri: String,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class AuthUiState(
    val session: AuthUserSession? = null,
    val oauthConfig: OAuthClientConfig = OAuthClientConfig(),
    val isBusy: Boolean = false,
    val activeProvider: AuthProvider? = null,
    val statusMessage: String = "",
    val errorMessage: String? = null
)
