package com.uwu.animex.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.ConcurrentHashMap

object CustomFontManager {
    private const val DIR_NAME = "custom_fonts"
    private const val MAX_FONT_BYTES = 25L * 1024L * 1024L

    private val cache = ConcurrentHashMap<String, FontFamily>()

    data class ImportedFont(
        val fileName: String,
        val displayName: String,
    )

    private fun fontDir(context: Context): File =
        File(context.applicationContext.filesDir, DIR_NAME).apply {
            if (!exists()) mkdirs()
        }

    fun resolveFile(
        context: Context,
        fileName: String,
    ): File? {
        if (fileName.isBlank()) return null
        val safeName = File(fileName).name
        val file = File(fontDir(context), safeName)
        return file.takeIf { it.exists() && it.isFile && it.length() > 0L }
    }

    suspend fun importFromUri(
        context: Context,
        uri: Uri,
    ): Result<ImportedFont> =
        withContext(Dispatchers.IO) {
            runCatching {
                val app = context.applicationContext
                val rawName = queryDisplayName(app, uri) ?: "Custom Font"
                val ext =
                    rawName
                        .substringAfterLast('.', "")
                        .lowercase()
                        .takeIf { it in setOf("ttf", "otf", "ttc") }
                        ?: "ttf"
                val cleanDisplayName =
                    rawName
                        .substringBeforeLast('.')
                        .replace('_', ' ')
                        .replace('-', ' ')
                        .replace(Regex("\\s+"), " ")
                        .trim()
                        .ifBlank { "Custom Font" }

                val dir = fontDir(app)
                val target = File(dir, "custom_font_${System.currentTimeMillis()}.$ext")

                val bytesCopied =
                    app.contentResolver.openInputStream(uri)?.use { input ->
                        target.outputStream().use { output ->
                            val buf = ByteArray(16 * 1024)
                            var total = 0L
                            while (true) {
                                val read = input.read(buf)
                                if (read <= 0) break
                                total += read
                                if (total > MAX_FONT_BYTES) {
                                    throw IllegalArgumentException("Font file exceeds 25 MB limit")
                                }
                                output.write(buf, 0, read)
                            }
                            total
                        }
                    } ?: throw IllegalArgumentException("Unable to open selected file")

                if (bytesCopied < 12L || !hasValidFontHeader(target)) {
                    target.delete()
                    throw IllegalArgumentException("File is not a valid TTF or OTF font")
                }

                // Verify Android can parse and instantiate the typeface without throwing.
                val typeface =
                    runCatching { Typeface.createFromFile(target) }.getOrNull()
                if (typeface == null) {
                    target.delete()
                    throw IllegalArgumentException("Unable to load typeface from file")
                }

                // Clean up older imported font files to avoid storage bloat.
                dir.listFiles()?.forEach { existing ->
                    if (existing.name != target.name) existing.delete()
                }
                cache.clear()
                cache[target.name] = buildComposeFontFamily(target, typeface)

                ImportedFont(
                    fileName = target.name,
                    displayName = cleanDisplayName,
                )
            }
        }

    fun loadComposeFontFamily(
        context: Context,
        fileName: String,
    ): FontFamily? {
        if (fileName.isBlank()) return null
        val safeName = File(fileName).name
        cache[safeName]?.let { return it }

        val file = resolveFile(context, safeName) ?: return null
        val typeface = runCatching { Typeface.createFromFile(file) }.getOrNull() ?: return null
        val family = buildComposeFontFamily(file, typeface)
        cache[safeName] = family
        return family
    }

    fun clearCustomFonts(context: Context) {
        cache.clear()
        val dir = File(context.applicationContext.filesDir, DIR_NAME)
        if (dir.exists()) {
            dir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun buildComposeFontFamily(
        file: File,
        fallbackTypeface: Typeface,
    ): FontFamily {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && hasVariableFontTable(file)) {
            val weights =
                listOf(
                    FontWeight.Normal,
                    FontWeight.Medium,
                    FontWeight.SemiBold,
                    FontWeight.Bold,
                    FontWeight.ExtraBold,
                    FontWeight.Black,
                )
            return runCatching {
                FontFamily(
                    weights.map { weight ->
                        Font(
                            file = file,
                            weight = weight,
                            variationSettings =
                                FontVariation.Settings(
                                    FontVariation.weight(weight.weight),
                                ),
                        )
                    },
                )
            }.getOrElse { FontFamily(fallbackTypeface) }
        }
        // Static TTF/OTF (or pre-Oreo): wrap Typeface directly so Compose/Android
        // synthesizes SemiBold/Bold cleanly instead of treating static Regular as Bold.
        return FontFamily(fallbackTypeface)
    }

    private fun queryDisplayName(
        context: Context,
        uri: Uri,
    ): String? =
        runCatching {
            context.contentResolver
                .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else {
                        null
                    }
                }
        }.getOrNull()

    private fun hasValidFontHeader(file: File): Boolean =
        runCatching {
            val header = ByteArray(4)
            file.inputStream().use { input ->
                if (input.read(header) < 4) return false
            }
            val isTrueType =
                header[0] == 0x00.toByte() &&
                    header[1] == 0x01.toByte() &&
                    header[2] == 0x00.toByte() &&
                    header[3] == 0x00.toByte()
            val tag = String(header, Charsets.US_ASCII)
            isTrueType || tag == "OTTO" || tag == "true" || tag == "ttcf"
        }.getOrDefault(false)

    private fun hasVariableFontTable(file: File): Boolean =
        runCatching {
            RandomAccessFile(file, "r").use { raf ->
                if (raf.length() < 12L) return false
                val header = ByteArray(12)
                raf.readFully(header)
                val bb = ByteBuffer.wrap(header).order(ByteOrder.BIG_ENDIAN)
                val sfntVersion = bb.int
                // Only inspect single-font SFNT (TrueType / OpenType CFF); skip TTC collections.
                val validSfnt =
                    sfntVersion == 0x00010000 ||
                        sfntVersion == 0x4F54544F ||
                        // 'OTTO'
                        sfntVersion == 0x74727565 // 'true'
                if (!validSfnt) return false

                val numTables = bb.short.toInt() and 0xFFFF
                if (numTables <= 0 || numTables > 128) return false
                if (raf.length() < 12L + numTables * 16L) return false

                val record = ByteArray(16)
                repeat(numTables) {
                    raf.readFully(record)
                    if (record[0] == 'f'.code.toByte() &&
                        record[1] == 'v'.code.toByte() &&
                        record[2] == 'a'.code.toByte() &&
                        record[3] == 'r'.code.toByte()
                    ) {
                        return true
                    }
                }
                false
            }
        }.getOrDefault(false)
}
