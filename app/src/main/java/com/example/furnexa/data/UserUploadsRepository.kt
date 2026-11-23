package com.example.furnexa.data

import android.content.Context
import android.net.Uri
import com.example.furnexa.SupabaseConfig
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class UserUpload(
    @SerialName("id") val id: Int = 0,
    @SerialName("user_id") val userId: String,
    @SerialName("image_type") val imageType: String, // "room" or "furniture"
    @SerialName("image_url") val imageUrl: String,
    @SerialName("created_at") val createdAt: String? = null
)

class UserUploadsRepository {
    private val storage = SupabaseConfig.client.storage
    private val postgrest = SupabaseConfig.client.from("user_uploads")

    suspend fun uploadImage(
        context: Context,
        userId: String,
        imageType: String, // "room" or "furniture"
        uri: Uri
    ): Result<String> {
        return runCatching {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open input stream for URI")
            val bytes = inputStream.readBytes()
            inputStream.close()

            val fileName = "${System.currentTimeMillis()}_${uri.lastPathSegment ?: "image.jpg"}"
            val folder = if (imageType == "room") "rooms" else "furniture"
            val path = "$userId/$folder/$fileName"

            val bucket = storage.from("user-uploads")
            bucket.upload(path, bytes) {
                upsert = true
            }
            val publicUrl = bucket.publicUrl(path)

            val uploadRecord = UserUpload(
                userId = userId,
                imageType = imageType,
                imageUrl = publicUrl
            )
            try {
                postgrest.insert(uploadRecord)
            } catch (_: Exception) {
                // If table doesn't exist yet, publicUrl is still returned successfully
            }

            publicUrl
        }
    }

    suspend fun uploadFurnitureImage(context: Context, uri: Uri): Result<String> {
        return runCatching {
            val inputStream = context.contentResolver.openInputStream(uri)
                ?: throw IllegalArgumentException("Cannot open input stream for URI")
            val bytes = inputStream.readBytes()
            inputStream.close()

            val fileName = "${System.currentTimeMillis()}_${uri.lastPathSegment ?: "furniture.jpg"}"
            val path = "admin/$fileName"

            val bucket = storage.from("furniture-images")
            bucket.upload(path, bytes) {
                upsert = true
            }
            bucket.publicUrl(path)
        }
    }

    suspend fun getUserUploads(userId: String): Result<List<UserUpload>> {
        return runCatching {
            postgrest.select {
                filter {
                    eq("user_id", userId)
                }
            }.decodeList<UserUpload>()
        }
    }
}
