package com.example.cocktailmanager.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.io.encoding.Base64

object CocktailPhotoStorage {

    const val BUNDLED_ASSET_PREFIX = "file:///android_asset/cocktail_images/"
    const val MAX_EMBEDDED_PHOTO_BYTES = 512 * 1024 // 512 KB max per embedded custom photo
    const val MAX_EMBEDDED_PHOTO_BASE64_LENGTH = 700_000

    private const val USER_PHOTOS_DIR = "cocktail_photos"
    private const val MAX_PHOTO_DIMENSION = 1080
    private const val WEBP_QUALITY = 82
    private const val TRANSFER_PHOTO_MAX_DIMENSION = 720
    private const val TRANSFER_WEBP_QUALITY = 76

    private val BUNDLED_ASSET_REGEX = Regex(
        "^file:///android_asset/cocktail_images/[a-z0-9][a-z0-9._-]*\\.webp$"
    )

    fun isBundledAssetUri(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return false
        return BUNDLED_ASSET_REGEX.matches(uri.trim())
    }

    fun isUserPhotoUri(uri: String?): Boolean {
        if (uri.isNullOrBlank()) return false
        val trimmed = uri.trim()
        return trimmed.startsWith("file://") &&
            !trimmed.startsWith(BUNDLED_ASSET_PREFIX) &&
            trimmed.contains("/$USER_PHOTOS_DIR/")
    }

