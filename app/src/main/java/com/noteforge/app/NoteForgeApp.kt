package com.noteforge.app

import android.app.Application
import com.noteforge.app.data.NoteStorageManager
import com.noteforge.app.data.NotesDatabaseHelper

class NoteForgeApp : Application() {

    lateinit var database: NotesDatabaseHelper
        private set

    lateinit var storageManager: NoteStorageManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this
        database = NotesDatabaseHelper(this)
        storageManager = NoteStorageManager(this)
    }

    companion object {
        lateinit var instance: NoteForgeApp
            private set
    }
}
