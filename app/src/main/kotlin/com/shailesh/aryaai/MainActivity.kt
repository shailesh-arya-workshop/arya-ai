package com.shailesh.aryaai

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import com.shailesh.aryaai.ui.AryaAppRoot

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        // Refresh device snapshot / UI reactively; never force denied optional permissions
        (application as AryaApplication).coordinator.refreshDeviceSnapshot()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Force crisp light/white status & navigation bar icons on obsidian dark HUD
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val initialPerms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        permissionLauncher.launch(initialPerms.toTypedArray())

        val coordinator = (application as AryaApplication).coordinator
        if (intent?.getBooleanExtra("open_live_voice", false) == true) {
            coordinator.openLiveVoice()
        }
        setContent {
            AryaAppRoot(coordinator = coordinator)
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        if (intent.getBooleanExtra("open_live_voice", false)) {
            (application as AryaApplication).coordinator.openLiveVoice()
        }
    }

    override fun onResume() {
        super.onResume()
        FloatingOrbService.setVisible(false) // Never cover ARYA's own UI with the bubble
    }

    override fun onPause() {
        FloatingOrbService.setVisible(true)
        super.onPause()
    }
}
