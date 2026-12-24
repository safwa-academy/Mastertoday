package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

data class ImportedPdfFile(
    val id: String,
    val fileName: String,
    val fileSizeBytes: Long,
    val totalPages: Int,
    val localPath: String,
    val bytes: ByteArray
)

class PdfValidationException(message: String) : Exception(message)

class PdfStorageManager(private val context: Context) {
    companion object {
        const val MAX_PDF_BYTES = 10L * 1024L * 1024L // 10 MB limit
    }

    private val pdfDir: File
        get() = File(context.filesDir, "lecture_pdfs").apply { if (!exists()) mkdirs() }

    suspend fun importPdf(uri: Uri, docId: String): ImportedPdfFile = withContext(Dispatchers.IO) {
        val fileName = queryFileName(uri) ?: "lecture-module.pdf"
        if (!fileName.lowercase().endsWith(".pdf")) {
            val mime = context.contentResolver.getType(uri)
            if (mime != "application/pdf") {
                throw PdfValidationException("Invalid file format. Please choose a .pdf lecture document.")
            }
        }

        val input = context.contentResolver.openInputStream(uri)
            ?: throw PdfValidationException("Could not open the selected file.")

        val bytes = input.use { stream ->
            val out = java.io.ByteArrayOutputStream()
            val buffer = ByteArray(8192)
            var total = 0L
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                total += read
                if (total > MAX_PDF_BYTES) {
                    throw PdfValidationException("PDF exceeds the 10 MB limit. Please upload a smaller module.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }

        if (bytes.isEmpty()) {
            throw PdfValidationException("The selected PDF file is empty.")
        }

        val header = String(bytes.copyOfRange(0, minOf(5, bytes.size)), Charsets.US_ASCII)
        if (header != "%PDF-") {
            throw PdfValidationException("File signature check failed. This is not a valid PDF document.")
        }

        val targetFile = File(pdfDir, "$docId.pdf")
        FileOutputStream(targetFile).use { it.write(bytes) }

        val totalPages = runCatching {
            ParcelFileDescriptor.open(targetFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer -> renderer.pageCount }
            }
        }.getOrElse { err ->
            targetFile.delete()
            throw PdfValidationException("Could not read PDF pages: ${err.localizedMessage ?: "corrupted file"}")
        }

        if (totalPages <= 0) {
            targetFile.delete()
            throw PdfValidationException("This PDF contains no readable pages.")
        }

        ImportedPdfFile(
            id = docId,
            fileName = fileName,
            fileSizeBytes = bytes.size.toLong(),
            totalPages = totalPages,
            localPath = targetFile.absolutePath,
            bytes = bytes
        )
    }

    suspend fun readPdfBytes(localPath: String): ByteArray = withContext(Dispatchers.IO) {
        val file = File(localPath)
        if (!file.exists()) {
            throw PdfValidationException("Stored PDF file was not found on this device.")
        }
        file.readBytes()
    }

    suspend fun renderPageBitmap(localPath: String, pageIndex: Int, maxWidth: Int = 1080): Bitmap? =
        withContext(Dispatchers.IO) {
            val file = File(localPath)
            if (!file.exists()) return@withContext null
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        val safeIndex = pageIndex.coerceIn(0, (renderer.pageCount - 1).coerceAtLeast(0))
                        renderer.openPage(safeIndex).use { page ->
                            val scale = maxWidth.toFloat() / page.width.coerceAtLeast(1)
                            val targetW = maxWidth
                            val targetH = (page.height * scale).toInt().coerceAtLeast(1)
                            val bitmap = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                            bitmap.eraseColor(Color.WHITE)
                            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bitmap
                        }
                    }
                }
            }.getOrNull()
        }

    suspend fun deletePdfFile(localPath: String) = withContext(Dispatchers.IO) {
        runCatching {
            File(localPath).takeIf { it.exists() }?.delete()
        }
    }

    private fun queryFileName(uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) cursor.getString(idx) else null
                } else null
            }
    }.getOrNull()
}
