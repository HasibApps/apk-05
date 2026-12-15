package com.hasib.guide.data

import android.accounts.Account
import android.content.Context
import android.content.Intent
import com.hasib.guide.R
import com.google.android.gms.auth.GoogleAuthUtil
import com.google.android.gms.auth.UserRecoverableAuthException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Google Drive backup/restore (Drive REST v3, scope: drive.file).
 * Folder  : <app name>   (e.g. "PDF Library")
 * Files   : <app name>_v1.json, <app name>_v2.json, ...
 */
object DriveBackupManager {

    const val SCOPE_DRIVE_FILE = "https://www.googleapis.com/auth/drive.file"
    private const val PREFS = "drive_backup_prefs"
    private const val KEY_EMAIL = "account_email"
    private const val FOLDER_MIME = "application/vnd.google-apps.folder"
    private const val API = "https://www.googleapis.com/drive/v3/files"
    private const val UPLOAD = "https://www.googleapis.com/upload/drive/v3/files"
    private val VERSION_REGEX = Regex("_v(\\d+)\\.json$")

    class NeedsConsentException(val intent: Intent) : Exception("Drive permission required")
    class NoBackupException : Exception("No backup found")
    class DriveException(val code: Int, message: String) : Exception(message)

    data class LatestBackup(val name: String, val content: String)

    fun savedEmail(context: Context): String? =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_EMAIL, null)

    fun saveEmail(context: Context, email: String?) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().apply {
            if (email == null) remove(KEY_EMAIL) else putString(KEY_EMAIL, email)
        }.apply()
    }

    suspend fun backup(context: Context, email: String, json: String): String =
        withContext(Dispatchers.IO) {
            val appName = context.getString(R.string.app_name)
            val folderId = findFolder(context, email, appName)
                ?: createFolder(context, email, appName)
            val files = listFiles(context, email, folderId)
            val nextVersion = (files.maxOfOrNull { versionOf(it.second) } ?: 0) + 1
            val fileName = "${appName}_v$nextVersion.json"
            upload(context, email, folderId, fileName, json)
            fileName
        }

    suspend fun fetchLatest(context: Context, email: String): LatestBackup =
        withContext(Dispatchers.IO) {
            val appName = context.getString(R.string.app_name)
            val folderId = findFolder(context, email, appName) ?: throw NoBackupException()
            val latest = listFiles(context, email, folderId)
                .filter { versionOf(it.second) > 0 }
                .maxByOrNull { versionOf(it.second) } ?: throw NoBackupException()
            val body = authed(context, email) { token ->
                request("GET", "$API/${latest.first}?alt=media", token, null, null)
            }
            LatestBackup(latest.second, body)
        }

    // ---- Drive helpers ----------------------------------------------------

    private fun versionOf(name: String): Int =
        VERSION_REGEX.find(name)?.groupValues?.get(1)?.toIntOrNull() ?: 0

    private fun esc(s: String) = s.replace("\\", "\\\\").replace("'", "\\'")
    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun findFolder(context: Context, email: String, name: String): String? {
        val q = "mimeType='$FOLDER_MIME' and name='${esc(name)}' and trashed=false"
        val res = authed(context, email) { token ->
            request("GET", "$API?q=${enc(q)}&fields=${enc("files(id,name)")}&spaces=drive", token, null, null)
        }
        val arr = JSONObject(res).optJSONArray("files") ?: JSONArray()
        return if (arr.length() > 0) arr.getJSONObject(0).getString("id") else null
    }

    private fun createFolder(context: Context, email: String, name: String): String {
        val meta = JSONObject().put("name", name).put("mimeType", FOLDER_MIME).toString()
        val res = authed(context, email) { token ->
            request("POST", "$API?fields=id", token, meta.toByteArray(Charsets.UTF_8),
                "application/json; charset=UTF-8")
        }
        return JSONObject(res).getString("id")
    }

    /** returns list of (id, name) */
    private fun listFiles(context: Context, email: String, folderId: String): List<Pair<String, String>> {
        val q = "'$folderId' in parents and trashed=false and mimeType!='$FOLDER_MIME'"
        val res = authed(context, email) { token ->
            request("GET", "$API?q=${enc(q)}&pageSize=1000&fields=${enc("files(id,name)")}", token, null, null)
        }
        val arr = JSONObject(res).optJSONArray("files") ?: JSONArray()
        return (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            o.getString("id") to o.getString("name")
        }
    }

    private fun upload(context: Context, email: String, folderId: String, name: String, content: String) {
        val boundary = "pdflib_" + System.currentTimeMillis()
        val meta = JSONObject()
            .put("name", name)
            .put("mimeType", "application/json")
            .put("parents", JSONArray().put(folderId))
            .toString()
        val out = ByteArrayOutputStream()
        fun w(s: String) = out.write(s.toByteArray(Charsets.UTF_8))
        w("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n$meta\r\n")
        w("--$boundary\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n")
        w(content)
        w("\r\n--$boundary--")
        authed(context, email) { token ->
            request("POST", "$UPLOAD?uploadType=multipart&fields=id", token, out.toByteArray(),
                "multipart/related; boundary=$boundary")
        }
    }

    // ---- Auth + HTTP ------------------------------------------------------

    private class AuthExpired : Exception()

    private fun <T> authed(context: Context, email: String, block: (String) -> T): T {
        val account = Account(email, "com.google")
        var token = fetchToken(context, account)
        return try {
            block(token)
        } catch (_: AuthExpired) {
            GoogleAuthUtil.clearToken(context, token)
            token = fetchToken(context, account)
            try {
                block(token)
            } catch (_: AuthExpired) {
                throw DriveException(401, "Authorization failed")
            }
        }
    }

    private fun fetchToken(context: Context, account: Account): String =
        try {
            GoogleAuthUtil.getToken(context, account, "oauth2:$SCOPE_DRIVE_FILE")
        } catch (e: UserRecoverableAuthException) {
            val i = e.intent
            if (i != null) throw NeedsConsentException(i) else throw e
        }

    private fun request(
        method: String,
        url: String,
        token: String,
        body: ByteArray?,
        contentType: String?
    ): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = 20_000
            conn.readTimeout = 60_000
            conn.setRequestProperty("Authorization", "Bearer $token")
            if (body != null) {
                conn.doOutput = true
                conn.setRequestProperty("Content-Type", contentType ?: "application/json")
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            if (code == 401) throw AuthExpired()
            if (code in 200..299) {
                return conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
            val err = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            throw DriveException(code, err)
        } finally {
            conn.disconnect()
        }
    }
}
