package com.mexxz.enhancer.feature.home

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Face
import androidx.compose.material.icons.filled.FilterVintage
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Photo
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mexxz.enhancer.BuildConfig
import com.mexxz.enhancer.core.auth.AuthProvider
import com.mexxz.enhancer.core.auth.AuthUserSession
import com.mexxz.enhancer.core.data.DraftEntity
import com.mexxz.enhancer.core.model.DraftPersistenceCodec
import com.mexxz.enhancer.core.model.StudioTemplatePreset
import com.mexxz.enhancer.core.model.StudioTemplates
import com.mexxz.enhancer.ui.components.MexxzLogoMark
import com.mexxz.enhancer.ui.components.ProPillBadge
import com.mexxz.enhancer.ui.theme.MexxzAiViolet
import com.mexxz.enhancer.ui.theme.MexxzBg
import com.mexxz.enhancer.ui.theme.MexxzCyan
import com.mexxz.enhancer.ui.theme.MexxzDim
import com.mexxz.enhancer.ui.theme.MexxzEmerald
import com.mexxz.enhancer.ui.theme.MexxzFg
import com.mexxz.enhancer.ui.theme.MexxzLine
import com.mexxz.enhancer.ui.theme.MexxzPanel
import com.mexxz.enhancer.ui.theme.MexxzPanelAlt

enum class HomeQuickTool(val title: String, val icon: ImageVector, val accent: Color) {
    AI_VIDEO("AI Video", Icons.Default.Movie, MexxzCyan),
    PHOTO_ENHANCE("Photo HD", Icons.Default.Photo, MexxzEmerald),
    PRO_FILTERS("3D LUTs", Icons.Default.FilterVintage, MexxzAiViolet),
    PORTRAIT_RETOUCH("Retouch", Icons.Default.Face, Color(0xFFF472B6)),
    BG_BLUR("Bokeh Blur", Icons.Default.BlurOn, Color(0xFF38BDF8)),
    AUDIO_POLISH("Audio EQ", Icons.Default.GraphicEq, Color(0xFFF59E0B))
}

