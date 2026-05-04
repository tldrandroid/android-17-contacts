package com.tldrandroid.contactpicker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.ContactsPickerSessionContract.ACTION_PICK_CONTACTS
import android.provider.ContactsPickerSessionContract.EXTRA_PICK_CONTACTS_REQUESTED_DATA_FIELDS
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ContactPage
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.google.accompanist.permissions.isGranted
import com.google.accompanist.permissions.rememberPermissionState
import com.google.accompanist.permissions.shouldShowRationale
import com.tldrandroid.contactpicker.data.Contact
import com.tldrandroid.contactpicker.data.ContactRepository
import com.tldrandroid.contactpicker.ui.ContactUiState
import com.tldrandroid.contactpicker.ui.ContactViewModel
import com.tldrandroid.contactpicker.ui.ContactViewModelFactory
import com.tldrandroid.contactpicker.ui.theme.ContactPickerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            ContactPickerTheme {
                ContactPickerApp()
            }
        }
    }
}

@OptIn(ExperimentalPermissionsApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ContactPickerApp() {
    val context = LocalContext.current
    val repository = ContactRepository(context.contentResolver)
    val viewModel: ContactViewModel = viewModel(factory = ContactViewModelFactory(repository))
    val uiState by viewModel.uiState.collectAsState()

    val isApi37OrAbove = Build.VERSION.SDK_INT >= 37

    // Picker for API 37+
    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            result.data?.data?.let { uri ->
                @SuppressLint("NewApi") // Checked at launch-time
                viewModel.onContactsPicked(uri)
            }
        }
    }

    // Permission state for API 36-
    val permissionState = rememberPermissionState(Manifest.permission.READ_CONTACTS)
    var hasRequestedPermission by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(permissionState.status.isGranted, isApi37OrAbove) {
        if (isApi37OrAbove) {
            // No permission needed for picker
        } else {
            if (permissionState.status.isGranted) {
                viewModel.onPermissionGranted()
            } else {
                viewModel.onPermissionDenied()
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Contact Picker", fontWeight = FontWeight.Bold) },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    if (isApi37OrAbove) {
                        val requestedFields = arrayListOf(
                            ContactsContract.CommonDataKinds.StructuredName.CONTENT_ITEM_TYPE,
                            ContactsContract.CommonDataKinds.Email.CONTENT_ITEM_TYPE,
                            ContactsContract.CommonDataKinds.Phone.CONTENT_ITEM_TYPE
                        )

                        val intent = Intent(ACTION_PICK_CONTACTS).apply {
                            putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)

                            putStringArrayListExtra(
                                EXTRA_PICK_CONTACTS_REQUESTED_DATA_FIELDS,
                                requestedFields
                            )
                        }

                        pickerLauncher.launch(intent)
                    } else {
                        when {
                            permissionState.status.isGranted -> {
                                viewModel.onPermissionGranted()
                            }

                            permissionState.status.shouldShowRationale || !hasRequestedPermission -> {
                                permissionState.launchPermissionRequest()
                                hasRequestedPermission = true
                            }

                            else -> {
                                // Open Settings
                                val intent =
                                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.fromParts("package", context.packageName, null)
                                    }

                                context.startActivity(intent)
                            }
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (isApi37OrAbove || permissionState.status.isGranted) Icons.Default.ContactPage else Icons.Default.Settings,
                    contentDescription = null
                )
                Spacer(Modifier.padding(4.dp))

                val buttonText = when {
                    isApi37OrAbove -> "Pick Contacts"
                    permissionState.status.isGranted -> "Refresh Contacts"
                    permissionState.status.shouldShowRationale || !hasRequestedPermission -> "Grant Permission"
                    else -> "Open Settings"
                }

                Text(buttonText)
            }

            Spacer(modifier = Modifier.height(16.dp))

            when (val state = uiState) {
                is ContactUiState.NoAccess -> {
                    val message = when {
                        isApi37OrAbove -> "Pick contacts to display them here."
                        !hasRequestedPermission || permissionState.status.shouldShowRationale ->
                            "Access to contacts is required to display them here."

                        else -> "Permission permanently denied. Please allow contact access in settings."
                    }
                    EmptyStateView(message)
                }

                is ContactUiState.Loading -> {
                    CircularProgressIndicator(modifier = Modifier.padding(32.dp))
                }

                is ContactUiState.Success -> {
                    if (state.contacts.isEmpty()) {
                        val emptyMessage =
                            if (isApi37OrAbove) "No contacts selected." else "No contacts found."

                        EmptyStateView(emptyMessage)
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(state.contacts) { contact ->
                                ContactItem(contact)
                            }
                        }
                    }
                }

                is ContactUiState.Error -> {
                    EmptyStateView("Error: ${state.message}")
                }
            }
        }
    }
}

@Composable
fun ContactItem(contact: Contact) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        ListItem(
            headlineContent = { Text(contact.name, fontWeight = FontWeight.SemiBold) },
            leadingContent = {
                Icon(
                    Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            supportingContent = {
                Column {
                    if (!contact.email.isNullOrBlank()) {
                        ListItem(
                            headlineContent = { Text(contact.email) },
                            leadingContent = {
                                Icon(
                                    Icons.Default.Email,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        )
                    }

                    if (!contact.phoneNumber.isNullOrBlank()) {
                        ListItem(
                            headlineContent = { Text(contact.phoneNumber) },
                            leadingContent = {
                                Icon(
                                    Icons.Default.Call,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary
                                )
                            }
                        )
                    }
                }
            }
        )
    }
}

@Composable
fun EmptyStateView(message: String) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.outline
        )
    }
}
