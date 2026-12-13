package com.example.medocumentation.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.medocumentation.ui.viewmodel.MainUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    uiState: MainUiState,
    onDarkModeChange: (Boolean) -> Unit,
    onBiometricChange: (Boolean) -> Unit,
    onDefaultShareDaysChange: (Int) -> Unit,
    onBack: () -> Unit
) {
    var daysInput by remember(uiState.settings.defaultShareDays) {
        mutableStateOf(uiState.settings.defaultShareDays.toString())
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Ustawienia aplikacji") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Wróć")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Motyw ciemny", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Zapisywany lokalnie w DataStore",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.settings.darkMode,
                            onCheckedChange = onDarkModeChange
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Logowanie biometryczne", fontWeight = FontWeight.SemiBold)
                            Text(
                                "Szybkie logowanie odciskiem palca na bieżące konto",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.settings.biometricEnabled,
                            onCheckedChange = onBiometricChange
                        )
                    }

                    OutlinedTextField(
                        value = daysInput,
                        onValueChange = { raw ->
                            val clean = raw.filter { it.isDigit() }
                            daysInput = clean
                            clean.toIntOrNull()?.let { if (it in 1..365) onDefaultShareDaysChange(it) }
                        },
                        label = { Text("Domyślny czas udostępniania (dni)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("O aplikacji MEDocumentation", fontWeight = FontWeight.Bold)
                    Text("Architektura: MVVM + Jetpack Compose (Material 3)", style = MaterialTheme.typography.bodySmall)
                    Text("Baza danych: SQLite3 + zaszyfrowany sejf plików", style = MaterialTheme.typography.bodySmall)
                    Text("Kryptografia: Argon2id + AES-256-GCM (Zero-Knowledge)", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}