package com.uep.classhub.data

import android.content.Context
import android.net.Uri
import java.io.File

/** Copies a picked image into app-private storage so it survives restarts. */
object PhotoStore {

    fun save(context: Context, uri: Uri): String? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: return null
        write(bytes)
    }.getOrNull()

    private fun write(bytes: ByteArray): String {
        val file = File(ClassHubFiles.dir(), "prof_${System.currentTimeMillis()}.jpg")
        file.writeBytes(bytes)
        return file.absolutePath
    }

    fun delete(path: String?) {
        if (path.isNullOrBlank()) return
        runCatching { File(path).delete() }
    }
}

private object ClassHubFiles {
    fun dir(): File = com.uep.classhub.ClassHubApp.instance.filesDir
}
