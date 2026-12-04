package com.example.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File

/**
 * Manages user-configured HTTPS APK download links and offline peer-to-peer
 * APK file sharing via Android FileProvider (zero storage permissions required).
 */
object ApkDistributionHelper {

    private const val PREFS_NAME = "ustatop_distribution_prefs"
    private const val KEY_CUSTOM_APK_URL = "custom_apk_download_url"

    fun getSavedApkDownloadUrl(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getString(KEY_CUSTOM_APK_URL, null)?.trim().orEmpty()
        return if (isValidHttpsUrl(saved)) saved else null
    }

    fun saveCustomDownloadUrl(context: Context, url: String): Boolean {
        val clean = url.trim()
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_CUSTOM_APK_URL).apply()
            return true
        }
        if (!isValidHttpsUrl(clean)) return false
        prefs.edit().putString(KEY_CUSTOM_APK_URL, clean).apply()
        return true
    }

    /**
     * Strictly allows only valid HTTPS URLs to prevent javascript:/file:/intent: injection.
     */
    fun isValidHttpsUrl(url: String): Boolean {
        if (url.length !in 12..220) return false
        val parsed = try {
            Uri.parse(url)
        } catch (_: Exception) {
            return false
        }
        return parsed.scheme.equals("https", ignoreCase = true) && !parsed.host.isNullOrBlank()
    }

    fun copyUrlToClipboard(context: Context, url: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("UstaTop APK havolasi", url))
    }

    fun shareDownloadLink(context: Context, url: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "UstaTop — Oflayn Ustaxona va Usta Ilovasi (APK)")
            putExtra(
                Intent.EXTRA_TEXT,
                "UstaTop Android ilovasini yuklab olish havolasi:\n$url"
            )
        }
        context.startActivity(Intent.createChooser(intent, "UstaTop APK havolasini ulashish"))
    }

    fun openDownloadLinkInBrowser(context: Context, url: String): Boolean {
        if (!isValidHttpsUrl(url)) return false
        return try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Copies this installed app's own APK into internal cache and shares it via FileProvider
     * so users can send `UstaTop.apk` directly via Telegram, Bluetooth, or Nearby Share even offline.
     */
    fun shareInstalledApkFile(context: Context): Result<Unit> {
        return try {
            val sourceApk = File(context.applicationInfo.sourceDir)
            if (!sourceApk.exists() || !sourceApk.canRead()) {
                return Result.failure(IllegalStateException("APK fayli topilmadi."))
            }
            val exportDir = File(context.cacheDir, "shared_apk").apply { mkdirs() }
            val outApk = File(exportDir, "UstaTop.apk")
            sourceApk.inputStream().use { input ->
                outApk.outputStream().use { output ->
                    input.copyTo(output)
                }
            }
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                outApk
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/vnd.android.package-archive"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "UstaTop.apk")
                putExtra(Intent.EXTRA_TEXT, "UstaTop — oflayn ustaxona va usta qidirish ilovasi (APK)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "UstaTop.apk faylini yuborish"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
