package com.mexxz.enhancer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import com.mexxz.enhancer.ui.MainScreen
import com.mexxz.enhancer.ui.MainViewModel
import com.mexxz.enhancer.ui.theme.MexxzEnhancerTheme

class MainActivity : ComponentActivity() {

    private val vm: MainViewModel by viewModels()

    private val pickVideosLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            vm.addVideos(uris, openEditor = true)
        }
    }

    private val pickOnnxLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            vm.importOnnxModel(uri)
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
            perms += Manifest.permission.POST_NOTIFICATIONS
        } else {
            perms += Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(perms.toTypedArray())

        dispatchIncomingIntent(intent)

        setContent {
            MexxzEnhancerTheme {
                MainScreen(
                    vm = vm,
                    onPickVideos = { pickVideosLauncher.launch(arrayOf("video/*")) },
                    onPickOnnxModel = { pickOnnxLauncher.launch(arrayOf("*/*")) }
                )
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
        val uris = mutableListOf<Uri>()
        var deepLinkHost: String? = null

        when (intent.action) {
            Intent.ACTION_SEND -> {
                val stream = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (stream != null) uris += stream
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val list = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!list.isNullOrEmpty()) uris += list
            }
            Intent.ACTION_VIEW -> {
                val data = intent.data
                if (data != null) {
                    if (data.scheme.equals("mexxz", ignoreCase = true)) {
                        deepLinkHost = data.host
                    } else {
                        uris += data
                    }
                }
            }
        }

        if (uris.isNotEmpty() || deepLinkHost != null) {
            vm.handleIncomingIntent(uris, deepLinkHost)
        }
    }
}