@Composable
fun HomeScreen(
    drafts: List<DraftEntity>,
    isPro: Boolean,
    authSession: AuthUserSession?,
    avatarBitmap: Bitmap?,
    socLabel: String,
    hasActiveEditorSession: Boolean,
    onPickMedia: (HomeQuickTool?) -> Unit,
    onPickTemplate: (StudioTemplatePreset) -> Unit,
    onResumeActive: () -> Unit,
    onOpenDraft: (DraftEntity) -> Unit,
    onDuplicateDraft: (DraftEntity) -> Unit,
    onDeleteDraft: (DraftEntity) -> Unit,
    onOpenPaywall: () -> Unit,
    onOpenAuth: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Top Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MexxzLogoMark(modifier = Modifier.size(38.dp))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Mexxz Enhancer", color = MexxzFg, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("v${BuildConfig.VERSION_NAME} · $socLabel", color = MexxzDim, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
            }

            // Account / Login Pill (Google / Discord / Guest)
            val accAccent = when (authSession?.provider) {
                AuthProvider.GOOGLE -> MexxzCyan
                AuthProvider.DISCORD -> Color(0xFF5865F2)
                else -> MexxzDim
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(MexxzPanelAlt)
                    .border(1.dp, accAccent.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                    .clickable { onOpenAuth() }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (avatarBitmap != null) {
                    Image(
                        bitmap = avatarBitmap.asImageBitmap(),
                        contentDescription = "Account",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(18.dp).clip(CircleShape)
                    )
                } else {
                    Icon(Icons.Default.Person, contentDescription = "Account", tint = accAccent, modifier = Modifier.size(15.dp))
                }
                Text(
                    authSession?.displayName?.split(' ')?.firstOrNull()?.take(8) ?: "Sign In",
                    color = MexxzFg,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(Modifier.width(6.dp))

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isPro) MexxzEmerald.copy(alpha = 0.2f) else MexxzPanelAlt)
                    .border(1.dp, if (isPro) MexxzEmerald else MexxzAiViolet.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                    .clickable { onOpenPaywall() }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = "Pro", tint = if (isPro) MexxzEmerald else MexxzAiViolet, modifier = Modifier.size(16.dp))
                Text(if (isPro) "PRO" else "Go PRO", color = MexxzFg, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            IconButton(onClick = onOpenSettings) {
                Icon(Icons.Default.Settings, contentDescription = "Settings", tint = MexxzDim)
            }
        }

        // Primary "+ New Project" Studio Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(MexxzCyan, MexxzAiViolet)))
                .clickable { onPickMedia(null) }
                .padding(horizontal = 20.dp, vertical = 22.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x28000000)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Add, contentDescription = "New Project", tint = Color(0xFF060910), modifier = Modifier.size(28.dp))
                }
                Column {
                    Text("New Studio Project", color = Color(0xFF060910), fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                    Text("Import Video or Photo • Unified Media3 + GLES3 Pipeline", color = Color(0xD9060910), fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        if (hasActiveEditorSession) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MexxzPanelAlt)
                    .border(1.dp, MexxzCyan.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
                    .clickable { onResumeActive() }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = MexxzCyan)
                Spacer(Modifier.width(8.dp))
                Text("Resume Active Timeline", color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // Quick Tools Grid / Rail
        Text("Quick Studio Tools", color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HomeQuickTool.entries.forEach { tool ->
                Column(
                    modifier = Modifier
                        .width(106.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MexxzPanelAlt)
                        .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                        .clickable { onPickMedia(tool) }
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(tool.accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(tool.icon, contentDescription = tool.title, tint = tool.accent, modifier = Modifier.size(20.dp))
                    }
                    Text(tool.title, color = MexxzFg, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // One-Tap Studio Templates Rail (CapCut Style)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("One-Tap Studio Templates", color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Text("Tap to Apply", color = MexxzCyan, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StudioTemplates.PRESETS.forEach { tpl ->
                val accent = Color(tpl.accentHex)
                Column(
                    modifier = Modifier
                        .width(154.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(accent.copy(alpha = 0.16f), MexxzPanelAlt)
                            )
                        )
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onPickTemplate(tpl) }
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(accent.copy(alpha = 0.22f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(tpl.tag, color = accent, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(tpl.title, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(tpl.subtitle, color = MexxzDim, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Room Drafts List
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Recent Projects (${drafts.size})", color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            if (!isPro) {
                ProPillBadge(text = "UPGRADE FOR 4K", modifier = Modifier.clickable { onOpenPaywall() })
            }
        }

        if (drafts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MexxzPanel)
                    .border(1.dp, MexxzLine, RoundedCornerShape(14.dp))
                    .padding(18.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MexxzAiViolet)
                    Text(
                        "No saved Room drafts yet. Pick a template or video/photo above to start enhancing.",
                        color = MexxzDim,
                        fontSize = 12.sp
                    )
                }
            }
        } else {
            drafts.forEach { draft ->
                val thumbBmp = remember(draft.thumbnailPath) {
                    draft.thumbnailPath?.let { BitmapFactory.decodeFile(it) }
                }
                val parsedState = remember(draft.stateJson, draft.trimStartMs, draft.trimEndMs) {
                    DraftPersistenceCodec.decode(draft.stateJson, draft.trimStartMs, draft.trimEndMs)
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MexxzPanelAlt)
                        .border(1.dp, MexxzLine, RoundedCornerShape(12.dp))
                        .clickable { onOpenDraft(draft) }
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (thumbBmp != null) {
                        Image(
                            bitmap = thumbBmp.asImageBitmap(),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(68.dp, 46.dp).clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(Modifier.width(10.dp))
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(draft.title, color = MexxzFg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            buildString {
                                append("${draft.mediaType} · ${draft.width}×${draft.height}")
                                if (parsedState.lut.selectedId != "none") {
                                    append(" · ${parsedState.lut.selectedName}")
                                }
                            },
                            color = MexxzDim,
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = { onDuplicateDraft(draft) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "Duplicate", tint = MexxzCyan, modifier = Modifier.size(15.dp))
                    }
                    IconButton(onClick = { onDeleteDraft(draft) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MexxzDim, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }
    }
}
