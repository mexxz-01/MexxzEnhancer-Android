package com.mexxz.enhancer.feature.subscription

import android.app.Activity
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mexxz.enhancer.core.billing.SubscriptionPlanId
import com.mexxz.enhancer.feature.editor.StudioViewModel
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

@Composable
fun PaywallScreen(
    vm: StudioViewModel,
    onClose: () -> Unit,
    onOpenTerms: () -> Unit,
    onOpenPrivacy: () -> Unit
) {
    val ctx = LocalContext.current
    val activity = ctx as? Activity
    val offers by vm.billingOffers.collectAsState()
    val entitlement by vm.entitlement.collectAsState()
    var selectedPlan by remember { mutableStateOf(SubscriptionPlanId.YEARLY) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MexxzBg)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MexxzLogoMark(modifier = Modifier.size(30.dp))
                ProPillBadge(text = "MEXXZ PRO")
            }
            IconButton(onClick = onClose) {
                Icon(Icons.Default.Close, contentDescription = "Close", tint = MexxzDim)
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Unlock Cinema-Grade Studio Power", color = MexxzFg, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("No watermarks. Full 4K hardware HEVC exports, 2× AI Super-Resolution, and all Pro 3D LUTs & VFX.", color = MexxzDim, fontSize = 12.sp)
        }

        // Pro Feature Checklist
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MexxzPanelAlt)
                .border(1.dp, MexxzLine, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val perks = listOf(
                "2K & 4K Ultra-HD MP4 + H.265 HEVC Hardware Export",
                "2× AI Super-Resolution & Neural Restoration",
                "All Pro 3D LUT Filters & Animated GLSL VFX",
                "Priority GPU Processing & Zero Ads"
            )
            perks.forEach { perk ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MexxzCyan, modifier = Modifier.size(18.dp))
                    Text(perk, color = MexxzFg, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }

        // Plan Selector Cards
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            offers.forEach { offer ->
                val p = offer.plan
                val selected = selectedPlan == p
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (selected) MexxzAiViolet.copy(alpha = 0.16f) else MexxzPanel)
                        .border(
                            width = if (selected) 1.8.dp else 1.dp,
                            color = if (selected) MexxzCyan else MexxzLine,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { selectedPlan = p }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(p.title, color = MexxzFg, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            if (p.badge != null) {
                                ProPillBadge(text = p.badge)
                            }
                        }
                        Text(offer.trialText ?: p.subtitle, color = if (p == SubscriptionPlanId.YEARLY) MexxzCyan else MexxzDim, fontSize = 11.sp)
                    }
                    Text(offer.formattedPrice, color = MexxzFg, fontSize = 14.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        if (entitlement.statusMessage.isNotBlank()) {
            Text(
                entitlement.statusMessage,
                color = if (entitlement.isPro) MexxzEmerald else MexxzCyan,
                fontSize = 12.sp
            )
        }

        // Subscribe CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.horizontalGradient(listOf(MexxzCyan, MexxzAiViolet)))
                .clickable(enabled = activity != null) {
                    activity?.let { vm.launchPurchase(it, selectedPlan) }
                }
                .padding(vertical = 15.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(Icons.Default.WorkspacePremium, contentDescription = null, tint = Color(0xFF060910))
                Text(
                    if (entitlement.isPro) "Mexxz Pro Active" else if (selectedPlan == SubscriptionPlanId.YEARLY) "Start 7-Day Free Trial" else "Continue with ${selectedPlan.title}",
                    color = Color(0xFF060910),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = { vm.restorePurchases() }) {
                Text("Restore Purchases", color = MexxzCyan, fontSize = 11.sp)
            }
            TextButton(onClick = onOpenTerms) {
                Text("Terms", color = MexxzDim, fontSize = 11.sp)
            }
            TextButton(onClick = onOpenPrivacy) {
                Text("Privacy", color = MexxzDim, fontSize = 11.sp)
            }
        }
        Spacer(Modifier.size(8.dp))
    }
}
