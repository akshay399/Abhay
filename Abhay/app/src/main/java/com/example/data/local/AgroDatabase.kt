package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.LeafScan
import com.example.data.model.SeverityLevel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray

private val Context.agroDataStore by preferencesDataStore(name = "agro_vision_prefs")

class LanguagePreferences(private val context: Context) {
    private val langKey = stringPreferencesKey("app_language_code")

    val languageFlow: Flow<AppLanguage> = context.agroDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[langKey])
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.agroDataStore.edit { prefs ->
            prefs[langKey] = language.code
        }
    }
}

@Entity(tableName = "leaf_scans")
data class LeafScanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val imagePath: String,
    val languageCode: String,
    val cropName: String,
    val diseaseName: String,
    val isHealthy: Boolean,
    val severity: String,
    val confidencePercent: Int,
    val qaSummary: String,
    val symptomsJson: String,
    val causesJson: String,
    val treatmentJson: String,
    val homeRemediesJson: String,
    val preventionJson: String
) {
    fun toDomain(): LeafScan = LeafScan(
        id = id,
        timestamp = timestamp,
        imagePath = imagePath,
        languageCode = languageCode,
        cropName = cropName,
        diseaseName = diseaseName,
        isHealthy = isHealthy,
        severity = SeverityLevel.fromRaw(severity),
        confidencePercent = confidencePercent,
        qaSummary = qaSummary,
        symptoms = jsonToList(symptomsJson),
        causes = jsonToList(causesJson),
        recommendedTreatment = jsonToList(treatmentJson),
        homeRemedies = jsonToList(homeRemediesJson),
        preventionTips = jsonToList(preventionJson)
    )

    companion object {
        fun fromDomain(scan: LeafScan): LeafScanEntity = LeafScanEntity(
            id = scan.id,
            timestamp = scan.timestamp,
            imagePath = scan.imagePath,
            languageCode = scan.languageCode,
            cropName = scan.cropName,
            diseaseName = scan.diseaseName,
            isHealthy = scan.isHealthy,
            severity = scan.severity.name,
            confidencePercent = scan.confidencePercent,
            qaSummary = scan.qaSummary,
            symptomsJson = listToJson(scan.symptoms),
            causesJson = listToJson(scan.causes),
            treatmentJson = listToJson(scan.recommendedTreatment),
            homeRemediesJson = listToJson(scan.homeRemedies),
            preventionJson = listToJson(scan.preventionTips)
        )

        private fun listToJson(items: List<String>): String = JSONArray(items).toString()

        private fun jsonToList(raw: String): List<String> {
            return try {
                val arr = JSONArray(raw)
                (0 until arr.length()).map { arr.optString(it) }.filter { it.isNotBlank() }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val isUser: Boolean,
    val languageCode: String,
    val topic: String,
    val text: String
) {
    fun toDomain(): ChatMessage = ChatMessage(
        id = id,
        timestamp = timestamp,
        isUser = isUser,
        languageCode = languageCode,
        topic = topic,
        text = text
    )

    companion object {
        fun fromDomain(msg: ChatMessage): ChatMessageEntity = ChatMessageEntity(
            id = msg.id,
            timestamp = msg.timestamp,
            isUser = msg.isUser,
            languageCode = msg.languageCode,
            topic = msg.topic,
            text = msg.text
        )
    }
}

@Dao
interface LeafScanDao {
    @Query("SELECT * FROM leaf_scans ORDER BY timestamp DESC")
    fun observeAll(): Flow<List<LeafScanEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: LeafScanEntity): Long

    @Query("DELETE FROM leaf_scans WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface ChatMessageDao {
    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC")
    fun observeAll(): Flow<List<ChatMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: ChatMessageEntity): Long

    @Query("DELETE FROM chat_messages")
    suspend fun clearAll()
}

@Database(
    entities = [LeafScanEntity::class, ChatMessageEntity::class],
    version = 1,
    exportSchema = false
)
abstract class AgroDatabase : RoomDatabase() {
    abstract fun leafScanDao(): LeafScanDao
    abstract fun chatMessageDao(): ChatMessageDao

    companion object {
        @Volatile
        private var instance: AgroDatabase? = null

        fun getInstance(context: Context): AgroDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AgroDatabase::class.java,
                    "agro_vision.db"
                ).build().also { instance = it }
            }
    }
}

class LocalAgroRepository(
    private val leafScanDao: LeafScanDao,
    private val chatMessageDao: ChatMessageDao
) {
    val allScans: Flow<List<LeafScan>> = leafScanDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    val allMessages: Flow<List<ChatMessage>> = chatMessageDao.observeAll().map { list ->
        list.map { it.toDomain() }
    }

    suspend fun saveScan(scan: LeafScan): Long =
        leafScanDao.insert(LeafScanEntity.fromDomain(scan))

    suspend fun deleteScan(id: Long) = leafScanDao.deleteById(id)

    suspend fun saveMessage(message: ChatMessage): Long =
        chatMessageDao.insert(ChatMessageEntity.fromDomain(message))

    suspend fun clearChat() = chatMessageDao.clearAll()
}
