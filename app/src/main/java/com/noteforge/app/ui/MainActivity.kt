package com.noteforge.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.chip.ChipGroup
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton
import com.google.android.material.snackbar.Snackbar
import com.noteforge.app.NoteForgeApp
import com.noteforge.app.R
import com.noteforge.app.data.Note
import com.noteforge.app.data.NoteFilter
import com.noteforge.app.util.FileUtils
import com.noteforge.app.util.MassiveNoteGenerator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader

class MainActivity : AppCompatActivity() {

    private lateinit var rvNotes: RecyclerView
    private lateinit var etSearch: EditText
    private lateinit var btnClearSearch: ImageView
    private lateinit var chipGroupFilters: ChipGroup
    private lateinit var layoutEmptyState: View
    private lateinit var btnEmptyCreate: View
    private lateinit var btnEmptyGenerateSample: View
    private lateinit var fabAddNote: ExtendedFloatingActionButton
    private lateinit var progressBar: ProgressBar
    private lateinit var tvStorageSummary: TextView
    private lateinit var btnImportFile: ImageView
    private lateinit var btnQuickSample: ImageView

    private lateinit var adapter: NotesAdapter

    private var currentFilter = NoteFilter.ALL
    private var currentSearchQuery = ""
    private var searchJob: Job? = null

