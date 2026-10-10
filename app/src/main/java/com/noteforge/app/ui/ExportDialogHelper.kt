package com.noteforge.app.ui

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.widget.*
import androidx.appcompat.app.AlertDialog
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.noteforge.app.NoteForgeApp
import com.noteforge.app.R
import com.noteforge.app.data.Note
import com.noteforge.app.util.FileUtils
import com.noteforge.app.util.HtmlExportUtil
import com.noteforge.app.util.PdfExportUtil
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object ExportDialogHelper {

    fun showExportDialog(
        activity: Activity,
        scope: CoroutineScope,
        note: Note,
        contentSupplier: suspend () -> String,
        onSafSaveRequested: (filename: String, mimeType: String, contentToSave: suspend (Uri) -> Unit) -> Unit
    ) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_export, null)
        val dialog = AlertDialog.Builder(activity)
            .setView(view)
            .create()

        val rgFormats = view.findViewById<RadioGroup>(R.id.rgFormats)
        val rbPdf = view.findViewById<RadioButton>(R.id.rbPdf)
        val rbTxt = view.findViewById<RadioButton>(R.id.rbTxt)
        val rbMd = view.findViewById<RadioButton>(R.id.rbMd)
        val rbHtml = view.findViewById<RadioButton>(R.id.rbHtml)
        val rbCustomCode = view.findViewById<RadioButton>(R.id.rbCustomCode)

        val layoutCustom = view.findViewById<View>(R.id.layoutCustomExtensionOptions)
        val chipGroupExtensions = view.findViewById<ChipGroup>(R.id.chipGroupExtensions)
        val etCustomExtension = view.findViewById<EditText>(R.id.etCustomExtension)

        val btnShareExport = view.findViewById<Button>(R.id.btnShareExport)
        val btnSaveExport = view.findViewById<Button>(R.id.btnSaveExport)
        val btnCancelExport = view.findViewById<Button>(R.id.btnCancelExport)

        // Show/hide custom extension controls based on radio selection
        rgFormats.setOnCheckedChangeListener { _, checkedId ->
            layoutCustom.visibility = if (checkedId == R.id.rbCustomCode) View.VISIBLE else View.GONE
        }

        fun getSelectedExtension(): String {
            return when {
                rbPdf.isChecked -> "pdf"
                rbTxt.isChecked -> "txt"
                rbMd.isChecked -> "md"
                rbHtml.isChecked -> "html"
                rbCustomCode.isChecked -> {
                    val typed = etCustomExtension.text.toString().trim().removePrefix(".")
                    if (typed.isNotBlank()) {
                        typed
                    } else {
                        val selectedChipId = chipGroupExtensions.checkedChipId
                        if (selectedChipId != View.NO_ID) {
                            val chip = view.findViewById<Chip>(selectedChipId)
                            chip?.text?.toString()?.removePrefix(".") ?: "c"
                        } else {
                            "c"
                        }
                    }
                }
                else -> "txt"
            }
        }

        btnCancelExport.setOnClickListener {
            dialog.dismiss()
        }

        btnShareExport.setOnClickListener {
            val extension = getSelectedExtension()
            dialog.dismiss()

            scope.launch {
                val content = contentSupplier()
                val mimeType = FileUtils.getMimeType(extension)
                val sanitizedTitle = note.title.ifBlank { "nota" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val exportDir = File(activity.cacheDir, "exports").apply { if (!exists()) mkdirs() }
                val exportFile = File(exportDir, "$sanitizedTitle.$extension")

                if (extension == "pdf") {
                    FileOutputStream(exportFile).use { out ->
                        PdfExportUtil.generatePdf(note.title, content, note.updatedAt, out)
                    }
                } else if (extension == "html") {
                    val htmlContent = HtmlExportUtil.generateHtml(note.title, content, note.updatedAt)
                    exportFile.writeText(htmlContent, Charsets.UTF_8)
                } else {
                    exportFile.writeText(content, Charsets.UTF_8)
                }

                val shareUri = androidx.core.content.FileProvider.getUriForFile(
                    activity,
                    "${activity.packageName}.fileprovider",
                    exportFile
                )

                withContext(Dispatchers.Main) {
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = mimeType
                        putExtra(Intent.EXTRA_STREAM, shareUri)
                        putExtra(Intent.EXTRA_SUBJECT, note.title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    activity.startActivity(Intent.createChooser(shareIntent, "Esporta nota tramite:"))
                }
            }
        }

        btnSaveExport.setOnClickListener {
            val extension = getSelectedExtension()
            val mimeType = FileUtils.getMimeType(extension)
            val sanitizedTitle = note.title.ifBlank { "nota" }.replace(Regex("[^a-zA-Z0-9._-]"), "_")
            val filename = "$sanitizedTitle.$extension"

            dialog.dismiss()

            onSafSaveRequested(filename, mimeType) { targetUri ->
                val content = contentSupplier()
                activity.contentResolver.openOutputStream(targetUri)?.use { out ->
                    if (extension == "pdf") {
                        PdfExportUtil.generatePdf(note.title, content, note.updatedAt, out)
                    } else if (extension == "html") {
                        val htmlContent = HtmlExportUtil.generateHtml(note.title, content, note.updatedAt)
                        out.write(htmlContent.toByteArray(Charsets.UTF_8))
                    } else {
                        out.write(content.toByteArray(Charsets.UTF_8))
                    }
                    out.flush()
                }
            }
        }

        dialog.show()
    }
}
