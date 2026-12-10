package com.uwu.animex.ui.background

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class CustomBlurStyle(
    val label: String,
) {
    GAUSSIAN("Gaussian Blur"),
    FLUID_MESH("Fluid Mesh"),
}

const val CUSTOM_BG_BLUR_MIN = 0f
const val CUSTOM_BG_BLUR_MAX = 60f
const val CUSTOM_BG_BLUR_DEFAULT = 20f

const val CUSTOM_BG_BRIGHTNESS_MIN = 0.1f
const val CUSTOM_BG_BRIGHTNESS_MAX = 1.5f
const val CUSTOM_BG_BRIGHTNESS_DEFAULT = 1.0f

const val CUSTOM_BG_CONTRAST_MIN = 0.5f
const val CUSTOM_BG_CONTRAST_MAX = 2.0f
const val CUSTOM_BG_CONTRAST_DEFAULT = 1.0f

object BlurImageProcessor {
    private const val DIR_NAME = "custom_bg"
    private const val SOURCE_FILE_NAME = "source.jpg"
    private const val BAKED_PREFIX = "baked_"
    private const val MESH_GRID = 6
    private const val MESH_TEX = 48
    private const val MESH_VIBRANCE = 1.15f
    private const val MESH_FLOOR = 0.05f

    private fun bgDir(context: Context): File = File(context.filesDir, DIR_NAME).apply { mkdirs() }

    suspend fun copySourceFromUri(
        context: Context,
        uri: Uri,
    ): File? =
        withContext(Dispatchers.IO) {
            runCatching {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, boundsOpts)
                }
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                val maxDim = 1440
                while (boundsOpts.outWidth / sampleSize > maxDim || boundsOpts.outHeight / sampleSize > maxDim) {
                    sampleSize *= 2
                }

                val decodeOpts =
                    BitmapFactory.Options().apply {
                        inSampleSize = sampleSize
                        inPreferredConfig = Bitmap.Config.ARGB_8888
                    }
                val decoded =
                    context.contentResolver.openInputStream(uri)?.use {
                        BitmapFactory.decodeStream(it, null, decodeOpts)
                    } ?: return@runCatching null

