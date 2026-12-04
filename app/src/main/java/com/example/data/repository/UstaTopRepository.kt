package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.local.CachedChatMessageEntity
import com.example.data.local.CachedComplaintEntity
import com.example.data.local.CachedContractEntity
import com.example.data.local.CachedReviewEntity
import com.example.data.local.CachedVehicleEntity
import com.example.data.local.CachedWorkshopEntity
import com.example.data.local.UstaTopDao
import com.example.data.local.UstaTopDatabase
import com.example.data.model.ChatMessageDto
import com.example.data.model.ChatMessageItem
import com.example.data.model.ComplaintBoxType
import com.example.data.model.ComplaintDto
import com.example.data.model.ComplaintItem
import com.example.data.model.ContractDto
import com.example.data.model.ContractItem
import com.example.data.model.ReviewDto
import com.example.data.model.ReviewItem
import com.example.data.model.UserProfileDto
import com.example.data.model.VehicleDto
import com.example.data.model.VehicleItem
import com.example.data.model.WorkshopDto
import com.example.data.model.WorkshopItem
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.example.security.CryptoManager
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Offline-first syncing repository bridging Room SQLite local cache and
 * named Firebase Firestore database (`R.string.firestore_database_id`).
 */
class UstaTopRepository(
    private val db: FirebaseFirestore,
    private val dao: UstaTopDao,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ).also { instance ->
            try {
                instance.firestoreSettings = firestoreSettings {
                    setLocalCacheSettings(PersistentCacheSettings.newBuilder().build())
                }
            } catch (_: Exception) {
                // Settings already applied on existing Firestore instance
            }
        },
        dao = UstaTopDatabase.getInstance(context).dao()
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Davom etish uchun Google hisobingiz bilan kiring.")
    }

    suspend fun ensureOfflineSeeded() {
        if (dao.countWorkshops() == 0) {
            dao.upsertWorkshops(OfflineWorkshopSeed.initialWorkshops())
        }
    }

    // --- LOCAL OFFLINE-FIRST OBSERVERS ---

    fun observeCachedWorkshops(): Flow<List<WorkshopItem>> =
        dao.observeWorkshops().map { list -> list.map { it.toDomain() } }

    fun observeCachedVehicles(userId: String): Flow<List<VehicleItem>> =
        dao.observeVehicles(userId).map { list -> list.map { it.toDomain() } }

    fun observeCachedContracts(userId: String): Flow<List<ContractItem>> =
        dao.observeContracts(userId).map { list -> list.map { it.toDomain() } }

    fun observeCachedComplaints(userId: String): Flow<List<ComplaintItem>> =
        dao.observeComplaints(userId).map { list -> list.map { it.toDomain() } }

    fun observeCachedMessages(userId: String, workshopId: String): Flow<List<ChatMessageItem>> =
        dao.observeMessages(userId, workshopId).map { list -> list.map { it.toDomain() } }

    fun observeAllCachedMessages(userId: String): Flow<List<ChatMessageItem>> =
        dao.observeAllUserMessages(userId).map { list -> list.map { it.toDomain() } }

    fun observeCachedReviews(workshopId: String): Flow<List<ReviewItem>> =
        dao.observeReviews(workshopId).map { list -> list.map { it.toDomain() } }

    // --- LIVE CLOUD LISTENERS (MIRRORED INTO ROOM CACHE) ---

    fun observeCloudUserProfile(userId: String): Flow<UserProfileDto?> {
        val path = "users/$userId"
        return db.collection("users").document(userId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                }
                emit(null)
            }
    }

    fun observeCloudWorkshopsAndCache(userId: String): Flow<Unit> {
        val path = "workshops"
        return db.collection("workshops")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snapshot ->
                val dtos = snapshot.toObjects(
                    WorkshopDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (dtos.isNotEmpty()) {
                    dao.upsertWorkshops(dtos.map { it.toCachedEntity() })
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
            }
    }

    fun observeCloudUserSubcollectionsAndCache(userId: String): Flow<Unit> {
        val vehiclesPath = "users/$userId/vehicles"
        return db.collection("users").document(userId).collection("vehicles")
            .snapshots()
            .map { snapshot ->
                val dtos = snapshot.toObjects(
                    VehicleDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (dtos.isNotEmpty()) {
                    dao.upsertVehicles(dtos.map { it.toCachedEntity() })
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, vehiclesPath)
                }
            }
    }

    fun observeCloudContractsAndCache(userId: String): Flow<Unit> {
        val path = "users/$userId/contracts"
        return db.collection("users").document(userId).collection("contracts")
            .snapshots()
            .map { snapshot ->
                val dtos = snapshot.toObjects(
                    ContractDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (dtos.isNotEmpty()) {
                    dao.upsertContracts(dtos.map { it.toCachedEntity() })
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
            }
    }

    fun observeCloudComplaintsAndCache(userId: String): Flow<Unit> {
        val path = "users/$userId/complaints"
        return db.collection("users").document(userId).collection("complaints")
            .snapshots()
            .map { snapshot ->
                val dtos = snapshot.toObjects(
                    ComplaintDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (dtos.isNotEmpty()) {
                    dao.upsertComplaints(dtos.map { it.toCachedEntity() })
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
            }
    }

    fun observeCloudChatsAndCache(userId: String): Flow<Unit> {
        val path = "users/$userId/chat_messages"
        return db.collection("users").document(userId).collection("chat_messages")
            .snapshots()
            .map { snapshot ->
                val dtos = snapshot.toObjects(
                    ChatMessageDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (dtos.isNotEmpty()) {
                    dao.upsertMessages(dtos.map { it.toCachedEntity() })
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
            }
    }

    fun observeCloudReviewsAndCache(userId: String, workshopId: String): Flow<Unit> {
        val path = "workshops/$workshopId/reviews"
        return db.collection("workshops").document(workshopId).collection("reviews")
            .whereEqualTo("published", true)
            .snapshots()
            .map { snapshot ->
                val dtos = snapshot.toObjects(
                    ReviewDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (dtos.isNotEmpty()) {
                    dao.upsertReviews(dtos.map { it.toCachedEntity() })
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
            }
    }

    // --- USER PROFILE (GOOGLE + ENCRYPTED PHONE NUMBER) ---

    suspend fun upsertUserProfile(
        displayName: String,
        email: String?,
        rawPhone: String?,
        role: String = "driver"
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = displayName.trim().ifBlank { "UstaTop Foydalanuvchi" }.take(100)
            val safeRole = if (role == "workshop_owner") "workshop_owner" else "driver"
            val cleanPhone = rawPhone?.trim().orEmpty()
            val encryptedPhone = if (cleanPhone.isNotBlank()) CryptoManager.encrypt(cleanPhone) else null
            val phoneMasked = if (cleanPhone.isNotBlank()) CryptoManager.maskSensitive(cleanPhone) else null

            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                val updatePayload = mutableMapOf<String, Any>(
                    "displayName" to cleanName,
                    "role" to safeRole,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!email.isNullOrBlank()) updatePayload["email"] = email.trim().take(150)
                if (encryptedPhone != null) updatePayload["encryptedPhone"] = encryptedPhone
                if (phoneMasked != null) updatePayload["phoneMasked"] = phoneMasked
                docRef.update(updatePayload).await()
            } else {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to cleanName,
                    "email" to email?.trim()?.take(150),
                    "encryptedPhone" to encryptedPhone,
                    "phoneMasked" to phoneMasked,
                    "role" to safeRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(createPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- ENCRYPTED VEHICLE GARAGE (AES-256-GCM) ---

    suspend fun saveEncryptedVehicle(
        make: String,
        model: String,
        year: Int,
        fuelType: String,
        color: String,
        plainPlate: String,
        plainVin: String,
        plainNote: String,
        isOnline: Boolean
    ): Result<VehicleItem> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanMake = make.trim().take(60)
        val cleanModel = model.trim().take(60)
        val safeYear = year.coerceIn(1950, 2035)
        val cleanFuel = fuelType.trim().ifBlank { "Benzin" }.take(30)
        val cleanColor = color.trim().ifBlank { "Oq" }.take(40)
        if (cleanMake.isBlank() || cleanModel.isBlank() || plainPlate.trim().isBlank()) {
            return Result.failure(IllegalArgumentException("Marka, model va davlat raqami kiritilishi shart."))
        }

        val encPlate = CryptoManager.encrypt(plainPlate.trim().uppercase()).take(400)
        val encVin = CryptoManager.encrypt(plainVin.trim().uppercase()).take(400)
        val encNote = CryptoManager.encrypt(plainNote.trim()).take(600)

        val vehicleId = "veh_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val entity = CachedVehicleEntity(
            id = vehicleId,
            userId = uid,
            make = cleanMake,
            model = cleanModel,
            year = safeYear,
            fuelType = cleanFuel,
            color = cleanColor,
            encryptedPlate = encPlate,
            encryptedVin = encVin,
            encryptedNote = encNote,
            encryptionAlgo = "AES-256-GCM",
            syncedToCloud = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertVehicle(entity)

        if (isOnline) {
            val cloudResult = pushVehicleToCloud(entity)
            if (cloudResult.isSuccess) {
                dao.upsertVehicle(entity.copy(syncedToCloud = true))
                return Result.success(entity.copy(syncedToCloud = true).toDomain())
            }
        }
        return Result.success(entity.toDomain())
    }

    private suspend fun pushVehicleToCloud(entity: CachedVehicleEntity): Result<Unit> {
        val path = "users/${entity.userId}/vehicles/${entity.id}"
        return try {
            val payload = mapOf(
                "userId" to entity.userId,
                "make" to entity.make,
                "model" to entity.model,
                "year" to entity.year,
                "fuelType" to entity.fuelType,
                "color" to entity.color,
                "encryptedPlate" to entity.encryptedPlate,
                "encryptedVin" to entity.encryptedVin,
                "encryptedNote" to entity.encryptedNote,
                "encryptionAlgo" to "AES-256-GCM",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(entity.userId)
                .collection("vehicles").document(entity.id)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteVehicle(vehicleId: String): Result<Unit> {
        var docPath = "users/unknown/vehicles/$vehicleId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/vehicles/$vehicleId"
            dao.deleteVehicleById(vehicleId)
            db.collection("users").document(uid)
                .collection("vehicles").document(vehicleId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- WORKSHOP REGISTRATION & UPDATE (VERIFIED DOC + MECHANICS + UNIQUE ID) ---

    suspend fun registerOrUpdateWorkshop(
        existingWorkshop: WorkshopItem?,
        name: String,
        region: String,
        address: String,
        phone: String,
        latitude: Double,
        longitude: Double,
        services: List<String>,
        mechanics: List<String>,
        description: String,
        available24h: Boolean,
        docNumber: String,
        docAuthority: String,
        docUri: String,
        isOnline: Boolean
    ): Result<WorkshopItem> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanName = name.trim().take(120)
        val cleanRegion = region.trim().take(80)
        val cleanAddress = address.trim().take(200)
        val cleanPhone = phone.trim().take(30)
        val cleanDocNum = docNumber.trim().take(80)
        val cleanDocAuth = docAuthority.trim().take(120)
        val cleanDesc = description.trim().take(600)
        val cleanServices = services.map { it.trim() }.filter { it.isNotBlank() }.take(15)
        val cleanMechanics = mechanics.map { it.trim() }.filter { it.isNotBlank() }.take(25)

        if (cleanName.length < 2 || cleanRegion.length < 2 || cleanAddress.length < 3) {
            return Result.failure(IllegalArgumentException("Ustaxona nomi, hudud va manzilni to'liq kiriting."))
        }
        if (cleanPhone.length < 5) {
            return Result.failure(IllegalArgumentException("Aloqa telefon raqamini kiriting."))
        }
        if (cleanDocNum.length < 3 || cleanDocAuth.length < 2) {
            return Result.failure(IllegalArgumentException("Tasdiqlangan hujjat raqami va bergan tashkilot majburiy."))
        }
        if (cleanMechanics.isEmpty()) {
            return Result.failure(IllegalArgumentException("Kamida 1 nafar ustani ro'yxatdan o'tkazing."))
        }

        val isUpdate = existingWorkshop != null && existingWorkshop.ownerId == uid
        val workshopId = if (isUpdate) existingWorkshop!!.id else "ws_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val workshopCode = if (isUpdate) {
            existingWorkshop!!.workshopCode
        } else {
            val suffix = UUID.randomUUID().toString().replace("-", "").take(6).uppercase()
            "UST-UZ-$suffix"
        }
        val docHash = CryptoManager.sha256Hex("$cleanDocNum|$cleanDocAuth|$workshopCode").take(32)

        val entity = CachedWorkshopEntity(
            id = workshopId,
            workshopCode = workshopCode,
            ownerId = uid,
            name = cleanName,
            region = cleanRegion,
            address = cleanAddress,
            phone = cleanPhone,
            latitude = latitude.coerceIn(-90.0, 90.0),
            longitude = longitude.coerceIn(-180.0, 180.0),
            servicesCsv = cleanServices.joinToString("|"),
            mechanicsCsv = cleanMechanics.joinToString("|"),
            description = cleanDesc,
            available24h = available24h,
            verifiedDoc = true,
            docNumber = cleanDocNum,
            docAuthority = cleanDocAuth,
            docHash = docHash,
            docUri = docUri,
            averageRating = existingWorkshop?.averageRating ?: 5.0,
            ratingSum = existingWorkshop?.ratingSum ?: 0L,
            reviewCount = existingWorkshop?.reviewCount ?: 0L,
            published = true,
            syncedToCloud = false,
            updatedAtMillis = System.currentTimeMillis()
        )
        dao.upsertWorkshop(entity)

        if (isOnline) {
            val result = pushWorkshopToCloud(entity, isUpdate)
            if (result.isSuccess) {
                dao.upsertWorkshop(entity.copy(syncedToCloud = true))
                return Result.success(entity.copy(syncedToCloud = true).toDomain())
            }
        }
        return Result.success(entity.toDomain())
    }

    private suspend fun pushWorkshopToCloud(entity: CachedWorkshopEntity, isUpdate: Boolean): Result<Unit> {
        val path = "workshops/${entity.id}"
        return try {
            val docRef = db.collection("workshops").document(entity.id)
            val exists = if (isUpdate) docRef.get().await().exists() else false
            val servicesList = entity.servicesCsv.split("|").filter { it.isNotBlank() }.take(15)
            val mechanicsList = entity.mechanicsCsv.split("|").filter { it.isNotBlank() }.take(25)

            if (exists) {
                val updateMap = mapOf(
                    "name" to entity.name,
                    "region" to entity.region,
                    "address" to entity.address,
                    "phone" to entity.phone,
                    "latitude" to entity.latitude,
                    "longitude" to entity.longitude,
                    "services" to servicesList,
                    "mechanics" to mechanicsList,
                    "description" to entity.description,
                    "available24h" to entity.available24h,
                    "verifiedDoc" to entity.verifiedDoc,
                    "docNumber" to entity.docNumber,
                    "docAuthority" to entity.docAuthority,
                    "docHash" to entity.docHash,
                    "published" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updateMap).await()
            } else {
                val createMap = mapOf(
                    "workshopCode" to entity.workshopCode,
                    "ownerId" to entity.ownerId,
                    "name" to entity.name,
                    "region" to entity.region,
                    "address" to entity.address,
                    "phone" to entity.phone,
                    "latitude" to entity.latitude,
                    "longitude" to entity.longitude,
                    "services" to servicesList,
                    "mechanics" to mechanicsList,
                    "description" to entity.description,
                    "available24h" to entity.available24h,
                    "verifiedDoc" to entity.verifiedDoc,
                    "docNumber" to entity.docNumber,
                    "docAuthority" to entity.docAuthority,
                    "docHash" to entity.docHash,
                    "averageRating" to entity.averageRating,
                    "ratingSum" to entity.ratingSum,
                    "reviewCount" to entity.reviewCount,
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(createMap).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isUpdate) OperationType.UPDATE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- STRICT TWO-PARTY BINDING CONTRACT & SERVICE HISTORY ---

    suspend fun signBindingContract(
        workshop: WorkshopItem,
        mechanicName: String,
        vehicleSummary: String,
        issueSummary: String,
        agreedFeeUzs: Long,
        signerFullName: String,
        signaturePointsCount: Int,
        isOnline: Boolean
    ): Result<ContractItem> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }

        val cleanIssue = issueSummary.trim().take(500)
        val cleanVehicle = vehicleSummary.trim().ifBlank { "Avtomobil ko'rsatilmagan" }.take(120)
        val cleanMechanic = mechanicName.trim().ifBlank {
            workshop.mechanics.firstOrNull() ?: "Navbatchi Usta"
        }.take(100)
        val safeFee = agreedFeeUzs.coerceIn(0L, 100_000_000L)

        if (cleanIssue.length < 3) {
            return Result.failure(IllegalArgumentException("Muammo tavsifini kamida 3 ta belgi bilan kiriting."))
        }
        if (signaturePointsCount < 4) {
            return Result.failure(IllegalArgumentException("Shartnomani tasdiqlash uchun ekranga imzo cheking."))
        }

        val contractId = "cnt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val contractCode = "SHART-${UUID.randomUUID().toString().replace("-", "").take(6).uppercase()}"
        val sigHash = CryptoManager.sha256Hex(
            "$uid|$contractCode|${workshop.workshopCode}|$signerFullName|$signaturePointsCount|${System.currentTimeMillis()}"
        ).take(40)

        val entity = CachedContractEntity(
            id = contractId,
            userId = uid,
            contractCode = contractCode,
            workshopId = workshop.id,
            workshopCode = workshop.workshopCode,
            workshopName = workshop.name.take(120),
            mechanicName = cleanMechanic,
            vehicleSummary = cleanVehicle,
            issueSummary = cleanIssue,
            agreedFeeUzs = safeFee,
            signatureHash = sigHash,
            status = "SIGNED",
            syncedToCloud = false,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertContract(entity)

        if (isOnline) {
            val result = pushContractAndHistoryToCloud(entity)
            if (result.isSuccess) {
                dao.upsertContract(entity.copy(syncedToCloud = true))
                return Result.success(entity.copy(syncedToCloud = true).toDomain())
            }
        }
        return Result.success(entity.toDomain())
    }

    private suspend fun pushContractAndHistoryToCloud(entity: CachedContractEntity): Result<Unit> {
        val contractPath = "users/${entity.userId}/contracts/${entity.id}"
        return try {
            val contractPayload = mapOf(
                "userId" to entity.userId,
                "contractCode" to entity.contractCode,
                "workshopId" to entity.workshopId,
                "workshopCode" to entity.workshopCode,
                "workshopName" to entity.workshopName,
                "mechanicName" to entity.mechanicName,
                "vehicleSummary" to entity.vehicleSummary,
                "issueSummary" to entity.issueSummary,
                "agreedFeeUzs" to entity.agreedFeeUzs,
                "workshopObligationAccepted" to true,
                "userObligationAccepted" to true,
                "signatureHash" to entity.signatureHash,
                "status" to entity.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val historyPayload = mapOf(
                "userId" to entity.userId,
                "contractCode" to entity.contractCode,
                "workshopId" to entity.workshopId,
                "workshopCode" to entity.workshopCode,
                "workshopName" to entity.workshopName,
                "serviceType" to entity.issueSummary.take(100),
                "vehicleSummary" to entity.vehicleSummary,
                "totalFeeUzs" to entity.agreedFeeUzs,
                "status" to "SIGNED",
                "ratingGiven" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            val contractRef = db.collection("users").document(entity.userId)
                .collection("contracts").document(entity.id)
            val historyRef = db.collection("users").document(entity.userId)
                .collection("service_history").document(entity.id)
            batch.set(contractRef, contractPayload)
            batch.set(historyRef, historyPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, contractPath)
            Result.failure(e)
        }
    }

    suspend fun markContractCompleted(contract: ContractItem, isOnline: Boolean): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val updatedEntity = CachedContractEntity(
            id = contract.id,
            userId = uid,
            contractCode = contract.contractCode,
            workshopId = contract.workshopId,
            workshopCode = contract.workshopCode,
            workshopName = contract.workshopName,
            mechanicName = contract.mechanicName,
            vehicleSummary = contract.vehicleSummary,
            issueSummary = contract.issueSummary,
            agreedFeeUzs = contract.agreedFeeUzs,
            signatureHash = contract.signatureHash,
            status = "COMPLETED",
            syncedToCloud = false,
            createdAtMillis = contract.createdAtMillis
        )
        dao.upsertContract(updatedEntity)

        if (!isOnline) return Result.success(Unit)
        val path = "users/$uid/contracts/${contract.id}"
        return try {
            val batch = db.batch()
            val contractRef = db.collection("users").document(uid)
                .collection("contracts").document(contract.id)
            val historyRef = db.collection("users").document(uid)
                .collection("service_history").document(contract.id)
            batch.update(
                contractRef,
                mapOf("status" to "COMPLETED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.update(
                historyRef,
                mapOf("status" to "COMPLETED", "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().await()
            dao.upsertContract(updatedEntity.copy(syncedToCloud = true))
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- 5-BOX QUICK COMPLAINT TICKETS ---

    suspend fun submitComplaint(
        boxType: ComplaintBoxType,
        workshopCode: String,
        workshopName: String,
        contractCode: String,
        urgency: String,
        details: String,
        isOnline: Boolean
    ): Result<ComplaintItem> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanDetails = details.trim().take(1000)
        if (cleanDetails.length < 5) {
            return Result.failure(IllegalArgumentException("Shikoyat matni kamida 5 ta belgidan iborat bo'lishi kerak."))
        }
        val validUrgency = if (urgency in listOf("LOW", "MEDIUM", "HIGH", "CRITICAL")) urgency else boxType.defaultUrgency
        val complaintId = "cmp_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val entity = CachedComplaintEntity(
            id = complaintId,
            userId = uid,
            categoryIndex = boxType.index,
            categoryCode = boxType.code,
            workshopCode = workshopCode.trim().take(40),
            workshopName = workshopName.trim().take(120),
            contractCode = contractCode.trim().take(40),
            urgency = validUrgency,
            details = cleanDetails,
            status = "SUBMITTED",
            syncedToCloud = false,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertComplaint(entity)

        if (isOnline) {
            val res = pushComplaintToCloud(entity)
            if (res.isSuccess) {
                dao.upsertComplaint(entity.copy(syncedToCloud = true))
                return Result.success(entity.copy(syncedToCloud = true).toDomain())
            }
        }
        return Result.success(entity.toDomain())
    }

    private suspend fun pushComplaintToCloud(entity: CachedComplaintEntity): Result<Unit> {
        val path = "users/${entity.userId}/complaints/${entity.id}"
        return try {
            val payload = mapOf(
                "userId" to entity.userId,
                "categoryIndex" to entity.categoryIndex,
                "categoryCode" to entity.categoryCode,
                "workshopCode" to entity.workshopCode,
                "workshopName" to entity.workshopName,
                "contractCode" to entity.contractCode,
                "urgency" to entity.urgency,
                "details" to entity.details,
                "status" to entity.status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(entity.userId)
                .collection("complaints").document(entity.id)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ONLINE / OFFLINE-QUEUED WORKSHOP CHAT ---

    suspend fun sendChatMessage(
        workshop: WorkshopItem,
        senderName: String,
        text: String,
        attachedCoords: String = "",
        isOnline: Boolean
    ): Result<ChatMessageItem> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val cleanText = text.trim().take(1000)
        if (cleanText.isBlank()) {
            return Result.failure(IllegalArgumentException("Xabar bo'sh bo'lishi mumkin emas."))
        }
        val cleanSender = senderName.trim().ifBlank { "Haydovchi" }.take(100)
        val cleanCoords = attachedCoords.trim().take(80)
        val msgId = "msg_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val userMsg = CachedChatMessageEntity(
            id = msgId,
            userId = uid,
            workshopId = workshop.id,
            workshopName = workshop.name.take(120),
            senderRole = "USER",
            senderName = cleanSender,
            text = cleanText,
            attachedCoords = cleanCoords,
            syncedToCloud = false,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertMessage(userMsg)

        if (isOnline) {
            val pushRes = pushMessageToCloud(userMsg)
            if (pushRes.isSuccess) {
                dao.upsertMessage(userMsg.copy(syncedToCloud = true))
            }
        }

        // Dispatch confirmation receipt acknowledging emergency ticket & phone fallback
        val ackId = "ack_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val ackText = buildString {
            append("${workshop.name} dispetcheri qabul qildi (${workshop.workshopCode}). ")
            if (cleanCoords.isNotBlank()) {
                append("GPS nuqtangiz ($cleanCoords) navbatchi ustaga uzatildi. ")
            }
            append("Tezkor bog'lanish raqami: ${workshop.phone}. ")
            append("Chiqib kelish kafolati uchun qat'iy shartnomani imzolang.")
        }
        val ackMsg = CachedChatMessageEntity(
            id = ackId,
            userId = uid,
            workshopId = workshop.id,
            workshopName = workshop.name.take(120),
            senderRole = "WORKSHOP_DISPATCH",
            senderName = "${workshop.name} · Dispetcher",
            text = ackText.take(1000),
            attachedCoords = "",
            syncedToCloud = false,
            createdAtMillis = System.currentTimeMillis() + 150L
        )
        dao.upsertMessage(ackMsg)
        if (isOnline) {
            val pushAck = pushMessageToCloud(ackMsg)
            if (pushAck.isSuccess) {
                dao.upsertMessage(ackMsg.copy(syncedToCloud = true))
            }
        }
        return Result.success(userMsg.toDomain())
    }

    private suspend fun pushMessageToCloud(entity: CachedChatMessageEntity): Result<Unit> {
        val path = "users/${entity.userId}/chat_messages/${entity.id}"
        return try {
            val payload = mapOf(
                "userId" to entity.userId,
                "workshopId" to entity.workshopId,
                "workshopName" to entity.workshopName,
                "senderRole" to entity.senderRole,
                "senderName" to entity.senderName,
                "text" to entity.text,
                "attachedCoords" to entity.attachedCoords,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(entity.userId)
                .collection("chat_messages").document(entity.id)
                .set(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- RATINGS & REVIEWS ---

    suspend fun submitReview(
        workshop: WorkshopItem,
        authorName: String,
        rating: Int,
        comment: String,
        isOnline: Boolean
    ): Result<ReviewItem> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val safeRating = rating.coerceIn(1, 5)
        val cleanComment = comment.trim().take(600)
        if (cleanComment.length < 2) {
            return Result.failure(IllegalArgumentException("Sharh kamida 2 ta belgidan iborat bo'lishi kerak."))
        }
        val cleanAuthor = authorName.trim().ifBlank { "Haydovchi" }.take(100)
        val reviewId = "rev_${UUID.randomUUID().toString().replace("-", "").take(16)}"

        val entity = CachedReviewEntity(
            id = reviewId,
            workshopId = workshop.id,
            userId = uid,
            authorName = cleanAuthor,
            rating = safeRating,
            comment = cleanComment,
            syncedToCloud = false,
            createdAtMillis = System.currentTimeMillis()
        )
        dao.upsertReview(entity)

        // Immediately reflect updated rating in local Room cache
        val newCount = workshop.reviewCount + 1L
        val newSum = workshop.ratingSum + safeRating.toLong()
        val newAvg = ((newSum.toDouble() / newCount.toDouble()) * 10.0).roundToInt() / 10.0
        dao.upsertWorkshop(
            workshop.toCachedEntity(syncedToCloud = workshop.syncedToCloud).copy(
                ratingSum = newSum,
                reviewCount = newCount,
                averageRating = newAvg,
                updatedAtMillis = System.currentTimeMillis()
            )
        )

        if (isOnline) {
            val res = pushReviewToCloud(entity, workshop, newSum, newCount, newAvg)
            if (res.isSuccess) {
                dao.upsertReview(entity.copy(syncedToCloud = true))
                return Result.success(entity.copy(syncedToCloud = true).toDomain())
            }
        }
        return Result.success(entity.toDomain())
    }

    private suspend fun pushReviewToCloud(
        review: CachedReviewEntity,
        workshop: WorkshopItem,
        newSum: Long,
        newCount: Long,
        newAvg: Double
    ): Result<Unit> {
        val path = "workshops/${review.workshopId}/reviews/${review.id}"
        return try {
            val workshopRef = db.collection("workshops").document(review.workshopId)
            if (!workshopRef.get().await().exists()) {
                // Ensure pre-seeded workshop exists in cloud before attaching review
                val seedEntity = workshop.toCachedEntity(syncedToCloud = true).copy(ownerId = review.userId)
                pushWorkshopToCloud(seedEntity, isUpdate = false)
            }
            val reviewPayload = mapOf(
                "workshopId" to review.workshopId,
                "userId" to review.userId,
                "authorName" to review.authorName,
                "rating" to review.rating,
                "comment" to review.comment,
                "published" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            workshopRef.collection("reviews").document(review.id).set(reviewPayload).await()
            workshopRef.update(
                mapOf(
                    "ratingSum" to newSum,
                    "reviewCount" to newCount,
                    "averageRating" to newAvg,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- AUTOMATIC OFFLINE-TO-ONLINE SYNC ENGINE ---

    suspend fun syncPendingOfflineRecords(userId: String): Int {
        var syncedCount = 0
        for (ws in dao.getUnsyncedWorkshops()) {
            if (ws.ownerId == userId) {
                val res = pushWorkshopToCloud(ws, isUpdate = false)
                if (res.isSuccess) {
                    dao.upsertWorkshop(ws.copy(syncedToCloud = true))
                    syncedCount++
                }
            }
        }
        for (veh in dao.getUnsyncedVehicles(userId)) {
            if (pushVehicleToCloud(veh).isSuccess) {
                dao.upsertVehicle(veh.copy(syncedToCloud = true))
                syncedCount++
            }
        }
        for (cnt in dao.getUnsyncedContracts(userId)) {
            if (pushContractAndHistoryToCloud(cnt).isSuccess) {
                dao.upsertContract(cnt.copy(syncedToCloud = true))
                syncedCount++
            }
        }
        for (cmp in dao.getUnsyncedComplaints(userId)) {
            if (pushComplaintToCloud(cmp).isSuccess) {
                dao.upsertComplaint(cmp.copy(syncedToCloud = true))
                syncedCount++
            }
        }
        for (msg in dao.getUnsyncedMessages(userId)) {
            if (pushMessageToCloud(msg).isSuccess) {
                dao.upsertMessage(msg.copy(syncedToCloud = true))
                syncedCount++
            }
        }
        return syncedCount
    }

    // --- MAPPERS ---

    private fun CachedWorkshopEntity.toDomain() = WorkshopItem(
        id = id,
        workshopCode = workshopCode,
        ownerId = ownerId,
        name = name,
        region = region,
        address = address,
        phone = phone,
        latitude = latitude,
        longitude = longitude,
        services = servicesCsv.split("|").filter { it.isNotBlank() },
        mechanics = mechanicsCsv.split("|").filter { it.isNotBlank() },
        description = description,
        available24h = available24h,
        verifiedDoc = verifiedDoc,
        docNumber = docNumber,
        docAuthority = docAuthority,
        docHash = docHash,
        docUri = docUri,
        averageRating = averageRating,
        ratingSum = ratingSum,
        reviewCount = reviewCount,
        syncedToCloud = syncedToCloud
    )

    private fun WorkshopItem.toCachedEntity(syncedToCloud: Boolean) = CachedWorkshopEntity(
        id = id,
        workshopCode = workshopCode,
        ownerId = ownerId,
        name = name,
        region = region,
        address = address,
        phone = phone,
        latitude = latitude,
        longitude = longitude,
        servicesCsv = services.joinToString("|"),
        mechanicsCsv = mechanics.joinToString("|"),
        description = description,
        available24h = available24h,
        verifiedDoc = verifiedDoc,
        docNumber = docNumber,
        docAuthority = docAuthority,
        docHash = docHash,
        docUri = docUri,
        averageRating = averageRating,
        ratingSum = ratingSum,
        reviewCount = reviewCount,
        published = true,
        syncedToCloud = syncedToCloud,
        updatedAtMillis = System.currentTimeMillis()
    )

    private fun WorkshopDto.toCachedEntity() = CachedWorkshopEntity(
        id = id,
        workshopCode = workshopCode,
        ownerId = ownerId,
        name = name,
        region = region,
        address = address,
        phone = phone,
        latitude = latitude,
        longitude = longitude,
        servicesCsv = services.joinToString("|"),
        mechanicsCsv = mechanics.joinToString("|"),
        description = description,
        available24h = available24h,
        verifiedDoc = verifiedDoc,
        docNumber = docNumber,
        docAuthority = docAuthority,
        docHash = docHash,
        docUri = "",
        averageRating = averageRating,
        ratingSum = ratingSum,
        reviewCount = reviewCount,
        published = published,
        syncedToCloud = true,
        updatedAtMillis = (updatedAt ?: createdAt ?: Timestamp.now()).toDate().time
    )

    private fun CachedVehicleEntity.toDomain() = VehicleItem(
        id = id,
        make = make,
        model = model,
        year = year,
        fuelType = fuelType,
        color = color,
        decryptedPlate = CryptoManager.decrypt(encryptedPlate),
        decryptedVin = CryptoManager.decrypt(encryptedVin),
        decryptedNote = CryptoManager.decrypt(encryptedNote),
        encryptedPlatePreview = encryptedPlate.take(26) + "...",
        encryptionAlgo = encryptionAlgo,
        syncedToCloud = syncedToCloud
    )

    private fun VehicleDto.toCachedEntity() = CachedVehicleEntity(
        id = id,
        userId = userId,
        make = make,
        model = model,
        year = year,
        fuelType = fuelType,
        color = color,
        encryptedPlate = encryptedPlate,
        encryptedVin = encryptedVin,
        encryptedNote = encryptedNote,
        encryptionAlgo = encryptionAlgo,
        syncedToCloud = true,
        updatedAtMillis = (updatedAt ?: createdAt ?: Timestamp.now()).toDate().time
    )

    private fun CachedContractEntity.toDomain() = ContractItem(
        id = id,
        contractCode = contractCode,
        workshopId = workshopId,
        workshopCode = workshopCode,
        workshopName = workshopName,
        mechanicName = mechanicName,
        vehicleSummary = vehicleSummary,
        issueSummary = issueSummary,
        agreedFeeUzs = agreedFeeUzs,
        signatureHash = signatureHash,
        status = status,
        syncedToCloud = syncedToCloud,
        createdAtMillis = createdAtMillis
    )

    private fun ContractDto.toCachedEntity() = CachedContractEntity(
        id = id,
        userId = userId,
        contractCode = contractCode,
        workshopId = workshopId,
        workshopCode = workshopCode,
        workshopName = workshopName,
        mechanicName = mechanicName,
        vehicleSummary = vehicleSummary,
        issueSummary = issueSummary,
        agreedFeeUzs = agreedFeeUzs,
        signatureHash = signatureHash,
        status = status,
        syncedToCloud = true,
        createdAtMillis = (createdAt ?: Timestamp.now()).toDate().time
    )

    private fun CachedComplaintEntity.toDomain() = ComplaintItem(
        id = id,
        categoryIndex = categoryIndex,
        categoryCode = categoryCode,
        workshopCode = workshopCode,
        workshopName = workshopName,
        contractCode = contractCode,
        urgency = urgency,
        details = details,
        status = status,
        syncedToCloud = syncedToCloud,
        createdAtMillis = createdAtMillis
    )

    private fun ComplaintDto.toCachedEntity() = CachedComplaintEntity(
        id = id,
        userId = userId,
        categoryIndex = categoryIndex,
        categoryCode = categoryCode,
        workshopCode = workshopCode,
        workshopName = workshopName,
        contractCode = contractCode,
        urgency = urgency,
        details = details,
        status = status,
        syncedToCloud = true,
        createdAtMillis = (createdAt ?: Timestamp.now()).toDate().time
    )

    private fun CachedChatMessageEntity.toDomain() = ChatMessageItem(
        id = id,
        workshopId = workshopId,
        workshopName = workshopName,
        senderRole = senderRole,
        senderName = senderName,
        text = text,
        attachedCoords = attachedCoords,
        syncedToCloud = syncedToCloud,
        createdAtMillis = createdAtMillis
    )

    private fun ChatMessageDto.toCachedEntity() = CachedChatMessageEntity(
        id = id,
        userId = userId,
        workshopId = workshopId,
        workshopName = workshopName,
        senderRole = senderRole,
        senderName = senderName,
        text = text,
        attachedCoords = attachedCoords,
        syncedToCloud = true,
        createdAtMillis = (createdAt ?: Timestamp.now()).toDate().time
    )

    private fun CachedReviewEntity.toDomain() = ReviewItem(
        id = id,
        workshopId = workshopId,
        userId = userId,
        authorName = authorName,
        rating = rating,
        comment = comment,
        syncedToCloud = syncedToCloud,
        createdAtMillis = createdAtMillis
    )

    private fun ReviewDto.toCachedEntity() = CachedReviewEntity(
        id = id,
        workshopId = workshopId,
        userId = userId,
        authorName = authorName,
        rating = rating,
        comment = comment,
        syncedToCloud = true,
        createdAtMillis = (createdAt ?: Timestamp.now()).toDate().time
    )
}
