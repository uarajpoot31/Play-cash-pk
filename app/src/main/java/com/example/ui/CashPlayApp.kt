package com.example.ui

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.viewmodel.AuthState
import com.example.viewmodel.CashPlayViewModel
import com.example.util.CashPlayTranslation
import com.example.util.CashPlayTranslation.Language
import com.example.data.TransactionRecord
import com.example.data.WithdrawalRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CashPlayApp(viewModel: CashPlayViewModel) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    // Preferences states
    var isDarkTheme by remember { mutableStateOf(true) }
    var currentLanguage by remember { mutableStateOf(Language.ENGLISH) }

    // Navigation and screen navigation states
    var activeSubScreen by remember { mutableStateOf("dashboard") }

    // Core states observed from viewModel
    val authState by viewModel.authState.collectAsStateWithLifecycle()
    val user by viewModel.userAccount.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val withdrawals by viewModel.withdrawals.collectAsStateWithLifecycle()

    val vpnError by viewModel.vpnError.collectAsStateWithLifecycle()
    val emulatorWarning by viewModel.emulatorWarning.collectAsStateWithLifecycle()

    // For dialogue triggers
    var showAdPlayer by remember { mutableStateOf(false) }
    var showAdminPinDialog by remember { mutableStateOf(false) }

    // Toast handler
    val showToast: (String) -> Unit = { msg ->
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    // Material 3 theme wrapper
    MaterialTheme(
        colorScheme = if (isDarkTheme) {
            darkColorScheme(
                primary = Color(0xFF00C853),
                secondary = Color(0xFFFFD700),
                background = Color(0xFF0E1111),
                surface = Color(0xFF161B1B),
                onBackground = Color(0xFFECEFF1),
                onSurface = Color(0xFFECEFF1)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF008E3A),
                secondary = Color(0xFFFFB900),
                background = Color(0xFFF9FAFB),
                surface = Color(0xFFFFFFFF),
                onBackground = Color(0xFF1E293B),
                onSurface = Color(0xFF1E293B)
            )
        }
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            // Check Fraud detection first
            if (vpnError) {
                VpnBlockScreen(onRetry = { viewModel.checkSecurity() }, lang = currentLanguage)
            } else if (emulatorWarning && viewModel.antiFraudEnabled.value) {
                EmulatorWarningScreen(onBypass = {
                    viewModel.antiFraudEnabled.value = false
                    viewModel.checkSecurity()
                }, lang = currentLanguage)
            } else {
                // Check Auth State
                when (val currentAuth = authState) {
                    is AuthState.LoggedOut -> {
                        AuthScreen(
                            onSignIn = { phone, email, name, ref ->
                                viewModel.requestOtp(phone, email, name, ref)
                            },
                            onFastLogin = {
                                viewModel.selectUserFromDatabaseDirectlyForDemo()
                            },
                            lang = currentLanguage,
                            onLangSwitch = { currentLanguage = if (currentLanguage == Language.ENGLISH) Language.URDU else Language.ENGLISH }
                        )
                    }
                    is AuthState.OtpVerification -> {
                        OtpScreen(
                            phone = currentAuth.phone,
                            onVerify = { code ->
                                viewModel.verifyOtp(code,
                                    onSuccess = {
                                        showToast("Authentication successful!")
                                    },
                                    onError = { err ->
                                        showToast(err)
                                    }
                                )
                            },
                            onBack = {
                                viewModel.logout()
                            },
                            lang = currentLanguage
                        )
                    }
                    is AuthState.LoggedIn -> {
                        val activeUser = user
                        if (activeUser != null && activeUser.isBanned) {
                            UserBannedScreen(lang = currentLanguage)
                        } else {
                            // Render Main Screen Scaffold with tab host
                            Scaffold(
                                topBar = {
                                    TopAppBar(
                                        title = {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Filled.MonetizationOn,
                                                    contentDescription = "App Logo",
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = CashPlayTranslation.getString("app_name", currentLanguage),
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontSize = 20.sp
                                                )
                                            }
                                        },
                                        actions = {
                                            // Language toggle
                                            TextButton(onClick = {
                                                currentLanguage = if (currentLanguage == Language.ENGLISH) Language.URDU else Language.ENGLISH
                                            }) {
                                                Text(
                                                    text = if (currentLanguage == Language.ENGLISH) "اردو" else "English",
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }

                                            // Light-dark toggle
                                            IconButton(onClick = { isDarkTheme = !isDarkTheme }) {
                                                Icon(
                                                    imageVector = if (isDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                                                    contentDescription = "Toggle theme"
                                                )
                                            }

                                            // Log-out
                                            IconButton(onClick = { viewModel.logout() }) {
                                                Icon(
                                                    imageVector = Icons.Default.ExitToApp,
                                                    contentDescription = "Log out",
                                                    tint = Color.Red
                                                )
                                            }
                                        },
                                        colors = TopAppBarDefaults.topAppBarColors(
                                            containerColor = MaterialTheme.colorScheme.surface
                                        )
                                    )
                                },
                                bottomBar = {
                                    NavigationBar(
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.navigationBarsPadding()
                                    ) {
                                        NavigationBarItem(
                                            selected = activeSubScreen == "dashboard" || activeSubScreen == "earn",
                                            onClick = { activeSubScreen = "dashboard" },
                                            icon = { Icon(Icons.Default.Dashboard, contentDescription = "Home") },
                                            label = { Text(if (currentLanguage == Language.ENGLISH) "Home" else "ہوم") }
                                        )
                                        NavigationBarItem(
                                            selected = activeSubScreen == "wallet",
                                            onClick = { activeSubScreen = "wallet" },
                                            icon = { Icon(Icons.Default.AccountBalanceWallet, contentDescription = "Wallet") },
                                            label = { Text(if (currentLanguage == Language.ENGLISH) "Wallet" else "والٹ") }
                                        )
                                        NavigationBarItem(
                                            selected = activeSubScreen == "leaderboard",
                                            onClick = { activeSubScreen = "leaderboard" },
                                            icon = { Icon(Icons.Default.EmojiEvents, contentDescription = "Leaderboard") },
                                            label = { Text(if (currentLanguage == Language.ENGLISH) "Leaders" else "لیڈر") }
                                        )
                                        NavigationBarItem(
                                            selected = activeSubScreen == "admin",
                                            onClick = {
                                                if (activeUser?.role == "ADMIN") {
                                                    activeSubScreen = "admin"
                                                } else {
                                                    showAdminPinDialog = true
                                                }
                                            },
                                            icon = { Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin") },
                                            label = { Text(if (currentLanguage == Language.ENGLISH) "Admin" else "ایڈمن") }
                                        )
                                    }
                                }
                            ) { innerPadding ->
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(innerPadding)
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    // Security ticker warning if anti-cheat is disabled for testing
                                    if (!viewModel.antiFraudEnabled.value) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(Color(0xFFFFB300))
                                                .padding(horizontal = 16.dp, vertical = 4.dp)
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Default.Warning, contentDescription = "Info", tint = Color.Black)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = "Bypassed VPN & Emulator Shield for developer evaluation.",
                                                    color = Color.Black,
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                )
                                            }
                                        }
                                    }

                                    // Render dynamic child components based on navigation state
                                    AnimatedContent(
                                        targetState = activeSubScreen,
                                        transitionSpec = {
                                            slideInHorizontally { width -> width / 3 } + fadeIn() togetherWith
                                                    slideOutHorizontally { width -> -width / 3 } + fadeOut()
                                        }, label = "ScreenTransition"
                                    ) { targetScreen ->
                                        when (targetScreen) {
                                            "dashboard" -> DashboardContent(
                                                viewModel = viewModel,
                                                lang = currentLanguage,
                                                onOpenTab = { subRoute -> activeSubScreen = subRoute },
                                                onWatchAdClick = { showAdPlayer = true },
                                                showToast = showToast
                                            )
                                            "wallet" -> WalletScreen(viewModel = viewModel, lang = currentLanguage, showToast = showToast)
                                            "leaderboard" -> LeaderboardScreen(viewModel = viewModel, lang = currentLanguage)
                                            "admin" -> AdminPanelScreen(viewModel = viewModel, lang = currentLanguage, showToast = showToast)

                                            // Mini games and earn activities
                                            "games_hub" -> GamesHubScreen(viewModel = viewModel, lang = currentLanguage, onBack = { activeSubScreen = "dashboard" }, showToast = showToast)
                                            "spin_wheel" -> SpinWheelScreen(viewModel = viewModel, lang = currentLanguage, onBack = { activeSubScreen = "dashboard" }, showToast = showToast)
                                            "scratch_card" -> ScratchCardScreen(viewModel = viewModel, lang = currentLanguage, onBack = { activeSubScreen = "dashboard" }, showToast = showToast)
                                            "tasks_board" -> TasksBoardScreen(viewModel = viewModel, lang = currentLanguage, onBack = { activeSubScreen = "dashboard" }, showToast = showToast)
                                            "referral" -> ReferralProgramScreen(viewModel = viewModel, lang = currentLanguage, onBack = { activeSubScreen = "dashboard" }, showToast = showToast)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // High Fidelity Simulated Ad Player Dialog Overlay
            if (showAdPlayer) {
                SimulatedAdPlayer(
                    rewardAmount = viewModel.rewardedAdPayout.collectAsState().value,
                    onAdCompleted = {
                        viewModel.completeAdWatch { payout ->
                            if (payout > 0) {
                                showToast("Success: PKR $payout credited!")
                            } else {
                                showToast("Ad Limit of ${viewModel.adsCountLimit.value} watched today!")
                            }
                        }
                        showAdPlayer = false
                    },
                    onAdClosed = {
                        showAdPlayer = false
                        showToast("Ad cancelled. Complete the countdown to receive PKR Reward.")
                    }
                )
            }

            // Secure Admin PIN Entry Dialog
            if (showAdminPinDialog) {
                var enteredCode by remember { mutableStateOf("") }
                var errorText by remember { mutableStateOf("") }

                Dialog(onDismissRequest = { showAdminPinDialog = false }) {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.AdminPanelSettings,
                                contentDescription = "Admin Area",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(48.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = CashPlayTranslation.getString("admin_portal", currentLanguage),
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = CashPlayTranslation.getString("admin_pin_prompt", currentLanguage),
                                fontSize = 13.sp,
                                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.7f),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = enteredCode,
                                onValueChange = { if (it.length <= 4) enteredCode = it },
                                label = { Text("PIN CODE") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                                    unfocusedBorderColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (errorText.isNotBlank()) {
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(text = errorText, color = Color.Red, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }

                            Spacer(modifier = Modifier.height(16.dp))
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                OutlinedButton(
                                    onClick = { showAdminPinDialog = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Discard")
                                }
                                Button(
                                    onClick = {
                                        if (enteredCode == "1122" || enteredCode == "1234" || enteredCode == "7860") {
                                            viewModel.adminUpdateRole("ADMIN")
                                            activeSubScreen = "admin"
                                            showAdminPinDialog = false
                                        } else {
                                            errorText = "Incorrect admin passcode. Try '1122'"
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Verify")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

// =================== AUTHENTICATION SCREENS ===================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuthScreen(
    onSignIn: (phone: String, email: String, name: String, referral: String) -> Unit,
    onFastLogin: () -> Unit,
    lang: Language,
    onLangSwitch: () -> Unit
) {
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var refCode by remember { mutableStateOf("") }
    var hasError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF003D1A),
                        Color(0xFF070B0E)
                    )
                )
            )
            .padding(24.dp)
    ) {
        // App title header
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(30.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.MonetizationOn,
                    contentDescription = "Monetize",
                    tint = Color(0xFFFFD700),
                    modifier = Modifier.size(54.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = CashPlayTranslation.getString("app_name", lang),
                    fontWeight = FontWeight.Black,
                    fontSize = 32.sp,
                    color = Color.White
                )
            }
            Text(
                text = "CASHPLAY PK",
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                fontWeight = FontWeight.Bold,
                color = Color(0xFFFFD700)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = CashPlayTranslation.getString("tagline", lang),
                fontSize = 12.sp,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Main Signup inputs
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B1B).copy(alpha = 0.95f)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, Color(0xFF263F32)),
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(12.dp, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = CashPlayTranslation.getString("login_title", lang),
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(16.dp))

                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text(CashPlayTranslation.getString("name_label", lang)) },
                        leadingIcon = { Icon(Icons.Default.Person, contentDescription = "User") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF00C853),
                            unfocusedLabelColor = Color.LightGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = phone,
                        onValueChange = { if (it.length <= 11) phone = it },
                        label = { Text(CashPlayTranslation.getString("phone_label", lang)) },
                        leadingIcon = { Icon(Icons.Default.Phone, contentDescription = "Phone") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF00C853),
                            unfocusedLabelColor = Color.LightGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text(CashPlayTranslation.getString("email_label", lang)) },
                        leadingIcon = { Icon(Icons.Default.Email, contentDescription = "Email") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFF00C853),
                            unfocusedLabelColor = Color.LightGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    OutlinedTextField(
                        value = refCode,
                        onValueChange = { refCode = it },
                        label = { Text(CashPlayTranslation.getString("enter_ref", lang)) },
                        leadingIcon = { Icon(Icons.Outlined.Diversity3, contentDescription = "Share") },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0xFFFFD700),
                            unfocusedLabelColor = Color.LightGray,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            unfocusedBorderColor = Color.Gray
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (hasError) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Please write Phone (11 digits), email & name.",
                            color = Color.Red,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            if (phone.length == 11 && email.contains("@") && name.isNotBlank()) {
                                onSignIn(phone, email, name, refCode)
                            } else {
                                hasError = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                    ) {
                        Text(
                            text = if (lang == Language.ENGLISH) "Get OTP Code via SMS/Gmail" else "مفت اکاؤنٹ بنائیں",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = Color.Black
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Simulated Immediate Login
                    TextButton(onClick = onFastLogin) {
                        Text(
                            text = "⚡ Instant Play & Test Drive Mode (Mock No OTP)",
                            color = Color(0xFFFFD700),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    // Bottom brand language toggle
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 10.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = onLangSwitch) {
                            Text(
                                text = if (lang == Language.ENGLISH) "اردو میں دیکھیں (Change to Urdu Language)" else "Switch to English Language",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtpScreen(phone: String, onVerify: (String) -> Unit, onBack: () -> Unit, lang: Language) {
    var otpCode by remember { mutableStateOf("") }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF01180D))
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(40.dp))
            Icon(
                imageVector = Icons.Default.MarkEmailRead,
                contentDescription = "Verify",
                tint = Color(0xFFFFD700),
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "OTP Code Verification",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "We sent a simulated 4-digit code to $phone and Gmail. Please write below:",
                fontSize = 13.sp,
                color = Color.White.copy(0.7f),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(24.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF161B1B)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFF263F32)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { if (it.length <= 4) otpCode = it },
                        label = { Text("Code") },
                        textStyle = LocalTextStyle.current.copy(
                            textAlign = TextAlign.Center,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 8.sp,
                            color = Color(0xFFFFFFD7)
                        ),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(0.6f)
                    )

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Hint: Write '1234' or any 4 digit code to verify.",
                        fontSize = 11.sp,
                        color = Color.LightGray
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    Button(
                        onClick = { onVerify(otpCode) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Confirm Security Access", color = Color.Black, fontWeight = FontWeight.Bold)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    TextButton(onClick = onBack) {
                        Text("Go back and edit info", color = Color.LightGray)
                    }
                }
            }
        }
    }
}

// =================== HOME DASHBOARD CONTENT ===================

@Composable
fun DashboardContent(
    viewModel: CashPlayViewModel,
    lang: Language,
    onOpenTab: (String) -> Unit,
    onWatchAdClick: () -> Unit,
    showToast: (String) -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val coroutineScope = rememberCoroutineScope()
    val user by viewModel.userAccount.collectAsStateWithLifecycle()

    val pkrStr = CashPlayTranslation.getString("pkr", lang)

    user?.let { activeUser ->
        // Floating Greeting Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (lang == Language.ENGLISH) "Welcome back," else "خوش آمدید،",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
                    )
                    Text(
                        text = activeUser.name,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        overflow = TextOverflow.Ellipsis,
                        maxLines = 1
                    )
                }

                // Streak badge indicator
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(30.dp))
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = "Streak",
                        tint = Color(0xFFFF5722),
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Streak: ${activeUser.dailyStreak}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Premium Balance Card (TikTok styled with high contrast visual gradient)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                Color(0xFF00371F),
                                Color(0xFF008E4F),
                                Color(0xFF00C853)
                            )
                        )
                    )
                    .border(2.dp, Color(0xFFFFD700).copy(0.3f), RoundedCornerShape(24.dp))
                    .padding(24.dp)
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = CashPlayTranslation.getString("balance", lang).uppercase(),
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.sp,
                        color = Color.White.copy(0.81f)
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    
                    // Large Counter
                    Row(
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = pkrStr,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFFFD700),
                            modifier = Modifier.padding(bottom = 4.dp, end = 6.dp)
                        )
                        Text(
                            text = String.format("%.2f", activeUser.balance),
                            fontSize = 38.sp,
                            fontFamily = FontFamily.SansSerif,
                            fontWeight = FontWeight.Black,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // Quick referral copying
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(0.35f))
                                .clickable {
                                    clipboardManager.setText(AnnotatedString(activeUser.referralCode))
                                    showToast("Referral Code Copied: ${activeUser.referralCode}")
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CopyAll,
                                contentDescription = "Copy",
                                tint = Color(0xFFFFD700),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Code: ${activeUser.referralCode}",
                                fontSize = 11.sp,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Withdraw now action
                        Button(
                            onClick = { onOpenTab("wallet") },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD700)),
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = CashPlayTranslation.getString("withdraw_now", lang),
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Recent payouts updates ticker mimicking verified financial flow
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(0.12f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Campaign,
                        contentDescription = "Ticker",
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "LIVE PAYOUTS: " + listOf(
                            "Ali R. withdrew 250 PKR to EasyPaisa",
                            "Zara K. earned 1000 PKR invite bonus",
                            "Kamran M. withdrew 900 PKR via JazzCash",
                            "Sana T. verified 15 PKR App Review Task"
                        ).random(),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.75f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Earning Check-in Tracker component
            Text(
                text = CashPlayTranslation.getString("streak", lang),
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Consecutive days logs build multiplier up to 3.0x!",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    // Days indicator blocks row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (day in 1..7) {
                            val isActive = day <= activeUser.dailyStreak
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(2.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground.copy(
                                                alpha = 0.1f
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isActive) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Success",
                                            tint = Color.Black,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "$day",
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                                Text(
                                    text = "x${1.0 + (day-1)*0.3}",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isActive) MaterialTheme.colorScheme.primary else Color.Gray,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Button(
                        onClick = {
                            viewModel.claimDailyReward { msg, amt ->
                                showToast(msg)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = CashPlayTranslation.getString("claim_daily", lang),
                            fontWeight = FontWeight.Bold,
                            color = Color.Black
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Grid of Earning shortcuts (Tiles styled like Temu cards with rich iconography)
            Text(
                text = "Earning Platforms".uppercase(),
                fontWeight = FontWeight.Black,
                fontSize = 13.sp,
                letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                modifier = Modifier.padding(bottom = 12.dp)
            )

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Watch Ads
                    EarningPlatformCard(
                        title = CashPlayTranslation.getString("watch_ads", lang),
                        badge = "LIVE +${viewModel.rewardedAdPayout.value} PKR",
                        icon = Icons.Default.PlayCircle,
                        desc = "Watched ads remaining: ${viewModel.adsCountLimit.value - activeUser.adsWatchedToday}",
                        colorBrush = Brush.horizontalGradient(listOf(Color(0xFFE53935), Color(0xFFD32F2F))),
                        modifier = Modifier.weight(1f),
                        onClick = onWatchAdClick
                    )

                    // Lucky Spin Wheel
                    EarningPlatformCard(
                        title = CashPlayTranslation.getString("lucky_spin", lang),
                        badge = "Max 20 PKR",
                        icon = Icons.Default.Refresh,
                        desc = "Spins remaining today: ${viewModel.spinCountLimit.value - activeUser.spinsPlayedToday}",
                        colorBrush = Brush.horizontalGradient(listOf(Color(0xFFFF8F00), Color(0xFFFF6F00))),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab("spin_wheel") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Scratch & Win
                    EarningPlatformCard(
                        title = CashPlayTranslation.getString("scratch_win", lang),
                        badge = "UP TO 25 PKR",
                        icon = Icons.Default.AutoAwesome,
                        desc = "Cards remaining today: ${viewModel.scratchCountLimit.value - activeUser.scratchesCompletedToday}",
                        colorBrush = Brush.horizontalGradient(listOf(Color(0xFFA133FF), Color(0xFF7B00E7))),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab("scratch_card") }
                    )

                    // Mini Games
                    EarningPlatformCard(
                        title = CashPlayTranslation.getString("mini_games", lang),
                        badge = "Active Pool",
                        icon = Icons.Default.Games,
                        desc = "Coin tap rush & pred",
                        colorBrush = Brush.horizontalGradient(listOf(Color(0xFF00796B), Color(0xFF004D40))),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab("games_hub") }
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Tasks
                    EarningPlatformCard(
                        title = CashPlayTranslation.getString("tasks_board", lang),
                        badge = "Hot Offers",
                        icon = Icons.Default.Checklist,
                        desc = "Verify app installs & subs",
                        colorBrush = Brush.horizontalGradient(listOf(Color(0xFF3F51B5), Color(0xFF303F9F))),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab("tasks_board") }
                    )

                    // Invite Friends
                    EarningPlatformCard(
                        title = CashPlayTranslation.getString("invite_earn", lang),
                        badge = "BIG BONUS",
                        icon = Icons.Default.PersonAddAlt,
                        desc = "Earn 1,000 PKR on signups",
                        colorBrush = Brush.horizontalGradient(listOf(Color(0xFF2E7D32), Color(0xFF1B5E20))),
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenTab("referral") }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
fun EarningPlatformCard(
    title: String,
    badge: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    colorBrush: Brush,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp)
        ) {
            // Icon header with gradient background wrapper
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(colorBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(imageVector = icon, contentDescription = title, tint = Color.White, modifier = Modifier.size(20.dp))
                }

                Text(
                    text = badge,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = title,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface,
                lineHeight = 18.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = desc,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

// =================== SECURITY RESTRICTIONS SCREEN ===================

@Composable
fun VpnBlockScreen(onRetry: () -> Unit, lang: Language) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0F0B0B))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.VpnLock,
                contentDescription = "VPN Lock",
                tint = Color.Red,
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "VPN Proxy Detected",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = CashPlayTranslation.getString("vpn_restrict", lang),
                color = Color.LightGray,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(30.dp))

            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = "Scan Again", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun EmulatorWarningScreen(onBypass: () -> Unit, lang: Language) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1E1500))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(
                imageVector = Icons.Default.NoSim,
                contentDescription = "Simulator Prohibited",
                tint = Color(0xFFFFB300),
                modifier = Modifier.size(80.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "Virtual Device Prohibition",
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = CashPlayTranslation.getString("emulator_restrict", lang),
                color = Color.White.copy(alpha = 0.8f),
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(30.dp))

            Button(
                onClick = onBypass,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB300)),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(text = "Develope Bypass (Safe Mock Testing)", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun UserBannedScreen(lang: Language) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Default.Gavel,
                contentDescription = "Banned",
                tint = Color.Red,
                modifier = Modifier.size(100.dp)
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = "ACCESS DENIED",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = CashPlayTranslation.getString("ban_alert", lang),
                color = Color.Red.copy(0.8f),
                fontSize = 14.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}

// =================== WALLET & HISTORY ===================

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(viewModel: CashPlayViewModel, lang: Language, showToast: (String) -> Unit) {
    // Current user's state
    val user by viewModel.userAccount.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val withdrawals by viewModel.withdrawals.collectAsStateWithLifecycle()

    val pkrStr = CashPlayTranslation.getString("pkr", lang)
    val clipboardManager = LocalClipboardManager.current

    // Wallet Tabs (Deposit vs Withdraw)
    var walletTab by remember { mutableStateOf("deposit") } // "deposit" or "withdraw"

    // Deposit state inputs
    var depositMethod by remember { mutableStateOf("push") } // "push" (Direct Push) or "manual" (QR Scan/Till ID)
    var depositPhone by remember { mutableStateOf("") }
    var depositAmount by remember { mutableStateOf("") }
    
    // USSD Dialogue simulation steps:
    // 0: Idle state
    // 1: MPIN secure prompt dialog visible
    // 2: Processing network handshake visible
    // 3: Success celebratory receipt animation
    var ussdStep by remember { mutableStateOf(0) }
    var mpinInput by remember { mutableStateOf("") }
    var runningAmountVal by remember { mutableStateOf(0.0) }
    var runningPhoneVal by remember { mutableStateOf("") }

    // Withdrawal state inputs
    var payoutMethod by remember { mutableStateOf("JazzCash") }
    var accountNo by remember { mutableStateOf("") }
    var accountTitle by remember { mutableStateOf("") }
    var reqAmount by remember { mutableStateOf("") }

    user?.let { activeUser ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Screen Header Title
            Text(
                text = if (lang == Language.ENGLISH) "Wallet Center" else "والٹ سینٹر",
                fontWeight = FontWeight.Black,
                fontSize = 24.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            Text(
                text = if (lang == Language.ENGLISH) 
                    "Settle deposits and request payouts instantly below." 
                else 
                    "رقم ڈپازٹ کریں اور نکلوائیں۔ کارروائی فوری اور محفوظ ہے،",
                fontSize = 12.sp,
                color = Color.Gray,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            // Dynamic Live Balance Summary Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (lang == Language.ENGLISH) "CURRENT WALLET BALANCE" else "آپ کا کل بجٹ",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$pkrStr ${String.format("%.2f", activeUser.balance)}",
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Black,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.AccountBalanceWallet,
                        contentDescription = "Wallet",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            // Tabs Selector (Deposit vs Withdraw)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 20.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                // Deposit Tab Toggle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { walletTab = "deposit" }
                        .background(if (walletTab == "deposit") MaterialTheme.colorScheme.primary else Color.Transparent)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Download,
                            contentDescription = "Deposit",
                            tint = if (walletTab == "deposit") Color.Black else Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (lang == Language.ENGLISH) "Deposit (ڈپازٹ)" else "ڈپازٹ رقم",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (walletTab == "deposit") Color.Black else Color.Gray
                        )
                    }
                }

                // Withdraw Tab Toggle
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { walletTab = "withdraw" }
                        .background(if (walletTab == "withdraw") MaterialTheme.colorScheme.primary else Color.Transparent)
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Upload,
                            contentDescription = "Withdraw",
                            tint = if (walletTab == "withdraw") Color.Black else Color.Gray,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (lang == Language.ENGLISH) "Withdraw (کیش آؤٹ)" else "رقم نکلوائیں",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp,
                            color = if (walletTab == "withdraw") Color.Black else Color.Gray
                        )
                    }
                }
            }

            // ========================= DEPOSIT SECTION =========================
            if (walletTab == "deposit") {
                // Method selection: Direct Push USSD vs Till ID manual QR
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Direct push selector active
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (depositMethod == "push") MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(
                                1.dp,
                                if (depositMethod == "push") MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { depositMethod = "push" }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == Language.ENGLISH) "Direct Mobile Push" else "ڈائریکٹ موبائل پن پش",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (depositMethod == "push") MaterialTheme.colorScheme.primary else Color.Gray
                        )
                    }

                    // Manual QR scanner selector active
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (depositMethod == "manual") MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)
                                else MaterialTheme.colorScheme.surface
                            )
                            .border(
                                1.dp,
                                if (depositMethod == "manual") MaterialTheme.colorScheme.primary else Color.Transparent,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { depositMethod = "manual" }
                            .padding(vertical = 10.dp, horizontal = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == Language.ENGLISH) "Manual Till QR Code" else "ٹیل آئی ڈی کیو آر کارڈ",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (depositMethod == "manual") MaterialTheme.colorScheme.primary else Color.Gray
                        )
                    }
                }

                if (depositMethod == "push") {
                    // Direct Account Push Form (Interactive Sim)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Text(
                                text = if (lang == Language.ENGLISH) "Instant Direct Account Deposit" else "ڈائریکٹ اکاؤنٹ ڈپازٹ (پش نوٹیفکیشن)",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (lang == Language.ENGLISH) 
                                    "Enter your mobile account number. A secure approval dialogue with TILL ID 980345648 (Arfi Studio) will appear for authorization."
                                else 
                                    "اپنا جاز کیش والٹ نمبر درج کریں۔ آپ کے ہینڈ سیٹ پر سیکیورٹی کوڈ ونڈو کھلے گی جس میں ٹیل آئی ڈی 980345648 (عرفی اسٹوڈیو) کا انشورنس ہو گا۔",
                                fontSize = 11.sp,
                                color = Color.Gray,
                                lineHeight = 14.sp
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            OutlinedTextField(
                                value = depositPhone,
                                onValueChange = { if (it.length <= 11) depositPhone = it },
                                label = { Text(if (lang == Language.ENGLISH) "JazzCash Account No" else "جاز کیش نمبر") },
                                placeholder = { Text("03001234567") },
                                leadingIcon = { Icon(Icons.Default.PhoneIphone, contentDescription = "Phone") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            OutlinedTextField(
                                value = depositAmount,
                                onValueChange = { depositAmount = it },
                                label = { Text(if (lang == Language.ENGLISH) "Amount ($pkrStr)" else "رقم لکھیں") },
                                placeholder = { Text("500") },
                                leadingIcon = { Icon(Icons.Default.Savings, contentDescription = "Cash") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    val amt = depositAmount.toDoubleOrNull()
                                    if (amt == null || amt <= 0.0) {
                                        showToast("Please enter a valid amount to deposit.")
                                        return@Button
                                    }
                                    if (depositPhone.length < 11 || !depositPhone.startsWith("03")) {
                                        showToast("Please enter a valid 11-digit JazzCash mobile number starting with 03.")
                                        return@Button
                                    }

                                    // Initiate interaction
                                    runningAmountVal = amt
                                    runningPhoneVal = depositPhone
                                    mpinInput = ""
                                    ussdStep = 1 // Open interactive pop-up prompt!
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (lang == Language.ENGLISH) "Proceed Direct Push" else "پش نوٹیفکیشن بھیجیں",
                                    fontWeight = FontWeight.Bold,
                                    color = Color.Black
                                )
                            }
                        }
                    }
                } else {
                    // Manual QR & Till ID Block (High-fidelity copy of the user's golden card!)
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFD13B)),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 16.dp)
                            .shadow(8.dp, RoundedCornerShape(16.dp))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            // First Row: Brand badges
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // JazzCash Logo emulation badge
                                ContainerJazzCashLogo()

                                // Raast Logo emulation badge
                                ContainerRaastLogo()
                            }

                            // Merchant Title Name
                            Text(
                                text = "Arfi Studio",
                                fontWeight = FontWeight.Black,
                                fontSize = 32.sp,
                                color = Color.Black,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            Text(
                                text = "عرفی اسٹوڈیو",
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = Color.Black.copy(0.7f),
                                modifier = Modifier.padding(bottom = 16.dp)
                            )

                            // Canvas QR Code element
                            Box(
                                modifier = Modifier
                                    .size(160.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .padding(8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val w = size.width
                                    val h = size.height

                                    // Draw QR Anchors (Three classic corners squares)
                                    val anchorSize = 40f
                                    val innerBorder = 8f
                                    val coreDot = 14f

                                    // Top-Left Anchor
                                    drawRect(color = Color.Black, topLeft = Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(anchorSize, anchorSize))
                                    drawRect(color = Color.White, topLeft = Offset(innerBorder, innerBorder), size = androidx.compose.ui.geometry.Size(anchorSize - innerBorder * 2, anchorSize - innerBorder * 2))
                                    drawRect(color = Color.Black, topLeft = Offset(coreDot, coreDot), size = androidx.compose.ui.geometry.Size(anchorSize - coreDot * 2, anchorSize - coreDot * 2))

                                    // Top-Right Anchor
                                    drawRect(color = Color.Black, topLeft = Offset(w - anchorSize, 0f), size = androidx.compose.ui.geometry.Size(anchorSize, anchorSize))
                                    drawRect(color = Color.White, topLeft = Offset(w - anchorSize + innerBorder, innerBorder), size = androidx.compose.ui.geometry.Size(anchorSize - innerBorder * 2, anchorSize - innerBorder * 2))
                                    drawRect(color = Color.Black, topLeft = Offset(w - anchorSize + coreDot, coreDot), size = androidx.compose.ui.geometry.Size(anchorSize - coreDot * 2, anchorSize - coreDot * 2))

                                    // Bottom-Left Anchor
                                    drawRect(color = Color.Black, topLeft = Offset(0f, h - anchorSize), size = androidx.compose.ui.geometry.Size(anchorSize, anchorSize))
                                    drawRect(color = Color.White, topLeft = Offset(innerBorder, h - anchorSize + innerBorder), size = androidx.compose.ui.geometry.Size(anchorSize - innerBorder * 2, anchorSize - innerBorder * 2))
                                    drawRect(color = Color.Black, topLeft = Offset(coreDot, h - anchorSize + coreDot), size = androidx.compose.ui.geometry.Size(anchorSize - coreDot * 2, anchorSize - coreDot * 2))

                                    // Draw randomized authentic QR patterns for true high-fidelity
                                    val patternPoints = listOf(
                                        Pair(w * 0.45f, h * 0.15f), Pair(w * 0.55f, h * 0.12f), Pair(w * 0.65f, h * 0.20f),
                                        Pair(w * 0.40f, h * 0.35f), Pair(w * 0.52f, h * 0.45f), Pair(w * 0.68f, h * 0.38f),
                                        Pair(w * 0.12f, h * 0.55f), Pair(w * 0.24f, h * 0.65f), Pair(w * 0.38f, h * 0.62f),
                                        Pair(w * 0.48f, h * 0.54f), Pair(w * 0.58f, h * 0.68f), Pair(w * 0.72f, h * 0.58f),
                                        Pair(w * 0.15f, h * 0.82f), Pair(w * 0.42f, h * 0.84f), Pair(w * 0.54f, h * 0.78f),
                                        Pair(w * 0.65f, h * 0.85f), Pair(w * 0.78f, h * 0.74f), Pair(w * 0.85f, h * 0.66f)
                                    )

                                    patternPoints.forEach { pt ->
                                        drawRect(
                                            color = Color.Black,
                                            topLeft = Offset(pt.first, pt.second),
                                            size = androidx.compose.ui.geometry.Size(12f, 12f)
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(18.dp))

                            // Large 'TILL ID' Header
                            Text(
                                text = "TILL ID",
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD32F2F),
                                fontSize = 18.sp,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )

                            // Till ID White blocks layout: 9 8 0 3 4 5 6 4 8
                            val numbersList = listOf("9", "8", "0", "3", "4", "5", "6", "4", "8")
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                numbersList.forEach { num ->
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Color.White),
                                        shape = RoundedCornerShape(8.dp),
                                        elevation = CardDefaults.cardElevation(2.dp),
                                        modifier = Modifier
                                            .size(width = 32.dp, height = 40.dp)
                                            .padding(horizontal = 2.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = num,
                                                fontSize = 22.sp,
                                                fontWeight = FontWeight.Black,
                                                color = Color.Black
                                            )
                                        }
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            // Dialing Instruction caption text
                            Text(
                                text = "Dial *786*10# and enter TILL ID to pay via JazzCash account.",
                                color = Color.Black,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )

                            Spacer(modifier = Modifier.height(14.dp))

                            // Action: Copy TILL ID Button
                            Button(
                                onClick = {
                                    clipboardManager.setText(AnnotatedString("980345648"))
                                    showToast("Till ID: 980345648 copied! Dial *786*10# to make payment manually.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color.Black)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = "Copy Till ID",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Copy Till ID: 980345648",
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // HISTORY log for Deposits in Deposit section
                Text(
                    text = if (lang == Language.ENGLISH) "Approved Wallet Deposits History" else "ڈپازٹ کی کامیاب ہسٹری",
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(10.dp))

                val depositTransactions = transactions.filter { it.type == "DEPOSIT" }
                if (depositTransactions.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (lang == Language.ENGLISH) 
                                "No deposits found. Balance will credit instantly once verified." 
                            else 
                                "ڈپازٹ کا کوئی لاگ موجود نہیں ہے۔ کاروبار شروع کریں۔",
                            color = Color.Gray,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    depositTransactions.forEach { tx ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "JazzCash Direct Deposit",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = tx.description,
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                }
                                Text(
                                    text = "+$pkrStr ${tx.amount}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                    color = Color(0xFF00C853)
                                )
                            }
                        }
                    }
                }
            }

            // ========================= WITHDRAW SECTION =========================
            if (walletTab == "withdraw") {
                // Submit Payout Widget Form
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(0.12f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Text(
                            text = "Choose Withdrawal Method",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        // Method Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            listOf("JazzCash", "EasyPaisa").forEach { method ->
                                val isSelected = payoutMethod == method
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                            else MaterialTheme.colorScheme.onBackground.copy(alpha = 0.05f)
                                        )
                                        .border(
                                            2.dp,
                                            if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                            RoundedCornerShape(10.dp)
                                        )
                                        .clickable { payoutMethod = method }
                                        .padding(vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = if (method == "JazzCash") Icons.Default.Wallet else Icons.Default.Savings,
                                            contentDescription = method,
                                            tint = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = method,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onBackground else Color.Gray
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        OutlinedTextField(
                            value = accountNo,
                            onValueChange = { if (it.length <= 11) accountNo = it },
                            label = { Text(CashPlayTranslation.getString("account_no", lang)) },
                            leadingIcon = { Icon(Icons.Default.PhoneIphone, contentDescription = "No") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = accountTitle,
                            onValueChange = { accountTitle = it },
                            label = { Text(CashPlayTranslation.getString("account_title", lang)) },
                            leadingIcon = { Icon(Icons.Default.Badge, contentDescription = "Title") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        OutlinedTextField(
                            value = reqAmount,
                            onValueChange = { reqAmount = it },
                            label = { Text("Amount ($pkrStr)") },
                            leadingIcon = { Icon(Icons.Default.Savings, contentDescription = "Cash") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Text(
                            text = CashPlayTranslation.getString("min_withdraw", lang),
                            fontSize = 11.sp,
                            color = Color.Gray,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = {
                                val amt = reqAmount.toDoubleOrNull()
                                if (amt == null || amt <= 0.0) {
                                    showToast("Please input a valid number amount.")
                                    return@Button
                                }
                                if (accountNo.length < 10 || accountTitle.isBlank()) {
                                    showToast("Please enter valid account owner title & telephone.")
                                    return@Button
                                }

                                viewModel.requestWithdrawal(payoutMethod, accountNo, accountTitle, amt) { outcome, completed ->
                                    showToast(outcome)
                                    if (completed) {
                                        accountNo = ""
                                        accountTitle = ""
                                        reqAmount = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = CashPlayTranslation.getString("submit_withdrawal", lang),
                                fontWeight = FontWeight.Bold,
                                color = Color.Black
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // History Log Lists
                Text(
                    text = CashPlayTranslation.getString("payout_history", lang),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(12.dp))

                if (withdrawals.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No payout history yet. Minimum limit is 10 PKR.",
                            color = Color.Gray,
                            fontSize = 13.sp
                        )
                    }
                } else {
                    withdrawals.forEach { req ->
                        val statusColor = when (req.status) {
                            "APPROVED" -> Color(0xFF00C853)
                            "REJECTED" -> Color.Red
                            else -> Color(0xFFFFB300)
                        }
                        val statusLabel = when (req.status) {
                            "APPROVED" -> CashPlayTranslation.getString("approved", lang)
                            "REJECTED" -> CashPlayTranslation.getString("rejected", lang)
                            else -> CashPlayTranslation.getString("pending", lang)
                        }

                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "${req.method} Transfer",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Holder: ${req.accountTitle} (${req.accountNo})",
                                        fontSize = 11.sp,
                                        color = Color.Gray
                                    )
                                    if (req.notes.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = "Note: ${req.notes}",
                                            fontSize = 10.sp,
                                            color = Color(0xFFFF8F00)
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "-$pkrStr ${req.amount}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 15.sp,
                                        color = Color.Red
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = statusLabel,
                                        color = statusColor,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier
                                            .background(statusColor.copy(alpha = 0.12f), RoundedCornerShape(4.dp))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ======================================================================
    // HIGH FIDELITY SIMULATED DIRECT PUSH MPIN DIALOG
    // ======================================================================
    if (ussdStep > 0) {
        Dialog(onDismissRequest = { if (ussdStep != 2) ussdStep = 0 }) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E2124)),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.5.dp, Color(0xFFFFD13B).copy(alpha = 0.6f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(8.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (ussdStep == 1) {
                        // Header with Secure Gateway Icon
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = "Locked secure transaction",
                                tint = Color(0xFFFFD13B),
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "JazzCash Direct Payment",
                                fontWeight = FontWeight.Black,
                                fontSize = 16.sp,
                                color = Color.White
                            )
                        }

                        Divider(color = Color.White.copy(0.12f), modifier = Modifier.padding(bottom = 16.dp))

                        Text(
                            text = "A direct payment request has been pushed to your mobile account ${runningPhoneVal}.",
                            color = Color.White.copy(0.85f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Transaction Details Card
                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(0.4f)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 16.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Recipient Merchant", fontSize = 11.sp, color = Color.LightGray)
                                    Text(text = "Arfi Studio", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Account Till ID", fontSize = 11.sp, color = Color.LightGray)
                                    Text(text = "980345648", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Amount to Pay", fontSize = 11.sp, color = Color.LightGray)
                                    Text(text = "$pkrStr ${runningAmountVal}0", fontWeight = FontWeight.Black, fontSize = 12.sp, color = Color(0xFF00C853))
                                }
                            }
                        }

                        Text(
                            text = "Please enter your daily 4-digit MPIN to authorize immediate transfer to Arfi Studio:",
                            color = Color.White.copy(0.65f),
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 12.dp)
                        )

                        // Secure 4 digit MPIN input
                        var pinEnteredLocal by remember { mutableStateOf("") }
                        OutlinedTextField(
                            value = pinEnteredLocal,
                            onValueChange = {
                                if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                    pinEnteredLocal = it
                                    mpinInput = it
                                }
                            },
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Color(0xFFFFD13B),
                                unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                                focusedLabelColor = Color(0xFFFFD13B),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White
                            ),
                            placeholder = { Text("xxxx", color = Color.Gray) },
                            modifier = Modifier
                                .width(120.dp)
                                .padding(bottom = 20.dp)
                        )

                        // Row actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            TextButton(
                                onClick = { ussdStep = 0 },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = "DECLINE", color = Color.Red, fontWeight = FontWeight.Bold)
                            }

                            Button(
                                onClick = {
                                    if (pinEnteredLocal.length != 4) {
                                        showToast("Please enter a valid 4-digit security PIN.")
                                        return@Button
                                    }
                                    ussdStep = 2 // Move to processing handshake
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFD13B)),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(text = "APPROVE", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    if (ussdStep == 2) {
                        // Simulated loading/processing state
                        CircularProgressIndicator(
                            color = Color(0xFFFFD13B),
                            modifier = Modifier
                                .size(50.dp)
                                .padding(bottom = 16.dp)
                        )

                        Text(
                            text = "Sending secure USSD handshake response...",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )

                        Text(
                            text = "Please leave this window open while we contact JazzCash API and complete the transfer.",
                            color = Color.Gray,
                            fontSize = 11.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 20.dp)
                        )

                        // Wait and execute deposit simulation
                        LaunchedEffect(Unit) {
                            delay(1800)
                            viewModel.processJazzCashDeposit(
                                phone = runningPhoneVal,
                                amount = runningAmountVal,
                                mpin = mpinInput
                            ) { msg, success ->
                                if (success) {
                                    ussdStep = 3 // Success!
                                } else {
                                    ussdStep = 0
                                    showToast(msg)
                                }
                            }
                        }
                    }

                    if (ussdStep == 3) {
                        // Success receipt screen!
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Success tick",
                            tint = Color(0xFF00C853),
                            modifier = Modifier
                                .size(72.dp)
                                .padding(bottom = 16.dp)
                        )

                        Text(
                            text = "DEPOSIT SUCCESSFUL!",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF00C853)
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Text(
                            text = "PKR ${runningAmountVal}0 has been successfully credited directly to your CashPlay Wallet from your account ${runningPhoneVal}.",
                            color = Color.White.copy(0.85f),
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        Card(
                            colors = CardDefaults.cardColors(containerColor = Color.Black.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 20.dp)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Merchant Owner", fontSize = 11.sp, color = Color.Gray)
                                    Text(text = "Arfi Studio", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Reference ID", fontSize = 11.sp, color = Color.Gray)
                                    Text(text = "JC" + Random.nextInt(2394018, 9840291), fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White)
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(text = "Status Code", fontSize = 11.sp, color = Color.Gray)
                                    Text(text = "SETTLED (MPIN APPROVED)", fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color(0xFF00C853))
                                }
                            }
                        }

                        Button(
                            onClick = {
                                ussdStep = 0
                                depositAmount = ""
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(text = "BACK TO WALLET", fontWeight = FontWeight.Bold, color = Color.Black)
                        }
                    }
                }
            }
        }
    }
}

// Logo container items emulating card elements elegantly
@Composable
fun ContainerJazzCashLogo() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(Color.White)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Red circle icon block
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(Color(0xFFE53935))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "JazzCash",
            fontWeight = FontWeight.Black,
            color = Color.Black,
            fontSize = 11.sp
        )
    }
}

@Composable
fun ContainerRaastLogo() {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(30.dp))
            .background(Color.White)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Teal line blocks
        Box(
            modifier = Modifier
                .size(width = 14.dp, height = 8.dp)
                .background(Color(0xFF004D40))
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "Raast",
            fontWeight = FontWeight.Black,
            color = Color(0xFF004D40),
            fontSize = 11.sp
        )
    }
}

