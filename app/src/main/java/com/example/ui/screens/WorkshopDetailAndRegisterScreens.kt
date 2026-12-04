package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.GppGood
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.AVAILABLE_SERVICE_TAGS
import com.example.data.model.ReviewItem
import com.example.data.model.UZBEK_REGION_PRESETS
import com.example.data.model.WorkshopItem
import com.example.ui.components.QrCodeCanvas
import com.example.ui.theme.AmberGold
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.VerifiedEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WorkshopDetailScreen(
    workshop: WorkshopItem,
    reviews: List<ReviewItem>,
    currentUserId: String,
    onBack: () -> Unit,
    onEditWorkshop: (WorkshopItem) -> Unit,
    onOpenChat: (WorkshopItem) -> Unit,
    onOpenContract: (WorkshopItem) -> Unit,
    onOpenComplaint: (WorkshopItem) -> Unit,
    onSubmitReview: (rating: Int, comment: String, onDone: () -> Unit) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var showQrDialog by remember { mutableStateOf(false) }
    var selectedRating by rememberSaveable { mutableIntStateOf(5) }
    var reviewComment by rememberSaveable { mutableStateOf("") }
    val dateFmt = remember { SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.getDefault()) }

    if (showQrDialog) {
        val customBaseUrl = com.example.util.ApkDistributionHelper.getSavedApkDownloadUrl(context)
        val qrPayload = if (customBaseUrl != null) {
            customBaseUrl
        } else {
            "USTATOP|ID:${workshop.workshopCode}|NOM:${workshop.name}|TEL:${workshop.phone}|GPS:${"%.5f".format(workshop.latitude)},${"%.5f".format(workshop.longitude)}"
        }
        AlertDialog(
            onDismissRequest = { showQrDialog = false },
            title = { Text("Ustaxona ID & QR Kod") },
            text = {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    QrCodeCanvas(
                        payload = qrPayload,
                        modifier = Modifier.size(210.dp)
                    )
                    Text(
                        text = workshop.workshopCode,
                        style = MaterialTheme.typography.titleLarge,
                        color = SignalOrange
                    )
                    Text(
                        text = if (customBaseUrl != null) customBaseUrl else "${workshop.phone} · ${"%.4f".format(workshop.latitude)}, ${"%.4f".format(workshop.longitude)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "UstaTop Tasdiqlangan Ustaxona: ${workshop.name}\nID: ${workshop.workshopCode}\nTelefon: ${workshop.phone}\nManzil: ${workshop.address}\nGPS: ${workshop.latitude}, ${workshop.longitude}" +
                                    if (customBaseUrl != null) "\nAPK yuklab olish: $customBaseUrl" else ""
                            )
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Ustaxonani ulashish"))
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalOrange)
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Ulashish")
                }
            },
            dismissButton = {
                TextButton(onClick = { showQrDialog = false }) { Text("Yopish") }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(workshop.workshopCode, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                },
                actions = {
                    IconButton(onClick = { showQrDialog = true }, modifier = Modifier.testTag("detail_qr_button")) {
                        Icon(Icons.Filled.QrCode2, contentDescription = "QR kodni ko'rsatish")
                    }
                    if (workshop.ownerId == currentUserId) {
                        IconButton(
                            onClick = { onEditWorkshop(workshop) },
                            modifier = Modifier.testTag("detail_edit_workshop_button")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Ustaxonani tahrirlash")
                        }
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = workshop.name,
                                style = MaterialTheme.typography.headlineSmall,
                                modifier = Modifier.weight(1f)
                            )
                            if (workshop.verifiedDoc) {
                                Icon(
                                    Icons.Filled.Verified,
                                    contentDescription = "Rasmiy tasdiqlangan",
                                    tint = VerifiedEmerald,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Star, contentDescription = null, tint = AmberGold, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "%.1f (%d sharh)".format(workshop.averageRating, workshop.reviewCount),
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }
                            Text(
                                text = "•  %.1f km".format(workshop.distanceKm),
                                style = MaterialTheme.typography.titleSmall,
                                color = SignalOrange
                            )
                        }

                        Text(
                            text = "${workshop.region} · ${workshop.address}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (workshop.description.isNotBlank()) {
                            Text(text = workshop.description, style = MaterialTheme.typography.bodyMedium)
                        }

                        // Primary Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { onOpenContract(workshop) },
                                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_sign_contract_button")
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Qat'iy shartnoma")
                            }
                            OutlinedButton(
                                onClick = { onOpenChat(workshop) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("detail_chat_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Onlayn chat")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${workshop.phone}")))
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(workshop.phone, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { onOpenComplaint(workshop) },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                            ) {
                                Icon(
                                    Icons.Filled.ReportProblem,
                                    contentDescription = "Shikoyat yuborish",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Verified Legal Document Card
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = VerifiedEmerald.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.3f))
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.GppGood, contentDescription = null, tint = VerifiedEmerald)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Tasdiqlangan Hujjat va Litsenziya",
                                style = MaterialTheme.typography.titleMedium,
                                color = VerifiedEmerald
                            )
                        }
                        Text("Hujjat raqami: ${workshop.docNumber}", style = MaterialTheme.typography.bodyMedium)
                        Text("Bergan tashkilot: ${workshop.docAuthority}", style = MaterialTheme.typography.bodySmall)
                        Text(
                            "SHA-256 nazorat kodi: ${workshop.docHash}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Services & Registered Mechanics ("Ustalar")
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Xizmat turlari", style = MaterialTheme.typography.titleMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            workshop.services.forEach { svc ->
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(
                                        svc,
                                        style = MaterialTheme.typography.labelMedium,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Engineering, contentDescription = null, tint = SignalOrange)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "Ro'yxatdan o'tgan ustalar (${workshop.mechanics.size})",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        workshop.mechanics.forEach { mech ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Badge,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Text(mech, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }

            // Leave Rating & Review Form
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Baholash va sharh qoldirish", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            for (star in 1..5) {
                                IconButton(
                                    onClick = { selectedRating = star },
                                    modifier = Modifier.testTag("rating_star_$star")
                                ) {
                                    Icon(
                                        imageVector = if (star <= selectedRating) Icons.Filled.Star else Icons.Outlined.StarBorder,
                                        contentDescription = "$star yulduz",
                                        tint = AmberGold,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = reviewComment,
                            onValueChange = { reviewComment = it.take(600) },
                            label = { Text("Xizmat sifati haqida sharhingiz") },
                            minLines = 2,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("review_comment_input")
                        )
                        Button(
                            onClick = {
                                onSubmitReview(selectedRating, reviewComment) {
                                    reviewComment = ""
                                }
                            },
                            enabled = reviewComment.trim().length >= 2,
                            colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("submit_review_button")
                        ) {
                            Text("Bahoni saqlash ($selectedRating ★)")
                        }
                    }
                }
            }

            if (reviews.isNotEmpty()) {
                item {
                    Text("Foydalanuvchi sharhlari (${reviews.size})", style = MaterialTheme.typography.titleMedium)
                }
                items(reviews, key = { it.id }) { rev ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(rev.authorName, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "★".repeat(rev.rating),
                                    color = AmberGold,
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(rev.comment, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                text = dateFmt.format(Date(rev.createdAtMillis)) +
                                    if (!rev.syncedToCloud) " · Oflayn kesh" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RegisterWorkshopScreen(
    existing: WorkshopItem?,
    defaultLat: Double,
    defaultLng: Double,
    onBack: () -> Unit,
    onSave: (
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
        docUri: String
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var region by rememberSaveable { mutableStateOf(existing?.region ?: UZBEK_REGION_PRESETS.first().name) }
    var address by rememberSaveable { mutableStateOf(existing?.address ?: "") }
    var phone by rememberSaveable { mutableStateOf(existing?.phone ?: "+998 ") }
    var description by rememberSaveable { mutableStateOf(existing?.description ?: "") }
    var available24h by rememberSaveable { mutableStateOf(existing?.available24h ?: true) }
    var docNumber by rememberSaveable { mutableStateOf(existing?.docNumber ?: "") }
    var docAuthority by rememberSaveable { mutableStateOf(existing?.docAuthority ?: "Davlat Xizmatlari Markazi") }
    var docUriString by rememberSaveable { mutableStateOf(existing?.docUri ?: "") }
    var latText by rememberSaveable { mutableStateOf("%.5f".format(existing?.latitude ?: defaultLat)) }
    var lngText by rememberSaveable { mutableStateOf("%.5f".format(existing?.longitude ?: defaultLng)) }

    val selectedServices = remember {
        mutableStateListOf<String>().apply {
            addAll(existing?.services?.ifEmpty { listOf("Dvigatel ta'miri", "Vulkanizatsiya") }
                ?: listOf("Dvigatel ta'miri", "Vulkanizatsiya"))
        }
    }

    val mechanics = remember {
        mutableStateListOf<String>().apply {
            if (existing != null && existing.mechanics.isNotEmpty()) {
                addAll(existing.mechanics)
            }
        }
    }
    var newMechanicName by rememberSaveable { mutableStateOf("") }
    var newMechanicSpec by rememberSaveable { mutableStateOf("") }

    // Zero-permission Android Photo Picker for verified business license/certificate
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            docUriString = uri.toString()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (existing == null) "Yangi ustaxona qo'shish" else "Ustaxonani yangilash (${existing.workshopCode})"
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("register_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Orqaga")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Section 1: Basic Workshop Info
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("1. Ustaxona ma'lumotlari", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(120) },
                        label = { Text("Ustaxona nomi *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_workshop_name")
                    )
                    OutlinedTextField(
                        value = region,
                        onValueChange = { region = it.take(80) },
                        label = { Text("Hudud / Trassa *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it.take(200) },
                        label = { Text("Aniq manzil / km belgisi *") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_workshop_address")
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it.take(30) },
                        label = { Text("Dispetcher telefoni *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_workshop_phone")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = latText,
                            onValueChange = { latText = it.take(12) },
                            label = { Text("Kenglik (Lat)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = lngText,
                            onValueChange = { lngText = it.take(12) },
                            label = { Text("Uzunlik (Lng)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it.take(600) },
                        label = { Text("Qisqacha tavsif va jihozlar") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("24/7 shoshilinch chiqish mavjud", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = available24h, onCheckedChange = { available24h = it })
                    }
                }
            }

            // Section 2: Services
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("2. Ko'rsatiladigan xizmatlar", style = MaterialTheme.typography.titleMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AVAILABLE_SERVICE_TAGS.forEach { tag ->
                            val picked = selectedServices.contains(tag)
                            FilterChip(
                                selected = picked,
                                onClick = {
                                    if (picked) selectedServices.remove(tag) else selectedServices.add(tag)
                                },
                                label = { Text(tag) }
                            )
                        }
                    }
                }
            }

            // Section 3: Register Mechanics ("Ustalar")
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("3. Ustalar ro'yxati *", style = MaterialTheme.typography.titleMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = newMechanicName,
                            onValueChange = { newMechanicName = it.take(50) },
                            label = { Text("Usta F.I.Sh.") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("reg_mechanic_name")
                        )
                        OutlinedTextField(
                            value = newMechanicSpec,
                            onValueChange = { newMechanicSpec = it.take(40) },
                            label = { Text("Mutaxassisligi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (newMechanicName.isNotBlank()) {
                                val entry = if (newMechanicSpec.isNotBlank()) {
                                    "${newMechanicName.trim()} (${newMechanicSpec.trim()})"
                                } else {
                                    newMechanicName.trim()
                                }
                                mechanics.add(entry)
                                newMechanicName = ""
                                newMechanicSpec = ""
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_add_mechanic_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ustani ro'yxatga qo'shish")
                    }

                    mechanics.forEachIndexed { idx, mech ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(mech, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                                IconButton(onClick = { mechanics.removeAt(idx) }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Olib tashlash")
                                }
                            }
                        }
                    }
                }
            }

            // Section 4: Mandatory Verified Documents (Zero-Permission Photo Picker)
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, VerifiedEmerald.copy(alpha = 0.4f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Verified, contentDescription = null, tint = VerifiedEmerald)
                        Spacer(Modifier.width(8.dp))
                        Text("4. Tasdiqlangan hujjatlar (majburiy)", style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = docNumber,
                        onValueChange = { docNumber = it.take(80) },
                        label = { Text("Guvohnoma / Litsenziya raqami *") },
                        placeholder = { Text("Masalan: UZ-LIC-2026-0842") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_doc_number")
                    )
                    OutlinedTextField(
                        value = docAuthority,
                        onValueChange = { docAuthority = it.take(120) },
                        label = { Text("Tasdiqlagan organ *") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reg_pick_doc_photo_button")
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (docUriString.isBlank()) "Hujjat nusxasini yuklash (Photo Picker)" else "Hujjat rasmi biriktirildi ✓")
                    }
                    if (docUriString.isNotBlank()) {
                        AsyncImage(
                            model = Uri.parse(docUriString),
                            contentDescription = "Yuklangan tasdiqlangan hujjat",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(140.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                }
            }

            Button(
                onClick = {
                    val lat = latText.replace(",", ".").toDoubleOrNull() ?: defaultLat
                    val lng = lngText.replace(",", ".").toDoubleOrNull() ?: defaultLng
                    onSave(
                        name,
                        region,
                        address,
                        phone,
                        lat,
                        lng,
                        selectedServices.toList(),
                        mechanics.toList(),
                        description,
                        available24h,
                        docNumber,
                        docAuthority,
                        docUriString
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("reg_submit_workshop_button")
            ) {
                Text(
                    if (existing == null) "Ro'yxatdan o'tkazish va ID olish" else "O'zgarishlarni saqlash",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}
