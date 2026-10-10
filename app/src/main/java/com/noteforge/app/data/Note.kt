package com.noteforge.app.data

data class Note(
    val id: Long = 0,
    val title: String,
    val preview: String,
    val sizeBytes: Long = 0,
    val charCount: Int = 0,
    val wordCount: Int = 0,
    val lineCount: Int = 0,
    val extension: String = "txt",
    val isPinned: Boolean = false,
    val tags: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isMassive: Boolean
        get() = sizeBytes >= 100 * 1024 // Considered massive if >= 100 KB (tens of thousands of words)

    val formattedExtension: String
        get() = if (extension.startsWith(".")) extension else ".$extension"
}
