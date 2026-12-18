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
        var value = raw.trim()
            .replace(" ", "")
            .replace("\\u00A0", "")
            .replace("\\u202F", "")
        if (value.isEmpty()) return null

        // Совместимо с веб-версией: 1.000 и 1,000 — это 1000;
        // 1250,50 и 1.250,50 — это 1250.50.
        val separators = value.indices.filter { value[it] == '.' || value[it] == ',' }
        if (separators.isNotEmpty()) {
            val last = separators.last()
            val tail = value.length - last - 1
            val allThousands = separators.all { value.length - it - 1 >= 3 } &&
                separators.zipWithNext().all { (a, b) -> b - a == 4 }

            value = when {
                allThousands -> value.replace(".", "").replace(",", "")
                tail in 1..2 -> {
                    val integerPart = value.substring(0, last).replace(".", "").replace(",", "")
                    val decimalPart = value.substring(last + 1)
                    if (integerPart.isEmpty() || decimalPart.any { !it.isDigit() }) return null
                    "$integerPart.$decimalPart"
                }
                tail == 3 && separators.size == 1 ->
                    value.replace(".", "").replace(",", "")
                else -> return null
            }
        }

        return value.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 }
    }

    private fun format(value: Double): String =
        java.text.NumberFormat.getNumberInstance(java.util.Locale("ru", "RU")).format(value)
}
