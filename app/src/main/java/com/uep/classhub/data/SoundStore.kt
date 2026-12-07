package com.uep.classhub.data

import android.content.Context
import android.net.Uri
import com.uep.classhub.AppContainer
import java.io.File

/** Copies a user-picked audio file into the current user's app-private storage. */
object SoundStore {

    fun save(context: Context, uri: Uri): String? = runCatching {
        val dir = AppContainer.userFilesDir(context)
        val file = File(dir, "reminder_${System.currentTimeMillis()}.mp3")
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
