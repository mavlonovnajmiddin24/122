package com.example.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import android.content.Context
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "cached_workshops")
data class CachedWorkshopEntity(
    @PrimaryKey val id: String,
    val workshopCode: String,
    val ownerId: String,
    val name: String,
    val region: String,
    val address: String,
    val phone: String,
    val latitude: Double,
    val longitude: Double,
    val servicesCsv: String,
    val mechanicsCsv: String,
    val description: String,
    val available24h: Boolean,
    val verifiedDoc: Boolean,
    val docNumber: String,
    val docAuthority: String,
    val docHash: String,
    val docUri: String,
    val averageRating: Double,
    val ratingSum: Long,
    val reviewCount: Long,
    val published: Boolean,
    val syncedToCloud: Boolean,
    val updatedAtMillis: Long
)

@Entity(tableName = "cached_vehicles")
data class CachedVehicleEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val make: String,
    val model: String,
    val year: Int,
    val fuelType: String,
    val color: String,
    val encryptedPlate: String,
    val encryptedVin: String,
    val encryptedNote: String,
    val encryptionAlgo: String = "AES-256-GCM",
    val syncedToCloud: Boolean = false,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "cached_chat_messages")
data class CachedChatMessageEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val workshopId: String,
    val workshopName: String,
    val senderRole: String,
    val senderName: String,
    val text: String,
    val attachedCoords: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "cached_complaints")
data class CachedComplaintEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val categoryIndex: Int,
    val categoryCode: String,
    val workshopCode: String,
    val workshopName: String,
    val contractCode: String,
    val urgency: String,
    val details: String,
    val status: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "cached_contracts")
data class CachedContractEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val contractCode: String,
    val workshopId: String,
    val workshopCode: String,
    val workshopName: String,
    val mechanicName: String,
    val vehicleSummary: String,
    val issueSummary: String,
    val agreedFeeUzs: Long,
    val signatureHash: String,
    val status: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

@Entity(tableName = "cached_reviews")
data class CachedReviewEntity(
    @PrimaryKey val id: String,
    val workshopId: String,
    val userId: String,
    val authorName: String,
    val rating: Int,
    val comment: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

@Dao
interface UstaTopDao {
    @Query("SELECT * FROM cached_workshops WHERE published = 1 ORDER BY averageRating DESC")
    fun observeWorkshops(): Flow<List<CachedWorkshopEntity>>

    @Query("SELECT * FROM cached_workshops WHERE syncedToCloud = 0")
    suspend fun getUnsyncedWorkshops(): List<CachedWorkshopEntity>

    @Query("SELECT COUNT(*) FROM cached_workshops")
    suspend fun countWorkshops(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkshops(items: List<CachedWorkshopEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWorkshop(item: CachedWorkshopEntity)

    @Query("SELECT * FROM cached_vehicles WHERE userId = :userId ORDER BY updatedAtMillis DESC")
    fun observeVehicles(userId: String): Flow<List<CachedVehicleEntity>>

    @Query("SELECT * FROM cached_vehicles WHERE userId = :userId AND syncedToCloud = 0")
    suspend fun getUnsyncedVehicles(userId: String): List<CachedVehicleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicles(items: List<CachedVehicleEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertVehicle(item: CachedVehicleEntity)

    @Query("DELETE FROM cached_vehicles WHERE id = :id")
    suspend fun deleteVehicleById(id: String)

    @Query("SELECT * FROM cached_chat_messages WHERE userId = :userId AND workshopId = :workshopId ORDER BY createdAtMillis ASC")
    fun observeMessages(userId: String, workshopId: String): Flow<List<CachedChatMessageEntity>>

    @Query("SELECT * FROM cached_chat_messages WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeAllUserMessages(userId: String): Flow<List<CachedChatMessageEntity>>

    @Query("SELECT * FROM cached_chat_messages WHERE userId = :userId AND syncedToCloud = 0")
    suspend fun getUnsyncedMessages(userId: String): List<CachedChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessages(items: List<CachedChatMessageEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMessage(item: CachedChatMessageEntity)

    @Query("SELECT * FROM cached_complaints WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeComplaints(userId: String): Flow<List<CachedComplaintEntity>>

    @Query("SELECT * FROM cached_complaints WHERE userId = :userId AND syncedToCloud = 0")
    suspend fun getUnsyncedComplaints(userId: String): List<CachedComplaintEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComplaints(items: List<CachedComplaintEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertComplaint(item: CachedComplaintEntity)

    @Query("SELECT * FROM cached_contracts WHERE userId = :userId ORDER BY createdAtMillis DESC")
    fun observeContracts(userId: String): Flow<List<CachedContractEntity>>

    @Query("SELECT * FROM cached_contracts WHERE userId = :userId AND syncedToCloud = 0")
    suspend fun getUnsyncedContracts(userId: String): List<CachedContractEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContracts(items: List<CachedContractEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertContract(item: CachedContractEntity)

    @Query("SELECT * FROM cached_reviews WHERE workshopId = :workshopId ORDER BY createdAtMillis DESC")
    fun observeReviews(workshopId: String): Flow<List<CachedReviewEntity>>

    @Query("SELECT * FROM cached_reviews WHERE userId = :userId AND syncedToCloud = 0")
    suspend fun getUnsyncedReviews(userId: String): List<CachedReviewEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReviews(items: List<CachedReviewEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertReview(item: CachedReviewEntity)
}

@Database(
    entities = [
        CachedWorkshopEntity::class,
        CachedVehicleEntity::class,
        CachedChatMessageEntity::class,
        CachedComplaintEntity::class,
        CachedContractEntity::class,
        CachedReviewEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class UstaTopDatabase : RoomDatabase() {
    abstract fun dao(): UstaTopDao

    companion object {
        @Volatile
        private var INSTANCE: UstaTopDatabase? = null

        fun getInstance(context: Context): UstaTopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    UstaTopDatabase::class.java,
                    "ustatop_offline_cache.db"
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