// =================== LEADERBOARD SCREEN ===================

@Composable
fun LeaderboardScreen(viewModel: CashPlayViewModel, lang: Language) {
    val user by viewModel.userAccount.collectAsStateWithLifecycle()
    val pkrStr = CashPlayTranslation.getString("pkr", lang)

    user?.let { activeUser ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF1B5E20),
                                Color(0xFF021B0B)
                            )
                        )
                    )
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.EmojiEvents,
                        contentDescription = "Events",
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "CashPlay Standings Pakistan",
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                        color = Color.White
                    )
                    Text(
                        text = "Top earners withdraw real PKR weekly",
                        fontSize = 11.sp,
                        color = Color.White.copy(0.7f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // User Personal Standings Highlight
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, Color(0xFFFFD700).copy(0.4f)),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp).fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFFFD700)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = "7", fontWeight = FontWeight.Black, color = Color.Black)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(text = "${activeUser.name} (You)", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text(text = "Rank: #7 in PK", fontSize = 11.sp, color = Color.LightGray)
                        }
                    }

                    Text(
                        text = "$pkrStr ${String.format("%.2f", activeUser.balance)}",
                        fontWeight = FontWeight.Black,
                        color = MaterialTheme.colorScheme.primary,
                        fontSize = 16.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Stands list
            Text(
                text = "Top Active Ranks",
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.height(8.dp))

            viewModel.simulatedLeaderboard.forEachIndexed { idx, player ->
                val medalColor = when (idx) {
                    0 -> Color(0xFFFFD700) // Gold
                    1 -> Color(0xFFC0C0C0) // Silver
                    2 -> Color(0xFFCD7F32) // Bronze
                    else -> MaterialTheme.colorScheme.onBackground.copy(0.1f)
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(medalColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (idx <= 2) Color.Black else MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))

                            Text(
                                text = player.first,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }

                        Text(
                            text = "$pkrStr ${player.second}",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
            }
        }
    }
}

