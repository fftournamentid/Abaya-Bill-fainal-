package com.example.util

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.BuildConfig
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import java.io.IOException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

data class DriveBackupFile(
    val id: String,
    val name: String,
    val modifiedTime: String,
    val sizeBytes: Long,
)

sealed class DriveAuthResult {
    data class Authorized(val email: String, val accessToken: String) : DriveAuthResult()
    data class NeedsConsent(val email: String, val intentSender: IntentSender) : DriveAuthResult()
    data object Cancelled : DriveAuthResult()
    data class Error(val message: String) : DriveAuthResult()
}

/**
 * One-tap Google Drive backup client using Credential Manager + Google Play Services
 * AuthorizationClient (drive.file scope) + Drive REST v3 API via OkHttp.
 * Handles silent token refresh on 401 expiry and stores backups in "Abaya Bill Backups".
 */
object GoogleDriveBackupManager {

    private const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive.file"
    private const val FOLDER_NAME = "Abaya Bill Backups"
    private const val DRIVE_API = "https://www.googleapis.com/drive/v3/files"
    private const val DRIVE_UPLOAD_API = "https://www.googleapis.com/upload/drive/v3/files?uploadType=multipart"

    @Volatile
    private var cachedAccessToken: String? = null

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .build()
    }

    fun isConfigured(): Boolean {
        val id = BuildConfig.GOOGLE_DRIVE_WEB_CLIENT_ID.trim()
        return id.isNotEmpty() && !id.startsWith("YOUR_")
    }

    /**
     * Step 1: One-tap native Google Sign-In via Jetpack Credential Manager, followed by
     * requesting the drive.file OAuth access token via AuthorizationClient.
     */
    suspend fun connectGoogleDrive(activity: Activity): DriveAuthResult {
        val webClientId = BuildConfig.GOOGLE_DRIVE_WEB_CLIENT_ID.trim()
        if (!isConfigured()) {
            return DriveAuthResult.Error(
                "Google Drive OAuth Client ID is not configured in this build yet. Use Save file / Restore file below, or add GOOGLE_DRIVE_WEB_CLIENT_ID in .env / Secrets."
            )
        }

        val email = try {
            val credentialManager = CredentialManager.create(activity)
            val option = GetSignInWithGoogleOption.Builder(webClientId).build()
            val request = GetCredentialRequest.Builder()
                .addCredentialOption(option)
                .build()
            val response = credentialManager.getCredential(activity, request)
            val cred = response.credential
            if (cred is CustomCredential && cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                GoogleIdTokenCredential.createFrom(cred.data).id
            } else {
                ""
            }
        } catch (_: GetCredentialCancellationException) {
            return DriveAuthResult.Cancelled
        } catch (e: Exception) {
            return DriveAuthResult.Error(e.localizedMessage ?: "Google Sign-In failed")
        }

        return requestDriveAuthorization(activity, email)
    }

    /**
     * Requests or silently refreshes the OAuth 2.0 access token for drive.file.
     */
    suspend fun requestDriveAuthorization(context: Context, email: String): DriveAuthResult {
        return try {
            val authReq = AuthorizationRequest.builder()
                .setRequestedScopes(listOf(Scope(DRIVE_SCOPE)))
                .build()
            val result = suspendCancellableCoroutine { cont ->
                Identity.getAuthorizationClient(context)
                    .authorize(authReq)
                    .addOnSuccessListener { res -> cont.resume(res) }
                    .addOnFailureListener { ex -> cont.resumeWithException(ex) }
            }
            if (result.hasResolution()) {
                val pending = result.pendingIntent
                if (pending != null) {
                    DriveAuthResult.NeedsConsent(email, pending.intentSender)
                } else {
                    DriveAuthResult.Error("Google Drive permission is required")
                }
            } else {
                val token = result.accessToken
                if (token.isNullOrBlank()) {
                    DriveAuthResult.Error("Could not obtain Google Drive access token")
                } else {
                    cachedAccessToken = token
                    DriveAuthResult.Authorized(email, token)
                }
            }
        } catch (e: Exception) {
            DriveAuthResult.Error(e.localizedMessage ?: "Google Drive authorization failed")
        }
    }

    fun extractTokenFromConsentResult(context: Context, data: Intent?): String? {
        if (data == null) return null
        return runCatching {
            val res = Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)
            res.accessToken?.also { cachedAccessToken = it }
        }.getOrNull()
    }

    fun clearSession() {
        cachedAccessToken = null
    }

    private suspend fun getValidToken(context: Context, forceRefresh: Boolean = false): String {
        if (!forceRefresh) {
            cachedAccessToken?.let { if (it.isNotBlank()) return it }
        }
        cachedAccessToken = null
        return when (val auth = requestDriveAuthorization(context, "")) {
            is DriveAuthResult.Authorized -> auth.accessToken
            is DriveAuthResult.NeedsConsent -> throw IOException("NEEDS_RECONNECT")
            is DriveAuthResult.Cancelled -> throw IOException("CANCELLED")
            is DriveAuthResult.Error -> throw IOException(auth.message)
        }
    }

    private suspend fun <T> withTokenRetry(context: Context, block: (token: String) -> T): T {
        val token = getValidToken(context, forceRefresh = false)
        return try {
            withContext(Dispatchers.IO) { block(token) }
        } catch (e: UnauthorizedDriveException) {
            // Silent re-authentication on token expiry
            val refreshed = getValidToken(context, forceRefresh = true)
            withContext(Dispatchers.IO) { block(refreshed) }
        }
    }

    private class UnauthorizedDriveException : IOException("Token expired")

    private fun executeChecked(request: Request): String {
        httpClient.newCall(request).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (resp.code == 401) throw UnauthorizedDriveException()
            if (!resp.isSuccessful) throw IOException("Drive API error ${resp.code}: $body")
            return body
        }
    }

    private fun findOrCreateFolderId(token: String): String {
        val query = "mimeType='application/vnd.google-apps.folder' and name='$FOLDER_NAME' and trashed=false"
        val encoded = URLEncoder.encode(query, "UTF-8")
        val listReq = Request.Builder()
            .url("$DRIVE_API?q=$encoded&fields=files(id,name)&spaces=drive")
            .header("Authorization", "Bearer $token")
            .get()
            .build()
        val listBody = executeChecked(listReq)
        val files = JSONObject(listBody).optJSONArray("files")
        if (files != null && files.length() > 0) {
            return files.getJSONObject(0).getString("id")
        }

        val meta = JSONObject().apply {
            put("name", FOLDER_NAME)
            put("mimeType", "application/vnd.google-apps.folder")
        }
        val createReq = Request.Builder()
            .url("$DRIVE_API?fields=id")
            .header("Authorization", "Bearer $token")
            .post(meta.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
            .build()
        val created = executeChecked(createReq)
        return JSONObject(created).getString("id")
    }

    suspend fun uploadBackup(context: Context, fileName: String, jsonText: String): DriveBackupFile {
        return withTokenRetry(context) { token ->
            val folderId = findOrCreateFolderId(token)
            val boundary = "AbayaBillBoundary${System.currentTimeMillis()}"
            val meta = JSONObject().apply {
                put("name", fileName)
                put("mimeType", "application/json")
                put("parents", org.json.JSONArray().put(folderId))
            }
            val multipartBody = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(meta.toString())
                append("\r\n--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(jsonText)
                append("\r\n--$boundary--")
            }
            val req = Request.Builder()
                .url("$DRIVE_UPLOAD_API&fields=id,name,modifiedTime,size")
                .header("Authorization", "Bearer $token")
                .post(multipartBody.toRequestBody("multipart/related; boundary=$boundary".toMediaType()))
                .build()
            val res = JSONObject(executeChecked(req))
            DriveBackupFile(
                id = res.getString("id"),
                name = res.optString("name", fileName),
                modifiedTime = res.optString("modifiedTime", ""),
                sizeBytes = res.optString("size", "0").toLongOrNull() ?: jsonText.toByteArray().size.toLong(),
            )
        }
    }

    suspend fun listBackups(context: Context): List<DriveBackupFile> {
        return withTokenRetry(context) { token ->
            val folderId = findOrCreateFolderId(token)
            val query = "'$folderId' in parents and trashed=false"
            val encoded = URLEncoder.encode(query, "UTF-8")
            val req = Request.Builder()
                .url("$DRIVE_API?q=$encoded&orderBy=modifiedTime%20desc&fields=files(id,name,modifiedTime,size)&pageSize=25")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            val json = JSONObject(executeChecked(req))
            val arr = json.optJSONArray("files") ?: return@withTokenRetry emptyList()
            List(arr.length()) { i ->
                val f = arr.getJSONObject(i)
                DriveBackupFile(
                    id = f.getString("id"),
                    name = f.optString("name", "backup.json"),
                    modifiedTime = f.optString("modifiedTime", ""),
                    sizeBytes = f.optString("size", "0").toLongOrNull() ?: 0L,
                )
            }
        }
    }

    suspend fun downloadBackupJson(context: Context, fileId: String): String {
        return withTokenRetry(context) { token ->
            val req = Request.Builder()
                .url("$DRIVE_API/$fileId?alt=media")
                .header("Authorization", "Bearer $token")
                .get()
                .build()
            executeChecked(req)
        }
    }
}
