package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.localization.AppLanguage
import com.example.core.notifications.FuturityDeliveryNotifier
import com.example.core.update.AppUpdateManager
import com.example.core.update.AppUpdateWorker
import com.example.core.update.UpdateNotificationPrefs
import com.example.core.update.AppUpdateStatus
import com.example.core.util.BiometricCredentialStore
import com.example.core.util.DateUtils
import com.example.core.util.FuturityBootPrefs
import com.example.core.util.LauncherIconSwitcher
import com.example.data.remote.ApiFailure
import com.example.data.repository.RepositoryContainer
import com.example.data.repository.recoverably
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
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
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

data class PendingBiometricEnrollment(
    val username: String,
    val password: String
)

data class FutureMeUiState(
    val currentRoute: AppRoute = AppRoute.Splash,
    /** A Settings section a notification asked for, until the screen consumes it. */
    val settingsSectionKey: String? = null,
    /** A capsule a notification asked for, until the vault consumes it. */
    val vaultFocusId: String? = null,
    val backStack: List<AppRoute> = emptyList(),
    val activeAccount: UserAccount? = null,
    val familyMembers: List<UserAccount> = emptyList(),
    val messages: List<CapsuleMessage> = emptyList(),
    val archivedMessageIds: Set<String> = emptySet(),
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
    val savedBiometricUsername: String? = null,
    val pendingBiometricEnrollment: PendingBiometricEnrollment? = null,
    // Feedback & transient Golden Rain bursts
    val avatarSyncing: Boolean = false,
    val pendingSyncCount: Int = 0,
    val feedbackMessage: String? = null,
    val goldenRainBurstKey: Int = 0,
    val goldenRainBurstMode: String? = null
)

private const val UPDATE_CHECK_INTERVAL_MS = 24 * 60 * 60 * 1000L

class FutureMeViewModel(application: Application) : AndroidViewModel(application) {
    private val dataStore = RepositoryContainer(application)
    private var messageObserver: Job? = null
    private var pendingSyncObserver: Job? = null
    private var syncJob: Job? = null
    private var dueSyncJob: Job? = null
    private var seededDeliveryNotifications = false
    private val appUpdateManager = AppUpdateManager(application)
    private val biometricStore = BiometricCredentialStore(application)

    val updateStatus: StateFlow<AppUpdateStatus> = appUpdateManager.status
    val appVersionName: String get() = appUpdateManager.currentVersionName
    val appVersionCode: Int get() = appUpdateManager.currentVersionCode

    private val _uiState = MutableStateFlow(
        run {
            val basePrefs = dataStore.loadPreferences()
            val bootTheme = FuturityBootPrefs.loadThemeStyle(application) ?: basePrefs.themeStyle
            val bootLanguage = FuturityBootPrefs.loadLanguage(application) ?: basePrefs.language
            FutureMeUiState(
                preferences = basePrefs.copy(themeStyle = bootTheme, language = bootLanguage),
                familyMembers = dataStore.getMembers(),
                activeAccount = dataStore.getActiveAccount(),
                savedBiometricUsername = biometricStore.getSavedUsername()
            )
        }
    )
    val uiState: StateFlow<FutureMeUiState> = _uiState.asStateFlow()

    /** The one connection state the Settings row, the connection page and the Telegram card read. */
    private val _connection = MutableStateFlow(com.example.data.model.ConnectionState())
    val connection: StateFlow<com.example.data.model.ConnectionState> = _connection.asStateFlow()

    suspend fun refreshConnection() {
        _connection.update { it.copy(checking = true) }
        _connection.value = dataStore.connectionState()
    }

