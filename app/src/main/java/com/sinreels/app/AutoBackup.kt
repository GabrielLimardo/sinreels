package com.sinreels.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import java.time.LocalDate

/**
 * Copia de seguridad automática (Plus): una vez al día, el vigilante guarda la copia en la
 * carpeta que elegiste (por ejemplo una carpeta sincronizada con Drive). Siempre el mismo
 * archivo, sobrescrito. Nada sale del móvil salvo lo que tú sincronices.
 */
object AutoBackup {
    const val FILE = "sinreels-backup-auto.json"
    private const val PREFS = "sinreels_autobackup"

    private fun prefs(ctx: Context) = ctx.createDeviceProtectedStorageContext()
        .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun folder(ctx: Context): Uri? = prefs(ctx).getString("tree", null)?.let(Uri::parse)

    fun folderName(ctx: Context): String? = folder(ctx)?.let { uri ->
        runCatching { DocumentsContract.getTreeDocumentId(uri).substringAfterLast(':').ifEmpty { "/" } }.getOrNull()
    }

    fun lastDay(ctx: Context): String? = prefs(ctx).getString("last", null)

    fun setFolder(ctx: Context, uri: Uri?) {
        val cr = ctx.contentResolver
        folder(ctx)?.let { old ->
            runCatching {
                cr.releasePersistableUriPermission(old,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            }
        }
        if (uri != null) {
            cr.takePersistableUriPermission(uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        prefs(ctx).edit().putString("tree", uri?.toString()).remove("last").apply()
    }

    /** Lo llama el vigilante: como mucho una copia al día. */
    fun maybeRun(ctx: Context) {
        if (!Premium.isUnlocked(ctx)) return
        val tree = folder(ctx) ?: return
        val today = LocalDate.now().toString()
        if (lastDay(ctx) == today) return
        if (write(ctx, tree)) prefs(ctx).edit().putString("last", today).apply()
    }

    fun runNow(ctx: Context): Boolean {
        val tree = folder(ctx) ?: return false
        return write(ctx, tree).also {
            if (it) prefs(ctx).edit().putString("last", LocalDate.now().toString()).apply()
        }
    }

    private fun write(ctx: Context, tree: Uri): Boolean = runCatching {
        val cr = ctx.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(tree)
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, rootId)
        var target: Uri? = null
        cr.query(children, arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        ), null, null, null)?.use { c ->
            while (c.moveToNext()) {
                if (c.getString(1) == FILE) { target = DocumentsContract.buildDocumentUriUsingTree(tree, c.getString(0)); break }
            }
        }
        val uri = target ?: DocumentsContract.createDocument(
            cr, DocumentsContract.buildDocumentUriUsingTree(tree, rootId), "application/json", FILE,
        ) ?: return false
        cr.openOutputStream(uri, "wt")?.use { it.write(Backup.export(ctx).toByteArray()) } ?: return false
        true
    }.getOrDefault(false)
}
