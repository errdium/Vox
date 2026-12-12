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

@Database(
    entities = [
        ConversationEntity::class,
        ChatMessageEntity::class,
        CachedModelEntity::class,
        CustomProviderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class VoxDatabase : RoomDatabase() {
    abstract fun conversationDao(): ConversationDao
    abstract fun cachedModelDao(): CachedModelDao
    abstract fun customProviderDao(): CustomProviderDao

    companion object {
        @Volatile
        private var INSTANCE: VoxDatabase? = null

        fun getInstance(context: Context): VoxDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    VoxDatabase::class.java,
                    "vox_app.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
