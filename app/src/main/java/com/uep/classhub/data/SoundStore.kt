package com.uep.classhub.data

import android.content.Context
import android.net.Uri
import java.io.File

/** Copies a user-picked audio file into app-private storage for reminder sounds. */
object SoundStore {

    fun save(context: Context, uri: Uri): String? = runCatching {
        val file = File(context.applicationContext.filesDir, "reminder_${System.currentTimeMillis()}.mp3")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        } ?: return null
        file.absolutePath
    }.getOrNull()

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
