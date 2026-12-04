package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessageItem
import com.example.data.model.VehicleItem
import com.example.data.model.WorkshopItem
import com.example.ui.theme.AmberGold
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.VerifiedEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContractSigningScreen(
    workshop: WorkshopItem,
    vehicles: List<VehicleItem>,
    signerDefaultName: String,
    onBack: () -> Unit,
    onSignContract: (
        mechanicName: String,
        vehicleSummary: String,
        issueSummary: String,
        agreedFeeUzs: Long,
        signerName: String,
        signaturePoints: Int
    ) -> Unit
) {
    BackHandler(onBack = onBack)

    var selectedMechanic by rememberSaveable {
        mutableStateOf(workshop.mechanics.firstOrNull() ?: "Navbatchi Usta")
    }
    var selectedVehicle by rememberSaveable {
        mutableStateOf(
            vehicles.firstOrNull()?.let { "${it.make} ${it.model} (${it.year})" } ?: ""
        )
    }
    var issueSummary by rememberSaveable { mutableStateOf("") }
    var feeText by rememberSaveable { mutableStateOf("250000") }
    var signerName by rememberSaveable { mutableStateOf(signerDefaultName) }
    var workshopClauseChecked by rememberSaveable { mutableStateOf(false) }
    var userClauseChecked by rememberSaveable { mutableStateOf(false) }

    val signatureStrokes = remember { mutableStateListOf<List<Offset>>() }
    var activeStroke by remember { mutableStateOf<List<Offset>>(emptyList()) }
    val totalPoints = signatureStrokes.sumOf { it.size } + activeStroke.size

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Qat'iy Xizmat Shartnomasi") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("contract_back_button")) {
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
            // Mutual Legal Binding Header
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SignalOrange.copy(alpha = 0.09f)),
                border = BorderStroke(1.dp, SignalOrange.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Gavel, contentDescription = null, tint = SignalOrange)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "Ikki tomonlama qat'iy majburiyat",
                            style = MaterialTheme.typography.titleMedium,
                            color = SignalOrange
                        )
                    }
                    Text(
                        "Ustaxona: ${workshop.name} (${workshop.workshopCode})\nLitsenziya: ${workshop.docNumber}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            // Party 1 & Party 2 Mandatory Clauses
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = workshopClauseChecked,
                            onCheckedChange = { workshopClauseChecked = it },
                            modifier = Modifier.testTag("contract_workshop_clause_checkbox")
                        )
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Text(
                                "1-Tomon (Ustaxona / Usta) qat'iy majburiyati",
                                style = MaterialTheme.typography.titleSmall,
                                color = VerifiedEmerald
                            )
                            Text(
                                "Ustaxona va biriktirilgan usta har qanday ob-havo, tog' yoki cho'l yo'l sharoitida ham belgilangan GPS manzilga yetib borishni, kelishilgan narxni asossiz oshirmaslikni va sifatli ta'mirni kafolatlaydi. Aks holda reyting pasaytiriladi va jarima qo'llanadi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.Top) {
                        Checkbox(
                            checked = userClauseChecked,
                            onCheckedChange = { userClauseChecked = it },
                            modifier = Modifier.testTag("contract_user_clause_checkbox")
                        )
                        Column(modifier = Modifier.padding(top = 10.dp)) {
                            Text(
                                "2-Tomon (Foydalanuvchi) qat'iy majburiyati",
                                style = MaterialTheme.typography.titleSmall,
                                color = SignalOrange
                            )
                            Text(
                                "Foydalanuvchi aniq joylashuv va nosozlik ma'lumotini taqdim etadi, usta yo'lga chiqqandan so'ng buyurtmani asossiz bekor qilmaydi hamda bajarilgan xizmat va kelishilgan yo'l haqini to'liq to'lash majburiyatini oladi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Contract Parameters
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Shartnoma tafsilotlari", style = MaterialTheme.typography.titleMedium)

                    if (workshop.mechanics.isNotEmpty()) {
                        Text("Mas'ul usta:", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            workshop.mechanics.forEach { mech ->
                                FilterChip(
                                    selected = selectedMechanic == mech,
                                    onClick = { selectedMechanic = mech },
                                    label = { Text(mech.substringBefore(" (")) }
                                )
                            }
                        }
                    }

                    if (vehicles.isNotEmpty()) {
                        Text("Shifrlangan garajdan avtomobil:", style = MaterialTheme.typography.labelMedium)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            vehicles.forEach { v ->
                                val label = "${v.make} ${v.model} (${v.year})"
                                FilterChip(
                                    selected = selectedVehicle == label,
                                    onClick = { selectedVehicle = label },
                                    label = { Text(label) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = selectedVehicle,
                        onValueChange = { selectedVehicle = it.take(120) },
                        label = { Text("Avtomobil rusumi va yili") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = issueSummary,
                        onValueChange = { issueSummary = it.take(500) },
                        label = { Text("Nosozlik tavsifi *") },
                        placeholder = { Text("Masalan: G'ildirak yorildi va dvigatel qizib ketdi") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contract_issue_input")
                    )
                    OutlinedTextField(
                        value = feeText,
                        onValueChange = { feeText = it.filter { ch -> ch.isDigit() }.take(9) },
                        label = { Text("Kelishilgan chaqiruv/xizmat haqi (so'm)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = signerName,
                        onValueChange = { signerName = it.take(100) },
                        label = { Text("Imzolovchi F.I.Sh.") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Interactive Finger-Drawn Digital Signature Pad
            Card(shape = RoundedCornerShape(20.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = VerifiedEmerald)
                            Spacer(Modifier.width(6.dp))
                            Text("Elektron imzo (SHA-256)", style = MaterialTheme.typography.titleMedium)
                        }
                        IconButton(
                            onClick = {
                                signatureStrokes.clear()
                                activeStroke = emptyList()
                            },
                            modifier = Modifier.testTag("contract_clear_signature")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = "Imzoni tozalash")
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(150.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFFF8FAFC))
                            .pointerInput(Unit) {
                                detectDragGestures(
                                    onDragStart = { start -> activeStroke = listOf(start) },
                                    onDragEnd = {
                                        if (activeStroke.isNotEmpty()) {
                                            signatureStrokes.add(activeStroke)
                                            activeStroke = emptyList()
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        activeStroke = activeStroke + change.position
                                    }
                                )
                            }
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val all = signatureStrokes + listOf(activeStroke)
                            all.forEach { pts ->
                                if (pts.size > 1) {
                                    val path = Path().apply {
                                        moveTo(pts.first().x, pts.first().y)
                                        for (i in 1 until pts.size) {
                                            lineTo(pts[i].x, pts[i].y)
                                        }
                                    }
                                    drawPath(
                                        path = path,
                                        color = Color(0xFF0F172A),
                                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                    )
                                }
                            }
                        }
                        if (totalPoints == 0) {
                            Text(
                                text = "Shu yerga barmog'ingiz bilan imzo cheking",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF64748B),
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val fee = feeText.toLongOrNull() ?: 0L
                    onSignContract(
                        selectedMechanic,
                        selectedVehicle,
                        issueSummary,
                        fee,
                        signerName,
                        totalPoints
                    )
                },
                enabled = workshopClauseChecked && userClauseChecked && issueSummary.trim().length >= 3 && totalPoints >= 4,
                colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_sign_contract_button")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Shartnomani imzolash va chaqirish", fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
fun OnlineChatScreen(
    workshops: List<WorkshopItem>,
    activeWorkshopId: String?,
    messages: List<ChatMessageItem>,
    isOnline: Boolean,
    userLat: Double,
    userLng: Double,
    onSelectChatWorkshop: (String) -> Unit,
    onSendMessage: (WorkshopItem, String, Boolean) -> Unit,
    onOpenContract: (WorkshopItem) -> Unit
) {
    val context = LocalContext.current
    val currentWorkshop = workshops.firstOrNull { it.id == activeWorkshopId } ?: workshops.firstOrNull()
    var draftText by rememberSaveable { mutableStateOf("") }
    var attachGps by rememberSaveable { mutableStateOf(true) }
    val timeFmt = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }

    val quickTemplates = listOf(
        "G'ildirak yorildi, yordam kerak",
        "Dvigatel o'chib qoldi",
        "Evakuator zarur",
        "Akkumulyator o'tirdi"
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Workshop Thread Selector Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            workshops.forEach { ws ->
                FilterChip(
                    selected = ws.id == currentWorkshop?.id,
                    onClick = { onSelectChatWorkshop(ws.id) },
                    label = { Text("${ws.name.take(18)} (${ws.workshopCode.takeLast(3)})") }
                )
            }
        }

        if (currentWorkshop == null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Chat boshlash uchun ustaxona tanlang")
            }
            return
        }

        // Active Workshop Quick Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(currentWorkshop.name, style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (isOnline) "Onlayn chat faol · ${currentWorkshop.phone}" else "Oflayn navbat · Qo'ng'iroq qilish tavsiya etiladi",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOnline) VerifiedEmerald else AmberGold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${currentWorkshop.phone}")))
                        }
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = "Qo'ng'iroq qilish", tint = VerifiedEmerald)
                    }
                    OutlinedButton(
                        onClick = { onOpenContract(currentWorkshop) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text("Shartnoma", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // Messages List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Tezkor dispetcher aloqasi", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Internet bor paytda xabar darhol yetkaziladi. Oflayn holatda yozilgan xabarlar saqlanib, tarmoq paydo bo'lishi bilan avtomatik yuboriladi.",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val isUser = msg.senderRole == "USER"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (isUser) SignalOrange else MaterialTheme.colorScheme.surface,
                        contentColor = if (isUser) Color.White else MaterialTheme.colorScheme.onSurface,
                        shape = RoundedCornerShape(
                            topStart = 18.dp,
                            topEnd = 18.dp,
                            bottomStart = if (isUser) 18.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 18.dp
                        ),
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth(0.84f)
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = msg.senderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isUser) Color.White.copy(alpha = 0.85f) else SignalOrange
                            )
                            Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                            if (msg.attachedCoords.isNotBlank()) {
                                Surface(
                                    color = Color.Black.copy(alpha = 0.18f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("GPS: ${msg.attachedCoords}", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = timeFmt.format(Date(msg.createdAtMillis)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isUser) Color.White.copy(alpha = 0.8f) else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.width(4.dp))
                                Icon(
                                    imageVector = if (msg.syncedToCloud) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                                    contentDescription = if (msg.syncedToCloud) "Sinxronlangan" else "Oflayn navbatda",
                                    modifier = Modifier.size(14.dp),
                                    tint = if (isUser) Color.White.copy(alpha = 0.85f) else AmberGold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Emergency Phrases
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickTemplates.forEach { preset ->
                FilterChip(
                    selected = false,
                    onClick = { onSendMessage(currentWorkshop, preset, attachGps) },
                    label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                )
            }
        }

        // Composer Row
        Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = attachGps,
                        onClick = { attachGps = !attachGps },
                        leadingIcon = { Icon(Icons.Filled.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = {
                            Text(
                                if (attachGps) "GPS qo'shish (%.3f, %.3f)".format(userLat, userLng) else "GPSsiz",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = draftText,
                        onValueChange = { draftText = it.take(1000) },
                        placeholder = { Text("Ustaxonaga xabar yozing...") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_message_input")
                    )
                    Button(
                        onClick = {
                            if (draftText.isNotBlank()) {
                                onSendMessage(currentWorkshop, draftText, attachGps)
                                draftText = ""
                            }
                        },
                        enabled = draftText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Yuborish")
                    }
                }
            }
        }
    }
}
