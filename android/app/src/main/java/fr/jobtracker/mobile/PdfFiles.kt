package fr.jobtracker.mobile

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/** PDF générés : copie dans Téléchargements (sans permission depuis Android 10) + ouverture / partage. */
object PdfFiles {

    /** Enregistre le PDF dans le cache (pour l'ouverture) et dans Téléchargements ; renvoie l'URI du cache. */
    fun store(context: Context, pdf: Pdf): Uri {
        val dir = File(context.cacheDir, "pdf").apply { mkdirs() }
        val file = File(dir, pdf.filename)
        file.writeBytes(pdf.bytes)

        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, pdf.filename)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
            put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
        }
        runCatching {
            val resolver = context.contentResolver
            resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)?.let { uri ->
                resolver.openOutputStream(uri)?.use { it.write(pdf.bytes) }
            }
        }
        return FileProvider.getUriForFile(context, context.packageName + ".files", file)
    }

    fun open(context: Context, uri: Uri) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/pdf")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(context, "Aucune appli pour lire les PDF : le fichier est dans Téléchargements", Toast.LENGTH_LONG).show()
        }
    }

    fun share(context: Context, uri: Uri) {
        val send = Intent(Intent.ACTION_SEND)
            .setType("application/pdf")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(
            Intent.createChooser(send, "Partager le CV").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION),
        )
    }
}
