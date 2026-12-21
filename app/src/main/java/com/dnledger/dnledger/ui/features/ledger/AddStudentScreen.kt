package com.dnledger.dnledger.ui.features.ledger

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.dnledger.dnledger.AppContainer
import com.dnledger.dnledger.domain.model.Student
import com.dnledger.dnledger.ui.components.AppButton
import com.dnledger.dnledger.ui.components.AppTextField
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddStudentScreen(
    container: AppContainer,
    rootSnackbar: SnackbarHostState,
    rootSnackbarScope: CoroutineScope = rememberCoroutineScope(),
    onBack: () -> Unit,
    onStudentCreated: (String) -> Unit,
    onOpenExistingStudent: (String) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val spacing = MaterialTheme.spacing

    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var phone by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var nickname by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var className by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var rollNumber by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var parentContact by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var notes by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) }
    var showExtraDetails by rememberSaveable { mutableStateOf(false) }

    var isLoading by remember { mutableStateOf(false) }
    var showContactPicker by remember { mutableStateOf(false) }
    var duplicateOf by remember { mutableStateOf<Student?>(null) }

    fun snackError(
        message: String,
        actionLabel: String? = null,
        onAction: () -> Unit = {},
    ) {
        scope.launch {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            val result = rootSnackbar.showSnackbar(
                message = message,
                actionLabel = actionLabel,
                duration = SnackbarDuration.Short,
            )
            if (result == SnackbarResult.ActionPerformed) {
                onAction()
            }
        }
    }

    if (showContactPicker) {
        ContactPickerSheetHost(
            onContactSelected = { picked ->
                name = TextFieldValue(picked.name)
                phone = TextFieldValue(picked.phone)
                showContactPicker = false
            },
            onDismiss = { showContactPicker = false },
            onPermissionDenied = {
                showContactPicker = false
                snackError("Contacts permission denied")
            },
            onPermissionPermanentlyDenied = {
                showContactPicker = false
                snackError(
                    message = "Contacts permission permanently denied",
                    actionLabel = "Settings",
                    onAction = {
                        context.startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(
                                Uri.fromParts("package", context.packageName, null),
                            ),
                        )
                    },
                )
            },
        )
    }

    val existingStudent = duplicateOf
    if (existingStudent != null) {
        AlertDialog(
            onDismissRequest = { duplicateOf = null },
            title = { Text("Student Exists") },
            text = {
                val existingPhone = existingStudent.phone ?: phone.text.trim()
                Text("A student with phone $existingPhone already exists: ${existingStudent.name}")
            },
            confirmButton = {
                TextButton(onClick = { onOpenExistingStudent(existingStudent.id) }) {
                    Text("View Student")
                }
            },
            dismissButton = {
                TextButton(onClick = { duplicateOf = null }) {
                    Text("Cancel")
                }
            },
        )
    }

    fun save() {
        scope.launch {
            try {
                val trimmedPhone = phone.text.trim()
                if (trimmedPhone.isNotEmpty()) {
                    val found = container.studentsViewModel.findStudentByPhone(trimmedPhone)
                    if (found != null) {
                        duplicateOf = found
                        return@launch
                    }
                }
                isLoading = true
                val created = container.studentsViewModel.addStudent(
                    name = name.text.trim(),
                    nickname = nickname.text.trim().ifEmpty { null },
                    className = className.text.trim().ifEmpty { null },
                    rollNumber = rollNumber.text.trim().ifEmpty { null },
                    phone = trimmedPhone.ifEmpty { null },
                    parentContact = parentContact.text.trim().ifEmpty { null },
                    notes = notes.text.trim().ifEmpty { null },
                )
                haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                rootSnackbarScope.launch {
                    rootSnackbar.showSnackbar(
                        message = "Student added",
                        duration = SnackbarDuration.Short,
                    )
                }
                onStudentCreated(created.id)
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                snackError("Couldn't add the student. Try again.")
            } finally {
                isLoading = false
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    scrolledContainerColor = MaterialTheme.colorScheme.background,
                ),
                title = { Text("Add Student") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = AppIcons.ArrowLeft,
                            contentDescription = "Back",
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(spacing.md),
            verticalArrangement = Arrangement.spacedBy(spacing.md),
        ) {
            OutlinedButton(
                onClick = { showContactPicker = true },
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = AppIcons.Contact,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(spacing.sm))
                Text("Pick from Contacts")
            }

            AppTextField(
                label = "Name",
                value = name,
                onValueChange = { name = it },
                hint = "Enter student name",
                required = true,
            )

            AppTextField(
                label = "Phone",
                value = phone,
                onValueChange = { phone = it },
                hint = "XXXXX XXXXX",
                keyboardType = KeyboardType.Phone,
                prefix = { Text("+91 ") },
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable { showExtraDetails = !showExtraDetails }
                    .padding(vertical = spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (showExtraDetails) AppIcons.ChevronDown else AppIcons.ChevronRight,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(modifier = Modifier.width(spacing.xs))
                Text(
                    text = if (showExtraDetails) "Fewer details" else "Add more details (optional)",
                    color = MaterialTheme.colorScheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                )
            }

            if (showExtraDetails) {
                AppTextField(
                    label = "Nickname",
                    value = nickname,
                    onValueChange = { nickname = it },
                    hint = "e.g. Sunny",
                )
                Row(horizontalArrangement = Arrangement.spacedBy(spacing.sm)) {
                    AppTextField(
                        label = "Class / Group",
                        modifier = Modifier.weight(1f),
                        value = className,
                        onValueChange = { className = it },
                        hint = "e.g. 10th A",
                    )
                    AppTextField(
                        label = "Roll Number",
                        modifier = Modifier.weight(1f),
                        value = rollNumber,
                        onValueChange = { rollNumber = it },
                        hint = "e.g. 42",
                    )
                }
                AppTextField(
                    label = "Parent Contact",
                    value = parentContact,
                    onValueChange = { parentContact = it },
                    hint = "Parent phone or name",
                )
                AppTextField(
                    label = "Notes",
                    value = notes,
                    onValueChange = { notes = it },
                    hint = "Room number, hostel wing, etc.",
                )
            }

            Spacer(modifier = Modifier.height(spacing.xl))

            AppButton(
                label = "Add Student",
                onPressed = if (!isLoading) ::save else null,
                isLoading = isLoading,
            )

            Spacer(modifier = Modifier.height(spacing.xl))
        }
    }
}
