package com.example.medocumentation.ui.admin

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.medocumentation.data.model.AppUser
import com.example.medocumentation.ui.components.SimpleDropdown
import com.example.medocumentation.ui.theme.DangerRed
import com.example.medocumentation.ui.theme.SuccessGreen
import com.example.medocumentation.ui.viewmodel.MainUiState

@Composable
fun AdminScreen(
    uiState: MainUiState,
    onAddStaff: (Boolean, String, String, String, String) -> Unit,
    onToggleActive: (String, Boolean) -> Unit,
    onDeleteUser: (String) -> Unit
) {
    var showAddStaffDialog by rememberSaveable { mutableStateOf(false) }
    var deletingUser by remember { mutableStateOf<AppUser?>(null) }

    val stats = uiState.adminStats
    val currentAdminId = uiState.currentUser?.id

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 4 zanonimizowane liczniki systemowe
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard("Pacjenci", "${stats?.patientCount ?: 0}", Modifier.weight(1f))
                    StatCard(
                        "Lekarze / Rec.",
                        "${stats?.doctorCount ?: 0} / ${stats?.receptionistCount ?: 0}",
                        Modifier.weight(1f)
                    )
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatCard("Pliki .enc", "${stats?.documentCount ?: 0}", Modifier.weight(1f))
                    StatCard("Aktywne wizyty", "${stats?.activeAppointmentCount ?: 0}", Modifier.weight(1f))
                }
            }

            // Notatka prawna RODO
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Ograniczona widoczność (RODO — art. 5 ust. 1 lit. c i art. 9)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Administrator techniczny zarządza wyłącznie kontami i weryfikacją numerów PWZ. Celowo brak wglądu w szczegóły wizyt, e-Recepty, badania (AES-256-GCM) i dane wrażliwe pacjentów (PESEL).",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            item {
                Text(
                    text = "Konta użytkowników",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            items(uiState.adminUsers, key = { it.id }) { user ->
                val isSelf = user.id == currentAdminId
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(user.fullName, fontWeight = FontWeight.Bold)
                            Text(
                                text = if (user.isActive) "Aktywne" else "Zablokowane",
                                color = if (user.isActive) SuccessGreen else DangerRed,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(user.email, style = MaterialTheme.typography.bodySmall)
                        val pwzPart = user.pwzNumber?.let { " • PWZ: $it" } ?: ""
                        Text(
                            text = "Rola: ${user.role.label}$pwzPart",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!isSelf) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = { onToggleActive(user.id, user.isActive) }
                                ) {
                                    Text(if (user.isActive) "Zablokuj" else "Odblokuj")
                                }
                                IconButton(onClick = { deletingUser = user }) {
                                    Icon(
                                        imageVector = Icons.Default.Delete,
                                        contentDescription = "Usuń konto",
                                        tint = DangerRed
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddStaffDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.PersonAdd, contentDescription = "Dodaj personel")
        }
    }

    if (showAddStaffDialog) {
        AddStaffDialog(
            onDismiss = { showAddStaffDialog = false },
            onCreate = { isDoctor, name, email, pass, pwz ->
                onAddStaff(isDoctor, name, email, pass, pwz)
                showAddStaffDialog = false
            }
        )
    }

    deletingUser?.let { user ->
        AlertDialog(
            onDismissRequest = { deletingUser = null },
            title = { Text("Usuń konto") },
            text = { Text("Czy trwale usunąć konto ${user.fullName} wraz z powiązanymi plikami i wizytami?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteUser(user.id)
                        deletingUser = null
                    }
                ) { Text("Usuń", color = DangerRed) }
            },
            dismissButton = {
                TextButton(onClick = { deletingUser = null }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(modifier = modifier, shape = RoundedCornerShape(14.dp)) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun AddStaffDialog(
    onDismiss: () -> Unit,
    onCreate: (Boolean, String, String, String, String) -> Unit
) {
    val roles = listOf("Lekarz", "Recepcjonista")
    var selectedRole by remember { mutableStateOf("Lekarz") }
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var pwz by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dodaj konto personelu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SimpleDropdown(
                    label = "Rola",
                    items = roles,
                    selectedItem = selectedRole,
                    itemLabel = { it },
                    onItemSelected = { selectedRole = it }
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Imię i nazwisko") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Adres e-mail") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedRole == "Lekarz") {
                    OutlinedTextField(
                        value = pwz,
                        onValueChange = { pwz = it.filter { ch -> ch.isDigit() }.take(7) },
                        label = { Text("Numer PWZ (7 cyfr)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Hasło startowe (min. 6 znaków + cyfra)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(selectedRole == "Lekarz", name, email, password, pwz) }
            ) { Text("Utwórz") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}