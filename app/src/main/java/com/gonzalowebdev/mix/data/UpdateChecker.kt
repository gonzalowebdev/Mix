package com.gonzalowebdev.mix.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(val tag: String, val build: Int, val url: String)

sealed class UpdateResult {
    data class Available(val info: UpdateInfo) : UpdateResult()
    object UpToDate : UpdateResult()

    /** [detail] dice qué falló (por ejemplo "HTTP 403" o "UnknownHostException"). */
    data class Error(val detail: String) : UpdateResult()
}

/** Consulta la última versión publicada en GitHub (única conexión a internet de la app). */
object UpdateChecker {
    private const val REPO = "https://github.com/gonzalowebdev/Mix"
    private const val URL_LATEST = "$REPO/releases/latest"
    private const val URL_API = "https://api.github.com/repos/gonzalowebdev/Mix/releases?per_page=1"
    private const val UA = "Mix-Android-Updater"

    private fun open(url: String): HttpURLConnection {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 10_000
        conn.readTimeout = 10_000
        conn.setRequestProperty("User-Agent", UA)
        return conn
    }

    private fun describe(e: Exception): String =
        e.javaClass.simpleName + (e.message?.let { ": " + it.take(60) } ?: "")

    private fun result(tag: String, url: String, currentBuild: Int): UpdateResult {
        val build = Regex("\\d+").find(tag)?.value?.toIntOrNull() ?: 0
        return if (build > currentBuild) UpdateResult.Available(UpdateInfo(tag, build, url)) else UpdateResult.UpToDate
    }

    /**
     * Primero mira a dónde redirige "releases/latest" de GitHub (no usa la API, así que no tiene límite
     * de consultas). Si eso falla, prueba con la API. Si las dos fallan, dice por qué.
     */
    suspend fun check(currentBuild: Int): UpdateResult = withContext(Dispatchers.IO) {
        val problems = ArrayList<String>()

        try {
            val conn = open(URL_LATEST)
            conn.instanceFollowRedirects = false
            val code = conn.responseCode
            val location = conn.getHeaderField("Location")
            conn.disconnect()
            when {
                code in 300..399 && location != null && "/tag/" in location -> {
                    val tag = location.substringAfterLast("/tag/").substringBefore('?')
                    return@withContext result(tag, "$REPO/releases/download/$tag/Mix.apk", currentBuild)
                }
                code == 404 -> return@withContext UpdateResult.UpToDate
                else -> problems += "releases/latest HTTP $code"
            }
        } catch (e: Exception) {
            problems += "releases/latest ${describe(e)}"
        }

        try {
            val conn = open(URL_API)
            conn.setRequestProperty("Accept", "application/vnd.github+json")
            val code = conn.responseCode
            if (code != 200) {
                conn.disconnect()
                problems += "API HTTP $code"
            } else {
                val text = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val arr = JSONArray(text)
                if (arr.length() == 0) return@withContext UpdateResult.UpToDate
                val release = arr.getJSONObject(0)
                val tag = release.getString("tag_name")
                val assets = release.getJSONArray("assets")
                val url = if (assets.length() > 0) {
                    assets.getJSONObject(0).getString("browser_download_url")
                } else {
                    release.getString("html_url")
                }
                return@withContext result(tag, url, currentBuild)
            }
        } catch (e: Exception) {
            problems += "API ${describe(e)}"
        }

        UpdateResult.Error(problems.joinToString(" · "))
    }
}
