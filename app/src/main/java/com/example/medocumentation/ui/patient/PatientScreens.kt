package com.example.medocumentation.ui.patient

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.medocumentation.data.model.AppUser
import com.example.medocumentation.data.model.MedicalDocument
import com.example.medocumentation.ui.components.SimpleDropdown
import com.example.medocumentation.ui.theme.DangerRed
import com.example.medocumentation.ui.theme.SuccessGreen
import com.example.medocumentation.ui.viewmodel.MainUiState
import com.example.medocumentation.util.FileShareHelper
import com.example.medocumentation.util.formatDateTime
import java.io.File

private val DOC_TYPES = listOf(
    "Dokumentacja medyczna",
    "Wyniki badań (Morfologia)",
    "Skan / PDF badania",
    "Wypis ze szpitala"
)

// Ekran 1: Lista zaszyfrowanych dokumentów i e-Recept pacjenta (CRUD)
@Composable
fun PatientDocumentsScreen(
    uiState: MainUiState,
    onOpenDocument: (String) -> Unit,
    onAddTextDoc: (String, String, String, String) -> Unit,
    onAddBinaryDoc: (String, String, String, ByteArray, String) -> Unit,
    onUpdateDoc: (String, String, String) -> Unit,
    onDeleteDoc: (String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingDoc by remember { mutableStateOf<MedicalDocument?>(null) }
    var deletingDoc by remember { mutableStateOf<MedicalDocument?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (uiState.documents.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Brak dokumentów w sejfie.\nKliknij +, aby zaszyfrować notatkę, plik lub skan z aparatu.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(uiState.documents, key = { it.id }) { doc ->
                    val issuer = doc.issuedByDoctorId?.let { uiState.usersMap[it]?.fullName }
                    val sourceLabel = if (issuer != null) "Lekarz: $issuer" else "Własny dokument"
                    val extLabel = doc.fileExtension.removePrefix(".").uppercase()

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
                                text = "${doc.documentType} • $sourceLabel",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatDateTime(doc.uploadDate),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (!doc.isDoctorIssued) {
                                    Row {
                                        IconButton(onClick = { editingDoc = doc }) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Edytuj dokument"
                                            )
                                        }
                                        IconButton(onClick = { deletingDoc = doc }) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Usuń dokument",
                                                tint = DangerRed
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Dodaj dokument")
        }
    }

    if (showAddDialog) {
        AddDocumentDialog(
            onDismiss = { showAddDialog = false },
            onSaveText = { title, type, content, pass ->
                onAddTextDoc(title, type, content, pass)
                showAddDialog = false
            },
            onSaveBinary = { title, type, fileName, bytes, pass ->
                onAddBinaryDoc(title, type, fileName, bytes, pass)
                showAddDialog = false
            },
            onShowMessage = onShowMessage
        )
    }

    editingDoc?.let { doc ->
        EditDocumentDialog(
            doc = doc,
            onDismiss = { editingDoc = null },
            onSave = { newTitle, newType ->
                onUpdateDoc(doc.id, newTitle, newType)
                editingDoc = null
            }
        )
    }

    deletingDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { deletingDoc = null },
            title = { Text("Usuń dokument") },
            text = { Text("Czy trwale usunąć zaszyfrowany plik „${doc.title}” z sejfu?") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDoc(doc.id)
                        deletingDoc = null
                    }
                ) { Text("Usuń", color = DangerRed) }
            },
            dismissButton = {
                TextButton(onClick = { deletingDoc = null }) { Text("Anuluj") }
            }
        )
    }
}

