package com.kasin.notes

import android.content.Context
import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class NoteActivity : AppCompatActivity(), CustomKeyboardView.OnEnterListener {

    companion object {
        const val EXTRA_NOTE_ID = "note_id"
    }

    private lateinit var editTitle: NoImeEditText
    private lateinit var editContent: NoImeEditText
    private lateinit var keyboard: CustomKeyboardView
    private lateinit var repository: NoteRepository
    private lateinit var buttonLock: ImageView
    private lateinit var textLockStatus: TextView

    private var noteId: Long = -1L
    private var isNewNote = true
    private var saved = false
    private var hasPassword = false
    private var notePassword: String? = null
    private var isUnlocked = false
    private var noteLoaded = false
    private var createdAt: Long = System.currentTimeMillis()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_note)

        val db = NoteDatabase.getDatabase(applicationContext)
        repository = NoteRepository(db.noteDao())

        editTitle = findViewById(R.id.editTitle)
        editContent = findViewById(R.id.editContent)
        keyboard = findViewById(R.id.keyboard)
        buttonLock = findViewById(R.id.buttonLock)
        textLockStatus = findViewById(R.id.textLockStatus)

        keyboard.setTargetEditText(editContent)
        keyboard.setOnEnterListener(this)

        preventSystemKeyboard(editTitle)
        preventSystemKeyboard(editContent)

        editTitle.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                keyboard.setTargetEditText(editTitle)
                keyboard.show()
            }
        }

        editContent.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                keyboard.setTargetEditText(editContent)
                keyboard.show()
            }
        }

        editTitle.setOnClickListener { keyboard.show() }
        editContent.setOnClickListener { keyboard.show() }

        findViewById<ImageView>(R.id.buttonBack).setOnClickListener { saveAndFinish() }
        findViewById<ImageView>(R.id.buttonDelete).setOnClickListener { deleteNote() }

        buttonLock.setOnClickListener { onLockClick() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                saveAndFinish()
            }
        })

        loadNote()
    }

    private fun onLockClick() {
        if (hasPassword && !isUnlocked) {
            showUnlockDialog()
        } else if (hasPassword) {
            showRemoveLockDialog()
        } else {
            showSetPasswordDialog()
        }
    }

    private fun showSetPasswordDialog() {
        val dialog = PasswordDialog.newInstance(PasswordDialog.MODE_SET)
        dialog.setListener(object : PasswordDialog.PasswordListener {
            override fun onPasswordSet(password: String) {
                hasPassword = true
                notePassword = password
                isUnlocked = true
                updateLockUI()
            }
            override fun onPasswordEntered(password: String) {}
            override fun onPasswordCancelled() {}
        })
        dialog.show(supportFragmentManager, "set_password")
    }

    private fun showRemoveLockDialog() {
        PasswordRemoveDialog.newInstance(object : PasswordRemoveDialog.Listener {
            override fun onRemove() {
                hasPassword = false
                notePassword = null
                isUnlocked = true
                updateLockUI()
            }
        }).show(supportFragmentManager, "remove_password")
    }

    private fun showUnlockDialog() {
        val dialog = PasswordDialog.newInstance(PasswordDialog.MODE_UNLOCK)
        dialog.setListener(object : PasswordDialog.PasswordListener {
            override fun onPasswordSet(password: String) {}
            override fun onPasswordEntered(password: String) {
                unlockWithPassword(password)
            }
            override fun onPasswordCancelled() {
                finish()
            }
        })
        dialog.show(supportFragmentManager, "unlock_password")
    }

    private fun unlockWithPassword(password: String) {
        lifecycleScope.launch {
            val note = repository.getNoteById(noteId) ?: return@launch
            try {
                val decrypted = CryptoUtils.decrypt(note.content, password, note.iv!!, note.salt!!)
                isUnlocked = true
                notePassword = password
                editContent.setText(decrypted)
                editContent.hint = "Start typing..."
                editContent.requestFocus()
                keyboard.show()
                updateLockUI()
            } catch (e: Exception) {
                Toast.makeText(this@NoteActivity, "Wrong passphrase", Toast.LENGTH_SHORT).show()
                showUnlockDialog()
            }
        }
    }

    override fun onEnter() {
        saveAndFinish()
    }

    private fun preventSystemKeyboard(editText: NoImeEditText) {
        editText.showSoftInputOnFocus = false
        editText.setOnTouchListener { v, event ->
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
            if (!editText.hasFocus()) {
                editText.requestFocus()
                keyboard.show()
            }
            v.onTouchEvent(event)
        }
    }

    private fun updateLockUI() {
        if (hasPassword) {
            buttonLock.setImageResource(android.R.drawable.ic_lock_lock)
            textLockStatus.text = if (isUnlocked) "Encrypted (unlocked)" else "Encrypted (locked)"
            textLockStatus.visibility = View.VISIBLE
        } else {
            buttonLock.setImageResource(android.R.drawable.ic_lock_idle_lock)
            textLockStatus.text = ""
            textLockStatus.visibility = View.GONE
        }
    }

    private fun loadNote() {
        noteId = intent.getLongExtra(EXTRA_NOTE_ID, -1L)
        if (noteId == -1L) {
            isNewNote = true
            isUnlocked = true
            noteLoaded = true
            editContent.requestFocus()
            keyboard.show()
            updateLockUI()
            return
        }

        isNewNote = false
        lifecycleScope.launch {
            val note = repository.getNoteById(noteId) ?: return@launch
            editTitle.setText(note.title)
            createdAt = note.createdAt
            hasPassword = note.hasPassword

            if (hasPassword) {
                isUnlocked = false
                editContent.setText("")
                editContent.hint = "Enter passphrase to unlock"
                updateLockUI()
                noteLoaded = true
                showUnlockDialog()
            } else {
                isUnlocked = true
                editContent.setText(note.content)
                editContent.requestFocus()
                keyboard.show()
                updateLockUI()
                noteLoaded = true
            }
        }
    }

    private fun saveNote() {
        if (saved) return
        val title = editTitle.text.toString().trim()
        val content = editContent.text.toString().trim()

        if (title.isBlank() && content.isBlank()) return

        lifecycleScope.launch {
            if (hasPassword && notePassword != null) {
                val encrypted = CryptoUtils.encrypt(content, notePassword!!)
                if (isNewNote) {
                    val id = repository.insert(Note(
                        title = title,
                        content = encrypted.ciphertext,
                        hasPassword = true,
                        iv = encrypted.iv,
                        salt = encrypted.salt
                    ))
                    noteId = id
                    isNewNote = false
                } else {
                    repository.update(Note(
                        id = noteId,
                        title = title,
                        content = encrypted.ciphertext,
                        createdAt = createdAt,
                        hasPassword = true,
                        iv = encrypted.iv,
                        salt = encrypted.salt
                    ))
                }
            } else {
                if (isNewNote) {
                    val id = repository.insert(Note(title = title, content = content))
                    noteId = id
                    isNewNote = false
                } else {
                    repository.update(Note(id = noteId, title = title, content = content, createdAt = createdAt))
                }
            }
        }
    }

    private fun saveAndFinish() {
        if (saved) {
            finish()
            return
        }
        saved = true

        val title = editTitle.text.toString().trim()
        val content = editContent.text.toString().trim()

        if (title.isBlank() && content.isBlank()) {
            finish()
            return
        }

        lifecycleScope.launch {
            if (hasPassword && notePassword != null) {
                val encrypted = CryptoUtils.encrypt(content, notePassword!!)
                if (isNewNote) {
                    repository.insert(Note(
                        title = title,
                        content = encrypted.ciphertext,
                        hasPassword = true,
                        iv = encrypted.iv,
                        salt = encrypted.salt
                    ))
                } else {
                    repository.update(Note(
                        id = noteId,
                        title = title,
                        content = encrypted.ciphertext,
                        createdAt = createdAt,
                        hasPassword = true,
                        iv = encrypted.iv,
                        salt = encrypted.salt
                    ))
                }
            } else {
                if (isNewNote) {
                    repository.insert(Note(title = title, content = content))
                } else {
                    repository.update(Note(id = noteId, title = title, content = content, createdAt = createdAt))
                }
            }
            finish()
        }
    }

    private fun deleteNote() {
        if (isNewNote) {
            finish()
            return
        }
        saved = true
        lifecycleScope.launch {
            val note = repository.getNoteById(noteId)
            if (note != null) {
                repository.delete(note)
            }
            finish()
        }
    }

    override fun onPause() {
        super.onPause()
        if (saved) return
        if (!noteLoaded) return
        if (hasPassword && !isUnlocked) return

        saveNote()
    }
}