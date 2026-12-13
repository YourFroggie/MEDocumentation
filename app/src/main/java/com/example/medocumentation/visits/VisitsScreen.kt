package com.example.medocumentation.ui.visits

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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.medocumentation.data.model.AppUser
import com.example.medocumentation.data.model.AppointmentStatus
import com.example.medocumentation.data.model.UserRole
import com.example.medocumentation.ui.components.SimpleDropdown
import com.example.medocumentation.ui.theme.DangerRed
import com.example.medocumentation.ui.theme.SuccessGreen
import com.example.medocumentation.ui.theme.WarningAmber
import com.example.medocumentation.ui.viewmodel.MainUiState
import com.example.medocumentation.util.formatDateTime
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

private val VISIT_HOURS = listOf(8, 9, 10, 11, 12, 13, 14, 15, 16, 17)

// Generuje najbliższe 14 dni do wyboru
fun buildUpcomingDays(): List<Pair<Int, String>> {
    val sdf = SimpleDateFormat("dd.MM.yyyy (EEE)", Locale.getDefault())
    return (1..14).map { offset ->
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, offset) }
        offset to sdf.format(cal.time)
    }
}

fun buildTimestamp(dayOffset: Int, hour: Int): Long {
    return Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, dayOffset)
        set(Calendar.HOUR_OF_DAY, hour)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

@Composable
fun VisitsScreen(
    uiState: MainUiState,
    onRequestVisit: (String, Long, String) -> Unit,
    onRespondProposal: (String, Boolean) -> Unit,
    onUpdateStatus: (String, AppointmentStatus) -> Unit
) {
    val isPatient = uiState.currentUser?.role == UserRole.PATIENT
    val isDoctor = uiState.currentUser?.role == UserRole.DOCTOR

    val dayOptions = remember { buildUpcomingDays() }
    var selectedDoctor by remember(uiState.activeDoctors) {
        mutableStateOf<AppUser?>(uiState.activeDoctors.firstOrNull())
    }
    var selectedDayOffset by rememberSaveable { mutableIntStateOf(1) }
    var selectedHour by rememberSaveable { mutableIntStateOf(10) }
    var notes by rememberSaveable { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Formularz zgłaszania wizyty (tylko Pacjent)
        if (isPatient) {
            item {
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Zgłoś prośbę o wizytę",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Recepcja potwierdzi termin. Cel medyczny jest widoczny tylko dla lekarza (RODO).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        SimpleDropdown(
                            label = "Lekarz",
                            items = uiState.activeDoctors,
                            selectedItem = selectedDoctor,
                            itemLabel = { "${it.fullName} (PWZ: ${it.pwzNumber ?: "brak"})" },
                            onItemSelected = { selectedDoctor = it }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            SimpleDropdown(
                                label = "Data",
                                items = dayOptions,
                                selectedItem = dayOptions.firstOrNull { it.first == selectedDayOffset },
                                itemLabel = { it.second },
                                onItemSelected = { selectedDayOffset = it.first },
                                modifier = Modifier.weight(1.3f)
                            )
                            SimpleDropdown(
                                label = "Godzina",
                                items = VISIT_HOURS,
                                selectedItem = selectedHour,
                                itemLabel = { "%02d:00".format(it) },
                                onItemSelected = { selectedHour = it },
                                modifier = Modifier.weight(0.7f)
                            )
                        }

                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("Cel medyczny (tylko dla lekarza)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                val doc = selectedDoctor ?: return@Button
                                val ts = buildTimestamp(selectedDayOffset, selectedHour)
                                onRequestVisit(doc.id, ts, notes)
                                notes = ""
                            },
                            enabled = selectedDoctor != null && !uiState.isBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Wyślij zgłoszenie do recepcji") }
                    }
                }
            }
        }

        item {
            Text(
                text = if (isPatient) "Twoje wizyty i propozycje recepcji" else "Harmonogram Twoich wizyt",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (uiState.appointments.isEmpty()) {
            item {
                Text(
                    text = "Brak zarejestrowanych wizyt.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            items(uiState.appointments, key = { it.id }) { visit ->
                val otherId = if (isPatient) visit.doctorId else visit.patientId
                val otherUser = uiState.usersMap[otherId]
                val statusColor = when (visit.status) {
                    AppointmentStatus.SCHEDULED -> SuccessGreen
                    AppointmentStatus.CANCELLED -> DangerRed
                    AppointmentStatus.RESCHEDULE_PROPOSED -> WarningAmber
                    else -> MaterialTheme.colorScheme.primary
                }

                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = otherUser?.fullName ?: "Konto usunięte",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Termin: ${formatDateTime(visit.appointmentDate)}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Text(
                            text = "Cel: ${visit.notes}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Status: ${visit.status.label}",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusColor,
                            fontWeight = FontWeight.SemiBold
                        )

                        // Propozycja nowego terminu od recepcji
                        if (visit.status == AppointmentStatus.RESCHEDULE_PROPOSED && visit.proposedDate != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = "Propozycja recepcji: ${formatDateTime(visit.proposedDate)}",
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    visit.receptionistComment?.let { comment ->
                                        Text(comment, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }

                        // Przyciski akcji wg roli i statusu
                        val isFinal = visit.status == AppointmentStatus.COMPLETED ||
                                visit.status == AppointmentStatus.CANCELLED

                        if (isPatient && !isFinal) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (visit.status == AppointmentStatus.RESCHEDULE_PROPOSED) {
                                    Button(
                                        onClick = { onRespondProposal(visit.id, true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Akceptuj") }
                                }
                                OutlinedButton(
                                    onClick = { onUpdateStatus(visit.id, AppointmentStatus.CANCELLED) },
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                    modifier = Modifier.weight(1f)
                                ) { Text("Odwołaj") }
                            }
                        } else if (isDoctor && !isFinal) {
                            if (visit.status == AppointmentStatus.SCHEDULED) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { onUpdateStatus(visit.id, AppointmentStatus.COMPLETED) },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Zakończ") }
                                    OutlinedButton(
                                        onClick = { onUpdateStatus(visit.id, AppointmentStatus.CANCELLED) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                                        modifier = Modifier.weight(1f)
                                    ) { Text("Odwołaj") }
                                }
                            } else {
                                Text(
                                    text = "Oczekuje na obsługę przez recepcję — lekarz nie może zmienić statusu.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}