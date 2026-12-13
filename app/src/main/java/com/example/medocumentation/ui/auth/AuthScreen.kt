package com.example.medocumentation.ui.auth

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.medocumentation.ui.viewmodel.MainUiState
import com.example.medocumentation.util.BiometricHelper

@Composable
fun AuthScreen(
    uiState: MainUiState,
    onLogin: (String, String) -> Unit,
    onBiometricLogin: () -> Unit,
    onRegisterPatient: (String, String, String, String, () -> Unit) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    var loginEmail by rememberSaveable { mutableStateOf("") }
    var loginPassword by rememberSaveable { mutableStateOf("") }

    var regName by rememberSaveable { mutableStateOf("") }
    var regEmail by rememberSaveable { mutableStateOf("") }
    var regPass by rememberSaveable { mutableStateOf("") }
    var regPassConfirm by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Baner tytułowy
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(
                        listOf(Color(0xFF4766D9), Color(0xFF7E6CD9), Color(0xFFB384E6))
                    ),
                    shape = RoundedCornerShape(18.dp)
                )
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Lock,
                    contentDescription = "Ikona szyfrowanego sejfu",
                    tint = Color.White
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "MEDocumentation",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Argon2id + AES-256-GCM • SQLite3",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFEDE9FE)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Zaloguj się") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Rejestracja") }
                    )
                }

                Spacer(Modifier.height(16.dp))

                if (selectedTab == 0) {
                    OutlinedTextField(
                        value = loginEmail,
                        onValueChange = { loginEmail = it },
                        label = { Text("Adres e-mail") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = loginPassword,
                        onValueChange = { loginPassword = it },
                        label = { Text("Hasło") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(16.dp))

                    Button(
                        onClick = { onLogin(loginEmail, loginPassword) },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (uiState.isBusy) "Logowanie..." else "Zaloguj się")
                    }

                    // Logowanie biometryczne, jeśli włączone w ustawieniach
                    if (uiState.settings.biometricEnabled && uiState.biometricUserId != null) {
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                BiometricHelper.authenticate(
                                    context = context,
                                    onSuccess = onBiometricLogin,
                                    onError = onShowMessage
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = "Odcisk palca"
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Zaloguj biometrycznie")
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "Szybkie konta testowe (4 poziomy dostępu):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                loginEmail = "pacjent@med.pl"
                                loginPassword = "Pacjent123!"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Pacjent") }

                        FilledTonalButton(
                            onClick = {
                                loginEmail = "lekarz@med.pl"
                                loginPassword = "Lekarz123!"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Lekarz") }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                loginEmail = "recepcja@med.pl"
                                loginPassword = "Recepcja123!"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Recepcja") }

                        FilledTonalButton(
                            onClick = {
                                loginEmail = "admin@med.pl"
                                loginPassword = "Admin123!"
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("Admin") }
                    }
                } else {
                    Text(
                        text = "Rejestracja dotyczy wyłącznie pacjentów. Konta personelu zakłada Administrator.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = regName,
                        onValueChange = { regName = it },
                        label = { Text("Imię i nazwisko") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = regEmail,
                        onValueChange = { regEmail = it },
                        label = { Text("Adres e-mail") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = regPass,
                        onValueChange = { regPass = it },
                        label = { Text("Hasło (min. 6 znaków i cyfra)") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = regPassConfirm,
                        onValueChange = { regPassConfirm = it },
                        label = { Text("Powtórz hasło") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = {
                            onRegisterPatient(regName, regEmail, regPass, regPassConfirm) {
                                loginEmail = regEmail
                                regName = ""
                                regEmail = ""
                                regPass = ""
                                regPassConfirm = ""
                                selectedTab = 0
                            }
                        },
                        enabled = !uiState.isBusy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Utwórz konto pacjenta")
                    }
                }
            }
        }
    }
}