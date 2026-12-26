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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talma.inventario.ui.navigation.AppNavGraph
import com.talma.inventario.ui.settings.LocalAppStrings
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

            TalmaInventarioTheme(themeMode = themeMode) {
                val topBarArgb = TalmaColors.topBar.toArgb()
                val navBarArgb = TalmaColors.bottomBar.toArgb()
                LaunchedEffect(topBarArgb, navBarArgb) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(topBarArgb),
                        navigationBarStyle = SystemBarStyle.dark(navBarArgb),
                    )
                }
                CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
                    AppNavGraph()
                }
            }
        }
    }
}
