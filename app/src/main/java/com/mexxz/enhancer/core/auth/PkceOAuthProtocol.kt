package com.mexxz.enhancer.core.auth

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

@Serializable
data class OAuthTokenResponseDto(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("id_token") val idToken: String = "",
    @SerialName("expires_in") val expiresInSec: Long = 3600L,
    @SerialName("token_type") val tokenType: String = "Bearer",
    val scope: String = "",
    val error: String? = null,
    @SerialName("error_description") val errorDescription: String? = null
)

@Serializable
data class GoogleUserInfoDto(
    val sub: String = "",
    val name: String = "",
    @SerialName("given_name") val givenName: String = "",
    val email: String = "",
    val picture: String? = null
)

@Serializable
data class DiscordUserDto(
    val id: String = "",
    val username: String = "",
    @SerialName("global_name") val globalName: String? = null,
    val discriminator: String = "0",
    val avatar: String? = null,
    val email: String? = null
)

data class OAuthCallbackResult(
    val provider: AuthProvider,
    val code: String?,
    val state: String?,
    val error: String?,
    val errorDescription: String?
)

/**
 * Pure Kotlin OAuth 2.0 + PKCE (RFC 7636) URL & response codecs.
 */
object PkceOAuthProtocol {
    const val GOOGLE_REDIRECT_URI = "com.mexxz.enhancer:/oauth2redirect"
    const val DISCORD_REDIRECT_URI = "mexxz://auth/discord"

    private const val GOOGLE_AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
    const val GOOGLE_TOKEN_ENDPOINT = "https://oauth2.googleapis.com/token"
    const val GOOGLE_USERINFO_ENDPOINT = "https://openidconnect.googleapis.com/v1/userinfo"

    private const val DISCORD_AUTH_ENDPOINT = "https://discord.com/oauth2/authorize"
    const val DISCORD_TOKEN_ENDPOINT = "https://discord.com/api/oauth2/token"
    const val DISCORD_USER_ENDPOINT = "https://discord.com/api/users/@me"

    private val random = SecureRandom()
    private val json = Json { ignoreUnknownKeys = true; isLenient = true }

    fun generateCodeVerifier(): String {
        val bytes = ByteArray(64)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun computeCodeChallengeS256(codeVerifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(StandardCharsets.US_ASCII))
        return Base64.getUrlEncoder().withoutPadding().encodeToString(digest)
    }

