package com.mexxz.enhancer

import com.mexxz.enhancer.core.auth.AuthProvider
import com.mexxz.enhancer.core.auth.OAuthTokenResponseDto
import com.mexxz.enhancer.core.auth.PkceOAuthProtocol
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthCoreTests {

    @Test
    fun pkceChallenge_matchesRfc7636Vector() {
        val verifier = "dBjftJeZ4CVP-mB92K27uhbUJU1p1r_wW1gFWFOEjXk"
        val expected = "E9Melhoa2OwvFrEMTJguCHaoeK1t8URWbuGJSstw-cM"
        assertEquals(expected, PkceOAuthProtocol.computeCodeChallengeS256(verifier))

        val rnd = PkceOAuthProtocol.generateCodeVerifier()
        assertTrue(rnd.length in 43..128)
    }

    @Test
    fun buildAuthorizeUrls_andParseCallbacks_workForGoogleAndDiscord() {
        val gUrl = PkceOAuthProtocol.buildAuthorizeUrl(
            provider = AuthProvider.GOOGLE,
            clientId = "12345.apps.googleusercontent.com",
            codeChallenge = "ch_abc",
            state = "st_g"
        )
        assertTrue(gUrl.startsWith("https://accounts.google.com/o/oauth2/v2/auth"))
        assertTrue(gUrl.contains("code_challenge=ch_abc"))
        assertTrue(gUrl.contains("code_challenge_method=S256"))
        assertTrue(gUrl.contains("state=st_g"))
        assertEquals(
            "com.googleusercontent.apps.12345:/oauth2redirect",
            PkceOAuthProtocol.googleRedirectUriForClient("12345.apps.googleusercontent.com")
        )

        val dUrl = PkceOAuthProtocol.buildAuthorizeUrl(
            provider = AuthProvider.DISCORD,
            clientId = "987654321",
            codeChallenge = "ch_def",
            state = "st_d"
        )
        assertTrue(dUrl.startsWith("https://discord.com/oauth2/authorize"))
        assertTrue(dUrl.contains("scope=identify+email") || dUrl.contains("scope=identify%20email"))

        val gCb = PkceOAuthProtocol.parseCallbackUri("com.googleusercontent.apps.12345:/oauth2redirect?code=g_code&state=st_g")
        assertNotNull(gCb)
        assertEquals(AuthProvider.GOOGLE, gCb?.provider)
        assertEquals("g_code", gCb?.code)
        assertEquals("st_g", gCb?.state)

        val dCb = PkceOAuthProtocol.parseCallbackUri("mexxz://auth/discord?error=access_denied&error_description=Cancelled")
        assertNotNull(dCb)
        assertEquals(AuthProvider.DISCORD, dCb?.provider)
        assertEquals("access_denied", dCb?.error)

        assertNull(PkceOAuthProtocol.parseCallbackUri("https://example.com/callback?code=1"))
    }

    @Test
    fun parseSessions_extractsGoogleAndDiscordProfilesAndAvatars() {
        val tokens = OAuthTokenResponseDto(accessToken = "tok_123", refreshToken = "ref_456", expiresInSec = 3600)

        val gJson = """{"sub":"1099","name":"Mexxz Creator","email":"mexxz@gmail.com","picture":"https://lh3.googleusercontent.com/a/avatar"}"""
        val gSession = PkceOAuthProtocol.parseGoogleSession(gJson, tokens, nowMs = 1000L)
        assertEquals(AuthProvider.GOOGLE, gSession.provider)
        assertEquals("1099", gSession.userId)
        assertEquals("Mexxz Creator", gSession.displayName)
        assertEquals("mexxz@gmail.com", gSession.email)

        val dJson = """{"id":"445566","username":"mexxz_dev","global_name":"Mexxz","avatar":"a_animhash","email":"mexxz@discord.gg"}"""
        val dSession = PkceOAuthProtocol.parseDiscordSession(dJson, tokens, nowMs = 1000L)
        assertEquals(AuthProvider.DISCORD, dSession.provider)
        assertEquals("@mexxz_dev", dSession.username)
        assertEquals("Mexxz", dSession.displayName)
        assertEquals("https://cdn.discordapp.com/avatars/445566/a_animhash.gif?size=256", dSession.avatarUrl)
    }
}
