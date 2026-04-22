package com.kasin.notes

import android.app.Dialog
import android.content.Context
import android.os.Bundle
import android.text.method.PasswordTransformationMethod
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import androidx.fragment.app.DialogFragment

class PasswordDialog : DialogFragment() {

    companion object {
        const val ARG_MODE = "mode"
        const val MODE_SET = "set"
        const val MODE_UNLOCK = "unlock"

        fun newInstance(mode: String): PasswordDialog {
            val args = Bundle()
            args.putString(ARG_MODE, mode)
            val dialog = PasswordDialog()
            dialog.arguments = args
            return dialog
        }
    }

    interface PasswordListener {
        fun onPasswordSet(password: String)
        fun onPasswordEntered(password: String)
        fun onPasswordCancelled()
    }

    private var listener: PasswordListener? = null
    private lateinit var editPassword: NoImeEditText
    private lateinit var editPasswordConfirm: NoImeEditText
    private lateinit var keyboard: CustomKeyboardView
    private lateinit var textError: TextView

    fun setListener(listener: PasswordListener) {
        this.listener = listener
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val mode = arguments?.getString(ARG_MODE) ?: MODE_SET
        val isSetMode = mode == MODE_SET

        val view = layoutInflater.inflate(R.layout.dialog_password, null)
        val dialogTitle = view.findViewById<TextView>(R.id.dialogTitle)
        editPassword = view.findViewById(R.id.editPassword)
        editPasswordConfirm = view.findViewById(R.id.editPasswordConfirm)
        textError = view.findViewById<TextView>(R.id.textError)
        keyboard = view.findViewById(R.id.dialogKeyboard)

        dialogTitle.text = if (isSetMode) "Set Passphrase" else "Enter Passphrase"

        if (!isSetMode) {
            editPasswordConfirm.visibility = View.GONE
        }

        setupKeyboard(editPassword)
        setupKeyboard(editPasswordConfirm)

        editPassword.transformationMethod = PasswordTransformationMethod.getInstance()
        editPasswordConfirm.transformationMethod = PasswordTransformationMethod.getInstance()

        val dialog = Dialog(requireContext())
        dialog.setContentView(view)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        dialog.setCanceledOnTouchOutside(false)

        editPassword.requestFocus()
        keyboard.setTargetEditText(editPassword)
        keyboard.show()

        view.findViewById<View>(R.id.buttonCancel).setOnClickListener {
            listener?.onPasswordCancelled()
            dismiss()
        }

        view.findViewById<View>(R.id.buttonOk).setOnClickListener {
            val password = editPassword.text.toString()

            if (password.isBlank()) {
                textError.text = "Passphrase cannot be empty"
                textError.visibility = View.VISIBLE
                return@setOnClickListener
            }

            if (isSetMode) {
                val confirm = editPasswordConfirm.text.toString()
                if (password != confirm) {
                    textError.text = "Passphrases do not match"
                    textError.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                listener?.onPasswordSet(password)
            } else {
                listener?.onPasswordEntered(password)
            }
            dismiss()
        }

        keyboard.setOnEnterListener(object : CustomKeyboardView.OnEnterListener {
            override fun onEnter() {
                if (editPassword.isFocused && isSetMode) {
                    editPasswordConfirm.requestFocus()
                    keyboard.setTargetEditText(editPasswordConfirm)
                } else {
                    view.findViewById<View>(R.id.buttonOk).performClick()
                }
            }
        })

        return dialog
    }

    private fun setupKeyboard(editText: NoImeEditText) {
        editText.showSoftInputOnFocus = false
        editText.setOnTouchListener { v, event ->
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            imm.hideSoftInputFromWindow(v.windowToken, 0)
            keyboard.setTargetEditText(editText)
            keyboard.show()
            if (!editText.hasFocus()) {
                editText.requestFocus()
            }
            v.onTouchEvent(event)
        }
    }

    override fun onStart() {
        super.onStart()
        val window = dialog?.window
        window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.95).toInt(),
            android.view.ViewGroup.LayoutParams.WRAP_CONTENT
        )
    }
}