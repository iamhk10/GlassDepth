package com.glassdepth.app

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.appcompat.app.AlertDialog
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * "New update available" popup.
 * Every GitHub Actions build publishes a Release named build-N (N = the build number = versionCode).
 * The app reads the latest release, and if N is higher than its own versionCode it shows the popup.
 * Needs a public repo. Costs nothing and uses no server of ours.
 */
object UpdateChecker {

    const val REPO = "iamhk10/GlassDepth"
    private const val API = "https://api.github.com/repos/$REPO/releases/latest"
    private const val CHECK_EVERY_MS = 6 * 60 * 60 * 1000L

    class Info(val build: Int, val name: String, val notes: String, val url: String)

    fun installedBuild(c: Context): Int = try {
        c.packageManager.getPackageInfo(c.packageName, 0).longVersionCode.toInt()
    } catch (e: Exception) {
        1
    }

    fun installedName(c: Context): String = try {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: ""
    } catch (e: Exception) {
        ""
    }

    /** Network call. Run on a background thread. Returns null if offline or no release yet. */
    fun fetchLatest(): Info? = try {
        val con = URL(API).openConnection() as HttpURLConnection
        con.connectTimeout = 8000
        con.readTimeout = 8000
        con.setRequestProperty("Accept", "application/vnd.github+json")
        con.setRequestProperty("User-Agent", "GlassDepth-app")
        if (con.responseCode != 200) {
            null
        } else {
            val j = JSONObject(con.inputStream.bufferedReader().use { it.readText() })
            val tag = j.optString("tag_name")
            val build = tag.substringAfterLast('-').toIntOrNull() ?: -1
            val assets = j.optJSONArray("assets")
            var apk = ""
            if (assets != null) {
                for (i in 0 until assets.length()) {
                    val u = assets.getJSONObject(i).optString("browser_download_url")
                    if (u.endsWith(".apk")) { apk = u; break }
                }
            }
            val url = if (apk.isNotEmpty()) apk else j.optString("html_url")
            Info(build, j.optString("name", tag), j.optString("body", "").trim(), url)
        }
    } catch (e: Exception) {
        null
    }

    /**
     * Checks in the background and shows the popup on [activity] if there is a newer build.
     * [manual] = true from the Settings button: ignores the 6 hour limit and "Later", and reports the result.
     */
    fun check(activity: Activity, manual: Boolean, onResult: ((String) -> Unit)? = null) {
        val prefs = activity.getSharedPreferences("glassdepth_update", Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!manual && now - prefs.getLong("last", 0L) < CHECK_EVERY_MS) return
        Thread {
            val info = fetchLatest()
            if (info != null || manual) prefs.edit().putLong("last", now).apply()
            val mine = installedBuild(activity)
            activity.runOnUiThread {
                if (activity.isFinishing || activity.isDestroyed) return@runOnUiThread
                when {
                    info == null -> onResult?.invoke(if (manual) "Could not check. Are you online?" else "")
                    info.build <= mine -> onResult?.invoke(if (manual) "You have the latest version." else "")
                    !manual && prefs.getInt("skip", 0) == info.build -> {}
                    else -> {
                        onResult?.invoke("Update available: ${info.name}")
                        show(activity, info, prefs.edit())
                    }
                }
            }
        }.start()
    }

    private fun show(activity: Activity, info: Info, edit: android.content.SharedPreferences.Editor) {
        val notes = info.notes.ifEmpty { "Bug fixes and improvements." }
            .replace("**", "").replace("\r", "")
        AlertDialog.Builder(activity)
            .setTitle("Update available")
            .setMessage("${info.name}\n\n$notes")
            .setPositiveButton("Update") { _, _ ->
                try {
                    activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.url)))
                } catch (e: ActivityNotFoundException) {
                    // no browser: nothing else we can do
                }
            }
            .setNegativeButton("Later") { _, _ -> edit.putInt("skip", info.build).apply() }
            .setCancelable(true)
            .show()
    }
}