@Composable
private fun AddDocumentDialog(
    onDismiss: () -> Unit,
    onSaveText: (String, String, String, String) -> Unit,
    onSaveBinary: (String, String, String, ByteArray, String) -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var docType by remember { mutableStateOf(DOC_TYPES.first()) }
    var content by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var attachedName by remember { mutableStateOf<String?>(null) }
    var attachedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var tempCameraFile by remember { mutableStateOf<File?>(null) }

    // Wybór pliku z telefonu (SAF)
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val loaded = FileShareHelper.readFileFromUri(context, uri)
            if (loaded != null) {
                val (fileName, bytes) = loaded
                if (title.isBlank()) title = fileName.substringBeforeLast('.')
                if (fileName.endsWith(".txt", ignoreCase = true)) {
                    attachedName = null
                    attachedBytes = null
                    content = bytes.toString(Charsets.UTF_8)
                } else {
                    attachedName = fileName
                    attachedBytes = bytes
                }
            } else {
                onShowMessage("Nie udało się wczytać pliku.")
            }
        }
    }

    // Zrobienie zdjęcia dokumentu aparatem
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = tempCameraFile
        if (success && file != null && file.exists()) {
            val bytes = file.readBytes()
            file.delete() // Natychmiastowe usunięcie niezaszyfrowanego skanu
            attachedName = file.name
            attachedBytes = bytes
            if (title.isBlank()) title = "Skan badania"
            docType = "Skan / PDF badania"
        } else {
            file?.delete()
        }
        tempCameraFile = null
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val (file, uri) = FileShareHelper.createScanTempFile(context)
            tempCameraFile = file
            cameraLauncher.launch(uri)
        } else {
            onShowMessage("Brak zgody na użycie aparatu.")
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Dodaj zaszyfrowany dokument") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            filePicker.launch(
                                arrayOf(
                                    "text/plain",
                                    "application/pdf",
                                    "image/*",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = "Wybierz plik")
                        Spacer(Modifier.width(4.dp))
                        Text("Plik")
                    }

                    FilledTonalButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) {
                                val (file, uri) = FileShareHelper.createScanTempFile(context)
                                tempCameraFile = file
                                cameraLauncher.launch(uri)
                            } else {
                                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = "Zrób skan aparatem")
                        Spacer(Modifier.width(4.dp))
                        Text("Aparat")
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Tytuł dokumentu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                SimpleDropdown(
                    label = "Rodzaj dokumentu",
                    items = DOC_TYPES,
                    selectedItem = docType,
                    itemLabel = { it },
                    onItemSelected = { docType = it }
                )

                if (attachedName != null && attachedBytes != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Załącznik: $attachedName (${attachedBytes!!.size / 1024} KB)",
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = {
                                attachedName = null
                                attachedBytes = null
                            }) { Text("Usuń") }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Treść notatki (.txt)") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Hasło szyfrujące (AES-256-GCM)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val binName = attachedName
                    val binBytes = attachedBytes
                    if (binName != null && binBytes != null) {
                        onSaveBinary(title, docType, binName, binBytes, password)
                    } else {
                        onSaveText(title, docType, content, password)
                    }
                }
            ) { Text("Zaszyfruj") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

@Composable
private fun EditDocumentDialog(
    doc: MedicalDocument,
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf(doc.title) }
    var docType by remember { mutableStateOf(doc.documentType) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edytuj metadane dokumentu") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nowy tytuł") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                SimpleDropdown(
                    label = "Rodzaj dokumentu",
                    items = DOC_TYPES,
                    selectedItem = docType,
                    itemLabel = { it },
                    onItemSelected = { docType = it }
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, docType) }) { Text("Zapisz") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Anuluj") }
        }
    )
}