    init {
        viewModelScope.launch {
            recoverably { dataStore.start() }
            recoverably { refreshConnection() }
            val loadedPrefs = dataStore.loadPreferences()
            FuturityBootPrefs.save(getApplication(), loadedPrefs.themeStyle, loadedPrefs.language)
            LauncherIconSwitcher.apply(getApplication(), loadedPrefs.themeStyle)
            // The stored session is read after the repository starts, so a signed-in person comes back
            // straight into the app. Sign-in is asked once, never again.
            val restored = dataStore.getActiveAccount()
            if (restored != null) {
                loadAccountData(restored)
                _uiState.update {
                    it.copy(
                        activeAccount = restored,
                        preferences = loadedPrefs,
                        currentRoute = AppRoute.Home,
                        backStack = emptyList()
                    )
                }
            } else {
                // Read persisted preferences after start() so Onboarding only ever runs once on first install.
                _uiState.update {
                    it.copy(
                        preferences = loadedPrefs,
                        currentRoute = if (loadedPrefs.hasCompletedOnboarding) AppRoute.Login else AppRoute.Onboarding
                    )
                }
            }
            // Updates: keep the background check scheduled, and check once a day when the app
            // is opened so a new release is never waiting on a manual tap.
            // A package for a version we have already reached is spent: the install it was for
            // happened (Android restarted us into it), so it is deleted here and never during the
            // hand-off, when the installer is still reading it.
            recoverably { appUpdateManager.cleanUpSpentPackages() }
            UpdateNotificationPrefs.set(getApplication(), loadedPrefs.updateNotificationsEnabled)
            AppUpdateWorker.schedule(getApplication())
            val lastChecked = loadedPrefs.lastUpdateCheckAtMillis
            if (System.currentTimeMillis() - lastChecked > UPDATE_CHECK_INTERVAL_MS) {
                checkForUpdates()
            }
        }
        viewModelScope.launch {
            dataStore.account.collectLatest { account ->
                if (account == null && _uiState.value.activeAccount != null) clearAccount()
            }
        }
    }

    // --- Notification targets ---
    /**
     * A tapped update notification: Settings, with the Updates panel open. The screen reads the
     * key once and clears it, so coming back to Settings later opens the menu, not the panel.
     */
    fun openUpdatesFromNotification() {
        _uiState.update { it.copy(settingsSectionKey = "updates") }
        navigateTo(AppRoute.Settings, clearBackStack = true)
    }

    /**
     * A tapped capsule notification. The id is kept only while that capsule still exists, so a
     * stale notification lands in the vault instead of pointing at nothing.
     */
    fun setVaultFocusFromNotification(capsuleId: String?) {
        val exists = capsuleId != null && _uiState.value.messages.any { it.id == capsuleId }
        _uiState.update { it.copy(vaultFocusId = if (exists) capsuleId else null) }
    }

    fun consumeVaultFocus() {
        _uiState.update { it.copy(vaultFocusId = null) }
    }

    fun consumeSettingsSection() {
        _uiState.update { it.copy(settingsSectionKey = null) }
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
        viewModelScope.launch { recoverably { dataStore.savePreferences(updated) } }
        _uiState.update { it.copy(preferences = updated) }
        navigateTo(AppRoute.Login, clearBackStack = true)
    }

    // --- Authentication ---
    fun signIn(username: String, password: String, fromBiometrics: Boolean = false) {
        if (_uiState.value.loginLoading) return
        val cleanUsername = username.trim()
        if (cleanUsername.isBlank() || password.isBlank()) {
            _uiState.update { it.copy(loginError = "EMPTY") }
            return
        }
        _uiState.update { it.copy(loginLoading = true, loginError = null) }
        viewModelScope.launch {
            val result = dataStore.signIn(cleanUsername, password)
            result.fold(
                onSuccess = { account ->
                    loadAccountData(account)
                    viewModelScope.launch { recoverably { refreshConnection() } }
                    val shouldOfferEnrollment = !fromBiometrics && !biometricStore.matches(cleanUsername, password)
                    if (shouldOfferEnrollment) {
                        _uiState.update {
                            it.copy(
                                loginLoading = false,
                                loginError = null,
                                activeAccount = account,
                                preferences = dataStore.loadPreferences(),
                                pendingBiometricEnrollment = PendingBiometricEnrollment(cleanUsername, password)
                            )
                        }
                    } else {
                        _uiState.update {
                            it.copy(
                                loginLoading = false,
                                loginError = null,
                                activeAccount = account,
                                preferences = dataStore.loadPreferences(),
                                pendingBiometricEnrollment = null,
                                currentRoute = AppRoute.Home,
                                backStack = emptyList()
                            )
                        }
                        triggerGoldenRainBurst("INTERACTION")
                    }
                },
                onFailure = { failure ->
                    val status = (failure as? ApiFailure)?.status
                    if (fromBiometrics && status == 401) {
                        // Saved password no longer valid on backend; clear so user signs in fresh once
                        biometricStore.clear()
                    }
                    val code = if (status == 429) "EMPTY" else "INVALID"
                    _uiState.update {
                        it.copy(
                            loginLoading = false,
                            loginError = code,
                            savedBiometricUsername = if (fromBiometrics && status == 401) null else it.savedBiometricUsername
                        )
                    }
                }
            )
        }
    }