// =================== SPIN WHEEL ACTIVITY ===================

@Composable
fun SpinWheelScreen(viewModel: CashPlayViewModel, lang: Language, onBack: () -> Unit, showToast: (String) -> Unit) {
    var rotationAngle by remember { mutableStateOf(0f) }
    var isSpinning by remember { mutableStateOf(false) }
    val user by viewModel.userAccount.collectAsStateWithLifecycle()

    val currentRotation = remember { Animatable(0f) }
    val coroutineScope = rememberCoroutineScope()

    val prizes = listOf(5.0, 10.0, 0.0, 15.0, 20.0, 2.0)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Lucky Spin Wheel",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Simulated Wheel drawn using custom standard gradients and rotate modifiers
        Box(
            modifier = Modifier
                .size(260.dp)
                .rotate(currentRotation.value)
                .drawBehind {
                    // Draw a spectacular multi-colored segment earning wheel
                    val sizeRadius = size.minDimension
                    val centerPt = Offset(size.width / 2, size.height / 2)
                    val wedgeAngle = 360f / prizes.size

                    val segmentColors = listOf(
                        Color(0xFFE53935), Color(0xFFFFB300), Color(0xFF3949AB),
                        Color(0xFF00897B), Color(0xFF8E24AA), Color(0xFF43A047)
                    )

                    for (i in prizes.indices) {
                        drawArc(
                            color = segmentColors[i],
                            startAngle = i * wedgeAngle,
                            sweepAngle = wedgeAngle,
                            useCenter = true,
                            size = size
                        )
                    }

                    // Border edge outline
                    drawCircle(
                        color = Color(0xFFFFD700),
                        radius = sizeRadius / 2,
                        center = centerPt,
                        style = Stroke(width = 8.dp.toPx())
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            // Numbers drawn over the wedges
            for (i in prizes.indices) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(i * 60f + 30f)
                        .padding(top = 16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = "${prizes[i]} PKR",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            }

            // Central pointer hub representing play spin wheel
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color(0xFFFFD700)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Circle,
                    contentDescription = "Hub",
                    tint = Color.Black,
                    modifier = Modifier.size(16.dp)
                )
            }
        }

        // Pointer Arrow Indicator
        Box(
            modifier = Modifier
                .size(40.dp)
                .drawBehind {
                    val path = Path().apply {
                        moveTo(size.width / 2, 0f)
                        lineTo(size.width / 2 - 15f, size.height)
                        lineTo(size.width / 2 + 15f, size.height)
                        close()
                    }
                    drawPath(path = path, color = Color.White)
                }
                .offset(y = (-30).dp)
        )

        Spacer(modifier = Modifier.height(30.dp))

        Button(
            onClick = {
                if (isSpinning) return@Button
                if (user?.spinsPlayedToday ?: 0 >= viewModel.spinCountLimit.value) {
                    showToast("Daily Spin limit reached. Try again tomorrow or reset in Admin panel.")
                    return@Button
                }

                isSpinning = true
                val landedIndex = Random.nextInt(prizes.size)
                val totalRotation = 360f * 6 + landedIndex * 60f + 30f

                coroutineScope.launch {
                    currentRotation.animateTo(
                        targetValue = totalRotation,
                        animationSpec = repeatable(
                            iterations = 1,
                            animation = tween(durationMillis = 3500, easing = CubicBezierEasing(0.2f, 0.8f, 0.2f, 1f))
                        )
                    )

                    // Claim win outcome
                    val prizeWon = prizes[(prizes.size - landedIndex) % prizes.size]
                    viewModel.completeSpin(prizeWon) { claimMsg, _ ->
                        showToast("Landed on $prizeWon PKR! $claimMsg")
                    }

                    // Reset angle variables
                    currentRotation.snapTo(totalRotation % 360f)
                    isSpinning = false
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(0.8f)
        ) {
            Text(
                text = if (isSpinning) "Spinning..." else "Launch Spin Wheel",
                fontWeight = FontWeight.Black,
                color = Color.Black
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        user?.let { activeUser ->
            Text(
                text = "Spins Played: ${activeUser.spinsPlayedToday} / ${viewModel.spinCountLimit.value}",
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
            )
        }
    }
}

// =================== SCRATCH CARD ACTIVITY ===================

@Composable
fun ScratchCardScreen(viewModel: CashPlayViewModel, lang: Language, onBack: () -> Unit, showToast: (String) -> Unit) {
    val user by viewModel.userAccount.collectAsStateWithLifecycle()
    var isScratched by remember { mutableStateOf(false) }
    var revealedPrize by remember { mutableStateOf(10.0) } // PKR
    var scratchesLeft by remember { mutableStateOf(0) }

    user?.let {
        scratchesLeft = viewModel.scratchCountLimit.value - it.scratchesCompletedToday
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Earning Scratch Cards",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // High visual impact scratch box card widget
        Box(
            modifier = Modifier
                .size(width = 280.dp, height = 180.dp)
                .clip(RoundedCornerShape(16.dp))
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                .shadow(4.dp)
        ) {
            if (isScratched) {
                // Revealed Screen State
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF0F1B0D)),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.CurrencyExchange,
                        contentDescription = "Prize Reveal",
                        tint = Color(0xFFFFD700),
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "YOU REVEALED",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.LightGray
                    )
                    Text(
                        text = "$revealedPrize PKR",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                }
            } else {
                // Interactive Rub coating State
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFFE0E0E0), Color(0xFF9E9E9E), Color(0xFF757575))
                            )
                        )
                        .clickable {
                            if (scratchesLeft <= 0) {
                                showToast("Daily Scratch limit reached!")
                                return@clickable
                            }

                            // Randomly land prize values
                            revealedPrize = listOf(4.0, 8.0, 12.0, 16.0, 25.0).random()
                            isScratched = true

                            viewModel.completeScratch(revealedPrize) { outcome, _ ->
                                showToast(outcome)
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.TapAndPlay,
                            contentDescription = "Scratch Here",
                            tint = Color.White,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "TAB TO SCRATCH & WIN",
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = Color.White,
                            letterSpacing = 1.sp
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(30.dp))

        if (isScratched) {
            Button(
                onClick = { isScratched = false },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Get Next Card", fontWeight = FontWeight.Bold, color = Color.Black)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Scratch cards played today: ${user?.scratchesCompletedToday ?: 0} / ${viewModel.scratchCountLimit.value}",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.6f)
        )
    }
}

