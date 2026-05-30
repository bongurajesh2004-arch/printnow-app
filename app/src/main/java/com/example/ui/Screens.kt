package com.example.ui

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.example.models.*
import com.example.viewmodels.PrintNowViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

// Main View Router
@OptIn(ExperimentalAnimationApi::class)
@Composable
fun PrintNowApp(viewModel: PrintNowViewModel = viewModel()) {
    val currentUser by viewModel.currentUser.collectAsState()
    var currentScreen by remember { mutableStateOf("login") }

    val customUserName by viewModel.customUserName.collectAsState()
    val userPhone by viewModel.userPhone.collectAsState()
    val userRollNo by viewModel.userRollNo.collectAsState()

    // Navigation trigger on login
    LaunchedEffect(currentUser) {
        if (currentUser != null) {
            currentScreen = "home"
        } else {
            currentScreen = "login"
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = currentScreen,
            transitionSpec = {
                fadeIn() with fadeOut()
            }
        ) { screen ->
            when (screen) {
                "login" -> LoginScreen(viewModel)
                "home" -> HomeScreen(
                    viewModel = viewModel,
                    onNavigateToCart = { currentScreen = "cart" },
                    onNavigateToOrders = { currentScreen = "orders" },
                    onNavigateToAdmin = { if (currentUser?.isAdmin == true) currentScreen = "admin" }
                )
                "cart" -> CartScreen(
                    viewModel = viewModel,
                    onBack = { currentScreen = "home" },
                    onNavigateToOrders = { currentScreen = "orders" },
                    onNavigateToHome = { currentScreen = "home" },
                    onNavigateToAdmin = { if (currentUser?.isAdmin == true) currentScreen = "admin" }
                )
                "orders" -> OrdersScreen(
                    viewModel = viewModel,
                    onBack = { currentScreen = "home" },
                    onNavigateToCart = { currentScreen = "cart" },
                    onNavigateToHome = { currentScreen = "home" },
                    onNavigateToAdmin = { if (currentUser?.isAdmin == true) currentScreen = "admin" }
                )
                "admin" -> {
                    if (currentUser?.isAdmin == true) {
                        AdminPanelScreen(
                            viewModel = viewModel,
                            onBack = { currentScreen = "home" },
                            onNavigateToCart = { currentScreen = "cart" },
                            onNavigateToOrders = { currentScreen = "orders" },
                            onNavigateToHome = { currentScreen = "home" }
                        )
                    } else {
                        currentScreen = "home"
                    }
                }
            }
        }

        if (currentUser != null && !viewModel.isProfileComplete()) {
            UserProfileDialog(
                currentName = if (customUserName.isNotEmpty()) customUserName else (currentUser?.name ?: ""),
                currentPhone = userPhone,
                currentRollNo = userRollNo,
                onDismiss = {
                    // Preclude dismissal to enforce registration
                },
                onSave = { name, phone, rollNo ->
                    viewModel.saveUserProfile(name, phone, rollNo)
                },
                onLogout = {
                    viewModel.handleLogout()
                }
            )
        }
    }
}

// -----------------------------------------------------------------------------
// 1. LOGIN SCREEN WITH SIMULATED GOOGLE DIALOG
// -----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LoginScreen(viewModel: PrintNowViewModel) {
    var showDialog by remember { mutableStateOf(false) }

    // Email Password States (Blinkit Premium Integration)
    var isSignUpMode by remember { mutableStateOf(false) }
    var emailInput by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var authError by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = Modifier.fillMaxSize()
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color.White) // Bright white background for crisp clean visuals
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Spacer(modifier = Modifier.height(40.dp))

            // App Icon Graphic
            Box(
                modifier = Modifier
                    .size(100.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color(0xFFEBF7ED)) // Soft green container
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Print,
                    contentDescription = "PrintNow Logo",
                    tint = Color(0xFF0C831F),
                    modifier = Modifier.size(64.dp)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "PrintNow",
                fontSize = 32.sp,
                fontWeight = FontWeight.Black,
                color = Color(0xFF1C1C1C)
            )

            Text(
                text = "Document Printing & Next-Day Delivery",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1C1C1C),
                modifier = Modifier.padding(horizontal = 24.dp),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(40.dp))

            // Google Button
            Card(
                onClick = { showDialog = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .padding(horizontal = 32.dp),
                shape = RoundedCornerShape(28.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color.White
                ),
                border = BorderStroke(width = 1.2.dp, color = Color(0xFFE0E0E0)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    // Simulated Google Icon / Symbol
                    Icon(
                        imageVector = Icons.Default.AccountCircle,
                        contentDescription = "Google Icon",
                        tint = Color(0xFF0C831F),
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Continue with Google",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1C1C1C)
                    )
                }
            }

            // Divider Section (Thin high contrast lines)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Divider(modifier = Modifier.weight(1f), color = Color(0xFFE0E0E0))
                Text(
                    text = "OR SIGN IN WITH EMAIL",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1C1C1C),
                    modifier = Modifier.padding(horizontal = 10.dp)
                )
                Divider(modifier = Modifier.weight(1f), color = Color(0xFFE0E0E0))
            }

            // Email & Password Card Container
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.2.dp, Color(0xFFE0E0E0)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp)
                ) {
                    Text(
                        text = if (isSignUpMode) "Create an Account" else "Log In to PrintNow",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF1C1C1C),
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    if (isSignUpMode) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it },
                            label = { Text("Full Name", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C)) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("Email Address", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = { passwordInput = it },
                        label = { Text("Password", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C)) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                    )

                    authError?.let { err ->
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(err, color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (!emailInput.contains("@") || !emailInput.contains(".")) {
                                authError = "Please enter a valid email address."
                                return@Button
                            }
                            if (passwordInput.length < 4) {
                                authError = "Password must be at least 4 characters long."
                                return@Button
                            }
                            authError = null
                            val finalName = if (isSignUpMode) nameInput.trim() else ""
                            val resolvedName = finalName.ifEmpty { emailInput.substringBefore("@") }
                            
                            viewModel.signInUser(
                                email = emailInput.trim(),
                                name = resolvedName,
                                profilePic = ""
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0C831F)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (isSignUpMode) "Sign Up & Continue" else "Log In",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    TextButton(
                        onClick = {
                            isSignUpMode = !isSignUpMode
                            authError = null
                        },
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    ) {
                        Text(
                            text = if (isSignUpMode) "Already have an account? Log In" else "New to PrintNow? Create an Account",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0C831F)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    // High Fidelity Google Autocomplete Selector
    if (showDialog) {
        Dialog(onDismissRequest = { showDialog = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Text(
                        text = "Choose an account",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1C1C1C),
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    Text(
                        text = "to continue to PrintNow",
                        fontSize = 14.sp,
                        color = Color(0xFF1C1C1C),
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )

                    Divider()

                    // Account 1: Admin
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.signInUser(
                                    email = "bongurajesh2004@gmail.com",
                                    name = "Bongu Rajesh",
                                    profilePic = ""
                                )
                                showDialog = false
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                               .clip(CircleShape)
                                .background(Color(0xFFE3F2FD)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("BR", fontWeight = FontWeight.Bold, color = Color(0xFF1E88E5))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Bongu Rajesh (Admin)", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1C1C1C))
                            Text("bongurajesh2004@gmail.com", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1C1C1C))
                        }
                    }

                    Divider()

                    // Account 2: Regular Customer
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                viewModel.signInUser(
                                    email = "john.doe@gmail.com",
                                    name = "John Doe",
                                    profilePic = ""
                                )
                                showDialog = false
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEDE7F6)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("JD", fontWeight = FontWeight.Bold, color = Color(0xFF5E35B1))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("John Doe", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1C1C1C))
                            Text("john.doe@gmail.com", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF1C1C1C))
                        }
                    }

                    Divider()

                    // Account 3: Custom Login entry
                    var customEmail by remember { mutableStateOf("") }
                    var customName by remember { mutableStateOf("") }
                    var showCustomEntry by remember { mutableStateOf(false) }

                    if (!showCustomEntry) {
                        TextButton(
                            onClick = { showCustomEntry = true },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Use another account")
                        }
                    } else {
                        Spacer(modifier = Modifier.height(12.dp))
                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it },
                            label = { Text("Name") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customEmail,
                            onValueChange = { customEmail = it },
                            label = { Text("Google Email") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(
                            onClick = {
                                if (customEmail.isNotEmpty()) {
                                    viewModel.signInUser(
                                        email = customEmail,
                                        name = customName.ifEmpty { "User" },
                                        profilePic = ""
                                    )
                                    showDialog = false
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = customEmail.contains("@")
                        ) {
                            Text("Add & Sign In")
                        }
                    }
                }
            }
        }
    }
}

