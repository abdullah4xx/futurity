package com.example.data.remote

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import java.io.File

@Entity(tableName = "messages")
internal data class MessageRow(
    @PrimaryKey val id: String,
    val ownerId: String,
    val type: String,
    val status: String,
    val localState: String,
    val deliveryAt: Long,
    val deliveredAt: Long?,
    val createdAt: Long,
    val updatedAt: Long,
    val rev: Int,
    val ciphertextB64: String? = null,
    val voiceEncPath: String? = null,
    val voiceBytes: Int? = null,
    val durationMs: Int? = null,
    val draftTitle: String? = null,
    val draftBody: String? = null,
    val repoPath: String? = null,
)

@Entity(tableName = "outbox")
internal data class OutboxRow(
    @PrimaryKey val opId: String,
    val kind: String,
    val messageId: String,
    val ownerId: String,
    val payloadJson: String?,
    val attempts: Int,
    val lastError: String?,
    val createdAt: Long,
    val notBefore: Long = 0,
)

@Dao
internal interface FuturityDao {
    @Query("SELECT * FROM messages WHERE ownerId = :owner AND status != 'deleted' AND localState != 'delete_pending' ORDER BY deliveryAt, id")
    fun observeMessages(owner: String): Flow<List<MessageRow>>

    @Query("SELECT * FROM messages WHERE ownerId = :owner AND status != 'deleted' AND localState != 'delete_pending' ORDER BY deliveryAt, id")
    suspend fun visibleMessages(owner: String): List<MessageRow>

    @Query("SELECT * FROM messages WHERE ownerId = :owner AND status = :status AND localState != 'delete_pending' ORDER BY deliveryAt, id")
    suspend fun byStatus(owner: String, status: String): List<MessageRow>

    @Query("SELECT * FROM messages WHERE ownerId = :owner AND updatedAt > :since ORDER BY updatedAt, id")
    suspend fun updateSince(owner: String, since: Long): List<MessageRow>

    @Query("SELECT * FROM messages WHERE id = :id AND ownerId = :owner")
    suspend fun message(owner: String, id: String): MessageRow?

    @Query("SELECT * FROM messages WHERE ownerId = :owner AND localState = 'delete_pending'")
    suspend fun pendingDeletes(owner: String): List<MessageRow>

    @Query("SELECT * FROM messages WHERE ownerId = :owner AND localState IN ('queued', 'failed') AND status != 'draft'")
    suspend fun unsyncedMessages(owner: String): List<MessageRow>

    @Query("SELECT COUNT(*) FROM messages WHERE ownerId = :owner AND localState IN ('queued', 'failed') AND status != 'draft'")
    fun observePendingSyncCount(owner: String): Flow<Int>

    @Upsert suspend fun put(message: MessageRow)
    @Upsert suspend fun put(operation: OutboxRow)

    @Query("SELECT * FROM outbox WHERE ownerId = :owner ORDER BY createdAt, opId")
    suspend fun outbox(owner: String): List<OutboxRow>

    @Query("SELECT * FROM outbox WHERE opId = :id")
    suspend fun operation(id: String): OutboxRow?

    @Query("DELETE FROM outbox WHERE opId = :id") suspend fun dropOperation(id: String)
    @Query("DELETE FROM messages WHERE ownerId = :owner AND id = :id") suspend fun dropMessage(owner: String, id: String)
    @Query("DELETE FROM messages WHERE ownerId = :owner") suspend fun dropMessages(owner: String)
    @Query("DELETE FROM outbox WHERE ownerId = :owner") suspend fun dropOperations(owner: String)
}

@Database(entities = [MessageRow::class, OutboxRow::class], version = 1, exportSchema = false)
internal abstract class FuturityDatabase : RoomDatabase() {
    abstract fun rows(): FuturityDao

    companion object {
        @Volatile private var instance: FuturityDatabase? = null
        fun open(context: Context): FuturityDatabase = instance ?: synchronized(this) {
            instance ?: Room.databaseBuilder(context.applicationContext, FuturityDatabase::class.java,
                File(context.noBackupFilesDir, "futurity-room.db").absolutePath).build().also { instance = it }
        }
    }
}