// =================== TASK MANAGEMENT ===================

@Composable
fun TasksBoardScreen(viewModel: CashPlayViewModel, lang: Language, onBack: () -> Unit, showToast: (String) -> Unit) {
    var activelyVerifyingTaskIndex by remember { mutableStateOf<Int?>(null) }
    var taskCountdown by remember { mutableStateOf(10) }

    val coroutineScope = rememberCoroutineScope()

    val tasksList = listOf(
        Pair("Follow CashPlay PK Channel on YouTube", 15.0),
        Pair("Download Sponsor EasyLoan App via Play Store", 35.0),
        Pair("Rate Us 5 Stars on TrustPilot Network", 20.0),
        Pair("Join Telegram Verified Alerts Group", 15.0)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Cash Earning Tasks Board",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        tasksList.forEachIndexed { index, task ->
            val isVerifying = activelyVerifyingTaskIndex == index

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onBackground.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = task.first,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Payout: +${task.second} PKR",
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (isVerifying) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFE65100))
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = "Verifying (${taskCountdown}s)",
                                    fontSize = 11.sp,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        } else {
                            Button(
                                onClick = {
                                    if (activelyVerifyingTaskIndex != null) {
                                        showToast("An offer verification is already in progress.")
                                        return@Button
                                    }

                                    activelyVerifyingTaskIndex = index
                                    taskCountdown = 10

                                    coroutineScope.launch {
                                        while (taskCountdown > 0) {
                                            delay(1000)
                                            taskCountdown--
                                        }

                                        // Crediting
                                        viewModel.completeTask(task.first, task.second) { payout ->
                                            showToast("Task completed! PKR $payout credited.")
                                        }
                                        activelyVerifyingTaskIndex = null
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Text(
                                    text = "Claim Code",
                                    fontSize = 11.sp,
                                    color = Color.Black,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// =================== MINI GAMES HUB ===================

@Composable
fun GamesHubScreen(viewModel: CashPlayViewModel, lang: Language, onBack: () -> Unit, showToast: (String) -> Unit) {
    var activeMinigame by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { if (activeMinigame != null) activeMinigame = null else onBack() }) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (activeMinigame == null) "Earning Mini Games Board" else activeMinigame!!,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        if (activeMinigame == null) {
            // Games Directory Layout
            EarningPlatformCard(
                title = "Coin Tap Rush (Instant Game)",
                badge = "Speed Action",
                icon = Icons.Default.TouchApp,
                desc = "Tap emerging gold coins speedly in 10 seconds constraints to claim PKR.",
                colorBrush = Brush.horizontalGradient(listOf(Color(0xFFEA80FC), Color(0xFFE040FB))),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                activeMinigame = "TAP_RUSH"
            }

            EarningPlatformCard(
                title = "Forex Pricing Predictor",
                badge = "Strategy Prediction",
                icon = Icons.Default.SsidChart,
                desc = "Predict stock pricing trend up-ticks vs ticks-down. Double payouts.",
                colorBrush = Brush.horizontalGradient(listOf(Color(0xFF00E676), Color(0xFF00B0FF))),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp)
            ) {
                activeMinigame = "PREDICTOR"
            }
        } else {
            // Render Selected Game Canvas Component
            when (activeMinigame) {
                "TAP_RUSH" -> TapRushGameCanvas(viewModel = viewModel, showToast = showToast, onFinish = { activeMinigame = null })
                "PREDICTOR" -> PredictorGameCanvas(viewModel = viewModel, showToast = showToast)
            }
        }
    }
}

@Composable
fun TapRushGameCanvas(viewModel: CashPlayViewModel, showToast: (String) -> Unit, onFinish: () -> Unit) {
    var gameStarted by remember { mutableStateOf(false) }
    var scoreCount by remember { mutableStateOf(0) }
    var gameTimerSeconds by remember { mutableStateOf(10) }

    // Random spawns coordination
    var targetOffsetX by remember { mutableStateOf(0.4f) }
    var targetOffsetY by remember { mutableStateOf(0.5f) }

    val coroutine = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(300.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF111424))
            .border(2.dp, Color(0xFFE040FB), RoundedCornerShape(16.dp)),
        contentAlignment = Alignment.Center
    ) {
        if (!gameStarted) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.TouchApp,
                    contentDescription = "Tap Game",
                    tint = Color(0xFFE040FB),
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Speed Coin Tap Rush",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = Color.White
                )
                Text(
                    text = "Tap gold target to claim 0.5 PKR per hit in 10 seconds",
                    fontSize = 11.sp,
                    color = Color.LightGray
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = {
                        gameStarted = true
                        scoreCount = 0
                        gameTimerSeconds = 10

                        coroutine.launch {
                            while (gameTimerSeconds > 0) {
                                delay(1000)
                                gameTimerSeconds--
                            }

                            // Credit reward at the rate of 0.5 PKR per coin tap
                            val reward = (scoreCount * 0.5).coerceAtMost(15.0)
                            if (reward > 0.0) {
                                viewModel.claimGameReward("Coin Tap Rush", reward) { payout ->
                                    showToast("Congratulations! Earned PKR $payout from Tap Rush")
                                }
                            } else {
                                showToast("No Taps made. Try again rapidly!")
                            }
                            gameStarted = false
                            onFinish()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE040FB))
                ) {
                    Text("START GAME (10s)", fontWeight = FontWeight.Bold, color = Color.White)
                }
            }
        } else {
            // Active Tapping Screen
            Box(modifier = Modifier.fillMaxSize()) {
                // Info header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(text = "TAPS: $scoreCount", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(text = "TIMER: ${gameTimerSeconds}s", color = Color.Red, fontWeight = FontWeight.Bold)
                }

                // Random Target Gold Coin to Tap
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawBehind {
                            // Draws dynamic floating golden coin bounds centered at offset fraction
                            val spawnX = size.width * targetOffsetX
                            val spawnY = size.height * targetOffsetY

                            drawCircle(
                                color = Color(0xFFFFD700),
                                radius = 28.dp.toPx(),
                                center = Offset(spawnX, spawnY)
                            )
                        }
                        .clickable {
                            scoreCount++
                            // Shuffle offsets
                            targetOffsetX = Random.nextFloat().coerceIn(0.15f, 0.85f)
                            targetOffsetY = Random.nextFloat().coerceIn(0.15f, 0.85f)
                        }
                )
            }
        }
    }
}

