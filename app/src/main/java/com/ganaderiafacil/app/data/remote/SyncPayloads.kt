package com.ganaderiafacil.app.data.remote

import com.google.gson.annotations.SerializedName

/**
 * Unified text sync envelope sent to Google Apps Script Web App.
 * Every row carries a stable primary ID so Apps Script performs idempotent upsert without duplicates.
 */
data class SheetRowUpsert(
    @SerializedName("sheet") val sheet: String, // Compras | Ventas | Rentas | Resumen_Ganado
    @SerializedName("id_column") val idColumn: String, // e.g. "ID_Fila", "ID_Renta", "ID_Animal"
    @SerializedName("record_id") val recordId: String,
    @SerializedName("data") val data: Map<String, Any?>
)

data class TextSyncBatchRequest(
    @SerializedName("action") val action: String = "upsert_batch",
    @SerializedName("secret") val secret: String = "",
    @SerializedName("rows") val rows: List<SheetRowUpsert>
)

data class TextSyncBatchResponse(
    @SerializedName("ok") val ok: Boolean = false,
    @SerializedName("upserted") val upserted: Int = 0,
    @SerializedName("error") val error: String? = null
)

data class PhotoUploadRequest(
    @SerializedName("action") val action: String = "upload_photo",
    @SerializedName("secret") val secret: String = "",
    @SerializedName("animal_id") val animalId: String,
    @SerializedName("file_name") val fileName: String,
    @SerializedName("mime_type") val mimeType: String = "image/jpeg",
    @SerializedName("base64_data") val base64Data: String
)

data class PhotoUploadResponse(
    @SerializedName("ok") val ok: Boolean = false,
    @SerializedName("drive_url") val driveUrl: String? = null,
    @SerializedName("file_id") val fileId: String? = null,
    @SerializedName("error") val error: String? = null
)

data class PhotoQueuePayload(
    @SerializedName("animal_id") val animalId: String,
    @SerializedName("local_photo_path") val localPhotoPath: String
)
