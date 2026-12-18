package ru.dolyatv.app

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.round

object SalesData {
    const val PREFS = "dolya_tv_data"
    const val KEY = "dolya-tv:v1"
    private const val LOG_KEY = KEY + ":log"

    // Индексы совпадают с веб-версией: Левак, Haier, Hisense.
    val brands = listOf("Левак", "Haier", "Hisense")

    fun month(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())
    fun day(): String = SimpleDateFormat("d", Locale.US).format(Date())

    // Не превращаем повреждённые данные в пустую таблицу при записи:
    // иначе первая новая продажа могла бы затереть старые данные.
    private fun readValid(c: Context): JSONObject? {
        val raw = c.getSharedPreferences(PREFS, 0).getString(KEY, null) ?: return JSONObject()
        return try {
            JSONObject(raw).takeIf { valid(it) }
        } catch (_: Exception) {
            null
        }
    }

    fun load(c: Context): JSONObject = readValid(c) ?: JSONObject()

    fun save(c: Context, data: JSONObject) {
        if (!valid(data)) return
        saveRaw(c, data)
    }

    private fun saveRaw(c: Context, data: JSONObject) {
        c.getSharedPreferences(PREFS, 0).edit().putString(KEY, data.toString()).apply()
        SalesWidget.refresh(c)
    }

    private fun addHistory(c: Context, monthKey: String, dayKey: String, index: Int, before: Double, after: Double) {
        val prefs = c.getSharedPreferences(PREFS, 0)
        val history = try {
            JSONArray(prefs.getString(LOG_KEY, "[]") ?: "[]")
        } catch (_: Exception) {
            JSONArray()
        }
        history.put(
            JSONObject()
                .put("k", monthKey)
                .put("d", dayKey)
                .put("i", index)
                .put("a", before)
                .put("b", after)
                .put("t", System.currentTimeMillis())
        )
        val trimmed = JSONArray()
        val start = (history.length() - 100).coerceAtLeast(0)
        for (i in start until history.length()) trimmed.put(history.get(i))
        prefs.edit().putString(LOG_KEY, trimmed.toString()).apply()
    }

    fun add(c: Context, index: Int, amount: Double): Boolean =
        changeToday(c, index, amount, subtract = false)

    fun subtract(c: Context, index: Int, amount: Double): Boolean =
        changeToday(c, index, amount, subtract = true)

    private fun changeToday(c: Context, index: Int, amount: Double, subtract: Boolean): Boolean {
        if (index !in 0..2 || !amount.isFinite() || amount <= 0) return false
        val roundedAmount = round(amount * 100.0) / 100.0
        if (roundedAmount <= 0.0) return false

        val prefs = c.getSharedPreferences(PREFS, 0)
        val raw = prefs.getString(KEY, null)
        val data = if (raw == null) JSONObject() else try {
            JSONObject(raw).takeIf { valid(it) } ?: return false
        } catch (_: Exception) {
            return false
        }

        val monthKey = month()
        val dayKey = day()
        val monthData = data.optJSONObject(monthKey) ?: JSONObject().also { data.put(monthKey, it) }
        val values = monthData.optJSONArray(dayKey) ?: JSONArray(listOf(0, 0, 0))
        val before = values.optDouble(index, 0.0)
        val after = if (subtract) before - roundedAmount else before + roundedAmount
        if (after < -0.000001) return false

        values.put(index, (round(after * 100.0) / 100.0).coerceAtLeast(0.0))
        monthData.put(dayKey, values)
        if (!valid(data)) return false
        addHistory(c, monthKey, dayKey, index, before, values.optDouble(index))
        saveRaw(c, data)
        return true
    }

    fun totals(c: Context): DoubleArray {
        val out = doubleArrayOf(0.0, 0.0, 0.0)
        val monthData = load(c).optJSONObject(month()) ?: return out
        val keys = monthData.keys()
        while (keys.hasNext()) {
            val values = monthData.optJSONArray(keys.next()) ?: continue
            for (i in 0..2) out[i] += values.optDouble(i)
        }
        return out
    }

    // Оборот текущей календарной недели: с понедельника по сегодня включительно.
    // Поддерживает переход недели через границу месяца и года.
    fun weekTotal(c: Context): Double {
        val data = load(c)
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.HOUR_OF_DAY, 0)
        calendar.set(Calendar.MINUTE, 0)
        calendar.set(Calendar.SECOND, 0)
        calendar.set(Calendar.MILLISECOND, 0)
        val today = calendar.clone() as Calendar
        val offset = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
        calendar.add(Calendar.DAY_OF_MONTH, -offset)

        var total = 0.0
        while (!calendar.after(today)) {
            val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(calendar.time)
            val dayKey = calendar.get(Calendar.DAY_OF_MONTH).toString()
            val values = data.optJSONObject(monthKey)?.optJSONArray(dayKey)
            if (values != null) {
                for (i in 0..2) total += values.optDouble(i)
            }
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
        return total
    }

    fun valid(data: JSONObject): Boolean {
        val months = data.keys()
        while (months.hasNext()) {
            val key = months.next()
            if (!key.matches(Regex("""\d{4}-(0[1-9]|1[0-2])"""))) return false
            val parts = key.split("-")
            val year = parts[0].toIntOrNull() ?: return false
            val month = parts[1].toIntOrNull() ?: return false
            if (year !in 1900..9999) return false
            val maxDay = Calendar.getInstance().apply {
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month - 1)
                set(Calendar.DAY_OF_MONTH, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)

            val monthData = data.optJSONObject(key) ?: return false
            val days = monthData.keys()
            while (days.hasNext()) {
                val dayKey = days.next()
                val dayNumber = dayKey.toIntOrNull() ?: return false
                if (dayNumber !in 1..maxDay || dayKey != dayNumber.toString()) return false
                val values = monthData.optJSONArray(dayKey) ?: return false
                if (values.length() != 3) return false
                for (i in 0..2) {
                    val value = values.opt(i)
                    if (value !is Number || !value.toDouble().isFinite() || value.toDouble() < 0) return false
                }
            }
        }
        return true
    }
}
