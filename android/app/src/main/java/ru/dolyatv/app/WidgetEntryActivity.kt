package ru.dolyatv.app

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.widget.EditText
import android.widget.Toast

class WidgetEntryActivity : Activity() {
    companion object {
        const val EXTRA_BRAND_INDEX = "brand_index"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val brandIndex = intent.getIntExtra(EXTRA_BRAND_INDEX, -1)
        if (brandIndex !in SalesData.brands.indices) {
            finish()
            return
        }

        val input = EditText(this).apply {
            hint = "Сумма, ₽"
            inputType = InputType.TYPE_CLASS_NUMBER or
                InputType.TYPE_NUMBER_FLAG_DECIMAL or
                InputType.TYPE_NUMBER_FLAG_SIGNED
            isSingleLine = true
            textSize = 20f
            setPadding(24, 18, 24, 18)
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle("${SalesData.brands[brandIndex]} — продажа сегодня")
            .setView(input)
            .setPositiveButton("Добавить", null)
            .setNegativeButton("Отнять", null)
            .setNeutralButton("Отмена") { _, _ -> finish() }
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val amount = parseAmount(input.text.toString())
                if (amount == null || amount <= 0.0) {
                    input.error = "Введите корректную сумму"
                    return@setOnClickListener
                }
                if (SalesData.add(this, brandIndex, amount)) {
                    Toast.makeText(this, "Добавлено: ${format(amount)} ₽", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    finish()
                } else {
                    input.error = "Не удалось сохранить сумму"
                }
            }

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
                val amount = parseAmount(input.text.toString())
                if (amount == null || amount <= 0.0) {
                    input.error = "Введите корректную сумму"
                    return@setOnClickListener
                }
                if (SalesData.subtract(this, brandIndex, amount)) {
                    Toast.makeText(this, "Вычтено: ${format(amount)} ₽", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                    finish()
                } else {
                    input.error = "Нельзя вычесть больше, чем записано за сегодня"
                }
            }
        }

        dialog.setOnDismissListener { finish() }
        dialog.show()
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        input.requestFocus()
    }

    private fun parseAmount(raw: String): Double? {
        var value = raw.trim().replace(" ", "").replace("\u00A0", "")
        if (value.isEmpty()) return null

        val separators = value.indices.filter { value[it] == '.' || value[it] == ',' }
        if (separators.size > 1) {
            val last = separators.last()
            val tail = value.length - last - 1
            value = if (tail == 3 && separators.all { value.length - it - 1 == 3 }) {
                value.replace(".", "").replace(",", "")
            } else {
                value.substring(0, last).replace(".", "").replace(",", "") +
                    "." + value.substring(last + 1)
            }
        } else {
            value = value.replace(',', '.')
        }
        return value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun format(value: Double): String =
        java.text.NumberFormat.getNumberInstance(java.util.Locale("ru", "RU")).format(value)
}
