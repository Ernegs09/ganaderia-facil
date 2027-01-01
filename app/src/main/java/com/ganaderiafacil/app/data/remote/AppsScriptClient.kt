package com.ganaderiafacil.app.data.remote

import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

interface SyncTransport {
    suspend fun syncTextRows(
        endpointUrl: String,
        secret: String,
        rows: List<SheetRowUpsert>
    ): Result<TextSyncBatchResponse>

    suspend fun uploadPhoto(
        endpointUrl: String,
        secret: String,
        animalId: String,
        fileName: String,
        base64Data: String
    ): Result<PhotoUploadResponse>
}

/**
 * OkHttp client for Google Apps Script Web App endpoints.
 * Follows redirects automatically (required for Apps Script `script.google.com/macros/s/.../exec`).
 */
class AppsScriptClient(
    private val gson: Gson = Gson(),
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) : SyncTransport {

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    override suspend fun syncTextRows(
        endpointUrl: String,
        secret: String,
        rows: List<SheetRowUpsert>
    ): Result<TextSyncBatchResponse> = withContext(Dispatchers.IO) {
        if (endpointUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Configura la URL de Google Apps Script en el menú ⋮")
            )
        }
        val payload = TextSyncBatchRequest(secret = secret, rows = rows)
        executePost(endpointUrl, gson.toJson(payload), TextSyncBatchResponse::class.java)
            .mapCatching { resp ->
                if (!resp.ok) {
                    throw IOException(resp.error ?: "Google Sheets rechazó la actualización")
                }
                resp
            }
    }

    override suspend fun uploadPhoto(
        endpointUrl: String,
        secret: String,
        animalId: String,
        fileName: String,
        base64Data: String
    ): Result<PhotoUploadResponse> = withContext(Dispatchers.IO) {
        if (endpointUrl.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Configura la URL de Google Apps Script en el menú ⋮")
            )
        }
        val payload = PhotoUploadRequest(
            secret = secret,
            animalId = animalId,
            fileName = fileName,
            base64Data = base64Data
        )
        executePost(endpointUrl, gson.toJson(payload), PhotoUploadResponse::class.java)
            .mapCatching { resp ->
                if (!resp.ok || resp.driveUrl.isNullOrBlank()) {
                    throw IOException(resp.error ?: "No se pudo subir la foto a Google Drive")
                }
                resp
            }
    }

    private fun <T> executePost(url: String, jsonBody: String, responseClass: Class<T>): Result<T> {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .post(jsonBody.toRequestBody(jsonMediaType))
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("HTTP ${response.code}: ${bodyStr.take(180)}")
                }
                gson.fromJson(bodyStr, responseClass)
                    ?: throw IOException("Respuesta vacía del servidor")
            }
        }
    }
}
