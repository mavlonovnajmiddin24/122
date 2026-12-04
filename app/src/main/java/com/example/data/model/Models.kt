package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val encryptedPhone: String? = null,
    val phoneMasked: String? = null,
    val role: String = "driver",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VehicleDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val make: String = "",
    val model: String = "",
    val year: Int = 2022,
    val fuelType: String = "Benzin",
    val color: String = "Oq",
    val encryptedPlate: String = "",
    val encryptedVin: String = "",
    val encryptedNote: String = "",
    val encryptionAlgo: String = "AES-256-GCM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ContractDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contractCode: String = "",
    val workshopId: String = "",
    val workshopCode: String = "",
    val workshopName: String = "",
    val mechanicName: String = "",
    val vehicleSummary: String = "",
    val issueSummary: String = "",
    val agreedFeeUzs: Long = 0L,
    val workshopObligationAccepted: Boolean = true,
    val userObligationAccepted: Boolean = true,
    val signatureHash: String = "",
    val status: String = "SIGNED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ServiceHistoryDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val contractCode: String = "",
    val workshopId: String = "",
    val workshopCode: String = "",
    val workshopName: String = "",
    val serviceType: String = "",
    val vehicleSummary: String = "",
    val totalFeeUzs: Long = 0L,
    val status: String = "SIGNED",
    val ratingGiven: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ComplaintDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val categoryIndex: Int = 1,
    val categoryCode: String = "CONTRACT_BREACH",
    val workshopCode: String = "",
    val workshopName: String = "",
    val contractCode: String = "",
    val urgency: String = "HIGH",
    val details: String = "",
    val status: String = "SUBMITTED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val workshopId: String = "",
    val workshopName: String = "",
    val senderRole: String = "USER",
    val senderName: String = "",
    val text: String = "",
    val attachedCoords: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class WorkshopDto(
    @DocumentId val id: String = "",
    val workshopCode: String = "",
    val ownerId: String = "",
    val name: String = "",
    val region: String = "",
    val address: String = "",
    val phone: String = "",
    val latitude: Double = 41.3111,
    val longitude: Double = 69.2797,
    val services: List<String> = emptyList(),
    val mechanics: List<String> = emptyList(),
    val description: String = "",
    val available24h: Boolean = true,
    val verifiedDoc: Boolean = true,
    val docNumber: String = "",
    val docAuthority: String = "",
    val docHash: String = "",
    val averageRating: Double = 4.8,
    val ratingSum: Long = 48L,
    val reviewCount: Long = 10L,
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ReviewDto(
    @DocumentId val id: String = "",
    val workshopId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

// --- DOMAIN MODELS USED BY UI ---

data class WorkshopItem(
    val id: String,
    val workshopCode: String,
    val ownerId: String,
    val name: String,
    val region: String,
    val address: String,
    val phone: String,
    val latitude: Double,
    val longitude: Double,
    val services: List<String>,
    val mechanics: List<String>,
    val description: String,
    val available24h: Boolean,
    val verifiedDoc: Boolean,
    val docNumber: String,
    val docAuthority: String,
    val docHash: String,
    val docUri: String = "",
    val averageRating: Double,
    val ratingSum: Long,
    val reviewCount: Long,
    val syncedToCloud: Boolean = true,
    val distanceKm: Double = 0.0
)

data class VehicleItem(
    val id: String,
    val make: String,
    val model: String,
    val year: Int,
    val fuelType: String,
    val color: String,
    val decryptedPlate: String,
    val decryptedVin: String,
    val decryptedNote: String,
    val encryptedPlatePreview: String,
    val encryptionAlgo: String = "AES-256-GCM",
    val syncedToCloud: Boolean = true
)

data class ContractItem(
    val id: String,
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

data class ComplaintItem(
    val id: String,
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

data class ChatMessageItem(
    val id: String,
    val workshopId: String,
    val workshopName: String,
    val senderRole: String,
    val senderName: String,
    val text: String,
    val attachedCoords: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

data class ReviewItem(
    val id: String,
    val workshopId: String,
    val userId: String,
    val authorName: String,
    val rating: Int,
    val comment: String,
    val syncedToCloud: Boolean,
    val createdAtMillis: Long
)

enum class ComplaintBoxType(
    val index: Int,
    val code: String,
    val titleUz: String,
    val subtitleUz: String,
    val defaultUrgency: String
) {
    CONTRACT_BREACH(
        1,
        "CONTRACT_BREACH",
        "Shartnoma buzilishi / Kelmaslik",
        "Usta qat'iy shartnomani buzib yetib kelmadi yoki rad etdi",
        "CRITICAL"
    ),
    OVERCHARGING(
        2,
        "OVERCHARGING",
        "Narxni asossiz oshirish",
        "Kelishilgan xizmat haqidan ortiqcha pul talab qilindi",
        "HIGH"
    ),
    POOR_QUALITY(
        3,
        "POOR_QUALITY",
        "Sifatsiz ta'mir xizmati",
        "Nosozlik bartaraf etilmadi yoki qayta buzilish yuz berdi",
        "HIGH"
    ),
    FAKE_LOCATION(
        4,
        "FAKE_LOCATION",
        "Noto'g'ri manzil / Soxta hujjat",
        "Xaritadagi nuqta mavjud emas yoki hujjatlar shubhali",
        "MEDIUM"
    ),
    SAFETY_RUDE(
        5,
        "SAFETY_RUDE",
        "Qo'pol muomala / Xavfsizlik",
        "Etika qoidalari buzildi yoki haydovchi xavfsizligiga tahdid",
        "CRITICAL"
    );

    companion object {
        fun fromCode(code: String): ComplaintBoxType =
            entries.firstOrNull { it.code == code } ?: CONTRACT_BREACH
    }
}

data class RegionPreset(
    val name: String,
    val highwayTag: String,
    val latitude: Double,
    val longitude: Double
)

val UZBEK_REGION_PRESETS = listOf(
    RegionPreset("Qamchiq dovoni (A-373)", "A-373", 41.1045, 70.5112),
    RegionPreset("Toshkent halqa yo'li", "M-39", 41.2995, 69.2401),
    RegionPreset("Jizzax cho'l trassasi", "M-39", 40.1158, 67.8422),
    RegionPreset("Samarqand – Navoiy", "M-37", 39.8450, 66.2240),
    RegionPreset("Buxoro – Gazli cho'li", "A-380", 40.1325, 63.4520),
    RegionPreset("Boysun tog' yo'li", "M-39", 38.2061, 67.2069)
)

val AVAILABLE_SERVICE_TAGS = listOf(
    "Dvigatel ta'miri",
    "Avtoelektr",
    "Vulkanizatsiya",
    "Evakuator 24/7",
    "Kompyuter diagnostika",
    "Xodovoy qismi",
    "Akkumulyator yordami",
    "Yoqilg'i yetkazish"
)

fun haversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2).pow(2) +
        cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
    val c = 2 * atan2(sqrt(a), sqrt(1 - a))
    return earthRadiusKm * c
}
