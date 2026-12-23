package com.example.data.repository

import com.example.data.model.VoiceOpenResult
import com.example.data.model.VoiceOpenState
import android.app.Application
import androidx.room.withTransaction
import com.example.core.crypto.FuturityCipher
import com.example.core.util.FuturityBootPrefs
import com.example.data.model.*
import com.example.data.remote.*
import java.io.File
import java.math.BigInteger
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal class RepositoryContainer(private val app: Application) : FutureMeDataStore {
    private val runtime = FuturityRuntime.get(app)
    private val dao get() = runtime.dao
    private val syncLock = Mutex()
    private val preferencesLock = Mutex()
    private var preferences = AppPreferences()
    private var remoteSettings = JSONObject()
    private var settingsVersion = 0
    private var profileDisplayName: String? = null
    val account = runtime.session.account

    suspend fun start() {
        recoverably { runtime.local.refreshPrivateBase() }
        // A cold start restores the identity and the device-wrapped key, so a signed-in person opens
        // straight into the app and their letters still decrypt.
        val restored = recoverably { runtime.session.restore() }
        recoverably { restoreBackupManifestIfNeeded(restored?.id) }
        preferences = runtime.local.appPrefs(runtime.local.settings(restored?.id))
        FuturityBootPrefs.save(app, preferences.themeStyle, preferences.language)
        val stored = recoverably { runtime.session.storedSession() }
        recoverably { runtime.session.validateStoredSession() }
        if (stored != null && runtime.session.storedSession() == null) {
            FuturityOutbox.cancel(app, stored.first)
            runtime.wipe(stored.first)
            return
        }
        if (restored != null) {
            profileDisplayName = preferences.profileName.takeIf { it.isNotBlank() }
            recoverably {
                val (_, token) = runtime.session.storedSession() ?: return@recoverably
                preferencesLock.withLock {
                    loadRemoteSettings(token)
                    preferences = runtime.local.appPrefs(remoteSettings, preferences)
                    runtime.local.settings(restored.id, runtime.local.devicePrefs(preferences))
                    FuturityBootPrefs.save(app, preferences.themeStyle, preferences.language)
                }
            }
            // Work queued before the restart is scheduled again; otherwise it waits for the next save.
            for (queued in dao.outbox(restored.id)) {
                FuturityOutbox.enqueue(app, queued, (queued.notBefore - System.currentTimeMillis()).coerceAtLeast(0))
            }
            recoverably { refresh(restored.id, full = true) }
            recoverably { persistBackupSnapshot(restored.id) }
        }
    }

    override fun getActiveAccount(): UserAccount? = account.value?.let { user ->
        profileDisplayName?.let { user.copy(displayName = it) } ?: user
    }

    override suspend fun signIn(username: String, password: String): Result<UserAccount> {
        val prior = recoverably { runtime.session.storedSession() }
        val result = runtime.session.signIn(username, password)
        val user = result.getOrNull() ?: return result
        if (prior != null && prior.first != user.id) {
            FuturityOutbox.cancel(app, prior.first)
            runtime.wipe(prior.first)
        }
        recoverably { restoreBackupManifestIfNeeded(user.id) }
        preferencesLock.withLock {
            remoteSettings = JSONObject()
            settingsVersion = 0
            val device = runtime.local.appPrefs(runtime.local.settings(null))
            preferences = runtime.local.appPrefs(runtime.local.settings(user.id), device).copy(profileUsername = user.username)
            profileDisplayName = preferences.profileName.takeIf { it.isNotBlank() }
            recoverably {
                val (_, token) = checkNotNull(runtime.session.storedSession())
                loadRemoteSettings(token)
                preferences = runtime.local.appPrefs(remoteSettings, preferences)
                runtime.local.settings(user.id, runtime.local.devicePrefs(preferences))
                FuturityBootPrefs.save(app, preferences.themeStyle, preferences.language)
            }
        }
        recoverably { refresh(user.id, full = true) }
        recoverably { persistBackupSnapshot(user.id) }
        for (queued in dao.outbox(user.id)) FuturityOutbox.enqueue(app, queued, (queued.notBefore - System.currentTimeMillis()).coerceAtLeast(0))
        return if (account.value?.id == user.id) Result.success(getActiveAccount() ?: user)
            else Result.failure(IllegalStateException("INVALID"))
    }

    override suspend fun signOut() {
        signOut(allDevices = false)
    }

    suspend fun signOut(allDevices: Boolean) {
        val owner = runtime.session.storedSession()?.first ?: return
        FuturityOutbox.cancel(app, owner)
        try { runtime.session.signOut(allDevices = allDevices) }
        finally {
            runtime.wipe(owner)
            preferences = runtime.local.appPrefs(runtime.local.settings(null))
            profileDisplayName = null
            remoteSettings = JSONObject(); settingsVersion = 0
        }
    }

    suspend fun deleteAccount(password: String): Result<Unit> {
        val owner = runtime.session.storedSession()?.first
            ?: return Result.failure(IllegalStateException("NO_SESSION"))
        val res = runtime.session.deleteAccount(password)
        if (res.isSuccess) {
            FuturityOutbox.cancel(app, owner)
            runtime.wipe(owner)
            preferences = runtime.local.appPrefs(runtime.local.settings(null))
            profileDisplayName = null
            remoteSettings = JSONObject(); settingsVersion = 0
        }
        return res
    }

    fun observePendingSyncCount(owner: String): Flow<Int> = dao.observePendingSyncCount(owner)

    suspend fun retryPendingUploads(): Int {
        val owner = runtime.session.storedSession()?.first ?: return 0
        var enqueued = 0
        // Re-enqueue any queued outbox operations immediately.
        for (op in dao.outbox(owner)) {
            FuturityOutbox.enqueue(app, op.copy(notBefore = 0), 0, append = false)
            enqueued++
        }
        // Rebuild outbox jobs for any failed local text messages whose ciphertext is preserved locally.
        for (row in dao.unsyncedMessages(owner)) {
            if (row.localState == "failed" && row.type == "text" && !row.ciphertextB64.isNullOrBlank()) {
                val enc = runCatching { JSONObject(row.ciphertextB64) }.getOrNull() ?: continue
                val body = JSONObject().put("v", 1).put("id", row.id).put("type", "text")
                    .put("userId", owner).put("createdAt", row.createdAt)
                    .put("deliveryAt", row.deliveryAt).put("enc", enc)
                val op = OutboxRow("upload-${row.id}", "upload_text", row.id, owner, body.toString(), 0, null, System.currentTimeMillis())
                runtime.db.withTransaction {
                    dao.put(row.copy(localState = "queued"))
                    dao.put(op)
                }
                FuturityOutbox.enqueue(app, op, 0, append = true)
                enqueued++
            }
        }
        // A voice capsule whose upload failed keeps its encrypted file, so the upload can be rebuilt.
        for (row in dao.unsyncedMessages(owner)) {
            if (row.localState != "failed" || row.type != "voice") continue
            val enc = row.voiceEncPath?.let(::File) ?: continue
            if (!enc.exists() || enc.length() == 0L) continue
            val header = JSONObject().put("v", 1).put("type", "voice").put("createdAt", row.createdAt)
                .put("deliveryAt", row.deliveryAt).put("durationMs", row.durationMs ?: 0)
            val body = JSONObject()
                .put("header", FuturityCipher.urlEncoded(header.toString().toByteArray(Charsets.UTF_8)))
            val op = OutboxRow("upload-${row.id}", "upload_voice", row.id, owner, body.toString(), 0, null,
                System.currentTimeMillis())
            runtime.db.withTransaction {
                dao.put(row.copy(localState = "queued"))
                dao.put(op)
            }
            FuturityOutbox.enqueue(app, op, 0, append = true)
            enqueued++
        }
        return enqueued
    }

    override fun switchAccount(accountId: String): Result<UserAccount> = getActiveAccount()?.takeIf { it.id == accountId }
        ?.let { Result.success(it) } ?: unsupported()

    override fun getMembers(): List<UserAccount> = listOfNotNull(getActiveAccount())
    override fun addMember(displayName: String, username: String, relation: String, demoPassword: String): Result<UserAccount> = unsupported()
    override fun updateMember(accountId: String, displayName: String, relation: String): Result<UserAccount> {
        val current = getActiveAccount()?.takeIf { it.id == accountId } ?: return unsupported()
        profileDisplayName = displayName.trim().ifBlank { current.username }
        return Result.success(current.copy(displayName = checkNotNull(profileDisplayName)))
    }
    override fun setMemberActive(accountId: String, active: Boolean): Result<UserAccount> = unsupported()
    private fun unsupported(): Result<UserAccount> = Result.failure(UnsupportedOperationException("Single-account vault"))

    suspend fun changePassword(current: String, newPassword: String): Result<Unit> = runtime.session.changePassword(current, newPassword)

    /**
     * One private-worker call, with the two states that made "not connected" a lie repaired instead
     * of reported: a token the server no longer accepts is re-checked against the account, and a
     * cached private base that stopped answering is fetched again. Each is retried once.
     */
    private suspend fun <T> withPrivateWorker(call: suspend (token: String) -> T): T {
        val token = runtime.session.storedSession()?.second
            ?: throw IllegalStateException("NOT_SIGNED_IN")
        return try {
            call(token)
        } catch (failure: ApiFailure) {
            if (failure.status != 401) throw failure
            // The stored token was refused. If the account still holds a valid session the call is
            // retried; if the session is gone, the person is told plainly instead of "not connected".
            recoverably { runtime.session.validateStoredSession() }
            val refreshed = runtime.session.storedSession()?.second
                ?: throw IllegalStateException("SESSION_EXPIRED")
            call(refreshed)
        } catch (failure: java.io.IOException) {
            recoverably { runtime.local.refreshPrivateBase() }
            call(token)
        }
    }

    suspend fun getTelegramLink(): Result<com.example.data.model.TelegramLinkStatus> = runCatching {
        withPrivateWorker { token ->
            val res = runtime.api.json(runtime.local.privateBase(), "/telegram/link", "GET", token)
            com.example.data.model.TelegramLinkStatus(
                linked = res.optBoolean("linked", false),
                tgUsername = res.optString("tgUsername", ""),
                linkedAt = res.optLong("linkedAt", 0L)
            )
        }
    }

    suspend fun createTelegramLink(): Result<com.example.data.model.TelegramLinkCode> = runCatching {
        withPrivateWorker { token ->
            val res = runtime.api.json(runtime.local.privateBase(), "/telegram/link", "POST", token)
            com.example.data.model.TelegramLinkCode(
                code = res.getString("code"),
                deepLink = res.getString("deepLink"),
                expiresAt = res.optLong("expiresAt", 0L)
            )
        }
    }

    suspend fun unlinkTelegram(): Result<Unit> = runCatching {
        withPrivateWorker { token ->
            runtime.api.json(runtime.local.privateBase(), "/telegram/link", "DELETE", token)
            Unit
        }
    }

    /** The state every screen that talks about the connection reads. */
    suspend fun connectionState(): com.example.data.model.ConnectionState {
        var signedIn = recoverably { runtime.session.storedSession() } != null
        val health = probeBackend(null)
        if (health.reachable && signedIn) {
            // A session the server has already forgotten is not a connection.
            recoverably { runtime.session.validateStoredSession() }
            signedIn = recoverably { runtime.session.storedSession() } != null
        }
        return com.example.data.model.ConnectionState(
            signedIn = signedIn,
            reachable = health.reachable,
            latencyMs = health.latencyMs,
            publicUrl = health.publicUrl,
            privateBaseUrl = health.privateBaseUrl,
            checkedAt = System.currentTimeMillis(),
            errorCode = health.errorCode
        )
    }

    suspend fun listInvites(): Result<List<InviteCodeItem>> = runCatching {
        val (_, token) = runtime.session.storedSession() ?: error("UNAUTHORIZED")
        val res = runtime.api.json(FuturityApi.PUBLIC_BASE, "/admin/invites?state=all", "GET", token)
        val arr = res.optJSONArray("invites") ?: org.json.JSONArray()
        val list = mutableListOf<InviteCodeItem>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            list.add(
                InviteCodeItem(
                    id = obj.optString("id"),
                    // The list never carries a plaintext code, only the masked hint.
                    hint = obj.optString("hint", ""),
                    note = obj.optString("note", ""),
                    maxUses = obj.optInt("maxUses", 1),
                    uses = obj.optInt("uses", 0),
                    usedBy = obj.optString("usedBy").takeIf { it.isNotBlank() },
                    usedAt = if (obj.has("usedAt") && !obj.isNull("usedAt")) obj.optLong("usedAt") else null,
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    expiresAt = if (obj.has("expiresAt") && !obj.isNull("expiresAt")) obj.optLong("expiresAt") else null,
                    revokedAt = if (obj.has("revokedAt") && !obj.isNull("revokedAt")) obj.optLong("revokedAt") else null
                )
            )
        }
        list
    }

    suspend fun createInvite(note: String = "", expiresInDays: Int = 30): Result<InviteCodeItem> = runCatching {
        val (_, token) = runtime.session.storedSession() ?: error("UNAUTHORIZED")
        val body = JSONObject().apply {
            put("count", 1)
            put("note", note)
            put("expiresInDays", expiresInDays)
        }
        val res = runtime.api.json(FuturityApi.PUBLIC_BASE, "/admin/invites", "POST", token, body)
        val arr = res.getJSONArray("invites")
        val obj = arr.getJSONObject(0)
        InviteCodeItem(
            id = obj.getString("id"),
            code = obj.getString("code"),
            note = obj.optString("note", note),
            createdAt = System.currentTimeMillis(),
            expiresAt = if (obj.has("expiresAt") && !obj.isNull("expiresAt")) obj.optLong("expiresAt") else null
        )
    }

    suspend fun revokeInvite(inviteId: String): Result<Unit> = runCatching {
        val (_, token) = runtime.session.storedSession() ?: error("UNAUTHORIZED")
        runtime.api.json(FuturityApi.PUBLIC_BASE, "/admin/invites/$inviteId/revoke", "POST", token, JSONObject())
        Unit
    }

    suspend fun refresh(owner: String, full: Boolean = false) = syncLock.withLock {
        val (storedOwner, token) = runtime.session.storedSession() ?: return@withLock
        if (owner != storedOwner) return@withLock
        try {
            runtime.sync(owner, token, full)
            recoverably { persistBackupSnapshot(owner) }
        }
        catch (failure: ApiFailure) {
            if (failure.status != 401) throw failure
            runtime.session.clear(token)
            FuturityOutbox.cancel(app, owner)
            runtime.wipe(owner)
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun observeMessages(owner: String): Flow<List<CapsuleMessage>> = dao.observeMessages(owner).mapLatest { rows ->
        if (account.value?.id == owner) rows.map { asMessage(it) } else emptyList()
    }

    override suspend fun getMessagesForOwner(ownerId: String): List<CapsuleMessage> =
        if (account.value?.id == ownerId) dao.visibleMessages(ownerId).map { asMessage(it) } else emptyList()

    override suspend fun saveMessage(message: CapsuleMessage): CapsuleMessage =
        runtime.messageGate(message.id).withLock { saveLocked(message) }

    private suspend fun saveLocked(message: CapsuleMessage): CapsuleMessage {
        val owner = checkNotNull(account.value?.id)
        check(owner == message.ownerId && ID_PATTERN.matches(message.id))
        val stored = dao.message(owner, message.id)
        val item = message.copy(createdAtMillis = stored?.createdAt ?: message.createdAtMillis)
        val base = MessageRow(item.id, owner, if (item.type == MessageType.TEXT) "text" else "voice",
            item.status.name.lowercase(), "queued", item.deliveryAtMillis, null,
            item.createdAtMillis, System.currentTimeMillis(), stored?.rev ?: 0)
        if (item.status == DeliveryStatus.DRAFT) {
            dao.put(base.copy(localState = "synced", draftTitle = item.title, draftBody = item.content))
            recoverably { persistBackupSnapshot(owner) }
            return item
        }
        val encoded = when (item.type) {
            MessageType.TEXT -> {
                val plain = JSONObject().put("title", item.title).put("body", item.content).put("isMemory", item.isMemory)
                item.recipientName?.let { plain.put("recipientName", it) }
                val bytes = plain.toString().toByteArray(Charsets.UTF_8)
                val enc = try { runtime.session.withKey(owner) { FuturityCipher.encryptText(it, item.id, owner, bytes) } }
                finally { bytes.fill(0) }
                val body = JSONObject().put("v", 1).put("id", item.id).put("type", "text").put("userId", owner)
                    .put("createdAt", item.createdAtMillis).put("deliveryAt", item.deliveryAtMillis).put("enc", enc)
                Triple(base.copy(ciphertextB64 = enc.toString()), "upload_text", body.toString())
            }
            MessageType.VOICE -> {
                val voice = checkNotNull(item.voiceMeta)
                val recording = checkNotNull(runtime.safeRecording(checkNotNull(voice.localFilePath)))
                val target = File(runtime.voiceDirectory, "${item.id}.enc")
                val size = withContext(Dispatchers.IO) {
                    require(recording.length() in 1L..(10 * 1024 * 1024 - 52).toLong())
                    val plain = recording.readBytes()
                    val encrypted = try { runtime.session.withKey(owner) { FuturityCipher.encryptVoice(it, item.id, owner, plain) } }
                    finally { plain.fill(0) }
                    target.writeBytes(encrypted)
                    encrypted.size
                }
                val duration = voice.durationSeconds * 1000
                val header = JSONObject().put("v", 1).put("type", "voice").put("createdAt", item.createdAtMillis)
                    .put("deliveryAt", item.deliveryAtMillis).put("durationMs", duration)
                val body = JSONObject().put("header", FuturityCipher.urlEncoded(header.toString().toByteArray(Charsets.UTF_8)))
                    .put("recording", recording.absolutePath)
                Triple(base.copy(voiceEncPath = target.absolutePath, voiceBytes = size, durationMs = duration), "upload_voice", body.toString())
            }
        }
        val op = OutboxRow("upload-${item.id}", encoded.second, item.id, owner, encoded.third, 0, null, base.updatedAt)
        runtime.db.withTransaction { dao.put(encoded.first); dao.put(op) }
        FuturityOutbox.enqueue(app, op)
        recoverably { persistBackupSnapshot(owner) }
        return item
    }

    override suspend fun deleteMessage(ownerId: String, messageId: String): Boolean =
        runtime.messageGate(messageId).withLock { deleteLocked(ownerId, messageId) }

    private suspend fun deleteLocked(ownerId: String, messageId: String): Boolean {
        if (account.value?.id != ownerId) return false
        val local = dao.message(ownerId, messageId) ?: return false
        if (local.status == "draft") {
            dao.dropMessage(ownerId, messageId)
            recoverably { persistBackupSnapshot(ownerId) }
            return true
        }
        val op = OutboxRow("delete-$messageId", "delete", messageId, ownerId, null, 0, null, System.currentTimeMillis())
        runtime.db.withTransaction { dao.put(local.copy(localState = "delete_pending")); dao.put(op) }
        FuturityOutbox.enqueue(app, op)
        val currentArchived = runtime.local.archivedIds(ownerId)
        if (messageId in currentArchived) {
            runtime.local.archivedIds(ownerId, currentArchived - messageId)
        }
        recoverably { persistBackupSnapshot(ownerId) }
        return true
    }

    suspend fun getArchivedMessageIds(ownerId: String): Set<String> =
        runtime.local.archivedIds(ownerId)

    suspend fun archiveMessage(ownerId: String, messageId: String): Set<String> {
        val current = runtime.local.archivedIds(ownerId)
        val updated = current + messageId
        if (updated != current) {
            runtime.local.archivedIds(ownerId, updated)
            recoverably { persistBackupSnapshot(ownerId) }
        }
        return updated
    }

    override suspend fun clearMessagesForOwner(ownerId: String) { }

    override suspend fun computeStatistics(ownerId: String, range: StatsRange, nowMillis: Long): CapsuleStatistics =
        statistics(getMessagesForOwner(ownerId), range, nowMillis)

    override fun loadPreferences(): AppPreferences = preferences

    override suspend fun savePreferences(pref: AppPreferences) = preferencesLock.withLock {
        val before = preferences
        preferences = pref.copy(accountPassword = "", serverPassword = "", profileUsername = getActiveAccount()?.username.orEmpty())
        val owner = getActiveAccount()?.id
        runtime.local.settings(owner, runtime.local.devicePrefs(preferences))
        recoverably { persistBackupSnapshot(owner) }
        val primaryChange = runtime.local.remotePrefs(preferences)
        val prior = runtime.local.remotePrefs(before)
        val keys = primaryChange.keys().asSequence().filter { prior.opt(it) != primaryChange.opt(it) }.toList()
        if (keys.isEmpty() || owner == null) return@withLock
        val (sessionOwner, token) = runtime.session.storedSession() ?: return@withLock
        if (sessionOwner != owner) return@withLock
        fun merged() = JSONObject(remoteSettings.toString()).apply { keys.forEach { put(it, primaryChange.get(it)) } }
        suspend fun save() {
            val candidate = merged()
            if (!FuturityLocalState.fitsRemoteBudget(candidate)) return
            val response = runtime.api.json(FuturityApi.PUBLIC_BASE, "/settings", "PUT", token,
                JSONObject().put("settings", candidate).put("ifVersion", settingsVersion))
            remoteSettings = candidate
            settingsVersion = response.getInt("version")
        }
        try { save() }
        catch (failure: ApiFailure) {
            if (failure.code != "settings_conflict") throw failure
            loadRemoteSettings(token)
            save()
        }
    }

    suspend fun syncProfileAvatar(localPath: String, dataUrl: String): Result<Unit> = preferencesLock.withLock {
        val cleanDataUrl = FuturityLocalState.sanitizeAvatarDataUrl(dataUrl)
        val owner = getActiveAccount()?.id
        preferences = preferences.copy(
            profileAvatarPath = localPath,
            profileAvatarDataUrl = cleanDataUrl,
            accountPassword = "",
            serverPassword = "",
            profileUsername = getActiveAccount()?.username.orEmpty()
        )
        runtime.local.settings(owner, runtime.local.devicePrefs(preferences))
        recoverably { persistBackupSnapshot(owner) }
        if (owner == null) {
            return@withLock Result.failure(IllegalStateException("NOT_SIGNED_IN"))
        }
        val (sessionOwner, token) = runtime.session.storedSession()
            ?: return@withLock Result.failure(IllegalStateException("NO_SESSION"))
        if (sessionOwner != owner) {
            return@withLock Result.failure(IllegalStateException("OWNER_MISMATCH"))
        }
        suspend fun push(): Unit {
            val candidate = JSONObject(remoteSettings.toString()).apply {
                put("profileAvatar", cleanDataUrl)
            }
            if (!FuturityLocalState.fitsRemoteBudget(candidate)) {
                throw IllegalStateException("SETTINGS_TOO_LARGE")
            }
            val response = runtime.api.json(
                FuturityApi.PUBLIC_BASE,
                "/settings",
                "PUT",
                token,
                JSONObject().put("settings", candidate).put("ifVersion", settingsVersion)
            )
            remoteSettings = candidate
            settingsVersion = response.getInt("version")
        }
        try {
            push()
            Result.success(Unit)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: ApiFailure) {
            if (failure.code == "settings_conflict") {
                try {
                    loadRemoteSettings(token)
                    push()
                    Result.success(Unit)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (retryFailure: Exception) {
                    Result.failure(retryFailure)
                }
            } else {
                Result.failure(failure)
            }
        } catch (failure: Exception) {
            Result.failure(failure)
        }
    }

    suspend fun probeBackend(customUrl: String? = null): BackendHealth {
        val target = customUrl?.trim()?.trimEnd('/')?.takeIf { it.isNotBlank() } ?: FuturityApi.PUBLIC_BASE
        val startMs = System.currentTimeMillis()
        return try {
            runtime.api.probePublicJson(target, "/health")
            val latency = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            val cfg = recoverably { runtime.api.probePublicJson(target, "/config") }
            val privateUrl = cfg?.optString("privateBaseUrl").orEmpty()
            val minVer = cfg?.optString("minAppVersion").orEmpty()
            if (target == FuturityApi.PUBLIC_BASE && privateUrl.isNotBlank()) {
                recoverably { runtime.local.refreshPrivateBase() }
            }
            BackendHealth(
                reachable = true,
                publicUrl = target,
                latencyMs = latency,
                privateBaseUrl = privateUrl,
                minAppVersion = minVer
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            BackendHealth(
                reachable = false,
                publicUrl = target,
                errorCode = failure.message ?: "unreachable"
            )
        }
    }

    suspend fun syncVaultNow(): Result<Int> {
        val (owner, token) = runtime.session.storedSession()
            ?: return Result.failure(IllegalStateException("NO_SESSION"))
        if (account.value?.id != owner) {
            return Result.failure(IllegalStateException("NOT_SIGNED_IN"))
        }
        return try {
            // First retry any queued or failed uploads so local capsules are pushed safely before pulling.
            recoverably { retryPendingUploads() }
            // Pull latest remote messages & settings from the real Cloudflare Worker backend.
            refresh(owner, full = true)
            preferencesLock.withLock {
                recoverably {
                    loadRemoteSettings(token)
                    preferences = runtime.local.appPrefs(remoteSettings, preferences)
                    profileDisplayName = preferences.profileName.takeIf { it.isNotBlank() }
                }
                val now = System.currentTimeMillis()
                preferences = preferences.copy(lastBackupAtMillis = now)
                runtime.local.settings(owner, runtime.local.devicePrefs(preferences))
            }
            recoverably { persistBackupSnapshot(owner) }
            Result.success(dao.visibleMessages(owner).size)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            Result.failure(failure)
        }
    }

    private suspend fun persistBackupSnapshot(owner: String?) {
        val rows = if (!owner.isNullOrBlank()) dao.visibleMessages(owner) else emptyList()
        val archived = if (!owner.isNullOrBlank()) runtime.local.archivedIds(owner) else emptySet()
        runtime.local.writeBackupManifest(owner, preferences, rows, archived)
    }

    private suspend fun restoreBackupManifestIfNeeded(owner: String?) {
        val manifest = runtime.local.readBackupManifest() ?: return
        if (runtime.local.settings(null).length() == 0) {
            manifest.optJSONObject("deviceSettings")?.let { deviceJson ->
                runtime.local.settings(null, deviceJson)
            }
        }
        if (owner.isNullOrBlank()) return
        val ownerEntry = manifest.optJSONObject("owners")?.optJSONObject(owner) ?: return
        if (runtime.local.settings(owner).length() == 0) {
            ownerEntry.optJSONObject("settings")?.let { ownerJson ->
                runtime.local.settings(owner, ownerJson)
            }
        }
        if (runtime.local.archivedIds(owner).isEmpty()) {
            val restoredArchived = ownerEntry.optJSONArray("archivedIds")
            if (restoredArchived != null && restoredArchived.length() > 0) {
                val ids = buildSet {
                    for (i in 0 until restoredArchived.length()) {
                        restoredArchived.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
                if (ids.isNotEmpty()) runtime.local.archivedIds(owner, ids)
            }
        }
        val drafts = ownerEntry.optJSONArray("drafts")
        if (drafts != null) {
            for (i in 0 until drafts.length()) {
                val item = drafts.optJSONObject(i) ?: continue
                val id = item.optString("id")
                if (!ID_PATTERN.matches(id) || dao.message(owner, id) != null) continue
                dao.put(
                    MessageRow(
                        id = id,
                        ownerId = owner,
                        type = if (item.optString("type") == "voice") "voice" else "text",
                        status = "draft",
                        localState = "synced",
                        deliveryAt = item.optLong("deliveryAt", System.currentTimeMillis()),
                        deliveredAt = null,
                        createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                        updatedAt = item.optLong("updatedAt", System.currentTimeMillis()),
                        rev = 0,
                        draftTitle = item.optString("draftTitle"),
                        draftBody = item.optString("draftBody")
                    )
                )
            }
        }
        val locations = ownerEntry.optJSONArray("messageLocations")
        if (locations != null) {
            for (i in 0 until locations.length()) {
                val item = locations.optJSONObject(i) ?: continue
                val id = item.optString("id")
                val repoPath = item.optString("repoPath").takeIf { it.isNotBlank() }
                if (!ID_PATTERN.matches(id)) continue
                val existing = dao.message(owner, id)
                if (existing == null) {
                    dao.put(
                        MessageRow(
                            id = id,
                            ownerId = owner,
                            type = if (item.optString("type") == "voice") "voice" else "text",
                            status = item.optString("status", "upcoming"),
                            localState = "synced",
                            deliveryAt = item.optLong("deliveryAt", System.currentTimeMillis()),
                            deliveredAt = if (item.isNull("deliveredAt")) null else item.optLong("deliveredAt"),
                            createdAt = item.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = item.optLong("updatedAt", System.currentTimeMillis()),
                            rev = 0,
                            repoPath = repoPath
                        )
                    )
                } else if (existing.repoPath.isNullOrBlank() && repoPath != null) {
                    dao.put(existing.copy(repoPath = repoPath))
                }
            }
        }
    }

    private suspend fun loadRemoteSettings(token: String) {
        val result = runtime.api.json(FuturityApi.PUBLIC_BASE, "/settings", token = token)
        remoteSettings = result.getJSONObject("settings")
        settingsVersion = result.getInt("version")
    }

    /**
     * The same fetch as [openVoice], but it says why it failed instead of only returning null:
     * PENDING while the capsule itself has not been confirmed by the server yet, MISSING when the
     * server has no recording for it, FAILED for a network or decryption problem.
     */
    suspend fun openVoiceResult(owner: String, id: String): VoiceOpenResult {
        if (account.value?.id != owner) return VoiceOpenResult(VoiceOpenState.FAILED)
        val row = dao.message(owner, id) ?: return VoiceOpenResult(VoiceOpenState.MISSING)
        if (row.localState == "queued" || row.localState == "failed" || row.status != "delivered") {
            return VoiceOpenResult(VoiceOpenState.PENDING)
        }
        val (sessionOwner, token) = runtime.session.storedSession()
            ?: return VoiceOpenResult(VoiceOpenState.FAILED)
        if (sessionOwner != owner) return VoiceOpenResult(VoiceOpenState.FAILED)
        val encrypted = try {
            runtime.api.downloadVoice(runtime.local.privateBase(), "/messages/$id/voice", token)
        } catch (failure: ApiFailure) {
            return VoiceOpenResult(if (failure.status == 404) VoiceOpenState.MISSING else VoiceOpenState.FAILED)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return VoiceOpenResult(VoiceOpenState.FAILED)
        }
        return try {
            VoiceOpenResult(VoiceOpenState.READY,
                runtime.session.withKey(owner) { FuturityCipher.decryptVoice(it, id, owner, encrypted) })
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            VoiceOpenResult(VoiceOpenState.FAILED)
        }
    }

    suspend fun openVoice(owner: String, id: String): ByteArray {
        check(account.value?.id == owner && dao.message(owner, id)?.status == "delivered")
        val (sessionOwner, token) = checkNotNull(runtime.session.storedSession())
        check(sessionOwner == owner)
        val encrypted = runtime.api.downloadVoice(runtime.local.privateBase(), "/messages/$id/voice", token)
        return runtime.session.withKey(owner) { FuturityCipher.decryptVoice(it, id, owner, encrypted) }
    }

    private suspend fun asMessage(row: MessageRow): CapsuleMessage {
        val payload = if (row.status == "delivered" && row.ciphertextB64 != null) recoverably {
            runtime.session.withKey(row.ownerId) { key ->
                val bytes = FuturityCipher.decryptText(key, row.id, row.ownerId, JSONObject(row.ciphertextB64))
                try { JSONObject(bytes.toString(Charsets.UTF_8)) } finally { bytes.fill(0) }
            }
        } else null
        val type = if (row.type == "voice") MessageType.VOICE else MessageType.TEXT
        val status = when (row.status) { "delivered" -> DeliveryStatus.DELIVERED; "draft" -> DeliveryStatus.DRAFT; else -> DeliveryStatus.UPCOMING }
        return CapsuleMessage(row.id, row.ownerId, payload?.optString("title") ?: row.draftTitle.orEmpty(),
            payload?.optString("body") ?: row.draftBody.orEmpty(), type, row.createdAt, row.deliveryAt, status,
            recipientId = row.ownerId, recipientName = payload?.optString("recipientName")?.takeIf(String::isNotBlank),
            isMemory = payload?.optBoolean("isMemory") ?: (status != DeliveryStatus.DRAFT),
            voiceMeta = if (type == MessageType.VOICE) VoiceRecordingMeta(row.id, (row.durationMs ?: 0) / 1000, isSimulated = false) else null)
    }

    companion object {
        private const val ALPHABET = "0123456789ABCDEFGHJKMNPQRSTVWXYZ"
        private val ID_PATTERN = Regex("msg_[0-9A-HJKMNP-TV-Z]{26}")

        fun messageId(time: Long): String {
            val bytes = FuturityCipher.randomBytes(16)
            for (i in 0..5) bytes[i] = (time ushr ((5 - i) * 8)).toByte()
            var value = BigInteger(1, bytes)
            val builder = StringBuilder(26)
            repeat(26) {
                builder.append(ALPHABET[value.and(BigInteger.valueOf(31)).toInt()])
                value = value.shiftRight(5)
            }
            return "msg_" + builder.reverse().toString()
        }

        fun statistics(all: List<CapsuleMessage>, range: StatsRange, now: Long): CapsuleStatistics {
            val cutoff = range.days?.let { now - it * 86400000L } ?: Long.MIN_VALUE
            val scoped = all.filter { it.createdAtMillis >= cutoff }
            val cal = Calendar.getInstance()
            val months = IntArray(12)
            scoped.forEach { cal.timeInMillis = it.createdAtMillis; months[cal.get(Calendar.MONTH)]++ }
            cal.timeInMillis = now
            val current = cal.get(Calendar.MONTH)
            val series = (5 downTo 0).map { (current - it + 12) % 12 }.map { MonthlyActivityPoint(it, months[it]) }
            return CapsuleStatistics(scoped.size, scoped.count { it.type == MessageType.VOICE }, scoped.count { it.isMemory },
                scoped.count { it.status == DeliveryStatus.UPCOMING }, scoped.count { it.status == DeliveryStatus.DELIVERED },
                scoped.count { it.status == DeliveryStatus.DRAFT }, series)
        }
    }
}

internal suspend inline fun <T> recoverably(block: () -> T): T? = try { block() }
catch (cancelled: CancellationException) { throw cancelled } catch (_: Exception) { null }