    fun generateState(): String {
        val bytes = ByteArray(24)
        random.nextBytes(bytes)
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)
    }

    fun googleRedirectUriForClient(clientId: String): String {
        val clean = clientId.trim()
        val prefix = clean.removeSuffix(".apps.googleusercontent.com")
        return if (prefix.isNotBlank() && prefix != clean) {
            "com.googleusercontent.apps.$prefix:/oauth2redirect"
        } else {
            GOOGLE_REDIRECT_URI
        }
    }

    fun buildAuthorizeUrl(
        provider: AuthProvider,
        clientId: String,
        codeChallenge: String,
        state: String
    ): String {
        val cleanId = clientId.trim()
        require(cleanId.isNotEmpty()) { "${provider.label} OAuth Client ID is empty" }
        val (endpoint, redirect, scope, extra) = when (provider) {
            AuthProvider.GOOGLE -> Quad(
                GOOGLE_AUTH_ENDPOINT,
                googleRedirectUriForClient(cleanId),
                "openid email profile",
                "&access_type=offline&prompt=consent"
            )
            AuthProvider.DISCORD -> Quad(
                DISCORD_AUTH_ENDPOINT,
                DISCORD_REDIRECT_URI,
                "identify email",
                "&prompt=consent"
            )
            AuthProvider.GUEST -> throw IllegalArgumentException("Guest mode does not use OAuth")
        }
        return buildString {
            append(endpoint)
            append("?client_id=").append(enc(cleanId))
            append("&redirect_uri=").append(enc(redirect))
            append("&response_type=code")
            append("&scope=").append(enc(scope))
            append("&code_challenge=").append(enc(codeChallenge))
            append("&code_challenge_method=S256")
            append("&state=").append(enc(state))
            append(extra)
        }
    }

    fun parseCallbackUri(uriString: String): OAuthCallbackResult? {
        val uri = runCatching { URI(uriString) }.getOrNull() ?: return null
        val provider = when {
            (uri.scheme.equals("com.mexxz.enhancer", ignoreCase = true) ||
                uri.scheme.orEmpty().startsWith("com.googleusercontent.apps.", ignoreCase = true)) &&
                uri.path?.trim('/') == "oauth2redirect" -> AuthProvider.GOOGLE
            uri.scheme.equals("mexxz", ignoreCase = true) && uri.host.equals("auth", ignoreCase = true) -> {
                when (uri.path?.trim('/')) {
                    "google" -> AuthProvider.GOOGLE
                    "discord" -> AuthProvider.DISCORD
                    else -> return null
                }
            }
            else -> return null
        }
        val params = parseQueryParams(uri.rawQuery.orEmpty())
        return OAuthCallbackResult(
            provider = provider,
            code = params["code"],
            state = params["state"],
            error = params["error"],
            errorDescription = params["error_description"]
        )
    }

    fun decodeTokenResponse(rawJson: String): OAuthTokenResponseDto =
        json.decodeFromString(rawJson)

    fun parseGoogleSession(
        userInfoJson: String,
        tokens: OAuthTokenResponseDto,
        nowMs: Long = System.currentTimeMillis()
    ): AuthUserSession {
        val u = json.decodeFromString<GoogleUserInfoDto>(userInfoJson)
        val expMs = if (tokens.expiresInSec > 0L) nowMs + tokens.expiresInSec * 1000L else 0L
        return AuthUserSession(
            provider = AuthProvider.GOOGLE,
            userId = u.sub.ifBlank { u.email },
            displayName = u.name.ifBlank { u.givenName.ifBlank { u.email.substringBefore('@') } },
            username = u.email,
            email = u.email,
            avatarUrl = u.picture,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            idToken = tokens.idToken,
            expiresAtMs = expMs,
            signedInAtMs = nowMs
        )
    }

    fun buildDiscordAvatarUrl(userId: String, avatarHash: String?): String? {
        val hash = avatarHash?.trim().orEmpty()
        if (userId.isBlank() || hash.isEmpty()) return null
        val ext = if (hash.startsWith("a_")) "gif" else "png"
        return "https://cdn.discordapp.com/avatars/$userId/$hash.$ext?size=256"
    }

    fun parseDiscordSession(
        userJson: String,
        tokens: OAuthTokenResponseDto,
        nowMs: Long = System.currentTimeMillis()
    ): AuthUserSession {
        val u = json.decodeFromString<DiscordUserDto>(userJson)
        val expMs = if (tokens.expiresInSec > 0L) nowMs + tokens.expiresInSec * 1000L else 0L
        val handle = if (u.discriminator.isNotBlank() && u.discriminator != "0") {
            "${u.username}#${u.discriminator}"
        } else {
            "@${u.username}"
        }
        return AuthUserSession(
            provider = AuthProvider.DISCORD,
            userId = u.id,
            displayName = u.globalName?.takeIf { it.isNotBlank() } ?: u.username,
            username = handle,
            email = u.email.orEmpty(),
            avatarUrl = buildDiscordAvatarUrl(u.id, u.avatar),
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            idToken = tokens.idToken,
            expiresAtMs = expMs,
            signedInAtMs = nowMs
        )
    }

    private fun parseQueryParams(rawQuery: String): Map<String, String> {
        if (rawQuery.isBlank()) return emptyMap()
        val out = linkedMapOf<String, String>()
        for (pair in rawQuery.split('&')) {
            if (pair.isBlank()) continue
            val idx = pair.indexOf('=')
            val k = if (idx >= 0) pair.substring(0, idx) else pair
            val v = if (idx >= 0) pair.substring(idx + 1) else ""
            out[dec(k)] = dec(v)
        }
        return out
    }

    private fun enc(s: String): String = URLEncoder.encode(s, StandardCharsets.UTF_8.name())
    private fun dec(s: String): String = URLDecoder.decode(s, StandardCharsets.UTF_8.name())

    private data class Quad(val a: String, val b: String, val c: String, val d: String)
}
