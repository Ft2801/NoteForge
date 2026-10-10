package com.noteforge.app.data

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.*
import java.nio.charset.StandardCharsets

class NoteStorageManager(private val context: Context) {

    private val notesDir: File = File(context.filesDir, "notes_content").apply {
        if (!exists()) mkdirs()
    }

    private val exportDir: File = File(context.cacheDir, "exports").apply {
        if (!exists()) mkdirs()
    }

    private fun getFileForNote(id: Long): File {
        return File(notesDir, "note_$id.content")
    }

    suspend fun saveNoteContent(id: Long, content: String): ContentAnalysis = withContext(Dispatchers.IO) {
        val file = getFileForNote(id)
        val tempFile = File(notesDir, "note_${id}_tmp.content")

        var charCount = 0
        var wordCount = 0
        var lineCount = 0
        var inWord = false

        // Write atomically using a temporary file
        BufferedWriter(OutputStreamWriter(FileOutputStream(tempFile), StandardCharsets.UTF_8)).use { writer ->
            writer.write(content)
        }

        // Single-pass analysis
        for (i in content.indices) {
            val c = content[i]
            charCount++
            if (c == '\n') {
                lineCount++
            }
            if (c.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                wordCount++
            }
        }
        if (content.isNotEmpty() && !content.endsWith("\n")) {
            lineCount++
        }

        if (tempFile.exists()) {
            if (file.exists()) file.delete()
            tempFile.renameTo(file)
        }

        val sizeBytes = file.length()
        val preview = content.take(160).replace("\n", " ").trim()

        ContentAnalysis(
            sizeBytes = sizeBytes,
            charCount = charCount,
            wordCount = wordCount,
            lineCount = lineCount,
            preview = preview
        )
    }

    suspend fun readNoteContent(id: Long): String = withContext(Dispatchers.IO) {
        val file = getFileForNote(id)
        if (!file.exists()) return@withContext ""

        // Fast buffered read
        val stringBuilder = StringBuilder(minOf(file.length().toInt(), 2 * 1024 * 1024))
        BufferedReader(InputStreamReader(FileInputStream(file), StandardCharsets.UTF_8)).use { reader ->
            val buffer = CharArray(8192)
            var read: Int
            while (reader.read(buffer).also { read = it } != -1) {
                stringBuilder.append(buffer, 0, read)
            }
        }
        stringBuilder.toString()
    }

    suspend fun deleteNoteContent(id: Long) = withContext(Dispatchers.IO) {
        val file = getFileForNote(id)
        if (file.exists()) {
            file.delete()
        }
    }

    suspend fun prepareShareableFile(title: String, extension: String, content: String): Uri = withContext(Dispatchers.IO) {
        val sanitizedTitle = title.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "nota" }
        val ext = extension.removePrefix(".")
        val file = File(exportDir, "$sanitizedTitle.$ext")

        BufferedWriter(OutputStreamWriter(FileOutputStream(file), StandardCharsets.UTF_8)).use { writer ->
            writer.write(content)
        }

        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun copyToOutputStream(content: String, outputStream: OutputStream) = withContext(Dispatchers.IO) {
        BufferedWriter(OutputStreamWriter(outputStream, StandardCharsets.UTF_8)).use { writer ->
            writer.write(content)
            writer.flush()
        }
    }

    data class ContentAnalysis(
        val sizeBytes: Long,
        val charCount: Int,
        val wordCount: Int,
        val lineCount: Int,
        val preview: String
    )
}
