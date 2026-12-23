package com.example.data.repository

import android.app.Application
import androidx.room.withTransaction
import com.example.core.crypto.FuturityCipher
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
        preferences = runtime.local.appPrefs(runtime.local.settings(restored?.id))
        val stored = recoverably { runtime.session.storedSession() }
        recoverably { runtime.session.validateStoredSession() }
        if (stored != null && runtime.session.storedSession() == null) {
            FuturityOutbox.cancel(app, stored.first)
            runtime.wipe(stored.first)
            return
        }
        if (restored != null) {
            profileDisplayName = preferences.profileName.takeIf { it.isNotBlank() }
            // Work queued before the restart is scheduled again; otherwise it waits for the next save.
            for (queued in dao.outbox(restored.id)) {
                FuturityOutbox.enqueue(app, queued, (queued.notBefore - System.currentTimeMillis()).coerceAtLeast(0))
            }
            recoverably { refresh(restored.id, full = true) }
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
            }
        }
        recoverably { refresh(user.id, full = true) }
        for (queued in dao.outbox(user.id)) FuturityOutbox.enqueue(app, queued, (queued.notBefore - System.currentTimeMillis()).coerceAtLeast(0))
        return if (account.value?.id == user.id) Result.success(getActiveAccount() ?: user)
            else Result.failure(IllegalStateException("INVALID"))
    }

    override suspend fun signOut() {
        val owner = runtime.session.storedSession()?.first ?: return
        FuturityOutbox.cancel(app, owner)
        try { runtime.session.signOut() }
        finally {
            runtime.wipe(owner)
            preferences = runtime.local.appPrefs(runtime.local.settings(null))
            profileDisplayName = null
            remoteSettings = JSONObject(); settingsVersion = 0
        }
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

    suspend fun refresh(owner: String, full: Boolean = false) = syncLock.withLock {
        val (storedOwner, token) = runtime.session.storedSession() ?: return@withLock
        if (owner != storedOwner) return@withLock
        try { runtime.sync(owner, token, full) }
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
        return item
    }

    override suspend fun deleteMessage(ownerId: String, messageId: String): Boolean =
        runtime.messageGate(messageId).withLock { deleteLocked(ownerId, messageId) }

    private suspend fun deleteLocked(ownerId: String, messageId: String): Boolean {
        if (account.value?.id != ownerId) return false
        val local = dao.message(ownerId, messageId) ?: return false
        if (local.status == "draft") { dao.dropMessage(ownerId, messageId); return true }
        val op = OutboxRow("delete-$messageId", "delete", messageId, ownerId, null, 0, null, System.currentTimeMillis())
        runtime.db.withTransaction { dao.put(local.copy(localState = "delete_pending")); dao.put(op) }
        FuturityOutbox.enqueue(app, op)
        return true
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
        val primaryChange = runtime.local.remotePrefs(preferences)
        val prior = runtime.local.remotePrefs(before)
        val keys = primaryChange.keys().asSequence().filter { prior.opt(it) != primaryChange.opt(it) }.toList()
        if (keys.isEmpty() || owner == null) return@withLock
        val (sessionOwner, token) = runtime.session.storedSession() ?: return@withLock
        if (sessionOwner != owner) return@withLock
        fun merged() = JSONObject(remoteSettings.toString()).apply { keys.forEach { put(it, primaryChange.get(it)) } }
        suspend fun save() {
            val candidate = merged()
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

    private suspend fun loadRemoteSettings(token: String) {
        val result = runtime.api.json(FuturityApi.PUBLIC_BASE, "/settings", token = token)
        remoteSettings = result.getJSONObject("settings")
        settingsVersion = result.getInt("version")
    }

    suspend fun openVoice(owner: String, id: String): ByteArray {
        check(account.value?.id == owner)
        val row = checkNotNull(dao.message(owner, id))
        // The phone keeps its own encrypted recording from the moment the capsule is written, so a
        // recording stays playable when the service never got it, refused it, or there is no network.
        val local = row.voiceEncPath?.let { path ->
            withContext(Dispatchers.IO) { File(path).takeIf { it.exists() && it.length() > 0L }?.readBytes() }
        }
        if (local != null) {
            return runtime.session.withKey(owner) { FuturityCipher.decryptVoice(it, id, owner, local) }
        }
        check(row.status == "delivered")
        val (sessionOwner, token) = checkNotNull(runtime.session.storedSession())
        check(sessionOwner == owner)
        val encrypted = runtime.api.downloadVoice(runtime.local.privateBase(), "/messages/$id/voice", token)
        return runtime.session.withKey(owner) { FuturityCipher.decryptVoice(it, id, owner, encrypted) }
    }

    private suspend fun asMessage(row: MessageRow): CapsuleMessage {
        val payload = if (row.ciphertextB64 != null) recoverably {
            runtime.session.withKey(row.ownerId) { key ->
                val bytes = FuturityCipher.decryptText(key, row.id, row.ownerId, JSONObject(row.ciphertextB64))
                try { JSONObject(bytes.toString(Charsets.UTF_8)) } finally { bytes.fill(0) }
            }
        } else null
        val type = if (row.type == "voice") MessageType.VOICE else MessageType.TEXT
        val status = when (row.status) { "delivered" -> DeliveryStatus.DELIVERED; "draft" -> DeliveryStatus.DRAFT; else -> DeliveryStatus.UPCOMING }
        return CapsuleMessage(row.id, row.ownerId, payload?.optString("title") ?: row.draftTitle.orEmpty(),
            payload?.optString("body") ?: row.draftBody.orEmpty(), type, row.createdAt, row.deliveryAt, status,
            notSealed = row.localState == "failed",
            unsynced = row.localState == "unsynced",
            pendingSeal = row.localState == "queued",
            unreadable = row.ciphertextB64 != null && payload == null,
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
