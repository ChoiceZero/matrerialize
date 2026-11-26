package dev.materialize

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.materialize.color.ColorResolver
import dev.materialize.ui.MainScreen
import dev.materialize.ui.MainViewModel
import dev.materialize.ui.theme.MaterializeTheme

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            val config by viewModel.config.collectAsStateWithLifecycle()
            val context = LocalContext.current
            // A wallpaper change arrives as a configuration change, which refreshes the palettes.
            val configuration = LocalConfiguration.current
            val palettes = remember(
                config.source, config.presetSeed, config.customHue, config.customChroma, configuration,
            ) { ColorResolver.palettes(context, config) }
            val dark = isSystemInDarkTheme()
            MaterializeTheme(palettes, dark) {
                MainScreen(viewModel, palettes, dark)
            }
        }
    }
}
