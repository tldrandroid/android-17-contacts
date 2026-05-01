package com.tldrandroid.contactpicker.ui

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tldrandroid.contactpicker.data.ContactRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ContactViewModel(private val repository: ContactRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<ContactUiState>(ContactUiState.Success(emptyList()))
    val uiState: StateFlow<ContactUiState> = _uiState.asStateFlow()

    fun onContactsPicked(uri: Uri) {
        viewModelScope.launch {
            _uiState.value = ContactUiState.Loading

            try {
                val contacts = repository.fetchContacts(uri)
                _uiState.value = ContactUiState.Success(contacts)
            } catch (e: Exception) {
                _uiState.value = ContactUiState.Error(e.message ?: "Unknown error occurred")
            }
        }
    }
}
