package com.example.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.Expense
import com.example.data.ExpenseDatabase
import com.example.data.ExpenseRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class GroupSpace(
    val pin: String,
    val name: String,
    val baseAmount: Double
)

class ExpenseViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: ExpenseRepository
    private val prefs = application.getSharedPreferences("expense_flow_prefs", Context.MODE_PRIVATE)

    private val _groupSpaces = MutableStateFlow<List<GroupSpace>>(emptyList())
    val groupSpaces: StateFlow<List<GroupSpace>> = _groupSpaces.asStateFlow()

    private val _isLoggedIn = MutableStateFlow(false)
    val isLoggedIn: StateFlow<Boolean> = _isLoggedIn.asStateFlow()

    private val _phoneCode = MutableStateFlow("+91")
    val phoneCode: StateFlow<String> = _phoneCode.asStateFlow()

    private val _phoneNumber = MutableStateFlow("")
    val phoneNumber: StateFlow<String> = _phoneNumber.asStateFlow()

    private val _userName = MutableStateFlow("John Doe")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _communityPin = MutableStateFlow<String?>(null)
    val communityPin: StateFlow<String?> = _communityPin.asStateFlow()

    private val _isDarkTheme = MutableStateFlow<Boolean?>(null) // null = system, true = dark, false = light
    val isDarkTheme: StateFlow<Boolean?> = _isDarkTheme.asStateFlow()

    private val _budgetGuardLimit = MutableStateFlow(10000.0)
    val budgetGuardLimit: StateFlow<Double> = _budgetGuardLimit.asStateFlow()

    init {
        val database = ExpenseDatabase.getDatabase(application)
        repository = ExpenseRepository(database.expenseDao)

        // Load persistent states from SharedPreferences
        _isLoggedIn.value = prefs.getBoolean("is_logged_in", false)
        _phoneCode.value = prefs.getString("phone_code", "+91") ?: "+91"
        _phoneNumber.value = prefs.getString("phone_number", "") ?: ""
        _userName.value = prefs.getString("user_name", "John Doe") ?: "John Doe"
        _communityPin.value = prefs.getString("community_pin", null)
        _budgetGuardLimit.value = prefs.getFloat("budget_guard_limit", 10000.0f).toDouble()

        val darkThemeValue = prefs.getString("is_dark_theme", "null")
        _isDarkTheme.value = when (darkThemeValue) {
            "true" -> true
            "false" -> false
            else -> null
        }

        loadGroupSpaces()
    }

    private fun loadGroupSpaces() {
        val rawList = prefs.getStringSet("group_spaces_list", null)
        val list = rawList?.mapNotNull { raw ->
            val parts = raw.split("|")
            if (parts.size >= 3) {
                val pin = parts[0]
                val name = parts[1]
                val baseAmount = parts[2].toDoubleOrNull() ?: 10000.0
                GroupSpace(pin, name, baseAmount)
            } else {
                null
            }
        } ?: emptyList()

        val defaults = listOf(
            GroupSpace("5239", "Catering Shared Space", 8000.0),
            GroupSpace("1234", "Co-Working Space", 15000.0),
            GroupSpace("8888", "Family Utilities Group", 20000.0),
            GroupSpace("4321", "Weekend Party Space", 5000.0)
        )
        val combinedList = list.toMutableList()
        defaults.forEach { d ->
            if (combinedList.none { it.pin == d.pin }) {
                combinedList.add(d)
            }
        }

        _groupSpaces.value = combinedList
    }

    private fun saveGroupSpacesToPrefs(list: List<GroupSpace>) {
        val serialized = list.map { "${it.pin}|${it.name}|${it.baseAmount}" }.toSet()
        prefs.edit().putStringSet("group_spaces_list", serialized).apply()
    }

    fun saveGroupSpace(pin: String, name: String, baseAmount: Double) {
        val current = _groupSpaces.value.toMutableList()
        val index = current.indexOfFirst { it.pin == pin }
        val newSpace = GroupSpace(pin, name.trim().ifBlank { "Group Space" }, baseAmount)
        if (index >= 0) {
            current[index] = newSpace
        } else {
            current.add(0, newSpace)
        }
        _groupSpaces.value = current
        saveGroupSpacesToPrefs(current)
    }

    fun deleteGroupSpace(pin: String) {
        val current = _groupSpaces.value.toMutableList()
        current.removeAll { it.pin == pin }
        _groupSpaces.value = current
        saveGroupSpacesToPrefs(current)
    }

    fun setBudgetGuardLimit(limit: Double) {
        _budgetGuardLimit.value = limit
        prefs.edit().putFloat("budget_guard_limit", limit.toFloat()).apply()
    }

    val allExpenses: StateFlow<List<Expense>> = repository.allExpenses
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val currencySymbol: StateFlow<String> = _phoneCode.map { code ->
        when (code) {
            "+91" -> "₹"
            "+1"  -> "$"
            "+44" -> "£"
            "+33" -> "€"
            "+61" -> "A$"
            "+81" -> "¥"
            "+86" -> "¥"
            else  -> "$"
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "₹")

    private val _selectedTypeFilter = MutableStateFlow("All") // "All", "Income", "Expense"
    val selectedTypeFilter: StateFlow<String> = _selectedTypeFilter.asStateFlow()

    private val _selectedCategoryFilter = MutableStateFlow("All")
    val selectedCategoryFilter: StateFlow<String> = _selectedCategoryFilter.asStateFlow()

    private val _selectedTimeframeFilter = MutableStateFlow("All Time") // "All Time", "This Month", "This Week"
    val selectedTimeframeFilter: StateFlow<String> = _selectedTimeframeFilter.asStateFlow()

    val filteredExpenses: StateFlow<List<Expense>> = combine(
        allExpenses,
        _selectedTypeFilter,
        _selectedCategoryFilter,
        _selectedTimeframeFilter,
        _communityPin
    ) { expenses, type, category, timeframe, pin ->
        expenses.filter { expense ->
            val matchesCommunity = if (pin != null) {
                expense.communityPin == pin
            } else {
                expense.communityPin == null
            }
            if (!matchesCommunity) return@filter false

            val matchesType = when (type) {
                "Income" -> expense.isIncome
                "Expense" -> !expense.isIncome
                else -> true
            }

            val matchesCategory = when (category) {
                "All" -> true
                else -> expense.category == category
            }

            val matchesTimeframe = when (timeframe) {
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

            matchesType && matchesCategory && matchesTimeframe
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenseSummary: StateFlow<ExpenseSummary> = combine(allExpenses, _communityPin, _groupSpaces) { expenses, pin, spaces ->
        val relevantExpenses = expenses.filter {
            if (pin != null) it.communityPin == pin else it.communityPin == null
        }
        var totalIncome = 0.0
        var totalExpense = 0.0
        relevantExpenses.forEach {
            if (it.isIncome) {
                totalIncome += it.amount
            } else {
                totalExpense += it.amount
            }
        }
        val matchedSpace = spaces.find { it.pin == pin }
        val startingCapital = matchedSpace?.baseAmount ?: 10000.0
        ExpenseSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            balance = if (pin != null) (startingCapital + totalIncome - totalExpense) else (totalIncome - totalExpense)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ExpenseSummary())

    val communitySummary: StateFlow<CommunitySummary> = combine(allExpenses, _communityPin, _groupSpaces) { expenses, pin, spaces ->
        if (pin == null) {
            CommunitySummary()
        } else {
            val groupExpenses = expenses.filter { it.communityPin == pin }
            val matchedSpace = spaces.find { it.pin == pin }
            val startingCapital = matchedSpace?.baseAmount ?: 10000.0
            val spaceName = matchedSpace?.name ?: "Group Space"
            val totalSpent = groupExpenses.filter { !it.isIncome }.sumOf { it.amount }
            val totalIncomesAdded = groupExpenses.filter { it.isIncome }.sumOf { it.amount }
            CommunitySummary(
                isActive = true,
                pin = pin,
                startingCapital = startingCapital,
                totalSpent = totalSpent,
                totalIncomeAdded = totalIncomesAdded,
                remainingBalance = startingCapital + totalIncomesAdded - totalSpent,
                groupName = spaceName
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), CommunitySummary())

    fun addExpense(
        title: String,
        amount: Double,
        isIncome: Boolean,
        category: String,
        timestamp: Long,
        communityPin: String? = null,
        spentBy: String = "You"
    ) {
        viewModelScope.launch {
            repository.insert(
                Expense(
                    title = title,
                    amount = amount,
                    isIncome = isIncome,
                    category = category,
                    timestamp = timestamp,
                    communityPin = communityPin,
                    spentBy = spentBy
                )
            )
        }
    }

    fun updateExpense(expense: Expense) {
        viewModelScope.launch {
            repository.update(expense)
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            repository.delete(expense)
        }
    }

    fun setTypeFilter(filter: String) {
        _selectedTypeFilter.value = filter
    }

    fun setCategoryFilter(filter: String) {
        _selectedCategoryFilter.value = filter
    }

    fun setTimeframeFilter(filter: String) {
        _selectedTimeframeFilter.value = filter
    }

    fun loginUser(num: String, code: String, name: String) {
        val trimmedName = name.trim().ifBlank { "John Doe" }
        _phoneNumber.value = num
        _phoneCode.value = code
        _userName.value = trimmedName
        _isLoggedIn.value = true

        prefs.edit()
            .putBoolean("is_logged_in", true)
            .putString("phone_number", num)
            .putString("phone_code", code)
            .putString("user_name", trimmedName)
            .apply()
    }

    fun updateUserName(name: String) {
        val trimmedName = name.trim().ifBlank { "John Doe" }
        _userName.value = trimmedName
        prefs.edit().putString("user_name", trimmedName).apply()
    }

    fun clearAllExpenses() {
        viewModelScope.launch {
            allExpenses.value.forEach { expense ->
                repository.delete(expense)
            }
        }
    }

    fun logoutUser() {
        _isLoggedIn.value = false
        _phoneNumber.value = ""
        _userName.value = "John Doe"
        _communityPin.value = null

        prefs.edit()
            .putBoolean("is_logged_in", false)
            .putString("phone_number", "")
            .putString("user_name", "John Doe")
            .putString("community_pin", null)
            .apply()
    }

    fun setCommunityPin(pin: String?) {
        _communityPin.value = pin
        prefs.edit().putString("community_pin", pin).apply()
    }

    fun setThemeOverride(isDark: Boolean?) {
        _isDarkTheme.value = isDark
        val valueString = when (isDark) {
            true -> "true"
            false -> "false"
            else -> "null"
        }
        prefs.edit().putString("is_dark_theme", valueString).apply()
    }

    fun insertSampleData() {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val hourMs = 3600000L
            val dayMs = 24 * hourMs
            val currentPin = _communityPin.value
            
            if (currentPin != null) {
                // Shared Group streams
                repository.insert(Expense(title = "Community Catering", amount = 420.0, isIncome = false, category = "Food & Dining", timestamp = now - 4 * hourMs, communityPin = currentPin, spentBy = "Rajesh"))
                repository.insert(Expense(title = "Group Activity Tickets", amount = 150.0, isIncome = false, category = "Entertainment", timestamp = now - 1 * dayMs, communityPin = currentPin, spentBy = "Priya"))
                repository.insert(Expense(title = "Co-Working Utility Fee", amount = 85.0, isIncome = false, category = "Utilities & Bills", timestamp = now - 2 * dayMs, communityPin = currentPin, spentBy = "You"))
                repository.insert(Expense(title = "Joint Capital Transfer", amount = 2000.0, isIncome = true, category = "Other Income", timestamp = now - 3 * dayMs, communityPin = currentPin, spentBy = "John"))
            } else {
                // Personal Income Flow
                repository.insert(Expense(title = "Monthly Salary", amount = 4200.0, isIncome = true, category = "Salary", timestamp = now - 5 * dayMs))
                repository.insert(Expense(title = "Freelance Design", amount = 650.0, isIncome = true, category = "Freelance/Investments", timestamp = now - 2 * dayMs))
                
                // Personal Expenses Flow
                repository.insert(Expense(title = "Weekly Grocery", amount = 142.50, isIncome = false, category = "Food & Dining", timestamp = now - 4 * hourMs))
                repository.insert(Expense(title = "Apartment Rent", amount = 1200.0, isIncome = false, category = "Rent & Housing", timestamp = now - 4 * dayMs))
                repository.insert(Expense(title = "Electric Bill", amount = 85.20, isIncome = false, category = "Utilities & Bills", timestamp = now - 3 * dayMs))
                repository.insert(Expense(title = "Cinema Ticket", amount = 24.00, isIncome = false, category = "Entertainment", timestamp = now - 1 * dayMs))
                repository.insert(Expense(title = "Gasoline", amount = 45.00, isIncome = false, category = "Transport", timestamp = now - 10 * hourMs))
                repository.insert(Expense(title = "Running Shoes", amount = 89.99, isIncome = false, category = "Shopping", timestamp = now - 12 * hourMs))
            }
        }
    }
}

data class ExpenseSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val balance: Double = 0.0
)

data class CommunitySummary(
    val isActive: Boolean = false,
    val pin: String = "",
    val startingCapital: Double = 10000.0,
    val totalSpent: Double = 0.0,
    val totalIncomeAdded: Double = 0.0,
    val remainingBalance: Double = 10000.0,
    val groupName: String = "Group Space"
)