    fun completeBiometricEnrollment(enrolled: Boolean) {
        val pending = _uiState.value.pendingBiometricEnrollment ?: return
        val savedOk = if (enrolled) biometricStore.save(pending.username, pending.password) else false
        _uiState.update {
            it.copy(
                pendingBiometricEnrollment = null,
                savedBiometricUsername = if (savedOk) pending.username else it.savedBiometricUsername,
                currentRoute = AppRoute.Home,
                backStack = emptyList()
            )
        }
        triggerGoldenRainBurst("INTERACTION")
    }

    fun signInWithBiometrics() {
        val creds = biometricStore.read()
        if (creds == null) {
            _uiState.update { it.copy(savedBiometricUsername = null) }
            return
        }
        signIn(creds.first, creds.second, fromBiometrics = true)
    }

    fun clearBiometricCredentials() {
        biometricStore.clear()
        _uiState.update { it.copy(savedBiometricUsername = null) }
    }

    fun clearLoginError() {
        _uiState.update { it.copy(loginError = null) }
    }

    fun signOut() {
        viewModelScope.launch { recoverably { dataStore.signOut(allDevices = false) }; clearAccount() }
    }

    fun signOutAllDevices() {
        viewModelScope.launch {
            recoverably { dataStore.signOut(allDevices = true) }
            clearAccount()
        }
    }

    suspend fun deleteAccountWithPassword(password: String): Result<Unit> {
        val result = dataStore.deleteAccount(password)
        if (result.isSuccess) {
            biometricStore.clear()
            clearAccount()
        }
        return result
    }

    suspend fun retryPendingUploads(): Int = recoverably { dataStore.retryPendingUploads() } ?: 0

