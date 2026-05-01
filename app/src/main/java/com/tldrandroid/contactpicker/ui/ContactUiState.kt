package com.tldrandroid.contactpicker.ui

import com.tldrandroid.contactpicker.data.Contact

sealed interface ContactUiState {
    object Loading : ContactUiState
    data class Success(val contacts: List<Contact>) : ContactUiState
    data class Error(val message: String) : ContactUiState
}
