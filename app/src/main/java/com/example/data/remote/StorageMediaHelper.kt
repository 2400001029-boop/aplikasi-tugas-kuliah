package com.example.data.remote

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.File

data class UploadedMediaResult(
    val downloadUrl: String,
    val fileName: String,
    val uploadedToCloud: Boolean
)

class StorageMediaHelper(
    private val storage: FirebaseStorage = FirebaseStorage.getInstance()
) {
    suspend fun uploadMediaFile(
        context: Context,
        uid: String,
        folder: String,
        uri: Uri,
        fallbackName: String
    ): UploadedMediaResult {
        val displayName = resolveFileName(context, uri) ?: fallbackName
        val safeName = displayName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val ref = storage.reference
            .child("counseling_media")
            .child(uid)
            .child(folder)
            .child("${System.currentTimeMillis()}_$safeName")

        return try {
            ref.putFile(uri).await()
            val url = ref.downloadUrl.await().toString()
            UploadedMediaResult(
                downloadUrl = url,
                fileName = displayName,
                uploadedToCloud = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("StorageMediaHelper", "Firebase Storage upload fallback to local URI: ${e.message}")
            UploadedMediaResult(
                downloadUrl = uri.toString(),
                fileName = displayName,
                uploadedToCloud = false
            )
        }
    }

    suspend fun uploadLocalFile(
        uid: String,
        folder: String,
        file: File
    ): UploadedMediaResult {
        val safeName = file.name.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val ref = storage.reference
            .child("counseling_media")
            .child(uid)
            .child(folder)
            .child("${System.currentTimeMillis()}_$safeName")

        return try {
            ref.putFile(Uri.fromFile(file)).await()
            val url = ref.downloadUrl.await().toString()
            UploadedMediaResult(
                downloadUrl = url,
                fileName = file.name,
                uploadedToCloud = true
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("StorageMediaHelper", "Local file upload fallback to local path: ${e.message}")
            UploadedMediaResult(
                downloadUrl = Uri.fromFile(file).toString(),
                fileName = file.name,
                uploadedToCloud = false
            )
        }
    }

    private fun resolveFileName(context: Context, uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        return try {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    cursor.getString(nameIndex)
                } else null
            }
        } catch (_: Exception) {
            null
        }
    }
}