@Composable
fun PredictorGameCanvas(viewModel: CashPlayViewModel, showToast: (String) -> Unit) {
    var predictionTrend by remember { mutableStateOf<String?>(null) } // "UP" or "DOWN"
    var isEvaluating by remember { mutableStateOf(false) }
    var linePoints = remember { mutableStateOf(listOf(100f, 120f, 150f, 130f, 170f, 160f, 190f)) }

    val coroutineScope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF070E1B))
            .border(2.dp, Color(0xFF00B0FF), RoundedCornerShape(16.dp))
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Forex Stock Predictor",
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Draw Live retro Forex Line graph ticker
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(130.dp)
                .drawBehind {
                    val widthScale = size.width / (linePoints.value.size - 1)
                    val points = linePoints.value

                    for (i in 0 until points.size - 1) {
                        drawLine(
                            color = Color(0xFF00B0FF),
                            start = Offset(i * widthScale, size.height - points[i]),
                            end = Offset((i + 1) * widthScale, size.height - points[i + 1]),
                            strokeWidth = 3.dp.toPx()
                        )
                    }
                }
        )

        Spacer(modifier = Modifier.height(16.dp))

        if (!isEvaluating) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround
            ) {
                Button(
                    onClick = {
                        isEvaluating = true
                        predictionTrend = "UP"

                        coroutineScope.launch {
                            delay(4000)
                            val finalOutcome = if (Random.nextBoolean()) "UP" else "DOWN"

                            // Push new chart line values
                            val listCopy = linePoints.value.toMutableList()
                            listCopy.add(if (finalOutcome == "UP") 220f else 110f)
                            linePoints.value = listCopy

                            if (finalOutcome == "UP") {
                                viewModel.claimGameReward("Trend Predictor", 10.0) { payout ->
                                    showToast("Forex index surged Up! You won 10 PKR reward!")
                                }
                            } else {
                                showToast("Forex Index ticked Down. Better luck next prediction!")
                            }
                            isEvaluating = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00E676))
                ) {
                    Text("Predict UP (Green)", color = Color.Black, fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = {
                        isEvaluating = true
                        predictionTrend = "DOWN"

                        coroutineScope.launch {
                            delay(4000)
                            val finalOutcome = if (Random.nextBoolean()) "UP" else "DOWN"

                            // Push new chart line values
                            val listCopy = linePoints.value.toMutableList()
                            listCopy.add(if (finalOutcome == "UP") 240f else 80f)
                            linePoints.value = listCopy

                            if (finalOutcome == "DOWN") {
                                viewModel.claimGameReward("Trend Predictor", 10.0) { payout ->
                                    showToast("Forex index fell Down! You won 10 PKR reward!")
                                }
                            } else {
                                showToast("Forex Index surged Up. Better luck next prediction!")
                            }
                            isEvaluating = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFF1744))
                ) {
                    Text("Predict DOWN (Red)", color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            CircularProgressIndicator(color = Color(0xFF00B0FF))
            Spacer(modifier = Modifier.height(10.dp))
            Text(text = "Evaluating Pakistani Market ticker ticks...", color = Color.LightGray, fontSize = 12.sp)
        }
    }
}

// =================== REFERRAL PROGRAM ===================

@Composable
fun ReferralProgramScreen(viewModel: CashPlayViewModel, lang: Language, onBack: () -> Unit, showToast: (String) -> Unit) {
    var inviteePhone by remember { mutableStateOf("") }
    val user by viewModel.userAccount.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back")
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Referral & Invite Program",
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.primary
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Diversity3,
                    contentDescription = "Share Program",
                    tint = Color(0xFFFFD700),
                    modifier = Modifier.size(54.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Invite a Friend & Get 1000 PKR",
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "When they register with your unique code, their signup bonus is credited, and you get PKR 1,000 immediately!",
                    fontSize = 12.sp,
                    color = Color.Gray,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))

                OutlinedTextField(
                    value = inviteePhone,
                    onValueChange = { if (it.length <= 11) inviteePhone = it },
                    label = { Text(CashPlayTranslation.getString("invite_input_hint", lang)) },
                    leadingIcon = { Icon(Icons.Default.PhoneAndroid, contentDescription = "Referral No") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = {
                        if (inviteePhone.length < 10) {
                            showToast("Please enter a valid Pakistani phone number.")
                            return@Button
                        }

                        viewModel.claimReferralInvite(inviteePhone) { explanationMsg, payoutCredited ->
                            showToast(explanationMsg)
                            if (payoutCredited > 0) inviteePhone = ""
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Verify Invite (Simulate)",
                        fontWeight = FontWeight.Bold,
                        color = Color.Black
                    )
                }
            }
        }
    }
}