    private fun clearAccount() {
        messageObserver?.cancel()
        pendingSyncObserver?.cancel()
        syncJob?.cancel()
        dueSyncJob?.cancel()
        seededDeliveryNotifications = false
        // No session, no connection: the shared state says so before any screen asks.
        _connection.update { it.copy(signedIn = false) }
        FuturityDeliveryNotifier.cancelScheduledCheck(getApplication())
        FuturityDeliveryNotifier.clearNotifiedCache(getApplication())
        _uiState.update {
            it.copy(
                activeAccount = null,
                familyMembers = emptyList(),
                preferences = dataStore.loadPreferences(),
                messages = emptyList(),
                archivedMessageIds = emptySet(),
                pendingSyncCount = 0,
                librarySearch = "",
                libraryStatusFilter = null,
                libraryTypeFilter = null,
                statistics = CapsuleStatistics(0, 0, 0, 0, 0, 0, emptyList()),
                savedBiometricUsername = biometricStore.getSavedUsername(),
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
            viewModelScope.launch { loadAccountData(account) }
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
        asDraft: Boolean,
        onResult: (Boolean) -> Unit = {}
    ): CapsuleMessage? {
        val ownerId = _uiState.value.activeAccount?.id ?: run { onResult(false); return null }
        val now = System.currentTimeMillis()
        val status = if (asDraft) DeliveryStatus.DRAFT else DeliveryStatus.UPCOMING
        val message = CapsuleMessage(
            id = existingId ?: RepositoryContainer.messageId(now),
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
        viewModelScope.launch {
            val saved = recoverably { dataStore.saveMessage(message) } != null
            onResult(saved)
            if (saved && !asDraft) triggerGoldenRainBurst("SAVE")
        }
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
        val ownerId = _uiState.value.activeAccount?.id ?: return null
        val now = System.currentTimeMillis()
        val message = CapsuleMessage(
            id = RepositoryContainer.messageId(now),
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
        viewModelScope.launch {
            if (recoverably { dataStore.saveMessage(message) } != null) triggerGoldenRainBurst("SAVE")
        }
        return message
    }

    fun deleteMessage(messageId: String, toastText: String) {
        val ownerId = _uiState.value.activeAccount?.id ?: return
        _uiState.update { it.copy(archivedMessageIds = it.archivedMessageIds - messageId) }
        viewModelScope.launch {
            if (recoverably { dataStore.deleteMessage(ownerId, messageId) } == true && toastText.isNotBlank()) showFeedback(toastText)
        }
    }

    fun archiveMessage(messageId: String) {
        val ownerId = _uiState.value.activeAccount?.id ?: return
        _uiState.update { it.copy(archivedMessageIds = it.archivedMessageIds + messageId) }
        viewModelScope.launch {
            val updated = recoverably { dataStore.archiveMessage(ownerId, messageId) }
            if (updated != null && _uiState.value.activeAccount?.id == ownerId) {
                _uiState.update { it.copy(archivedMessageIds = updated) }
            }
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
        val stats = RepositoryContainer.statistics(_uiState.value.messages, range, System.currentTimeMillis())
        _uiState.update { it.copy(statsRange = range, statistics = stats) }
    }

    // --- Preferences ---
    fun updateLanguage(language: AppLanguage) {
        updatePrefs { it.copy(language = language) }
    }

    fun setThemeStyle(themeStyle: AppThemeStyle) {
        updatePrefs { it.copy(themeStyle = themeStyle) }
        LauncherIconSwitcher.apply(getApplication(), themeStyle)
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

    suspend fun syncProfileAvatar(localPath: String, dataUrl: String): Boolean {
        _uiState.update { state ->
            state.copy(
                avatarSyncing = true,
                preferences = state.preferences.copy(
                    profileAvatarPath = localPath,
                    profileAvatarDataUrl = dataUrl
                )
            )
        }
        val result = dataStore.syncProfileAvatar(localPath, dataUrl)
        _uiState.update { state ->
            state.copy(
                avatarSyncing = false,
                preferences = dataStore.loadPreferences()
            )
        }
        return result.isSuccess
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

    suspend fun syncVaultNow(): Result<Int> {
        val result = dataStore.syncVaultNow()
        if (result.isSuccess) {
            _uiState.update { it.copy(preferences = dataStore.loadPreferences()) }
        }
        return result
    }

    suspend fun refreshVaultNow() {
        val owner = _uiState.value.activeAccount?.id ?: return
        recoverably { dataStore.refresh(owner, full = true) }
    }

    suspend fun probeBackend(customUrl: String? = null): com.example.data.model.BackendHealth =
        dataStore.probeBackend(customUrl)

    suspend fun saveAccountCredentials(current: String, newPassword: String): Boolean =
        dataStore.changePassword(current, newPassword).isSuccess

    suspend fun getTelegramLink() = dataStore.getTelegramLink()
    suspend fun createTelegramLink() = dataStore.createTelegramLink()
    suspend fun unlinkTelegram() = dataStore.unlinkTelegram()

    suspend fun listInvites(): Result<List<com.example.data.model.InviteCodeItem>> = dataStore.listInvites()
    suspend fun createInvite(note: String, expiresInDays: Int = 30): Result<com.example.data.model.InviteCodeItem> = dataStore.createInvite(note, expiresInDays)
    suspend fun revokeInvite(inviteId: String): Result<Unit> = dataStore.revokeInvite(inviteId)

    suspend fun openVoiceDetailed(messageId: String): com.example.data.model.VoiceOpenResult {
        val owner = _uiState.value.activeAccount?.id
            ?: return com.example.data.model.VoiceOpenResult(com.example.data.model.VoiceOpenState.FAILED)
        return recoverably { dataStore.openVoiceResult(owner, messageId) }
            ?: com.example.data.model.VoiceOpenResult(com.example.data.model.VoiceOpenState.FAILED)
    }

    /** Re-sends anything still waiting, including a voice capsule whose upload failed, then pulls. */
    suspend fun retryVoiceUpload() {
        recoverably { dataStore.retryPendingUploads() }
        recoverably { dataStore.syncVaultNow() }
    }

    suspend fun openVoice(messageId: String): ByteArray? {
        val owner = _uiState.value.activeAccount?.id ?: return null
        return recoverably { dataStore.openVoice(owner, messageId) }
    }

    fun saveConnectionSettings(url: String, password: String) {
        val cleanUrl = url.trim()
        updatePrefs {
            it.copy(
                serverUrl = cleanUrl,
                serverPassword = ""
            )
        }
        if (cleanUrl.isNotBlank()) {
            checkForUpdates()
        }
    }

    // --- App Updates ---
    fun setUpdateNotificationsEnabled(enabled: Boolean) {
        UpdateNotificationPrefs.set(getApplication(), enabled)
        updatePrefs { it.copy(updateNotificationsEnabled = enabled) }
    }

    fun checkForUpdates() {
        val prefs = _uiState.value.preferences
        viewModelScope.launch {
            val checkedAt = appUpdateManager.checkForUpdates(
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
        return appUpdateManager.installUpdate(context, release)
    }

    // Intentionally unsupported: the service does not expose account deletion.
    fun wipeAccountAndData() = Unit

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
        FuturityBootPrefs.save(getApplication(), updated.themeStyle, updated.language)
        viewModelScope.launch { recoverably { dataStore.savePreferences(updated) } }
        _uiState.update { it.copy(preferences = updated) }
    }

    private suspend fun loadAccountData(account: UserAccount) {
        val messages = recoverably { dataStore.getMessagesForOwner(account.id) }.orEmpty()
        val archivedIds = recoverably { dataStore.getArchivedMessageIds(account.id) }.orEmpty()
        FuturityDeliveryNotifier.seedSeenDelivered(getApplication(), messages)
        FuturityDeliveryNotifier.scheduleNextDueCheck(getApplication(), messages)
        seededDeliveryNotifications = true
        _uiState.update {
            it.copy(
                activeAccount = account,
                familyMembers = dataStore.getMembers(),
                messages = messages,
                archivedMessageIds = archivedIds,
                statistics = RepositoryContainer.statistics(messages, it.statsRange, System.currentTimeMillis())
            )
        }
        messageObserver?.cancel()
        messageObserver = viewModelScope.launch {
            dataStore.observeMessages(account.id).collectLatest { rows ->
                val stateNow = _uiState.value
                if (!seededDeliveryNotifications) {
                    FuturityDeliveryNotifier.seedSeenDelivered(getApplication(), rows)
                    seededDeliveryNotifications = true
                } else {
                    FuturityDeliveryNotifier.notifyNewlyDelivered(
                        context = getApplication(),
                        messages = rows,
                        notificationsEnabled = stateNow.preferences.notificationsEnabled,
                        language = stateNow.preferences.language
                    )
                }
                FuturityDeliveryNotifier.scheduleNextDueCheck(getApplication(), rows)
                scheduleExactDueRefresh(account.id, rows)
                _uiState.update { state ->
                    if (state.activeAccount?.id != account.id) state else state.copy(messages = rows,
                        statistics = RepositoryContainer.statistics(rows, state.statsRange, System.currentTimeMillis()))
                }
            }
        }
        pendingSyncObserver?.cancel()
        pendingSyncObserver = viewModelScope.launch {
            dataStore.observePendingSyncCount(account.id).collectLatest { count ->
                _uiState.update { state ->
                    if (state.activeAccount?.id != account.id) state else state.copy(pendingSyncCount = count)
                }
            }
        }
        syncJob?.cancel()
        syncJob = viewModelScope.launch {
            while (true) {
                delay(30_000L)
                if (_uiState.value.pendingSyncCount > 0) {
                    recoverably { dataStore.retryPendingUploads() }
                }
                recoverably { dataStore.refresh(account.id) }
                // The capsule sync is the app's own heartbeat, so a release that just appeared is
                // noticed here instead of waiting for the six-hour background check.
                recoverably {
                    appUpdateManager.checkForUpdatesIfDue(
                        language = _uiState.value.preferences.language,
                        notificationsEnabled = _uiState.value.preferences.updateNotificationsEnabled
                    )
                }
            }
        }
    }

    private fun scheduleExactDueRefresh(accountId: String, rows: List<CapsuleMessage>) {
        dueSyncJob?.cancel()
        val nextDue = rows
            .filter { it.status == DeliveryStatus.UPCOMING }
            .minByOrNull { it.deliveryAtMillis }
            ?: return
        dueSyncJob = viewModelScope.launch {
            val now = System.currentTimeMillis()
            val waitMs = (nextDue.deliveryAtMillis - now + 1_200L).coerceAtLeast(1_200L)
            delay(waitMs.coerceAtMost(3_600_000L))
            if (_uiState.value.activeAccount?.id == accountId) {
                recoverably { dataStore.refresh(accountId) }
            }
        }
    }

    fun defaultFutureDateMillis(): Long = DateUtils.addDays(30)

    fun messageById(id: String): CapsuleMessage? = _uiState.value.messages.firstOrNull { it.id == id }

    companion object {
        const val LOCAL_VAULT_OWNER_ID = "local_vault"
    }
}
