package com.example.bookstoremanager

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class ProductRowState {
    var name by mutableStateOf("")
    var barcode by mutableStateOf("")
    var purchasePrice by mutableStateOf("")
    var sellingPrice by mutableStateOf("")
    var quantity by mutableStateOf("1")
    var expiryDate by mutableStateOf("")
    var category by mutableStateOf("")
    var unitType by mutableStateOf("")
    var imageUrl by mutableStateOf("")
}
