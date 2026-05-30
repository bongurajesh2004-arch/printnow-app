package com.example.viewmodels

import android.app.Application
import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.models.*
import com.example.repository.PrintNowRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class PrintNowViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PrintNowRepository(application)
    private val context = application.applicationContext

    // User authentication states
    val currentUser: StateFlow<AppUser?> = repository.currentUser
    
    // Setting structures
    val pricing: StateFlow<AppPricing> = repository.pricing
    val logoUrl: StateFlow<String> = repository.logoUrl
    val razorpayKeyId: StateFlow<String> = repository.razorpayKeyId
    val razorpayKeySecret: StateFlow<String> = repository.razorpayKeySecret
    val activeCoupon: StateFlow<Coupon> = repository.activeCoupon
    val locations: StateFlow<List<DeliveryLocation>> = repository.locations
    val allOrders: StateFlow<List<PrintOrder>> = repository.orders
    
    // Custom user profile states
    private val sharedPrefs = context.getSharedPreferences("user_profile_shared_prefs", Context.MODE_PRIVATE)

    private val _userPhone = MutableStateFlow(sharedPrefs.getString("user_phone", "") ?: "")
    val userPhone = _userPhone.asStateFlow()

    private val _userRollNo = MutableStateFlow(sharedPrefs.getString("user_roll_no", "") ?: "")
    val userRollNo = _userRollNo.asStateFlow()

    private val _customUserName = MutableStateFlow(sharedPrefs.getString("custom_user_name", "") ?: "")
    val customUserName = _customUserName.asStateFlow()

    fun saveUserProfile(name: String, phone: String, rollNo: String) {
        sharedPrefs.edit().apply {
            putString("custom_user_name", name.trim())
            putString("user_phone", phone.trim())
            putString("user_roll_no", rollNo.trim())
            apply()
        }
        _customUserName.value = name.trim()
        _userPhone.value = phone.trim()
        _userRollNo.value = rollNo.trim()
    }

    fun isProfileComplete(): Boolean {
        val nameToUse = if (_customUserName.value.isNotEmpty()) _customUserName.value else (currentUser.value?.name ?: "")
        return nameToUse.isNotBlank() && _userPhone.value.isNotBlank() && _userRollNo.value.isNotBlank()
    }

    // UI state trackers
    private val _selectedLocation = MutableStateFlow<DeliveryLocation?>(null)
    val selectedLocation: StateFlow<DeliveryLocation?> = _selectedLocation.asStateFlow()

    private val _cart = MutableStateFlow<List<CartItem>>(emptyList())
    val cart: StateFlow<List<CartItem>> = _cart.asStateFlow()

    private val _appliedCouponCode = MutableStateFlow("")
    val appliedCouponCode: StateFlow<String> = _appliedCouponCode.asStateFlow()

    private val _appliedCouponDiscountPercent = MutableStateFlow(0.0)
    val appliedCouponDiscountPercent: StateFlow<Double> = _appliedCouponDiscountPercent.asStateFlow()

    private val _couponError = MutableStateFlow<String?>(null)
    val couponError: StateFlow<String?> = _couponError.asStateFlow()

    // Interactive selections for PDF upload flow
    private val _pdfName = MutableStateFlow("")
    val pdfName: StateFlow<String> = _pdfName.asStateFlow()

    private val _pdfTotalPages = MutableStateFlow(0)
    val pdfTotalPages: StateFlow<Int> = _pdfTotalPages.asStateFlow()

    private val _pdfUri = MutableStateFlow<Uri?>(null)
    val pdfUri: StateFlow<Uri?> = _pdfUri.asStateFlow()

    private val _isPdfValid = MutableStateFlow<Boolean?>(null) // null = not selected, true = valid, false = invalid
    val isPdfValid: StateFlow<Boolean?> = _isPdfValid.asStateFlow()

    private val _uploadProgress = MutableStateFlow(0.0)
    val uploadProgress: StateFlow<Double> = _uploadProgress.asStateFlow()

    private val _uploadedFileUrl = MutableStateFlow("")
    val uploadedFileUrl: StateFlow<String> = _uploadedFileUrl.asStateFlow()

    // Config options on the Configure and Preview screen
    private val _isColor = MutableStateFlow(false)
    val isColor: StateFlow<Boolean> = _isColor.asStateFlow()

    private val _isTwoSided = MutableStateFlow(true) // Defaults to Two Sided as in video
    val isTwoSided: StateFlow<Boolean> = _isTwoSided.asStateFlow()

    private val _copies = MutableStateFlow(1)
    val copies: StateFlow<Int> = _copies.asStateFlow()

    private val _hasSpiral = MutableStateFlow(false)
    val hasSpiral: StateFlow<Boolean> = _hasSpiral.asStateFlow()

    // Final order processing state
    private val _isPlacingOrder = MutableStateFlow(false)
    val isPlacingOrder: StateFlow<Boolean> = _isPlacingOrder.asStateFlow()

    init {
        // Observe locations and select first available location as default
        viewModelScope.launch {
            locations.collect { list ->
                if (list.isNotEmpty() && _selectedLocation.value == null) {
                    _selectedLocation.value = list.firstOrNull { it.isEnabled }
                }
            }
        }
    }

    // AUTH SIGN IN SIMULATOR
    fun signInUser(email: String, name: String, profilePic: String) {
        viewModelScope.launch {
            repository.signInGoogle(email, name, profilePic)
        }
    }

    fun handleLogout() {
        viewModelScope.launch {
            repository.logout()
            _cart.value = emptyList()
            _appliedCouponCode.value = ""
            _appliedCouponDiscountPercent.value = 0.0
            _selectedLocation.value = locations.value.firstOrNull { it.isEnabled }
        }
    }

    // SELECTION & IN-APP STATE UPDATES
    fun changeSelectedLocation(loc: DeliveryLocation) {
        _selectedLocation.value = loc
    }

    fun updateConfigColor(enabled: Boolean) {
        _isColor.value = enabled
    }

    fun updateConfigTwoSided(enabled: Boolean) {
        _isTwoSided.value = enabled
    }

    fun updateConfigCopies(count: Int) {
        if (count >= 1) {
            _copies.value = count
        }
    }

    fun updateConfigSpiral(enabled: Boolean) {
        _hasSpiral.value = enabled
    }

    // PDF EXTRACTOR AND AUTO PAGE COUNTER
    fun loadDemoPdf() {
        _pdfUri.value = null
        _pdfName.value = "PrintNow_Demo_Manual.pdf"
        _pdfTotalPages.value = 12
        _uploadProgress.value = 1.0
        _uploadedFileUrl.value = "https://firebasestorage.googleapis.com/v1/b/printnow-fallback/o/mock.pdf"
        _isColor.value = false
        _isTwoSided.value = true
        _copies.value = 1
        _hasSpiral.value = false
        _isPdfValid.value = true
    }

    private fun copyUriToCacheFile(uri: Uri): File? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val tempFile = File(context.cacheDir, "temp_print_file.pdf")
            if (tempFile.exists()) {
                tempFile.delete()
            }
            tempFile.outputStream().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
            inputStream.close()

            // Verify magic bytes signature to prevent native PdfRenderer crash
            if (tempFile.exists() && tempFile.length() >= 4) {
                val hasSignature = tempFile.inputStream().use { input ->
                    val header = ByteArray(4)
                    val read = input.read(header)
                    read == 4 && header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() && header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte()
                }
                if (!hasSignature) {
                    Log.e("PrintNowVM", "Copied file lacks a valid %PDF signature!")
                    tempFile.delete()
                    return null
                }
            } else {
                return null
            }

            tempFile
        } catch (t: Throwable) {
            Log.e("PrintNowVM", "Failed to copy URI to cache file", t)
            null
        }
    }

    private fun extractPdfPageCountFromFile(file: File): Int {
        if (!file.exists() || file.length() < 4) return 0
        var parcelFd: ParcelFileDescriptor? = null
        var pdfRen: android.graphics.pdf.PdfRenderer? = null
        return try {
            // Verify magic bytes before feeding to native PdfRenderer
            val hasSignature = file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 && header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() && header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte()
            }
            if (!hasSignature) return 0

            parcelFd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            if (parcelFd != null) {
                pdfRen = android.graphics.pdf.PdfRenderer(parcelFd)
                val count = pdfRen.pageCount
                count
            } else {
                0
            }
        } catch (t: Throwable) {
            Log.e("PrintNowVM", "Parsing PDF pages failed", t)
            0
        } finally {
            try {
                pdfRen?.close()
            } catch (ignored: Throwable) {}
            try {
                parcelFd?.close()
            } catch (ignored: Throwable) {}
        }
    }

    fun selectAndProcessPdf(uri: Uri) {
        _pdfUri.value = uri
        _uploadProgress.value = 0.0
        _uploadedFileUrl.value = ""
        _isPdfValid.value = null

        // Reset config selections
        _isColor.value = false
        _isTwoSided.value = true
        _copies.value = 1
        _hasSpiral.value = false

        viewModelScope.launch {
            try {
                // Perform content resolver query safely off the main thread
                val resolvedName = withContext(Dispatchers.IO) { getFileNameFromUri(uri) }
                _pdfName.value = resolvedName

                // Copy stream to a guaranteed seekable local cache file for stability and permissions
                val localFile = withContext(Dispatchers.IO) { copyUriToCacheFile(uri) }
                val pageCount = if (localFile != null) {
                    withContext(Dispatchers.IO) { extractPdfPageCountFromFile(localFile) }
                } else {
                    0
                }

                if (pageCount > 0) {
                    _pdfTotalPages.value = pageCount
                    _isPdfValid.value = true
                    // Mock-upload to storage or trigger real firebase upload
                    repository.uploadPdfToStorage(
                        fileUri = uri,
                        fileName = resolvedName,
                        onProgress = { progress -> _uploadProgress.value = progress },
                        onSuccess = { downloadUrl -> _uploadedFileUrl.value = downloadUrl },
                        onFailure = { _ -> _uploadedFileUrl.value = "https://firebasestorage.googleapis.com/v1/b/printnow-fallback/o/mock.pdf" }
                    )
                } else {
                    _isPdfValid.value = false
                    _pdfTotalPages.value = 0
                }
            } catch (t: Throwable) {
                _isPdfValid.value = false
                _pdfTotalPages.value = 0
            }
        }
    }

    private fun extractPdfPageCount(uri: Uri): Int {
        val tempFile = File(context.cacheDir, "temp_print_file.pdf")
        if (tempFile.exists()) {
            return extractPdfPageCountFromFile(tempFile)
        }
        var parcelFd: ParcelFileDescriptor? = null
        var pdfRen: android.graphics.pdf.PdfRenderer? = null
        return try {
            parcelFd = context.contentResolver.openFileDescriptor(uri, "r")
            if (parcelFd != null) {
                pdfRen = android.graphics.pdf.PdfRenderer(parcelFd)
                val count = pdfRen.pageCount
                count
            } else {
                0
            }
        } catch (t: Throwable) {
            Log.e("PrintNowVM", "Parsing PDF pages failed", t)
            0
        } finally {
            try {
                pdfRen?.close()
            } catch (ignored: Throwable) {}
            try {
                parcelFd?.close()
            } catch (ignored: Throwable) {}
        }
    }

    private fun getFileNameFromUri(uri: Uri): String {
        var result: String? = null
        if (uri.scheme == "content") {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            try {
                if (cursor != null && cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index != -1) {
                        result = cursor.getString(index)
                    }
                }
            } finally {
                cursor?.close()
            }
        }
        if (result == null) {
            result = uri.path
            val cut = result?.lastIndexOf('/') ?: -1
            if (cut != -1) {
                result = result?.substring(cut + 1)
            }
        }
        return result ?: "Document.pdf"
    }

    // PRINT COST CALCULATION ENGINE
    fun calculateCost(pages: Int, copies: Int, color: Boolean, twoSided: Boolean, spiral: Boolean): Double {
        val p = pricing.value
        val unitPrice = if (color) {
            if (twoSided) p.twoSidePriceColor else p.oneSidePriceColor
        } else {
            if (twoSided) p.twoSidePriceBW else p.oneSidePriceBW
        }

        val itemPrice = (pages * copies * unitPrice) + (if (spiral) (p.spiralPrice * copies) else 0.0)
        return itemPrice
    }

    // CART OPERATIONS
    fun addCurrentItemToCart() {
        val pPages = pdfTotalPages.value
        val pCopies = copies.value
        val pColor = isColor.value
        val pTwoSided = isTwoSided.value
        val pSpiral = hasSpiral.value
        val pCost = calculateCost(pPages, pCopies, pColor, pTwoSided, pSpiral)

        val item = CartItem(
            fileName = pdfName.value,
            fileUrl = uploadedFileUrl.value.ifEmpty { "https://firebasestorage.googleapis.com/v1/b/printnow-fallback/o/mock.pdf" },
            totalPages = pPages,
            isColor = pColor,
            isTwoSided = pTwoSided,
            copies = pCopies,
            hasSpiral = pSpiral,
            cost = pCost
        )

        _cart.value = _cart.value + item
        // Reset selections for next upload
        _pdfUri.value = null
        _isPdfValid.value = null
    }

    fun removeCartItem(itemId: String) {
        _cart.value = _cart.value.filter { it.id != itemId }
    }

    fun updateCartItemQuantity(itemId: String, delta: Int) {
        _cart.value = _cart.value.map { item ->
            if (item.id == itemId) {
                val newCopies = (item.copies + delta).coerceAtLeast(1)
                val newCost = calculateCost(item.totalPages, newCopies, item.isColor, item.isTwoSided, item.hasSpiral)
                item.copy(copies = newCopies, cost = newCost)
            } else {
                item
            }
        }
    }

    // COUPON OPERATIONS
    fun applyCoupon(code: String) {
        _appliedCouponCode.value = code
        _couponError.value = null

        val officialCoupon = activeCoupon.value
        if (code.trim().lowercase() == officialCoupon.code.trim().lowercase()) {
            _appliedCouponDiscountPercent.value = officialCoupon.discountPercent
        } else {
            _appliedCouponDiscountPercent.value = 0.0
            _couponError.value = "Invalid Coupon"
        }
    }

    fun getOrderCostDetails(): OrderCostDetails {
        val itemTotal = cart.value.sumOf { it.cost }
        val discount = itemTotal * (_appliedCouponDiscountPercent.value / 100.0)
        val p = pricing.value
        val deliveryFee = p.deliveryFee
        val handlingFee = p.handlingFee
        val grandTotal = (itemTotal - discount + deliveryFee + handlingFee).coerceAtLeast(0.0)

        return OrderCostDetails(
            itemTotal = itemTotal,
            discount = discount,
            deliveryFee = deliveryFee,
            handlingFee = handlingFee,
            grandTotal = grandTotal
        )
    }

    // ORDER SYSTEM
    fun submitOrder(paymentMethod: String, paymentStatus: String) {
        val user = currentUser.value ?: return
        val itemsList = cart.value
        if (itemsList.isEmpty()) return

        _isPlacingOrder.value = true
        val costD = getOrderCostDetails()
        val loc = selectedLocation.value?.name ?: "Home"
        
        val nameToUse = if (_customUserName.value.isNotEmpty()) _customUserName.value else user.name
        val formattedUserName = "$nameToUse (Roll: ${_userRollNo.value}) [Ph: ${_userPhone.value}]"

        val order = PrintOrder(
            id = "#" + UUID.randomUUID().toString().substring(0, 8).uppercase(),
            userEmail = user.email,
            userName = formattedUserName,
            items = itemsList,
            costDetails = costD,
            status = OrderStatus.PENDING,
            deliveryAddress = loc,
            paymentMethod = paymentMethod,
            paymentStatus = paymentStatus,
            timestamp = System.currentTimeMillis()
        )

        viewModelScope.launch {
            repository.placeOrder(order)
            // Empty the cart
            _cart.value = emptyList()
            _appliedCouponCode.value = ""
            _appliedCouponDiscountPercent.value = 0.0
            _isPlacingOrder.value = false
        }
    }

    // ADMIN PRIVILEGED SETTINGS
    fun saveAdminPricing(
        oneBW: Double, twoBW: Double,
        oneColor: Double, twoColor: Double,
        spiral: Double, delivery: Double, handling: Double
    ) {
        val updated = AppPricing(
            oneSidePriceBW = oneBW,
            twoSidePriceBW = twoBW,
            oneSidePriceColor = oneColor,
            twoSidePriceColor = twoColor,
            spiralPrice = spiral,
            deliveryFee = delivery,
            handlingFee = handling
        )
        repository.updatePrices(updated)
    }

    fun saveAdminLogoUrl(url: String) {
        repository.updateLogoUrl(url)
    }

    fun saveAdminRazorpayKeys(keyId: String, keySecret: String) {
        repository.updateRazorpayKeys(keyId, keySecret)
    }

    fun saveAdminCoupon(code: String, discount: Double) {
        repository.updateCoupon(code, discount)
    }

    fun saveAdminLocation(name: String, address: String, isEnabled: Boolean, locId: String? = null) {
        val loc = DeliveryLocation(
            id = locId ?: UUID.randomUUID().toString(),
            name = name,
            address = address,
            isEnabled = isEnabled
        )
        repository.addLocation(loc)
    }

    fun toggleAdminLocation(locId: String, isEnabled: Boolean) {
        repository.toggleLocation(locId, isEnabled)
    }

    fun deleteAdminLocation(locId: String) {
        repository.deleteLocation(locId)
        // If the deleted location was currently selected, clear it or pick another
        if (selectedLocation.value?.id == locId) {
            _selectedLocation.value = locations.value.firstOrNull { it.id != locId && it.isEnabled }
        }
    }

    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        repository.updateOrderStatus(orderId, newStatus)
    }

    fun saveLogoFromUri(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                if (inputStream != null) {
                    val logoDir = File(context.filesDir, "branding")
                    if (!logoDir.exists()) {
                        logoDir.mkdirs()
                    }
                    val file = File(logoDir, "app_logo.png")
                    file.outputStream().use { outputStream ->
                        inputStream.copyTo(outputStream)
                    }
                    inputStream.close()
                    // Save the absolute path as the logoUrl
                    saveAdminLogoUrl(file.absolutePath)
                }
            } catch (e: Exception) {
                Log.e("PrintNowViewModel", "Error saving image Uri to local file", e)
            }
        }
    }
}