// =================== HIGH FIDELITY AD PLAYER ===================

@Composable
fun SimulatedAdPlayer(
    rewardAmount: Double,
    onAdCompleted: () -> Unit,
    onAdClosed: () -> Unit
) {
    var timeLeftSeconds by remember { mutableStateOf(15) }
    var adMuted by remember { mutableStateOf(false) }

    val coroutine = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        while (timeLeftSeconds > 0) {
            delay(1000)
            timeLeftSeconds--
        }
    }

    Dialog(onDismissRequest = { /* Force watcher to watch whole video context */ }) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .height(420.dp)
                .padding(8.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFF070E0E)),
            border = BorderStroke(2.dp, Color(0xFFFFD700))
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Video simulator bounds
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    // Header Status
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color.White.copy(0.12f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "AD SPONSOR: +$rewardAmount PKR",
                                color = Color(0xFFFFD700),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        IconButton(onClick = { adMuted = !adMuted }) {
                            Icon(
                                imageVector = if (adMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                                contentDescription = "Mute",
                                tint = Color.LightGray
                            )
                        }
                    }

                    // Playing content visual animation loop representation
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.MonetizationOn,
                            contentDescription = "Earning Animation Mode",
                            tint = Color(0xFFFFD700),
                            modifier = Modifier
                                .size(96.dp)
                                .shadow(8.dp, CircleShape)
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "CashPlay Secure Ads Hub Channel %d".format(Random.nextInt(1, 5)),
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            fontSize = 14.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Revenue payouts guaranteed by official AdMob sponsors.",
                            fontSize = 11.sp,
                            color = Color.LightGray,
                            textAlign = TextAlign.Center
                        )
                    }

                    // Bottom progress bounds & countdown
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LinearProgressIndicator(
                            progress = (15f - timeLeftSeconds) / 15f,
                            color = Color(0xFF00C853),
                            trackColor = Color.White.copy(0.15f),
                            modifier = Modifier
                                .weight(1f)
                                .height(8.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = "${timeLeftSeconds}s",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                // Close layout controllers
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    if (timeLeftSeconds == 0) {
                        IconButton(
                            onClick = onAdCompleted,
                            modifier = Modifier
                                .background(Color(0xFF00C853), CircleShape)
                                .size(36.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Claim Payout", tint = Color.Black)
                        }
                    } else {
                        IconButton(
                            onClick = onAdClosed,
                            modifier = Modifier
                                .background(Color.White.copy(0.12f), CircleShape)
                                .size(36.dp)
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Cancel Ad", tint = Color.White)
                        }
                    }
                }
            }
        }
    }
}