                val target = File(bgDir(context), SOURCE_FILE_NAME)
                FileOutputStream(target).use { out ->
                    decoded.compress(Bitmap.CompressFormat.JPEG, 92, out)
                }
                decoded.recycle()
                target
            }.getOrNull()
        }

    suspend fun loadDownscaledSource(
        file: File,
        maxDimension: Int = 360,
    ): Bitmap? =
        withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            runCatching {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(file.absolutePath, boundsOpts)
                if (boundsOpts.outWidth <= 0 || boundsOpts.outHeight <= 0) return@runCatching null

                var sampleSize = 1
                while (boundsOpts.outWidth / sampleSize > maxDimension * 2 ||
                    boundsOpts.outHeight / sampleSize > maxDimension * 2
                ) {
                    sampleSize *= 2
                }
                val decoded =
                    BitmapFactory.decodeFile(
                        file.absolutePath,
                        BitmapFactory.Options().apply {
                            inSampleSize = sampleSize
                            inPreferredConfig = Bitmap.Config.ARGB_8888
                        },
                    ) ?: return@runCatching null

                scaleToMaxDim(decoded, maxDimension)
            }.getOrNull()
        }

    suspend fun bakeToFile(
        context: Context,
        sourceFile: File,
        style: CustomBlurStyle,
        blurRadius: Float,
        brightness: Float,
        contrast: Float,
    ): File? =
        withContext(Dispatchers.Default) {
            if (!sourceFile.exists()) return@withContext null
            val source = loadDownscaledSource(sourceFile, maxDimension = 540) ?: return@withContext null
            try {
                val processed =
                    processBitmap(
                        source = source,
                        style = style,
                        blurRadius = blurRadius,
                        brightness = brightness,
                        contrast = contrast,
                        outputMaxDim = 540,
                        seed = sourceFile.lastModified().toInt(),
                    )
                val dir = bgDir(context)
                dir.listFiles()?.forEach { existing ->
                    if (existing.name.startsWith(BAKED_PREFIX)) {
                        val _ = existing.delete()
                    }
                }
                val outFile = File(dir, "${BAKED_PREFIX}${System.currentTimeMillis()}.jpg")
                FileOutputStream(outFile).use { out ->
                    processed.compress(Bitmap.CompressFormat.JPEG, 90, out)
                }
                if (processed !== source) processed.recycle()
                outFile
            } catch (_: Throwable) {
                null
            } finally {
                if (!source.isRecycled) source.recycle()
            }
        }

    fun generatePreviewBitmap(
        source: Bitmap,
        style: CustomBlurStyle,
        blurRadius: Float,
        brightness: Float,
        contrast: Float,
        seed: Int = 0,
    ): Bitmap =
        processBitmap(
            source = source,
            style = style,
            blurRadius = blurRadius,
            brightness = brightness,
            contrast = contrast,
            outputMaxDim = 260,
            seed = seed,
        )

    fun clearCustomBg(context: Context) {
        val _ =
            runCatching {
                bgDir(context).listFiles()?.forEach {
                    val _ = it.delete()
                }
            }
    }

    private fun processBitmap(
        source: Bitmap,
        style: CustomBlurStyle,
        blurRadius: Float,
        brightness: Float,
        contrast: Float,
        outputMaxDim: Int,
        seed: Int,
    ): Bitmap {
        val base =
            when (style) {
                CustomBlurStyle.FLUID_MESH -> generateFluidMesh(source, blurRadius, outputMaxDim, seed)
                CustomBlurStyle.GAUSSIAN -> generateGaussianBlur(source, blurRadius, outputMaxDim)
            }
        if (abs(brightness - 1f) < 0.005f && abs(contrast - 1f) < 0.005f) {
            return base
        }
        val adjusted = applyBrightnessContrast(base, brightness, contrast)
        if (base !== source && base !== adjusted) base.recycle()
        return adjusted
    }

    private fun generateGaussianBlur(
        source: Bitmap,
        blurRadius: Float,
        outputMaxDim: Int,
    ): Bitmap {
        val scaled = scaleToMaxDim(source, outputMaxDim, alwaysCopy = true)
        val radius = (blurRadius * (outputMaxDim / 360f)).roundToInt().coerceIn(0, 60)
        if (radius > 0) {
            stackBlurInPlace(scaled, radius)
        }
        return scaled
    }

    private fun generateFluidMesh(
        source: Bitmap,
        blurRadius: Float,
        outputMaxDim: Int,
        seed: Int,
    ): Bitmap {
        val sample = Bitmap.createScaledBitmap(source, MESH_GRID, MESH_GRID, true)
        val gridR = FloatArray(MESH_GRID * MESH_GRID)
        val gridG = FloatArray(MESH_GRID * MESH_GRID)
        val gridB = FloatArray(MESH_GRID * MESH_GRID)

        for (y in 0 until MESH_GRID) {
            for (x in 0 until MESH_GRID) {
                val px = sample.getPixel(x, y)
                val r = ((px shr 16) and 0xFF) / 255f
                val g = ((px shr 8) and 0xFF) / 255f
                val b = (px and 0xFF) / 255f

                val maxC = max(r, max(g, b))
                val minC = min(r, min(g, b))
                var l = (maxC + minC) * 0.5f
                var h = 0f
                var s = 0f
                if (maxC != minC) {
                    val d = maxC - minC
                    s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
                    h =
                        when (maxC) {
                            r -> (g - b) / d + (if (g < b) 6f else 0f)
                            g -> (b - r) / d + 2f
                            else -> (r - g) / d + 4f
                        } / 6f
                }

                s = (s * MESH_VIBRANCE).coerceIn(0f, 1f)
                if (l < MESH_FLOOR) l = MESH_FLOOR

                val idx = y * MESH_GRID + x
                if (s == 0f) {
                    gridR[idx] = l
                    gridG[idx] = l
                    gridB[idx] = l
                } else {
                    val q = if (l < 0.5f) l * (1f + s) else l + s - l * s
                    val p = 2f * l - q
                    gridR[idx] = hueToRgb(p, q, h + 1f / 3f)
                    gridG[idx] = hueToRgb(p, q, h)
                    gridB[idx] = hueToRgb(p, q, h - 1f / 3f)
                }
            }
        }
        sample.recycle()

        val shift = ((seed and 0x7FFFFFFF) % MESH_GRID)
        val mirror = (seed and 1) == 1
        val outGridR = FloatArray(MESH_GRID * MESH_GRID)
        val outGridG = FloatArray(MESH_GRID * MESH_GRID)
        val outGridB = FloatArray(MESH_GRID * MESH_GRID)
        for (y in 0 until MESH_GRID) {
            val sy = (y + shift) % MESH_GRID
            for (x in 0 until MESH_GRID) {
                val sx = if (mirror) (MESH_GRID - 1 - x) else x
                val dst = y * MESH_GRID + x
                val src = sy * MESH_GRID + sx
                outGridR[dst] = gridR[src]
                outGridG[dst] = gridG[src]
                outGridB[dst] = gridB[src]
            }
        }

        val texPixels = IntArray(MESH_TEX * MESH_TEX)
        val maxIdx = MESH_GRID - 1
        for (py in 0 until MESH_TEX) {
            val gy = py.toFloat() / (MESH_TEX - 1) * maxIdx
            val y0 = gy.toInt().coerceIn(0, maxIdx)
            val y1 = (y0 + 1).coerceAtMost(maxIdx)
            val fy = smoothstep(gy - y0)
            for (px in 0 until MESH_TEX) {
                val gx = px.toFloat() / (MESH_TEX - 1) * maxIdx
                val x0 = gx.toInt().coerceIn(0, maxIdx)
                val x1 = (x0 + 1).coerceAtMost(maxIdx)
                val fx = smoothstep(gx - x0)

                val i00 = y0 * MESH_GRID + x0
                val i10 = y0 * MESH_GRID + x1
                val i01 = y1 * MESH_GRID + x0
                val i11 = y1 * MESH_GRID + x1

                val r = bilerp(outGridR[i00], outGridR[i10], outGridR[i01], outGridR[i11], fx, fy)
                val g = bilerp(outGridG[i00], outGridG[i10], outGridG[i01], outGridG[i11], fx, fy)
                val b = bilerp(outGridB[i00], outGridB[i10], outGridB[i01], outGridB[i11], fx, fy)

                texPixels[py * MESH_TEX + px] =
                    (0xFF shl 24) or
                        ((r * 255f).roundToInt().coerceIn(0, 255) shl 16) or
                        ((g * 255f).roundToInt().coerceIn(0, 255) shl 8) or
                        (b * 255f).roundToInt().coerceIn(0, 255)
            }
        }

        val meshSmall = Bitmap.createBitmap(texPixels, MESH_TEX, MESH_TEX, Bitmap.Config.ARGB_8888)
        val aspect = source.width.toFloat() / source.height.coerceAtLeast(1).toFloat()
        val outW: Int
        val outH: Int
        if (aspect >= 1f) {
            outW = outputMaxDim
            outH = (outputMaxDim / aspect).roundToInt().coerceAtLeast(1)
        } else {
            outH = outputMaxDim
            outW = (outputMaxDim * aspect).roundToInt().coerceAtLeast(1)
        }
        val upscaled = Bitmap.createScaledBitmap(meshSmall, outW, outH, true)
        meshSmall.recycle()

        val softRadius = (6 + (blurRadius * 0.35f).roundToInt()).coerceIn(4, 32)
        stackBlurInPlace(upscaled, softRadius)
        return upscaled
    }

    private fun applyBrightnessContrast(
        source: Bitmap,
        brightness: Float,
        contrast: Float,
    ): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val scale = brightness * contrast
        val translate = 128f * (1f - contrast)
        val cm =
            ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        val paint =
            Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = ColorMatrixColorFilter(cm)
            }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    private fun scaleToMaxDim(
        source: Bitmap,
        maxDimension: Int,
        alwaysCopy: Boolean = false,
    ): Bitmap {
        val w = source.width
        val h = source.height
        val longest = max(w, h)
        if (longest <= maxDimension) {
            return if (alwaysCopy) source.copy(Bitmap.Config.ARGB_8888, true) else source
        }
        val ratio = maxDimension.toFloat() / longest.toFloat()
        val newW = (w * ratio).roundToInt().coerceAtLeast(1)
        val newH = (h * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(source, newW, newH, true)
        if (!alwaysCopy && scaled !== source) {
            source.recycle()
        }
        return if (scaled.isMutable) scaled else scaled.copy(Bitmap.Config.ARGB_8888, true)
    }

    private fun smoothstep(t: Float): Float = t * t * (3f - 2f * t)

    private fun bilerp(
        c00: Float,
        c10: Float,
        c01: Float,
        c11: Float,
        fx: Float,
        fy: Float,
    ): Float {
        val top = c00 + (c10 - c00) * fx
        val bottom = c01 + (c11 - c01) * fx
        return top + (bottom - top) * fy
    }

    private fun hueToRgb(
        p: Float,
        q: Float,
        tIn: Float,
    ): Float {
        var t = tIn
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        return when {
            t < 1f / 6f -> p + (q - p) * 6f * t
            t < 0.5f -> q
            t < 2f / 3f -> p + (q - p) * (2f / 3f - t) * 6f
            else -> p
        }
    }

    /** Fast O(N) Mario Klingemann StackBlur operating in-place on a mutable ARGB_8888 Bitmap. */
    private fun stackBlurInPlace(
        bitmap: Bitmap,
        radius: Int,
    ) {
        if (radius < 1) return
        val w = bitmap.width
        val h = bitmap.height
        val pix = IntArray(w * h)
        bitmap.getPixels(pix, 0, w, 0, 0, w, h)

        val wm = w - 1
        val hm = h - 1
        val wh = w * h
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        val vmin = IntArray(max(w, h))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (i in dv.indices) dv[i] = i / divsum

        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1

        var yw = 0
        var yi = 0
        for (y in 0 until h) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0

            for (i in -radius..radius) {
                val p = pix[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p and 0xFF0000) shr 16
                sir[1] = (p and 0x00FF00) shr 8
                sir[2] = p and 0x0000FF
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
            }
            var stackpointer = radius
            for (x in 0 until w) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (y == 0) vmin[x] = min(x + radius + 1, wm)
                val p = pix[yw + vmin[x]]
                sir[0] = (p and 0xFF0000) shr 16
                sir[1] = (p and 0x00FF00) shr 8
                sir[2] = p and 0x0000FF

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer % div]
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi++
            }
            yw += w
        }

        for (x in 0 until w) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0
            var yp = -radius * w

            for (i in -radius..radius) {
                yi = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi]
                sir[1] = g[yi]
                sir[2] = b[yi]
                val rbs = r1 - abs(i)
                rsum += r[yi] * rbs
                gsum += g[yi] * rbs
                bsum += b[yi] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                if (i < hm) yp += w
            }
            yi = x
            var stackpointer = radius
            for (y in 0 until h) {
                pix[yi] = (0xFF000000.toInt() and pix[yi]) or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                val stackstart = stackpointer - radius + div
                var sir = stack[stackstart % div]
                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (x == 0) vmin[y] = min(y + r1, hm) * w
                val p = x + vmin[y]
                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackpointer = (stackpointer + 1) % div
                sir = stack[stackpointer]
                routsum += sir[0]
                goutsum += sir[1]
                boutsum += sir[2]

                rinsum -= sir[0]
                ginsum -= sir[1]
                binsum -= sir[2]

                yi += w
            }
        }
        bitmap.setPixels(pix, 0, w, 0, 0, w, h)
    }
}
