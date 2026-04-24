package com.tldrandroid.contactpicker.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tldrandroid.contactpicker.data.ContactRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ContactViewModel(private val repository: ContactRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<ContactUiState>(ContactUiState.NoAccess)
    val uiState: StateFlow<ContactUiState> = _uiState.asStateFlow()

    fun onPermissionGranted() {
        loadContacts()
    }

    fun onPermissionDenied() {
        _uiState.value = ContactUiState.NoAccess
    }

    private fun loadContacts() {
        viewModelScope.launch {
            _uiState.value = ContactUiState.Loading

            try {
                val contacts = repository.fetchContacts()
                if (contacts.isEmpty()) {
                    _uiState.value = ContactUiState.Success(emptyList())
                } else {
                    _uiState.value = ContactUiState.Success(contacts)
                }
            } catch (e: Exception) {
                _uiState.value = ContactUiState.Error(e.message ?: "Unknown error occurred")
            }
        }
    }
}
