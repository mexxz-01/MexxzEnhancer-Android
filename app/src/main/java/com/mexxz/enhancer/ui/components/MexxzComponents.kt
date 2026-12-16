package com.mexxz.enhancer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.model.UpdateDialogState
import com.mexxz.enhancer.ui.theme.MexxzAiViolet
import com.mexxz.enhancer.ui.theme.MexxzCrit
import com.mexxz.enhancer.ui.theme.MexxzCyan
import com.mexxz.enhancer.ui.theme.MexxzDim
import com.mexxz.enhancer.ui.theme.MexxzEmerald
import com.mexxz.enhancer.ui.theme.MexxzFg
import com.mexxz.enhancer.ui.theme.MexxzLine
import com.mexxz.enhancer.ui.theme.MexxzPanel
import com.mexxz.enhancer.ui.theme.MexxzPanelAlt
import kotlin.math.roundToInt

/**
 * White rounded tile + organic Claude-style paint spots + big bold obsidian M.
 */
@Composable
fun MexxzLogoMark(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawRoundRect(
            color = Color(0xFFFFFFFF),
            cornerRadius = CornerRadius(w * 0.25f, h * 0.25f)
        )

        drawCircle(
            color = Color(0xFFD97757).copy(alpha = 0.34f),
            radius = w * 0.24f,
            center = Offset(w * 0.26f, h * 0.28f)
        )
        drawCircle(
            color = Color(0xFFE98A56).copy(alpha = 0.28f),
            radius = w * 0.21f,
            center = Offset(w * 0.74f, h * 0.26f)
        )
        drawCircle(
            color = Color(0xFFD97757).copy(alpha = 0.26f),
            radius = w * 0.23f,
            center = Offset(w * 0.72f, h * 0.74f)
        )
        drawCircle(
            color = Color(0xFF38BDF8).copy(alpha = 0.20f),
            radius = w * 0.19f,
            center = Offset(w * 0.25f, h * 0.75f)
        )
        drawCircle(
            color = Color(0xFFD97757).copy(alpha = 0.55f),
            radius = w * 0.055f,
            center = Offset(w * 0.82f, h * 0.48f)
        )

        val leftRib = Path().apply {
            moveTo(w * 0.17f, h * 0.78f)
            lineTo(w * 0.17f, h * 0.21f)
            lineTo(w * 0.35f, h * 0.21f)
            lineTo(w * 0.50f, h * 0.47f)
            lineTo(w * 0.43f, h * 0.60f)
            lineTo(w * 0.32f, h * 0.43f)
            lineTo(w * 0.32f, h * 0.78f)
            close()
        }
        val rightRib = Path().apply {
            moveTo(w * 0.83f, h * 0.78f)
            lineTo(w * 0.68f, h * 0.78f)
            lineTo(w * 0.68f, h * 0.43f)
            lineTo(w * 0.50f, h * 0.71f)
            lineTo(w * 0.42f, h * 0.59f)
            lineTo(w * 0.66f, h * 0.21f)
            lineTo(w * 0.83f, h * 0.21f)
            close()
        }
        drawPath(path = leftRib, color = Color(0xFF0A0C10))
        drawPath(path = rightRib, color = Color(0xFF0A0C10))
    }
}

@Composable
fun ProPillBadge(modifier: Modifier = Modifier, text: String = "PRO") {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Brush.horizontalGradient(listOf(MexxzAiViolet, MexxzCyan)))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = text,
            color = Color(0xFF060910),
            fontSize = 9.sp,
            fontWeight = FontWeight.ExtraBold
        )
    }
}

@Composable
fun StudioSlider(
    label: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    accent: Color = MexxzCyan,
    formatValue: (Float) -> String = { "%.2f".format(it) },
    onChange: (Float) -> Unit
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, color = MexxzFg, fontSize = 11.sp)
            Text(formatValue(value), color = accent, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = accent,
                activeTrackColor = accent,
                inactiveTrackColor = MexxzLine
            ),
            modifier = Modifier.height(26.dp)
        )
    }
}

@Composable
fun StudioUpdateDialog(
    state: UpdateDialogState,
    onDismiss: () -> Unit,
    onUpdateNow: () -> Unit
) {
    val info = state.updateInfo ?: return

    Dialog(
        onDismissRequest = { if (!state.isDownloading) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = !state.isDownloading, dismissOnClickOutside = !state.isDownloading)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzCyan.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MexxzCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = MexxzCyan, modifier = Modifier.size(22.dp))
                }
                Column {
                    Text("Update Available", color = MexxzFg, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "v${BuildConfig.VERSION_NAME} -> v${info.latestVersion}",
                        color = MexxzCyan,
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Text("A newer release (${info.apkName}) is available on GitHub.", color = MexxzDim, fontSize = 12.sp)

            if (info.releaseNotes.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 130.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MexxzPanel)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(info.releaseNotes, color = MexxzFg, fontSize = 11.sp)
                }
            }

            if (state.isDownloading || state.downloadedApk != null) {
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    color = MexxzEmerald,
                    trackColor = MexxzPanel,
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
                Text(
                    "${(state.progress * 100).roundToInt()}% · ${state.bytesStatus}",
                    color = MexxzEmerald,
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace
                )
            }

            if (state.needsInstallPermission) {
                Text(
                    "Allow \"Install unknown apps\" for Mexxz Enhancer in Settings, then tap Install Update.",
                    color = Color(0xFFF59E0B),
                    fontSize = 11.sp
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Text(state.errorMessage, color = MexxzCrit, fontSize = 11.sp)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, enabled = !state.isDownloading, modifier = Modifier.weight(1f)) {
                    Text("Later", fontSize = 12.sp)
                }
                Button(
                    onClick = onUpdateNow,
                    enabled = !state.isDownloading,
                    colors = ButtonDefaults.buttonColors(containerColor = MexxzCyan, contentColor = Color(0xFF041215)),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(5.dp))
                    Text(
                        when {
                            state.isDownloading -> "Downloading..."
                            state.needsInstallPermission -> "Install Update"
                            state.downloadedApk != null -> "Install Now"
                            else -> "Update Now"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
