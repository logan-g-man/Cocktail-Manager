package com.example.cocktailmanager.data.transfer

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ShareFileHelper {

    private const val SHARED_DIR = "shared"
    private const val FILE_PROVIDER_SUFFIX = ".fileprovider"
    private const val MAX_IMPORT_BYTES = 25 * 1024 * 1024 // 25 MB safety limit (supports embedded custom photos)
    const val JSON_MIME_TYPE = "application/json"

    val IMPORT_MIME_TYPES = arrayOf(
        "application/json",
        "text/plain",
        "application/octet-stream"
    )

    fun defaultBackupFileName(nowMillis: Long = System.currentTimeMillis()): String {
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        return "cocktail-manager-backup-$dateStamp.json"
    }

    fun recipeFileName(recipeName: String): String {
        val slug = recipeName
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(48)
            .ifEmpty { "cocktail" }
        return "$slug-recipe.json"
    }

    fun recipesFileName(count: Int, nowMillis: Long = System.currentTimeMillis()): String {
        val dateStamp = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMillis))
        val safeCount = count.coerceAtLeast(1)
        return "cocktail-recipes-$safeCount-$dateStamp.json"
    }

    fun sanitizeShareFileName(fileName: String): String {
        val baseName = fileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .trim()
            .removeSuffix(".json")
            .replace(Regex("[^A-Za-z0-9._-]+"), "-")
            .trim('.', '-', '_')
            .take(64)
            .ifEmpty { "cocktail-manager" }
        return "$baseName.json"
    }

    fun isAllowedIncomingUri(uri: Uri, packageName: String): Boolean =
        isAllowedIncomingUri(uri.scheme, uri.authority, packageName)

    fun isAllowedIncomingUri(scheme: String?, authority: String?, packageName: String): Boolean {
        if (!ContentResolver.SCHEME_CONTENT.equals(scheme, ignoreCase = true)) {
            return false
        }
        val ownAuthority = "$packageName$FILE_PROVIDER_SUFFIX"
        if (authority != null && authority.equals(ownAuthority, ignoreCase = true)) {
            return false
        }
        return true
    }

    fun sharePlainText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, "Share $subject")
        try {
            context.startActivity(chooser)
        } catch (_: ActivityNotFoundException) {
            // No app installed capable of handling plain text shares.
        }
    }

    fun shareJsonFile(
        context: Context,
        fileName: String,
        json: String,
        chooserTitle: String
    ): Result<Unit> = runCatching {
        val sharedDir = File(context.cacheDir, SHARED_DIR).apply {
            if (exists()) {
                listFiles()?.forEach { it.delete() }
            } else {
                mkdirs()
            }
        }
        val safeName = sanitizeShareFileName(fileName)
        val file = File(sharedDir, safeName)
        val canonicalSharedDir = sharedDir.canonicalFile
        val canonicalFile = file.canonicalFile
        if (canonicalFile.parentFile != canonicalSharedDir) {
            throw SecurityException("Invalid share file destination.")
        }
        canonicalFile.writeText(json, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}$FILE_PROVIDER_SUFFIX",
            canonicalFile
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = JSON_MIME_TYPE
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, safeName)
            clipData = ClipData.newRawUri(safeName, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle)
        context.startActivity(chooser)
    }.recoverCatching { error ->
        when (error) {
            is ActivityNotFoundException ->
                throw IllegalStateException("No app available to share this file.")
            else ->
                throw IllegalStateException("Could not share file.")
        }
    }

    fun writeTextToUri(context: Context, uri: Uri, text: String): Result<Unit> = runCatching {
        require(ContentResolver.SCHEME_CONTENT.equals(uri.scheme, ignoreCase = true)) {
            "Unsupported destination location."
        }
        val output = context.contentResolver.openOutputStream(uri)
            ?: throw IOException("Unable to open destination file.")
        output.use { stream ->
            stream.write(text.toByteArray(Charsets.UTF_8))
            stream.flush()
        }
    }.recoverCatching { error ->
        when (error) {
            is IllegalArgumentException -> throw error
            else -> throw IllegalStateException("Failed to save backup file.")
        }
    }

    fun readTextFromUri(context: Context, uri: Uri): Result<String> = runCatching {
        require(isAllowedIncomingUri(uri, context.packageName)) {
            "Unsupported file location."
        }
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Unable to open selected file.")
        input.use { stream ->
            val buffer = ByteArray(8 * 1024)
            val output = ByteArrayOutputStream()
            var totalBytes = 0
            while (true) {
                val read = stream.read(buffer)
                if (read == -1) break
                totalBytes += read
                if (totalBytes > MAX_IMPORT_BYTES) {
                    throw IllegalArgumentException(
                        "File is too large to be a Cocktail Manager backup."
                    )
                }
                output.write(buffer, 0, read)
            }
            output.toString(Charsets.UTF_8.name())
        }
    }.recoverCatching { error ->
        when (error) {
            is IllegalArgumentException -> throw error
            is SecurityException -> throw IllegalStateException("Permission denied while reading the selected file.")
            else -> throw IllegalStateException("Could not read the selected file.")
        }
    }
}
