package com.shailesh.aryaai.files

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.MediaStore
import com.shailesh.aryaai.core.AryaError
import com.shailesh.aryaai.core.AryaResult
import java.io.File
import java.security.MessageDigest

data class LocalFileItem(
    val id: Long,
    val name: String,
    val mimeType: String,
    val sizeBytes: Long,
    val modifiedMs: Long,
    val contentUri: Uri,
    val relativePath: String
)

class FileIntelligenceRepository(private val context: Context) {

    fun searchFiles(query: String = "", mimePrefix: String? = null, limit: Int = 50): List<LocalFileItem> {
        val results = mutableListOf<LocalFileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.RELATIVE_PATH
        )
        val selParts = mutableListOf<String>()
        val args = mutableListOf<String>()
        if (query.isNotBlank()) {
            selParts.add("${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?")
            args.add("%${query.trim()}%")
        }
        if (!mimePrefix.isNullOrBlank()) {
            selParts.add("${MediaStore.Files.FileColumns.MIME_TYPE} LIKE ?")
            args.add("$mimePrefix%")
        }
        val selection = if (selParts.isEmpty()) null else selParts.joinToString(" AND ")
        val selArgs = if (args.isEmpty()) null else args.toTypedArray()

        runCatching {
            context.contentResolver.query(
                uri, projection, selection, selArgs,
                "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
            )?.use { c ->
                while (c.moveToNext() && results.size < limit) {
                    val id = c.getLong(0)
                    results.add(
                        LocalFileItem(
                            id = id,
                            name = c.getString(1).orEmpty(),
                            mimeType = c.getString(2).orEmpty(),
                            sizeBytes = c.getLong(3),
                            modifiedMs = c.getLong(4) * 1000L,
                            contentUri = Uri.withAppendedPath(uri, id.toString()),
                            relativePath = c.getString(5).orEmpty()
                        )
                    )
                }
            }
        }
        return results
    }

    fun searchPdfs(query: String = ""): List<LocalFileItem> = searchFiles(query, "application/pdf")
    fun searchImages(query: String = ""): List<LocalFileItem> = searchFiles(query, "image/")
    fun searchVideos(query: String = ""): List<LocalFileItem> = searchFiles(query, "video/")
    fun searchAudio(query: String = ""): List<LocalFileItem> = searchFiles(query, "audio/")
    fun recentFiles(limit: Int = 25): List<LocalFileItem> = searchFiles("", null, limit)

    fun findLargeFiles(minSizeMb: Long = 50): List<LocalFileItem> {
        val threshold = minSizeMb * 1024L * 1024L
        return searchFiles(limit = 200).filter { it.sizeBytes >= threshold }.sortedByDescending { it.sizeBytes }
    }

    /** Detects duplicate files using SHA-256 content hash for readable files. */
    fun findDuplicates(files: List<File>): Map<String, List<File>> =
        files.filter { it.isFile && it.canRead() && it.length() > 0L }
            .groupBy { sha256(it) }
            .filterValues { it.size > 1 }

    fun prepareShareIntent(uri: Uri, mimeType: String): Intent =
        Intent(Intent.ACTION_SEND).apply {
            type = mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}

class PdfPreviewHelper(private val context: Context) {
    fun getPageCount(uri: Uri): AryaResult<Int> = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd: ParcelFileDescriptor ->
            PdfRenderer(pfd).use { renderer -> renderer.pageCount }
        } ?: return AryaResult.Failure(AryaError.NotFound("Cannot open PDF."))
    }.fold(
        onSuccess = { AryaResult.Success(it) },
        onFailure = { AryaResult.Failure(AryaError.Execution("PDF error: ${it.message}", it)) }
    )

    fun renderPage(uri: Uri, pageIndex: Int = 0, widthPx: Int = 1080): AryaResult<Bitmap> = runCatching {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
            PdfRenderer(pfd).use { renderer ->
                val idx = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                renderer.openPage(idx).use { page ->
                    val heightPx = (widthPx.toFloat() / page.width * page.height).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bitmap
                }
            }
        } ?: return AryaResult.Failure(AryaError.NotFound("Cannot render PDF page."))
    }.fold(
        onSuccess = { AryaResult.Success(it) },
        onFailure = { AryaResult.Failure(AryaError.Execution("PDF render failed: ${it.message}", it)) }
    )
}

interface OcrAdapter {
    val isAvailable: Boolean
    suspend fun extractText(imageUri: Uri): AryaResult<String>
}

class StubOcrAdapter : OcrAdapter {
    override val isAvailable: Boolean = false
    override suspend fun extractText(imageUri: Uri): AryaResult<String> =
        AryaResult.Failure(AryaError.UnsupportedOnDevice("OCR requires optional ML Kit Text Recognition dependency during SDK build."))
}
