package com.example.beacon.photo

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.core.graphics.scale
import androidx.core.graphics.withTranslation
import androidx.exifinterface.media.ExifInterface
import com.example.beacon.domain.watermark.WatermarkContent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

data class RenderedPhoto(
    val file: File,
    val width: Int,
    val height: Int,
)

class WatermarkRenderer {
    suspend fun render(
        rawFile: File,
        outputFile: File,
        content: WatermarkContent,
        showCoordinates: Boolean,
    ): RenderedPhoto = withContext(Dispatchers.IO) {
        require(rawFile.isFile && rawFile.length() > 0L) { "原始照片不存在" }
        val oriented = decodeOriented(rawFile)
        val resized = resizeToMax(oriented, MAX_EDGE_PX)
        if (resized !== oriented) oriented.recycle()

        try {
            drawWatermark(resized, content, showCoordinates)
            outputFile.parentFile?.mkdirs()
            FileOutputStream(outputFile).use { stream ->
                check(resized.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, stream)) {
                    "照片压缩失败"
                }
            }
            check(outputFile.isFile && outputFile.length() > 0L) { "水印照片写入失败" }
            RenderedPhoto(outputFile, resized.width, resized.height)
        } finally {
            resized.recycle()
        }
    }

    private fun decodeOriented(file: File): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) { "无法读取照片尺寸" }

        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= 4_096) {
            sampleSize *= 2
        }
        val decoded = BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            },
        ) ?: error("无法解码照片")

        val orientation = runCatching {
            ExifInterface(file).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        val matrix = orientationMatrix(orientation) ?: return decoded
        return Bitmap.createBitmap(
            decoded,
            0,
            0,
            decoded.width,
            decoded.height,
            matrix,
            true,
        ).also {
            if (it !== decoded) decoded.recycle()
        }
    }

    private fun orientationMatrix(orientation: Int): Matrix? = when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> Matrix().apply { setScale(-1f, 1f) }
        ExifInterface.ORIENTATION_ROTATE_180 -> Matrix().apply { setRotate(180f) }
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> Matrix().apply { setScale(1f, -1f) }
        ExifInterface.ORIENTATION_TRANSPOSE -> Matrix().apply {
            setRotate(90f)
            postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> Matrix().apply { setRotate(90f) }
        ExifInterface.ORIENTATION_TRANSVERSE -> Matrix().apply {
            setRotate(-90f)
            postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> Matrix().apply { setRotate(-90f) }
        else -> null
    }

    private fun resizeToMax(source: Bitmap, maxEdge: Int): Bitmap {
        val longest = maxOf(source.width, source.height)
        if (longest <= maxEdge) return source
        val ratio = maxEdge.toFloat() / longest.toFloat()
        return source.scale(
            (source.width * ratio).toInt().coerceAtLeast(1),
            (source.height * ratio).toInt().coerceAtLeast(1),
            true,
        )
    }

    private fun drawWatermark(
        bitmap: Bitmap,
        content: WatermarkContent,
        showCoordinates: Boolean,
    ) {
        val canvas = Canvas(bitmap)
        val width = bitmap.width.toFloat()
        val margin = width * 0.04f
        val textWidth = width - margin * 2f

        val titlePaint = textPaint(width, 0.056f, Color.WHITE).apply {
            typeface = android.graphics.Typeface.create(
                android.graphics.Typeface.DEFAULT,
                android.graphics.Typeface.BOLD,
            )
        }
        val timePaint = textPaint(width, 0.033f, Color.WHITE)
        val bodyPaint = textPaint(width, 0.030f, Color.WHITE)
        val coordinatePaint = textPaint(width, 0.025f, Color.argb(220, 255, 255, 255))

        val blocks = buildList {
            add(LayoutBlock(layout(content.itemName, titlePaint, textWidth, 1), 0.22f))
            add(LayoutBlock(layout(content.dateTime, timePaint, textWidth, 1), 0.30f))
            content.placeNote?.let {
                add(LayoutBlock(layout(it, bodyPaint, textWidth, 2), 0.18f))
            }
            content.address?.let {
                add(LayoutBlock(layout(it, bodyPaint, textWidth, 2), 0.18f))
            }
            if (content.placeNote == null && content.address == null && content.coordinate == null) {
                add(LayoutBlock(layout("未记录地点", bodyPaint, textWidth, 1), 0.18f))
            }
            if (showCoordinates) {
                content.coordinate?.let {
                    add(LayoutBlock(layout(it, coordinatePaint, textWidth, 1), 0.16f))
                }
            }
        }

        val spacing = width * 0.012f
        val textHeight = blocks.sumOf { it.layout.height.toDouble() }.toFloat() +
            spacing * (blocks.size - 1)
        val bottom = bitmap.height - margin
        val top = (bottom - textHeight - margin * 1.4f).coerceAtLeast(0f)
        val gradient = Paint().apply {
            shader = LinearGradient(
                0f,
                top,
                0f,
                bitmap.height.toFloat(),
                intArrayOf(Color.TRANSPARENT, Color.argb(150, 0, 0, 0), Color.argb(215, 0, 0, 0)),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, top, bitmap.width.toFloat(), bitmap.height.toFloat(), gradient)

        var y = bottom - textHeight
        blocks.forEach { block ->
            canvas.withTranslation(margin, y) {
                block.layout.draw(this)
            }
            y += block.layout.height + spacing
        }
    }

    private fun textPaint(imageWidth: Float, relativeSize: Float, color: Int): TextPaint =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = (imageWidth * relativeSize).coerceIn(15f, 112f)
            letterSpacing = 0.01f
        }

    private fun layout(
        text: String,
        paint: TextPaint,
        width: Float,
        maxLines: Int,
    ): StaticLayout = StaticLayout.Builder
        .obtain(text, 0, text.length, paint, width.toInt().coerceAtLeast(1))
        .setAlignment(Layout.Alignment.ALIGN_NORMAL)
        .setIncludePad(false)
        .setLineSpacing(0f, 1.12f)
        .setMaxLines(maxLines)
        .setEllipsize(TextUtils.TruncateAt.END)
        .build()

    private data class LayoutBlock(
        val layout: StaticLayout,
        @Suppress("unused") val weight: Float,
    )

    companion object {
        private const val MAX_EDGE_PX = 2_048
        private const val JPEG_QUALITY = 88
    }
}