    fun isWebpBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 12) return false
        return bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
    }

    fun encodeWebpBytesToBase64(bytes: ByteArray): String? {
        if (bytes.size !in 12..MAX_EMBEDDED_PHOTO_BYTES || !isWebpBytes(bytes)) return null
        return Base64.encode(bytes)
    }

    fun decodeEmbeddedWebpBase64(base64Data: String?): ByteArray? {
        if (base64Data.isNullOrBlank()) return null
        val compact = base64Data.filterNot { it.isWhitespace() }
        if (compact.length !in 16..MAX_EMBEDDED_PHOTO_BASE64_LENGTH) return null
        val decoded = runCatching { Base64.decode(compact) }.getOrNull() ?: return null
        if (decoded.size !in 12..MAX_EMBEDDED_PHOTO_BYTES || !isWebpBytes(decoded)) {
            return null
        }
        return decoded
    }

    fun readUserPhotoAsBase64(context: Context, imageUri: String?): String? {
        val ownedFile = resolveOwnedPhotoFile(context, imageUri) ?: return null
        return runCatching {
            val rawBytes = ownedFile.readBytes()
            if (rawBytes.size in 12..MAX_EMBEDDED_PHOTO_BYTES && isWebpBytes(rawBytes)) {
                return@runCatching Base64.encode(rawBytes)
            }
            // Re-compress down to transfer dimensions if the local photo exceeds the per-photo budget
            val decoded = decodeSampledBitmapFromBytes(rawBytes, TRANSFER_PHOTO_MAX_DIMENSION)
                ?: return@runCatching null
            val resized = normalizeBitmap(
                decoded,
                ExifInterface.ORIENTATION_NORMAL,
                TRANSFER_PHOTO_MAX_DIMENSION
            )
            try {
                val compressed = compressToWebpBytes(resized)
                    ?: return@runCatching null
                encodeWebpBytesToBase64(compressed)
            } finally {
                if (resized !== decoded) {
                    resized.recycle()
                }
                decoded.recycle()
            }
        }.getOrNull()
    }

    fun saveUserPhotoFromBase64(context: Context, base64Data: String): Result<String> = runCatching {
        val bytes = decodeEmbeddedWebpBase64(base64Data)
            ?: throw IllegalArgumentException("Invalid or oversized embedded cocktail photo.")
        val decoded = decodeSampledBitmapFromBytes(bytes, MAX_PHOTO_DIMENSION)
            ?: throw IllegalArgumentException("Failed to decode embedded cocktail photo.")
        val transformed = normalizeBitmap(
            decoded,
            ExifInterface.ORIENTATION_NORMAL,
            MAX_PHOTO_DIMENSION
        )
        try {
            saveBitmapToOwnedFile(context, transformed)
        } finally {
            if (transformed !== decoded) {
                transformed.recycle()
            }
            decoded.recycle()
        }
    }

    fun saveUserPhotoFromUri(context: Context, sourceUri: Uri): Result<String> = runCatching {
        val bitmap = decodeNormalizedBitmapFromUri(context, sourceUri)
        try {
            saveBitmapToOwnedFile(context, bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun decodeNormalizedBitmapFromUri(context: Context, sourceUri: Uri): Bitmap {
        val resolver = context.contentResolver

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedWithImageDecoder = runCatching {
                val source = ImageDecoder.createSource(resolver, sourceUri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val width = info.size.width
                    val height = info.size.height
                    val maxSide = maxOf(width, height)
                    if (maxSide > MAX_PHOTO_DIMENSION) {
                        val scale = MAX_PHOTO_DIMENSION.toFloat() / maxSide.toFloat()
                        val targetWidth = (width * scale).toInt().coerceAtLeast(1)
                        val targetHeight = (height * scale).toInt().coerceAtLeast(1)
                        decoder.setTargetSize(targetWidth, targetHeight)
                    }
                }
            }.getOrNull()
            if (decodedWithImageDecoder != null) {
                return decodedWithImageDecoder
            }
        }

        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        val boundsStream = resolver.openInputStream(sourceUri)
            ?: error("Unable to open selected image.")
        boundsStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        }

        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        require(srcWidth > 0 && srcHeight > 0) { "Selected file is not a valid image." }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(srcWidth, srcHeight, MAX_PHOTO_DIMENSION)
        }
        val decodeStream = resolver.openInputStream(sourceUri)
            ?: error("Unable to open selected image.")
        val decoded = decodeStream.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Failed to decode selected image.")

        val orientation = runCatching {
            resolver.openInputStream(sourceUri)?.use { stream ->
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            } ?: ExifInterface.ORIENTATION_NORMAL
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val transformed = normalizeBitmap(decoded, orientation, MAX_PHOTO_DIMENSION)
        if (transformed !== decoded) {
            decoded.recycle()
        }
        return transformed
    }

    fun deleteUserPhotoIfOwned(context: Context, imageUri: String?) {
        val ownedFile = resolveOwnedPhotoFile(context, imageUri) ?: return
        ownedFile.delete()
    }

    private fun resolveOwnedPhotoFile(context: Context, imageUri: String?): File? {
        if (!isUserPhotoUri(imageUri)) return null
        val parsed = runCatching { Uri.parse(imageUri) }.getOrNull() ?: return null
        val path = parsed.path ?: return null
        val ownedDir = File(context.filesDir, USER_PHOTOS_DIR).canonicalFile
        val target = runCatching { File(path).canonicalFile }.getOrNull() ?: return null
        return target.takeIf { it.parentFile == ownedDir && it.isFile }
    }

    private fun decodeSampledBitmapFromBytes(bytes: ByteArray, maxDimension: Int): Bitmap? {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)
        val srcWidth = boundsOptions.outWidth
        val srcHeight = boundsOptions.outHeight
        if (srcWidth <= 0 || srcHeight <= 0) return null

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(srcWidth, srcHeight, maxDimension)
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
    }

    private fun calculateInSampleSize(srcWidth: Int, srcHeight: Int, maxDimension: Int): Int {
        var sampleSize = 1
        while (
            srcWidth / (sampleSize * 2) >= maxDimension &&
            srcHeight / (sampleSize * 2) >= maxDimension
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }

    private fun saveBitmapToOwnedFile(context: Context, bitmap: Bitmap): String {
        val dir = File(context.filesDir, USER_PHOTOS_DIR).apply { mkdirs() }
        val targetFile = File(dir, "cocktail_${UUID.randomUUID()}.webp")
        val format = webpCompressFormat()
        FileOutputStream(targetFile).use { out ->
            check(bitmap.compress(format, WEBP_QUALITY, out)) {
                "Failed to save cocktail photo."
            }
        }
        return Uri.fromFile(targetFile).toString()
    }

    private fun compressToWebpBytes(bitmap: Bitmap): ByteArray? {
        val output = ByteArrayOutputStream()
        return if (bitmap.compress(webpCompressFormat(), TRANSFER_WEBP_QUALITY, output)) {
            output.toByteArray()
        } else {
            null
        }
    }

    private fun webpCompressFormat(): Bitmap.CompressFormat =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }

    private fun normalizeBitmap(
        source: Bitmap,
        orientation: Int,
        maxDimension: Int
    ): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f)
                matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f)
                matrix.postScale(-1f, 1f)
            }
        }

        val maxSide = maxOf(source.width, source.height)
        if (maxSide > maxDimension) {
            val scale = maxDimension.toFloat() / maxSide.toFloat()
            matrix.postScale(scale, scale)
        }

        if (matrix.isIdentity) return source
        return Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    }
}