    // For SAF export
    private var pendingSafAction: (suspend (Uri) -> Unit)? = null
    private val safExportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) {
            val action = pendingSafAction
            pendingSafAction = null
            if (action != null) {
                lifecycleScope.launch {
                    try {
                        action(uri)
                        Toast.makeText(this@MainActivity, "File salvato", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this@MainActivity, "Errore salvataggio: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    // For importing files via Storage Access Framework
    private val safImportLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importFileFromUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        initViews()
        setupRecyclerView()
        setupListeners()
        handleIncomingIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        loadNotes()
    }

    private fun initViews() {
        rvNotes = findViewById(R.id.rvNotes)
        etSearch = findViewById(R.id.etSearch)
        btnClearSearch = findViewById(R.id.btnClearSearch)
        chipGroupFilters = findViewById(R.id.chipGroupFilters)
        layoutEmptyState = findViewById(R.id.layoutEmptyState)
        btnEmptyCreate = findViewById(R.id.btnEmptyCreate)
        btnEmptyGenerateSample = findViewById(R.id.btnEmptyGenerateSample)
        fabAddNote = findViewById(R.id.fabAddNote)
        progressBar = findViewById(R.id.progressBar)
        tvStorageSummary = findViewById(R.id.tvStorageSummary)
        btnImportFile = findViewById(R.id.btnImportFile)
        btnQuickSample = findViewById(R.id.btnQuickSample)
    }

    private fun setupRecyclerView() {
        adapter = NotesAdapter(
            onNoteClick = { note ->
                val intent = Intent(this, NoteEditorActivity::class.java).apply {
                    putExtra(NoteEditorActivity.EXTRA_NOTE_ID, note.id)
                }
                startActivity(intent)
            },
            onPinClick = { note ->
                lifecycleScope.launch {
                    val newPinState = !note.isPinned
                    withContext(Dispatchers.IO) {
                        NoteForgeApp.instance.database.togglePin(note.id, newPinState)
                    }
                    loadNotes()
                }
            },
            onCopyClick = { note ->
                lifecycleScope.launch {
                    val content = withContext(Dispatchers.IO) {
                        NoteForgeApp.instance.storageManager.readNoteContent(note.id)
                    }
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    val clip = ClipData.newPlainText(note.title, content)
                    clipboard.setPrimaryClip(clip)
                    Toast.makeText(this@MainActivity, "Copiati ${content.length} caratteri negli appunti", Toast.LENGTH_SHORT).show()
                }
            },
            onExportClick = { note ->
                ExportDialogHelper.showExportDialog(
                    activity = this,
                    scope = lifecycleScope,
                    note = note,
                    contentSupplier = {
                        NoteForgeApp.instance.storageManager.readNoteContent(note.id)
                    },
                    onSafSaveRequested = { filename, _, saveAction ->
                        pendingSafAction = saveAction
                        safExportLauncher.launch(filename)
                    }
                )
            },
            onDuplicateClick = { note ->
                lifecycleScope.launch {
                    val content = withContext(Dispatchers.IO) {
                        NoteForgeApp.instance.storageManager.readNoteContent(note.id)
                    }
                    val duplicatedNote = note.copy(
                        id = 0,
                        title = "${note.title} (Copia)",
                        createdAt = System.currentTimeMillis(),
                        updatedAt = System.currentTimeMillis()
                    )
                    val newId = withContext(Dispatchers.IO) {
                        NoteForgeApp.instance.database.insertNote(duplicatedNote)
                    }
                    withContext(Dispatchers.IO) {
                        NoteForgeApp.instance.storageManager.saveNoteContent(newId, content)
                    }
                    loadNotes()
                    Toast.makeText(this@MainActivity, "Nota duplicata", Toast.LENGTH_SHORT).show()
                }
            },
            onDeleteClick = { note ->
                deleteNoteWithUndo(note)
            }
        )

        rvNotes.layoutManager = LinearLayoutManager(this)
        rvNotes.adapter = adapter
    }

    private fun setupListeners() {
        fabAddNote.setOnClickListener {
            startActivity(Intent(this, NoteEditorActivity::class.java))
        }

        btnEmptyCreate.setOnClickListener {
            startActivity(Intent(this, NoteEditorActivity::class.java))
        }

        btnEmptyGenerateSample.setOnClickListener {
            generateMassiveSampleNote()
        }

        btnQuickSample.setOnClickListener {
            generateMassiveSampleNote()
        }

        btnImportFile.setOnClickListener {
            safImportLauncher.launch(arrayOf("text/*", "application/*"))
        }

        btnClearSearch.setOnClickListener {
            etSearch.text.clear()
            btnClearSearch.visibility = View.GONE
        }

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString().orEmpty().trim()
                btnClearSearch.isVisible = query.isNotEmpty()
                searchJob?.cancel()
                searchJob = lifecycleScope.launch {
                    delay(250)
                    currentSearchQuery = query
                    loadNotes()
                }
            }
        })

        chipGroupFilters.setOnCheckedChangeListener { _, checkedId ->
            currentFilter = when (checkedId) {
                R.id.chipPinned -> NoteFilter.PINNED
                R.id.chipMassive -> NoteFilter.MASSIVE
                R.id.chipTxt -> NoteFilter.TXT
                R.id.chipMd -> NoteFilter.MD
                R.id.chipCode -> NoteFilter.CODE
                else -> NoteFilter.ALL
            }
            loadNotes()
        }
    }

    private fun loadNotes() {
        lifecycleScope.launch {
            val notes = withContext(Dispatchers.IO) {
                NoteForgeApp.instance.database.getNotes(currentSearchQuery, currentFilter)
            }
            val totalBytes = withContext(Dispatchers.IO) {
                NoteForgeApp.instance.database.getTotalStorageBytes()
            }
            val totalCount = withContext(Dispatchers.IO) {
                NoteForgeApp.instance.database.getTotalNotesCount()
            }

            adapter.submitList(notes)
            layoutEmptyState.isVisible = notes.isEmpty()
            rvNotes.isVisible = notes.isNotEmpty()

            val notesLabel = if (totalCount == 1) "nota" else "note"
            tvStorageSummary.text = "$totalCount $notesLabel | ${FileUtils.formatFileSize(totalBytes)} archiviati"
        }
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        val action = intent.action
        val type = intent.type

        if (Intent.ACTION_SEND == action && type != null) {
            if ("text/plain" == type) {
                val sharedText = intent.getStringExtra(Intent.EXTRA_TEXT)
                val sharedTitle = intent.getStringExtra(Intent.EXTRA_SUBJECT) ?: "Nota condivisa"
                if (!sharedText.isNullOrBlank()) {
                    saveImportedText(sharedTitle, "txt", sharedText)
                }
            } else {
                val streamUri = intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                if (streamUri != null) {
                    importFileFromUri(streamUri)
                }
            }
        } else if (Intent.ACTION_VIEW == action && intent.data != null) {
            intent.data?.let { importFileFromUri(it) }
        }
    }

    private fun importFileFromUri(uri: Uri) {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val rawFileName = FileUtils.getFileNameFromUri(this@MainActivity, uri) ?: "file_importato.txt"
                val extension = rawFileName.substringAfterLast('.', "txt")
                val title = rawFileName.substringBeforeLast('.')

                val content = withContext(Dispatchers.IO) {
                    val sb = StringBuilder()
                    contentResolver.openInputStream(uri)?.use { inputStream ->
                        BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8)).use { reader ->
                            val buffer = CharArray(8192)
                            var read: Int
                            while (reader.read(buffer).also { read = it } != -1) {
                                sb.append(buffer, 0, read)
                            }
                        }
                    }
                    sb.toString()
                }

                saveImportedText(title, extension, content)
                Toast.makeText(this@MainActivity, "File '$rawFileName' importato", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Errore importazione: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                progressBar.visibility = View.GONE
            }
        }
    }

    private fun saveImportedText(title: String, extension: String, content: String) {
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val analysis = NoteForgeApp.instance.storageManager.saveNoteContent(0, content)
                val newNote = Note(
                    title = title,
                    preview = analysis.preview,
                    sizeBytes = analysis.sizeBytes,
                    charCount = analysis.charCount,
                    wordCount = analysis.wordCount,
                    lineCount = analysis.lineCount,
                    extension = extension
                )
                val newId = NoteForgeApp.instance.database.insertNote(newNote)
                NoteForgeApp.instance.storageManager.saveNoteContent(newId, content)
            }
            loadNotes()
        }
    }

    private fun deleteNoteWithUndo(note: Note) {
        lifecycleScope.launch {
            val content = withContext(Dispatchers.IO) {
                NoteForgeApp.instance.storageManager.readNoteContent(note.id)
            }

            withContext(Dispatchers.IO) {
                NoteForgeApp.instance.database.deleteNote(note.id)
            }
            loadNotes()

            Snackbar.make(rvNotes, "Nota '${note.title}' eliminata", Snackbar.LENGTH_LONG)
                .setAction("Annulla") {
                    lifecycleScope.launch {
                        val restoredId = withContext(Dispatchers.IO) {
                            NoteForgeApp.instance.database.insertNote(note)
                        }
                        withContext(Dispatchers.IO) {
                            NoteForgeApp.instance.storageManager.saveNoteContent(restoredId, content)
                        }
                        loadNotes()
                    }
                }
                .show()
        }
    }

    private fun generateMassiveSampleNote() {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch {
            withContext(Dispatchers.IO) {
                val content = MassiveNoteGenerator.generateMassiveNoteContent(3500)
                val analysis = NoteForgeApp.instance.storageManager.saveNoteContent(0, content)

                val note = Note(
                    title = "Log di Sistema Benchmark (Massive)",
                    preview = analysis.preview,
                    sizeBytes = analysis.sizeBytes,
                    charCount = analysis.charCount,
                    wordCount = analysis.wordCount,
                    lineCount = analysis.lineCount,
                    extension = "log",
                    isPinned = true,
                    tags = "benchmark,log,massive"
                )
                val newId = NoteForgeApp.instance.database.insertNote(note)
                NoteForgeApp.instance.storageManager.saveNoteContent(newId, content)
            }

            progressBar.visibility = View.GONE
            Toast.makeText(this@MainActivity, "Nota di benchmark generata", Toast.LENGTH_SHORT).show()
            loadNotes()
        }
    }
}
