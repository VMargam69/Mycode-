package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.patchforge.theme.CodeForgeThemePresets
import com.example.patchforge.ui.PatchForgeIdeScreen
import com.example.patchforge.ui.state.PatchForgeViewModel
import com.example.ui.theme.PatchForgeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            val vm: PatchForgeViewModel = viewModel()
            val uiState by vm.uiState.collectAsStateWithLifecycle()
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
                PatchForgeIdeScreen(viewModel = vm)
            }
        }
    }
}
