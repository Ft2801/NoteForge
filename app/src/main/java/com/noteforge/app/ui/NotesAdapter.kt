package com.noteforge.app.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.card.MaterialCardView
import com.noteforge.app.R
import com.noteforge.app.data.Note
import com.noteforge.app.util.FileUtils

class NotesAdapter(
    private val onNoteClick: (Note) -> Unit,
    private val onPinClick: (Note) -> Unit,
    private val onCopyClick: (Note) -> Unit,
    private val onExportClick: (Note) -> Unit,
    private val onDuplicateClick: (Note) -> Unit,
    private val onDeleteClick: (Note) -> Unit
) : ListAdapter<Note, NotesAdapter.NoteViewHolder>(NoteDiffCallback()) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_note, parent, false)
        return NoteViewHolder(view)
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    inner class NoteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cardNote: MaterialCardView = itemView.findViewById(R.id.cardNote)
        private val tvExtensionBadge: TextView = itemView.findViewById(R.id.tvExtensionBadge)
        private val tvNoteTitle: TextView = itemView.findViewById(R.id.tvNoteTitle)
        private val tvNotePreview: TextView = itemView.findViewById(R.id.tvNotePreview)
        private val tvNoteDate: TextView = itemView.findViewById(R.id.tvNoteDate)
        private val tvNoteStats: TextView = itemView.findViewById(R.id.tvNoteStats)
        private val tvNoteSize: TextView = itemView.findViewById(R.id.tvNoteSize)
        private val ivPin: ImageView = itemView.findViewById(R.id.ivPin)
        private val ivMenu: ImageView = itemView.findViewById(R.id.ivMenu)

        fun bind(note: Note) {
            tvNoteTitle.text = note.title.ifBlank { "Senza Titolo" }
            tvExtensionBadge.text = note.formattedExtension
            tvNotePreview.text = note.preview.ifBlank { "(Nota vuota)" }
            tvNoteDate.text = FileUtils.formatDate(note.updatedAt)

            val wordLabel = if (note.wordCount == 1) "parola" else "parole"
            val lineLabel = if (note.lineCount == 1) "riga" else "righe"
            tvNoteStats.text = "${note.wordCount} $wordLabel | ${note.lineCount} $lineLabel"

            val sizeStr = FileUtils.formatFileSize(note.sizeBytes)
            tvNoteSize.text = sizeStr

            if (note.isMassive) {
                tvNoteSize.setBackgroundResource(R.drawable.bg_badge_massive)
                tvNoteSize.setTextColor(ContextCompat.getColor(itemView.context, R.color.accent_amber))
            } else {
                tvNoteSize.setBackgroundResource(R.drawable.bg_badge_normal)
                tvNoteSize.setTextColor(ContextCompat.getColor(itemView.context, R.color.text_secondary))
            }

            ivPin.visibility = if (note.isPinned) View.VISIBLE else View.GONE

            cardNote.setOnClickListener { onNoteClick(note) }

            ivMenu.setOnClickListener { view ->
                val popup = PopupMenu(view.context, view)
                val pinTitle = if (note.isPinned) "Rimuovi fissaggio" else "Fissa in alto"
                popup.menu.add(0, 1, 0, "Copia testo completo")
                popup.menu.add(0, 2, 1, "Esporta nota...")
                popup.menu.add(0, 3, 2, pinTitle)
                popup.menu.add(0, 4, 3, "Duplica nota")
                popup.menu.add(0, 5, 4, "Elimina")

                popup.setOnMenuItemClickListener { item ->
                    when (item.itemId) {
                        1 -> onCopyClick(note)
                        2 -> onExportClick(note)
                        3 -> onPinClick(note)
                        4 -> onDuplicateClick(note)
                        5 -> onDeleteClick(note)
                    }
                    true
                }
                popup.show()
            }
        }
    }

    class NoteDiffCallback : DiffUtil.ItemCallback<Note>() {
        override fun areItemsTheSame(oldItem: Note, newItem: Note): Boolean = oldItem.id == newItem.id
        override fun areContentsTheSame(oldItem: Note, newItem: Note): Boolean = oldItem == newItem
    }
}
