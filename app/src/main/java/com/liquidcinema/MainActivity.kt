package com.liquidcinema

import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.liquidcinema.domain.model.AppSettings
import com.liquidcinema.domain.repository.SettingsRepository
import com.liquidcinema.ui.navigation.LiquidCinemaRoot
import com.liquidcinema.ui.theme.LiquidCinemaTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Single-Activity host configured for Edge-to-Edge dark cinema rendering, display cutouts,
 * adaptive WindowSizeClass layouts, and startup/focus clipboard config URL auto-detection.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    private var latestClipboardText by mutableStateOf<String?>(null)

    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
            }
        }

        setContent {
            val settings by settingsRepository.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val windowSizeClass = calculateWindowSizeClass(this)

            LiquidCinemaTheme(
                themeMode = settings.themeMode,
                forceOpaqueFallback = settings.forceOpaqueFallback
            ) {
                LiquidCinemaRoot(
                    widthSizeClass = windowSizeClass.widthSizeClass,
                    themeMode = settings.themeMode,
                    forceOpaqueFallback = settings.forceOpaqueFallback,
                    onThemeModeChange = { mode ->
                        lifecycleScope.launch { settingsRepository.setThemeMode(mode) }
                    },
                    onForceOpaqueFallbackChange = { opaque ->
                        lifecycleScope.launch { settingsRepository.setForceOpaqueFallback(opaque) }
                    },
                    clipboardText = latestClipboardText
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // Android 10+ grants clipboard read access once the window gains focus.
        if (hasFocus) {
            readClipboardSafely()
        }
    }

    private fun readClipboardSafely() {
        runCatching {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
            val clip = cm.primaryClip ?: return
            if (clip.itemCount > 0) {
                val text = clip.getItemAt(0).coerceToText(this)?.toString()?.trim()
                if (!text.isNullOrBlank()) {
                    latestClipboardText = text
                }
            }
        }
    }
}
