package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.NetworkMonitor
import com.example.data.model.ChatMessageItem
import com.example.data.model.ComplaintBoxType
import com.example.data.model.ComplaintItem
import com.example.data.model.ContractItem
import com.example.data.model.ReviewItem
import com.example.data.model.UZBEK_REGION_PRESETS
import com.example.data.model.UserProfileDto
import com.example.data.model.VehicleItem
import com.example.data.model.WorkshopItem
import com.example.data.model.haversineDistanceKm
import com.example.data.repository.UstaTopRepository
import com.example.security.CryptoManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class UstaTopViewModel(
    private val repository: UstaTopRepository,
    private val networkMonitor: NetworkMonitor,
    val currentUserId: String,
    val initialDisplayName: String,
    val initialEmail: String?
) : ViewModel() {

    private val _isOnline = MutableStateFlow(networkMonitor.isCurrentlyOnline())
    val isOnline: StateFlow<Boolean> = _isOnline.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _userLat = MutableStateFlow(UZBEK_REGION_PRESETS.first().latitude)
    val userLat: StateFlow<Double> = _userLat.asStateFlow()

    private val _userLng = MutableStateFlow(UZBEK_REGION_PRESETS.first().longitude)
    val userLng: StateFlow<Double> = _userLng.asStateFlow()

    private val _locationLabel = MutableStateFlow(UZBEK_REGION_PRESETS.first().name)
    val locationLabel: StateFlow<String> = _locationLabel.asStateFlow()

    private val _gpsActive = MutableStateFlow(false)
    val gpsActive: StateFlow<Boolean> = _gpsActive.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _only24hFilter = MutableStateFlow(false)
    val only24hFilter: StateFlow<Boolean> = _only24hFilter.asStateFlow()

    private val _selectedServiceFilter = MutableStateFlow<String?>(null)
    val selectedServiceFilter: StateFlow<String?> = _selectedServiceFilter.asStateFlow()

    private val _selectedWorkshopId = MutableStateFlow<String?>(null)
    val selectedWorkshopId: StateFlow<String?> = _selectedWorkshopId.asStateFlow()

    private val _activeChatWorkshopId = MutableStateFlow<String?>(null)
    val activeChatWorkshopId: StateFlow<String?> = _activeChatWorkshopId.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val userProfile: StateFlow<UserProfileDto?> = repository.observeCloudUserProfile(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val workshops: StateFlow<List<WorkshopItem>> = combine(
        repository.observeCachedWorkshops(),
        _userLat,
        _userLng,
        _searchQuery,
        combine(_only24hFilter, _selectedServiceFilter) { only24h, svc -> only24h to svc }
    ) { rawList, lat, lng, query, (only24h, svcFilter) ->
        rawList
            .map { ws ->
                ws.copy(distanceKm = haversineDistanceKm(lat, lng, ws.latitude, ws.longitude))
            }
            .filter { ws ->
                val matchesQuery = query.isBlank() ||
                    ws.name.contains(query, ignoreCase = true) ||
                    ws.region.contains(query, ignoreCase = true) ||
                    ws.workshopCode.contains(query, ignoreCase = true) ||
                    ws.services.any { it.contains(query, ignoreCase = true) }
                val matches24h = !only24h || ws.available24h
                val matchesSvc = svcFilter == null || ws.services.any { it.equals(svcFilter, ignoreCase = true) }
                matchesQuery && matches24h && matchesSvc
            }
            .sortedBy { it.distanceKm }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val nearestWorkshop: StateFlow<WorkshopItem?> = workshops
        .combine(_userLat) { list, _ -> list.firstOrNull() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val vehicles: StateFlow<List<VehicleItem>> = repository.observeCachedVehicles(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val contracts: StateFlow<List<ContractItem>> = repository.observeCachedContracts(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val complaints: StateFlow<List<ComplaintItem>> = repository.observeCachedComplaints(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val allMessages: StateFlow<List<ChatMessageItem>> = repository.observeAllCachedMessages(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeChatMessages: StateFlow<List<ChatMessageItem>> = _activeChatWorkshopId
        .flatMapLatest { workshopId ->
            if (workshopId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeCachedMessages(currentUserId, workshopId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val selectedWorkshopReviews: StateFlow<List<ReviewItem>> = _selectedWorkshopId
        .flatMapLatest { workshopId ->
            if (workshopId.isNullOrBlank()) flowOf(emptyList())
            else repository.observeCachedReviews(workshopId)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        viewModelScope.launch {
            repository.ensureOfflineSeeded()
            if (_isOnline.value) {
                repository.upsertUserProfile(
                    displayName = initialDisplayName,
                    email = initialEmail,
                    rawPhone = null
                )
            }
        }
        viewModelScope.launch {
            networkMonitor.observeIsOnline().collectLatest { online ->
                _isOnline.value = online
                if (online) {
                    triggerCloudSync(silent = true)
                }
            }
        }
        viewModelScope.launch { repository.observeCloudWorkshopsAndCache(currentUserId).collect {} }
        viewModelScope.launch { repository.observeCloudUserSubcollectionsAndCache(currentUserId).collect {} }
        viewModelScope.launch { repository.observeCloudContractsAndCache(currentUserId).collect {} }
        viewModelScope.launch { repository.observeCloudComplaintsAndCache(currentUserId).collect {} }
        viewModelScope.launch { repository.observeCloudChatsAndCache(currentUserId).collect {} }
        viewModelScope.launch {
            _selectedWorkshopId.collectLatest { wsId ->
                if (!wsId.isNullOrBlank()) {
                    repository.observeCloudReviewsAndCache(currentUserId, wsId).collect {}
                }
            }
        }
    }

    fun updateGpsLocation(lat: Double, lng: Double, label: String, isRealGps: Boolean) {
        _userLat.value = lat
        _userLng.value = lng
        _locationLabel.value = label
        _gpsActive.value = isRealGps
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun toggle24hFilter() {
        _only24hFilter.value = !_only24hFilter.value
    }

    fun selectServiceFilter(service: String?) {
        _selectedServiceFilter.value = if (_selectedServiceFilter.value == service) null else service
    }

    fun selectWorkshop(workshopId: String?) {
        _selectedWorkshopId.value = workshopId
    }

    fun openChatWithWorkshop(workshopId: String) {
        _activeChatWorkshopId.value = workshopId
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun triggerCloudSync(silent: Boolean = false) {
        if (!_isOnline.value) {
            if (!silent) _statusBanner.value = "Oflayn rejim: ma'lumotlar keshda saqlanadi va internet ulanganda sinxronlanadi."
            return
        }
        viewModelScope.launch {
            _isSyncing.value = true
            val count = repository.syncPendingOfflineRecords(currentUserId)
            _isSyncing.value = false
            if (!silent) {
                _statusBanner.value = if (count > 0) {
                    "$count ta oflayn yozuv bulutga sinxronlandi."
                } else {
                    "Barcha ma'lumotlar bulut bilan to'liq sinxronlangan."
                }
            }
        }
    }

    fun saveUserPhoneAndRole(displayName: String, rawPhone: String, role: String) {
        viewModelScope.launch {
            val res = repository.upsertUserProfile(
                displayName = displayName,
                email = initialEmail,
                rawPhone = rawPhone,
                role = role
            )
            _statusBanner.value = res.fold(
                onSuccess = { "Profil va shifrlangan telefon raqami saqlandi." },
                onFailure = { it.message ?: "Profilni saqlashda xatolik." }
            )
        }
    }

    fun getDecryptedUserPhone(): String {
        val enc = userProfile.value?.encryptedPhone.orEmpty()
        return if (enc.isNotBlank()) CryptoManager.decrypt(enc) else ""
    }

    fun saveVehicle(
        make: String,
        model: String,
        year: Int,
        fuelType: String,
        color: String,
        plate: String,
        vin: String,
        note: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.saveEncryptedVehicle(
                make = make,
                model = model,
                year = year,
                fuelType = fuelType,
                color = color,
                plainPlate = plate,
                plainVin = vin,
                plainNote = note,
                isOnline = _isOnline.value
            )
            res.fold(
                onSuccess = {
                    _statusBanner.value = if (_isOnline.value) {
                        "Avtomobil ma'lumotlari AES-256-GCM shifrlanib saqlandi."
                    } else {
                        "Avtomobil shifrlanib oflayn saqlandi (internet ulanganda sinxronlanadi)."
                    }
                    onSaved()
                },
                onFailure = { _statusBanner.value = it.message ?: "Xatolik yuz berdi." }
            )
        }
    }

    fun deleteVehicle(vehicleId: String) {
        viewModelScope.launch {
            repository.deleteVehicle(vehicleId)
            _statusBanner.value = "Avtomobil garajdan o'chirildi."
        }
    }

    fun registerOrUpdateWorkshop(
        existing: WorkshopItem?,
        name: String,
        region: String,
        address: String,
        phone: String,
        lat: Double,
        lng: Double,
        services: List<String>,
        mechanics: List<String>,
        description: String,
        available24h: Boolean,
        docNumber: String,
        docAuthority: String,
        docUri: String,
        onSaved: (WorkshopItem) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.registerOrUpdateWorkshop(
                existingWorkshop = existing,
                name = name,
                region = region,
                address = address,
                phone = phone,
                latitude = lat,
                longitude = lng,
                services = services,
                mechanics = mechanics,
                description = description,
                available24h = available24h,
                docNumber = docNumber,
                docAuthority = docAuthority,
                docUri = docUri,
                isOnline = _isOnline.value
            )
            res.fold(
                onSuccess = { ws ->
                    _statusBanner.value = "Ustaxona ro'yxatdan o'tdi · ID: ${ws.workshopCode}"
                    onSaved(ws)
                },
                onFailure = { _statusBanner.value = it.message ?: "Ustaxonani saqlashda xatolik." }
            )
        }
    }

    fun signContract(
        workshop: WorkshopItem,
        mechanicName: String,
        vehicleSummary: String,
        issueSummary: String,
        agreedFeeUzs: Long,
        signerName: String,
        signaturePointsCount: Int,
        onSigned: (ContractItem) -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.signBindingContract(
                workshop = workshop,
                mechanicName = mechanicName,
                vehicleSummary = vehicleSummary,
                issueSummary = issueSummary,
                agreedFeeUzs = agreedFeeUzs,
                signerFullName = signerName,
                signaturePointsCount = signaturePointsCount,
                isOnline = _isOnline.value
            )
            res.fold(
                onSuccess = { contract ->
                    _statusBanner.value = "Qat'iy shartnoma imzolandi · ${contract.contractCode}"
                    onSigned(contract)
                },
                onFailure = { _statusBanner.value = it.message ?: "Shartnomani imzolashda xatolik." }
            )
        }
    }

    fun completeContract(contract: ContractItem) {
        viewModelScope.launch {
            val res = repository.markContractCompleted(contract, _isOnline.value)
            _statusBanner.value = res.fold(
                onSuccess = { "Xizmat yakunlandi va shartnoma yopildi (${contract.contractCode})." },
                onFailure = { it.message ?: "Statusni yangilashda xatolik." }
            )
        }
    }

    fun submitComplaint(
        boxType: ComplaintBoxType,
        workshopCode: String,
        workshopName: String,
        contractCode: String,
        urgency: String,
        details: String,
        onSubmitted: () -> Unit
    ) {
        viewModelScope.launch {
            val res = repository.submitComplaint(
                boxType = boxType,
                workshopCode = workshopCode,
                workshopName = workshopName,
                contractCode = contractCode,
                urgency = urgency,
                details = details,
                isOnline = _isOnline.value
            )
            res.fold(
                onSuccess = {
                    _statusBanner.value = "Shikoyat yuborildi (#${boxType.index}: ${boxType.titleUz})."
                    onSubmitted()
                },
                onFailure = { _statusBanner.value = it.message ?: "Shikoyat yuborishda xatolik." }
            )
        }
    }

    fun sendChat(workshop: WorkshopItem, text: String, includeGps: Boolean) {
        viewModelScope.launch {
            val coords = if (includeGps) {
                "%.5f, %.5f".format(_userLat.value, _userLng.value)
            } else {
                ""
            }
            val senderName = userProfile.value?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName
            val res = repository.sendChatMessage(
                workshop = workshop,
                senderName = senderName,
                text = text,
                attachedCoords = coords,
                isOnline = _isOnline.value
            )
            if (res.isFailure) {
                _statusBanner.value = res.exceptionOrNull()?.message ?: "Xabar yuborilmadi."
            }
        }
    }

    fun submitReview(workshop: WorkshopItem, rating: Int, comment: String, onSaved: () -> Unit) {
        viewModelScope.launch {
            val author = userProfile.value?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName
            val res = repository.submitReview(
                workshop = workshop,
                authorName = author,
                rating = rating,
                comment = comment,
                isOnline = _isOnline.value
            )
            res.fold(
                onSuccess = {
                    _statusBanner.value = "Baholash va sharhingiz saqlandi ($rating ★)."
                    onSaved()
                },
                onFailure = { _statusBanner.value = it.message ?: "Sharh saqlashda xatolik." }
            )
        }
    }
}
