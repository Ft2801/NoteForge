package com.noteforge.app.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

enum class NoteFilter {
    ALL,
    PINNED,
    MASSIVE,
    TXT,
    MD,
    CODE
}

class NotesDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    companion object {
        const val DATABASE_NAME = "noteforge.db"
        const val DATABASE_VERSION = 1

        const val TABLE_NOTES = "notes"
        const val COL_ID = "_id"
        const val COL_TITLE = "title"
        const val COL_PREVIEW = "preview"
        const val COL_SIZE_BYTES = "size_bytes"
        const val COL_CHAR_COUNT = "char_count"
        const val COL_WORD_COUNT = "word_count"
        const val COL_LINE_COUNT = "line_count"
        const val COL_EXTENSION = "extension"
        const val COL_IS_PINNED = "is_pinned"
        const val COL_TAGS = "tags"
        const val COL_CREATED_AT = "created_at"
        const val COL_UPDATED_AT = "updated_at"
    }

    override fun onCreate(db: SQLiteDatabase) {
        val createTable = """
            CREATE TABLE $TABLE_NOTES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_TITLE TEXT NOT NULL,
                $COL_PREVIEW TEXT NOT NULL,
                $COL_SIZE_BYTES INTEGER NOT NULL DEFAULT 0,
                $COL_CHAR_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_WORD_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_LINE_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_EXTENSION TEXT NOT NULL DEFAULT 'txt',
                $COL_IS_PINNED INTEGER NOT NULL DEFAULT 0,
                $COL_TAGS TEXT NOT NULL DEFAULT '',
                $COL_CREATED_AT INTEGER NOT NULL,
                $COL_UPDATED_AT INTEGER NOT NULL
            );
        """.trimIndent()
        db.execSQL(createTable)

        // Performance indices for fast ordering & filtering
        db.execSQL("CREATE INDEX idx_pinned_updated ON $TABLE_NOTES ($COL_IS_PINNED DESC, $COL_UPDATED_AT DESC);")
        db.execSQL("CREATE INDEX idx_extension ON $TABLE_NOTES ($COL_EXTENSION);")
        db.execSQL("CREATE INDEX idx_size ON $TABLE_NOTES ($COL_SIZE_BYTES);")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_NOTES")
        onCreate(db)
    }

    fun insertNote(note: Note): Long {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_TITLE, note.title)
            put(COL_PREVIEW, note.preview)
            put(COL_SIZE_BYTES, note.sizeBytes)
            put(COL_CHAR_COUNT, note.charCount)
            put(COL_WORD_COUNT, note.wordCount)
            put(COL_LINE_COUNT, note.lineCount)
            put(COL_EXTENSION, note.extension.lowercase().removePrefix("."))
            put(COL_IS_PINNED, if (note.isPinned) 1 else 0)
            put(COL_TAGS, note.tags)
            put(COL_CREATED_AT, note.createdAt)
            put(COL_UPDATED_AT, note.updatedAt)
        }
        return db.insert(TABLE_NOTES, null, values)
    }

    fun updateNote(note: Note): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_TITLE, note.title)
            put(COL_PREVIEW, note.preview)
            put(COL_SIZE_BYTES, note.sizeBytes)
            put(COL_CHAR_COUNT, note.charCount)
            put(COL_WORD_COUNT, note.wordCount)
            put(COL_LINE_COUNT, note.lineCount)
            put(COL_EXTENSION, note.extension.lowercase().removePrefix("."))
            put(COL_IS_PINNED, if (note.isPinned) 1 else 0)
            put(COL_TAGS, note.tags)
            put(COL_UPDATED_AT, note.updatedAt)
        }
        return db.update(TABLE_NOTES, values, "$COL_ID = ?", arrayOf(note.id.toString()))
    }

    fun togglePin(id: Long, isPinned: Boolean): Int {
        val db = writableDatabase
        val values = ContentValues().apply {
            put(COL_IS_PINNED, if (isPinned) 1 else 0)
            put(COL_UPDATED_AT, System.currentTimeMillis())
        }
        return db.update(TABLE_NOTES, values, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun deleteNote(id: Long): Int {
        val db = writableDatabase
        return db.delete(TABLE_NOTES, "$COL_ID = ?", arrayOf(id.toString()))
    }

    fun getNoteById(id: Long): Note? {
        val db = readableDatabase
        val cursor = db.query(
            TABLE_NOTES, null, "$COL_ID = ?",
            arrayOf(id.toString()), null, null, null
        )
        return cursor.use {
            if (it.moveToFirst()) cursorToNote(it) else null
        }
    }

    fun getNotes(query: String = "", filter: NoteFilter = NoteFilter.ALL): List<Note> {
        val db = readableDatabase
        val selectionParts = mutableListOf<String>()
        val selectionArgs = mutableListOf<String>()

        if (query.isNotBlank()) {
            val escapedQuery = "%${query.trim()}%"
            selectionParts.add("($COL_TITLE LIKE ? OR $COL_PREVIEW LIKE ? OR $COL_TAGS LIKE ? OR $COL_EXTENSION LIKE ?)")
            selectionArgs.add(escapedQuery)
            selectionArgs.add(escapedQuery)
            selectionArgs.add(escapedQuery)
            selectionArgs.add(escapedQuery)
        }

        when (filter) {
            NoteFilter.PINNED -> selectionParts.add("$COL_IS_PINNED = 1")
            NoteFilter.MASSIVE -> selectionParts.add("$COL_SIZE_BYTES >= ${100 * 1024}")
            NoteFilter.TXT -> selectionParts.add("$COL_EXTENSION = 'txt'")
            NoteFilter.MD -> selectionParts.add("$COL_EXTENSION = 'md'")
            NoteFilter.CODE -> selectionParts.add("$COL_EXTENSION NOT IN ('txt', 'md')")
            NoteFilter.ALL -> {}
        }

        val selection = if (selectionParts.isEmpty()) null else selectionParts.joinToString(" AND ")
        val args = if (selectionArgs.isEmpty()) null else selectionArgs.toTypedArray()
        val orderBy = "$COL_IS_PINNED DESC, $COL_UPDATED_AT DESC"

        val notes = mutableListOf<Note>()
        val cursor = db.query(TABLE_NOTES, null, selection, args, null, null, orderBy)
        cursor.use {
            while (it.moveToNext()) {
                notes.add(cursorToNote(it))
            }
        }
        return notes
    }

    fun getTotalStorageBytes(): Long {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT SUM($COL_SIZE_BYTES) FROM $TABLE_NOTES", null)
        return cursor.use {
            if (it.moveToFirst()) it.getLong(0) else 0L
        }
    }

    fun getTotalNotesCount(): Int {
        val db = readableDatabase
        val cursor = db.rawQuery("SELECT COUNT(*) FROM $TABLE_NOTES", null)
        return cursor.use {
            if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    private fun cursorToNote(c: Cursor): Note {
        return Note(
            id = c.getLong(c.getColumnIndexOrThrow(COL_ID)),
            title = c.getString(c.getColumnIndexOrThrow(COL_TITLE)),
            preview = c.getString(c.getColumnIndexOrThrow(COL_PREVIEW)),
            sizeBytes = c.getLong(c.getColumnIndexOrThrow(COL_SIZE_BYTES)),
            charCount = c.getInt(c.getColumnIndexOrThrow(COL_CHAR_COUNT)),
            wordCount = c.getInt(c.getColumnIndexOrThrow(COL_WORD_COUNT)),
            lineCount = c.getInt(c.getColumnIndexOrThrow(COL_LINE_COUNT)),
            extension = c.getString(c.getColumnIndexOrThrow(COL_EXTENSION)),
            isPinned = c.getInt(c.getColumnIndexOrThrow(COL_IS_PINNED)) == 1,
            tags = c.getString(c.getColumnIndexOrThrow(COL_TAGS)),
            createdAt = c.getLong(c.getColumnIndexOrThrow(COL_CREATED_AT)),
            updatedAt = c.getLong(c.getColumnIndexOrThrow(COL_UPDATED_AT))
        )
    }
}
