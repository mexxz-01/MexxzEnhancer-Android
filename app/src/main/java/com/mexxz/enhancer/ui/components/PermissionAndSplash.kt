package com.mexxz.enhancer.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mexxz.enhancer.R
import kotlinx.coroutines.delay

data class PermissionHealth(
    val notificationsGranted: Boolean = true,
    val storageGranted: Boolean = true,
    val batteryUnrestricted: Boolean = true
) {
    val allGranted: Boolean
        get() = notificationsGranted && storageGranted && batteryUnrestricted
}

@Composable
fun MexxzBrandIcon(size: Dp = 64.dp, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(size * 0.24f),
        color = Color(0xFF0F172A),
        border = BorderStroke(
            width = 1.5.dp,
            brush = Brush.linearGradient(
                listOf(Color(0xFF38BDF8), Color(0xFFE11D48))
            )
        ),
        shadowElevation = 10.dp,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(id = R.drawable.ic_launcher_foreground),
                contentDescription = "Mexxz Enhancer",
                modifier = Modifier.fillMaxSize(0.95f)
            )
        }
    }
}

@Composable
fun OpeningSplashOverlay(
    visible: Boolean,
    onFinished: () -> Unit
) {
    val logoScale = remember { Animatable(0.72f) }
    val logoAlpha = remember { Animatable(0f) }

    LaunchedEffect(visible) {
        if (visible) {
            logoAlpha.animateTo(1f, animationSpec = tween(280, easing = FastOutSlowInEasing))
            logoScale.animateTo(1.06f, animationSpec = tween(260, easing = FastOutSlowInEasing))
            logoScale.animateTo(1f, animationSpec = tween(160, easing = FastOutSlowInEasing))
            delay(280L)
            onFinished()
        }
    }

    AnimatedVisibility(
        visible = visible,
        exit = fadeOut(animationSpec = tween(260))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0xFF070B14),
                            Color(0xFF0F172A),
                            Color(0xFF1A102B)
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .scale(logoScale.value)
                    .alpha(logoAlpha.value)
            ) {
                MexxzBrandIcon(size = 112.dp)
                Text(
                    text = "MEXXZ ENHANCER",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.4.sp
                )
                Surface(
                    shape = CircleShape,
                    color = Color(0xFFE11D48).copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color(0xFFE11D48).copy(alpha = 0.55f))
                ) {
                    Text(
                        text = "MADE BY MEXXZ ❤️",
                        color = Color(0xFFFB7185),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun PermissionSetupCard(
    health: PermissionHealth,
    onNotificationsClick: () -> Unit,
    onStorageClick: () -> Unit,
    onBatteryClick: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF111827).copy(alpha = 0.96f),
        border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.45f)),
        tonalElevation = 8.dp,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enable Required Permissions",
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "For smooth exports, background runs & alerts",
                        color = Color(0xFF94A3B8),
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = Color(0xFF94A3B8), modifier = Modifier.size(16.dp))
                }
            }

            PermissionRow(
                icon = Icons.Default.Folder,
                label = "Files & Media Access",
                granted = health.storageGranted,
                onClick = onStorageClick
            )
            PermissionRow(
                icon = Icons.Default.Notifications,
                label = "Notifications",
                granted = health.notificationsGranted,
                onClick = onNotificationsClick
            )
            PermissionRow(
                icon = Icons.Default.BatteryChargingFull,
                label = "Unrestricted Battery",
                granted = health.batteryUnrestricted,
                onClick = onBatteryClick
            )
        }
    }
}

@Composable
private fun PermissionRow(
    icon: ImageVector,
    label: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (granted) Color(0xFF10B981).copy(alpha = 0.14f) else Color(0xFF1E293B),
        border = BorderStroke(
            1.dp,
            if (granted) Color(0xFF10B981).copy(alpha = 0.45f) else Color(0xFFE11D48).copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !granted) { onClick() }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (granted) Icons.Default.CheckCircle else icon,
                contentDescription = null,
                tint = if (granted) Color(0xFF10B981) else Color(0xFF38BDF8),
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text = label,
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (granted) "Granted" else "Allow",
                color = if (granted) Color(0xFF10B981) else Color(0xFFFB7185),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
