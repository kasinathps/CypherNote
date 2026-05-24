package com.kasin.notes

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NoteAdapter(
    private val onClick: (Note) -> Unit,
    private val decryptedContent: (Note) -> String?
) : RecyclerView.Adapter<NoteAdapter.NoteViewHolder>() {

    private val notes = mutableListOf<Note>()

    fun setNotes(newNotes: List<Note>) {
        notes.clear()
        notes.addAll(newNotes)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): NoteViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_note, parent, false)
        return NoteViewHolder(view).also { holder ->
            holder.itemView.setOnClickListener {
                val pos = holder.bindingAdapterPosition
                if (pos != RecyclerView.NO_POSITION && pos < notes.size) {
                    onClick(notes[pos])
                }
            }
        }
    }

    override fun onBindViewHolder(holder: NoteViewHolder, position: Int) {
        val note = notes[position]
        holder.textTitle.text = note.title.ifBlank { "Untitled" }

        if (note.hasPassword) {
            val decrypted = decryptedContent(note)
            if (decrypted != null) {
                holder.textPreview.visibility = View.GONE
                holder.textExpanded.visibility = View.VISIBLE
                holder.textExpanded.text = decrypted.ifBlank { "No content" }
                holder.imageLock.setImageResource(android.R.drawable.ic_lock_lock)
            } else {
                holder.textPreview.visibility = View.VISIBLE
                holder.textExpanded.visibility = View.GONE
                holder.textPreview.text = note.content
                holder.imageLock.setImageResource(android.R.drawable.ic_lock_lock)
            }
            holder.imageLock.visibility = View.VISIBLE
        } else {
            holder.textPreview.visibility = View.VISIBLE
            holder.textExpanded.visibility = View.GONE
            holder.textPreview.text = note.content.ifBlank { "No content" }
            holder.imageLock.visibility = View.GONE
        }

        holder.textDate.text = holder.dateFormat.format(Date(note.createdAt))
    }

    override fun getItemCount() = notes.size

    class NoteViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val textTitle: TextView = itemView.findViewById(R.id.textTitle)
        val textPreview: TextView = itemView.findViewById(R.id.textPreview)
        val textExpanded: TextView = itemView.findViewById(R.id.textExpanded)
        val textDate: TextView = itemView.findViewById(R.id.textDate)
        val imageLock: ImageView = itemView.findViewById(R.id.imageLock)
        val dateFormat = SimpleDateFormat("MMM dd, yyyy hh:mm a", Locale.getDefault())
    }
}