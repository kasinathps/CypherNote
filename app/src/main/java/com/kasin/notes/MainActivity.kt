package com.kasin.notes

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.view.Menu
import android.view.MenuItem
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var textEmpty: TextView
    private lateinit var editPassphrase: NoImeEditText
    private lateinit var keyboard: CustomKeyboardView
    private lateinit var adapter: NoteAdapter
    private lateinit var repository: NoteRepository
    private var currentNotes: List<Note> = emptyList()
    private var decryptedMap: Map<Long, String> = emptyMap()

    private val backupLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) backupToFile(uri)
    }

    private val restoreLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) restoreFromFile(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        val db = NoteDatabase.getDatabase(applicationContext)
        repository = NoteRepository(db.noteDao())

        recyclerView = findViewById(R.id.recyclerNotes)
        textEmpty = findViewById(R.id.textEmpty)
        editPassphrase = findViewById(R.id.editPassphrase)
        keyboard = findViewById(R.id.keyboard)

        val toolbar = findViewById<androidx.appcompat.widget.Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)

        preventSystemKeyboard(editPassphrase)
        editPassphrase.transformationMethod = PasswordTransformationMethod.getInstance()
        keyboard.setTargetEditText(editPassphrase)

        editPassphrase.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                keyboard.setTargetEditText(editPassphrase)
                keyboard.show()
            }
        }

        editPassphrase.setOnClickListener {
            keyboard.setTargetEditText(editPassphrase)
            keyboard.show()
        }

        keyboard.setOnEnterListener(object : CustomKeyboardView.OnEnterListener {
            override fun onEnter() {
                decryptAllNotes()
            }
        })

        adapter = NoteAdapter(
            onClick = { note ->
                val intent = Intent(this, NoteActivity::class.java)
                intent.putExtra(NoteActivity.EXTRA_NOTE_ID, note.id)
                startActivity(intent)
            },
            decryptedContent = { note -> decryptedMap[note.id] }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        findViewById<View>(R.id.fabAdd).setOnClickListener {
            startActivity(Intent(this, NoteActivity::class.java))
        }

        observeNotes()
    }

    override fun onCreateOptionsMenu(menu: Menu?): Boolean {
        menuInflater.inflate(R.menu.main_menu, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        return when (item.itemId) {
            R.id.action_backup -> {
                backupLauncher.launch("CypherNote_backup.json")
                true
            }
            R.id.action_restore -> {
                AlertDialog.Builder(this)
                    .setTitle("Restore Notes")
                    .setMessage("This will add all notes from the backup. Existing notes will not be removed. Continue?")
                    .setPositiveButton("Restore") { _, _ ->
                        restoreLauncher.launch(arrayOf("application/json", "*/*"))
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
                true
            }
            else -> super.onOptionsItemSelected(item)
        }
    }

    private fun backupToFile(uri: Uri) {
        lifecycleScope.launch {
            try {
                val notes = repository.allNotes.first()
                val json = BackupUtils.toJson(notes)
                contentResolver.openOutputStream(uri)?.use { os ->
                    os.write(json.toByteArray(Charsets.UTF_8))
                }
                Toast.makeText(this@MainActivity, "Backup saved", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Backup failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun restoreFromFile(uri: Uri) {
        lifecycleScope.launch {
            try {
                val json = contentResolver.openInputStream(uri)?.bufferedReader()?.readText() ?: return@launch
                val notes = BackupUtils.fromJson(json)
                for (note in notes) {
                    repository.insert(note)
                }
                Toast.makeText(this@MainActivity, "Restored ${notes.size} notes", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Restore failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            val notes = repository.allNotes.first()
            currentNotes = notes
            refreshDecryptedMap(notes)
            adapter.setNotes(notes)
            textEmpty.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
            recyclerView.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
        }
    }

    private fun preventSystemKeyboard(editText: NoImeEditText) {
        editText.showSoftInputOnFocus = false
        editText.setOnTouchListener { v, event ->
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
            keyboard.setTargetEditText(editText)
            if (!editText.hasFocus()) {
                keyboard.show()
                editText.requestFocus()
            } else {
                keyboard.show()
            }
            v.onTouchEvent(event)
        }
    }

    private fun decryptAllNotes() {
        val passphrase = editPassphrase.text.toString()
        if (passphrase.isBlank()) {
            decryptedMap = emptyMap()
        } else {
            val map = mutableMapOf<Long, String>()
            for (note in currentNotes) {
                if (note.hasPassword && note.iv != null && note.salt != null) {
                    try {
                        val decrypted = CryptoUtils.decrypt(note.content, passphrase, note.iv, note.salt)
                        map[note.id] = decrypted
                    } catch (_: Exception) {}
                }
            }
            decryptedMap = map
        }
        adapter.setNotes(currentNotes)
    }

    private fun refreshDecryptedMap(notes: List<Note>) {
        val passphrase = editPassphrase.text.toString()
        if (passphrase.isBlank()) {
            decryptedMap = emptyMap()
        } else {
            val map = mutableMapOf<Long, String>()
            for (note in notes) {
                if (note.hasPassword && note.iv != null && note.salt != null) {
                    try {
                        val decrypted = CryptoUtils.decrypt(note.content, passphrase, note.iv, note.salt)
                        map[note.id] = decrypted
                    } catch (_: Exception) {}
                }
            }
            decryptedMap = map
        }
    }

    private fun observeNotes() {
        lifecycleScope.launch {
            repository.allNotes.collect { notes ->
                currentNotes = notes
                refreshDecryptedMap(notes)
                adapter.setNotes(notes)
                textEmpty.visibility = if (notes.isEmpty()) View.VISIBLE else View.GONE
                recyclerView.visibility = if (notes.isEmpty()) View.GONE else View.VISIBLE
            }
        }
    }
}