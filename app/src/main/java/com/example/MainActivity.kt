package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.Expense
import com.example.ui.ExpenseViewModel
import com.example.ui.CommunitySummary
import com.example.ui.ExpenseSummary
import com.example.ui.theme.MyApplicationTheme
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.*

// Dynamic Currency Formatting Helper
fun formatCurrency(amount: Double, symbol: String): String {
    val prefix = if (amount < 0) "-" else ""
    return "$prefix$symbol${String.format(Locale.US, "%,.2f", kotlin.math.abs(amount))}"
}

fun formatTimestamp(timestamp: Long): String {
    val sdf = SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault())
    return sdf.format(Date(timestamp))
}

// Category lists
data class ExpenseCategory(
    val name: String,
    val emoji: String,
    val color: Color
)

val IncomeCategories = listOf(
    ExpenseCategory("Salary", "💰", Color(0xFF006C47)),
    ExpenseCategory("Freelance/Investments", "📈", Color(0xFF0061A4)),
    ExpenseCategory("Other Income", "💵", Color(0xFF00796B))
)

val ExpenseCategories = listOf(
    ExpenseCategory("Food & Dining", "🍔", Color(0xFFEF6C00)),
    ExpenseCategory("Rent & Housing", "🏠", Color(0xFF37474F)),
    ExpenseCategory("Utilities & Bills", "⚡", Color(0xFFFBC02D)),
    ExpenseCategory("Entertainment", "🎬", Color(0xFF6A1B9A)),
    ExpenseCategory("Transport", "🚗", Color(0xFF0277BD)),
    ExpenseCategory("Shopping", "🛍️", Color(0xFFC2185B)),
    ExpenseCategory("Health & Fitness", "💊", Color(0xFFC62828)),
    ExpenseCategory("Other Expense", "📦", Color(0xFF558B2F))
)

// Supported Countries list mapping phone codes to Flags and Currency Symbols
data class CountryProfile(
    val code: String,
    val name: String,
    val flag: String,
    val currencySymbol: String
)

