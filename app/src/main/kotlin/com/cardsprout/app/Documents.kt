package com.cardsprout.app

import android.content.ContentResolver
import android.net.Uri
import java.io.FileInputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val LARGEST_FILE_BYTES = 20_000_000L

suspend fun writeDocument(contentResolver: ContentResolver, uri: Uri, text: String): Boolean {
    return withContext(Dispatchers.IO) {
        try {
            val stream = contentResolver.openOutputStream(uri, "wt")
            stream?.bufferedWriter()?.use { writer -> writer.write(text) }
            stream != null
        } catch (error: IOException) {
            false
        } catch (error: SecurityException) {
            false
        }
    }
}

suspend fun readDocument(contentResolver: ContentResolver, uri: Uri): String? {
    return withContext(Dispatchers.IO) {
        try {
            contentResolver.openFileDescriptor(uri, "r")?.use { file ->
                if (file.statSize > LARGEST_FILE_BYTES) {
                    null
                } else {
                    FileInputStream(file.fileDescriptor).bufferedReader().readText()
                }
            }
        } catch (error: IOException) {
            null
        } catch (error: SecurityException) {
            null
        }
    }
}
