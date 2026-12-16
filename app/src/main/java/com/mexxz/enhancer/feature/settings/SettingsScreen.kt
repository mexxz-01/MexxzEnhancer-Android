package com.mexxz.enhancer.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.feature.editor.StudioViewModel
import com.mexxz.enhancer.ui.components.StudioSlider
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
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(
    vm: StudioViewModel,
    onBack: () -> Unit,
    onOpenAuth: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsState()
    val authState by vm.authState.collectAsState()
    val cacheBytes by vm.cacheSizeBytes.collectAsState()
    val updateState by vm.updateState.collectAsState()
    var legalDialog by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MexxzFg)
            }
            Text("Studio Settings", color = MexxzFg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }

        // Account & Sign-In Card (Google / Discord / Guest)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val s = authState.session
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Icon(Icons.Default.Person, contentDescription = null, tint = MexxzCyan)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        if (s != null) "${s.displayName} (${s.provider.label})" else "Not Signed In",
                        color = MexxzFg,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        s?.email?.ifBlank { s.username } ?: "Connect Google or Discord account",
                        color = MexxzDim,
                        fontSize = 11.sp
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onOpenAuth, modifier = Modifier.weight(1f)) {
                    Text(if (s == null) "Sign In (Google / Discord)" else "Manage Account", fontSize = 11.sp)
                }
                if (s != null) {
                    OutlinedButton(onClick = { vm.signOut() }) {
                        Text("Sign Out", color = MexxzCrit, fontSize = 11.sp)
                    }
                }
            }
        }

        // Export Defaults
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("Default Export Settings", color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("720p", "1080p", "4K").forEach { r ->
                    FilterChip(
                        selected = prefs.defaultExportRes == r,
                        onClick = { vm.updateExportDefaults(r, prefs.defaultExportFps, prefs.defaultBitrateTier, prefs.defaultCodec) },
                        label = { Text(r, fontSize = 11.sp) }
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(24, 30, 60).forEach { f ->
                    FilterChip(
                        selected = prefs.defaultExportFps == f,
                        onClick = { vm.updateExportDefaults(prefs.defaultExportRes, f, prefs.defaultBitrateTier, prefs.defaultCodec) },
                        label = { Text("$f fps", fontSize = 11.sp) }
                    )
                }
                listOf("H264", "HEVC").forEach { c ->
                    FilterChip(
                        selected = prefs.defaultCodec == c,
                        onClick = { vm.updateExportDefaults(prefs.defaultExportRes, prefs.defaultExportFps, prefs.defaultBitrateTier, c) },
                        label = { Text(c, fontSize = 11.sp) }
                    )
                }
            }
        }

        // Offline Effect Cache Manager
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Offline Effect & LUT Cache", color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(
                "Used: %.2f MB / Limit: %d MB".format(cacheBytes / (1024.0 * 1024.0), prefs.cacheLimitMb),
                color = MexxzCyan,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            StudioSlider(
                label = "Disk Cache Cap",
                value = prefs.cacheLimitMb.toFloat(),
                range = 50f..1000f,
                accent = MexxzCyan,
                formatValue = { "${it.roundToInt()} MB" }
            ) { mb ->
                vm.setCacheLimitMb(mb.toLong())
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.clearEffectCache() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = MexxzCrit, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.weight(0.1f))
                    Text("Clear Cache", color = MexxzCrit, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { vm.refreshRemoteCatalog() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Refresh, contentDescription = null, tint = MexxzEmerald, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.weight(0.1f))
                    Text("Sync Catalog", color = MexxzEmerald, fontSize = 11.sp)
                }
            }
        }

        // Support / Telegram (Required: https://t.me/mexxz_here)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(MexxzPanel)
                .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
        ) {
            SettingsActionRow(
                icon = Icons.AutoMirrored.Filled.Send,
                title = "Support / Telegram",
                subtitle = "https://t.me/mexxz_here",
                accent = MexxzCyan
            ) {
                runCatching {
                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/mexxz_here")))
                }
            }

            SettingsActionRow(
                icon = Icons.Default.SystemUpdate,
                title = "Check App Updates",
                subtitle = updateState.statusNote ?: "Current version v${BuildConfig.VERSION_NAME}",
                accent = MexxzEmerald
            ) {
                vm.checkForUpdates(manual = true)
            }

            SettingsActionRow(
                icon = Icons.Default.BugReport,
                title = "Export Diagnostics ZIP",
                subtitle = "Logs, GLES & ONNX device telemetry",
                accent = MexxzAiViolet
            ) {
                val zip = vm.exportDiagnostics()
                val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", zip)
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                runCatching { ctx.startActivity(Intent.createChooser(send, "Share Diagnostics")) }
            }
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(onClick = { legalDialog = "Privacy Policy" }) {
                Text("Privacy Policy", color = MexxzDim, fontSize = 11.sp)
            }
            TextButton(onClick = { legalDialog = "Terms of Service" }) {
                Text("Terms of Service", color = MexxzDim, fontSize = 11.sp)
            }
            Text(
                "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                color = MexxzDim,
                fontSize = 11.sp,
                modifier = Modifier.align(Alignment.CenterVertically)
            )
        }
    }

    if (legalDialog != null) {
        AlertDialog(
            onDismissRequest = { legalDialog = null },
            title = { Text(legalDialog!!) },
            text = {
                Text(
                    "Mexxz Enhancer processes videos & photos locally on your device using OpenGL ES 3.0 and Media3. " +
                        "Optional AI Mastering only sends sampled frame previews directly to Google AI Studio when you supply your own API key. " +
                        "Need help? Contact Support at https://t.me/mexxz_here."
                )
            },
            confirmButton = {
                TextButton(onClick = { legalDialog = null }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent)
        Column {
            Text(title, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = MexxzDim, fontSize = 11.sp)
        }
    }
}