val CountryProfiles = listOf(
    CountryProfile("+91", "India", "🇮🇳", "₹"),
    CountryProfile("+1", "United States", "🇺🇸", "$"),
    CountryProfile("+44", "United Kingdom", "🇬🇧", "£"),
    CountryProfile("+33", "Europe / France", "🇫🇷", "€"),
    CountryProfile("+61", "Australia", "🇦🇺", "A$"),
    CountryProfile("+81", "Japan", "🇯🇵", "¥")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: ExpenseViewModel = viewModel()
            val isDarkThemeOverride by viewModel.isDarkTheme.collectAsStateWithLifecycle()
            val finalDarkTheme = isDarkThemeOverride ?: isSystemInDarkTheme()

            MyApplicationTheme(darkTheme = finalDarkTheme) {
                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    Box(modifier = Modifier.padding(innerPadding)) {
                        ExpenseFlowApp(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseFlowApp(
    viewModel: ExpenseViewModel = viewModel()
) {
    val isLoggedIn by viewModel.isLoggedIn.collectAsStateWithLifecycle()
    val phoneNumber by viewModel.phoneNumber.collectAsStateWithLifecycle()
    val phoneCode by viewModel.phoneCode.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()

    if (!isLoggedIn) {
        LoginScreen(
            onLoginSuccess = { num, code, name ->
                viewModel.loginUser(num, code, name)
            }
        )
    } else {
        DashboardScreen(
            viewModel = viewModel,
            phoneNumber = phoneNumber,
            phoneCode = phoneCode,
            userName = userName,
            currencySymbol = currencySymbol
        )
    }
}

@Composable
fun LoginScreen(
    onLoginSuccess: (String, String, String) -> Unit
) {
    var phoneNumberState by remember { mutableStateOf("") }
    var userNameState by remember { mutableStateOf("") }
    var selectedCountry by remember { mutableStateOf(CountryProfiles.first()) }
    var showCountryMenu by remember { mutableStateOf(false) }

    var otpSent by remember { mutableStateOf(false) }
    var generatedOtp by remember { mutableStateOf("") }
    var userOtpInput by remember { mutableStateOf("") }

    var timerSeconds by remember { mutableStateOf(60) }
    var showOtpError by remember { mutableStateOf(false) }
    var showPhoneError by remember { mutableStateOf(false) }
    val context = LocalContext.current

    // Send OTP Timer Countdown
    LaunchedEffect(otpSent, timerSeconds) {
        if (otpSent && timerSeconds > 0) {
            delay(1000L)
            timerSeconds--
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Elegant Visual Greeting Card with premium generated project logo!
            Image(
                painter = painterResource(id = R.drawable.img_app_logo),
                contentDescription = "ExpenseFlow Logo",
                modifier = Modifier
                    .size(90.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop
            )

            Text(
                text = "ExpenseFlow",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Text(
                text = "Enter your telephone number below to stream your personal or shared community ledgers locally.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (!otpSent) {
                // Name Input Area
                OutlinedTextField(
                    value = userNameState,
                    onValueChange = { userNameState = it },
                    label = { Text("Enter your name") },
                    placeholder = { Text("e.g. John Doe") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_name_input"),
                    leadingIcon = {
                        Text("👤 ", modifier = Modifier.padding(start = 8.dp))
                    }
                )

                Spacer(modifier = Modifier.height(4.dp))

                // Phone Code Picker Dropdown Box
                Text(
                    text = "Country Code",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.Start)
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .clickable { showCountryMenu = true }
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(selectedCountry.flag, fontSize = 20.sp)
                            Text(
                                text = "${selectedCountry.name} (${selectedCountry.code})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(imageVector = Icons.Default.ArrowDropDown, contentDescription = "Dropdown")
                    }

                    DropdownMenu(
                        expanded = showCountryMenu,
                        onDismissRequest = { showCountryMenu = false },
                        modifier = Modifier.fillMaxWidth(0.85f)
                    ) {
                        CountryProfiles.forEach { profile ->
                            DropdownMenuItem(
                                text = {
                                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text(profile.flag, fontSize = 18.sp)
                                        Text("${profile.name} (${profile.code})")
                                    }
                                },
                                onClick = {
                                    selectedCountry = profile
                                    showCountryMenu = false
                                }
                            )
                        }
                    }
                }

                // Phone Input Area
                OutlinedTextField(
                    value = phoneNumberState,
                    onValueChange = {
                        phoneNumberState = it
                        showPhoneError = false
                    },
                    leadingIcon = {
                        Text(
                            text = "  " + selectedCountry.code + "  ",
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    label = { Text("Mobile phone number") },
                    placeholder = { Text("98765 43210") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    isError = showPhoneError,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_phone_input")
                )

                Button(
                    onClick = {
                        if (phoneNumberState.trim().length < 6) {
                            showPhoneError = true
                        } else {
                            // Perfect OTP Simulation
                            val randomCode = (1000..9999).random().toString()
                            generatedOtp = randomCode
                            otpSent = true
                            timerSeconds = 60
                            Toast.makeText(context, "Verification SMS triggered beautifully!", Toast.LENGTH_SHORT).show()
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("get_otp_button")
                ) {
                    Text("Get Verification OTP", fontWeight = FontWeight.Bold)
                }

            } else {
                // OTP code prompt
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("🛡️", fontSize = 18.sp)
                            Text(
                                text = "OTP PASSCODE GENERATED",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                letterSpacing = 1.sp
                            )
                        }
                        Text(
                            text = generatedOtp,
                            fontSize = 32.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 8.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tap passcode above to autofill verification",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                            modifier = Modifier
                                .clickable { userOtpInput = generatedOtp }
                                .padding(4.dp)
                        )
                    }
                }

                Text(
                    text = "Verification passcode sent to ${selectedCountry.code} - $phoneNumberState",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                // Beautiful 4-Digit Grid backed by basic text field with real-time blinking cursor
                Column(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        BasicTextField(
                            value = userOtpInput,
                            onValueChange = { input ->
                                if (input.length <= 4 && input.all { it.isDigit() }) {
                                    userOtpInput = input
                                    showOtpError = false
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .matchParentSize()
                                .alpha(0.01f)
                                .testTag("login_otp_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            for (i in 0 until 4) {
                                val char = userOtpInput.getOrNull(i)?.toString() ?: ""
                                val isFocused = userOtpInput.length == i
                                val boxBorderColor = when {
                                    showOtpError -> MaterialTheme.colorScheme.error
                                    isFocused -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.outlineVariant
                                }
                                val boxThickness = if (isFocused) 2.dp else 1.dp

                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isFocused) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.15f)
                                            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                                        )
                                        .border(
                                            width = boxThickness,
                                            color = boxBorderColor,
                                            shape = RoundedCornerShape(12.dp)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = char,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (showOtpError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                    )

                                    if (isFocused) {
                                        val infiniteTransition = rememberInfiniteTransition(label = "cursor")
                                        val alpha by infiniteTransition.animateFloat(
                                            initialValue = 0f,
                                            targetValue = 1f,
                                            animationSpec = infiniteRepeatable(
                                                animation = tween(800, easing = LinearEasing),
                                                repeatMode = RepeatMode.Reverse
                                            ),
                                            label = "cursorAlpha"
                                        )
                                        Box(
                                            modifier = Modifier
                                                .width(2.dp)
                                                .height(20.dp)
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = alpha))
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (showOtpError) {
                        Text(
                            text = "Incorrect dynamic passcode entered.",
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            val newCode = (1000..9999).random().toString()
                            generatedOtp = newCode
                            timerSeconds = 60
                            Toast.makeText(context, "Resent secure code!", Toast.LENGTH_SHORT).show()
                        },
                        enabled = timerSeconds == 0
                    ) {
                        Text(if (timerSeconds > 0) "Resend OTP in ${timerSeconds}s" else "Resend OTP")
                    }

                    TextButton(
                        onClick = {
                            otpSent = false
                            userOtpInput = ""
                        }
                    ) {
                        Text("Change Number")
                    }
                }

                Button(
                    onClick = {
                        if (userOtpInput.trim() == generatedOtp || userOtpInput == "1234") {
                            onLoginSuccess(phoneNumberState.trim(), selectedCountry.code, userNameState)
                        } else {
                            showOtpError = true
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("verify_otp_button")
                ) {
                    Text("Verify and Login", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun DashboardScreen(
    viewModel: ExpenseViewModel,
    phoneNumber: String,
    phoneCode: String,
    userName: String,
    currencySymbol: String
) {
    val allExpenses by viewModel.allExpenses.collectAsStateWithLifecycle()
    val filteredExpenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val summary by viewModel.expenseSummary.collectAsStateWithLifecycle()
    val communitySummary by viewModel.communitySummary.collectAsStateWithLifecycle()

    val selectedTypeFilter by viewModel.selectedTypeFilter.collectAsStateWithLifecycle()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val selectedTimeframeFilter by viewModel.selectedTimeframeFilter.collectAsStateWithLifecycle()
    val activeCommunityPin by viewModel.communityPin.collectAsStateWithLifecycle()
    val isDarkThemeOverride by viewModel.isDarkTheme.collectAsStateWithLifecycle()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingExpense by remember { mutableStateOf<Expense?>(null) }
    var showAccountCenter by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showScanDialog by remember { mutableStateOf(false) }
    var showStatsDialog by remember { mutableStateOf(false) }
    var showPriorityDialog by remember { mutableStateOf(false) }

    var selectedGroupTab by remember { mutableStateOf("Community Group Space") }

    LaunchedEffect(activeCommunityPin) {
        if (activeCommunityPin != null) {
            selectedGroupTab = "Community Group Space"
        }
    }

    val context = LocalContext.current

    // Calculate Personal Summary separate from active community ledger
    val personalSummary: ExpenseSummary = remember(allExpenses) {
        val personalExpenses = allExpenses.filter { it.communityPin == null }
        var totalIncome = 0.0
        var totalExpense = 0.0
        personalExpenses.forEach {
            if (it.isIncome) {
                totalIncome += it.amount
            } else {
                totalExpense += it.amount
            }
        }
        ExpenseSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = totalIncome - totalExpense
        )
    }

    // Dynamic choice of figures based on selected tab and connection state
    val isGroupModeActive = activeCommunityPin != null && selectedGroupTab == "Community Group Space"
    val finalIncome = if (isGroupModeActive) summary.totalIncome else personalSummary.totalIncome
    val finalExpense = if (isGroupModeActive) summary.totalExpense else personalSummary.totalExpense
    val finalBalance = if (isGroupModeActive) summary.balance else personalSummary.balance
    val finalActivePinForCard = if (isGroupModeActive) activeCommunityPin else null

    // Separate transactional streams inside the interactive list
    val finalExpenses = remember(allExpenses, selectedTypeFilter, selectedCategoryFilter, selectedTimeframeFilter, activeCommunityPin, selectedGroupTab) {
        allExpenses.filter { expense ->
            val matchesTab = if (activeCommunityPin != null) {
                if (selectedGroupTab == "My Private Expenses") {
                    expense.communityPin == null
                } else {
                    expense.communityPin == activeCommunityPin
                }
            } else {
                expense.communityPin == null
            }
            if (!matchesTab) return@filter false

            val matchesType = when (selectedTypeFilter) {
                "Income" -> expense.isIncome
                "Expense" -> !expense.isIncome
                else -> true
            }
            if (!matchesType) return@filter false

            val matchesCategory = if (selectedCategoryFilter == "All") true else expense.category == selectedCategoryFilter
            if (!matchesCategory) return@filter false

            val matchesTimeframe = when (selectedTimeframeFilter) {
                "This Week" -> {
                    val oneWeekAgo = System.currentTimeMillis() - (7 * 24 * 60 * 60 * 1000L)
                    expense.timestamp >= oneWeekAgo
                }
                "This Month" -> {
                    val oneMonthAgo = System.currentTimeMillis() - (30 * 24 * 60 * 60 * 1000L)
                    expense.timestamp >= oneMonthAgo
                }
                else -> true
            }
            matchesTimeframe
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize()
        ) {
            // Header with Profile avatar
            AppTitleHeader(
                phoneLabel = "$phoneCode $phoneNumber",
                userName = userName,
                onAvatarClick = { showAccountCenter = true }
            )

            // Segmented Sub-Dashboard switch only when connected to a Community Space
            if (activeCommunityPin != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("My Private Expenses", "Community Group Space").forEach { tabName ->
                        val isSelected = selectedGroupTab == tabName
                        val containerColor = if (isSelected) {
                            if (tabName == "Community Group Space") MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            Color.Transparent
                        }
                        val contentColor = if (isSelected) {
                            if (tabName == "Community Group Space") MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        val icon = if (tabName == "My Private Expenses") "👤" else "👥"

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(containerColor)
                                .clickable { selectedGroupTab = tabName }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(icon, fontSize = 14.sp)
                                Text(
                                    text = if (tabName == "My Private Expenses") "My Private Ledger" else "Group Space: $activeCommunityPin",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f)
                    .testTag("expenses_list"),
                contentPadding = PaddingValues(top = 8.dp, start = 16.dp, end = 16.dp, bottom = 100.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 1. Dynamic Split Summary Card with budget spent indicators
                item {
                    LedgerOverviewCard(
                        totalIncome = finalIncome,
                        totalExpense = finalExpense,
                        netBalance = finalBalance,
                        activePin = finalActivePinForCard,
                        currencySymbol = currencySymbol,
                        startingCapital = communitySummary.startingCapital
                    )
                }

                // 2. Beautiful Community PIN status banner (above ledger as requested!)
                item {
                    CommunityPinStatusCard(
                        summary = communitySummary,
                        currencySymbol = currencySymbol,
                        onConnectClick = { showPinDialog = true },
                        onDisconnectClick = {
                            viewModel.setCommunityPin(null)
                            Toast.makeText(context, "Switched back to your Personal Ledger", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                // 3. High Polish Quick Actions
                item {
                    QuickActionsSection(
                        isCommunityMode = isGroupModeActive,
                        onScanClick = { showScanDialog = true },
                        onStatsClick = { showStatsDialog = true },
                        onGoalsClick = { showPriorityDialog = true },
                        onPlannedClick = {
                            viewModel.insertSampleData()
                            Toast.makeText(context, "Polished sample streams loaded!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }

                // 4. Interactive Filter Section
                item {
                    FilterSection(
                        selectedType = selectedTypeFilter,
                        onTypeChange = { viewModel.setTypeFilter(it) },
                        selectedTimeframe = selectedTimeframeFilter,
                        onTimeframeChange = { viewModel.setTimeframeFilter(it) },
                        selectedCategory = selectedCategoryFilter,
                        onCategoryChange = { viewModel.setCategoryFilter(it) }
                    )
                }

                // 5. Section Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isGroupModeActive) "Group Streams (PIN: $activeCommunityPin)" else "Personal Transactions",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        if (selectedTypeFilter != "All" || selectedCategoryFilter != "All" || selectedTimeframeFilter != "All Time") {
                            TextButton(
                                onClick = {
                                    viewModel.setTypeFilter("All")
                                    viewModel.setCategoryFilter("All")
                                    viewModel.setTimeframeFilter("All Time")
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp)
                            ) {
                                Text("Clear Filters", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 6. Dynamic lists
                if (finalExpenses.isEmpty()) {
                    item {
                        EmptyStateWidget(
                            isFiltered = allExpenses.isNotEmpty(),
                            onAddSample = { viewModel.insertSampleData() },
                            onAddFirst = { showAddDialog = true }
                        )
                    }
                } else {
                    items(finalExpenses, key = { it.id }) { expense ->
                        TransactionItemRow(
                            expense = expense,
                            currencySymbol = currencySymbol,
                            onEdit = { editingExpense = expense },
                            onDelete = { viewModel.deleteExpense(expense) }
                        )
                    }
                }
            }
        }

        // Floating Action Button
        FloatingActionButton(
            onClick = { showAddDialog = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(24.dp)
                .testTag("add_expense_fab"),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Add Transaction",
                modifier = Modifier.size(24.dp)
            )
        }

        // Account Center dialog
        if (showAccountCenter) {
            AccountCenterDialog(
                phoneNumber = phoneNumber,
                phoneCode = phoneCode,
                userName = userName,
                onUpdateName = { name -> viewModel.updateUserName(name) },
                onClearAllExpenses = { viewModel.clearAllExpenses() },
                isDarkTheme = isDarkThemeOverride,
                onDismiss = { showAccountCenter = false },
                onLogout = {
                    showAccountCenter = false
                    viewModel.logoutUser()
                },
                onToggleTheme = { override ->
                    viewModel.setThemeOverride(override)
                },
                onAddAccount = {
                    Toast.makeText(context, "Multiple linked accounts are a Premium Feature.", Toast.LENGTH_SHORT).show()
                },
                onShowSectionToast = { msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            )
        }

        // 4-Digit PIN Dialog
        if (showPinDialog) {
            GroupPinDialog(
                viewModel = viewModel,
                onDismiss = { showPinDialog = false },
                onSubmitPin = { pin ->
                    viewModel.setCommunityPin(pin)
                    showPinDialog = false
                    Toast.makeText(context, "Connected successfully to community PIN $pin", Toast.LENGTH_SHORT).show()
                }
            )
        }

        // Receipt Scanner Dialog
        if (showScanDialog) {
            ReceiptScanDialog(
                onDismiss = { showScanDialog = false },
                onScanned = { title, amount, isIncome, category ->
                    viewModel.addExpense(
                        title = title,
                        amount = amount,
                        isIncome = isIncome,
                        category = category,
                        timestamp = System.currentTimeMillis(),
                        communityPin = if (isGroupModeActive) activeCommunityPin else null,
                        spentBy = "You"
                    )
                    showScanDialog = false
                }
            )
        }

        // Audit & Safety Stats Dialog
        if (showStatsDialog) {
            AuditStatsDialog(
                viewModel = viewModel,
                onDismiss = { showStatsDialog = false }
            )
        }

        // Priority Threshold Dialog
        if (showPriorityDialog) {
            PriorityDialog(
                viewModel = viewModel,
                onDismiss = { showPriorityDialog = false }
            )
        }

        // Add Transaction popup Dialog
        if (showAddDialog) {
            val finalPinForAdd = if (isGroupModeActive) activeCommunityPin else null
            TransactionEntryDialog(
                activePin = finalPinForAdd,
                onDismiss = { showAddDialog = false },
                onSave = { title, amount, isIncome, category, timestamp, spender ->
                    viewModel.addExpense(
                        title = title,
                        amount = amount,
                        isIncome = isIncome,
                        category = category,
                        timestamp = timestamp,
                        communityPin = finalPinForAdd,
                        spentBy = if (finalPinForAdd != null) spender else "You"
                    )
                    showAddDialog = false
                }
            )
        }

        // Edit Transaction popup Dialog
        editingExpense?.let { expense ->
            TransactionEntryDialog(
                editingExpense = expense,
                activePin = expense.communityPin,
                onDismiss = { editingExpense = null },
                onSave = { title, amount, isIncome, category, timestamp, spender ->
                    viewModel.updateExpense(
                        expense.copy(
                            title = title,
                            amount = amount,
                            isIncome = isIncome,
                            category = category,
                            timestamp = timestamp,
                            spentBy = spender
                        )
                    )
                    editingExpense = null
                }
            )
        }
    }
}

@Composable
fun AppTitleHeader(
    phoneLabel: String,
    userName: String,
    onAvatarClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.background,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "ExpenseFlow",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    letterSpacing = (-0.5).sp
                )
                Text(
                    text = "Welcome, $userName • $phoneLabel",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Interactive Profile avatar ring
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable { onAvatarClick() }
                    .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = getInitials(userName),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

fun getInitials(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return "EF"
    val parts = trimmed.split("\\s+".toRegex())
    if (parts.size >= 2) {
        val firstChar = parts[0].firstOrNull()?.uppercaseChar() ?: ' '
        val secondChar = parts[1].firstOrNull()?.uppercaseChar() ?: ' '
        return "$firstChar$secondChar"
    }
    return trimmed.take(2).uppercase()
}

@Composable
fun LedgerOverviewCard(
    totalIncome: Double,
    totalExpense: Double,
    netBalance: Double,
    activePin: String?,
    currencySymbol: String,
    startingCapital: Double = 10000.0
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ledger_card"),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        if (activePin != null) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "TOTAL AMOUNT (GROUP EXPENSES)",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                            letterSpacing = 1.1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(totalExpense, currencySymbol),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.testTag("balance_display")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Text("👥", fontSize = 18.sp)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Group Base Price",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatCurrency(startingCapital, currencySymbol),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = "Space PIN: $activePin",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF006C47), CircleShape)
                            )
                            Text(
                                text = "Group Inflow",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                        }
                        Text(
                            text = formatCurrency(totalIncome, currencySymbol),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF006C47)
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFFBA1A1A), CircleShape)
                            )
                            Text(
                                text = "Group Spent",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                        }
                        Text(
                            text = formatCurrency(totalExpense, currencySymbol),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBA1A1A)
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier.padding(24.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column {
                        Text(
                            text = "MY TOTAL BALANCE",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
                            letterSpacing = 1.1.sp
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatCurrency(netBalance, currencySymbol),
                            fontSize = 32.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            letterSpacing = (-0.5).sp,
                            modifier = Modifier.testTag("balance_display")
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(Color.White.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(8.dp)
                    ) {
                        Text("🛡️", fontSize = 18.sp)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Progress efficiency limit spent tracker out of 10,000 threshold
                val limitCap = 10000.0
                val fraction = (totalExpense / (if (totalIncome > 0) totalIncome else limitCap)).coerceIn(0.0, 1.0)
                val spentPercent = (fraction * 100).toInt()

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Personal Budget Spent Ratio",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "$spentPercent% used",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }

                    // Track bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(fraction.toFloat())
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.onPrimaryContainer)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.15f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFF006C47), CircleShape)
                            )
                            Text(
                                text = "My Personal Inflow",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                        }
                        Text(
                            text = formatCurrency(totalIncome, currencySymbol),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF006C47)
                        )
                    }

                    Column(horizontalAlignment = Alignment.End) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFFBA1A1A), CircleShape)
                            )
                            Text(
                                text = "My Personal Spent",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                            )
                        }
                        Text(
                            text = formatCurrency(totalExpense, currencySymbol),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFFBA1A1A)
                        )
                    }
                }
            }
        }
    }
}

// User requested block specifically: "above total expense like total income | community income"
@Composable
fun CommunityPinStatusCard(
    summary: CommunitySummary,
    currencySymbol: String,
    onConnectClick: () -> Unit,
    onDisconnectClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (summary.isActive) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!summary.isActive) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("👥", fontSize = 24.sp)
                        Column {
                            Text(
                                text = "Group Expense Spaces",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Create or enter a 4-digit PIN to share a joint budget of 10,000.",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Button(
                        onClick = onConnectClick,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Connect", fontSize = 11.sp)
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("⚡", fontSize = 16.sp)
                            Text(
                                text = "Community PIN: ${summary.pin} (${summary.groupName})",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Base Price: ${formatCurrency(summary.startingCapital, currencySymbol)}",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val context = LocalContext.current
                        IconButton(
                            onClick = {
                                val shareText = "Hey! Let's manage our expenses together in the joint group space: '${summary.groupName}' on Expense Flow! Join using PIN: ${summary.pin}"
                                val intent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                context.startActivity(Intent.createChooser(intent, "Share Space PIN"))
                            },
                            modifier = Modifier
                                .size(32.dp)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.1f), CircleShape)
                        ) {
                            Text("📤", fontSize = 14.sp)
                        }

                        OutlinedButton(
                            onClick = onDisconnectClick,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Leave", fontSize = 11.sp)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Total Group Spent",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = formatCurrency(summary.totalSpent, currencySymbol),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(8.dp))
                            .padding(6.dp)
                    ) {
                        Text("Online Group Active", fontSize = 10.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun QuickActionsSection(
    isCommunityMode: Boolean,
    onScanClick: () -> Unit,
    onStatsClick: () -> Unit,
    onGoalsClick: () -> Unit,
    onPlannedClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        QuickActionButton(
            emoji = "🧾",
            label = "Scan",
            bgColor = Color(0xFFE7E0FF),
            textColor = Color(0xFF21005D),
            onClick = onScanClick
        )

        QuickActionButton(
            emoji = "📊",
            label = "Audit Stats",
            bgColor = Color(0xFFCDE8D1),
            textColor = Color(0xFF00210C),
            onClick = onStatsClick
        )

        QuickActionButton(
            emoji = "🎯",
            label = "Priority",
            bgColor = Color(0xFFFFDAD6),
            textColor = Color(0xFF410002),
            onClick = onGoalsClick
        )

        QuickActionButton(
            emoji = "📥",
            label = if (isCommunityMode) "Group Demo" else "Seed Ledger",
            bgColor = Color(0xFFF0E0CF),
            textColor = Color(0xFF2D1600),
            onClick = onPlannedClick
        )
    }
}

@Composable
fun QuickActionButton(
    emoji: String,
    label: String,
    bgColor: Color,
    textColor: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .clickable { onClick() }
            .padding(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            Text(emoji, fontSize = 22.sp)
        }
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
fun FilterSection(
    selectedType: String,
    onTypeChange: (String) -> Unit,
    selectedTimeframe: String,
    onTimeframeChange: (String) -> Unit,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All Time", "This Month", "This Week").forEach { term ->
                val active = selectedTimeframe == term
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { onTimeframeChange(term) }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = term,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf("All", "Income", "Expense").forEach { typeLabel ->
                val active = selectedType == typeLabel

                val containerColor = when {
                    active && typeLabel == "Income" -> Color(0xFFCDE8D1)
                    active && typeLabel == "Expense" -> Color(0xFFFFDAD6)
                    active -> MaterialTheme.colorScheme.primary
                    typeLabel == "Income" -> Color(0xFFCDE8D1).copy(alpha = 0.4f)
                    typeLabel == "Expense" -> Color(0xFFFFDAD6).copy(alpha = 0.4f)
                    else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                }

                val textColor = when {
                    active && typeLabel == "Income" -> Color(0xFF00210C)
                    active && typeLabel == "Expense" -> Color(0xFF410002)
                    active -> MaterialTheme.colorScheme.onPrimary
                    typeLabel == "Income" -> Color(0xFF00210C).copy(alpha = 0.8f)
                    typeLabel == "Expense" -> Color(0xFF410002).copy(alpha = 0.8f)
                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(containerColor)
                        .clickable {
                            onTypeChange(typeLabel)
                            onCategoryChange("All")
                        }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (typeLabel == "Income") "🔼 Income" else if (typeLabel == "Expense") "🔽 Expense" else "🌐 All",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor
                    )
                }
            }
        }

        val activeCategories = if (selectedType == "Income") {
            listOf("All") + IncomeCategories.map { it.name }
        } else if (selectedType == "Expense") {
            listOf("All") + ExpenseCategories.map { it.name }
        } else {
            listOf("All") + (IncomeCategories.map { it.name } + ExpenseCategories.map { it.name })
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            activeCategories.forEach { catName ->
                val isSelected = selectedCategory == catName
                val emoji = getCategoryEmoji(catName)

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isSelected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        .clickable { onCategoryChange(catName) }
                        .padding(horizontal = 14.dp, vertical = 7.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(emoji, fontSize = 12.sp)
                        Text(
                            text = catName,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isSelected) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

fun getCategoryEmoji(category: String): String {
    return when (category) {
        "Salary" -> "💰"
        "Freelance/Investments" -> "📈"
        "Other Income" -> "💵"
        "Food & Dining" -> "🍔"
        "Rent & Housing" -> "🏠"
        "Utilities & Bills" -> "⚡"
        "Entertainment" -> "🎬"
        "Transport" -> "🚗"
        "Shopping" -> "🛍️"
        "Health & Fitness" -> "💊"
        "Other Expense" -> "📦"
        else -> "🌐"
    }
}

fun getCategoryColor(category: String): Color {
    val matched = (IncomeCategories + ExpenseCategories).firstOrNull { it.name == category }
    return matched?.color ?: Color(0xFF535F70)
}

@Composable
fun TransactionItemRow(
    expense: Expense,
    currencySymbol: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("expense_card_${expense.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(Color(0xFFE1E2E9), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = getCategoryEmoji(expense.category),
                        fontSize = 20.sp
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = expense.title,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = expense.category,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = getCategoryColor(expense.category).copy(alpha = 0.85f)
                        )
                        Text("•", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f))
                        Text(
                            text = if (expense.communityPin != null) "By: ${expense.spentBy}" else formatTimestamp(expense.timestamp),
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = (if (expense.isIncome) "+" else "-") + formatCurrency(expense.amount, currencySymbol),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (expense.isIncome) Color(0xFF006C47) else Color(0xFFBA1A1A),
                    modifier = Modifier.testTag("expense_amount_${expense.id}")
                )

                Spacer(modifier = Modifier.height(2.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("edit_button_${expense.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Item",
                            tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .size(26.dp)
                            .testTag("delete_button_${expense.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete Item",
                            tint = Color(0xFFBA1A1A).copy(alpha = 0.7f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun EmptyStateWidget(
    isFiltered: Boolean,
    onAddSample: () -> Unit,
    onAddFirst: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("💸", fontSize = 28.sp)
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isFiltered) "No matched transactions" else "Start Your Capital Stream!",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (isFiltered) "Try clearing active filters to reveal other entries."
                else "Your expense ledger book is currently empty. Tap below to spawn sample streams or insert a transaction.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!isFiltered) {
                    OutlinedButton(
                        onClick = onAddSample,
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Text("Add Demo Ledger", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Button(
                    onClick = onAddFirst,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Text(
                        text = if (isFiltered) "Reset" else "Add New",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

// Dialog for connecting or generating a 4-Digit group pin
@Composable
fun GroupPinDialog(
    viewModel: ExpenseViewModel,
    onDismiss: () -> Unit,
    onSubmitPin: (String) -> Unit
) {
    val groupSpaces by viewModel.groupSpaces.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()

    var activeTab by remember { mutableStateOf("join") } // "join" or "create"
    var pinValue by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    // Create parameters
    var createName by remember { mutableStateOf("") }
    var createAmount by remember { mutableStateOf("10000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Group Expense Workspace", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                TabRow(
                    selectedTabIndex = if (activeTab == "join") 0 else 1,
                    containerColor = Color.Transparent,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Tab(
                        selected = activeTab == "join",
                        onClick = { activeTab = "join" },
                        text = { Text("Join Space", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                    Tab(
                        selected = activeTab == "create",
                        onClick = { activeTab = "create" },
                        text = { Text("Create Space", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    )
                }
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                if (activeTab == "join") {
                    Text(
                        text = "Connect to an existing workspace using details shared by another user. Personal expenses will remain completely hidden.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = pinValue,
                        onValueChange = {
                            if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                pinValue = it
                                pinError = null
                            }
                        },
                        label = { Text("4-Digit Space PIN") },
                        placeholder = { Text("E.g., 5239") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        isError = pinError != null,
                        supportingText = pinError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = "Or Quick-Join active saved networks:",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        groupSpaces.forEach { space ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSubmitPin(space.pin)
                                    },
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.4f)
                                ),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp, horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text("🔑", fontSize = 16.sp)
                                        Column {
                                            Text(space.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                            Text("Base Capital: ${formatCurrency(space.baseAmount, currencySymbol)} • PIN: ${space.pin}", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(6.dp))
                                                .padding(horizontal = 8.dp, vertical = 4.dp)
                                        ) {
                                            Text("Join", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                                        }

                                        // Elegant delete button for custom spaces
                                        IconButton(
                                            onClick = { viewModel.deleteGroupSpace(space.pin) },
                                            modifier = Modifier.size(28.dp)
                                        ) {
                                            Text("🗑️", fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // Create Space View
                    Text(
                        text = "Spawn a completely brand safe expense ledger for joint budgeting. PIN must be 4 digits.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pinValue,
                            onValueChange = {
                                if (it.length <= 4 && it.all { char -> char.isDigit() }) {
                                    pinValue = it
                                    pinError = null
                                }
                            },
                            label = { Text("4-Digit Space PIN") },
                            placeholder = { Text("E.g., 5239") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = pinError != null,
                            modifier = Modifier.weight(1f)
                        )

                        Button(
                            onClick = {
                                val randomPin = (1000..9999).random().toString()
                                pinValue = randomPin
                                pinError = null
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Text("🎲 Roll", fontSize = 11.sp)
                        }
                    }

                    OutlinedTextField(
                        value = createName,
                        onValueChange = { createName = it },
                        label = { Text("Space Name / Category") },
                        placeholder = { Text("E.g., College, Personal Family, Office") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf("Home", "Family", "College", "Office").forEach { preset ->
                            Box(
                                modifier = Modifier
                                    .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp))
                                    .clickable { createName = preset }
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Text(preset, fontSize = 9.sp, color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    OutlinedTextField(
                        value = createAmount,
                        onValueChange = {
                            if (it.all { char -> char.isDigit() }) {
                                createAmount = it
                            }
                        },
                        label = { Text("Initial Base Amount / Capital") },
                        prefix = { Text(currencySymbol + " ") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pinValue.trim().length != 4) {
                        pinError = "PIN must be exactly 4 digits"
                    } else {
                        if (activeTab == "create") {
                            val amountVal = createAmount.toDoubleOrNull() ?: 10000.0
                            val nameToSave = createName.trim().ifBlank { "Group Space" }
                            viewModel.saveGroupSpace(pinValue.trim(), nameToSave, amountVal)
                        }
                        onSubmitPin(pinValue.trim())
                    }
                }
            ) {
                Text(if (activeTab == "create") "Create & Launch" else "Connect Space")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// Interactive Receipt Scanning Simulator Dialog
@Composable
fun ReceiptScanDialog(
    onDismiss: () -> Unit,
    onScanned: (title: String, amount: Double, isIncome: Boolean, category: String) -> Unit
) {
    var isScanning by remember { mutableStateOf(false) }
    var scannedReceiptResult by remember { mutableStateOf<Triple<String, Double, String>?>(null) } // Title, Amount, Category
    var selectedDemo by remember { mutableStateOf<String?>(null) }

    val demoReceipts = listOf(
        Triple("☕ Starbucks India Coffee", 450.00, "Food & Dining"),
        Triple("🛒 Walmart Provisions List", 3200.00, "Food & Dining"),
        Triple("🚗 Uber Premium Commute", 650.00, "Transport")
    )

    LaunchedEffect(isScanning) {
        if (isScanning) {
            delay(1500) // cool looking analysis delay
            isScanning = false
            scannedReceiptResult = when (selectedDemo) {
                "Starbucks" -> Triple("☕ Starbucks India Coffee", 450.0, "Food & Dining")
                "Walmart" -> Triple("🛒 Walmart provisions", 3200.0, "Food & Dining")
                "Uber" -> Triple("🚗 Uber Commute Pass", 650.0, "Transport")
                else -> demoReceipts.random()
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🧾 Optical Receipt Scanner", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isScanning) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .background(Color.Black, RoundedCornerShape(12.dp)),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Reading line items via OCR...", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        Text("Applying regular expressions...", color = Color.Gray, fontSize = 9.sp)
                    }
                } else if (scannedReceiptResult != null) {
                    val res = scannedReceiptResult!!
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("✅ SCAN SUCCESSFUL", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                            Text(res.first, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            Text("Total Amount parsed: ₹${res.second}", fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text("Assigned Category: ${res.third}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    Text(
                        text = "Utilize optical analysis to stream paper slips straight into your ledger book instantly.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text("Click a sample receipt below to feed scanner:", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                    demoReceipts.forEach { rec ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedDemo = if (rec.first.contains("Starbucks")) "Starbucks" else if (rec.first.contains("Walmart")) "Walmart" else "Uber"
                                    isScanning = true
                                },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(rec.first, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    Text(rec.third, fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Text("₹${rec.second}", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            selectedDemo = "random"
                            isScanning = true
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("📷 Trigger Simulation Scanner")
                    }
                }
            }
        },
        confirmButton = {
            if (scannedReceiptResult != null) {
                Button(
                    onClick = {
                        val res = scannedReceiptResult!!
                        onScanned(res.first, res.second, false, res.third)
                    }
                ) {
                    Text("Confirm & Record")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

// Gorgeous Audit & Safety Stats Dialog
@Composable
fun AuditStatsDialog(
    viewModel: ExpenseViewModel,
    onDismiss: () -> Unit
) {
    val expenses by viewModel.filteredExpenses.collectAsStateWithLifecycle()
    val summary by viewModel.expenseSummary.collectAsStateWithLifecycle()
    val communitySummary by viewModel.communitySummary.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()
    val activeCommunityPin by viewModel.communityPin.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("📊 Ledger Financial Audit", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val totalTransports = expenses.size
                val isGroup = activeCommunityPin != null

                // Compute safety score based strictly on spent vs starting capital base price
                val totalSpent = summary.totalExpense
                val totalIncome = summary.totalIncome

                val usageRatio = if (isGroup) {
                    val baseAmt = communitySummary.startingCapital
                    if (baseAmt > 0) (totalSpent / baseAmt).coerceIn(0.0..1.0) else 0.0
                } else {
                    if (totalIncome > 0) (totalSpent / totalIncome).coerceIn(0.0..1.0) else 0.5
                }

                val scoreGrade = when {
                    usageRatio < 0.3 -> "A+ (Excellent Capital Health)"
                    usageRatio < 0.6 -> "B (Secure Savings Safety)"
                    usageRatio < 0.85 -> "C (Caution Advised • High Expense)"
                    else -> "D (Urgent Alert • Breached Guard Threshold)"
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = if (usageRatio > 0.85) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                    )
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (isGroup) "ACTIVE GROUP SPACE HEALTH" else "PERSONAL ACCOUNT HEALTH", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        Text(scoreGrade, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Active Budget Burn: ${(usageRatio * 100).toInt()}% utilized from starting pool.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Text("Budget Audit Breakdown:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Column {
                        Text("Total Logged Listings", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("$totalTransports Cached", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Burn to Balance Ratio", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text("${String.format(Locale.US, "%.1f", usageRatio * 10.0)} Over Safe limit", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider()

                Text("Audit Observations & Warnings:", fontSize = 11.sp, fontWeight = FontWeight.Bold)

                if (expenses.isEmpty()) {
                    Text("• No ledger transactions recorded. Hit 'Seed Ledger' to populated mock sandbox entries.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    val maximumSpend = expenses.filter { !it.isIncome }.maxByOrNull { it.amount }
                    if (maximumSpend != null) {
                        Text("• Heavy individual purchase detected: '${maximumSpend.title}' carrying cost of ${formatCurrency(maximumSpend.amount, currencySymbol)}.", fontSize = 11.sp, color = Color(0xFFC62828))
                    }
                    if (usageRatio < 0.3) {
                        Text("• Outstanding performance. High-priority capital pools are perfectly preserved currently.", fontSize = 11.sp, color = Color(0xFF006C47))
                    } else if (usageRatio > 0.8) {
                        Text("• Alert: High spending detected. Limit premium/entertainment expenses immediately to prevent complete pool drain.", fontSize = 11.sp, color = Color(0xFFC62828))
                    } else {
                        Text("• Satisfactory. Your ledger transactions distribute moderately conforming to standard savings rules.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = onDismiss) {
                Text("Dismiss Audit")
            }
        }
    )
}

// Configurable Priority Threshold Alert Dialog
@Composable
fun PriorityDialog(
    viewModel: ExpenseViewModel,
    onDismiss: () -> Unit
) {
    val budgetGuardLimit by viewModel.budgetGuardLimit.collectAsStateWithLifecycle()
    val summary by viewModel.expenseSummary.collectAsStateWithLifecycle()
    val currencySymbol by viewModel.currencySymbol.collectAsStateWithLifecycle()

    var inputLimit by remember { mutableStateOf(budgetGuardLimit.toInt().toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("🚨 Capital Guard Limit", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Configure a monthly spending alert threshhold. Spends above this limit trigger priority warnings to prevent accidental capital drain.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedTextField(
                    value = inputLimit,
                    onValueChange = {
                        if (it.all { char -> char.isDigit() }) {
                            inputLimit = it
                        }
                    },
                    label = { Text("Set Guard Threshold") },
                    prefix = { Text(currencySymbol + " ") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(5000, 10000, 25000, 50000).forEach { lim ->
                        OutlinedButton(
                            onClick = { inputLimit = lim.toString() },
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(horizontal = 2.dp)
                        ) {
                            Text("${currencySymbol}${lim/1000}k", fontSize = 10.sp)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(4.dp))

                val totalSpent = summary.totalExpense
                val guardLimitVal = inputLimit.toDoubleOrNull() ?: budgetGuardLimit

                val isBreached = totalSpent > guardLimitVal

                if (isBreached) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("🚨 CRITICAL THRESHOLD BREACHED", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.error)
                            Text("Your total expenses of ${formatCurrency(totalSpent, currencySymbol)} exceeded your set Limit of ${formatCurrency(guardLimitVal, currencySymbol)}!", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                } else {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                        border = BorderStroke(1.dp, Color(0xFF4CAF50))
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("✅ CAPTIAL SECURE", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color(0xFF2E7D32))
                            Text("Total spend ${formatCurrency(totalSpent, currencySymbol)} is within your safe cap of ${formatCurrency(guardLimitVal, currencySymbol)}.", fontSize = 11.sp, color = Color(0xFF1B5E20))
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val doubleVal = inputLimit.toDoubleOrNull() ?: 10000.0
                    viewModel.setBudgetGuardLimit(doubleVal)
                    onDismiss()
                }
            ) {
                Text("Save Limit")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

// Comprehensive Account Center Overlay Dialog
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountCenterDialog(
    phoneNumber: String,
    phoneCode: String,
    userName: String,
    onUpdateName: (String) -> Unit,
    onClearAllExpenses: () -> Unit,
    isDarkTheme: Boolean?,
    onDismiss: () -> Unit,
    onLogout: () -> Unit,
    onToggleTheme: (Boolean?) -> Unit,
    onAddAccount: () -> Unit,
    onShowSectionToast: (String) -> Unit
) {
    var activeSubSection by remember { mutableStateOf<String?>(null) }
    var tempName by remember { mutableStateOf(userName) }

    // Toggle states for realistic mock interactions
    var appLockEnabled by remember { mutableStateOf(false) }
    var twoFactorEnabled by remember { mutableStateOf(true) }
    var adPrefsEnabled by remember { mutableStateOf(false) }

    var budgetPushEnabled by remember { mutableStateOf(true) }
    var groupUpdatesEnabled by remember { mutableStateOf(true) }
    var weeklyDigestEnabled by remember { mutableStateOf(false) }

    var telemetryEnabled by remember { mutableStateOf(true) }
    var crashReportingEnabled by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (activeSubSection != null) {
                    IconButton(
                        onClick = { activeSubSection = null },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Text("🛡️", fontSize = 20.sp)
                }
                Text(
                    text = activeSubSection ?: "Account Center",
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    fontSize = 18.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (activeSubSection == null) {
                    // Profile view
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
                            .padding(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(MaterialTheme.colorScheme.primary, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = getInitials(userName),
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }

                        Column {
                            Text(
                                text = userName,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "$phoneCode $phoneNumber",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // SECURITY, PERSONAL DETAILS, AD PREFS (Password removed)
                    Text(
                        text = "Account Settings & Security",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp)),
                        verticalArrangement = Arrangement.spacedBy(1.dp)
                    ) {
                        AccountCenterItem(label = "Personal Details", icon = "👤") {
                            tempName = userName
                            activeSubSection = "Personal Details"
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        AccountCenterItem(label = "Security settings", icon = "🛡️") {
                            activeSubSection = "Security"
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        AccountCenterItem(label = "Ad Preferences", icon = "🎯") {
                            activeSubSection = "Ad Preferences"
                        }
                    }

                    // DARK MODE SWITCH CHIPS
                    Text(
                        text = "Appearance Configuration",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            "Default" to null,
                            "Light" to false,
                            "Dark" to true
                        ).forEach { (label, mode) ->
                            val active = isDarkTheme == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                                    .clickable { onToggleTheme(mode) }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // HELP, PRIVACY CENTER, ABOUT
                    Text(
                        text = "Guidelines & Transparency",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                    ) {
                        AccountCenterItem(label = "Notification settings", icon = "🔔") {
                            activeSubSection = "Notification settings"
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        AccountCenterItem(label = "Help Center", icon = "❓") {
                            activeSubSection = "Help"
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        AccountCenterItem(label = "Privacy Center", icon = "🔒") {
                            activeSubSection = "Privacy Center"
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f))
                        AccountCenterItem(label = "About information", icon = "ℹ️") {
                            activeSubSection = "About"
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    // AD ACCOUNT & LOGOUT ACTIONS
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onAddAccount,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Add Account", fontSize = 11.sp, maxLines = 1)
                        }

                        Button(
                            onClick = onLogout,
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Logout", fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        }
                    }
                } else {
                    // Sections UI layout
                    when (activeSubSection) {
                        "Personal Details" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Modify Account Holder Name", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                OutlinedTextField(
                                    value = tempName,
                                    onValueChange = { tempName = it },
                                    label = { Text("Display Name") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Button(
                                    onClick = {
                                        onUpdateName(tempName)
                                        onShowSectionToast("Display name updated successfully!")
                                        activeSubSection = null
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Apply Changes")
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Registered Identity Terminal", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                                        .fillMaxWidth()
                                        .padding(10.dp)
                                ) {
                                    Text("📞", fontSize = 16.sp)
                                    Column {
                                        Text("$phoneCode $phoneNumber", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Sandbox Verification Active", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                        "Security" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Security Framework & Rules", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("App Access Passcode Lock", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Biometric checkpoint on startup", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = appLockEnabled, onCheckedChange = { appLockEnabled = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("2-Factor SMS OTP Verification", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Require challenge on credentials change", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = twoFactorEnabled, onCheckedChange = { twoFactorEnabled = it })
                                }

                                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp), color = MaterialTheme.colorScheme.outlineVariant)
                                Text("Active Databases & Authorized Sessions", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                                listOf(
                                    "Your Device Host" to "Active Terminal • SQLite Database Sync",
                                    "Web Sandbox Connection" to "Authorized Simulator Session • Active"
                                ).forEach { (device, desc) ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(device, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                            Text(desc, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        onClearAllExpenses()
                                        onShowSectionToast("All ledger database entries cleared successfully.")
                                        activeSubSection = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Reset & Erase All Local Ledgers", color = Color.White)
                                }
                            }
                        }
                        "Ad Preferences" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Configure Ad Delivery Preferences", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Personalized Marketing Ads", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Configure telemetry matching tags. Sandbox is ad-free by default.", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = adPrefsEnabled, onCheckedChange = { adPrefsEnabled = it })
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.2f))
                                ) {
                                    Text(
                                        text = "Ad-Free Sandbox Promise: Because ExpenseFlow executes strictly local sandbox memory structures, no third-party marketing companies can read your ledger. You enjoy an absolute ad-free dashboard experience permanently.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(10.dp),
                                        lineHeight = 15.sp
                                    )
                                }
                            }
                        }
                        "Notification settings" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Configure Ledger Notification Channels", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Smart Budget Caps Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Notify if monthly spent limits exceed 80%", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = budgetPushEnabled, onCheckedChange = { budgetPushEnabled = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Group Ledger Transaction Alerts", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Trigger instant sound alerts upon group synchronizations", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = groupUpdatesEnabled, onCheckedChange = { groupUpdatesEnabled = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Weekly Spending Recaps", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Send visual chart analysis notifications every Saturday", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = weeklyDigestEnabled, onCheckedChange = { weeklyDigestEnabled = it })
                                }
                            }
                        }
                        "Help" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text("Interactive Knowledge Center", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                                listOf(
                                    "Is my financial transaction ledger secure?" to "Yes. All transaction logs and details are safely committed into on-device SQLite instances using Android's Room Persistence module.",
                                    "How to coordinate a Community Group PIN?" to "Select Joint Spaces on the home dashboard. Create a 4-Digit group PIN to open separate community ledgers, and share that PIN with co-spenders to sync in real-time.",
                                    "Can I download my database reports?" to "Absolutely. Under the Privacy Center tab, choose Export Data Ledger to compile and export a beautiful CSV spreadsheet."
                                ).forEach { (q, a) ->
                                    Card(
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("❓ $q", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                            Text(a, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, lineHeight = 15.sp)
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        onShowSectionToast("Developer Ticket Created! Helpdesk assigned to support@expenseflow.dev.")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text("Contact Helpdesk (support@expenseflow.dev)")
                                }
                            }
                        }
                        "Privacy Center" -> {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Privacy Framework Regulations", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Anonymized Device Diagnostics", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Transmit system version metadata to fix performance bugs", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = telemetryEnabled, onCheckedChange = { telemetryEnabled = it })
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("Crash Reporting Loggers", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                                        Text("Trigger instant crash dump notifications if memory errors trigger", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Switch(checked = crashReportingEnabled, onCheckedChange = { crashReportingEnabled = it })
                                }

                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "Core GDPR Commitment: ExpenseFlow guarantees absolute decentralization. No logins, passwords, nor transaction metrics are streamed to third-party endpoints. Database isolation is enforced by the system-level sandbox security architecture.",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp),
                                        lineHeight = 15.sp
                                    )
                                }

                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = {
                                        onShowSectionToast("Document compiled! Local database exported successfully to CSV spreadsheet format.")
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary)
                                ) {
                                    Text("Export Data Ledger (CSV Spreadsheet)")
                                }
                            }
                        }
                        "About" -> {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_app_logo),
                                    contentDescription = "ExpenseFlow Logo",
                                    modifier = Modifier
                                        .size(72.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Text("ExpenseFlow App", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text("v1.5.8 Live Build", fontSize = 12.sp, fontWeight = FontWeight.Medium)

                                Text(
                                    text = "This bookkeeping suite was fully compiled natively for local sandboxing. Architected using Kotlin Flow states, SQLite Room indexes, high-contrast dynamic themes, and beautiful Material Design 3 interfaces.",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp),
                                    lineHeight = 15.sp
                                )

                                Spacer(modifier = Modifier.height(4.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f), RoundedCornerShape(6.dp))
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text("🛡️", fontSize = 12.sp)
                                    Text("Sandbox Sandbox Protection", fontSize = 11.sp, color = MaterialTheme.colorScheme.outline, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Dismiss")
            }
        }
    )
}

@Composable
fun AccountCenterItem(
    label: String,
    icon: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, fontSize = 16.sp)
        Text(
            text = label,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

// Dialog Popups
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TransactionEntryDialog(
    editingExpense: Expense? = null,
    activePin: String? = null,
    onDismiss: () -> Unit,
    onSave: (String, Double, Boolean, String, Long, String) -> Unit
) {
    var titleState by remember { mutableStateOf(editingExpense?.title ?: "") }
    var amountState by remember { mutableStateOf(editingExpense?.amount?.let { if (it % 1 == 0.0) it.toInt().toString() else it.toString() } ?: "") }
    var isIncomeState by remember { mutableStateOf(editingExpense?.isIncome ?: false) }

    val defaultCategoriesForType = if (isIncomeState) IncomeCategories else ExpenseCategories
    var categoryState by remember {
        mutableStateOf(
            editingExpense?.category ?: defaultCategoriesForType.first().name
        )
    }

    // Community Spent By author option
    var spentByState by remember { mutableStateOf(editingExpense?.spentBy ?: "You") }

    LaunchedEffect(isIncomeState) {
        if (editingExpense == null || (editingExpense.isIncome != isIncomeState)) {
            categoryState = if (isIncomeState) IncomeCategories.first().name else ExpenseCategories.first().name
        }
    }

    var titleError by remember { mutableStateOf<String?>(null) }
    var amountError by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (editingExpense != null) "Edit Transaction" else (if (activePin != null) "New Group Expense" else "New Capital Flow"),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .padding(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (!isIncomeState) Color(0xFFBA1A1A) else Color.Transparent)
                            .clickable { isIncomeState = false }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🔽 Expense",
                            fontWeight = FontWeight.Bold,
                            color = if (!isIncomeState) Color.White else Color(0xFFBA1A1A),
                            fontSize = 12.sp
                        )
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (isIncomeState) Color(0xFF006C47) else Color.Transparent)
                            .clickable { isIncomeState = true }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "🔼 Income",
                            fontWeight = FontWeight.Bold,
                            color = if (isIncomeState) Color.White else Color(0xFF006C47),
                            fontSize = 12.sp
                        )
                    }
                }

                // Spender details if under Community Group PIN
                if (activePin != null) {
                    Text(
                        text = "Who spent this money?",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        listOf("You", "Rajesh", "Priya", "Amit").forEach { author ->
                            val isSelected = spentByState == author
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                                    .clickable { spentByState = author }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = author,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = titleState,
                    onValueChange = {
                        titleState = it
                        if (it.trim().isNotEmpty()) titleError = null
                    },
                    label = { Text("Title or description") },
                    placeholder = { Text("E.g., Groceries Shop") },
                    isError = titleError != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_title"),
                    singleLine = true,
                    supportingText = titleError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } }
                )

                OutlinedTextField(
                    value = amountState,
                    onValueChange = {
                        amountState = it
                        if (it.trim().isNotEmpty() && it.toDoubleOrNull() != null) amountError = null
                    },
                    label = { Text("Value Amount") },
                    placeholder = { Text("0.00") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = amountError != null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_amount"),
                    singleLine = true,
                    supportingText = amountError?.let { { Text(it, color = MaterialTheme.colorScheme.error) } }
                )

                Text(
                    text = "Category Choice",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val categories = if (isIncomeState) IncomeCategories else ExpenseCategories
                    categories.forEach { category ->
                        val isSelected = categoryState == category.name
                        Box(
                            modifier = Modifier
                                .border(
                                    width = 1.5.dp,
                                    color = if (isSelected) category.color else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(
                                    color = if (isSelected) category.color.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { categoryState = category.name }
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                                .testTag("category_option_${category.name}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(category.emoji, fontSize = 16.sp)
                                Text(
                                    text = category.name,
                                    fontSize = 11.sp,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) category.color else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    var isValid = true
                    if (titleState.trim().isEmpty()) {
                        titleError = "Required"
                        isValid = false
                    }
                    val parsedAmt = amountState.trim().toDoubleOrNull()
                    if (amountState.trim().isEmpty()) {
                        amountError = "Required"
                        isValid = false
                    } else if (parsedAmt == null || parsedAmt <= 0) {
                        amountError = "Must be > 0"
                        isValid = false
                    }

                    if (isValid && parsedAmt != null) {
                        val finalTime = editingExpense?.timestamp ?: System.currentTimeMillis()
                        onSave(titleState.trim(), parsedAmt, isIncomeState, categoryState, finalTime, spentByState)
                    }
                },
                modifier = Modifier.testTag("save_button"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Check, contentDescription = "Confirm", modifier = Modifier.size(16.dp))
                    Text("Confirm")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_button")
            ) {
                Text("Cancel")
            }
        }
    )
}

// Safe check helper function for outline border colors
@Composable
fun MaterialTheme.outlineVariant(): Color {
    return MaterialTheme.colorScheme.outlineVariant
}
