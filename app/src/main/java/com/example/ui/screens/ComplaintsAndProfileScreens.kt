package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ComplaintBoxType
import com.example.data.model.ComplaintItem
import com.example.data.model.ContractItem
import com.example.data.model.UserProfileDto
import com.example.data.model.VehicleItem
import com.example.data.model.WorkshopItem
import com.example.ui.components.QrCodeCanvas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ComplaintAmber
import com.example.ui.theme.ComplaintIndigo
import com.example.ui.theme.ComplaintRed
import com.example.ui.theme.ComplaintRose
import com.example.ui.theme.ComplaintTeal
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.VerifiedEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ComplaintsScreen(
    complaints: List<ComplaintItem>,
    prefillWorkshop: WorkshopItem?,
    onClearPrefill: () -> Unit,
    onSubmitComplaint: (
        boxType: ComplaintBoxType,
        workshopCode: String,
        workshopName: String,
        contractCode: String,
        urgency: String,
        details: String,
        onDone: () -> Unit
    ) -> Unit
) {
    var activeBox by remember { mutableStateOf<ComplaintBoxType?>(null) }
    var wsCode by rememberSaveable(prefillWorkshop?.workshopCode) { mutableStateOf(prefillWorkshop?.workshopCode ?: "") }
    var wsName by rememberSaveable(prefillWorkshop?.name) { mutableStateOf(prefillWorkshop?.name ?: "") }
    var contractCode by rememberSaveable { mutableStateOf("") }
    var details by rememberSaveable { mutableStateOf("") }
    var urgency by rememberSaveable { mutableStateOf("HIGH") }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    if (activeBox != null) {
        val box = activeBox!!
        AlertDialog(
            onDismissRequest = { activeBox = null },
            title = { Text("Quti #${box.index}: ${box.titleUz}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(box.subtitleUz, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(
                        value = wsCode,
                        onValueChange = { wsCode = it.take(40) },
                        label = { Text("Ustaxona ID (masalan: UST-QMQ-101)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = wsName,
                        onValueChange = { wsName = it.take(120) },
                        label = { Text("Ustaxona nomi") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contractCode,
                        onValueChange = { contractCode = it.take(40) },
                        label = { Text("Shartnoma kodi (agar bo'lsa)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("MEDIUM" to "O'rta", "HIGH" to "Yuqori", "CRITICAL" to "Shoshilinch").forEach { (code, lbl) ->
                            FilterChip(
                                selected = urgency == code,
                                onClick = { urgency = code },
                                label = { Text(lbl, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = details,
                        onValueChange = { details = it.take(1000) },
                        label = { Text("Muammo tafsiloti *") },
                        minLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("complaint_details_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSubmitComplaint(box, wsCode, wsName, contractCode, urgency, details) {
                            details = ""
                            contractCode = ""
                            activeBox = null
                            onClearPrefill()
                        }
                    },
                    enabled = details.trim().length >= 5,
                    colors = ButtonDefaults.buttonColors(containerColor = ComplaintRed),
                    modifier = Modifier.testTag("complaint_submit_button")
                ) {
                    Text("Tezkor yuborish")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeBox = null }) { Text("Bekor qilish") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("5 ta tezkor shikoyat qutisi", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Muammo turiga mos qutini tanlang — xabar onlayn holatda darhol nazorat markaziga, oflayn holatda esa navbatga saqlanadi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(ComplaintBoxType.entries, key = { it.code }) { box ->
            val (accent, icon) = complaintVisuals(box)
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        urgency = box.defaultUrgency
                        activeBox = box
                    }
                    .testTag("complaint_box_${box.index}"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.2.dp, accent.copy(alpha = 0.35f))
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Surface(
                        color = accent.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(26.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            text = "${box.index}-QUTI · ${box.titleUz}",
                            style = MaterialTheme.typography.titleMedium,
                            color = accent
                        )
                        Text(
                            text = box.subtitleUz,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "Yuborilgan shikoyatlarim (${complaints.size})",
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 8.dp)
            )
        }

        if (complaints.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        text = "Hozircha shikoyat yuborilmagan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(complaints, key = { it.id }) { ticket ->
                val type = ComplaintBoxType.fromCode(ticket.categoryCode)
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                "#${ticket.categoryIndex} ${type.titleUz}",
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = if (ticket.syncedToCloud) ticket.status else "OFLAYN NAVBAT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (ticket.syncedToCloud) VerifiedEmerald else AmberGold
                            )
                        }
                        if (ticket.workshopCode.isNotBlank() || ticket.workshopName.isNotBlank()) {
                            Text(
                                "Ustaxona: ${ticket.workshopName} (${ticket.workshopCode})",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalOrange
                            )
                        }
                        Text(ticket.details, style = MaterialTheme.typography.bodySmall)
                        Text(
                            dateFmt.format(Date(ticket.createdAtMillis)),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun complaintVisuals(box: ComplaintBoxType): Pair<Color, ImageVector> = when (box) {
    ComplaintBoxType.CONTRACT_BREACH -> ComplaintRed to Icons.Filled.Gavel
    ComplaintBoxType.OVERCHARGING -> ComplaintAmber to Icons.Filled.Payments
    ComplaintBoxType.POOR_QUALITY -> ComplaintIndigo to Icons.Filled.Build
    ComplaintBoxType.FAKE_LOCATION -> ComplaintTeal to Icons.Filled.LocationOff
    ComplaintBoxType.SAFETY_RUDE -> ComplaintRose to Icons.Filled.ReportProblem
}

@Composable
fun ProfileScreen(
    displayName: String,
    email: String?,
    profile: UserProfileDto?,
    decryptedPhone: String,
    vehicles: List<VehicleItem>,
    contracts: List<ContractItem>,
    onSavePhoneAndRole: (displayName: String, rawPhone: String, role: String) -> Unit,
    onSaveVehicle: (
        make: String,
        model: String,
        year: Int,
        fuel: String,
        color: String,
        plate: String,
        vin: String,
        note: String,
        onSaved: () -> Unit
    ) -> Unit,
    onDeleteVehicle: (String) -> Unit,
    onCompleteContract: (ContractItem) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var showAddVehicleDialog by remember { mutableStateOf(false) }
    var showAppQrDialog by remember { mutableStateOf(false) }
    var revealEncrypted by rememberSaveable { mutableStateOf(false) }
    var phoneEdit by rememberSaveable(decryptedPhone) { mutableStateOf(decryptedPhone) }
    var roleEdit by rememberSaveable(profile?.role) { mutableStateOf(profile?.role ?: "driver") }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    if (showAddVehicleDialog) {
        AddVehicleDialog(
            onDismiss = { showAddVehicleDialog = false },
            onSave = { make, model, year, fuel, color, plate, vin, note ->
                onSaveVehicle(make, model, year, fuel, color, plate, vin, note) {
                    showAddVehicleDialog = false
                }
            }
        )
    }

    if (showAppQrDialog) {
        com.example.ui.components.AppDownloadQrDialog(
            onDismiss = { showAppQrDialog = false }
        )
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Account & Encrypted Phone Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(displayName, style = MaterialTheme.typography.titleLarge)
                            if (!email.isNullOrBlank()) {
                                Text(email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                        Row {
                            IconButton(
                                onClick = { showAppQrDialog = true },
                                modifier = Modifier.testTag("profile_qr_button")
                            ) {
                                Icon(Icons.Filled.QrCode2, contentDescription = "Ilova QR kodi", tint = SignalOrange)
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier.testTag("profile_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Chiqish")
                            }
                        }
                    }

                    OutlinedTextField(
                        value = phoneEdit,
                        onValueChange = { phoneEdit = it.take(20) },
                        label = { Text("Telefon raqam (AES-256-GCM shifrlanadi)") },
                        placeholder = { Text("+998 90 123 45 67") },
                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_phone_input")
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = roleEdit == "driver",
                            onClick = { roleEdit = "driver" },
                            label = { Text("Haydovchi") }
                        )
                        FilterChip(
                            selected = roleEdit == "workshop_owner",
                            onClick = { roleEdit = "workshop_owner" },
                            label = { Text("Ustaxona egasi") }
                        )
                    }

                    Button(
                        onClick = { onSavePhoneAndRole(displayName, phoneEdit, roleEdit) },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_save_button")
                    ) {
                        Text("Profilni saqlash")
                    }
                }
            }
        }

        // AES-256-GCM Encrypted Vehicle Garage
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = VerifiedEmerald, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Shifrlangan Garaj (${vehicles.size})", style = MaterialTheme.typography.titleMedium)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { revealEncrypted = !revealEncrypted }) {
                        Icon(
                            if (revealEncrypted) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                            contentDescription = "Shifrlangan maydonlarni ko'rsatish"
                        )
                    }
                    OutlinedButton(
                        onClick = { showAddVehicleDialog = true },
                        modifier = Modifier.testTag("add_vehicle_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Mashina")
                    }
                }
            }
        }

        if (vehicles.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Filled.Security, contentDescription = null, tint = VerifiedEmerald)
                        Text(
                            "Avtomobilingiz davlat raqami va VIN kodi Android Keystore AES-256-GCM algoritmi bilan shifrlanib saqlanadi.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        } else {
            items(vehicles, key = { it.id }) { car ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.DirectionsCar, contentDescription = null, tint = SignalOrange)
                                Spacer(Modifier.width(8.dp))
                                Text("${car.make} ${car.model} (${car.year})", style = MaterialTheme.typography.titleMedium)
                            }
                            IconButton(onClick = { onDeleteVehicle(car.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "O'chirish", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        Text(
                            "Rang: ${car.color} · Yoqilg'i: ${car.fuelType}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Surface(
                            color = VerifiedEmerald.copy(alpha = 0.1f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "${car.encryptionAlgo} HIMOYALANGAN",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VerifiedEmerald
                                )
                                Text(
                                    text = if (revealEncrypted) "Davlat raqami: ${car.decryptedPlate}" else "Shifr: ${car.encryptedPlatePreview}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                                if (car.decryptedVin.isNotBlank()) {
                                    Text(
                                        text = if (revealEncrypted) "VIN: ${car.decryptedVin}" else "VIN: ••••••••••••••••",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                if (revealEncrypted && car.decryptedNote.isNotBlank()) {
                                    Text("Izoh: ${car.decryptedNote}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Service History & Binding Contracts
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(top = 6.dp)
            ) {
                Icon(Icons.Filled.History, contentDescription = null, tint = SignalOrange)
                Spacer(Modifier.width(8.dp))
                Text("Xizmatlar tarixi va Shartnomalar (${contracts.size})", style = MaterialTheme.typography.titleMedium)
            }
        }

        if (contracts.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(16.dp)) {
                    Text(
                        "Hozircha imzolangan xizmat shartnomalari yo'q. Xarita orqali eng yaqin ustaxonani tanlab qat'iy shartnoma imzolang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(contracts, key = { it.id }) { item ->
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(item.contractCode, style = MaterialTheme.typography.labelSmall, color = SignalOrange)
                            Surface(
                                color = if (item.status == "COMPLETED") VerifiedEmerald.copy(alpha = 0.14f) else AmberGold.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = if (item.status == "COMPLETED") "YAKUNLANDI" else "FAOL SHARTNOMA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.status == "COMPLETED") VerifiedEmerald else AmberGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Text("${item.workshopName} (${item.workshopCode})", style = MaterialTheme.typography.titleMedium)
                        Text("Usta: ${item.mechanicName} · Mashina: ${item.vehicleSummary}", style = MaterialTheme.typography.bodySmall)
                        Text("Muammo: ${item.issueSummary}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "Kelishilgan narx: ${item.agreedFeeUzs} so'm · ${dateFmt.format(Date(item.createdAtMillis))}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "Imzo SHA-256: ${item.signatureHash.take(20)}...",
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedEmerald
                        )
                        if (item.status != "COMPLETED") {
                            OutlinedButton(
                                onClick = { onCompleteContract(item) },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Xizmat yakunlandi deb belgilash")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AddVehicleDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, Int, String, String, String, String, String) -> Unit
) {
    var make by rememberSaveable { mutableStateOf("") }
    var model by rememberSaveable { mutableStateOf("") }
    var yearText by rememberSaveable { mutableStateOf("2023") }
    var fuel by rememberSaveable { mutableStateOf("Benzin / Metan") }
    var color by rememberSaveable { mutableStateOf("Oq") }
    var plate by rememberSaveable { mutableStateOf("") }
    var vin by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Yangi avtomobil (AES-256-GCM)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = make,
                    onValueChange = { make = it.take(60) },
                    label = { Text("Marka (masalan: Chevrolet) *") },
                    singleLine = true,
                    modifier = Modifier.testTag("vehicle_make_input")
                )
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it.take(60) },
                    label = { Text("Model (masalan: Cobalt) *") },
                    singleLine = true,
                    modifier = Modifier.testTag("vehicle_model_input")
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = yearText,
                        onValueChange = { yearText = it.filter { ch -> ch.isDigit() }.take(4) },
                        label = { Text("Yili") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = color,
                        onValueChange = { color = it.take(40) },
                        label = { Text("Rangi") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = fuel,
                    onValueChange = { fuel = it.take(30) },
                    label = { Text("Yoqilg'i turi") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = plate,
                    onValueChange = { plate = it.take(20) },
                    label = { Text("Davlat raqami (shifrlanadi) *") },
                    placeholder = { Text("01 A 777 AA") },
                    singleLine = true,
                    modifier = Modifier.testTag("vehicle_plate_input")
                )
                OutlinedTextField(
                    value = vin,
                    onValueChange = { vin = it.take(30) },
                    label = { Text("VIN / Kuzov raqami (shifrlanadi)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(200) },
                    label = { Text("Texnik eslatma (shifrlanadi)") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val y = yearText.toIntOrNull() ?: 2022
                    onSave(make, model, y, fuel, color, plate, vin, note)
                },
                enabled = make.isNotBlank() && model.isNotBlank() && plate.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                modifier = Modifier.testTag("vehicle_save_button")
            ) {
                Text("Shifrlab saqlash", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Bekor") }
        }
    )
}
