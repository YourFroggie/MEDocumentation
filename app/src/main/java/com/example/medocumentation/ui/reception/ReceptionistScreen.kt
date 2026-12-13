package com.example.medocumentation.ui.reception

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.medocumentation.data.model.Appointment
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.ui.components.SimpleDropdown
import com.example.medocumentation.ui.theme.DangerRed
import com.example.medocumentation.ui.theme.SuccessGreen
import com.example.medocumentation.ui.theme.WarningAmber
import com.example.medocumentation.ui.viewmodel.MainUiState
import com.example.medocumentation.ui.visits.buildTimestamp
import com.example.medocumentation.ui.visits.buildUpcomingDays
import com.example.medocumentation.util.formatDateTime

private val RECEPTION_HOURS = listOf(8, 9, 10, 11, 12, 13, 14, 15, 16, 17)

@Composable
fun ReceptionistScreen(
    uiState: MainUiState,
    onApprove: (String) -> Unit,
    onProposeNewTime: (String, Long, String) -> Unit,
    onCancel: (String) -> Unit
) {
    var proposingVisit by remember { mutableStateOf<Appointment?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Panel Recepcji — ochrona RODO",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Recepcja zarządza wyłącznie terminarzem wizyt i rozwiązuje kolizje godzin. Brak dostępu do badań, e-Recept i medycznego powodu wizyty.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }

        if (uiState.appointments.isEmpty()) {
            item {
                Text(
                    text = "Brak wizyt w kolejce.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(uiState.appointments, key = { it.id }) { visit ->
                val patient = uiState.usersMap[visit.patientId]
                val doctor = uiState.usersMap[visit.doctorId]
                val hasConflict = visit.id in uiState.conflictAppointmentIds
                val isFinal = visit.status == AppointmentStatus.COMPLETED ||
                        visit.status == AppointmentStatus.CANCELLED

                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = patient?.fullName ?: "Pacjent",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (hasConflict) {
                                Text(
                                    text = "⚠ KOLIZJA",
                                    color = DangerRed,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            } else if (visit.status == AppointmentStatus.PENDING) {
                                Text(
                                    text = "✓ Wolny",
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        }

                        Text(
                            text = "Lekarz: ${doctor?.fullName ?: "Nieznany"}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Zgłoszony termin: ${formatDateTime(visit.appointmentDate)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "Cel: ${visit.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Status: ${visit.status.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = when (visit.status) {
                                AppointmentStatus.SCHEDULED -> SuccessGreen
                                AppointmentStatus.CANCELLED -> DangerRed
                                AppointmentStatus.RESCHEDULE_PROPOSED -> WarningAmber
                                else -> MaterialTheme.colorScheme.primary
                            }
                        )

                        if (visit.proposedDate != null) {
                            Text(
                                text = "Zaproponowano: ${formatDateTime(visit.proposedDate)}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }

                        if (!isFinal) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (visit.status != AppointmentStatus.SCHEDULED) {
                                    Button(
                                        onClick = { onApprove(visit.id) },
                                        enabled = !hasConflict && !uiState.isBusy,
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Zatwierdź") }
                                }
                                OutlinedButton(
                                    onClick = { proposingVisit = visit },
                                    modifier = Modifier.weight(1f)
                                ) { Text("Inny termin") }
                            }

                            TextButton(
                                onClick = { onCancel(visit.id) },
                                colors = ButtonDefaults.textButtonColors(contentColor = DangerRed)
                            ) { Text("Odwołaj wizytę") }
                        }
                    }
                }
            }
        }
    }

    proposingVisit?.let { visit ->
        ProposeTimeDialog(
            onDismiss = { proposingVisit = null },
            onConfirm = { newTimestamp, comment ->
                onProposeNewTime(visit.id, newTimestamp, comment)
                proposingVisit = null
            }
        )
    }
}

@Composable
private fun ProposeTimeDialog(
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    val dayOptions = remember { buildUpcomingDays() }
    var selectedDay by remember { mutableIntStateOf(1) }
    var selectedHour by remember { mutableIntStateOf(11) }
    var comment by remember { mutableStateOf("Wybrana godzina jest zajęta — proponujemy inny termin.") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Zaproponuj nowy termin") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SimpleDropdown(
                    label = "Nowa data",
                    items = dayOptions,
                    selectedItem = dayOptions.firstOrNull { it.first == selectedDay },
                    itemLabel = { it.second },
                    onItemSelected = { selectedDay = it.first }
                )
                SimpleDropdown(
                    label = "Nowa godzina",
                    items = RECEPTION_HOURS,
                    selectedItem = selectedHour,
                    itemLabel = { "%02d:00".format(it) },
                    onItemSelected = { selectedHour = it }
                )
                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    label = { Text("Komentarz dla pacjenta") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(buildTimestamp(selectedDay, selectedHour), comment) }
            ) { Text("Wyślij propozycję") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}