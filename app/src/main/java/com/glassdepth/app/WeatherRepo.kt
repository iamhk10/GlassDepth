package com.glassdepth.app

import android.content.Context
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import kotlin.math.roundToInt

/** Open-Meteo: free, no key, no account. All calls here block, so run them off the main thread. */
object WeatherRepo {

    private fun get(url: String): String? = try {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        c.requestMethod = "GET"
        val ok = c.responseCode == 200
        val body = if (ok) c.inputStream.bufferedReader().use { it.readText() } else null
        c.disconnect()
        body
    } catch (e: Exception) {
        null
    }

    /** Finds a city by name. Returns "Name, Country", latitude, longitude, or null. */
    fun searchCity(name: String): Triple<String, Float, Float>? {
        val q = URLEncoder.encode(name.trim(), "UTF-8")
        val body = get("https://geocoding-api.open-meteo.com/v1/search?name=$q&count=1&language=en&format=json")
            ?: return null
        return try {
            val r = JSONObject(body).optJSONArray("results")?.optJSONObject(0) ?: return null
            val label = r.optString("name") +
                (if (r.has("country")) ", " + r.optString("country") else "")
            Triple(label, r.getDouble("latitude").toFloat(), r.getDouble("longitude").toFloat())
        } catch (e: Exception) {
            null
        }
    }

    /** Downloads current weather for the saved city and stores it. Returns true on success. */
    fun refresh(ctx: Context): Boolean {
        if (!Prefs.hasCity(ctx)) return false
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${Prefs.lat(ctx)}&longitude=${Prefs.lon(ctx)}" +
            "&current=temperature_2m,apparent_temperature,weather_code,is_day&timezone=auto"
        val body = get(url) ?: return false
        return try {
            val cur = JSONObject(body).getJSONObject("current")
            Prefs.saveWeather(
                ctx,
                cur.getDouble("temperature_2m").roundToInt(),
                cur.getDouble("apparent_temperature").roundToInt(),
                cur.getInt("weather_code"),
                cur.optInt("is_day", 1) == 1
            )
            true
        } catch (e: Exception) {
            false
        }
    }

    fun describe(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..67, in 80..82 -> "Rain"
        in 71..77, 85, 86 -> "Snow"
        in 95..99 -> "Thunderstorm"
        else -> "Weather"
    }

    /** 0 sun/moon, 1 cloud with sun, 2 cloud, 3 rain, 4 snow, 5 thunder, 6 fog */
    fun iconKind(code: Int): Int = when (code) {
        0 -> 0
        1, 2 -> 1
        3 -> 2
        45, 48 -> 6
        in 51..67, in 80..82 -> 3
        in 71..77, 85, 86 -> 4
        in 95..99 -> 5
        else -> 2
    }
}
