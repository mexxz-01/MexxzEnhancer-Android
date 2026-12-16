package com.mexxz.enhancer.feature.auth

import android.app.Activity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mexxz.enhancer.core.auth.AuthProvider
import com.mexxz.enhancer.core.auth.PkceOAuthProtocol
import com.mexxz.enhancer.feature.editor.StudioViewModel
import com.mexxz.enhancer.ui.components.MexxzLogoMark
import com.mexxz.enhancer.ui.theme.MexxzAiViolet
import com.mexxz.enhancer.ui.theme.MexxzBg
import com.mexxz.enhancer.ui.theme.MexxzCrit
import com.mexxz.enhancer.ui.theme.MexxzCyan
import com.mexxz.enhancer.ui.theme.MexxzDim
import com.mexxz.enhancer.ui.theme.MexxzEmerald
import com.mexxz.enhancer.ui.theme.MexxzFg
import com.mexxz.enhancer.ui.theme.MexxzLine
import com.mexxz.enhancer.ui.theme.MexxzPanel
import com.mexxz.enhancer.ui.theme.MexxzPanelAlt

private val DiscordBlurple = Color(0xFF5865F2)

@Composable
fun AuthScreen(
    vm: StudioViewModel,
    onClose: () -> Unit
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val clipboard = LocalClipboardManager.current
    val state by vm.authState.collectAsState()
    val avatarBmp by vm.avatarBitmap.collectAsState()

    var showSetup by remember(state.oauthConfig) {
        mutableStateOf(state.oauthConfig.googleClientId.isBlank() && state.oauthConfig.discordClientId.isBlank())
    }
    var googleIdInput by remember(state.oauthConfig.googleClientId) { mutableStateOf(state.oauthConfig.googleClientId) }
    var discordIdInput by remember(state.oauthConfig.discordClientId) { mutableStateOf(state.oauthConfig.discordClientId) }
    var copyNote by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MexxzFg)
            }
            Text("Mexxz Account", color = MexxzFg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }

        val session = state.session
        if (session != null) {
            // Signed-In Profile Card
            val accent = when (session.provider) {
                AuthProvider.GOOGLE -> MexxzCyan
                AuthProvider.DISCORD -> DiscordBlurple
                AuthProvider.GUEST -> MexxzAiViolet
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.16f), MexxzPanelAlt)))
                    .border(1.2.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.22f))
                            .border(2.dp, accent, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = avatarBmp
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Text(
                                text = session.displayName.firstOrNull()?.uppercase() ?: "M",
                                color = MexxzFg,
                                fontSize = 22.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                session.displayName,
                                color = MexxzFg,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(accent.copy(alpha = 0.24f))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(session.provider.label.uppercase(), color = accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        if (session.username.isNotBlank()) {
                            Text(session.username, color = MexxzDim, fontSize = 12.sp, fontFamily = FontFamily.Monospace)
                        }
                        if (session.email.isNotBlank() && session.email != session.username) {
                            Text(session.email, color = MexxzDim, fontSize = 11.sp)
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Default.VerifiedUser, contentDescription = null, tint = MexxzEmerald, modifier = Modifier.size(15.dp))
                    Text(
                        if (session.isGuest) "Local Studio Workspace Active" else "Encrypted OAuth 2.0 Session Active",
                        color = MexxzEmerald,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!session.isGuest && session.refreshToken.isNotBlank()) {
                        OutlinedButton(
                            onClick = { vm.refreshAuthSession() },
                            enabled = !state.isBusy,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Refresh", fontSize = 12.sp)
                        }
                    }
                    OutlinedButton(
                        onClick = { vm.signOut() },
                        enabled = !state.isBusy,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MexxzCrit, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Sign Out", color = MexxzCrit, fontSize = 12.sp)
                    }
                }

                Button(
                    onClick = onClose,
                    colors = ButtonDefaults.buttonColors(containerColor = MexxzCyan, contentColor = Color(0xFF041215)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Continue to Studio", fontWeight = FontWeight.ExtraBold)
                }
            }
        } else {
            // Hero Sign-In Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(MexxzPanelAlt)
                    .border(1.dp, MexxzLine, RoundedCornerShape(18.dp))
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                MexxzLogoMark(modifier = Modifier.size(58.dp))
                Text("Sign in to Mexxz Studio", color = MexxzFg, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Connect Google or Discord using secure OAuth 2.0 + PKCE. Tokens are sealed in AES-256 EncryptedSharedPreferences.",
                    color = MexxzDim,
                    fontSize = 12.sp
                )

                Spacer(Modifier.height(4.dp))

                // Google Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF1F212B))
                        .border(1.dp, Color(0xFF3A3F52), RoundedCornerShape(12.dp))
                        .clickable(enabled = !state.isBusy && activity != null) {
                            activity?.let { vm.startGoogleSignIn(it) }
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isBusy && state.activeProvider == AuthProvider.GOOGLE) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MexxzCyan, strokeWidth = 2.dp)
                    } else {
                        GoogleGEmblem(modifier = Modifier.size(20.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Continue with Google", color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                // Discord Button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(DiscordBlurple)
                        .clickable(enabled = !state.isBusy && activity != null) {
                            activity?.let { vm.startDiscordSignIn(it) }
                        }
                        .padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isBusy && state.activeProvider == AuthProvider.DISCORD) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                    } else {
                        DiscordClydeEmblem(modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("Continue with Discord", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MexxzLine)
                    Text("OR", color = MexxzDim, fontSize = 10.sp)
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MexxzLine)
                }

                OutlinedButton(
                    onClick = { vm.signInAsGuest() },
                    enabled = !state.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PersonOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Continue as Guest (Local Mode)", fontSize = 12.sp)
                }
            }
        }

        // Status / Error Banner
        val err = state.errorMessage
        if (!err.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MexxzCrit.copy(alpha = 0.14f))
                    .border(1.dp, MexxzCrit.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(err, color = MexxzCrit, fontSize = 11.sp)
            }
        } else if (state.statusMessage.isNotBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MexxzCyan.copy(alpha = 0.10f))
                    .border(1.dp, MexxzCyan.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Text(state.statusMessage, color = MexxzCyan, fontSize = 11.sp)
            }
        }

        // Collapsible OAuth Client ID Setup Panel
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MexxzPanel)
                .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showSetup = !showSetup },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, tint = MexxzAiViolet, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("OAuth Client ID Setup (Google & Discord)", color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Icon(if (showSetup) Icons.Default.ExpandLess else Icons.Default.ExpandMore, contentDescription = null, tint = MexxzDim)
            }

            AnimatedVisibility(visible = showSetup) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Paste your OAuth 2.0 Client IDs from Google Cloud Console & Discord Developer Portal (saved locally in encrypted prefs, or set MEXXZ_GOOGLE_CLIENT_ID / MEXXZ_DISCORD_CLIENT_ID in gradle.properties).",
                        color = MexxzDim,
                        fontSize = 10.sp
                    )

                    OutlinedTextField(
                        value = googleIdInput,
                        onValueChange = { googleIdInput = it },
                        label = { Text("Google OAuth Client ID (Android or Web)", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    RedirectCopyRow(
                        label = "Google Redirect URI",
                        uri = PkceOAuthProtocol.GOOGLE_REDIRECT_URI,
                        onCopy = {
                            clipboard.setText(AnnotatedString(PkceOAuthProtocol.GOOGLE_REDIRECT_URI))
                            copyNote = "Copied Google redirect URI"
                        }
                    )

                    OutlinedTextField(
                        value = discordIdInput,
                        onValueChange = { discordIdInput = it },
                        label = { Text("Discord Application Client ID", fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    RedirectCopyRow(
                        label = "Discord Redirect URI",
                        uri = PkceOAuthProtocol.DISCORD_REDIRECT_URI,
                        onCopy = {
                            clipboard.setText(AnnotatedString(PkceOAuthProtocol.DISCORD_REDIRECT_URI))
                            copyNote = "Copied Discord redirect URI"
                        }
                    )

                    if (copyNote.isNotBlank()) {
                        Text(copyNote, color = MexxzEmerald, fontSize = 10.sp)
                    }

                    Button(
                        onClick = { vm.updateOAuthConfig(googleIdInput, discordIdInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = MexxzAiViolet, contentColor = Color(0xFF140724)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save OAuth Credentials", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun RedirectCopyRow(label: String, uri: String, onCopy: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(MexxzPanelAlt)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(label, color = MexxzDim, fontSize = 9.sp)
            Text(uri, color = MexxzCyan, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
        }
        TextButton(onClick = onCopy) {
            Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = MexxzFg, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
            Text("Copy", color = MexxzFg, fontSize = 10.sp)
        }
    }
}

@Composable
private fun GoogleGEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val stroke = size.minDimension * 0.19f
        val inset = stroke / 2f
        val arcSize = Size(size.width - stroke, size.height - stroke)
        val topLeft = Offset(inset, inset)
        // Blue, Red, Yellow, Green G arcs
        drawArc(Color(0xFF4285F4), -10f, 55f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFF34A853), 45f, 105f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFFBBC05), 150f, 65f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawArc(Color(0xFFEA4335), 215f, 105f, false, topLeft, arcSize, style = Stroke(stroke, cap = StrokeCap.Butt))
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.52f, size.height * 0.5f),
            end = Offset(size.width * 0.94f, size.height * 0.5f),
            strokeWidth = stroke
        )
    }
}

@Composable
private fun DiscordClydeEmblem(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val path = Path().apply {
            moveTo(w * 0.22f, h * 0.24f)
            lineTo(w * 0.37f, h * 0.20f)
            lineTo(w * 0.41f, h * 0.27f)
            lineTo(w * 0.59f, h * 0.27f)
            lineTo(w * 0.63f, h * 0.20f)
            lineTo(w * 0.78f, h * 0.24f)
            lineTo(w * 0.90f, h * 0.68f)
            lineTo(w * 0.73f, h * 0.80f)
            lineTo(w * 0.66f, h * 0.71f)
            lineTo(w * 0.34f, h * 0.71f)
            lineTo(w * 0.27f, h * 0.80f)
            lineTo(w * 0.10f, h * 0.68f)
            close()
        }
        drawPath(path, Color.White)
        drawCircle(DiscordBlurple, radius = w * 0.085f, center = Offset(w * 0.37f, h * 0.50f))
        drawCircle(DiscordBlurple, radius = w * 0.085f, center = Offset(w * 0.63f, h * 0.50f))
    }
}
