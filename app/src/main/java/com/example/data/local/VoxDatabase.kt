package com.example.data.local

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val updatedAt: Long
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val conversationId: String,
    val role: String,
    val content: String,
    val modelId: String?,
    val providerId: String?,
    val createdAt: Long
)

@Entity(tableName = "cached_models")
data class CachedModelEntity(
    @PrimaryKey val compositeKey: String, // "$providerId::$modelId"
    val providerId: String,
    val modelId: String,
    val name: String,
    val providerName: String,
    val description: String?,
    val contextLength: Int?,
    val maxOutputTokens: Int?,
    val promptPriceUsd: String?,
    val completionPriceUsd: String?,
    val inputModalitiesCsv: String,
    val outputModalitiesCsv: String,
    val supportedParamsCsv: String,
    val isManualEntry: Boolean,
    val cachedAt: Long
)

@Entity(tableName = "custom_providers")
data class CustomProviderEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val baseUrl: String,
    val protocol: String,
    val customHeadersJson: String,
    val createdAt: Long
)

@Entity(tableName = "smart_prompts")
data class SmartPromptEntity(
    @PrimaryKey val id: String,
    val actionKey: String,
    val title: String,
    val promptText: String,
    val defaultPromptText: String,
    val isBuiltIn: Boolean,
    val sortOrder: Int,
    val updatedAt: Long
)

@Entity(tableName = "agent_reminders")
data class AgentReminderEntity(
    @PrimaryKey val id: String,
    val requestCode: Int,
    val title: String,
    val triggerAtMillis: Long,
    val status: String,
    val createdAt: Long
)

@Dao
interface ConversationDao {
    @Query("SELECT * FROM conversations ORDER BY updatedAt DESC")
    fun observeConversations(): Flow<List<ConversationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertConversation(entity: ConversationEntity)

    @Query("DELETE FROM conversations WHERE id = :id")
    suspend fun deleteConversation(id: String)

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    fun observeMessages(conversationId: String): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY createdAt ASC")
    suspend fun getMessagesForConversation(conversationId: String): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(entity: ChatMessageEntity)

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: String)

    @Query("DELETE FROM chat_messages WHERE id = :messageId")
    suspend fun deleteMessageById(messageId: String)

    @Query("DELETE FROM chat_messages WHERE conversationId = :conversationId AND createdAt > :afterTimestamp")
    suspend fun deleteMessagesAfter(conversationId: String, afterTimestamp: Long)
}

@Dao
interface CachedModelDao {
    @Query("SELECT * FROM cached_models WHERE providerId = :providerId ORDER BY isManualEntry DESC, name ASC")
    fun observeModelsForProvider(providerId: String): Flow<List<CachedModelEntity>>

    @Query("SELECT * FROM cached_models WHERE providerId = :providerId ORDER BY isManualEntry DESC, name ASC")
    suspend fun getModelsForProvider(providerId: String): List<CachedModelEntity>

    @Query("DELETE FROM cached_models WHERE providerId = :providerId AND isManualEntry = 0")
    suspend fun clearFetchedModelsForProvider(providerId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(models: List<CachedModelEntity>)
}

@Dao
interface CustomProviderDao {
    @Query("SELECT * FROM custom_providers ORDER BY createdAt ASC")
    fun observeCustomProviders(): Flow<List<CustomProviderEntity>>

    @Query("SELECT * FROM custom_providers ORDER BY createdAt ASC")
    suspend fun getCustomProviders(): List<CustomProviderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(provider: CustomProviderEntity)

    @Query("DELETE FROM custom_providers WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SmartPromptDao {
    @Query("SELECT * FROM smart_prompts ORDER BY sortOrder ASC, updatedAt ASC")
    fun observeAll(): Flow<List<SmartPromptEntity>>

    @Query("SELECT * FROM smart_prompts ORDER BY sortOrder ASC, updatedAt ASC")
    suspend fun getAll(): List<SmartPromptEntity>

    @Query("SELECT * FROM smart_prompts WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SmartPromptEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(prompts: List<SmartPromptEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(prompt: SmartPromptEntity)

    @Query("DELETE FROM smart_prompts WHERE id = :id AND isBuiltIn = 0")
    suspend fun deleteCustom(id: String)
}

@Dao
interface AgentReminderDao {
    @Query("SELECT * FROM agent_reminders ORDER BY triggerAtMillis ASC")
    fun observeAll(): Flow<List<AgentReminderEntity>>

    @Query("SELECT * FROM agent_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): AgentReminderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: AgentReminderEntity)

    @Query("UPDATE agent_reminders SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)

    @Query("DELETE FROM agent_reminders WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        CachedModelEntity::class,
        CustomProviderEntity::class,
        SmartPromptEntity::class,
        AgentReminderEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class VoxDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun cachedModelDao(): CachedModelDao
    abstract fun customProviderDao(): CustomProviderDao
    abstract fun smartPromptDao(): SmartPromptDao
    abstract fun agentReminderDao(): AgentReminderDao

    companion object {
        @Volatile
        private var INSTANCE: VoxDatabase? = null

        @Volatile
        private var instanceAppIdentity: Int = 0

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS smart_prompts (
                        id TEXT NOT NULL PRIMARY KEY,
                        actionKey TEXT NOT NULL,
                        title TEXT NOT NULL,
                        promptText TEXT NOT NULL,
                        defaultPromptText TEXT NOT NULL,
                        isBuiltIn INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL,
                        updatedAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS agent_reminders (
                        id TEXT NOT NULL PRIMARY KEY,
                        requestCode INTEGER NOT NULL,
                        title TEXT NOT NULL,
                        triggerAtMillis INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun getInstance(context: Context): VoxDatabase {
            val appCtx = context.applicationContext ?: context
            val identity = System.identityHashCode(appCtx)
            val existing = INSTANCE
            if (existing != null && instanceAppIdentity == identity) {
                return existing
            }
            return synchronized(this) {
                val current = INSTANCE
                if (current != null && instanceAppIdentity == identity) {
                    current
                } else {
                    Room.databaseBuilder(
                        appCtx,
                        VoxDatabase::class.java,
                        "vox_app.db"
                    )
                        .addMigrations(MIGRATION_1_2)
                        .build()
                        .also {
                            INSTANCE = it
                            instanceAppIdentity = identity
                        }
                }
            }
        }
    }
}
