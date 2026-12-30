package com.callerlens.app.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.provider.ContactsContract
import android.view.Gravity
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.callerlens.app.CallerLensApp
import com.google.android.material.dialog.MaterialAlertDialogBuilder

object SaveContactDialog {

    fun show(
        context: Context,
        initialNumber: String = "",
        initialName: String = "",
        initialIconKey: String = "person",
        onSaved: (() -> Unit)? = null
    ) {
        val density = context.resources.displayMetrics.density
        var selectedIcon = initialIconKey.ifEmpty { "person" }
        val theme = ThemeManager.current()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * density).toInt()
            setPadding(pad, (12 * density).toInt(), pad, (4 * density).toInt())
        }

        val nameInput = EditText(context).apply {
            hint = "Contact name (e.g., Mom, Dr. Verma)"
            setText(initialName)
            setSingleLine(true)
        }
        val phoneInput = EditText(context).apply {
            hint = "Phone number"
            setText(initialNumber)
            inputType = android.text.InputType.TYPE_CLASS_PHONE
            setSingleLine(true)
        }
        val labelInput = EditText(context).apply {
            hint = "Tag (Family / Work / Doctor / Shop)"
            setText(CuteIcons.byKey(selectedIcon).label)
            setSingleLine(true)
        }
        val saveToPhoneCheck = CheckBox(context).apply {
            text = "Also open phone Contacts to sync to Gmail"
            isChecked = false
            setTextColor(theme.textSecondary)
        }

        val pickerLabel = TextView(context).apply {
            text = "Choose a cute icon:"
            textSize = 13f
            setTextColor(theme.textSecondary)
            setPadding(0, (12 * density).toInt(), 0, (6 * density).toInt())
        }

        val iconHolder = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }

        fun renderIcons() {
            iconHolder.removeAllViews()
            CuteIcons.all.chunked(4).forEach { rowItems ->
                val row = LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = (8 * density).toInt() }
                }
                rowItems.forEach { icon ->
                    val isSelected = icon.key == selectedIcon
                    val cell = LinearLayout(context).apply {
                        orientation = LinearLayout.VERTICAL
                        gravity = Gravity.CENTER
                        layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    }
                    val img = ImageView(context).apply {
                        val size = (44 * density).toInt()
                        layoutParams = LinearLayout.LayoutParams(size, size)
                        val p = (10 * density).toInt()
                        setPadding(p, p, p, p)
                        setImageResource(icon.resId)
                        setColorFilter(Color.WHITE)
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(icon.bgColor)
                            if (isSelected) {
                                setStroke((3 * density).toInt(), Color.parseColor("#0F172A"))
                            }
                        }
                    }
                    val lbl = TextView(context).apply {
                        text = icon.label
                        textSize = 11f
                        gravity = Gravity.CENTER
                        setTextColor(if (isSelected) icon.bgColor else Color.parseColor("#475569"))
                    }
                    cell.addView(img)
                    cell.addView(lbl)
                    cell.setOnClickListener {
                        selectedIcon = icon.key
                        labelInput.setText(icon.label)
                        renderIcons()
                    }
                    row.addView(cell)
                }
                iconHolder.addView(row)
            }
        }
        renderIcons()

        root.addView(nameInput)
        root.addView(phoneInput)
        root.addView(labelInput)
        root.addView(pickerLabel)
        root.addView(iconHolder)
        root.addView(saveToPhoneCheck)

        MaterialAlertDialogBuilder(context)
            .setTitle("Save Contact")
            .setView(root)
            .setPositiveButton("Save") { _, _ ->
                val name = nameInput.text.toString().trim()
                val phone = phoneInput.text.toString().trim()
                val label = labelInput.text.toString().trim().ifEmpty { CuteIcons.byKey(selectedIcon).label }
                if (name.isEmpty() || phone.isEmpty()) {
                    Toast.makeText(context, "Enter both name and phone number", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val db = CallerLensApp.get().database
                db.upsertLocalContact(name, phone, label, selectedIcon)
                db.upsertDirectoryEntry(phone, name, label, false, "Saved with $selectedIcon icon", selectedIcon)
                Toast.makeText(context, "Saved $name", Toast.LENGTH_SHORT).show()
                onSaved?.invoke()

                if (saveToPhoneCheck.isChecked) {
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        type = ContactsContract.Contacts.CONTENT_TYPE
                        putExtra(ContactsContract.Intents.Insert.NAME, name)
                        putExtra(ContactsContract.Intents.Insert.PHONE, phone)
                    }
                    try {
                        context.startActivity(intent)
                    } catch (_: Exception) {
                    }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }
}
