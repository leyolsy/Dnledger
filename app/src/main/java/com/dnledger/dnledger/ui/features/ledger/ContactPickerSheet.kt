package com.dnledger.dnledger.ui.features.ledger

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.dnledger.dnledger.data.service.ContactPickerService
import com.dnledger.dnledger.data.service.DeviceContact
import com.dnledger.dnledger.data.service.PickedContact
import com.dnledger.dnledger.ui.components.SkeletonLoader
import com.dnledger.dnledger.ui.icons.AppIcons
import com.dnledger.dnledger.ui.theme.spacing
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactPickerSheetHost(
    onContactSelected: (PickedContact) -> Unit,
    onDismiss: () -> Unit,
    onPermissionDenied: () -> Unit,
    onPermissionPermanentlyDenied: () -> Unit,
) {
    val context = LocalContext.current
    var showSheet by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()

    val requestPermission = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val activity = context as? Activity
        when {
            granted -> showSheet = true
            activity == null || !ActivityCompat.shouldShowRequestPermissionRationale(
                activity,
                Manifest.permission.READ_CONTACTS,
            ) -> onPermissionPermanentlyDenied()
            else -> onPermissionDenied()
        }
    }

    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            showSheet = true
        } else {
            requestPermission.launch(Manifest.permission.READ_CONTACTS)
        }
    }

    fun closeSheet(after: () -> Unit) {
        scope.launch { sheetState.hide() }.invokeOnCompletion {
            if (!sheetState.isVisible) {
                after()
            }
        }
    }

    if (showSheet) {
        ModalBottomSheet(
            onDismissRequest = onDismiss,
            sheetState = sheetState,
        ) {
            ContactPickerContent(
                onContactSelected = { picked ->
                    closeSheet { onContactSelected(picked) }
                },
                onDismiss = {
                    closeSheet(onDismiss)
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactPickerContent(
    onContactSelected: (PickedContact) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val spacing = MaterialTheme.spacing
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()

    var contacts by remember { mutableStateOf<List<DeviceContact>?>(null) }

    LaunchedEffect(Unit) {
        contacts = try {
            ContactPickerService.fetchContacts(context)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Toast.makeText(context, "Couldn't load contacts.", Toast.LENGTH_LONG).show()
            emptyList()
        }
    }

    var searchText by remember { mutableStateOf(TextFieldValue()) }
    var appliedQuery by remember { mutableStateOf("") }

    LaunchedEffect(searchText.text) {
        if (searchText.text == appliedQuery) return@LaunchedEffect
        if (searchText.text.isEmpty()) {
            appliedQuery = ""
            return@LaunchedEffect
        }
        delay(300L)
        appliedQuery = searchText.text
    }

    val filtered = remember(contacts, appliedQuery) {
        ContactPickerService.filterContacts(contacts ?: emptyList(), appliedQuery)
    }

    var pendingPhoneContact by remember { mutableStateOf<DeviceContact?>(null) }
    val phoneSheetState = rememberModalBottomSheetState()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .safeDrawingPadding()
            .imePadding(),
    ) {
        Box(modifier = Modifier.padding(spacing.md)) {
            TextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
                placeholder = { Text("Search contacts...") },
                leadingIcon = {
                    Icon(
                        imageVector = AppIcons.Search,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                trailingIcon = if (appliedQuery.isNotEmpty()) {
                    {
                        IconButton(
                            onClick = {
                                searchText = TextFieldValue()
                                appliedQuery = ""
                            },
                        ) {
                            Icon(
                                imageVector = AppIcons.X,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                } else {
                    null
                },
                singleLine = true,
            )
        }

        LaunchedEffect(keyboard) {
            focusRequester.requestFocus()
            keyboard?.show()
        }

        when {
            contacts == null -> {
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(spacing.md),
                    verticalArrangement = Arrangement.spacedBy(spacing.sm),
                ) {
                    repeat(8) {
                        SkeletonLoader(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                            borderRadius = spacing.radiusMd,
                        )
                    }
                }
            }

            filtered.isEmpty() -> {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (appliedQuery.isEmpty()) {
                            "No contacts found"
                        } else {
                            "No contacts match \"$appliedQuery\""
                        },
                    )
                }
            }

            else -> {
                val rows = remember(filtered) {
                    val seenCounts = HashMap<String, Int>()
                    filtered.map { contact ->
                        val baseKey = "${contact.displayName}:${contact.phoneNumbers.joinToString(",")}"
                        val count = (seenCounts[baseKey] ?: 0) + 1
                        seenCounts[baseKey] = count
                        val index = count - 1
                        val key = if (index == 0) baseKey else "$baseKey#$index"
                        contact to key
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false),
                ) {
                    items(rows, key = { it.second }) { (contact, _) ->
                        val name = contact.resolvedName()
                        ListItem(
                            headlineContent = {
                                Text(
                                    text = name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            supportingContent = {
                                Text(
                                    text = contact.phoneNumbers.joinToString(", "),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            leadingContent = {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = contactInitials(name),
                                        color = colorScheme.onPrimaryContainer,
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            },
                            modifier = Modifier.clickable {
                                when (contact.phoneNumbers.size) {
                                    0 -> Unit
                                    1 -> onContactSelected(PickedContact(name, contact.phoneNumbers.first()))
                                    else -> pendingPhoneContact = contact
                                }
                            },
                        )
                    }
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(spacing.md),
            contentAlignment = Alignment.Center,
        ) {
            TextButton(onClick = onDismiss) {
                Text("Enter Manually Instead")
            }
        }
    }

    pendingPhoneContact?.let { contact ->
        ModalBottomSheet(
            onDismissRequest = { pendingPhoneContact = null },
            sheetState = phoneSheetState,
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Select phone for ${contact.resolvedName()}",
                    modifier = Modifier.padding(spacing.md),
                    style = MaterialTheme.typography.titleMedium,
                )
                contact.phoneNumbers.forEach { phone ->
                    ListItem(
                        headlineContent = { Text(phone) },
                        leadingContent = {
                            Icon(
                                imageVector = AppIcons.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp),
                            )
                        },
                        modifier = Modifier.clickable {
                            hideAndPickPhone(
                                scope = scope,
                                sheetState = phoneSheetState,
                                contact = contact,
                                phone = phone,
                                onPicked = {
                                    pendingPhoneContact = null
                                    onContactSelected(it)
                                },
                            )
                        },
                    )
                }
                Box(modifier = Modifier.height(spacing.sm))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
private fun hideAndPickPhone(
    scope: CoroutineScope,
    sheetState: SheetState,
    contact: DeviceContact,
    phone: String,
    onPicked: (PickedContact) -> Unit,
) {
    scope.launch { sheetState.hide() }.invokeOnCompletion {
        onPicked(PickedContact(contact.resolvedName(), phone))
    }
}

private fun contactInitials(name: String): String {
    val parts = name.split(' ').filter { it.isNotEmpty() }
    return when {
        parts.isEmpty() -> "?"
        parts.size == 1 -> parts[0][0].uppercaseChar().toString()
        else -> "${parts[0][0]}${parts[1][0]}".uppercase(Locale.ROOT)
    }
}

private fun DeviceContact.resolvedName(): String =
    displayName?.takeIf { it.isNotEmpty() } ?: "Unknown"
