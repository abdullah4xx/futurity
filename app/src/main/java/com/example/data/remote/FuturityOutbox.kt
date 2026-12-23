package com.example.data.remote

import android.content.Context
import androidx.room.withTransaction
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

internal object FuturityOutbox {
    fun enqueue(context: Context, op: OutboxRow, delayMs: Long = 0, append: Boolean = false) {
        val request = OneTimeWorkRequestBuilder<FuturityOutboxWorker>()
            .setInputData(workDataOf("op" to op.opId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInitialDelay(delayMs.coerceAtLeast(0), TimeUnit.MILLISECONDS)
            .addTag("futurity-outbox-${op.ownerId}").build()
        WorkManager.getInstance(context).enqueueUniqueWork(op.opId,
            if (append) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context, owner: String) {
        WorkManager.getInstance(context).cancelAllWorkByTag("futurity-outbox-$owner")
    }
}

class FuturityOutboxWorker(context: Context, parameters: WorkerParameters) : CoroutineWorker(context, parameters) {
    private val runtime = FuturityRuntime.get(context)
    private val dao get() = runtime.dao

    override suspend fun doWork(): Result {
        val id = inputData.getString("op") ?: return Result.failure()
        val op = dao.operation(id) ?: return Result.success()
        return runtime.messageGate(op.messageId).withLock { runOperation(id) }
    }

    private suspend fun runOperation(id: String): Result {
        val op = dao.operation(id) ?: return Result.success()
        val (owner, token) = runtime.session.storedSession() ?: return Result.success()
        if (owner != op.ownerId) return Result.success()
        val remaining = op.notBefore - System.currentTimeMillis()
        if (remaining > 0) {
            FuturityOutbox.enqueue(applicationContext, op, remaining, append = true)
            return Result.success()
        }
        try {
            val base = runtime.local.privateBase()
            val path = "/messages/${op.messageId}"
            val row = dao.message(owner, op.messageId)
            if (row == null || (row.localState == "delete_pending" && op.kind != "delete")) {
                dao.dropOperation(id)
                return Result.success()
            }
            val response = when (op.kind) {
                "upload_text" -> runtime.api.json(base, path, "PUT", token, JSONObject(checkNotNull(op.payloadJson)))
                "upload_voice" -> {
                    val payload = JSONObject(checkNotNull(op.payloadJson))
                    val voice = withContext(Dispatchers.IO) { File(checkNotNull(row.voiceEncPath)).readBytes() }
                    runtime.api.uploadVoice(base, "$path/voice", token, payload.getString("header"), voice)
                }
                "patch_time" -> runtime.api.json(base, path, "PATCH", token, JSONObject(checkNotNull(op.payloadJson)))
                "delete" -> runtime.api.json(base, path, "DELETE", token)
                else -> { dao.dropOperation(id); return Result.failure() }
            }
            finish(op, response)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: ApiFailure) {
            when {
                failure.status == 401 -> {
                    if (runtime.session.storedSession()?.second == token) {
                        runtime.session.clear(token)
                        runtime.wipe(owner)
                        FuturityOutbox.cancel(applicationContext, owner)
                    }
                }
                op.kind == "delete" && failure.status == 404 -> finish(op, null)
                op.kind != "delete" && (failure.status == 404 || failure.status == 409) -> {
                    try { reconcile(op, token) } catch (followUp: ApiFailure) {
                        if (followUp.status == 401) {
                            runtime.session.clear(token); runtime.wipe(owner)
                            FuturityOutbox.cancel(applicationContext, owner)
                        } else return defer(op, followUp.code, followUp.retryAfterSeconds)
                    } catch (_: IOException) { return defer(op, "network", null) }
                }
                failure.status == 429 || failure.status in 500..599 -> return defer(op, failure.code, failure.retryAfterSeconds)
                op.kind == "delete" -> return defer(op, failure.code, failure.retryAfterSeconds)
                else -> {
                    dbFinish(op) { current -> current?.let { dao.put(it.copy(localState = "failed")) } }
                }
            }
        } catch (failure: IOException) {
            return defer(op, "network", null)
        }
        return Result.success()
    }

    private suspend fun finish(op: OutboxRow, response: JSONObject?) {
        var droppedVoicePath: String? = null
        dbFinish(op) { local ->
            when {
                local == null -> Unit
                op.kind == "delete" -> {
                    // The person asked for this capsule to go, so its recording goes with it.
                    droppedVoicePath = local.voiceEncPath
                    dao.dropMessage(op.ownerId, op.messageId)
                }
                local.localState != "delete_pending" && response != null -> {
                    dao.put(with(runtime) { response.serverRow(op.ownerId, local) })
                }
            }
        }
        if (op.kind == "delete") {
            droppedVoicePath?.let { path -> withContext(Dispatchers.IO) { File(path).delete() } }
        }
        if (op.kind == "upload_voice") clearVoiceFiles(op)
    }

    private suspend fun reconcile(op: OutboxRow, token: String) {
        try {
            val detail = runtime.api.json(runtime.local.privateBase(), "/messages/${op.messageId}", token = token)
            finish(op, detail)
        } catch (failure: ApiFailure) {
            if (failure.status != 404) throw failure
            dbFinish(op) { row -> if (row?.localState != "delete_pending") dao.dropMessage(op.ownerId, op.messageId) }
            if (op.kind == "upload_voice") clearVoiceFiles(op)
        }
    }

    private suspend fun dbFinish(op: OutboxRow, write: suspend (MessageRow?) -> Unit) = runtime.db.withTransaction {
        if (dao.operation(op.opId) != null) {
            write(dao.message(op.ownerId, op.messageId))
            dao.dropOperation(op.opId)
        }
    }

    /**
     * Drops the raw, unencrypted recording once the service has the capsule. The encrypted copy
     * stays on the phone on purpose: it is what plays the capsule offline, and it is the only copy
     * left if the service ever stops serving the audio. The words are never the thing we delete.
     */
    private suspend fun clearVoiceFiles(op: OutboxRow) = withContext(Dispatchers.IO) {
        op.payloadJson?.let { runtime.safeRecording(JSONObject(it).optString("recording"))?.delete() }
    }

    private suspend fun defer(op: OutboxRow, code: String, retryAfter: Long?): Result {
        val backoff = longArrayOf(30, 60, 120, 300, 900, 3600, 21600, 28800)
        val seconds = maxOf(backoff[op.attempts.coerceIn(0, backoff.lastIndex)], retryAfter?.coerceIn(0, 86400) ?: 0)
        val delay = seconds * 1000
        val retry = op.copy(attempts = (op.attempts.coerceAtMost(Int.MAX_VALUE - 1)) + 1,
            lastError = code, notBefore = System.currentTimeMillis() + delay)
        if (dao.operation(op.opId) != null) {
            dao.put(retry)
            FuturityOutbox.enqueue(applicationContext, retry, delay, append = true)
        }
        return Result.success()
    }
}
