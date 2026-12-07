package com.uep.classhub.data

import android.content.Context
import android.net.Uri
import com.uep.classhub.AppContainer
import java.io.File

/** Copies a picked image into the current user's app-private storage. */
object PhotoStore {

    fun save(context: Context, uri: Uri): String? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        val dir = AppContainer.userFilesDir(context)
        val file = File(dir, "prof_${System.currentTimeMillis()}.jpg")
        file.writeBytes(bytes)
        file.absolutePath
    }.getOrNull()

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}
