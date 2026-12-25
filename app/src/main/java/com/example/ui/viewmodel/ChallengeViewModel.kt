package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.AppContainer
import com.example.data.local.AppPreferences
import com.example.data.local.SavingEntryEntity
import com.example.data.repository.SaveResult
import com.example.notifications.ReminderScheduler
import com.example.util.ChallengeConstants
import com.example.util.CsvExporter
import com.example.util.CurrencyFormatter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.random.Random

enum class GridFilter(val label: String) {
    ALL("All"),
    AVAILABLE("Available"),
    COMPLETED("Completed"),
    LOW("₹1–100"),
    MID("₹101–250"),
    HIGH("₹251–365")
}

enum class HistoryFilter(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    WEEK("7 Days"),
    MONTH("This Month"),
    HIGH("₹200+")
}

enum class HistorySort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest"),
    HIGHEST("Highest"),
    LOWEST("Lowest")
}

data class TierBreakdown(
    val label: String,
    val range: IntRange,
    val completedCount: Int,
    val totalCount: Int
) {
    val remainingCount: Int get() = totalCount - completedCount
    val progress: Float get() = if (totalCount == 0) 0f else completedCount.toFloat() / totalCount
}

data class ChallengeUiState(
    val isLoaded: Boolean = false,
    val entries: List<SavingEntryEntity> = emptyList(),
    val entriesByAmount: Map<Int, SavingEntryEntity> = emptyMap(),
    val completedAmounts: Set<Int> = emptySet(),
    val totalSaved: Int = 0,
    val targetAmount: Int = ChallengeConstants.TOTAL_TARGET_AMOUNT,
    val remainingAmount: Int = ChallengeConstants.TOTAL_TARGET_AMOUNT,
    val completedCount: Int = 0,
    val remainingCount: Int = ChallengeConstants.TOTAL_DAYS,
    val completionPercent: Float = 0f,
    val amountPercent: Float = 0f,
    val averageSaved: Int = 0,
    val streakDays: Int = 0,
    val highestSaved: Int = 0,
    val savedTodayCount: Int = 0,
    val savedTodayAmount: Int = 0,
    val isChallengeComplete: Boolean = false,
    val tierBreakdowns: List<TierBreakdown> = emptyList(),
    val quickPicks: List<Int> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val selectedNumber: Int? = null,
    val showCelebrationDialog: Boolean = false
)

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class LaunchShareIntent(val intent: Intent) : UiEvent
}

class ChallengeViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val repository = container.repository
    private val settings = container.settingsDataStore

    private val _selectedNumber = MutableStateFlow<Int?>(null)
    val selectedNumber: StateFlow<Int?> = _selectedNumber.asStateFlow()

    private val _forceShowCelebration = MutableStateFlow(false)

    private val _events = MutableSharedFlow<UiEvent>()
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<ChallengeUiState> = combine(
        repository.allEntries,
        settings.preferencesFlow,
        _selectedNumber,
        _forceShowCelebration
    ) { entries, prefs, selected, forceCelebration ->
        buildUiState(entries, prefs, selected, forceCelebration)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ChallengeUiState()
    )

    private fun buildUiState(
        entries: List<SavingEntryEntity>,
        prefs: AppPreferences,
        selected: Int?,
        forceCelebration: Boolean
    ): ChallengeUiState {
        val byAmount = entries.associateBy { it.amount }
        val completedSet = byAmount.keys
        val totalSaved = entries.sumOf { it.amount }
        val completedCount = entries.size
        val remainingCount = (ChallengeConstants.TOTAL_DAYS - completedCount).coerceAtLeast(0)
        val remainingAmount = (ChallengeConstants.TOTAL_TARGET_AMOUNT - totalSaved).coerceAtLeast(0)
        val completionPercent = (completedCount * 100f) / ChallengeConstants.TOTAL_DAYS
        val amountPercent = (totalSaved * 100f) / ChallengeConstants.TOTAL_TARGET_AMOUNT
        val averageSaved = if (completedCount > 0) totalSaved / completedCount else 0
        val highestSaved = entries.maxOfOrNull { it.amount } ?: 0

        val startOfToday = CurrencyFormatter.startOfTodayMillis()
        val todayEntries = entries.filter { it.savedAtMillis >= startOfToday }

        val streakDays = computeStreakDays(entries)

        val tiers = listOf(
            TierBreakdown(
                label = "₹1 – ₹100",
                range = 1..100,
                completedCount = completedSet.count { it in 1..100 },
                totalCount = 100
            ),
            TierBreakdown(
                label = "₹101 – ₹250",
                range = 101..250,
                completedCount = completedSet.count { it in 101..250 },
                totalCount = 150
            ),
            TierBreakdown(
                label = "₹251 – ₹365",
                range = 251..365,
                completedCount = completedSet.count { it in 251..365 },
                totalCount = 115
            )
        )

        val quickPicks = buildQuickPicks(completedSet)
        val isComplete = completedCount >= ChallengeConstants.TOTAL_DAYS
        val showCelebration = (isComplete && !prefs.celebrationDismissed) || forceCelebration

        return ChallengeUiState(
            isLoaded = true,
            entries = entries,
            entriesByAmount = byAmount,
            completedAmounts = completedSet,
            totalSaved = totalSaved,
            targetAmount = ChallengeConstants.TOTAL_TARGET_AMOUNT,
            remainingAmount = remainingAmount,
            completedCount = completedCount,
            remainingCount = remainingCount,
            completionPercent = completionPercent,
            amountPercent = amountPercent,
            averageSaved = averageSaved,
            streakDays = streakDays,
            highestSaved = highestSaved,
            savedTodayCount = todayEntries.size,
            savedTodayAmount = todayEntries.sumOf { it.amount },
            isChallengeComplete = isComplete,
            tierBreakdowns = tiers,
            quickPicks = quickPicks,
            preferences = prefs,
            selectedNumber = selected,
            showCelebrationDialog = showCelebration
        )
    }

    private fun buildQuickPicks(completed: Set<Int>): List<Int> {
        val low = (1..100).firstOrNull { it !in completed }
        val mid = (101..250).firstOrNull { it !in completed }
        val high = (365 downTo 251).firstOrNull { it !in completed }
        return listOfNotNull(low, mid, high)
    }

    private fun computeStreakDays(entries: List<SavingEntryEntity>): Int {
        if (entries.isEmpty()) return 0
        val dayKeys = entries.map { dayKey(it.savedAtMillis) }.toSet()
        val cal = Calendar.getInstance()
        val todayKey = dayKey(cal.timeInMillis)
        if (todayKey !in dayKeys) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
            if (dayKey(cal.timeInMillis) !in dayKeys) return 0
        }
        var streak = 0
        while (dayKey(cal.timeInMillis) in dayKeys) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    private fun dayKey(millis: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun selectNumber(number: Int?) {
        _selectedNumber.value = number
    }

    fun pickRandomAvailableNumber(preferredRange: IntRange = 1..365): Int? {
        val completed = uiState.value.completedAmounts
        val available = preferredRange.filter { it !in completed }
        val fallback = if (available.isEmpty()) {
            (1..365).filter { it !in completed }
        } else {
            available
        }
        if (fallback.isEmpty()) {
            viewModelScope.launch {
                _events.emit(UiEvent.ShowMessage("All 365 numbers are already completed!"))
            }
            return null
        }
        val picked = fallback[Random.nextInt(fallback.size)]
        _selectedNumber.value = picked
        return picked
    }

    fun saveAmount(amount: Int, savedAtMillis: Long, note: String) {
        viewModelScope.launch {
            when (val result = repository.saveAmount(amount, savedAtMillis, note)) {
                is SaveResult.Success -> {
                    _selectedNumber.value = amount
                    val newCount = uiState.value.completedCount + 1
                    if (newCount >= ChallengeConstants.TOTAL_DAYS) {
                        settings.setCelebrationDismissed(false)
                    }
                    _events.emit(
                        UiEvent.ShowMessage("Saved ${CurrencyFormatter.formatInr(amount)}!")
                    )
                }
                is SaveResult.AlreadySaved -> {
                    _events.emit(
                        UiEvent.ShowMessage("${CurrencyFormatter.formatInr(amount)} is already completed.")
                    )
                }
                is SaveResult.InvalidAmount -> {
                    _events.emit(
                        UiEvent.ShowMessage("Choose an amount between ₹1 and ₹365.")
                    )
                }
                is SaveResult.Error -> {
                    _events.emit(UiEvent.ShowMessage(result.message))
                }
            }
        }
    }

    fun undoAmount(amount: Int) {
        viewModelScope.launch {
            val removed = repository.undoAmount(amount)
            if (removed) {
                if (_selectedNumber.value == amount) {
                    _selectedNumber.value = null
                }
                settings.setCelebrationDismissed(false)
                _events.emit(
                    UiEvent.ShowMessage("Removed ${CurrencyFormatter.formatInr(amount)}. It is available again.")
                )
            }
        }
    }

    fun resetChallenge() {
        viewModelScope.launch {
            repository.resetAll()
            _selectedNumber.value = null
            _forceShowCelebration.value = false
            settings.setCelebrationDismissed(false)
            _events.emit(UiEvent.ShowMessage("Challenge reset. All 365 numbers are available."))
        }
    }

    fun dismissCelebration() {
        _forceShowCelebration.value = false
        viewModelScope.launch {
            settings.setCelebrationDismissed(true)
        }
    }

    fun openCelebrationPreview() {
        _forceShowCelebration.value = true
    }

    fun setReminderEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setReminderEnabled(enabled)
            val app = getApplication<Application>()
            val prefs = settings.getPreferencesOnce()
            if (enabled) {
                ReminderScheduler.scheduleDailyReminder(app, prefs.reminderHour, prefs.reminderMinute)
                _events.emit(
                    UiEvent.ShowMessage(
                        "Daily reminder set for ${CurrencyFormatter.formatTime12Hour(prefs.reminderHour, prefs.reminderMinute)}"
                    )
                )
            } else {
                ReminderScheduler.cancelDailyReminder(app)
                _events.emit(UiEvent.ShowMessage("Daily reminder turned off"))
            }
        }
    }

    fun setReminderTime(hour: Int, minute: Int) {
        viewModelScope.launch {
            settings.setReminderTime(hour, minute)
            val app = getApplication<Application>()
            val prefs = settings.getPreferencesOnce()
            if (prefs.reminderEnabled) {
                ReminderScheduler.scheduleDailyReminder(app, hour, minute)
            }
            _events.emit(
                UiEvent.ShowMessage(
                    "Reminder time updated to ${CurrencyFormatter.formatTime12Hour(hour, minute)}"
                )
            )
        }
    }

    fun sendTestNotification() {
        val state = uiState.value
        ReminderScheduler.showDailyReminderNotification(
            context = getApplication(),
            totalSaved = state.totalSaved,
            completedCount = state.completedCount,
            isTest = true
        )
        viewModelScope.launch {
            _events.emit(UiEvent.ShowMessage("Test notification sent"))
        }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settings.setHapticsEnabled(enabled)
        }
    }

    fun exportCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val entries = repository.getAllEntriesOnce()
            val result = CsvExporter.writeCsvToUri(getApplication(), uri, entries)
            result.onSuccess { count ->
                _events.emit(UiEvent.ShowMessage("Exported $count savings to CSV"))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.message ?: "Failed to export CSV"))
            }
        }
    }

    fun shareCsv() {
        viewModelScope.launch {
            val entries = repository.getAllEntriesOnce()
            if (entries.isEmpty()) {
                _events.emit(UiEvent.ShowMessage("Save at least one number before exporting"))
                return@launch
            }
            val result = CsvExporter.createShareableCsvUri(getApplication(), entries)
            result.onSuccess { uri ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "365 Money Challenge Savings History")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                val chooser = Intent.createChooser(shareIntent, "Share Savings CSV")
                _events.emit(UiEvent.LaunchShareIntent(chooser))
            }.onFailure { err ->
                _events.emit(UiEvent.ShowMessage(err.message ?: "Unable to prepare CSV"))
            }
        }
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ChallengeViewModel(application, container) as T
        }
    }
}
