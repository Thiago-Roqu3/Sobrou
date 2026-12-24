package com.sobrou.app.updates

import org.json.JSONArray
import java.io.IOException
import java.net.URL
import javax.net.ssl.HttpsURLConnection

internal object GitHubReleases {
    private val pattern = Regex("""v?([0-9]{1,8})[.]([0-9]{1,8})[.]([0-9]{1,8})(-beta)?""")

    private fun rank(tag: String): java.math.BigInteger? {
        val match = pattern.matchEntire(tag) ?: return null
        val parts = match.groupValues
        val number = (1..3).joinToString("") { parts[it].padStart(8, '0') }.toBigInteger()
        return number.shiftLeft(1) + (if (parts[4].isEmpty()) 1 else 0).toBigInteger()
    }

    fun newer(tag: String, installed: String): Boolean {
        val remote = rank(tag) ?: return false
        val local = rank(installed) ?: return false
        return remote > local
    }

    fun latest(json: String): String? {
        val list = JSONArray(json)
        return (0 until list.length()).mapNotNull { index ->
            val release = list.optJSONObject(index) ?: return@mapNotNull null
            if (release.optBoolean("draft")) return@mapNotNull null
            val tag = release.optString("tag_name")
            if (!tag.startsWith("v") || rank(tag) == null) return@mapNotNull null
            val assets = release.optJSONArray("assets") ?: return@mapNotNull null
            tag.takeIf {
                (0 until assets.length()).any { i ->
                    val file = assets.optJSONObject(i)
                    file?.optString("state") == "uploaded" &&
                        file.optString("name") == "Sobrou-${tag.drop(1)}.apk"
                }
            }
        }.maxByOrNull { requireNotNull(rank(it)) }
    }

    fun fetch(): String? {
        val url = URL("https://api.github.com/repos/Thiago-Roqu3/Sobrou/releases?per_page=20")
        val connection = url.openConnection() as HttpsURLConnection
        try {
            connection.instanceFollowRedirects = false
            connection.connectTimeout = 10000
            connection.readTimeout = 10000
            connection.setRequestProperty("User-Agent", "Sobrou-Android")
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode != 200) throw IOException()
            return connection.inputStream.bufferedReader().use { latest(it.readText()) }
        } finally {
            connection.disconnect()
        }
    }
}
