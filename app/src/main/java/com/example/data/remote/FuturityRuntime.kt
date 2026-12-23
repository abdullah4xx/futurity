package com.example.data.remote

import android.content.Context
import androidx.room.withTransaction
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import org.json.JSONObject
import java.io.File
import java.io.IOException

internal class FuturityRuntime(private val context: Context) {
    val api = FuturityApi()
    val local = FuturityLocalState(context, api)
    val session = FuturitySession(context, api)
    val db by lazy { FuturityDatabase.open(context) }
    val dao get() = db.rows()
    private val messageGates = Array(64) { Mutex() }
    fun messageGate(id: String) = messageGates[id.hashCode() and 63]
    val voiceDirectory get() = File(context.noBackupFilesDir, "futurity-voice").apply { mkdirs() }

    suspend fun wipe(owner: String) {
        val queued = dao.outbox(owner)
        db.withTransaction { dao.dropMessages(owner); dao.dropOperations(owner) }
        local.clear(owner)
        withContext(Dispatchers.IO) {
            // Signing out drops this account's capsules, so their encrypted recordings go too.
            voiceDirectory.listFiles()?.forEach { it.delete() }
            queued.forEach { op ->
                op.payloadJson?.let { payload -> safeRecording(JSONObject(payload).optString("recording"))?.delete() }
            }
        }
    }

    fun safeRecording(path: String): File? {
        if (path.isBlank()) return null
        val file = File(path).canonicalFile
        return file.takeIf { it.name.startsWith("futureme_voice_") &&
            (it.parentFile == context.cacheDir.canonicalFile || it.parentFile == context.noBackupFilesDir.canonicalFile) }
    }

    suspend fun sync(owner: String, token: String, full: Boolean = false) {
        val base = local.privateBase()
        var cursor = if (full) 0L else local.cursor(owner)
        do {
            val page = api.json(base, "/sync?since=$cursor&limit=200", token = token)
            val batch = page.getJSONArray("messages")
            for (i in 0 until batch.length()) {
                val item = batch.getJSONObject(i)
                val id = item.getString("id")
                val existing = dao.message(owner, id)
                if (existing?.localState == "delete_pending" || existing?.localState == "queued") continue
                val detail = if (item.optBoolean("deleted") || item.getString("type") == "voice") item
                    else try { api.json(base, "/messages/$id", token = token) }
                    catch (failure: ApiFailure) {
                        if (failure.status != 404) throw failure
                        // The listing named this letter and the detail is missing: the service has
                        // no copy of it. That is an unsynced letter, not a deleted one. The phone
                        // may hold the only ciphertext there is, so nothing here may remove it.
                        db.withTransaction {
                            val now = dao.message(owner, id)
                            if (now != null && now.ciphertextB64 != null && now.localState != "delete_pending") {
                                dao.put(now.copy(localState = "unsynced"))
                            }
                        }
                        continue
                    }
                // Recheck inside the transaction: local changes during the fetch must win.
                db.withTransaction {
                    val now = dao.message(owner, id)
                    if (now?.localState != "delete_pending" && now?.localState != "queued" &&
                        (now == null || detail.optInt("rev") >= now.rev)) {
                        dao.put(detail.serverRow(owner, now))
                    }
                }
            }
            val next = page.getLong("nextSince")
            val more = page.getBoolean("hasMore")
            if (more && next <= cursor) throw IOException("Unchanged sync cursor")
            if (next > cursor) { local.cursor(owner, next); cursor = next }
        } while (more)
    }

    fun JSONObject.serverRow(owner: String, old: MessageRow? = null): MessageRow = MessageRow(
        id = getString("id"), ownerId = owner, type = getString("type"), status = getString("status"),
        localState = "synced", deliveryAt = getLong("deliveryAt"), deliveredAt = longOrNull("deliveredAt"),
        createdAt = getLong("createdAt"), updatedAt = getLong("updatedAt"), rev = getInt("rev"),
        ciphertextB64 = if (getString("status") == "deleted") null
            else optJSONObject("text")?.optJSONObject("enc")?.toString() ?: old?.ciphertextB64,
        voiceBytes = longOrNull("voiceBytes")?.toInt() ?: optJSONObject("voice")?.longOrNull("sizeBytes")?.toInt() ?: old?.voiceBytes,
        durationMs = longOrNull("durationMs")?.toInt() ?: optJSONObject("voice")?.longOrNull("durationMs")?.toInt() ?: old?.durationMs,
        repoPath = if (has("repoPath") && !isNull("repoPath")) getString("repoPath") else old?.repoPath,
    )

    private fun JSONObject.longOrNull(name: String): Long? = if (isNull(name)) null else getLong(name)

    companion object {
        @Volatile private var instance: FuturityRuntime? = null
        fun get(context: Context): FuturityRuntime = instance ?: synchronized(this) {
            instance ?: FuturityRuntime(context.applicationContext).also { instance = it }
        }
    }
}
