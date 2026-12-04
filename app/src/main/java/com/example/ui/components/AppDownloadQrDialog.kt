package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.SignalOrange
import com.example.ui.theme.VerifiedEmerald
import com.example.util.ApkDistributionHelper

/**
 * APK Distribution & QR Code modal:
 * 1. Direct offline peer-to-peer `UstaTop.apk` sharing via FileProvider (Telegram/Bluetooth/Nearby Share)
 * 2. Real ISO/IEC 18004 camera-scannable QR code once the user pastes their hosted HTTPS APK link
 *    (e.g., Google Drive, GitHub Releases, or web hosting) — never displays a broken 404 link.
 */
@Composable
fun AppDownloadQrDialog(
    onDismiss: () -> Unit,
    onFeedback: (String) -> Unit = {}
) {
    val context = LocalContext.current
    var savedUrl by remember { mutableStateOf(ApkDistributionHelper.getSavedApkDownloadUrl(context)) }
    var draftUrl by rememberSaveable(savedUrl) { mutableStateOf(savedUrl.orEmpty()) }
    var statusText by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.QrCode2, contentDescription = null, tint = SignalOrange)
                Spacer(Modifier.width(8.dp))
                Text("APK ulashish va QR kod")
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Option 1: Direct Offline APK File Share (Works immediately without any external server!)
                Button(
                    onClick = {
                        val res = ApkDistributionHelper.shareInstalledApkFile(context)
                        res.fold(
                            onSuccess = {
                                statusText = "UstaTop.apk yuborishga tayyorlandi ✓"
                                onFeedback("UstaTop.apk fayli ulashish uchun tayyorlandi.")
                            },
                            onFailure = { err ->
                                statusText = err.message ?: "APK faylini ulashib bo'lmadi."
                            }
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VerifiedEmerald,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("qr_share_apk_file_button")
                ) {
                    Icon(Icons.Filled.Android, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("UstaTop.apk faylini ulashish", fontWeight = FontWeight.Bold)
                }

                // Option 2: Real Scannable QR Code for User's Hosted HTTPS APK Link
                if (savedUrl != null) {
                    val activeUrl = savedUrl!!
                    QrCodeCanvas(
                        payload = activeUrl,
                        modifier = Modifier
                            .size(216.dp)
                            .testTag("app_download_qr_canvas")
                    )

                    Text(
                        text = "Telefon kamerasi bilan skanerlang — APK yuklab olish havolasi ochiladi.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = activeUrl,
                            style = MaterialTheme.typography.labelSmall,
                            color = SignalOrange,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                ApkDistributionHelper.copyUrlToClipboard(context, activeUrl)
                                statusText = "APK havolasi nusxalandi ✓"
                                onFeedback("Yuklab olish havolasi nusxalandi.")
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_copy_link_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Nusxalash", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val opened = ApkDistributionHelper.openDownloadLinkInBrowser(context, activeUrl)
                                if (!opened) statusText = "Brauzerda ochib bo'lmadi."
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_open_link_button")
                        ) {
                            Icon(Icons.Filled.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Ochish", maxLines = 1)
                        }
                    }
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Link, contentDescription = null, tint = SignalOrange, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    "QR kod orqali yuklab olishni yoqish",
                                    style = MaterialTheme.typography.titleSmall
                                )
                            }
                            Text(
                                "1. AI Studio menyusidan APK faylini yuklab oling va Google Drive, GitHub Releases yoki saytingizga joylang.\n2. Olingan https:// havolani pastga kiriting — darhol skanerlanadigan QR kod yaratiladi.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = draftUrl,
                    onValueChange = { draftUrl = it.take(220) },
                    label = { Text("APK yuklab olish havolasi (https://...)") },
                    placeholder = { Text("https://github.com/.../UstaTop.apk") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("qr_custom_url_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (savedUrl != null) {
                        OutlinedButton(
                            onClick = {
                                ApkDistributionHelper.saveCustomDownloadUrl(context, "")
                                savedUrl = null
                                draftUrl = ""
                                statusText = "Havola tozalandi."
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Tozalash")
                        }
                    }
                    Button(
                        onClick = {
                            if (draftUrl.isNotBlank() && ApkDistributionHelper.saveCustomDownloadUrl(context, draftUrl)) {
                                savedUrl = ApkDistributionHelper.getSavedApkDownloadUrl(context)
                                statusText = "Skanerlanadigan QR kod tayyor ✓"
                            } else {
                                statusText = "Faqat to'g'ri https:// havola kiriting."
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("qr_save_custom_url_button")
                    ) {
                        Text("QR kod yaratish")
                    }
                }

                if (statusText != null) {
                    Text(
                        text = statusText!!,
                        style = MaterialTheme.typography.labelSmall,
                        color = VerifiedEmerald
                    )
                }
            }
        },
        confirmButton = {
            if (savedUrl != null) {
                Button(
                    onClick = { ApkDistributionHelper.shareDownloadLink(context, savedUrl!!) },
                    colors = ButtonDefaults.buttonColors(containerColor = SignalOrange),
                    modifier = Modifier.testTag("qr_share_link_button")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Linkni ulashish")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Yopish") }
        }
    )
}
