package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.localization.AppLanguage
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateStatus
import com.example.core.util.DateUtils
import com.example.data.mock.LocalMockDataStore
import com.example.data.mock.SharedPrefsKeyValueStore
import com.example.data.repository.RepositoryContainer
import com.example.data.model.AccountStatus
import com.example.data.model.AppPreferences
import com.example.data.model.AppThemeStyle
import com.example.data.model.CapsuleMessage
import com.example.data.model.CapsuleStatistics
import com.example.data.model.DeliveryStatus
import com.example.data.model.MessageSort
import com.example.data.model.MessageType
import com.example.data.model.RainIntensity
import com.example.data.model.StatsRange
import com.example.data.model.UserAccount
import com.example.data.model.VoiceRecordingMeta
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

sealed class AppRoute {
    data object Splash : AppRoute()
    data object Onboarding : AppRoute()
    data object Login : AppRoute()
    data object Home : AppRoute()
    data class Messages(val initialTab: DeliveryStatus? = null, val initialType: MessageType? = null) : AppRoute()
    data object Timeline : AppRoute()
    data object Statistics : AppRoute()
    data object Settings : AppRoute()
    data object Vault : AppRoute()
    data class Composer(val editMessageId: String? = null) : AppRoute()
    data object VoiceRecorder : AppRoute()
    data class MessageDetails(val messageId: String) : AppRoute()
    data object Family : AppRoute()
}

data class FutureMeUiState(
    val currentRoute: AppRoute = AppRoute.Splash,
    val backStack: List<AppRoute> = emptyList(),
    val activeAccount: UserAccount? = null,
    val familyMembers: List<UserAccount> = emptyList(),
    val messages: List<CapsuleMessage> = emptyList(),
    val preferences: AppPreferences = AppPreferences(),
    val statsRange: StatsRange = StatsRange.ALL_TIME,
    val statistics: CapsuleStatistics = CapsuleStatistics(0, 0, 0, 0, 0, 0, emptyList()),
    // Library filter state
    val librarySearch: String = "",
    val libraryStatusFilter: DeliveryStatus? = null,
    val libraryTypeFilter: MessageType? = null,
    val librarySort: MessageSort = MessageSort.SOONEST,
    // Login form state
    val loginLoading: Boolean = false,
    val loginError: String? = null,
    // Feedback & transient Golden Rain bursts
    val feedbackMessage: String? = null,
    val goldenRainBurstKey: Int = 0,
    val goldenRainBurstMode: String? = null
)

class FutureMeViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = RepositoryContainer(application)
    private val appUpdateManager = AppUpdateManager(application)

    val updateStatus: StateFlow<AppUpdateStatus> = appUpdateManager.status
    val appVersionName: String get() = appUpdateManager.currentVersionName
    val appVersionCode: Int get() = appUpdateManager.currentVersionCode

    private val _uiState = MutableStateFlow(
        FutureMeUiState(
            preferences = dataStore.loadPreferences(),
            familyMembers = dataStore.getMembers(),
            activeAccount = dataStore.getActiveAccount()
        )
    )
    val uiState: StateFlow<FutureMeUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(650) // brief refined wordmark entrance
            val prefs = dataStore.loadPreferences()
            val active = dataStore.getActiveAccount()
            val startRoute = when {
                active != null -> AppRoute.Home
                !prefs.hasCompletedOnboarding -> AppRoute.Onboarding
                else -> AppRoute.Login
            }
            if (active != null) {
                loadAccountData(active)
            } else {
                refreshMessages(LOCAL_VAULT_OWNER_ID)
            }
            _uiState.update { it.copy(currentRoute = startRoute, backStack = emptyList()) }
            if (prefs.serverUrl.isNotBlank() && prefs.updateNotificationsEnabled) {
                checkForUpdates()
            }
        }
    }

    // --- Navigation ---
    fun navigateTo(route: AppRoute, clearBackStack: Boolean = false) {
        _uiState.update { state ->
            if (state.currentRoute == route) return@update state
            val nextStack = if (clearBackStack) emptyList() else state.backStack + state.currentRoute
            val updated = state.copy(currentRoute = route, backStack = nextStack)
            if (route is AppRoute.Messages) {
                updated.copy(
                    libraryStatusFilter = route.initialTab,
                    libraryTypeFilter = route.initialType
                )
            } else {
                updated
            }
        }
    }

    fun navigateTopTab(route: AppRoute) {
        _uiState.update { state ->
            val updated = state.copy(currentRoute = route, backStack = emptyList())
            if (route is AppRoute.Messages) {
                updated.copy(
                    libraryStatusFilter = route.initialTab,
                    libraryTypeFilter = route.initialType
                )
            } else updated
        }
    }

    fun navigateBack(): Boolean {
        val state = _uiState.value
        val previous = state.backStack.lastOrNull() ?: return false
        _uiState.update {
            it.copy(
                currentRoute = previous,
                backStack = it.backStack.dropLast(1)
            )
        }
        return true
    }

    // --- Onboarding ---
    fun completeOnboarding() {
        val updated = _uiState.value.preferences.copy(hasCompletedOnboarding = true)
        dataStore.savePreferences(updated)
        _uiState.update { it.copy(preferences = updated) }
        navigateTo(AppRoute.Login, clearBackStack = true)
    }

    // --- Authentication ---
    fun signIn(username: String, password: String) {
        if (_uiState.value.loginLoading) return
        if (username.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(loginError = "EMPTY") }
            return
        }
        _uiState.update { it.copy(loginLoading = true, loginError = null) }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val result = dataStore.signIn(username, password)
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                result.fold(
                    onSuccess = { account ->
                        loadAccountData(account)
                        _uiState.update {
                            it.copy(
                                loginLoading = false,
                                loginError = null,
                                currentRoute = AppRoute.Home,
                                backStack = emptyList()
                            )
                        }
                        triggerGoldenRainBurst("INTERACTION")
                    },
                    onFailure = { error ->
                        val errCode = when (error.message) {
                            "invalid_credentials", "INVALID_CREDENTIALS" -> "INVALID"
                            "account_disabled" -> "ACCOUNT_DISABLED"
                            "too_many_attempts" -> "TOO_MANY_ATTEMPTS"
                            else -> "INVALID"
                        }
                        _uiState.update { it.copy(loginLoading = false, loginError = errCode) }
                    }
                )
            }
        }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginError = null) }
    }

    fun signOut() {
        dataStore.signOut()
        _uiState.update {
            it.copy(
                activeAccount = null,
                messages = emptyList(),
                librarySearch = "",
                libraryStatusFilter = null,
                libraryTypeFilter = null,
                statistics = CapsuleStatistics(0, 0, 0, 0, 0, 0, emptyList()),
                currentRoute = AppRoute.Login,
                backStack = emptyList()
            )
        }
    }

    // --- Family & Account Switching ---
    fun switchAccount(accountId: String, toastText: String) {
        dataStore.switchAccount(accountId).onSuccess { account ->
            // Completely clear prior account UI state before loading new account
            _uiState.update {
                it.copy(
                    messages = emptyList(),
                    librarySearch = "",
                    libraryStatusFilter = null,
                    libraryTypeFilter = null,
                    feedbackMessage = toastText
                )
            }
            loadAccountData(account)
            triggerGoldenRainBurst("INTERACTION")
        }
    }

    fun addFamilyMember(
        displayName: String,
        username: String,
        relation: String,
        password: String
    ): Result<UserAccount> {
        val result = dataStore.addMember(displayName, username, relation, password)
        result.onSuccess {
            _uiState.update { it.copy(familyMembers = dataStore.getMembers()) }
        }
        return result
    }

    fun updateFamilyMember(accountId: String, displayName: String, relation: String): Result<UserAccount> {
        val result = dataStore.updateMember(accountId, displayName, relation)
        result.onSuccess {
            val updatedMembers = dataStore.getMembers()
            val refreshedActive = updatedMembers.firstOrNull { it.id == _uiState.value.activeAccount?.id }
            _uiState.update {
                it.copy(
                    familyMembers = updatedMembers,
                    activeAccount = refreshedActive ?: it.activeAccount
                )
            }
        }
        return result
    }

    fun setFamilyMemberActive(accountId: String, active: Boolean) {
        dataStore.setMemberActive(accountId, active).onSuccess {
            _uiState.update { it.copy(familyMembers = dataStore.getMembers()) }
        }
    }

    // --- Messages ---
    fun saveTextMessage(
        existingId: String?,
        title: String,
        content: String,
        deliveryAtMillis: Long,
        recipientId: String?,
        recipientName: String?,
        asDraft: Boolean
    ): CapsuleMessage? {
        val ownerId = _uiState.value.activeAccount?.id ?: LOCAL_VAULT_OWNER_ID
        val now = System.currentTimeMillis()
        val status = if (asDraft) DeliveryStatus.DRAFT else DeliveryStatus.UPCOMING
        val message = CapsuleMessage(
            id = existingId ?: "msg_${UUID.randomUUID().toString().take(8)}",
            ownerId = ownerId,
            title = title.trim(),
            content = content.trim(),
            type = MessageType.TEXT,
            createdAtMillis = now,
            deliveryAtMillis = deliveryAtMillis,
            status = status,
            recipientId = recipientId ?: ownerId,
            recipientName = recipientName,
            isMemory = !asDraft
        )
        dataStore.saveMessage(message)
        refreshMessages(ownerId)
        if (!asDraft) triggerGoldenRainBurst("SAVE")
        return message
    }

    fun saveVoiceMessage(
        title: String,
        durationSeconds: Int,
        localFilePath: String?,
        isSimulated: Boolean,
        waveformPeaks: List<Float>,
        deliveryAtMillis: Long
    ): CapsuleMessage? {
        val ownerId = _uiState.value.activeAccount?.id ?: LOCAL_VAULT_OWNER_ID
        val now = System.currentTimeMillis()
        val message = CapsuleMessage(
            id = "msg_${UUID.randomUUID().toString().take(8)}",
            ownerId = ownerId,
            title = title.trim().ifBlank { "Voice capsule" },
            content = "",
            type = MessageType.VOICE,
            createdAtMillis = now,
            deliveryAtMillis = deliveryAtMillis,
            status = DeliveryStatus.UPCOMING,
            recipientId = ownerId,
            isMemory = true,
            voiceMeta = VoiceRecordingMeta(
                recordingId = "rec_${UUID.randomUUID().toString().take(8)}",
                durationSeconds = durationSeconds.coerceAtLeast(1),
                localFilePath = localFilePath,
                isSimulated = isSimulated,
                waveformPeaks = waveformPeaks
            )
        )
        dataStore.saveMessage(message)
        refreshMessages(ownerId)
        triggerGoldenRainBurst("SAVE")
        return message
    }

    fun deleteMessage(messageId: String, toastText: String) {
        val ownerId = _uiState.value.activeAccount?.id ?: LOCAL_VAULT_OWNER_ID
        if (dataStore.deleteMessage(ownerId, messageId)) {
            refreshMessages(ownerId)
            if (toastText.isNotBlank()) showFeedback(toastText)
        }
    }

    // --- Library filters ---
    fun setLibrarySearch(query: String) {
        _uiState.update { it.copy(librarySearch = query) }
    }

    fun setLibraryStatusFilter(status: DeliveryStatus?) {
        _uiState.update { it.copy(libraryStatusFilter = status) }
    }

    fun setLibraryTypeFilter(type: MessageType?) {
        _uiState.update { it.copy(libraryTypeFilter = type) }
    }

    fun setLibrarySort(sort: MessageSort) {
        _uiState.update { it.copy(librarySort = sort) }
    }

    fun clearLibraryFilters() {
        _uiState.update {
            it.copy(
                librarySearch = "",
                libraryStatusFilter = null,
                libraryTypeFilter = null
            )
        }
    }

    // --- Statistics ---
    fun setStatsRange(range: StatsRange) {
        val ownerId = _uiState.value.activeAccount?.id ?: return
        val stats = dataStore.computeStatistics(ownerId, range, System.currentTimeMillis())
        _uiState.update { it.copy(statsRange = range, statistics = stats) }
    }

    // --- Preferences ---
    fun updateLanguage(language: AppLanguage) {
        updatePrefs { it.copy(language = language) }
    }

    fun setThemeStyle(themeStyle: AppThemeStyle) {
        updatePrefs { it.copy(themeStyle = themeStyle) }
    }

    fun setGoldenRainEnabled(enabled: Boolean) {
        updatePrefs { it.copy(goldenRainEnabled = enabled) }
        if (enabled) triggerGoldenRainBurst("INTERACTION")
    }

    fun setRainIntensity(intensity: RainIntensity) {
        updatePrefs { it.copy(rainIntensity = intensity) }
        triggerGoldenRainBurst("INTERACTION")
    }

    fun setReducedMotion(reduced: Boolean) {
        updatePrefs { it.copy(reducedMotion = reduced) }
    }

    fun setUseSystemFont(useSystemFont: Boolean) {
        updatePrefs { it.copy(useSystemFont = useSystemFont) }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        updatePrefs { it.copy(notificationsEnabled = enabled) }
    }

    fun setUpcomingRemindersEnabled(enabled: Boolean) {
        updatePrefs { it.copy(upcomingRemindersEnabled = enabled) }
    }

    fun saveDeliveryChannels(
        email: String,
        whatsappPhone: String,
        telegramHandle: String,
        primaryChannel: com.example.data.model.DeliveryChannel,
        enableFallback: Boolean
    ) {
        updatePrefs {
            it.copy(
                contactEmail = email.trim(),
                whatsappPhone = whatsappPhone.trim(),
                telegramHandle = telegramHandle.trim(),
                primaryDeliveryChannel = primaryChannel,
                enableBackupChannelFallback = enableFallback
            )
        }
    }

    fun setBackupAccountEmail(email: String) {
        updatePrefs { it.copy(backupAccountEmail = email.trim()) }
    }

    fun setBackupFrequency(frequency: com.example.data.model.BackupFrequency) {
        updatePrefs { it.copy(backupFrequency = frequency) }
    }

    fun recordBackupTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        updatePrefs { it.copy(lastBackupAtMillis = timestampMillis) }
    }

    fun saveProfile(displayName: String, username: String, bio: String) {
        updatePrefs {
            it.copy(
                profileName = displayName.trim(),
                profileUsername = username.trim().removePrefix("@"),
                profileBio = bio.trim()
            )
        }
    }

    fun setProfileAvatarPath(path: String) {
        updatePrefs { it.copy(profileAvatarPath = path) }
    }

    fun linkAccount(email: String, provider: String) {
        val cleanEmail = email.trim()
        val inferredName = cleanEmail.substringBefore("@")
            .replace('.', ' ')
            .replace('_', ' ')
            .split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { part -> part.replaceFirstChar { ch -> ch.uppercase() } }
        updatePrefs {
            it.copy(
                linkedAccountEmail = cleanEmail,
                linkedAuthProvider = provider,
                profileName = it.profileName.ifBlank { inferredName },
                backupAccountEmail = if (provider == "google" && it.backupAccountEmail.isBlank()) cleanEmail else it.backupAccountEmail,
                contactEmail = it.contactEmail.ifBlank { cleanEmail }
            )
        }
    }

    fun unlinkAccount() {
        updatePrefs {
            it.copy(
                linkedAccountEmail = "",
                linkedAuthProvider = ""
            )
        }
    }

    fun setVaultLockEnabled(enabled: Boolean) {
        updatePrefs { it.copy(vaultLockEnabled = enabled) }
    }

    fun saveAccountCredentials(username: String, password: String) {
        updatePrefs {
            it.copy(
                profileUsername = username.trim().removePrefix("@"),
                accountPassword = if (password.isNotEmpty()) password else it.accountPassword
            )
        }
    }

    fun saveConnectionSettings(url: String, password: String) {
        val cleanUrl = url.trim()
        updatePrefs {
            it.copy(
                serverUrl = cleanUrl,
                serverPassword = password
            )
        }
        if (cleanUrl.isNotBlank()) {
            checkForUpdates()
        }
    }

    // --- App Updates ---
    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        updatePrefs { it.copy(updateNotificationsEnabled = enabled) }
    }

    fun checkForUpdates() {
        val prefs = _uiState.value.preferences
        viewModelScope.launch {
            val checkedAt = appUpdateManager.checkForUpdates(
                serverUrl = prefs.serverUrl,
                serverPassword = prefs.serverPassword,
                language = prefs.language,
                notificationsEnabled = prefs.updateNotificationsEnabled
            )
            if (checkedAt != null) {
                updatePrefs { it.copy(lastUpdateCheckAtMillis = checkedAt) }
            }
        }
    }

    fun downloadAvailableUpdate() {
        val current = updateStatus.value
        val release = when (current) {
            is AppUpdateStatus.UpdateAvailable -> current.release
            is AppUpdateStatus.Downloaded -> current.release
            else -> return
        }
        val prefs = _uiState.value.preferences
        viewModelScope.launch {
            appUpdateManager.downloadUpdate(
                release = release,
                serverUrl = prefs.serverUrl,
                serverPassword = prefs.serverPassword,
                language = prefs.language,
                notificationsEnabled = prefs.updateNotificationsEnabled
            )
        }
    }

    fun cancelUpdateDownload() {
        appUpdateManager.cancelDownload()
    }

    fun openDownloadedUpdate(context: android.content.Context): Boolean {
        val release = when (val current = updateStatus.value) {
            is AppUpdateStatus.Downloaded -> current.release
            is AppUpdateStatus.UpdateAvailable -> current.release
            else -> return false
        }
        return appUpdateManager.openReleasePage(context, release)
    }

    fun wipeAccountAndData() {
        val ownerId = _uiState.value.activeAccount?.id ?: LOCAL_VAULT_OWNER_ID
        val oldAvatarPath = _uiState.value.preferences.profileAvatarPath
        if (oldAvatarPath.isNotBlank()) {
            runCatching { java.io.File(oldAvatarPath).delete() }
        }
        dataStore.clearMessagesForOwner(ownerId)
        updatePrefs {
            it.copy(
                profileName = "",
                profileUsername = "",
                profileBio = "",
                profileAvatarPath = "",
                linkedAccountEmail = "",
                linkedAuthProvider = "",
                vaultLockEnabled = false,
                accountPassword = "",
                backupAccountEmail = "",
                lastBackupAtMillis = 0L
            )
        }
        refreshMessages(ownerId)
    }

    fun showFeedback(message: String) {
        _uiState.update { it.copy(feedbackMessage = message) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedbackMessage = null) }
    }

    fun triggerGoldenRainBurst(mode: String) {
        _uiState.update {
            it.copy(
                goldenRainBurstKey = it.goldenRainBurstKey + 1,
                goldenRainBurstMode = mode
            )
        }
    }

    private fun updatePrefs(transform: (AppPreferences) -> AppPreferences) {
        val updated = transform(_uiState.value.preferences)
        dataStore.savePreferences(updated)
        _uiState.update { it.copy(preferences = updated) }
    }

    private fun loadAccountData(account: UserAccount) {
        val msgs = dataStore.getMessagesForOwner(account.id)
        val stats = dataStore.computeStatistics(account.id, _uiState.value.statsRange, System.currentTimeMillis())
        _uiState.update {
            it.copy(
                activeAccount = account,
                familyMembers = dataStore.getMembers(),
                messages = msgs,
                statistics = stats
            )
        }
    }

    private fun refreshMessages(ownerId: String) {
        val msgs = dataStore.getMessagesForOwner(ownerId)
        val stats = dataStore.computeStatistics(ownerId, _uiState.value.statsRange, System.currentTimeMillis())
        _uiState.update { it.copy(messages = msgs, statistics = stats) }
    }

    fun defaultFutureDateMillis(): Long = DateUtils.addDays(30)

    fun messageById(id: String): CapsuleMessage? = _uiState.value.messages.firstOrNull { it.id == id }

    companion object {
        const val LOCAL_VAULT_OWNER_ID = "local_vault"
    }
}
