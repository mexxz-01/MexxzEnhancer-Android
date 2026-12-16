package com.mexxz.enhancer.core.auth

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.mexxz.enhancer.app.DiagnosticsExporter
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val http: OkHttpClient,
    private val store: EncryptedAuthStore
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _authState = MutableStateFlow(
        AuthUiState(
            session = store.loadSession(),
            oauthConfig = store.loadConfig()
        )
    )
    val authState: StateFlow<AuthUiState> = _authState.asStateFlow()

    private val _avatarBitmap = MutableStateFlow<Bitmap?>(null)
    val avatarBitmap: StateFlow<Bitmap?> = _avatarBitmap.asStateFlow()

    init {
        _authState.value.session?.avatarUrl?.let { url ->
            scope.launch { loadAvatar(url) }
        }
    }

    fun updateOAuthConfig(googleClientId: String, discordClientId: String) {
        val next = OAuthClientConfig(
            googleClientId = googleClientId.trim(),
            discordClientId = discordClientId.trim()
        )
        store.saveConfig(next)
        _authState.update {
            it.copy(
                oauthConfig = next,
                errorMessage = null,
                statusMessage = "OAuth Client IDs saved securely"
            )
        }
    }

    fun startGoogleSignIn(activity: Activity) {
        val clientId = _authState.value.oauthConfig.googleClientId.trim()
        if (clientId.isEmpty()) {
            _authState.update {
                it.copy(
                    isBusy = false,
                    activeProvider = null,
                    errorMessage = "Enter a Google OAuth Client ID in OAuth Setup below (redirect URI: ${PkceOAuthProtocol.GOOGLE_REDIRECT_URI})."
                )
            }
            return
        }

        _authState.update {
            it.copy(
                isBusy = true,
                activeProvider = AuthProvider.GOOGLE,
                errorMessage = null,
                statusMessage = "Opening Google Sign-In..."
            )
        }

        scope.launch {
            val cmHandled = tryGoogleCredentialManager(activity, clientId)
            if (!cmHandled) {
                launchBrowserPkce(activity, AuthProvider.GOOGLE, clientId)
            }
        }
    }

    fun startDiscordSignIn(activity: Activity) {
        val clientId = _authState.value.oauthConfig.discordClientId.trim()
        if (clientId.isEmpty()) {
            _authState.update {
                it.copy(
                    isBusy = false,
                    activeProvider = null,
                    errorMessage = "Enter your Discord Application Client ID in OAuth Setup below (redirect URI: ${PkceOAuthProtocol.DISCORD_REDIRECT_URI})."
                )
            }
            return
        }

        _authState.update {
            it.copy(
                isBusy = true,
                activeProvider = AuthProvider.DISCORD,
                errorMessage = null,
                statusMessage = "Opening Discord OAuth..."
            )
        }
        launchBrowserPkce(activity, AuthProvider.DISCORD, clientId)
    }

    private suspend fun tryGoogleCredentialManager(activity: Activity, clientId: String): Boolean {
        return try {
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(clientId)
                .setAutoSelectEnabled(false)
                .build()
            val req = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()
            val cm = CredentialManager.create(activity)
            val result = cm.getCredential(activity, req)
            val cred = result.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val gCred = GoogleIdTokenCredential.createFrom(cred.data)
                val session = AuthUserSession(
                    provider = AuthProvider.GOOGLE,
                    userId = gCred.id,
                    displayName = gCred.displayName ?: gCred.givenName ?: gCred.id.substringBefore('@'),
                    username = gCred.id,
                    email = gCred.id,
                    avatarUrl = gCred.profilePictureUri?.toString(),
                    idToken = gCred.idToken,
                    signedInAtMs = System.currentTimeMillis()
                )
                commitSignedInSession(session, "Signed in with Google One-Tap")
                true
            } else {
                false
            }
        } catch (_: GetCredentialCancellationException) {
            _authState.update {
                it.copy(isBusy = false, activeProvider = null, errorMessage = "Google sign-in cancelled")
            }
            true
        } catch (e: Throwable) {
            DiagnosticsExporter.log("auth", "Credential Manager fallback to PKCE: ${e.message}")
            false
        }
    }

    private fun launchBrowserPkce(activity: Activity, provider: AuthProvider, clientId: String) {
        val verifier = PkceOAuthProtocol.generateCodeVerifier()
        val challenge = PkceOAuthProtocol.computeCodeChallengeS256(verifier)
        val state = PkceOAuthProtocol.generateState()
        val redirectUri = when (provider) {
            AuthProvider.GOOGLE -> PkceOAuthProtocol.googleRedirectUriForClient(clientId)
            AuthProvider.DISCORD -> PkceOAuthProtocol.DISCORD_REDIRECT_URI
            AuthProvider.GUEST -> return
        }

        store.savePendingRequest(
            PendingOAuthRequest(
                provider = provider,
                state = state,
                codeVerifier = verifier,
                redirectUri = redirectUri
            )
        )

        val authUrl = PkceOAuthProtocol.buildAuthorizeUrl(provider, clientId, challenge, state)
        val uri = Uri.parse(authUrl)
        val launchedCustomTab = runCatching {
            val colors = CustomTabColorSchemeParams.Builder()
                .setToolbarColor(Color.parseColor("#0E0E12"))
                .build()
            val cti = CustomTabsIntent.Builder()
                .setDefaultColorSchemeParams(colors)
                .setShowTitle(true)
                .build()
            cti.launchUrl(activity, uri)
            true
        }.getOrDefault(false)

        if (!launchedCustomTab) {
            runCatching {
                activity.startActivity(Intent(Intent.ACTION_VIEW, uri))
            }.onFailure { err ->
                store.clearPendingRequest()
                _authState.update {
                    it.copy(
                        isBusy = false,
                        activeProvider = null,
                        errorMessage = "No browser found for ${provider.label} OAuth: ${err.message}"
                    )
                }
            }
        }
    }

    fun handleRedirectUri(uri: Uri): Boolean {
        val cb = PkceOAuthProtocol.parseCallbackUri(uri.toString()) ?: return false
        val pending = store.loadPendingRequest()
        store.clearPendingRequest()

        if (cb.error != null) {
            _authState.update {
                it.copy(
                    isBusy = false,
                    activeProvider = null,
                    errorMessage = "${cb.provider.label} OAuth error: ${cb.errorDescription ?: cb.error}"
                )
            }
            return true
        }

        if (pending == null || pending.provider != cb.provider || pending.state != cb.state || cb.code.isNullOrBlank()) {
            _authState.update {
                it.copy(
                    isBusy = false,
                    activeProvider = null,
                    errorMessage = "OAuth state mismatch or missing authorization code. Please try again."
                )
            }
            return true
        }

        _authState.update {
            it.copy(
                isBusy = true,
                activeProvider = cb.provider,
                errorMessage = null,
                statusMessage = "Exchanging ${cb.provider.label} token..."
            )
        }

        scope.launch {
            exchangeCodeAndFetchProfile(cb.provider, cb.code, pending)
        }
        return true
    }

    private suspend fun exchangeCodeAndFetchProfile(
        provider: AuthProvider,
        code: String,
        pending: PendingOAuthRequest
    ) {
        val cfg = _authState.value.oauthConfig
        val clientId = when (provider) {
            AuthProvider.GOOGLE -> cfg.googleClientId.trim()
            AuthProvider.DISCORD -> cfg.discordClientId.trim()
            AuthProvider.GUEST -> return
        }

        val result = withContext(Dispatchers.IO) {
            runCatching {
                val tokenUrl = when (provider) {
                    AuthProvider.GOOGLE -> PkceOAuthProtocol.GOOGLE_TOKEN_ENDPOINT
                    AuthProvider.DISCORD -> PkceOAuthProtocol.DISCORD_TOKEN_ENDPOINT
                    AuthProvider.GUEST -> error("Invalid")
                }
                val form = FormBody.Builder()
                    .add("client_id", clientId)
                    .add("grant_type", "authorization_code")
                    .add("code", code)
                    .add("redirect_uri", pending.redirectUri)
                    .add("code_verifier", pending.codeVerifier)
                    .build()
                val tokenReq = Request.Builder()
                    .url(tokenUrl)
                    .post(form)
                    .header("Accept", "application/json")
                    .build()

                val tokenRaw = http.newCall(tokenReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Token HTTP ${resp.code}: ${body.take(180)}")
                    }
                    body
                }
                val tokens = PkceOAuthProtocol.decodeTokenResponse(tokenRaw)
                if (tokens.error != null || tokens.accessToken.isBlank()) {
                    error(tokens.errorDescription ?: tokens.error ?: "Empty access_token")
                }

                val userUrl = when (provider) {
                    AuthProvider.GOOGLE -> PkceOAuthProtocol.GOOGLE_USERINFO_ENDPOINT
                    AuthProvider.DISCORD -> PkceOAuthProtocol.DISCORD_USER_ENDPOINT
                    AuthProvider.GUEST -> error("Invalid")
                }
                val userReq = Request.Builder()
                    .url(userUrl)
                    .header("Authorization", "Bearer ${tokens.accessToken}")
                    .header("Accept", "application/json")
                    .build()

                val userRaw = http.newCall(userReq).execute().use { resp ->
                    val body = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Profile HTTP ${resp.code}: ${body.take(180)}")
                    }
                    body
                }

                when (provider) {
                    AuthProvider.GOOGLE -> PkceOAuthProtocol.parseGoogleSession(userRaw, tokens)
                    AuthProvider.DISCORD -> PkceOAuthProtocol.parseDiscordSession(userRaw, tokens)
                    AuthProvider.GUEST -> error("Invalid")
                }
            }
        }

        result.onSuccess { session ->
            commitSignedInSession(session, "Signed in as ${session.displayName}")
        }.onFailure { err ->
            DiagnosticsExporter.log("auth", "${provider.label} exchange failed: ${err.message}")
            _authState.update {
                it.copy(
                    isBusy = false,
                    activeProvider = null,
                    errorMessage = err.message ?: "${provider.label} login failed"
                )
            }
        }
    }

    fun refreshSession() {
        val current = _authState.value.session ?: return
        if (current.isGuest || current.refreshToken.isBlank()) {
            _authState.update { it.copy(statusMessage = "Local session active (no refresh token needed)") }
            return
        }
        val cfg = _authState.value.oauthConfig
        val clientId = when (current.provider) {
            AuthProvider.GOOGLE -> cfg.googleClientId.trim()
            AuthProvider.DISCORD -> cfg.discordClientId.trim()
            AuthProvider.GUEST -> return
        }
        if (clientId.isBlank()) return

        _authState.update { it.copy(isBusy = true, statusMessage = "Refreshing ${current.provider.label} session...") }
        scope.launch {
            val refreshed = withContext(Dispatchers.IO) {
                runCatching {
                    val tokenUrl = if (current.provider == AuthProvider.GOOGLE) {
                        PkceOAuthProtocol.GOOGLE_TOKEN_ENDPOINT
                    } else {
                        PkceOAuthProtocol.DISCORD_TOKEN_ENDPOINT
                    }
                    val form = FormBody.Builder()
                        .add("client_id", clientId)
                        .add("grant_type", "refresh_token")
                        .add("refresh_token", current.refreshToken)
                        .build()
                    val req = Request.Builder().url(tokenUrl).post(form).build()
                    val raw = http.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) error("Refresh HTTP ${resp.code}")
                        resp.body?.string().orEmpty()
                    }
                    val tokens = PkceOAuthProtocol.decodeTokenResponse(raw)
                    current.copy(
                        accessToken = tokens.accessToken.ifBlank { current.accessToken },
                        refreshToken = tokens.refreshToken.ifBlank { current.refreshToken },
                        expiresAtMs = if (tokens.expiresInSec > 0L) System.currentTimeMillis() + tokens.expiresInSec * 1000L else current.expiresAtMs
                    )
                }
            }
            refreshed.onSuccess { next ->
                commitSignedInSession(next, "Session refreshed")
            }.onFailure { err ->
                _authState.update { it.copy(isBusy = false, errorMessage = "Refresh failed: ${err.message}") }
            }
        }
    }

    fun signInAsGuest(displayName: String = "Mexxz Creator") {
        val clean = displayName.trim().ifEmpty { "Mexxz Creator" }.take(32)
        val guest = AuthUserSession(
            provider = AuthProvider.GUEST,
            userId = "guest_local",
            displayName = clean,
            username = "@guest",
            email = "Local device workspace"
        )
        commitSignedInSession(guest, "Continuing as $clean")
    }

    fun signOut() {
        store.clearSession()
        store.clearPendingRequest()
        _avatarBitmap.value = null
        _authState.update {
            it.copy(
                session = null,
                isBusy = false,
                activeProvider = null,
                errorMessage = null,
                statusMessage = "Signed out"
            )
        }
    }

    private fun commitSignedInSession(session: AuthUserSession, message: String) {
        store.saveSession(session)
        _authState.update {
            it.copy(
                session = session,
                isBusy = false,
                activeProvider = null,
                errorMessage = null,
                statusMessage = message
            )
        }
        val avatar = session.avatarUrl
        if (!avatar.isNullOrBlank()) {
            scope.launch { loadAvatar(avatar) }
        } else {
            _avatarBitmap.value = null
        }
    }

    private suspend fun loadAvatar(url: String) {
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url).build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    resp.body?.byteStream()?.use { BitmapFactory.decodeStream(it) }
                }
            }.getOrNull()
        }
        if (bmp != null) {
            _avatarBitmap.value = bmp
        }
    }
}
