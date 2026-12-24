package io.github.andrianleah.cathode.core.update

import java.io.IOException
import org.json.JSONException
import org.json.JSONObject

/** A published release, with its APK for this TV; [sha256] is null when GitHub gives none. */
data class Release(val version: Version, val changes: List<String>, val url: String, val size: Long, val sha256: String?)

fun interface ReleaseSource {
    /** The newest release; null when there is none for this TV. An [IOException] is no answer. */
    @Throws(IOException::class)
    fun latest(): Release?
}

private const val LATEST = "https://api.github.com/repos/AndrianLeah/cathode/releases/latest"
private const val MAX_CHANGES = 6
private const val CHANGE = "- "
private const val SHA256 = "sha256:"

/**
 * The project's latest release, asked of GitHub without a token (60 requests an hour for each address). The APK is
 * `cathode-<abi>.apk` for the first of [abis] that the release has.
 */
class GitHubReleases(private val http: Http, private val version: String, private val abis: List<String>) : ReleaseSource {
    override fun latest(): Release? {
        val headers = mapOf(
            "Accept" to "application/vnd.github+json",
            "X-GitHub-Api-Version" to "2022-11-28",
            "User-Agent" to "Cathode/$version",
        )
        http.get(LATEST, headers).use { reply ->
            // Nothing is published yet.
            if (reply.code == 404) return null
            if (reply.code != 200) throw IOException("GitHub answered ${reply.code}")
            return try {
                release(JSONObject(reply.body.readBytes().decodeToString()))
            } catch (e: JSONException) {
                throw IOException("GitHub's answer is no release", e)
            }
        }
    }

    private fun release(json: JSONObject): Release? {
        if (json.optBoolean("draft") || json.optBoolean("prerelease")) return null
        val version = Version.parse(json.getString("tag_name")) ?: return null
        val listed = json.getJSONArray("assets")
        val assets = (0 until listed.length()).map(listed::getJSONObject).associateBy { it.getString("name") }
        val apk = abis.firstNotNullOfOrNull { assets["cathode-$it.apk"] } ?: return null
        val notes = if (json.isNull("body")) "" else json.getString("body")
        val changes = notes.lineSequence().filter { it.startsWith(CHANGE) }
            .map { it.removePrefix(CHANGE).trim() }.filter(String::isNotEmpty).take(MAX_CHANGES).toList()
        val digest = apk.optString("digest").takeIf { it.startsWith(SHA256) }?.removePrefix(SHA256)
        return Release(version, changes, apk.getString("browser_download_url"), apk.getLong("size"), digest)
    }
}
