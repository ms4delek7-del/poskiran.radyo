package com.mehmetdelek.mp3alarm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

data class AlarmItem(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: Set<Int>, // Calendar.MONDAY .. Calendar.SUNDAY
    val mp3UriString: String,
    val mp3Label: String,
    val enabled: Boolean
) {
    fun formattedTime(): String = String.format("%02d:%02d", hour, minute)

    fun formattedDays(): String {
        if (daysOfWeek.size == 7) return "Her Gün"
        val weekdays = setOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY
        )
        if (daysOfWeek == weekdays) return "Hafta İçi"
        val map = mapOf(
            Calendar.MONDAY to "Pzt",
            Calendar.TUESDAY to "Sal",
            Calendar.WEDNESDAY to "Çar",
            Calendar.THURSDAY to "Per",
            Calendar.FRIDAY to "Cum",
            Calendar.SATURDAY to "Cmt",
            Calendar.SUNDAY to "Paz"
        )
        val order = listOf(
            Calendar.MONDAY, Calendar.TUESDAY, Calendar.WEDNESDAY,
            Calendar.THURSDAY, Calendar.FRIDAY, Calendar.SATURDAY, Calendar.SUNDAY
        )
        return order.filter { it in daysOfWeek }.mapNotNull { map[it] }.joinToString(", ")
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("hour", hour)
        put("minute", minute)
        put("mp3UriString", mp3UriString)
        put("mp3Label", mp3Label)
        put("enabled", enabled)
        put("days", JSONArray(daysOfWeek.toList()))
    }

    companion object {
        fun fromJson(obj: JSONObject): AlarmItem {
            val daysArr = obj.optJSONArray("days") ?: JSONArray()
            val days = mutableSetOf<Int>()
            for (i in 0 until daysArr.length()) {
                days.add(daysArr.getInt(i))
            }
            return AlarmItem(
                id = obj.getInt("id"),
                hour = obj.getInt("hour"),
                minute = obj.getInt("minute"),
                daysOfWeek = if (days.isEmpty()) setOf(Calendar.MONDAY) else days,
                mp3UriString = obj.optString("mp3UriString", ""),
                mp3Label = obj.optString("mp3Label", "MP3 Seçilmedi"),
                enabled = obj.optBoolean("enabled", true)
            )
        }
    }
}

object AlarmStorage {
    private const val PREFS = "mp3_alarm_prefs"
    private const val KEY_ALARMS = "alarms_json"

    fun loadAlarms(context: Context): MutableList<AlarmItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ALARMS, "[]") ?: "[]"
        val arr = JSONArray(raw)
        val list = mutableListOf<AlarmItem>()
        for (i in 0 until arr.length()) {
            list.add(AlarmItem.fromJson(arr.getJSONObject(i)))
        }
        return list
    }

    fun saveAlarms(context: Context, alarms: List<AlarmItem>) {
        val arr = JSONArray()
        alarms.forEach { arr.put(it.toJson()) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALARMS, arr.toString())
            .apply()
    }
}
