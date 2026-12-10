package com.lingua.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lingua.ai.ui.localization.AppStrings
import com.lingua.ai.ui.localization.LocalAppStrings
import com.lingua.ai.ui.screens.HomeScreen
import com.lingua.ai.ui.theme.LinguaTheme
import com.lingua.ai.ui.viewmodel.LinguaViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: LinguaViewModel = hiltViewModel()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val strings = AppStrings.forCode(settings.uiLanguage)
            val layoutDir = if (settings.uiLanguage == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr

            LinguaTheme(darkTheme = settings.isDarkTheme) {
                CompositionLocalProvider(
                    LocalAppStrings provides strings,
                    LocalLayoutDirection provides layoutDir
                ) {
                    HomeScreen(viewModel = viewModel)
                }
            }
        }
    }
}