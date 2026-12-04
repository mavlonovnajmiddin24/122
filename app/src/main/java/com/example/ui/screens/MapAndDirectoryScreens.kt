package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddBusiness
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NearMe
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.AVAILABLE_SERVICE_TAGS
import com.example.data.model.UZBEK_REGION_PRESETS
import com.example.data.model.WorkshopItem
import com.example.ui.components.OfflineRadarMap
import com.example.ui.theme.AmberGold
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.VerifiedEmerald
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

@Composable
fun OfflineMapScreen(
    userLat: Double,
    userLng: Double,
    locationLabel: String,
    gpsActive: Boolean,
    isOnline: Boolean,
    workshops: List<WorkshopItem>,
    nearestWorkshop: WorkshopItem?,
    selectedWorkshopId: String?,
    onSelectWorkshop: (WorkshopItem) -> Unit,
    onOpenDetail: (WorkshopItem) -> Unit,
    onOpenChat: (WorkshopItem) -> Unit,
    onOpenContract: (WorkshopItem) -> Unit,
    onUpdateLocation: (Double, Double, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    var gpsStatusNote by remember { mutableStateOf<String?>(null) }

    @SuppressLint("MissingPermission")
    fun fetchRealGpsLocation() {
        try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            client.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null)
                .addOnSuccessListener { loc ->
                    if (loc != null) {
                        onUpdateLocation(loc.latitude, loc.longitude, "Jonli GPS joylashuv", true)
                        gpsStatusNote = null
                    } else {
                        client.lastLocation.addOnSuccessListener { last ->
                            if (last != null) {
                                onUpdateLocation(last.latitude, last.longitude, "So'nggi GPS nuqta", true)
                                gpsStatusNote = null
                            } else {
                                gpsStatusNote = "GPS signali topilmadi — quyidan hududni tanlashingiz mumkin."
                            }
                        }
                    }
                }
                .addOnFailureListener {
                    gpsStatusNote = "GPS xizmati vaqtincha band — oflayn hudud tanlash faol."
                }
        } catch (_: Exception) {
            gpsStatusNote = "Joylashuvni o'qib bo'lmadi — oflayn hududni tanlang."
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchRealGpsLocation()
        } else {
            gpsStatusNote = "GPS ruxsati berilmadi. Oflayn hudud tanlovi orqali eng yaqin ustaxonani toping."
        }
    }

    fun requestGpsOrFetch() {
        val hasFine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasFine || hasCoarse) {
            fetchRealGpsLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    val activeWorkshop = workshops.firstOrNull { it.id == selectedWorkshopId } ?: nearestWorkshop

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Auto-Locate Nearest Hero Strip
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (gpsActive) "GPS aniqlangan" else "Tanlangan trassa hududi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = locationLabel,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Button(
                            onClick = {
                                requestGpsOrFetch()
                                nearestWorkshop?.let(onSelectWorkshop)
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                            modifier = Modifier.testTag("find_nearest_button")
                        ) {
                            Icon(Icons.Filled.NearMe, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Eng yaqin")
                        }
                    }

                    if (gpsStatusNote != null) {
                        Text(
                            text = gpsStatusNote!!,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Quick Uzbekistan Remote Highway / Region Chips for Offline Lookup
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UZBEK_REGION_PRESETS.forEach { preset ->
                            FilterChip(
                                selected = locationLabel == preset.name,
                                onClick = {
                                    gpsStatusNote = null
                                    onUpdateLocation(preset.latitude, preset.longitude, preset.name, false)
                                },
                                label = { Text("${preset.highwayTag} · ${preset.name.substringBefore(" (")}") }
                            )
                        }
                    }
                }
            }
        }

        // Interactive Offline Vector Map
        item {
            OfflineRadarMap(
                userLat = userLat,
                userLng = userLng,
                workshops = workshops,
                selectedWorkshopId = activeWorkshop?.id,
                nearestWorkshopId = nearestWorkshop?.id,
                isOnline = isOnline,
                onPinClick = { ws -> onSelectWorkshop(ws) },
                onRequestGps = { requestGpsOrFetch() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(290.dp)
            )
        }

        // Highlighted Nearest / Selected Workshop Action Card
        if (activeWorkshop != null) {
            item {
                val isNearest = activeWorkshop.id == nearestWorkshop?.id
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                color = if (isNearest) VerifiedEmerald.copy(alpha = 0.14f) else SignalOrange.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = if (isNearest) {
                                        "ENG YAQIN · %.1f km".format(activeWorkshop.distanceKm)
                                    } else {
                                        "TANLANGAN · %.1f km".format(activeWorkshop.distanceKm)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isNearest) VerifiedEmerald else SignalOrange,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = activeWorkshop.workshopCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = activeWorkshop.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (activeWorkshop.verifiedDoc) {
                                        Spacer(Modifier.width(6.dp))
                                        Icon(
                                            Icons.Filled.Verified,
                                            contentDescription = "Hujjati tasdiqlangan",
                                            tint = VerifiedEmerald,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = activeWorkshop.address,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(2.dp))
                                Text(
                                    text = "%.1f".format(activeWorkshop.averageRating),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenContract(activeWorkshop) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("map_sign_contract_button")
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Shartnoma")
                            }
                            OutlinedButton(
                                onClick = { onOpenChat(activeWorkshop) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("map_open_chat_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Chat")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val dialIntent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${activeWorkshop.phone}"))
                                    context.startActivity(dialIntent)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Qo'ng'iroq")
                            }
                            OutlinedButton(
                                onClick = {
                                    val geoUri = Uri.parse(
                                        "geo:${activeWorkshop.latitude},${activeWorkshop.longitude}?q=${activeWorkshop.latitude},${activeWorkshop.longitude}(${Uri.encode(activeWorkshop.name)})"
                                    )
                                    val mapIntent = Intent(Intent.ACTION_VIEW, geoUri)
                                    try {
                                        context.startActivity(mapIntent)
                                    } catch (_: Exception) {
                                        onOpenDetail(activeWorkshop)
                                    }
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Directions, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Yo'nalish")
                            }
                            OutlinedButton(
                                onClick = { onOpenDetail(activeWorkshop) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Batafsil")
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Masofa bo'yicha barcha oflayn ustaxonalar (${workshops.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(workshops, key = { it.id }) { ws ->
            WorkshopSummaryCard(
                workshop = ws,
                isNearest = ws.id == nearestWorkshop?.id,
                onClick = { onOpenDetail(ws) }
            )
        }
    }
}

@Composable
fun WorkshopDirectoryScreen(
    workshops: List<WorkshopItem>,
    nearestWorkshopId: String?,
    searchQuery: String,
    only24h: Boolean,
    selectedService: String?,
    onSearchChange: (String) -> Unit,
    onToggle24h: () -> Unit,
    onSelectService: (String?) -> Unit,
    onOpenDetail: (WorkshopItem) -> Unit,
    onOpenRegisterWorkshop: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text("Ustaxona nomi, ID (UST-...) yoki hudud...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("workshop_search_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = only24h,
                        onClick = onToggle24h,
                        label = { Text("24/7 Shoshilinch") }
                    )
                    AVAILABLE_SERVICE_TAGS.forEach { tag ->
                        FilterChip(
                            selected = selectedService == tag,
                            onClick = { onSelectService(tag) },
                            label = { Text(tag) }
                        )
                    }
                }
            }

            if (workshops.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = SignalOrange,
                                modifier = Modifier.size(40.dp)
                            )
                            Text("Mos ustaxona topilmadi", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Filtrni tozalang yoki o'z ustaxonangizni bazaga qo'shing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(workshops, key = { it.id }) { ws ->
                    WorkshopSummaryCard(
                        workshop = ws,
                        isNearest = ws.id == nearestWorkshopId,
                        onClick = { onOpenDetail(ws) }
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onOpenRegisterWorkshop,
            containerColor = SignalOrange,
            contentColor = Color.White,
            icon = { Icon(Icons.Filled.AddBusiness, contentDescription = null) },
            text = { Text("Ustaxona qo'shish") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_workshop_fab")
        )
    }
}

@Composable
fun WorkshopSummaryCard(
    workshop: WorkshopItem,
    isNearest: Boolean,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("workshop_card_${workshop.workshopCode}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = workshop.workshopCode,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (workshop.available24h) {
                        Surface(
                            color = SignalOrange.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "24/7",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalOrange,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (isNearest) {
                        Surface(
                            color = VerifiedEmerald.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "ENG YAQIN",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerifiedEmerald,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Text(
                    text = "%.1f km".format(workshop.distanceKm),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = SignalOrange
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = workshop.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (workshop.verifiedDoc) {
                        Spacer(Modifier.width(5.dp))
                        Icon(
                            Icons.Filled.Verified,
                            contentDescription = "Hujjati tasdiqlangan",
                            tint = VerifiedEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "%.1f (%d)".format(workshop.averageRating, workshop.reviewCount),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Text(
                text = "${workshop.region} · ${workshop.address}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${workshop.mechanics.size} nafar usta · ${workshop.services.take(2).joinToString(", ")}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (!workshop.syncedToCloud) {
                    Text(
                        text = "Oflayn navbatda",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberGold
                    )
                }
            }
        }
    }
}
