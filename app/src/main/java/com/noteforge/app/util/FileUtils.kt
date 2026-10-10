package com.noteforge.app.util

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*

object FileUtils {

    val SUPPORTED_EXTENSIONS = listOf(
        "pdf", "txt", "md", "html", "css",
        "c", "cpp", "h", "java", "kt", "py", "js", "ts",
        "json", "xml", "csv", "sql", "sh", "bat", "ps1"
    )

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(Locale.getDefault(), "%.1f KB", bytes / 1024.0)
            bytes < 1024 * 1024 * 1024 -> String.format(Locale.getDefault(), "%.2f MB", bytes / (1024.0 * 1024.0))
            else -> String.format(Locale.getDefault(), "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
        }
    }

    fun formatDate(timestamp: Long): String {
        val now = Calendar.getInstance()
        val noteCal = Calendar.getInstance().apply { timeInMillis = timestamp }

        val isToday = now.get(Calendar.YEAR) == noteCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) == noteCal.get(Calendar.DAY_OF_YEAR)

        val isYesterday = now.get(Calendar.YEAR) == noteCal.get(Calendar.YEAR) &&
                now.get(Calendar.DAY_OF_YEAR) - noteCal.get(Calendar.DAY_OF_YEAR) == 1

        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

        return when {
            isToday -> "Oggi, ${timeFormat.format(Date(timestamp))}"
            isYesterday -> "Ieri, ${timeFormat.format(Date(timestamp))}"
            else -> {
                val fullFormat = SimpleDateFormat("d MMM yyyy, HH:mm", Locale.getDefault())
                fullFormat.format(Date(timestamp))
            }
        }
    }

    fun getMimeType(extension: String): String {
        val cleanExt = extension.lowercase().removePrefix(".")
        return when (cleanExt) {
            "pdf" -> "application/pdf"
            "txt", "text", "log" -> "text/plain"
            "md", "markdown" -> "text/markdown"
            "html", "htm" -> "text/html"
            "css" -> "text/css"
            "json" -> "application/json"
            "c" -> "text/x-csrc"
            "cpp", "cc", "cxx" -> "text/x-c++src"
            "h", "hpp" -> "text/x-chdr"
            "py" -> "text/x-python"
            "java" -> "text/x-java-source"
            "kt", "kts" -> "text/x-kotlin"
            "js" -> "application/javascript"
            "ts" -> "application/typescript"
            "sh", "bash" -> "application/x-sh"
            "bat" -> "application/x-bat"
            "ps1" -> "application/x-powershell"
            "csv" -> "text/csv"
            "xml" -> "text/xml"
            "sql" -> "application/sql"
            else -> "text/plain"
        }
    }

    fun estimateReadingTime(words: Int): String {
        val minutes = (words / 200.0).coerceAtLeast(0.1)
        return if (minutes < 1.0) {
            "< 1 min"
        } else {
            "~${Math.round(minutes)} min"
        }
    }

    fun computeSha256(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hashBytes = digest.digest(text.toByteArray(Charsets.UTF_8))
        return hashBytes.joinToString("") { "%02x".format(it) }
    }

    fun getFileNameFromUri(context: Context, uri: Uri): String? {
        if (uri.scheme == "content") {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIndex != -1) {
                        return cursor.getString(nameIndex)
                    }
                }
            }
        }
        return uri.path?.substringAfterLast('/')
    }
}
