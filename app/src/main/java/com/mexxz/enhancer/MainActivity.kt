package com.mexxz.enhancer

import android.Manifest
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
            vm.addVideos(uris)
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
}
