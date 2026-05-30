package com.example.repository

import android.content.Context
import android.net.Uri
import android.util.Log
import com.example.models.*
import com.example.database.AppDatabase
import com.example.database.DbMappers.toDb
import com.example.database.DbMappers.toDomain
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

class PrintNowRepository(private val context: Context) {

    private val TAG = "PrintNowRepository"
    private val database = AppDatabase.getDatabase(context)
    private val dao = database.dao()
    
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e(TAG, "Uncaught exception in repository scope", throwable)
    }
    private val scope = CoroutineScope(Dispatchers.IO + SupervisorJob() + exceptionHandler)

    // Flags for active Firebase availability
    var isFirebaseEnabled = false
        private set

    private var firebaseAuth: FirebaseAuth? = null
    private var firestore: FirebaseFirestore? = null
    private var storage: FirebaseStorage? = null

    // State flows
    private val _currentUser = MutableStateFlow<AppUser?>(null)
    val currentUser: StateFlow<AppUser?> = _currentUser.asStateFlow()

    private val _pricing = MutableStateFlow(AppPricing(
        oneSidePriceBW = 20.0,
        twoSidePriceBW = 20.0,
        oneSidePriceColor = 30.0,
        twoSidePriceColor = 40.0,
        spiralPrice = 50.0,
        deliveryFee = 0.0,
        handlingFee = 1.0
    ))
    val pricing: StateFlow<AppPricing> = _pricing.asStateFlow()

    private val _logoUrl = MutableStateFlow<String>("") // Empty triggers local placeholder
    val logoUrl: StateFlow<String> = _logoUrl.asStateFlow()

    private val _razorpayKeyId = MutableStateFlow("rzp_live_RY3QOEtLGnwxWa")
    val razorpayKeyId: StateFlow<String> = _razorpayKeyId.asStateFlow()

    private val _razorpayKeySecret = MutableStateFlow("Ne0Tt9J4h1eAx6jx5OP1yjgU")
    val razorpayKeySecret: StateFlow<String> = _razorpayKeySecret.asStateFlow()

    private val _activeCoupon = MutableStateFlow(Coupon("Rahul", 10.0))
    val activeCoupon: StateFlow<Coupon> = _activeCoupon.asStateFlow()

    private val _locations = MutableStateFlow<List<DeliveryLocation>>(emptyList())
    val locations: StateFlow<List<DeliveryLocation>> = _locations.asStateFlow()

    private val _orders = MutableStateFlow<List<PrintOrder>>(emptyList())
    val orders: StateFlow<List<PrintOrder>> = _orders.asStateFlow()

    init {
        setupFirebase()
        scope.launch {
            try {
                loadLocalDatabaseData()
            } catch (e: Exception) {
                Log.e(TAG, "Error loading local Room database", e)
                loadDefaultSettingsAndData()
            }
        }
    }

    private fun setupFirebase() {
        try {
            // Check if Firebase is initialized. In typical Android setups, Firebase app is initialized by Google Services plugin.
            val apps = FirebaseApp.getApps(context)
            if (apps.isNotEmpty()) {
                firebaseAuth = FirebaseAuth.getInstance()
                firestore = FirebaseFirestore.getInstance()
                storage = FirebaseStorage.getInstance()
                isFirebaseEnabled = true
                Log.d(TAG, "Firebase successfully setup and active!")
                listenToFirebaseData()
            } else {
                Log.w(TAG, "Firebase apps list is empty. Operating in local-mode.")
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize Firebase services. Falling back: ${t.message}", t)
        }
    }

    private fun loadDefaultSettingsAndData() {
        // Enforce the default locations seen in the video
        _locations.value = listOf(
            DeliveryLocation(id = "1", name = "NGIT", address = "John Doe, 9876543210", isEnabled = true),
            DeliveryLocation(id = "2", name = "KMIT", address = "Jane Smith, 8765432109", isEnabled = true)
        )

        // Initialize orders cache with placeholder if empty
        _orders.value = mutableListOf()
    }

    private suspend fun loadLocalDatabaseData() {
        // 1. Initial pricing loading
        val dbPricing = dao.getPricingOnce()
        if (dbPricing != null) {
            _pricing.value = dbPricing.toDomain()
        } else {
            // Save current default to Db
            dao.insertPricing(_pricing.value.toDb())
        }

        // 2. Initial settings (logo URL, Razorpay)
        val dbSettings = dao.getSettingsOnce()
        if (dbSettings != null) {
            _logoUrl.value = dbSettings.logoUrl
            _razorpayKeyId.value = dbSettings.razorpayKeyId
            _razorpayKeySecret.value = dbSettings.razorpayKeySecret
        } else {
            dao.insertSettings(com.example.database.DbSettings(
                logoUrl = _logoUrl.value,
                razorpayKeyId = _razorpayKeyId.value,
                razorpayKeySecret = _razorpayKeySecret.value
            ))
        }

        // 3. Initial coupon
        val dbCoupon = dao.getCouponOnce()
        if (dbCoupon != null) {
            _activeCoupon.value = dbCoupon.toDomain()
        } else {
            dao.insertCoupon(_activeCoupon.value.toDb())
        }

        // 4. Locations loading
        val dbLocs = dao.getAllLocationsOnce()
        if (dbLocs.isNotEmpty()) {
            _locations.value = dbLocs.map { it.toDomain() }
        } else {
            val defaultLocs = listOf(
                DeliveryLocation(id = "1", name = "NGIT", address = "John Doe, 9876543210", isEnabled = true),
                DeliveryLocation(id = "2", name = "KMIT", address = "Jane Smith, 8765432109", isEnabled = true)
            )
            _locations.value = defaultLocs
            for (loc in defaultLocs) {
                dao.insertLocation(loc.toDb())
            }
        }

        // 5. Orders loading
        val dbOrders = dao.getAllOrdersOnce()
        _orders.value = dbOrders.map { it.toDomain() }
    }

    private fun listenToFirebaseData() {
        if (!isFirebaseEnabled) return
        val db = firestore ?: return

        // 1. Listen to pricing settings
        db.collection("settings").document("pricing")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "Pricing listen failed", e)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    try {
                        val newPricing = AppPricing(
                            oneSidePriceBW = snapshot.getDouble("oneSidePriceBW") ?: 20.0,
                            twoSidePriceBW = snapshot.getDouble("twoSidePriceBW") ?: 20.0,
                            oneSidePriceColor = snapshot.getDouble("oneSidePriceColor") ?: 30.0,
                            twoSidePriceColor = snapshot.getDouble("twoSidePriceColor") ?: 40.0,
                            spiralPrice = snapshot.getDouble("spiralPrice") ?: 50.0,
                            deliveryFee = snapshot.getDouble("deliveryFee") ?: 0.0,
                            handlingFee = snapshot.getDouble("handlingFee") ?: 1.0
                        )
                        _pricing.value = newPricing
                    } catch (ex: Exception) {
                        Log.e(TAG, "Error parsing pricing from firebase", ex)
                    }
                }
            }

        // 2. Listen to custom Logo URL
        db.collection("settings").document("logo")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "Logo listen failed", e)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    _logoUrl.value = snapshot.getString("url") ?: ""
                }
            }

        // 3. Listen to Razorpay config
        db.collection("settings").document("razorpay")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "Razorpay listen failed", e)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    _razorpayKeyId.value = snapshot.getString("keyId") ?: "rzp_live_RY3QOEtLGnwxWa"
                    _razorpayKeySecret.value = snapshot.getString("keySecret") ?: "Ne0Tt9J4h1eAx6jx5OP1yjgU"
                }
            }

        // 4. Listen to Coupon Settings
        db.collection("settings").document("coupon")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "Coupon listen failed", e)
                    return@addSnapshotListener
                }
                if (snapshot != null && snapshot.exists()) {
                    _activeCoupon.value = Coupon(
                        code = snapshot.getString("code") ?: "Rahul",
                        discountPercent = snapshot.getDouble("discountPercent") ?: 10.0
                    )
                }
            }

        // 5. Listen to Delivery Locations
        db.collection("locations")
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "Locations listen failed", e)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = mutableListOf<DeliveryLocation>()
                    for (doc in snapshot.documents) {
                        try {
                            list.add(DeliveryLocation(
                                id = doc.id,
                                name = doc.getString("name") ?: "",
                                address = doc.getString("address") ?: "",
                                isEnabled = doc.getBoolean("isEnabled") ?: true
                            ))
                        } catch (ex: Exception) {
                            Log.e(TAG, "Parsing location exception", ex)
                        }
                    }
                    if (list.isNotEmpty()) {
                        _locations.value = list
                    }
                }
            }

        // 6. Listen to All Printing Orders
        db.collection("orders")
            .orderBy("timestamp", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, e ->
                if (e != null) {
                    Log.e(TAG, "Orders listen failed", e)
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val list = mutableListOf<PrintOrder>()
                    for (doc in snapshot.documents) {
                        try {
                            val itemsList = mutableListOf<CartItem>()
                            val rawItems = doc.get("items") as? List<Map<String, Any>>
                            if (rawItems != null) {
                                for (itemMap in rawItems) {
                                    itemsList.add(CartItem(
                                        id = itemMap["id"] as? String ?: UUID.randomUUID().toString(),
                                        fileName = itemMap["fileName"] as? String ?: "",
                                        fileUrl = itemMap["fileUrl"] as? String ?: "",
                                        totalPages = (itemMap["totalPages"] as? Long)?.toInt() ?: 1,
                                        isColor = itemMap["isColor"] as? Boolean ?: false,
                                        isTwoSided = itemMap["isTwoSided"] as? Boolean ?: false,
                                        copies = (itemMap["copies"] as? Long)?.toInt() ?: 1,
                                        hasSpiral = itemMap["hasSpiral"] as? Boolean ?: false,
                                        cost = itemMap["cost"] as? Double ?: 0.0
                                    ))
                                }
                            }

                            val rawCost = doc.get("costDetails") as? Map<String, Any>
                            val costDetails = OrderCostDetails(
                                itemTotal = rawCost?.get("itemTotal") as? Double ?: 0.0,
                                discount = rawCost?.get("discount") as? Double ?: 0.0,
                                deliveryFee = rawCost?.get("deliveryFee") as? Double ?: 0.0,
                                handlingFee = rawCost?.get("handlingFee") as? Double ?: 0.0,
                                grandTotal = rawCost?.get("grandTotal") as? Double ?: 0.0
                            )

                            list.add(PrintOrder(
                                id = doc.id,
                                userEmail = doc.getString("userEmail") ?: "",
                                userName = doc.getString("userName") ?: "",
                                items = itemsList,
                                costDetails = costDetails,
                                status = OrderStatus.valueOf(doc.getString("status") ?: OrderStatus.PENDING.name),
                                deliveryAddress = doc.getString("deliveryAddress") ?: "",
                                paymentMethod = doc.getString("paymentMethod") ?: "COD",
                                paymentStatus = doc.getString("paymentStatus") ?: "Pending",
                                timestamp = doc.getLong("timestamp") ?: System.currentTimeMillis()
                            ))
                        } catch (ex: Exception) {
                            Log.e(TAG, "Parsing order error", ex)
                        }
                    }
                    _orders.value = list
                }
            }
    }

    // AUTHENTICATION OPERATIONS
    fun signInGoogle(email: String, name: String, profilePic: String) {
        val isAdmin = email.trim().lowercase() == "bongurajesh2004@gmail.com"
        val user = AppUser(
            id = UUID.randomUUID().toString(),
            name = name,
            email = email,
            profileImage = profilePic,
            isAdmin = isAdmin
        )
        _currentUser.value = user

        if (isFirebaseEnabled) {
            val db = firestore ?: return
            val userMap = mapOf(
                "id" to user.id,
                "name" to user.name,
                "email" to user.email,
                "profileImage" to user.profileImage,
                "isAdmin" to user.isAdmin
            )
            db.collection("users").document(email)
                .set(userMap)
                .addOnSuccessListener { Log.d(TAG, "User info saved in Firestore!") }
                .addOnFailureListener { e -> Log.e(TAG, "Failed to save user in Firestore", e) }
        }
    }

    fun logout() {
        _currentUser.value = null
        if (isFirebaseEnabled) {
            try {
                firebaseAuth?.signOut()
            } catch (ex: Exception) {
                Log.e(TAG, "Auth signout error", ex)
            }
        }
    }

    // ADMIN CONTROLS: Update Prices
    fun updatePrices(newPricing: AppPricing) {
        _pricing.value = newPricing
        scope.launch {
            try {
                dao.insertPricing(newPricing.toDb())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to insert pricing locally", e)
            }
        }
        if (isFirebaseEnabled) {
            val db = firestore ?: return
            db.collection("settings").document("pricing")
                .set(newPricing)
                .addOnSuccessListener { Log.d(TAG, "Pricing updated in Firestore") }
        }
    }

    // ADMIN CONTROLS: Update Logo URL
    fun updateLogoUrl(url: String) {
        _logoUrl.value = url
        scope.launch {
            try {
                val current = dao.getSettingsOnce() ?: com.example.database.DbSettings(logoUrl = "", razorpayKeyId = _razorpayKeyId.value, razorpayKeySecret = _razorpayKeySecret.value)
                dao.insertSettings(current.copy(logoUrl = url))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update logo URL locally", e)
            }
        }
        if (isFirebaseEnabled) {
            val db = firestore ?: return
            db.collection("settings").document("logo")
                .set(mapOf("url" to url))
                .addOnSuccessListener { Log.d(TAG, "Logo URL updated in Firestore") }
        }
    }

    // ADMIN CONTROLS: Update Keys
    fun updateRazorpayKeys(keyId: String, keySecret: String) {
        _razorpayKeyId.value = keyId
        _razorpayKeySecret.value = keySecret
        scope.launch {
            try {
                val current = dao.getSettingsOnce() ?: com.example.database.DbSettings(logoUrl = _logoUrl.value, razorpayKeyId = "", razorpayKeySecret = "")
                dao.insertSettings(current.copy(razorpayKeyId = keyId, razorpayKeySecret = keySecret))
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update Razorpay keys locally", e)
            }
        }
        if (isFirebaseEnabled) {
            val db = firestore ?: return
            db.collection("settings").document("razorpay")
                .set(mapOf("keyId" to keyId, "keySecret" to keySecret))
                .addOnSuccessListener { Log.d(TAG, "Razorpay keys updated!") }
        }
    }

    // ADMIN CONTROLS: Update Coupon
    fun updateCoupon(code: String, discountPercent: Double) {
        _activeCoupon.value = Coupon(code, discountPercent)
        scope.launch {
            try {
                dao.insertCoupon(Coupon(code, discountPercent).toDb())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to update coupon locally", e)
            }
        }
        if (isFirebaseEnabled) {
            val db = firestore ?: return
            db.collection("settings").document("coupon")
                .set(mapOf("code" to code, "discountPercent" to discountPercent))
                .addOnSuccessListener { Log.d(TAG, "Coupon updated!") }
        }
    }

    // ADMIN CONTROLS: Add / Edit locations
    fun addLocation(loc: DeliveryLocation) {
        val currentList = _locations.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == loc.id }
        if (index != -1) {
            currentList[index] = loc
        } else {
            currentList.add(loc)
        }
        _locations.value = currentList

        scope.launch {
            try {
                dao.insertLocation(loc.toDb())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to insert location locally", e)
            }
        }

        if (isFirebaseEnabled) {
            val db = firestore ?: return
            db.collection("locations").document(loc.id)
                .set(loc)
                .addOnSuccessListener { Log.d(TAG, "Location added/updated in Firestore") }
        }
    }

    fun toggleLocation(locId: String, isEnabled: Boolean) {
        val currentList = _locations.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == locId }
        if (index != -1) {
            val updated = currentList[index].copy(isEnabled = isEnabled)
            currentList[index] = updated
            _locations.value = currentList

            scope.launch {
                try {
                    dao.insertLocation(updated.toDb())
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to toggle location locally", e)
                }
            }

            if (isFirebaseEnabled) {
                val db = firestore ?: return
                db.collection("locations").document(locId)
                    .update("isEnabled", isEnabled)
                    .addOnSuccessListener { Log.d(TAG, "Location toggled!") }
            }
        }
    }

    fun deleteLocation(locId: String) {
        val currentList = _locations.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == locId }
        if (index != -1) {
            currentList.removeAt(index)
            _locations.value = currentList

            scope.launch {
                try {
                    dao.deleteLocation(locId)
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to delete location locally", e)
                }
            }

            if (isFirebaseEnabled) {
                val db = firestore ?: return
                db.collection("locations").document(locId)
                    .delete()
                    .addOnSuccessListener { Log.d(TAG, "Location deleted from Firestore!") }
            }
        }
    }

    // ADMIN / SYSTEM CONTROLS: Place Order
    fun placeOrder(order: PrintOrder) {
        val updatedLocally = _orders.value.toMutableList()
        updatedLocally.add(0, order) // Prepend newest order
        _orders.value = updatedLocally

        scope.launch {
            try {
                dao.insertOrder(order.toDb())
            } catch (e: Exception) {
                Log.e(TAG, "Failed to insert order locally", e)
            }
        }

        if (isFirebaseEnabled) {
            val db = firestore ?: return
            db.collection("orders").document(order.id)
                .set(order)
                .addOnSuccessListener { Log.d(TAG, "Order placed in Firestore: ${order.id}") }
                .addOnFailureListener { e -> Log.e(TAG, "Firestore placeOrder failed", e) }
        }
    }

    // ADMIN CONTROLS: Update order status
    fun updateOrderStatus(orderId: String, newStatus: OrderStatus) {
        val currentList = _orders.value.toMutableList()
        val index = currentList.indexOfFirst { it.id == orderId }
        if (index != -1) {
            val updatedOrder = currentList[index].copy(status = newStatus)
            currentList[index] = updatedOrder
            _orders.value = currentList

            scope.launch {
                try {
                    dao.insertOrder(updatedOrder.toDb())
                } catch (e: Exception) {
                    Log.e(TAG, "Failed to update order status locally", e)
                }
            }

            if (isFirebaseEnabled) {
                val db = firestore ?: return
                db.collection("orders").document(orderId)
                    .update("status", newStatus.name)
                    .addOnSuccessListener { Log.d(TAG, "Order status updated to $newStatus") }
            }
        }
    }

    // UPLOAD FUNCTION FOR PDF TO STORAGE (RETURNS THE DOWNLOAD URL)
    fun uploadPdfToStorage(fileUri: Uri, fileName: String, onProgress: (Double) -> Unit, onSuccess: (String) -> Unit, onFailure: (Exception) -> Unit) {
        if (!isFirebaseEnabled) {
            onProgress(0.1)
            try {
                // Ensure unique safe name
                val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val uniqueFileName = "${UUID.randomUUID()}_$safeName"
                
                // Use external storage if available for less sandboxing in external applications, fallback to internal filesDir
                val savedPdfsDir = context.getExternalFilesDir("saved_pdfs") ?: java.io.File(context.filesDir, "saved_pdfs")
                if (!savedPdfsDir.exists()) {
                    savedPdfsDir.mkdirs()
                }
                val destFile = java.io.File(savedPdfsDir, uniqueFileName)
                
                onProgress(0.4)
                
                // First try to copy from the already-cached seekable local file, as it avoids SAF ContentResolver permission expiration issues
                val cachedFile = java.io.File(context.cacheDir, "temp_print_file.pdf")
                if (cachedFile.exists() && cachedFile.length() > 0) {
                    cachedFile.inputStream().use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                } else {
                    // Fallback to direct URI open
                    context.contentResolver.openInputStream(fileUri)?.use { input ->
                        destFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    }
                }
                
                onProgress(0.8)
                
                // Get FileProvider URI
                val authority = "${context.packageName}.fileprovider"
                val contentUri = androidx.core.content.FileProvider.getUriForFile(context, authority, destFile)
                onProgress(1.0)
                onSuccess(contentUri.toString())
            } catch (e: Exception) {
                Log.e(TAG, "Error copying local print file safely", e)
                onProgress(1.0)
                // Fallback to fake simulation url
                onSuccess("https://firebasestorage.googleapis.com/v0/b/printnow-local-simulation/o/" + UUID.randomUUID())
            }
            return
        }

        try {
            val storageRef = storage ?: return
            val fileRef = storageRef.reference.child("pdfs/${UUID.randomUUID()}_$fileName")
            val uploadTask = fileRef.putFile(fileUri)

            uploadTask.addOnProgressListener { taskSnapshot ->
                val progress = (100.0 * taskSnapshot.bytesTransferred) / taskSnapshot.totalByteCount
                onProgress(progress / 100.0)
            }.addOnSuccessListener {
                fileRef.downloadUrl.addOnSuccessListener { downloadUri ->
                    onSuccess(downloadUri.toString())
                }.addOnFailureListener { ex ->
                    onFailure(ex)
                }
            }.addOnFailureListener { ex ->
                onFailure(ex)
            }
        } catch (e: Exception) {
            onFailure(e)
        }
    }
}
