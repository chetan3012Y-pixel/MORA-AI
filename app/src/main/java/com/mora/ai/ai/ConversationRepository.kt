package com.mora.ai.ai

import android.content.Context
import android.util.Log

/**
 * ConversationRepository.kt
 * ═══════════════════════════════════════════════════════════════════════
 * Manages persistent conversation storage.
 *
 * CURRENT IMPLEMENTATION: In-memory with SharedPreferences for last session.
 *
 * ── UPGRADE PATH TO ROOM DATABASE ──────────────────────────────────
 *
 * STEP 1: Add Room to build.gradle.kts:
 *   val roomVersion = "2.6.1"
 *   implementation("androidx.room:room-runtime:$roomVersion")
 *   implementation("androidx.room:room-ktx:$roomVersion")
 *   ksp("androidx.room:room-compiler:$roomVersion")  // add ksp plugin too
 *
 * STEP 2: Define the Entity:
 *   @Entity(tableName = "messages")
 *   data class MessageEntity(
 *       @PrimaryKey val id: String,
 *       val role: String,       // "user" | "assistant"
 *       val content: String,
 *       val timestamp: Long,
 *       val sessionId: String   // groups messages by conversation
 *   )
 *
 * STEP 3: Define the DAO:
 *   @Dao interface MessageDao {
 *       @Query("SELECT * FROM messages WHERE sessionId = :sid ORDER BY timestamp ASC")
 *       fun getSession(sid: String): Flow<List<MessageEntity>>
 *
 *       @Insert suspend fun insert(msg: MessageEntity)
 *
 *       @Query("DELETE FROM messages WHERE sessionId = :sid")
 *       suspend fun clearSession(sid: String)
 *   }
 *
 * STEP 4: Define the Database:
 *   @Database(entities = [MessageEntity::class], version = 1)
 *   abstract class MoraDatabase : RoomDatabase() {
 *       abstract fun messageDao(): MessageDao
 *
 *       companion object {
 *           @Volatile private var INSTANCE: MoraDatabase? = null
 *           fun getInstance(ctx: Context) = INSTANCE ?: synchronized(this) {
 *               Room.databaseBuilder(ctx, MoraDatabase::class.java, "mora.db").build()
 *                   .also { INSTANCE = it }
 *           }
 *       }
 *   }
 *
 * STEP 5: Inject into AIRepository and ViewModel.
 * ═══════════════════════════════════════════════════════════════════════
 */
class ConversationRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /**
     * Saves the last assistant message for display after app restart.
     * Full persistence requires Room (see upgrade path above).
     */
    fun saveLastResponse(response: String) {
        prefs.edit().putString(KEY_LAST_RESPONSE, response).apply()
        Log.d(TAG, "Saved last response (${response.length} chars)")
    }

    /**
     * Retrieves the last assistant message for greeting on app restart.
     */
    fun getLastResponse(): String? {
        return prefs.getString(KEY_LAST_RESPONSE, null)
    }

    /**
     * Clears all saved conversation data.
     */
    fun clearAll() {
        prefs.edit().clear().apply()
        Log.d(TAG, "Conversation data cleared")
    }

    companion object {
        private const val TAG          = "MoraConversation"
        private const val PREFS_NAME   = "mora_conversation"
        private const val KEY_LAST_RESPONSE = "last_response"
    }
}
