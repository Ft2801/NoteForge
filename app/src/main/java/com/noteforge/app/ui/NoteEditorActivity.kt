package com.noteforge.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.lifecycleScope
import com.noteforge.app.NoteForgeApp
import com.noteforge.app.R
import com.noteforge.app.data.Note
import com.noteforge.app.util.FileUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.*

class NoteEditorActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_NOTE_ID = "extra_note_id"
    }

    private var noteId: Long = 0L
    private var currentNote: Note? = null
    private var isPinned = false
    private var isReadOnly = false
    private var currentExtension = "txt"
    private var isMonospace = false
    private var isLineNumbersVisible = true

    // Search & replace state
    private val searchMatches = mutableListOf<Int>()
    private var currentMatchIndex = -1

    // Autosave job
    private var autosaveJob: Job? = null

    // Views
    private lateinit var etNoteTitle: EditText
    private lateinit var etNoteBody: EditText
    private lateinit var tvFormatSelector: TextView
    private lateinit var tvLineNumbers: TextView
    private lateinit var gutterDivider: View
    private lateinit var tvLiveStats: TextView
    private lateinit var tvAutosaveStatus: TextView
    private lateinit var bannerMassiveNote: View
    private lateinit var tvMassiveBannerText: TextView
    private lateinit var bannerReadOnlyMode: View

    private lateinit var btnToggleReadMode: ImageView
    private lateinit var btnTogglePin: ImageView
    private lateinit var btnExport: ImageView
    private lateinit var btnSave: ImageView

    // Secondary tool strip
    private lateinit var btnToggleSearch: ImageView
    private lateinit var btnTextUtilities: ImageView
    private lateinit var btnInspectDocument: ImageView
    private lateinit var btnCopyAll: ImageView
    private lateinit var btnToggleLineNumbers: ImageView
    private lateinit var btnToggleFont: ImageView

    // Search views
    private lateinit var layoutSearchReplace: View
    private lateinit var etSearchNote: EditText
    private lateinit var etReplaceNote: EditText
    private lateinit var tvMatchCounter: TextView
    private lateinit var btnPrevMatch: ImageView
    private lateinit var btnNextMatch: ImageView
    private lateinit var btnCloseSearch: ImageView
    private lateinit var btnReplaceOne: Button
    private lateinit var btnReplaceAll: Button

    // SAF
    private var pendingSafAction: (suspend (Uri) -> Unit)? = null
    private val safLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("*/*")) { uri ->
        if (uri != null) {
            val action = pendingSafAction
            pendingSafAction = null
            if (action != null) {
                lifecycleScope.launch {
                    try {
                        action(uri)
                        Toast.makeText(this@NoteEditorActivity, "File esportato", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Toast.makeText(this@NoteEditorActivity, "Errore durante il salvataggio: ${e.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_note_editor)

        noteId = intent.getLongExtra(EXTRA_NOTE_ID, 0L)

        initViews()
        setupListeners()
        loadNoteData()
    }

    private fun initViews() {
        val toolbar = findViewById<com.google.android.material.appbar.MaterialToolbar>(R.id.editorToolbar)
        toolbar.setNavigationOnClickListener { finish() }

        etNoteTitle = findViewById(R.id.etNoteTitle)
        etNoteBody = findViewById(R.id.etNoteBody)
        tvFormatSelector = findViewById(R.id.tvFormatSelector)
        tvLineNumbers = findViewById(R.id.tvLineNumbers)
        gutterDivider = findViewById(R.id.gutterDivider)
        tvLiveStats = findViewById(R.id.tvLiveStats)
        tvAutosaveStatus = findViewById(R.id.tvAutosaveStatus)
        bannerMassiveNote = findViewById(R.id.bannerMassiveNote)
        tvMassiveBannerText = findViewById(R.id.tvMassiveBannerText)
        bannerReadOnlyMode = findViewById(R.id.bannerReadOnlyMode)

        btnToggleReadMode = findViewById(R.id.btnToggleReadMode)
        btnTogglePin = findViewById(R.id.btnTogglePin)
        btnExport = findViewById(R.id.btnExport)
        btnSave = findViewById(R.id.btnSave)

        btnToggleSearch = findViewById(R.id.btnToggleSearch)
        btnTextUtilities = findViewById(R.id.btnTextUtilities)
        btnInspectDocument = findViewById(R.id.btnInspectDocument)
        btnCopyAll = findViewById(R.id.btnCopyAll)
        btnToggleLineNumbers = findViewById(R.id.btnToggleLineNumbers)
        btnToggleFont = findViewById(R.id.btnToggleFont)

        layoutSearchReplace = findViewById(R.id.layoutSearchReplace)
        etSearchNote = findViewById(R.id.etSearchNote)
        etReplaceNote = findViewById(R.id.etReplaceNote)
        tvMatchCounter = findViewById(R.id.tvMatchCounter)
        btnPrevMatch = findViewById(R.id.btnPrevMatch)
        btnNextMatch = findViewById(R.id.btnNextMatch)
        btnCloseSearch = findViewById(R.id.btnCloseSearch)
        btnReplaceOne = findViewById(R.id.btnReplaceOne)
        btnReplaceAll = findViewById(R.id.btnReplaceAll)
    }

    private fun setupListeners() {
        tvFormatSelector.setOnClickListener { showFormatPickerDialog() }

        btnToggleReadMode.setOnClickListener {
            toggleReadOnlyMode()
        }

        btnTogglePin.setOnClickListener {
            isPinned = !isPinned
            updatePinIcon()
            triggerAutosave()
        }

        btnToggleFont.setOnClickListener {
            isMonospace = !isMonospace
            val tf = if (isMonospace) Typeface.MONOSPACE else Typeface.SANS_SERIF
            etNoteBody.typeface = tf
            btnToggleFont.setColorFilter(
                ContextCompat.getColor(
                    this,
                    if (isMonospace) R.color.primary_indigo else R.color.text_secondary
                )
            )
        }

        btnToggleLineNumbers.setOnClickListener {
            isLineNumbersVisible = !isLineNumbersVisible
            tvLineNumbers.isVisible = isLineNumbersVisible
            gutterDivider.isVisible = isLineNumbersVisible
            btnToggleLineNumbers.setColorFilter(
                ContextCompat.getColor(
                    this,
                    if (isLineNumbersVisible) R.color.primary_indigo else R.color.text_secondary
                )
            )
        }

        btnToggleSearch.setOnClickListener {
            layoutSearchReplace.isVisible = !layoutSearchReplace.isVisible
            if (layoutSearchReplace.isVisible) {
                etSearchNote.requestFocus()
            }
        }

        btnTextUtilities.setOnClickListener {
            showTextUtilitiesDialog()
        }

        btnInspectDocument.setOnClickListener {
            showDocumentInspectorDialog()
        }

        btnCopyAll.setOnClickListener {
            val content = etNoteBody.text.toString()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText(etNoteTitle.text.toString(), content)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Copiati ${content.length} caratteri negli appunti", Toast.LENGTH_SHORT).show()
        }

        btnCloseSearch.setOnClickListener {
            layoutSearchReplace.visibility = View.GONE
            searchMatches.clear()
            currentMatchIndex = -1
            tvMatchCounter.text = ""
        }

        btnPrevMatch.setOnClickListener { navigateMatches(-1) }
        btnNextMatch.setOnClickListener { navigateMatches(1) }

        btnReplaceOne.setOnClickListener { replaceCurrentMatch() }
        btnReplaceAll.setOnClickListener { replaceAllMatches() }

        btnExport.setOnClickListener {
            val title = etNoteTitle.text.toString().ifBlank { "nota" }
            val dummyNote = currentNote?.copy(title = title, extension = currentExtension)
                ?: Note(title = title, preview = "", extension = currentExtension, updatedAt = System.currentTimeMillis())

            ExportDialogHelper.showExportDialog(
                activity = this,
                scope = lifecycleScope,
                note = dummyNote,
                contentSupplier = { etNoteBody.text.toString() },
                onSafSaveRequested = { filename, _, saveAction ->
                    pendingSafAction = saveAction
                    safLauncher.launch(filename)
                }
            )
        }

        btnSave.setOnClickListener {
            saveNoteImmediately()
        }

        // Live text changes
        etNoteBody.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                updateStatsAndGutters()
                triggerAutosave()
                if (layoutSearchReplace.isVisible && etSearchNote.text.isNotEmpty()) {
                    executeSearch(etSearchNote.text.toString())
                }
            }
        })

        etNoteTitle.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                triggerAutosave()
            }
        })

        etSearchNote.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun afterTextChanged(s: Editable?) {
                executeSearch(s?.toString().orEmpty())
            }
        })
    }

    private fun toggleReadOnlyMode() {
        isReadOnly = !isReadOnly
        if (isReadOnly) {
            etNoteBody.isFocusable = false
            etNoteBody.isFocusableInTouchMode = false
            etNoteTitle.isFocusable = false
            etNoteTitle.isFocusableInTouchMode = false
            bannerReadOnlyMode.visibility = View.VISIBLE
            btnToggleReadMode.setImageResource(R.drawable.ic_edit)
            btnToggleReadMode.setColorFilter(ContextCompat.getColor(this, R.color.primary_indigo))

            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(etNoteBody.windowToken, 0)
            Toast.makeText(this, "Modalità sola lettura attiva", Toast.LENGTH_SHORT).show()
        } else {
            etNoteBody.isFocusable = true
            etNoteBody.isFocusableInTouchMode = true
            etNoteTitle.isFocusable = true
            etNoteTitle.isFocusableInTouchMode = true
            bannerReadOnlyMode.visibility = View.GONE
            btnToggleReadMode.setImageResource(R.drawable.ic_visibility)
            btnToggleReadMode.setColorFilter(ContextCompat.getColor(this, R.color.text_secondary))
            Toast.makeText(this, "Modalità modifica attiva", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadNoteData() {
        if (noteId == 0L) {
            updateFormatPill("txt")
            updatePinIcon()
            updateStatsAndGutters()
            return
        }

        lifecycleScope.launch {
            val note = withContext(Dispatchers.IO) {
                NoteForgeApp.instance.database.getNoteById(noteId)
            }
            if (note != null) {
                currentNote = note
                isPinned = note.isPinned
                currentExtension = note.extension
                etNoteTitle.setText(note.title)
                updateFormatPill(currentExtension)
                updatePinIcon()

                if (note.isMassive) {
                    bannerMassiveNote.visibility = View.VISIBLE
                    tvMassiveBannerText.text = "Nota massiccia: ${FileUtils.formatFileSize(note.sizeBytes)} | Streaming I/O asincrono attivo"
                }

                val content = withContext(Dispatchers.IO) {
                    NoteForgeApp.instance.storageManager.readNoteContent(note.id)
                }
                etNoteBody.setText(content)
                updateStatsAndGutters()
            }
        }
    }

    private fun updateStatsAndGutters() {
        val text = etNoteBody.text
        val charCount = text.length
        val lineCount = if (charCount == 0) 1 else etNoteBody.lineCount.coerceAtLeast(1)

        var words = 0
        var inWord = false
        for (i in 0 until charCount) {
            val c = text[i]
            if (c.isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                words++
            }
        }

        val estimatedBytes = (charCount * 1.05).toLong()
        tvLiveStats.text = "$lineCount righe | $words parole | ${FileUtils.formatFileSize(estimatedBytes)}"

        if (isLineNumbersVisible) {
            val sb = java.lang.StringBuilder()
            for (i in 1..lineCount.coerceAtMost(5000)) {
                sb.append(i).append("\n")
            }
            tvLineNumbers.text = sb.toString()
        }
    }

    private fun triggerAutosave() {
        if (isReadOnly) return
        tvAutosaveStatus.text = "Modificato..."
        tvAutosaveStatus.setTextColor(ContextCompat.getColor(this, R.color.text_tertiary))

        autosaveJob?.cancel()
        autosaveJob = lifecycleScope.launch {
            delay(600)
            performSave()
        }
    }

    private fun saveNoteImmediately() {
        autosaveJob?.cancel()
        lifecycleScope.launch {
            performSave()
            Toast.makeText(this@NoteEditorActivity, "Nota salvata", Toast.LENGTH_SHORT).show()
        }
    }

    private suspend fun performSave() {
        val title = etNoteTitle.text.toString().trim()
        val body = etNoteBody.text.toString()

        if (title.isBlank() && body.isBlank() && noteId == 0L) {
            return
        }

        val displayTitle = title.ifBlank { "Nota senza titolo" }

        withContext(Dispatchers.IO) {
            if (noteId == 0L) {
                val analysis = NoteForgeApp.instance.storageManager.saveNoteContent(0, body)
                val newNote = Note(
                    title = displayTitle,
                    preview = analysis.preview,
                    sizeBytes = analysis.sizeBytes,
                    charCount = analysis.charCount,
                    wordCount = analysis.wordCount,
                    lineCount = analysis.lineCount,
                    extension = currentExtension,
                    isPinned = isPinned
                )
                noteId = NoteForgeApp.instance.database.insertNote(newNote)
                NoteForgeApp.instance.storageManager.saveNoteContent(noteId, body)
                currentNote = newNote.copy(id = noteId)
            } else {
                val analysis = NoteForgeApp.instance.storageManager.saveNoteContent(noteId, body)
                val updatedNote = (currentNote ?: Note(id = noteId, title = displayTitle, preview = "")).copy(
                    id = noteId,
                    title = displayTitle,
                    preview = analysis.preview,
                    sizeBytes = analysis.sizeBytes,
                    charCount = analysis.charCount,
                    wordCount = analysis.wordCount,
                    lineCount = analysis.lineCount,
                    extension = currentExtension,
                    isPinned = isPinned,
                    updatedAt = System.currentTimeMillis()
                )
                NoteForgeApp.instance.database.updateNote(updatedNote)
                currentNote = updatedNote
            }
        }

        val timeStr = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date())
        tvAutosaveStatus.text = "Salvato alle $timeStr"
        tvAutosaveStatus.setTextColor(ContextCompat.getColor(this@NoteEditorActivity, R.color.accent_emerald))
    }

    private fun showFormatPickerDialog() {
        val extensions = arrayOf(
            ".txt", ".md", ".html", ".css",
            ".c", ".cpp", ".h", ".py", ".java", ".kt", ".js", ".ts",
            ".json", ".xml", ".csv", ".sql", ".sh", ".bat", ".ps1", "Altra personalizzata..."
        )
        AlertDialog.Builder(this)
            .setTitle("Seleziona Formato / Estensione")
            .setItems(extensions) { _, which ->
                val choice = extensions[which]
                if (choice.startsWith("Altra")) {
                    promptCustomExtension()
                } else {
                    updateFormatPill(choice.removePrefix("."))
                    triggerAutosave()
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun promptCustomExtension() {
        val input = EditText(this).apply {
            hint = "es. yaml, xml, log, asm, go"
            setSingleLine()
        }
        AlertDialog.Builder(this)
            .setTitle("Estensione personalizzata")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                val ext = input.text.toString().trim().removePrefix(".")
                if (ext.isNotBlank()) {
                    updateFormatPill(ext)
                    triggerAutosave()
                }
            }
            .setNegativeButton("Annulla", null)
            .show()
    }

    private fun updateFormatPill(ext: String) {
        currentExtension = ext.lowercase()
        tvFormatSelector.text = if (currentExtension.startsWith(".")) currentExtension else ".$currentExtension"
    }

    private fun updatePinIcon() {
        btnTogglePin.setImageResource(if (isPinned) R.drawable.ic_pin_filled else R.drawable.ic_pin)
        btnTogglePin.setColorFilter(
            ContextCompat.getColor(
                this,
                if (isPinned) R.color.accent_amber else R.color.text_secondary
            )
        )
    }

    private fun showTextUtilitiesDialog() {
        val options = arrayOf(
            "MAIUSCOLO (Tutto il testo)",
            "minuscolo (Tutto il testo)",
            "Title Case (Iniziali Maiuscole)",
            "Ordina righe alfabeticamente (A-Z)",
            "Rimuovi righe duplicate",
            "Rimuovi spazi bianchi (Trim righe)",
            "Inserisci data e ora corrente",
            "Inserisci blocco codice Markdown",
            "Inserisci checklist (- [ ])"
        )

        AlertDialog.Builder(this)
            .setTitle("Strumenti Testo")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> { // UPPERCASE
                        val text = etNoteBody.text.toString()
                        etNoteBody.setText(text.uppercase(Locale.getDefault()))
                    }
                    1 -> { // lowercase
                        val text = etNoteBody.text.toString()
                        etNoteBody.setText(text.lowercase(Locale.getDefault()))
                    }
                    2 -> { // Title Case
                        val text = etNoteBody.text.toString()
                        val titleCased = text.split(" ").joinToString(" ") { word ->
                            word.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                        }
                        etNoteBody.setText(titleCased)
                    }
                    3 -> { // Sort lines
                        val lines = etNoteBody.text.toString().split("\n")
                        val sorted = lines.sorted().joinToString("\n")
                        etNoteBody.setText(sorted)
                        Toast.makeText(this, "Righe ordinate A-Z", Toast.LENGTH_SHORT).show()
                    }
                    4 -> { // Remove duplicate lines
                        val lines = etNoteBody.text.toString().split("\n")
                        val distinct = lines.distinct().joinToString("\n")
                        val removed = lines.size - lines.distinct().size
                        etNoteBody.setText(distinct)
                        Toast.makeText(this, "Rimosse $removed righe duplicate", Toast.LENGTH_SHORT).show()
                    }
                    5 -> { // Trim lines
                        val lines = etNoteBody.text.toString().split("\n")
                        val trimmed = lines.joinToString("\n") { it.trim() }
                        etNoteBody.setText(trimmed)
                        Toast.makeText(this, "Spazi rimossi dalle righe", Toast.LENGTH_SHORT).show()
                    }
                    6 -> { // Insert timestamp
                        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
                        insertAtCursor("\n[$timestamp] ")
                    }
                    7 -> { // Markdown code block
                        insertAtCursor("\n```\n\n```\n")
                    }
                    8 -> { // Checklist
                        insertAtCursor("\n- [ ] ")
                    }
                }
            }
            .setNegativeButton("Chiudi", null)
            .show()
    }

    private fun insertAtCursor(textToInsert: String) {
        val start = etNoteBody.selectionStart.coerceAtLeast(0)
        val end = etNoteBody.selectionEnd.coerceAtLeast(0)
        etNoteBody.text.replace(Math.min(start, end), Math.max(start, end), textToInsert)
    }

    private fun showDocumentInspectorDialog() {
        val content = etNoteBody.text.toString()
        val totalChars = content.length
        val charsWithoutSpaces = content.count { !it.isWhitespace() }
        val lines = if (content.isEmpty()) 1 else content.count { it == '\n' } + 1
        val words = content.split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val sizeFormatted = FileUtils.formatFileSize((totalChars * 1.05).toLong())
        val readingTime = FileUtils.estimateReadingTime(words)
        val sha256 = FileUtils.computeSha256(content).take(16) + "..."

        val message = """
            | Parole: $words
            | Righe: $lines
            | Caratteri (totali): $totalChars
            | Caratteri (senza spazi): $charsWithoutSpaces
            | Tempo stimato di lettura: $readingTime
            | Dimensione file: $sizeFormatted
            | Checksum SHA-256: $sha256
        """.trimIndent()

        AlertDialog.Builder(this)
            .setTitle("Ispettore Documento")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    // --- Search & Replace logic ---
    private fun executeSearch(query: String) {
        searchMatches.clear()
        currentMatchIndex = -1

        if (query.isBlank()) {
            tvMatchCounter.text = ""
            return
        }

        val text = etNoteBody.text.toString()
        var index = text.indexOf(query, 0, ignoreCase = true)
        while (index != -1) {
            searchMatches.add(index)
            index = text.indexOf(query, index + query.length, ignoreCase = true)
        }

        if (searchMatches.isNotEmpty()) {
            currentMatchIndex = 0
            highlightMatch(currentMatchIndex, query.length)
            tvMatchCounter.text = "1/${searchMatches.size}"
        } else {
            tvMatchCounter.text = "0/0"
        }
    }

    private fun navigateMatches(direction: Int) {
        if (searchMatches.isEmpty()) return
        currentMatchIndex = (currentMatchIndex + direction).mod(searchMatches.size)
        val queryLength = etSearchNote.text.length
        highlightMatch(currentMatchIndex, queryLength)
        tvMatchCounter.text = "${currentMatchIndex + 1}/${searchMatches.size}"
    }

    private fun highlightMatch(matchIdx: Int, queryLength: Int) {
        val start = searchMatches[matchIdx]
        etNoteBody.setSelection(start, start + queryLength)
        etNoteBody.requestFocus()
    }

    private fun replaceCurrentMatch() {
        if (searchMatches.isEmpty() || currentMatchIndex !in searchMatches.indices) return
        val start = searchMatches[currentMatchIndex]
        val query = etSearchNote.text.toString()
        val replacement = etReplaceNote.text.toString()

        val text = etNoteBody.text
        text.replace(start, start + query.length, replacement)

        executeSearch(query)
    }

    private fun replaceAllMatches() {
        val query = etSearchNote.text.toString()
        if (query.isEmpty()) return
        val replacement = etReplaceNote.text.toString()

        val currentText = etNoteBody.text.toString()
        val newText = currentText.replace(query, replacement, ignoreCase = true)
        etNoteBody.setText(newText)

        Toast.makeText(this, "Sostituite ${searchMatches.size} occorrenze", Toast.LENGTH_SHORT).show()
        executeSearch(query)
    }

    override fun onPause() {
        super.onPause()
        autosaveJob?.cancel()
        lifecycleScope.launch {
            performSave()
        }
    }
}