// Ekran 2: Szczegóły i deszyfrowanie dokumentu (Pacjent i Lekarz)
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocumentDetailScreen(
    docId: String,
    uiState: MainUiState,
    onLoadDocument: (String) -> Unit,
    onDecrypt: (String) -> Unit,
    onBack: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }

    LaunchedEffect(docId) {
        onLoadDocument(docId)
    }

    val doc = uiState.selectedDocument
    val decrypted = uiState.decryptedResult

    // Zapis odszyfrowanej kopii na dysk (SAF)
    val saveCopyLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        if (uri != null && decrypted != null) {
            try {
                context.contentResolver.openOutputStream(uri)?.use { it.write(decrypted.bytes) }
                onShowMessage("Zapisano odszyfrowaną kopię.")
            } catch (_: Exception) {
                onShowMessage("Błąd zapisu pliku.")
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(doc?.title ?: "Szczegóły dokumentu") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Wróć"
                        )
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (doc == null) {
                Text("Dokument niedostępny lub brak uprawnień.")
                return@Column
            }

            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(doc.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Plik: ${doc.originalFileName}", style = MaterialTheme.typography.bodySmall)
                    Text("Rodzaj: ${doc.documentType}", style = MaterialTheme.typography.bodySmall)
                    Text("Dodano: ${formatDateTime(doc.uploadDate)}", style = MaterialTheme.typography.bodySmall)
                }
            }

            OutlinedTextField(
                value = password,
                onValueChange = { password = it },
                label = {
                    Text(
                        if (doc.isDoctorIssued) "Kod e-Recepty od lekarza"
                        else "Hasło szyfrujące dokument"
                    )
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onDecrypt(password) },
                enabled = !uiState.isBusy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Default.Lock, contentDescription = "Odszyfruj")
                Spacer(Modifier.width(8.dp))
                Text(if (uiState.isBusy) "Deszyfrowanie..." else "Odszyfruj dokument")
            }

            uiState.decryptError?.let { err ->
                Text(text = err, color = DangerRed, style = MaterialTheme.typography.bodyMedium)
            }

            if (decrypted != null) {
                val fpShort = decrypted.sha256Fingerprint.toString().take(24) + "..."
                Text(
                    text = "Tag GCM poprawny • SHA-256 BigInt: $fpShort",
                    color = SuccessGreen,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )

                if (doc.isBinaryFile) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                FileShareHelper.openDecryptedInExternalApp(
                                    context,
                                    decrypted.bytes,
                                    doc.fileExtension
                                ).onFailure {
                                    onShowMessage("Brak aplikacji do otwarcia pliku ${doc.fileExtension}.")
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.OpenInNew, contentDescription = "Otwórz")
                            Spacer(Modifier.width(4.dp))
                            Text("Otwórz")
                        }

                        OutlinedButton(
                            onClick = { saveCopyLauncher.launch(doc.originalFileName) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Save, contentDescription = "Zapisz kopię")
                            Spacer(Modifier.width(4.dp))
                            Text("Zapisz")
                        }
                    }
                }

                if (doc.isImageFile) {
                    val bitmap = remember(decrypted.bytes) {
                        BitmapFactory.decodeByteArray(decrypted.bytes, 0, decrypted.bytes.size)
                    }
                    if (bitmap != null) {
                        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                            Image(
                                bitmap = bitmap.asImageBitmap(),
                                contentDescription = "Podgląd odszyfrowanego obrazu",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(340.dp)
                                    .padding(8.dp)
                            )
                        }
                    } else {
                        Text("Nie udało się wyrenderować podglądu obrazu. Użyj przycisku Otwórz.")
                    }
                } else if (doc.isBinaryFile) {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Odszyfrowany plik binarny (${decrypted.bytes.size / 1024} KB).\n" +
                                        "Pełny odcisk SHA-256:\n${decrypted.sha256Fingerprint}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                } else {
                    Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp)) {
                        Text(
                            text = decrypted.bytes.toString(Charsets.UTF_8),
                            modifier = Modifier.padding(14.dp),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

// Ekran 3: Udostępnianie dokumentacji lekarzowi
@Composable
fun PatientShareScreen(
    uiState: MainUiState,
    onGrantAccess: (String, Int) -> Unit,
    onRevokeAccess: (String) -> Unit
) {
    var selectedDoctor by remember(uiState.activeDoctors) {
        mutableStateOf<AppUser?>(uiState.activeDoctors.firstOrNull())
    }
    var daysText by rememberSaveable(uiState.settings.defaultShareDays) {
        mutableStateOf(uiState.settings.defaultShareDays.toString())
    }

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
                    text = "Udostępnij dokumentację lekarzowi",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                SimpleDropdown(
                    label = "Wybierz lekarza",
                    items = uiState.activeDoctors,
                    selectedItem = selectedDoctor,
                    itemLabel = { "${it.fullName} (PWZ: ${it.pwzNumber ?: "brak"})" },
                    onItemSelected = { selectedDoctor = it }
                )

                OutlinedTextField(
                    value = daysText,
                    onValueChange = { daysText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Liczba dni dostępu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Ostrzeżenie bezpieczeństwa przy przycisku udostępniania
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Nie udostępniaj hasła nikomu, hasło podaj dopiero podczas wizyty u lekarza",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val doc = selectedDoctor ?: return@Button
                            val days = daysText.toIntOrNull() ?: 0
                            onGrantAccess(doc.id, days)
                        },
                        enabled = selectedDoctor != null && !uiState.isBusy,
                        modifier = Modifier.weight(1f)
                    ) { Text("Nadaj dostęp") }

                    OutlinedButton(
                        onClick = {
                            val doc = selectedDoctor ?: return@OutlinedButton
                            onRevokeAccess(doc.id)
                        },
                        enabled = selectedDoctor != null && !uiState.isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                        modifier = Modifier.weight(1f)
                    ) { Text("Cofnij dostęp") }
                }
            }
        }

        Text(
            text = "Aktywne udostępnienia",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold
        )

        if (uiState.permissions.isEmpty()) {
            Text(
                text = "Brak aktywnych udostępnień.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            uiState.permissions.forEach { perm ->
                val doctorName = uiState.usersMap[perm.viewerUserId]?.fullName ?: "Lekarz"
                Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(doctorName, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "Ważny do: ${formatDateTime(perm.validUntil)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.Gray
                        )
                    }
                }
            }
        }
    }
}