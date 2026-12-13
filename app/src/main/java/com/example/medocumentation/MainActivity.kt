package com.example.medocumentation

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.medocumentation.ui.navigation.MedAppRoot
import com.example.medocumentation.ui.theme.MEDocumentationTheme
import com.example.medocumentation.ui.viewmodel.MainViewModel

// FragmentActivity wymagane dla BiometricPrompt
class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: MainViewModel = viewModel()
            val uiState by viewModel.uiState.collectAsState()
            MEDocumentationTheme(darkTheme = uiState.settings.darkMode) {
                MedAppRoot(viewModel = viewModel)
            }
        }
    }
}