// -----------------------------------------------------------------------------
// 2. MAIN HOME SCREEN
// -----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    viewModel: PrintNowViewModel,
    onNavigateToCart: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToAdmin: () -> Unit
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val pricing by viewModel.pricing.collectAsState()
    val logoUrl by viewModel.logoUrl.collectAsState()
    val locations by viewModel.locations.collectAsState()
    val selectedLocation by viewModel.selectedLocation.collectAsState()
    val isPdfValid by viewModel.isPdfValid.collectAsState()
    val pdfUriState by viewModel.pdfUri.collectAsState()
    val pdfName by viewModel.pdfName.collectAsState()
    val pdfPages by viewModel.pdfTotalPages.collectAsState()
    val uploadProgress by viewModel.uploadProgress.collectAsState()
    val cart by viewModel.cart.collectAsState()
    val uploadedFileUrl by viewModel.uploadedFileUrl.collectAsState()
    val context = LocalContext.current

    // Helper to open PDF files (both Uri or web URLs)
    val openPdfFile: (Uri?, String) -> Unit = { uri, webUrl ->
        try {
            if (uri != null) {
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/pdf")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            } else if (webUrl.isNotEmpty()) {
                val parsedUri = Uri.parse(webUrl)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (webUrl.startsWith("content://") || webUrl.startsWith("file://")) {
                        setDataAndType(parsedUri, "application/pdf")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    } else {
                        setDataAndType(parsedUri, "application/pdf")
                    }
                }
                context.startActivity(intent)
            } else {
                Toast.makeText(context, "No PDF file loaded yet", Toast.LENGTH_SHORT).show()
            }
        } catch (e: Exception) {
            try {
                val fallbackUri = uri ?: Uri.parse(webUrl)
                val intent = Intent(Intent.ACTION_VIEW, fallbackUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    if (fallbackUri.toString().startsWith("content://")) {
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                }
                context.startActivity(intent)
            } catch (e2: Exception) {
                Toast.makeText(context, "No PDF viewer application found", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val customUserName by viewModel.customUserName.collectAsState()
    val userPhone by viewModel.userPhone.collectAsState()
    val userRollNo by viewModel.userRollNo.collectAsState()

    var showLocationSelector by remember { mutableStateOf(false) }
    var showPrintOptionsDialog by remember { mutableStateOf(false) }
    var showProfileEditDialog by remember { mutableStateOf(false) }

    // Standard document picker trigger
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            viewModel.selectAndProcessPdf(uri)
        }
    }

    // Automatically pop open configurations if a valid PDF was processed
    LaunchedEffect(isPdfValid) {
        if (isPdfValid == true) {
            showPrintOptionsDialog = true
        }
    }

    val userInitials = remember(currentUser) {
        val emailPrefix = currentUser?.email?.substringBefore("@") ?: ""
        if (emailPrefix.length >= 2) {
            emailPrefix.take(2).uppercase()
        } else if (emailPrefix.isNotEmpty()) {
            emailPrefix.uppercase()
        } else {
            "BR"
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = if (currentUser?.isAdmin == true) {
                            Modifier.clickable { onNavigateToAdmin() }
                        } else {
                            Modifier
                        }
                    ) {
                        // Branding Logo
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0C831F)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (logoUrl.isNotEmpty()) {
                                AsyncImage(
                                    model = if (logoUrl.startsWith("/")) java.io.File(logoUrl) else logoUrl,
                                    contentDescription = "Logo",
                                    modifier = Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop
                                )
                            } else {
                                Text(
                                    text = "P",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 20.sp
                                )
                            }
                        }
                        Text(
                            text = "PrintNow",
                            fontWeight = FontWeight.Black,
                            fontSize = 20.sp,
                            color = Color(0xFF1C1C1C)
                        )
                    }
                },
                actions = {
                    // Profile Avatar (Clicking opens profile edit dialog)
                    Box(
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFFEF7D2))
                            .border(width = 1.2.dp, color = Color(0xFFF7C244), shape = CircleShape)
                            .clickable { showProfileEditDialog = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = userInitials,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1C1C1C)
                        )
                    }
                }
            )
        },
        bottomBar = {
            GeometricBottomBar(
                currentRoute = "home",
                isAdmin = currentUser?.isAdmin == true,
                onNavigateToHome = {},
                onNavigateToOrders = onNavigateToOrders,
                onNavigateToCart = onNavigateToCart,
                onNavigateToAdmin = onNavigateToAdmin
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
        ) {
            // Delivery Location Banner (Geometric Capsule)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                color = Color(0xFFEBF7ED),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(width = 1.2.dp, color = Color(0x660C831F))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⚡", fontSize = 24.sp, modifier = Modifier.padding(end = 8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = selectedLocation?.name ?: "No Location Selected",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF1C1C1C)
                        )
                        Text(
                            text = selectedLocation?.address ?: "Tap '▼' to select delivery point",
                            fontSize = 12.sp,
                            color = Color(0xFF1C1C1C),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { showLocationSelector = true }) {
                        Text("▼", fontSize = 12.sp, color = Color(0xFF0C831F))
                    }
                }
            }

            // Pricing Headline
            Text(
                text = "Printing Costs",
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1D1B20),
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
            )

            // Balanced Two-Box Modern Print Rates
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // BOX 1: Black & White
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(width = 1.2.dp, color = Color(0xFFE0E0E0)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF1D1B20),
                            modifier = Modifier.padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = "B&W 📄",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        // 1 Side (Single Side)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "1-Side",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹${"%.2f".format(pricing.oneSidePriceBW)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF1D1B20)
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            thickness = 1.dp,
                            color = Color(0xFFEEEEEE)
                        )

                        // 2 Side (Double Side)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "2-Side",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹${"%.2f".format(pricing.twoSidePriceBW)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF1D1B20)
                            )
                        }
                    }
                }

                // BOX 2: Color
                Card(
                    modifier = Modifier.weight(1f),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(width = 1.2.dp, color = Color(0xFF0C831F).copy(alpha = 0.3f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color(0xFF0C831F),
                            modifier = Modifier.padding(bottom = 12.dp)
                        ) {
                            Text(
                                text = "Color 🎨",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        // 1 Side (Single Side)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "1-Side",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹${"%.2f".format(pricing.oneSidePriceColor)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0C831F)
                            )
                        }

                        HorizontalDivider(
                            modifier = Modifier.padding(vertical = 10.dp),
                            thickness = 1.dp,
                            color = Color(0xFFEEEEEE)
                        )

                        // 2 Side (Double Side)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "2-Side",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.Gray
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "₹${"%.2f".format(pricing.twoSidePriceColor)}",
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Black,
                                color = Color(0xFF0C831F)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Spiral Binding Sponsoring Ribbon
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🌀", fontSize = 18.sp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Spiral Binding",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = Color(0xFF1D1B20)
                    )
                }
                Text(
                    text = "₹${"%.2f".format(pricing.spiralPrice)}",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF0C831F)
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // PDF FILE SELECTOR CARD (Blinkit Fresh Green Dashed style container)
            Card(
                onClick = { filePickerLauncher.launch("application/pdf") },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(
                    containerColor = Color(0xFFEBF7ED)
                ),
                border = BorderStroke(2.dp, Color(0xFF0C831F))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp, horizontal = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF0C831F)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Upload indicator",
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "Upload PDF",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1C1C1C)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Maximum file size 25MB",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0C831F)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Instant Demo Trigger Capsule (Radiant Quick Action)
            Surface(
                onClick = { viewModel.loadDemoPdf() },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                color = Color(0xFFF7C244),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, Color(0xFFE0A800))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("⚡", fontSize = 18.sp, modifier = Modifier.padding(end = 6.dp))
                    Text(
                        text = "Instant Demo: Tap to use with sample document",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF1C1C1C)
                    )
                }
            }

            // PDF Upload Statuses (Processing, Success, Invalid)
            if (isPdfValid == true && pdfName.isNotEmpty()) {
                Spacer(modifier = Modifier.height(16.dp))
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = Color(0xFFF0FDF4)
                    ),
                    border = BorderStroke(2.dp, Color(0xFF0C831F))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { openPdfFile(pdfUriState, uploadedFileUrl) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFDCFCE7)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = "Uploaded PDF Document",
                                    tint = Color(0xFF0C831F),
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            
                            Spacer(modifier = Modifier.width(16.dp))
                            
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pdfName,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFF1B4332),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "$pdfPages Pages • Tap to Open & View PDF 📄",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF2D6A4F)
                                )
                            }
                            
                            IconButton(onClick = { openPdfFile(pdfUriState, uploadedFileUrl) }) {
                                Icon(
                                    imageVector = Icons.Default.Visibility,
                                    contentDescription = "View PDF",
                                    tint = Color(0xFF0C831F),
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        
                        Spacer(modifier = Modifier.height(12.dp))
                        
                        Button(
                            onClick = { showPrintOptionsDialog = true },
                            modifier = Modifier.fillMaxWidth().height(40.dp),
                            shape = RoundedCornerShape(8.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0C831F))
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Configure Print Settings", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (isPdfValid == false) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Error, contentDescription = "Error", tint = MaterialTheme.colorScheme.error)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Invalid PDF", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                            Text("The selected document was invalid. Please upload another file.", fontSize = 13.sp)
                        }
                    }
                }
            }

            if (uploadProgress > 0.0 && uploadProgress < 1.0) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(modifier = Modifier.width(12.dp))
                            Text("Uploading: $pdfName", fontWeight = FontWeight.Bold)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = uploadProgress.toFloat(),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(40.dp))
        }
    }

    // CHANGE LOCATION DIALOG
    if (showLocationSelector) {
        Dialog(onDismissRequest = { showLocationSelector = false }) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Select Location",
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    val enabledLocs = locations.filter { it.isEnabled }
                    if (enabledLocs.isEmpty()) {
                        Text("No locations enabled. Create one in the admin panel.")
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.heightIn(max = 240.dp)
                        ) {
                            items(enabledLocs) { loc ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            viewModel.changeSelectedLocation(loc)
                                            showLocationSelector = false
                                        },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selectedLocation?.id == loc.id)
                                            MaterialTheme.colorScheme.primaryContainer
                                        else
                                            MaterialTheme.colorScheme.surfaceVariant
                                    )
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Text(loc.name, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                                        Text(loc.address, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showLocationSelector = false }) {
                            Text("Close")
                        }
                    }
                }
            }
        }
    }

    // PROFILE EDIT DIALOG COMPONENT
    if (showProfileEditDialog) {
        UserProfileDialog(
            currentName = if (customUserName.isNotEmpty()) customUserName else (currentUser?.name ?: ""),
            currentPhone = userPhone,
            currentRollNo = userRollNo,
            onDismiss = { showProfileEditDialog = false },
            onSave = { name, phone, rollNo ->
                viewModel.saveUserProfile(name, phone, rollNo)
            },
            onLogout = {
                viewModel.handleLogout()
            }
        )
    }

    // PRINT OPTIONS DIALOG COMPONENT
    if (showPrintOptionsDialog && isPdfValid == true) {
        Dialog(onDismissRequest = { showPrintOptionsDialog = false }) {
            val isColor by viewModel.isColor.collectAsState()
            val isTwoSided by viewModel.isTwoSided.collectAsState()
            val copies by viewModel.copies.collectAsState()
            val hasSpiral by viewModel.hasSpiral.collectAsState()
            val pdfUriState by viewModel.pdfUri.collectAsState()

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Configure Print Options",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    // Title section
                    Text("File: $pdfName", fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("$pdfPages Pages", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)

                    Spacer(modifier = Modifier.height(16.dp))

                    // PDF Live Pages Preview Block
                    val pdfUriStateVal = pdfUriState
                    if (pdfUriStateVal != null || uploadedFileUrl.isNotEmpty()) {
                        Text("Page Preview:", fontSize = 12.sp, color = Color(0xFF1C1C1C), fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 6.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(130.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.White)
                                .border(1.5.dp, Color(0xFF0C831F))
                                .clickable {
                                    openPdfFile(pdfUriStateVal, uploadedFileUrl)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (pdfUriStateVal != null) {
                                PdfPageThumbnail(uri = pdfUriStateVal)
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Default.Description,
                                        contentDescription = "Demo PDF",
                                        tint = Color(0xFF0C831F),
                                        modifier = Modifier.size(36.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text("Demo Document loaded", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2D6A4F))
                                    Text("Tap to view demo PDF file", fontSize = 11.sp, color = Color.Gray)
                                }
                            }
                        }
                        Text(
                            text = "💡 Tap preview block above to open and view the full PDF",
                            fontSize = 11.sp,
                            color = Color.Gray,
                            modifier = Modifier.padding(top = 4.dp).align(Alignment.CenterHorizontally)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Options: color
                    Text("Print Color", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = !isColor,
                            onClick = { viewModel.updateConfigColor(false) },
                            label = { Text("Black & White") },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilterChip(
                            selected = isColor,
                            onClick = { viewModel.updateConfigColor(true) },
                            label = { Text("Color") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Options: Sidedness
                    Text("Print Sidedness", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = !isTwoSided,
                            onClick = { viewModel.updateConfigTwoSided(false) },
                            label = { Text("One Side") },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilterChip(
                            selected = isTwoSided,
                            onClick = { viewModel.updateConfigTwoSided(true) },
                            label = { Text("Two Side") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Spiral Binding Choice
                    Text("Spiral Binding", fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth()) {
                        FilterChip(
                            selected = !hasSpiral,
                            onClick = { viewModel.updateConfigSpiral(false) },
                            label = { Text("None") },
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        FilterChip(
                            selected = hasSpiral,
                            onClick = { viewModel.updateConfigSpiral(true) },
                            label = { Text("Spiral Binding") },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Quantity selectors
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Copies", fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { viewModel.updateConfigCopies(copies - 1) }) {
                                Icon(Icons.Default.Remove, "less")
                            }
                            Text(
                                copies.toString(),
                                fontWeight = FontWeight.Black,
                                fontSize = 18.sp,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            IconButton(onClick = { viewModel.updateConfigCopies(copies + 1) }) {
                                Icon(Icons.Default.Add, "more")
                            }
                        }
                    }

                    Divider(modifier = Modifier.padding(vertical = 12.dp))

                    // Show live subtotal
                    val currentPrice = viewModel.calculateCost(pdfPages, copies, isColor, isTwoSided, hasSpiral)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("TOTAL COST", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text(
                            text = "₹${"%.2f".format(currentPrice)}",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Action buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        OutlinedButton(
                            onClick = { showPrintOptionsDialog = false },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cancel")
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Button(
                            onClick = {
                                showPrintOptionsDialog = false
                                viewModel.addCurrentItemToCart()
                                onNavigateToCart()
                            },
                            modifier = Modifier.weight(1.2f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0C831F))
                        ) {
                            Text("Proceed", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// Sub-Component for Pricing Info
@Composable
fun PricingCard(title: String, price: Double, icon: androidx.compose.ui.graphics.vector.ImageVector, isColorIcon: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isColorIcon) Color(0xFFE91E63) else Color(0xFF1C1C1C)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Text(title, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF1C1C1C))
            }
            Text(
                text = "₹${"%.2f".format(price)}${if (price > 0 && !title.contains("Spiral")) "/page" else ""}",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

// Native PDF first-page renderer using android.graphics.pdf.PdfRenderer
@Composable
fun PdfPageThumbnail(uri: Uri) {
    val context = LocalContext.current
    var bitmapState by remember(uri) { mutableStateOf<Bitmap?>(null) }
    var hasException by remember { mutableStateOf(false) }

    LaunchedEffect(uri) {
        withContext(Dispatchers.IO) {
            var parcelFileDescriptor: android.os.ParcelFileDescriptor? = null
            var pdfRenderer: android.graphics.pdf.PdfRenderer? = null
            var page: android.graphics.pdf.PdfRenderer.Page? = null
            try {
                val tempFile = java.io.File(context.cacheDir, "temp_print_file.pdf")
                var canOpen = false
                if (tempFile.exists() && tempFile.length() >= 4) {
                    val hasSignature = tempFile.inputStream().use { input ->
                        val header = ByteArray(4)
                        val read = input.read(header)
                        read == 4 && header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() && header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte()
                    }
                    if (hasSignature) {
                        parcelFileDescriptor = android.os.ParcelFileDescriptor.open(tempFile, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                        canOpen = true
                    }
                }
                
                if (!canOpen) {
                    val isValidUriPdf = try {
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            val header = ByteArray(4)
                            val read = input.read(header)
                            read == 4 && header[0] == '%'.code.toByte() && header[1] == 'P'.code.toByte() && header[2] == 'D'.code.toByte() && header[3] == 'F'.code.toByte()
                        } ?: false
                    } catch (t: Throwable) {
                        false
                    }
                    if (isValidUriPdf) {
                        parcelFileDescriptor = context.contentResolver.openFileDescriptor(uri, "r")
                    }
                }

                if (parcelFileDescriptor != null) {
                    pdfRenderer = android.graphics.pdf.PdfRenderer(parcelFileDescriptor)
                    if (pdfRenderer.pageCount > 0) {
                        page = pdfRenderer.openPage(0)
                        // Make a reasonably sized bitmap to render onto
                        val width = (page.width * 0.5f).toInt().coerceAtLeast(300)
                        val height = (page.height * 0.5f).toInt().coerceAtLeast(400)
                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        // Fill white background before rendering
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, android.graphics.pdf.PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        withContext(Dispatchers.Main) {
                            bitmapState = bitmap
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e("PdfPageThumbnail", "Could not render pdf preview page", t)
                withContext(Dispatchers.Main) {
                    hasException = true
                }
            } finally {
                try {
                    page?.close()
                } catch (ignored: Throwable) {}
                try {
                    pdfRenderer?.close()
                } catch (ignored: Throwable) {}
                try {
                    parcelFileDescriptor?.close()
                } catch (ignored: Throwable) {}
            }
        }
    }

    val currentBitmap = bitmapState
    if (currentBitmap != null) {
        Image(
            bitmap = currentBitmap.asImageBitmap(),
            contentDescription = "PDF File Page Preview",
            modifier = Modifier.fillMaxHeight(),
            contentScale = ContentScale.Fit
        )
    } else if (hasException) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(Icons.Default.Description, "pdf icon", modifier = Modifier.size(24.dp), tint = Color(0xFF1D1B20))
            Text("Preview unavailable", fontSize = 11.sp, color = Color(0xFF1D1B20), fontWeight = FontWeight.Bold)
        }
    } else {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
    }
}

// -----------------------------------------------------------------------------
// 3. CART PAGE SCREEN
// -----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    viewModel: PrintNowViewModel,
    onBack: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToHome: () -> Unit = onBack,
    onNavigateToAdmin: () -> Unit = {}
) {
    val cart by viewModel.cart.collectAsState()
    val pricing by viewModel.pricing.collectAsState()
    val appliedCoupon by viewModel.appliedCouponCode.collectAsState()
    val discountPercent by viewModel.appliedCouponDiscountPercent.collectAsState()
    val couponError by viewModel.couponError.collectAsState()
    val selectedLocation by viewModel.selectedLocation.collectAsState()
    val isPlacingOrder by viewModel.isPlacingOrder.collectAsState()
    val currentUser by viewModel.currentUser.collectAsState()

    val customUserName by viewModel.customUserName.collectAsState()
    val userPhone by viewModel.userPhone.collectAsState()
    val userRollNo by viewModel.userRollNo.collectAsState()

    var couponInput by remember { mutableStateOf("") }
    var showPaymentSelectorStep by remember { mutableStateOf(false) }
    var showProfileGateDialog by remember { mutableStateOf(false) }

    val costD = viewModel.getOrderCostDetails()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Cart", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateToHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "back")
                    }
                }
            )
        },
        bottomBar = {
            GeometricBottomBar(
                currentRoute = "cart",
                isAdmin = currentUser?.isAdmin == true,
                onNavigateToHome = onNavigateToHome,
                onNavigateToOrders = onNavigateToOrders,
                onNavigateToCart = {},
                onNavigateToAdmin = onNavigateToAdmin
            )
        }
    ) { padding ->
        if (cart.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Default.ShoppingCart, "empty cart", modifier = Modifier.size(64.dp), tint = Color(0xFF0C831F))
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("Your cart is empty", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(onClick = onBack) {
                        Text("Add Documents Now")
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background)
            ) {
                // List of cart items
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(cart) { item ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Description,
                                            contentDescription = "pdf file icon",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(36.dp)
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                item.fileName,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                "${item.totalPages} Pages • ${if (item.isColor) "Color" else "B&W"} • ${if (item.isTwoSided) "Two Side" else "One Side"}",
                                                fontSize = 12.sp,
                                                color = Color(0xFF1C1C1C),
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (item.hasSpiral) {
                                                Text("Spiral Bound", fontSize = 11.sp, color = Color(0xFF0C831F), fontWeight = FontWeight.Black)
                                            }
                                        }
                                    }
                                    IconButton(onClick = { viewModel.removeCartItem(item.id) }) {
                                        Icon(Icons.Default.Delete, "Delete item", tint = Color(0xFFD32F2F))
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // Quantity selector
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Card(
                                            onClick = { viewModel.updateCartItemQuantity(item.id, -1) },
                                            shape = RoundedCornerShape(4.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Icon(Icons.Default.Remove, "less quantity", modifier = Modifier.size(24.dp))
                                        }
                                        Text(
                                            item.copies.toString(),
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            fontWeight = FontWeight.Bold
                                        )
                                        Card(
                                            onClick = { viewModel.updateCartItemQuantity(item.id, 1) },
                                            shape = RoundedCornerShape(4.dp),
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            Icon(Icons.Default.Add, "more quantity", modifier = Modifier.size(24.dp))
                                        }
                                    }

                                    Text(
                                        "₹${"%.2f".format(item.cost)}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))

                        // Coupon selection box
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Apply Coupon", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = couponInput,
                                        onValueChange = { couponInput = it },
                                        placeholder = { Text("Code") },
                                        modifier = Modifier.weight(1f),
                                        singleLine = true
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Button(onClick = { viewModel.applyCoupon(couponInput) }) {
                                        Text("Apply")
                                    }
                                }

                                if (discountPercent > 0.0) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = "Discount of $discountPercent% successfully applied!",
                                        color = Color(0xFF4CAF50),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                } else if (couponError != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = couponError ?: "",
                                        color = Color.Red,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(8.dp))

                        // Bill Details Receipt
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                Text("Bill Details", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                Spacer(modifier = Modifier.height(12.dp))

                                ReceiptRow("Item Total", costD.itemTotal)
                                if (costD.discount > 0) {
                                    ReceiptRow("Discount applied", -costD.discount, isHighlight = true)
                                }
                                ReceiptRow("Delivery Charge", costD.deliveryFee)
                                ReceiptRow("Handling Charge", costD.handlingFee)

                                Divider(modifier = Modifier.padding(vertical = 8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Grand Total", fontWeight = FontWeight.Black, fontSize = 16.sp)
                                    Text("₹${"%.2f".format(costD.grandTotal)}", fontWeight = FontWeight.Black, fontSize = 18.sp, color = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                // Proceed checkout strip
                Surface(
                    tonalElevation = 8.dp,
                    shadowElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Delivering to ${selectedLocation?.name ?: "address"}",
                            fontSize = 12.sp,
                            color = Color(0xFF1C1C1C),
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Button(
                            onClick = {
                                if (viewModel.isProfileComplete()) {
                                    showPaymentSelectorStep = true
                                } else {
                                    showProfileGateDialog = true
                                }
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(8.dp),
                            enabled = selectedLocation != null
                        ) {
                            Text("Proceed to Payment", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }

    if (showProfileGateDialog) {
        UserProfileDialog(
            currentName = if (customUserName.isNotEmpty()) customUserName else (currentUser?.name ?: ""),
            currentPhone = userPhone,
            currentRollNo = userRollNo,
            onDismiss = { showProfileGateDialog = false },
            onSave = { name, phone, rollNo ->
                viewModel.saveUserProfile(name, phone, rollNo)
                showPaymentSelectorStep = true
            },
            onLogout = {
                viewModel.handleLogout()
            }
        )
    }

    // PAYMENT SHEETS SIMULATOR
    if (showPaymentSelectorStep) {
        Dialog(onDismissRequest = { showPaymentSelectorStep = false }) {
            var selectedPaymentMethod by remember { mutableStateOf("COD") } // "COD" or "Razorpay"
            val keyIdState by viewModel.razorpayKeyId.collectAsState()

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "Confirm Payment",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    Text(
                        text = "Order Summary: ₹${"%.2f".format(costD.grandTotal)}",
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Text("Select Payment Method", fontSize = 13.sp, color = Color(0xFF1C1C1C), fontWeight = FontWeight.Black)

                    Spacer(modifier = Modifier.height(8.dp))

                    // COD Selection
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPaymentMethod = "COD" }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedPaymentMethod == "COD",
                            onClick = { selectedPaymentMethod = "COD" }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Cash on Delivery (COD)", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                            Text("Pay when you receive your order", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                        }
                    }

                    // Razorpay Selection
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedPaymentMethod = "Razorpay" }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedPaymentMethod == "Razorpay",
                            onClick = { selectedPaymentMethod = "Razorpay" }
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Pay Online (UPI, Cards, Netbanking)", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                            Text("Pay securely via Cards, UPI, Netbanking etc.", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                        }
                    }

                    if (selectedPaymentMethod == "Razorpay") {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f))
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.VerifiedUser, "razorpay safe icon", tint = Color(0xFF0D47A1))
                                Spacer(modifier = Modifier.width(8.dp))
                                val displayId = if (keyIdState.length >= 15) keyIdState.substring(0, 15) + "..." else keyIdState
                                Text(
                                    "Razorpay Live ID: \n$displayId",
                                    fontSize = 11.sp,
                                    color = Color(0xFF1C1C1C),
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    if (isPlacingOrder) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
                    } else {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { showPaymentSelectorStep = false },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Cancel")
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Button(
                                onClick = {
                                    val status = if (selectedPaymentMethod == "COD") "Pending" else "Paid"
                                    viewModel.submitOrder(
                                        paymentMethod = selectedPaymentMethod,
                                        paymentStatus = status
                                    )
                                    showPaymentSelectorStep = false
                                    onNavigateToOrders()
                                },
                                modifier = Modifier.weight(1.3f)
                            ) {
                                Text("Pay & Order")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReceiptRow(label: String, value: Double, isHighlight: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = if (isHighlight) Color(0xFF0C831F) else Color(0xFF1C1C1C), fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Text(
            text = "${if (value < 0) "-" else ""}₹${"%.2f".format(Math.abs(value))}",
            fontSize = 14.sp,
            color = if (isHighlight) Color(0xFF0C831F) else Color(0xFF1C1C1C),
            fontWeight = if (isHighlight) FontWeight.Bold else FontWeight.Medium
        )
    }
}

// -----------------------------------------------------------------------------
// 4. USER ORDERS SYSTEM / TRACKING SCREEN
// -----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrdersScreen(
    viewModel: PrintNowViewModel,
    onBack: () -> Unit,
    onNavigateToCart: () -> Unit = {},
    onNavigateToHome: () -> Unit = onBack,
    onNavigateToAdmin: () -> Unit = {}
) {
    val currentUser by viewModel.currentUser.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()

    // Filter past orders strictly for this user
    val userOrders = remember(allOrders, currentUser) {
        allOrders.filter { it.userEmail == currentUser?.email }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("My Orders", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateToHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "back")
                    }
                }
            )
        },
        bottomBar = {
            GeometricBottomBar(
                currentRoute = "orders",
                isAdmin = currentUser?.isAdmin == true,
                onNavigateToHome = onNavigateToHome,
                onNavigateToOrders = {},
                onNavigateToCart = onNavigateToCart,
                onNavigateToAdmin = onNavigateToAdmin
            )
        }
    ) { padding ->
        if (userOrders.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.Receipt,
                        contentDescription = "No orders",
                        modifier = Modifier.size(72.dp),
                        tint = Color(0xFF0C831F)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text("No Orders Yet", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Your past orders will appear here.", color = Color(0xFF1C1C1C), fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = onBack) {
                        Text("Place an Order")
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(userOrders) { order ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            // Header: Order ID & Date
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(order.id, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    val dateStr = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(order.timestamp))
                                    Text(dateStr, fontSize = 12.sp, color = Color(0xFF1C1C1C), fontWeight = FontWeight.Bold)
                                }

                                val (statusText, badgeColor) = getStatusStyle(order.status)
                                Card(
                                    shape = RoundedCornerShape(100.dp),
                                    colors = CardDefaults.cardColors(containerColor = badgeColor)
                                ) {
                                    Text(
                                        text = statusText,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 12.dp))

                            // List items names
                            for (item in order.items) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${item.fileName} (${item.copies} ${if (item.copies > 1) "copies" else "copy"})",
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f),
                                        fontSize = 14.sp
                                    )
                                    Text(
                                        "₹${"%.2f".format(item.cost)}",
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 14.sp
                                    )
                                }
                            }

                            Divider(modifier = Modifier.padding(vertical = 8.dp))

                            // Delivery location
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.LocationOn, "pin", modifier = Modifier.size(16.dp), tint = Color(0xFF0C831F))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Delivered to: ${order.deliveryAddress}", fontSize = 13.sp, color = Color(0xFF1C1C1C), fontWeight = FontWeight.Bold)
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Payment Info & Grand Total
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val methodDisplay = when (order.paymentMethod) {
                                    "COD" -> "Cash on Delivery"
                                    "Razorpay" -> "Paid Online"
                                    else -> order.paymentMethod
                                }
                                Text(
                                    text = "$methodDisplay (${order.paymentStatus})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (order.paymentStatus == "Paid") Color(0xFF4CAF50) else Color(0xFFFF9800)
                                )
                                Text(
                                    text = "Total amount: ₹${"%.2f".format(order.costDetails.grandTotal)}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 16.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun getStatusStyle(status: OrderStatus): Pair<String, Color> {
    return when (status) {
        OrderStatus.PENDING -> "Pending" to Color(0xFFFF9800)
        OrderStatus.PRINTING -> "Printing" to Color(0xFF2196F3)
        OrderStatus.OUT_FOR_DELIVERY -> "Out For Delivery" to Color(0xFF9C27B0)
        OrderStatus.DELIVERED -> "Delivered" to Color(0xFF4CAF50)
    }
}

// -----------------------------------------------------------------------------
// 5. PRIVILEGED ADMIN PANEL SCREEN
// -----------------------------------------------------------------------------
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    viewModel: PrintNowViewModel,
    onBack: () -> Unit,
    onNavigateToCart: () -> Unit = {},
    onNavigateToOrders: () -> Unit = {},
    onNavigateToHome: () -> Unit = onBack
) {
    val context = LocalContext.current
    val pricing by viewModel.pricing.collectAsState()
    val logoUrl by viewModel.logoUrl.collectAsState()
    val keysId by viewModel.razorpayKeyId.collectAsState()
    val keysSecret by viewModel.razorpayKeySecret.collectAsState()
    val activeCoupon by viewModel.activeCoupon.collectAsState()
    val locations by viewModel.locations.collectAsState()
    val allOrders by viewModel.allOrders.collectAsState()

    var activeTab by remember { mutableStateOf("Prices") } // Tabs: Prices, Coupons, Keys, Locations, Orders

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Admin Panel", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateToHome) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "back")
                    }
                }
            )
        },
        bottomBar = {
            GeometricBottomBar(
                currentRoute = "admin",
                isAdmin = true,
                onNavigateToHome = onNavigateToHome,
                onNavigateToOrders = onNavigateToOrders,
                onNavigateToCart = onNavigateToCart,
                onNavigateToAdmin = {}
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Horizontal scrollable tabs selector
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(vertical = 8.dp, horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("Prices", "Coupons", "Keys", "Locations", "Orders").forEach { tab ->
                    FilterChip(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        label = { Text(tab) }
                    )
                }
            }

            Divider()

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            ) {
                when (activeTab) {
                    "Prices" -> PricesTabContent(viewModel, pricing, logoUrl)
                    "Coupons" -> CouponsTabContent(viewModel, activeCoupon)
                    "Keys" -> KeysTabContent(viewModel, keysId, keysSecret)
                    "Locations" -> LocationsTabContent(viewModel, locations)
                    "Orders" -> OrdersTabContent(viewModel, allOrders)
                }
            }
        }
    }
}

@Composable
fun PricesTabContent(
    viewModel: PrintNowViewModel,
    pricing: AppPricing,
    logoUrl: String
) {
    val context = LocalContext.current
    var bwOne by remember(pricing) { mutableStateOf(pricing.oneSidePriceBW.toString()) }
    var bwTwo by remember(pricing) { mutableStateOf(pricing.twoSidePriceBW.toString()) }
    var colOne by remember(pricing) { mutableStateOf(pricing.oneSidePriceColor.toString()) }
    var colTwo by remember(pricing) { mutableStateOf(pricing.twoSidePriceColor.toString()) }
    var spiral by remember(pricing) { mutableStateOf(pricing.spiralPrice.toString()) }
    var delivery by remember(pricing) { mutableStateOf(pricing.deliveryFee.toString()) }
    var handling by remember(pricing) { mutableStateOf(pricing.handlingFee.toString()) }
    var customLogoInput by remember(logoUrl) { mutableStateOf(logoUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
    ) {
        Text("Manage Pricing", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = bwOne,
            onValueChange = { bwOne = it },
            label = { Text("B&W One Side Price (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = bwTwo,
            onValueChange = { bwTwo = it },
            label = { Text("B&W Two Side Price (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = colOne,
            onValueChange = { colOne = it },
            label = { Text("Color One Side Price (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = colTwo,
            onValueChange = { colTwo = it },
            label = { Text("Color Two Side Price (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = spiral,
            onValueChange = { spiral = it },
            label = { Text("Spiral Price (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = delivery,
            onValueChange = { delivery = it },
            label = { Text("Delivery Fee (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = handling,
            onValueChange = { handling = it },
            label = { Text("Handling Fee (₹)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
        )

        Text("App Profile Photo & Brand Logo", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
            shape = RoundedCornerShape(12.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(12.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LIVE PROFILE PHOTO PREVIEW",
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF0C831F),
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0C831F)),
                    contentAlignment = Alignment.Center
                ) {
                    if (customLogoInput.isNotEmpty()) {
                        AsyncImage(
                            model = if (customLogoInput.startsWith("/")) java.io.File(customLogoInput) else customLogoInput,
                            contentDescription = "App Profile Photo Preview",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Text(
                            text = "P",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp
                        )
                    }
                }
                
                val galleryPickerLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.GetContent()
                ) { uri ->
                    if (uri != null) {
                        viewModel.saveLogoFromUri(uri)
                    }
                }

                Button(
                    onClick = { galleryPickerLauncher.launch("image/*") },
                    modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0C831F)),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = "Upload From Gallery Icon",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Upload Logo from Gallery", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                
                Spacer(modifier = Modifier.height(12.dp))
                
                Text(
                    text = "Tap to choose a quick preset photo:",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF4A5568),
                    modifier = Modifier.align(Alignment.Start)
                )
                Spacer(modifier = Modifier.height(8.dp))
                
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val presets = listOf(
                        "https://images.unsplash.com/photo-1544716278-ca5e3f4abd8c?w=150&q=80" to "Green Tech",
                        "https://images.unsplash.com/photo-1586075010923-2dd4570fb338?w=150&q=80" to "Modern Press",
                        "https://images.unsplash.com/photo-1562240020-ce31ccb0fa7d?w=150&q=80" to "Office Ink",
                        "https://images.unsplash.com/photo-1506784983877-45594efa4cbe?w=150&q=80" to "Laser Jet",
                        "https://images.unsplash.com/photo-1616401784845-180882ba9ba8?w=150&q=80" to "Elite Print"
                    )
                    presets.forEach { (url, label) ->
                        val isSelected = customLogoInput == url
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) Color(0xFFEBF7ED) else Color(0xFFF1F5F9))
                                .border(
                                    width = 1.2.dp,
                                    color = if (isSelected) Color(0xFF0C831F) else Color(0xFFE2E8F0),
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { customLogoInput = url }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = url,
                                contentDescription = label,
                                modifier = Modifier.size(18.dp).clip(RoundedCornerShape(4.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                        }
                    }
                }
            }
        }

        OutlinedTextField(
            value = customLogoInput,
            onValueChange = { customLogoInput = it },
            label = { Text("Or Paste Custom Photo/Logo URL:") },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )

        Button(
            onClick = {
                viewModel.saveAdminPricing(
                    oneBW = bwOne.toDoubleOrNull() ?: 20.0,
                    twoBW = bwTwo.toDoubleOrNull() ?: 20.0,
                    oneColor = colOne.toDoubleOrNull() ?: 30.0,
                    twoColor = colTwo.toDoubleOrNull() ?: 40.0,
                    spiral = spiral.toDoubleOrNull() ?: 50.0,
                    delivery = delivery.toDoubleOrNull() ?: 0.0,
                    handling = handling.toDoubleOrNull() ?: 1.0
                )
                viewModel.saveAdminLogoUrl(customLogoInput.trim())
                android.widget.Toast.makeText(context, "Prices & Logo saved successfully!", android.widget.Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save prices & settings")
        }
    }
}

@Composable
fun CouponsTabContent(
    viewModel: PrintNowViewModel,
    activeCoupon: Coupon
) {
    val context = LocalContext.current
    var cpCode by remember(activeCoupon) { mutableStateOf(activeCoupon.code) }
    var cpDiscount by remember(activeCoupon) { mutableStateOf(activeCoupon.discountPercent.toString()) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Manage Coupons", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = cpCode,
            onValueChange = { cpCode = it },
            label = { Text("Coupon Code") },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = cpDiscount,
            onValueChange = { cpDiscount = it },
            label = { Text("Discount Percentage (%)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )

        Button(
            onClick = {
                viewModel.saveAdminCoupon(
                    code = cpCode,
                    discount = cpDiscount.toDoubleOrNull() ?: 0.0
                )
                android.widget.Toast.makeText(context, "Coupon Settings saved!", android.widget.Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save Coupon Settings")
        }
    }
}

@Composable
fun KeysTabContent(
    viewModel: PrintNowViewModel,
    keysId: String,
    keysSecret: String
) {
    val context = LocalContext.current
    var rzpId by remember(keysId) { mutableStateOf(keysId) }
    var rzpSecret by remember(keysSecret) { mutableStateOf(keysSecret) }

    Column(modifier = Modifier.fillMaxSize()) {
        Text("Manage Razorpay Keys", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = rzpId,
            onValueChange = { rzpId = it },
            label = { Text("Razorpay Key ID") },
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
        )
        OutlinedTextField(
            value = rzpSecret,
            onValueChange = { rzpSecret = it },
            label = { Text("Razorpay Key Secret") },
            modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp)
        )

        Button(
            onClick = {
                viewModel.saveAdminRazorpayKeys(rzpId, rzpSecret)
                android.widget.Toast.makeText(context, "Razorpay Keys saved!", android.widget.Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Save payment keys")
        }
    }
}

@Composable
fun LocationsTabContent(
    viewModel: PrintNowViewModel,
    locations: List<DeliveryLocation>
) {
    val context = LocalContext.current
    var locName by remember { mutableStateOf("") }
    var locAddr by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Manage Deliverable Colleges", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
        }

        items(locations, key = { it.id }) { loc ->
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${loc.name} College", fontWeight = FontWeight.Bold)
                        Text(loc.address, fontSize = 12.sp)
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (loc.isEnabled) "Status: Deliverable (Incoming Orders Allowed)" else "Status: Non-Deliverable",
                            fontSize = 11.sp,
                            color = if (loc.isEnabled) Color(0xFF0C831F) else Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Switch(
                            checked = loc.isEnabled,
                            onCheckedChange = { viewModel.toggleAdminLocation(loc.id, it) }
                        )
                        IconButton(
                            onClick = {
                                viewModel.deleteAdminLocation(loc.id)
                                android.widget.Toast.makeText(context, "${loc.name} removed!", android.widget.Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete College Option",
                                tint = Color(0xFFD32F2F)
                            )
                        }
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(16.dp))
            Text("Register New Deliverable College", fontSize = 14.sp, fontWeight = FontWeight.Bold)

            OutlinedTextField(
                value = locName,
                onValueChange = { locName = it },
                label = { Text("College Name (e.g. SNIST, KMIT, NGIT)") },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )
            OutlinedTextField(
                value = locAddr,
                onValueChange = { locAddr = it },
                label = { Text("Delivery Location Details & Representative Contact") },
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))
            Button(
                onClick = {
                    if (locName.isNotEmpty() && locAddr.isNotEmpty()) {
                        viewModel.saveAdminLocation(locName, locAddr, true)
                        locName = ""
                        locAddr = ""
                        android.widget.Toast.makeText(context, "College added & set as Deliverable!", android.widget.Toast.LENGTH_SHORT).show()
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Add Deliverable College")
            }
        }
    }
}

@Composable
fun OrdersTabContent(
    viewModel: PrintNowViewModel,
    allOrders: List<PrintOrder>
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Manage All Core Orders", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(12.dp))
        }

        if (allOrders.isEmpty()) {
            item {
                Text("No orders placed yet.")
            }
        } else {
            items(allOrders, key = { it.id }) { order ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("ID: ${order.id}", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                        Text("User: ${order.userName} (${order.userEmail})", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                        Text("Address: ${order.deliveryAddress}", fontWeight = FontWeight.Bold, color = Color(0xFF1C1C1C))
                        Text("Total Cost: ₹${"%.2f".format(order.costDetails.grandTotal)}", color = Color(0xFF0C831F), fontWeight = FontWeight.Black)

                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Documents to Print (${order.items.size}):",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        order.items.forEach { item ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, Color(0xFF0C831F).copy(alpha = 0.2f)),
                                colors = CardDefaults.cardColors(containerColor = Color.White)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color(0xFFDCFCE7)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Description,
                                                contentDescription = "PDF File",
                                                tint = Color(0xFF0C831F),
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column {
                                            Text(
                                                text = item.fileName,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = Color(0xFF1C1C1C),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.totalPages} Pages • ${item.copies} ${if (item.copies > 1) "Copies" else "Copy"} • ${if (item.isColor) "Color" else "B&W"} • ${if (item.isTwoSided) "Two-Sided" else "One-Sided"}${if (item.hasSpiral) " • Spiral Bound" else ""}",
                                                fontSize = 11.sp,
                                                color = Color.Gray,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                    
                                    val context = LocalContext.current
                                    IconButton(
                                        onClick = {
                                            try {
                                                if (item.fileUrl.isNotEmpty()) {
                                                    val parsedUri = Uri.parse(item.fileUrl)
                                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        if (item.fileUrl.startsWith("content://") || item.fileUrl.startsWith("file://")) {
                                                            setDataAndType(parsedUri, "application/pdf")
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        } else {
                                                            setDataAndType(parsedUri, "application/pdf")
                                                        }
                                                    }
                                                    context.startActivity(intent)
                                                } else {
                                                    Toast.makeText(context, "No PDF link available", Toast.LENGTH_SHORT).show()
                                                }
                                            } catch (e: java.lang.Exception) {
                                                try {
                                                    val fallbackIntent = Intent(Intent.ACTION_VIEW, Uri.parse(item.fileUrl)).apply {
                                                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                        if (item.fileUrl.startsWith("content://")) {
                                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                        }
                                                    }
                                                    context.startActivity(fallbackIntent)
                                                } catch (ex: Exception) {
                                                    Toast.makeText(context, "No PDF reader application found", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.OpenInNew,
                                            contentDescription = "Open Document",
                                            tint = Color(0xFF0C831F),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Status: ${order.status.name}", fontWeight = FontWeight.Bold)

                        Spacer(modifier = Modifier.height(8.dp))

                        // Status Change Triggers
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OrderStatus.values().forEach { st ->
                                TextButton(
                                    onClick = { viewModel.updateOrderStatus(order.id, st) },
                                    modifier = Modifier.weight(1f),
                                    colors = if (order.status == st) ButtonDefaults.textButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer) else ButtonDefaults.textButtonColors()
                                ) {
                                    val formattedName = remember(st) {
                                        st.name.replace("_", " ").lowercase(Locale.getDefault())
                                            .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                                    }
                                    Text(
                                        text = formattedName,
                                        fontSize = 10.sp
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

// -----------------------------------------------------------------------------
// GEOMETRIC BALANCE IMPLEMENTATIONS
// -----------------------------------------------------------------------------
@Composable
fun GeometricBottomBar(
    currentRoute: String,
    isAdmin: Boolean,
    onNavigateToHome: () -> Unit,
    onNavigateToOrders: () -> Unit,
    onNavigateToCart: () -> Unit,
    onNavigateToAdmin: () -> Unit
) {
    Surface(
        color = Color.White,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        border = BorderStroke(width = 1.2.dp, color = Color(0xFFE0E0E0)),
        shadowElevation = 16.dp,
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            GeometricBottomNavItem(
                icon = "🏠",
                label = "Home",
                selected = currentRoute == "home",
                onClick = onNavigateToHome
            )
            GeometricBottomNavItem(
                icon = "📦",
                label = "Orders",
                selected = currentRoute == "orders",
                onClick = onNavigateToOrders
            )
            GeometricBottomNavItem(
                icon = "🛒",
                label = "Cart",
                selected = currentRoute == "cart",
                onClick = onNavigateToCart
            )
            if (isAdmin) {
                GeometricBottomNavItem(
                    icon = "⚙️",
                    label = "Admin",
                    selected = currentRoute == "admin",
                    onClick = onNavigateToAdmin,
                    enabled = true
                )
            }
        }
    }
}

@Composable
fun RowScope.GeometricBottomNavItem(
    icon: String,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true
) {
    val alpha = if (enabled) {
        if (selected) 1.0f else 0.9f
    } else {
        0.35f
    }
    val contentColor = if (selected) Color(0xFF0C831F) else Color(0xFF1C1C1C)

    Column(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = icon,
            fontSize = 24.sp,
            modifier = Modifier.alpha(alpha)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label.uppercase(),
            fontSize = 11.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.sp,
            color = contentColor.copy(alpha = alpha)
        )
    }
}

@Composable
fun GeometricPricingCard(emoji: String, title: String, price: Double) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(width = 1.2.dp, color = Color(0xFFE0E0E0)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(emoji, fontSize = 28.sp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF1D1B20),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "₹${"%.2f".format(price)}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF0C831F)
                )
                Text(
                    text = "/pg",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1C1C1C),
                    modifier = Modifier.padding(bottom = 2.dp)
                )
            }
        }
    }
}

@Composable
fun UserProfileDialog(
    currentName: String,
    currentPhone: String,
    currentRollNo: String,
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit,
    onLogout: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var phone by remember { mutableStateOf(currentPhone) }
    var rollNo by remember { mutableStateOf(currentRollNo) }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Customer Information",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    color = Color(0xFF1C1C1C)
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Provide details to place document orders",
                    fontSize = 12.sp,
                    color = Color(0xFF4A5568),
                    modifier = Modifier.padding(bottom = 16.dp),
                    textAlign = TextAlign.Center
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Full Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )

                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Phone Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )

                OutlinedTextField(
                    value = rollNo,
                    onValueChange = { rollNo = it },
                    label = { Text("College Roll Number") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp)
                )

                Button(
                    onClick = {
                        if (name.isNotBlank() && phone.isNotBlank() && rollNo.isNotBlank()) {
                            onSave(name, phone, rollNo)
                            onDismiss()
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0C831F)),
                    enabled = name.isNotBlank() && phone.isNotBlank() && rollNo.isNotBlank()
                ) {
                    Text("Save & Continue", color = Color.White, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(12.dp))

                TextButton(
                    onClick = {
                        onLogout()
                        onDismiss()
                    }
                ) {
                    Text("Sign Out", color = Color(0xFFD32F2F), fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
