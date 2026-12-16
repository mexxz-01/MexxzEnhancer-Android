package com.mexxz.enhancer.feature.export

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Upload
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ShareCompat
import com.mexxz.enhancer.app.FormatPresets
import com.mexxz.enhancer.core.model.BitrateTier
import com.mexxz.enhancer.core.model.CodecChoice
import com.mexxz.enhancer.core.model.ExportFpsPreset
import com.mexxz.enhancer.core.model.ExportResPreset
import com.mexxz.enhancer.core.model.PhotoExportFormat
import com.mexxz.enhancer.core.model.StudioMediaKind
import com.mexxz.enhancer.core.model.estimateExportVideoMb
import com.mexxz.enhancer.feature.editor.StudioViewModel
import com.mexxz.enhancer.ui.components.ProPillBadge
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
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun ExportScreen(
    vm: StudioViewModel,
    onBack: () -> Unit,
    onOpenPaywall: () -> Unit
) {
    val ctx = LocalContext.current
    val media by vm.activeMedia.collectAsState()
    val cfg by vm.exportConfig.collectAsState()
    val edit by vm.editState.collectAsState()
    val entitlement by vm.entitlement.collectAsState()
    val vidProg by vm.videoExportProgress.collectAsState()
    val photoProg by vm.photoExportProgress.collectAsState()

    val item = media
    val isVideo = item?.kind == StudioMediaKind.VIDEO
    val prog = if (isVideo) vidProg else photoProg

    val cropRect = if (item != null) FormatPresets.computeCropRect(item.width, item.height, edit.aspectMode) else intArrayOf(0, 0, 1080, 1920)
    val effW = cropRect[2].coerceAtLeast(2)
    val effH = cropRect[3].coerceAtLeast(2)
    val activeDurMs = if (item != null && isVideo) {
        val tEnd = if (edit.trimEndMs > edit.trimStartMs) edit.trimEndMs else item.durationMs
        (tEnd - edit.trimStartMs).coerceAtLeast(500L)
    } else 1000L

    val outDimLabel = if (item != null && isVideo) {
        val short = min(effW, effH).toFloat().coerceAtLeast(1f)
        val scale = cfg.resPreset.shortSidePx.toFloat() / short
        val ow = FormatPresets.even((effW * scale).roundToInt()).coerceAtMost(4096)
        val oh = FormatPresets.even((effH * scale).roundToInt()).coerceAtMost(4096)
        "${ow}×${oh}"
    } else if (item != null) {
        val m = if (edit.ai.superRes2x) 2 else 1
        "${(effW * m).coerceAtMost(4096)}×${(effH * m).coerceAtMost(4096)}"
    } else "—"

    val estOutMb = if (item != null && isVideo) {
        estimateExportVideoMb(
            width = effW,
            height = effH,
            resPreset = cfg.resPreset,
            fpsPreset = cfg.fpsPreset,
            bitrateTier = cfg.bitrateTier,
            codec = cfg.codec,
            durationMs = activeDurMs
        )
    } else 4.2

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = {
                vm.clearExportStatus()
                onBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = MexxzFg)
            }
            Text("Export Studio", color = MexxzFg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }

        if (item == null) {
            Text("No media selected", color = MexxzDim)
            return@Column
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (isVideo) {
                Text("Resolution Preset", color = MexxzDim, fontSize = 11.sp)
                Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportResPreset.entries.forEach { res ->
                        FilterChip(
                            selected = cfg.resPreset == res,
                            onClick = {
                                if (res.isPro && !entitlement.isPro) onOpenPaywall()
                                else vm.updateExportConfig { it.copy(resPreset = res) }
                            },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(res.label, fontSize = 11.sp)
                                    if (res.isPro && !entitlement.isPro) ProPillBadge()
                                }
                            }
                        )
                    }
                }

                Text("Frame Rate", color = MexxzDim, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ExportFpsPreset.entries.forEach { f ->
                        FilterChip(
                            selected = cfg.fpsPreset == f,
                            onClick = { vm.updateExportConfig { it.copy(fpsPreset = f) } },
                            label = { Text(f.label, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Bitrate Tier", color = MexxzDim, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BitrateTier.entries.forEach { b ->
                        FilterChip(
                            selected = cfg.bitrateTier == b,
                            onClick = { vm.updateExportConfig { it.copy(bitrateTier = b) } },
                            label = { Text(b.label, fontSize = 11.sp) }
                        )
                    }
                }

                Text("Video Codec", color = MexxzDim, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodecChoice.entries.forEach { c ->
                        FilterChip(
                            selected = cfg.codec == c,
                            onClick = {
                                if (c.isPro && !entitlement.isPro) onOpenPaywall()
                                else vm.updateExportConfig { it.copy(codec = c) }
                            },
                            label = {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(c.label, fontSize = 11.sp)
                                    if (c.isPro && !entitlement.isPro) ProPillBadge()
                                }
                            },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MexxzCyan.copy(alpha = 0.2f), selectedLabelColor = MexxzCyan)
                        )
                    }
                }
            } else {
                Text("Photo Format", color = MexxzDim, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PhotoExportFormat.entries.forEach { pf ->
                        FilterChip(
                            selected = cfg.photoFormat == pf,
                            onClick = { vm.updateExportConfig { it.copy(photoFormat = pf) } },
                            label = { Text(pf.label, fontSize = 11.sp) }
                        )
                    }
                }
                StudioSlider(
                    label = "Compression Quality",
                    value = cfg.photoQuality.toFloat(),
                    range = 70f..100f,
                    accent = MexxzCyan,
                    formatValue = { "${it.roundToInt()}%" }
                ) { q ->
                    vm.updateExportConfig { it.copy(photoQuality = q.roundToInt()) }
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Target Dimensions", color = MexxzDim, fontSize = 12.sp)
                Text(outDimLabel, color = MexxzFg, fontSize = 12.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Estimated File Size", color = MexxzDim, fontSize = 12.sp)
                Text(
                    if (isVideo) "~%.1f MB (${(activeDurMs / 1000.0).roundToInt()}s)".format(estOutMb) else if (edit.ai.superRes2x) "2× Super-Res HD" else "Full Native Res",
                    color = MexxzCyan,
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Progress Ring & Actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MexxzPanel)
                .border(1.dp, MexxzLine, RoundedCornerShape(16.dp))
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (prog.running) {
                CircularProgressIndicator(
                    progress = { prog.progress.coerceIn(0f, 1f) },
                    color = MexxzCyan,
                    trackColor = MexxzLine,
                    strokeWidth = 6.dp,
                    modifier = Modifier.size(84.dp)
                )
                Text(prog.phase, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                OutlinedButton(onClick = { vm.cancelExport() }) {
                    Text("Cancel Export", color = MexxzCrit)
                }
            } else if (prog.outputUri != null) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MexxzEmerald, modifier = Modifier.size(46.dp))
                Text("Saved to ${prog.outputPath}", color = MexxzEmerald, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val view = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(prog.outputUri, if (isVideo) "video/*" else "image/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { ctx.startActivity(view) }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MexxzEmerald, contentColor = Color(0xFF041215)),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Open", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            ShareCompat.IntentBuilder(ctx)
                                .setType(if (isVideo) "video/mp4" else "image/*")
                                .setStream(prog.outputUri)
                                .setChooserTitle("Share via Mexxz Enhancer")
                                .startChooser()
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Share")
                    }
                }
            } else {
                if (prog.error != null) {
                    Text(prog.error!!, color = MexxzCrit, fontSize = 12.sp)
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Brush.horizontalGradient(listOf(MexxzCyan, MexxzAiViolet)))
                        .clickable { vm.startExport() }
                        .padding(vertical = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.Upload, contentDescription = null, tint = Color(0xFF060910))
                        Text("Start GPU Render", color = Color(0xFF060910), fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
        }
    }
}
