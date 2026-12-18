package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.patchforge.ui.PatchForgeIdeScreen
import com.example.patchforge.ui.state.PatchForgeViewModel
import com.example.ui.theme.PatchForgeTheme

class MainActivity : ComponentActivity() {

    private val ideViewModel: PatchForgeViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (savedInstanceState == null) {
            dispatchExternalOpenIntentIfPresent(intent)
        }
        setContent {
            val uiState by ideViewModel.uiState.collectAsStateWithLifecycle()
            val preset = CodeForgeThemePresets.findById(uiState.ideSettings.appThemeId)
            LaunchedEffect(preset.isDark) {
                if (!preset.isDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                }
            }
            PatchForgeTheme(appThemeId = uiState.ideSettings.appThemeId) {
                PatchForgeIdeScreen(viewModel = ideViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        dispatchExternalOpenIntentIfPresent(intent)
    }

    private fun dispatchExternalOpenIntentIfPresent(incoming: Intent?) {
        val action = incoming?.action ?: return
        if (action == Intent.ACTION_VIEW || action == Intent.ACTION_EDIT || action == Intent.ACTION_SEND) {
            ideViewModel.handleExternalOpenIntent(incoming)
        }
    }
}