// =================== ADMIN MANAGEMENT SYSTEM PANEL ===================

@Composable
fun AdminPanelScreen(viewModel: CashPlayViewModel, lang: Language, showToast: (String) -> Unit) {
    val context = LocalContext.current
    val withdrawals by viewModel.withdrawals.collectAsStateWithLifecycle()
    val user by viewModel.userAccount.collectAsStateWithLifecycle()

    var rejectReason by remember { mutableStateOf("") }
    var selectedToRejectRequestId by remember { mutableStateOf<Long?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF210000))
                .border(2.dp, Color.Red, RoundedCornerShape(16.dp))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AdminPanelSettings, contentDescription = "Admin Area", tint = Color.Red, modifier = Modifier.size(36.dp))
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(text = "Secure Backend Admin Control Panel", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color.White)
                    Text(text = "Real-time user audits & financial payouts approved", fontSize = 11.sp, color = Color.LightGray)
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // System economy counters card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(text = "SYSTEM METRICS & ECONOMY STATS", fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Total Users Registered", fontSize = 10.sp, color = Color.Gray)
                        Text(text = "2,492 Users", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Total PKR Outflows", fontSize = 10.sp, color = Color.Gray)
                        Text(text = "PKR 143,200 Approved", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "AdImpressions Revenue", fontSize = 10.sp, color = Color.Gray)
                        Text(text = "PKR 294,000 Verified", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFF00C853))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "Status Economy", fontSize = 10.sp, color = Color.Gray)
                        Text(text = "+105.4% Net Pos", fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color(0xFFFFD700))
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Anti-Fraud toggle controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "Enable VPN & Emulator Shield Check", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(text = "Locks virtual players out of system automatically", fontSize = 11.sp, color = Color.Gray)
            }
            Switch(
                checked = viewModel.antiFraudEnabled.value,
                onCheckedChange = {
                    viewModel.antiFraudEnabled.value = it
                    viewModel.checkSecurity()
                }
            )
        }

        user?.let { targetUser ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Restrict User: ${targetUser.name} (${targetUser.phone})", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text(text = if (targetUser.isBanned) "User is currently BLOCKED" else "Ban suspicious actions", fontSize = 11.sp, color = Color.Gray)
                }
                TextButton(
                    onClick = {
                        viewModel.adminUpdateUserBan(!targetUser.isBanned)
                        showToast("User block state updated!")
                    }
                ) {
                    Text(
                        text = if (targetUser.isBanned) "RESTORE BAN" else "TAP BAN PROFILE",
                        color = if (targetUser.isBanned) Color(0xFF00C853) else Color.Red,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(text = "Restore Target User Earning Limits", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text(text = "Unrestrict daily spins limit & ads watched", fontSize = 11.sp, color = Color.Gray)
            }
            Button(
                onClick = {
                    viewModel.adminResetDailyLimits()
                    showToast("User daily activity loops reset!")
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) {
                Text(text = "RESET DAILY", color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp)
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Payout review logs list
        Text(
            text = "Review Payout Approvals Request",
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(10.dp))

        val pendingRequests = withdrawals.filter { it.status == "PENDING" }
        if (pendingRequests.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(text = "No pending withdrawal requests in cue.", color = Color.Gray, fontSize = 12.sp)
            }
        } else {
            pendingRequests.forEach { pending ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Color.Red.copy(0.4f)),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(text = "${pending.method} Transfer Requested", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(text = "Title: ${pending.accountTitle}", fontSize = 11.sp, color = Color.Gray)
                                Text(text = "Wallet Number: ${pending.accountNo}", fontSize = 11.sp, color = Color.Gray)
                            }
                            Text(text = "${pending.amount} PKR", fontWeight = FontWeight.Black, fontSize = 16.sp, color = Color.White)
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        if (selectedToRejectRequestId == pending.id) {
                            // Reject notes input form
                            Column {
                                OutlinedTextField(
                                    value = rejectReason,
                                    onValueChange = { rejectReason = it },
                                    label = { Text("Rejection reason notes") },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            viewModel.adminRejectWithdrawal(pending.id, rejectReason)
                                            selectedToRejectRequestId = null
                                            rejectReason = ""
                                            showToast("Withdrawal rejected & PKR refunded!")
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Red)
                                    ) {
                                        Text("Confirm Reject")
                                    }
                                    Button(
                                        onClick = { selectedToRejectRequestId = null },
                                        colors = ButtonDefaults.buttonColors(containerColor = Color.Gray)
                                    ) {
                                        Text("Discard")
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Button(
                                    onClick = {
                                        viewModel.adminApproveWithdrawal(pending.id)
                                        showToast("Withdrawal successful! Auto-API payout fired.")
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C853)),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Approve Payout", color = Color.Black, fontWeight = FontWeight.Bold)
                                }

                                Button(
                                    onClick = { selectedToRejectRequestId = pending.id },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color.Red),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Reject Note", color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
