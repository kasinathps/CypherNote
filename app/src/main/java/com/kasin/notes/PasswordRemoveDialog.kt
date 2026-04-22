package com.kasin.notes

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import androidx.fragment.app.DialogFragment

class PasswordRemoveDialog(private val listener: Listener) : DialogFragment() {

    interface Listener {
        fun onRemove()
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        return AlertDialog.Builder(requireContext())
            .setTitle("Remove Encryption")
            .setMessage("This note will be stored in plaintext. Continue?")
            .setPositiveButton("Remove") { _, _ ->
                listener.onRemove()
            }
            .setNegativeButton("Cancel", null)
            .create()
    }

    companion object {
        fun newInstance(listener: Listener): PasswordRemoveDialog {
            return PasswordRemoveDialog(listener)
        }
    }
}