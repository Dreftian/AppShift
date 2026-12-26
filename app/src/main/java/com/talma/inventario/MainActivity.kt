package com.talma.inventario

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talma.inventario.ui.navigation.AppNavGraph
import com.talma.inventario.ui.settings.DisplaySettings
import com.talma.inventario.ui.settings.LocalAppStrings
import com.talma.inventario.ui.settings.LocalDisplaySettings
import com.talma.inventario.ui.settings.stringsFor
import com.talma.inventario.ui.theme.TalmaColors
import com.talma.inventario.ui.theme.TalmaIndigo
import com.talma.inventario.ui.theme.TalmaInventarioTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val initialIndigo = TalmaIndigo.toArgb()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(initialIndigo),
            navigationBarStyle = SystemBarStyle.dark(initialIndigo),
        )
        val preferences = (application as TalmaApp).preferences
        setContent {
            val language by preferences.language.collectAsStateWithLifecycle()
            val themeMode by preferences.themeMode.collectAsStateWithLifecycle()
            val fontScale by preferences.fontScale.collectAsStateWithLifecycle()
            val uiScale by preferences.uiScale.collectAsStateWithLifecycle()
            val listColumns by preferences.listColumns.collectAsStateWithLifecycle()
            val compactDensity by preferences.compactDensity.collectAsStateWithLifecycle()

            val displaySettings = DisplaySettings(
                fontScale = fontScale,
                uiScale = uiScale,
                listColumns = listColumns,
                compactDensity = compactDensity,
            )
            val baseDensity = LocalDensity.current
            val scaledDensity = Density(
                density = baseDensity.density * uiScale,
                fontScale = baseDensity.fontScale * fontScale,
            )

            TalmaInventarioTheme(themeMode = themeMode) {
                val topBarArgb = TalmaColors.topBar.toArgb()
                val navBarArgb = TalmaColors.bottomBar.toArgb()
                LaunchedEffect(topBarArgb, navBarArgb) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(topBarArgb),
                        navigationBarStyle = SystemBarStyle.dark(navBarArgb),
                    )
                }
                CompositionLocalProvider(
                    LocalDensity provides scaledDensity,
                    LocalDisplaySettings provides displaySettings,
                    LocalAppStrings provides stringsFor(language),
                ) {
                    AppNavGraph()
                }
            }
        }
    }
}
