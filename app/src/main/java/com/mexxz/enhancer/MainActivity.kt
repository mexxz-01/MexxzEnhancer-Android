package com.mexxz.enhancer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mexxz.enhancer.core.model.StudioTemplatePreset
import com.mexxz.enhancer.feature.auth.AuthScreen
import com.mexxz.enhancer.feature.editor.EditorScreen
import com.mexxz.enhancer.feature.editor.StudioViewModel
import com.mexxz.enhancer.feature.export.ExportScreen
import com.mexxz.enhancer.feature.home.HomeQuickTool
import com.mexxz.enhancer.feature.home.HomeScreen
import com.mexxz.enhancer.feature.settings.SettingsScreen
import com.mexxz.enhancer.feature.subscription.PaywallScreen
import com.mexxz.enhancer.ui.components.StudioUpdateDialog
import com.mexxz.enhancer.ui.theme.MexxzBg
import com.mexxz.enhancer.ui.theme.MexxzEnhancerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val vm: StudioViewModel by viewModels()
    private var pendingNavigateToEditor by mutableStateOf(false)
    private var pendingInitialTab by mutableIntStateOf(0)
    private var pendingTemplate: StudioTemplatePreset? = null

    private val photoVideoPicker = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val tpl = pendingTemplate
        pendingTemplate = null
        if (uri != null) {
            vm.importMedia(uri, initialTemplate = tpl) {
                pendingNavigateToEditor = true
            }
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ -> }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            perms += Manifest.permission.READ_MEDIA_VIDEO
            perms += Manifest.permission.READ_MEDIA_IMAGES
            perms += Manifest.permission.POST_NOTIFICATIONS
        } else {
            perms += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(perms.toTypedArray())

        dispatchIncomingIntent(intent)

        setContent {
            MexxzEnhancerTheme {
                val navController = rememberNavController()
                val drafts by vm.drafts.collectAsState()
                val entitlement by vm.entitlement.collectAsState()
                val gpu by vm.gpuCaps.collectAsState()
                val activeMedia by vm.activeMedia.collectAsState()
                val updateState by vm.updateState.collectAsState()
                val authState by vm.authState.collectAsState()
                val avatarBmp by vm.avatarBitmap.collectAsState()

                if (pendingNavigateToEditor) {
                    pendingNavigateToEditor = false
                    navController.navigate("editor") {
                        launchSingleTop = true
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MexxzBg)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                drafts = drafts,
                                isPro = entitlement.isPro,
                                authSession = authState.session,
                                avatarBitmap = avatarBmp,
                                socLabel = gpu?.socModel ?: "Adreno GLES3",
                                hasActiveEditorSession = activeMedia != null,
                                onPickMedia = { quickTool ->
                                    pendingTemplate = null
                                    pendingInitialTab = when (quickTool) {
                                        HomeQuickTool.PRO_FILTERS -> 2
                                        HomeQuickTool.PORTRAIT_RETOUCH, HomeQuickTool.BG_BLUR -> 4
                                        HomeQuickTool.AUDIO_POLISH -> 5
                                        else -> 0
                                    }
                                    val reqType = when (quickTool) {
                                        HomeQuickTool.PHOTO_ENHANCE,
                                        HomeQuickTool.PORTRAIT_RETOUCH,
                                        HomeQuickTool.BG_BLUR -> ActivityResultContracts.PickVisualMedia.ImageOnly
                                        HomeQuickTool.AI_VIDEO,
                                        HomeQuickTool.AUDIO_POLISH -> ActivityResultContracts.PickVisualMedia.VideoOnly
                                        else -> ActivityResultContracts.PickVisualMedia.ImageAndVideo
                                    }
                                    photoVideoPicker.launch(PickVisualMediaRequest(reqType))
                                },
                                onPickTemplate = { template ->
                                    pendingTemplate = template
                                    pendingInitialTab = 2
                                    photoVideoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
                                },
                                onResumeActive = { navController.navigate("editor") },
                                onOpenDraft = { draft ->
                                    vm.openDraft(draft) {
                                        navController.navigate("editor")
                                    }
                                },
                                onDuplicateDraft = { vm.duplicateDraft(it) },
                                onDeleteDraft = { vm.deleteDraft(it.id) },
                                onOpenPaywall = { navController.navigate("paywall") },
                                onOpenAuth = { navController.navigate("auth") },
                                onOpenSettings = { navController.navigate("settings") }
                            )
                        }

                        composable("auth") {
                            AuthScreen(
                                vm = vm,
                                onClose = { navController.popBackStack() }
                            )
                        }

                        composable("editor") {
                            EditorScreen(
                                vm = vm,
                                initialTabIndex = pendingInitialTab,
                                onBackHome = { navController.popBackStack("home", inclusive = false) },
                                onOpenExport = { navController.navigate("export") },
                                onOpenPaywall = { navController.navigate("paywall") }
                            )
                        }

                        composable("export") {
                            ExportScreen(
                                vm = vm,
                                onBack = { navController.popBackStack() },
                                onOpenPaywall = { navController.navigate("paywall") }
                            )
                        }

                        composable("paywall") {
                            PaywallScreen(
                                vm = vm,
                                onClose = { navController.popBackStack() },
                                onOpenTerms = { navController.navigate("settings") },
                                onOpenPrivacy = { navController.navigate("settings") }
                            )
                        }

                        composable("settings") {
                            SettingsScreen(
                                vm = vm,
                                onBack = { navController.popBackStack() },
                                onOpenAuth = { navController.navigate("auth") }
                            )
                        }
                    }

                    if (updateState.updateInfo != null) {
                        StudioUpdateDialog(
                            state = updateState,
                            onDismiss = { vm.dismissUpdateDialog() },
                            onUpdateNow = { vm.startUpdateDownload() }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchIncomingIntent(intent)
    }

    private fun dispatchIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_VIEW) {
            val d = intent.data
            if (d != null && vm.handleAuthRedirect(d)) {
                return
            }
        }
        val uri: Uri? = when (intent.action) {
            Intent.ACTION_SEND -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
            Intent.ACTION_VIEW -> {
                val d = intent.data
                val s = d?.scheme.orEmpty()
                if (d != null &&
                    !s.equals("mexxz", ignoreCase = true) &&
                    !s.equals("com.mexxz.enhancer", ignoreCase = true) &&
                    !s.startsWith("com.googleusercontent.apps.", ignoreCase = true)
                ) d else null
            }
            else -> null
        }
        if (uri != null) {
            vm.importMedia(uri) {
                pendingNavigateToEditor = true
            }
        }
    }
}
