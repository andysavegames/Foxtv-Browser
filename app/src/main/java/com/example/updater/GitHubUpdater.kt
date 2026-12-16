package com.example.updater

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdateInfo(
    val versionCode: Int,
    val versionName: String,
    val apkUrl: String,
    val changelog: String,
    val isUpdateAvailable: Boolean,
    val isBeta: Boolean = false,
)

object GitHubUpdater {
    const val DEFAULT_VERSION_JSON_URL =
        "https://raw.githubusercontent.com/andysavegames/Foxtv-Browser/main/version.json"

    suspend fun checkForUpdate(
        versionJsonUrl: String,
        includeBeta: Boolean = false,
    ): Result<AppUpdateInfo> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanUrl = versionJsonUrl.trim().ifBlank { DEFAULT_VERSION_JSON_URL }
            require(cleanUrl.startsWith("http://") || cleanUrl.startsWith("https://")) {
                "Invalid version.json URL"
            }
            val conn = (URL(cleanUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "FoxtvBrowser/${BuildConfig.VERSION_NAME}")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                throw IllegalStateException("HTTP $code fetching version.json")
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()

            val json = JSONObject(text)
            var chosenCode = json.getInt("versionCode")
            var chosenName = json.optString("versionName", chosenCode.toString())
            var chosenUrl = json.getString("apkUrl")
            var chosenChangelog = json.optString("changelog", "Bug fixes and improvements.")
            var isBeta = false

            if (includeBeta && json.has("beta") && !json.isNull("beta")) {
                val betaObj = json.getJSONObject("beta")
                val betaCode = betaObj.optInt("versionCode", 0)
                if (betaCode >= chosenCode && betaObj.has("apkUrl")) {
                    chosenCode = betaCode
                    chosenName = betaObj.optString("versionName", "$betaCode-beta")
                    chosenUrl = betaObj.getString("apkUrl")
                    chosenChangelog = betaObj.optString("changelog", "Beta preview build.")
                    isBeta = true
                }
            }

            AppUpdateInfo(
                versionCode = chosenCode,
                versionName = chosenName,
                apkUrl = chosenUrl,
                changelog = chosenChangelog,
                isUpdateAvailable = chosenCode > BuildConfig.VERSION_CODE,
                isBeta = isBeta,
            )
        }
    }
}
