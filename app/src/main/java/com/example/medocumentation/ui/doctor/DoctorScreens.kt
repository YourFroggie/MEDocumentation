package com.example.medocumentation.ui.doctor

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.medocumentation.ui.viewmodel.MainUiState
import com.example.medocumentation.util.formatDateTime

// Lista udostępnionych badań i wystawionych e-Recept (z filtrami)
@Composable
fun DoctorDocumentsScreen(
    uiState: MainUiState,
    onOpenDocument: (String) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedPatientId by rememberSaveable { mutableStateOf<String?>(null) }
    var selectedType by rememberSaveable { mutableStateOf("Wszystkie") }

    val patientIdsInDocs = uiState.documents.map { it.ownerUserId }.distinct()
    val patientOptions = listOf<String?>(null) + patientIdsInDocs
    val typeOptions = listOf("Wszystkie") + uiState.documents.map { it.documentType }.distinct().sorted()

    val filteredDocs = uiState.documents.filter { doc ->
        val patient = uiState.usersMap[doc.ownerUserId]
        val matchPatient = selectedPatientId == null || doc.ownerUserId == selectedPatientId
        val matchType = selectedType == "Wszystkie" || doc.documentType == selectedType
        val q = searchQuery.trim()
        val matchQuery = q.isBlank() ||
                doc.title.contains(q, ignoreCase = true) ||
                doc.documentType.contains(q, ignoreCase = true) ||
                doc.originalFileName.contains(q, ignoreCase = true) ||
                (patient?.fullName?.contains(q, ignoreCase = true) == true)
        matchPatient && matchType && matchQuery
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            label = { Text("Szukaj (pacjent, tytuł, plik)") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Szukaj") },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Wyczyść")
                    }
                }
            },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SimpleDropdown(
                label = "Pacjent",
                items = patientOptions,
                selectedItem = selectedPatientId,
                itemLabel = { id ->
                    if (id == null) "Wszyscy"
                    else uiState.usersMap[id]?.fullName ?: "Pacjent"
                },
                onItemSelected = { selectedPatientId = it },
                modifier = Modifier.weight(1f)
            )
            SimpleDropdown(
                label = "Rodzaj",
                items = typeOptions,
                selectedItem = selectedType,
                itemLabel = { it },
                onItemSelected = { selectedType = it },
                modifier = Modifier.weight(1f)
            )
        }

        if (selectedPatientId != null || selectedType != "Wszystkie" || searchQuery.isNotBlank()) {
            TextButton(
                onClick = {
                    selectedPatientId = null
                    selectedType = "Wszystkie"
                    searchQuery = ""
                },
                modifier = Modifier.align(Alignment.End)
            ) { Text("Wyczyść filtry") }
        }

        if (filteredDocs.isEmpty()) {
            Text(
                text = "Brak dokumentów spełniających kryteria.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 20.dp)
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredDocs, key = { it.id }) { doc ->
                    val patient = uiState.usersMap[doc.ownerUserId]
                    val extLabel = doc.fileExtension.removePrefix(".").uppercase()
                    val source = if (doc.isDoctorIssued) "Wystawiona e-Recepta" else "Od pacjenta"

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDocument(doc.id) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                AssistChip(
                                    onClick = { onOpenDocument(doc.id) },
                                    label = { Text("🔒 $extLabel") }
                                )
                            }
                            Text(
                                text = "Pacjent: ${patient?.fullName ?: "Nieznany"}",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "${doc.documentType} • $source • ${formatDateTime(doc.uploadDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

// Formularz wystawiania zaszyfrowanej e-Recepty (lustrzany obieg)
@Composable
fun IssuePrescriptionScreen(
    uiState: MainUiState,
    onIssuePrescription: (String, String, String, String) -> Unit
) {
    var selectedPatient by remember(uiState.activePatients) {
        mutableStateOf<AppUser?>(uiState.activePatients.firstOrNull())
    }
    var title by rememberSaveable { mutableStateOf("") }
    var content by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Wystaw zaszyfrowaną e-Receptę",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                SimpleDropdown(
                    label = "Wybierz pacjenta",
                    items = uiState.activePatients,
                    selectedItem = selectedPatient,
                    itemLabel = { "${it.fullName} (${it.email})" },
                    onItemSelected = { selectedPatient = it }
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nazwa / tytuł recepty") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Leki, dawkowanie i zalecenia") },
                    minLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Kod dostępu e-Recepty (dla pacjenta)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Model Zero-Knowledge: aplikacja nie zapisuje kodu recepty. Przekaż go pacjentowi podczas wizyty.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = {
                        val pat = selectedPatient ?: return@Button
                        onIssuePrescription(pat.id, title, content, code)
                        title = ""
                        content = ""
                        code = ""
                    },
                    enabled = selectedPatient != null && !uiState.isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Zaszyfruj i wystaw e-Receptę")
                }
            }
        }
    }
}