package app.hani.music

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import app.hani.music.ui.LocalMusicApp
import app.hani.music.ui.theme.LocalMusicTheme
import app.hani.music.ui.theme.MusicPalette

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val appearance = getSharedPreferences("appearance", MODE_PRIVATE)
        setContent {
            var selectedPalette by remember {
                val savedPalette = appearance.getString(ThemePaletteKey, null)
                mutableStateOf(MusicPalette.entries.firstOrNull { it.name == savedPalette })
            }
            val systemDark = isSystemInDarkTheme()
            val palette = selectedPalette ?: MusicPalette.forSystem(systemDark)
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !palette.isDark
                    isAppearanceLightNavigationBars = !palette.isDark
                }
            }

            LocalMusicTheme(palette) {
                LocalMusicApp(
                    selectedPalette = selectedPalette,
                    onSelectPalette = { selection ->
                        selectedPalette = selection
                        appearance.edit().putString(ThemePaletteKey, selection?.name).apply()
                    }
                )
            }
        }
    }

    private companion object {
        const val ThemePaletteKey = "theme_palette"
    }
}
