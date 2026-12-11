package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

object ImageUtils {
    private const val MAX_DIMENSION_PX = 1600

    fun createCameraImageUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_images").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    suspend fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap =
        withContext(Dispatchers.IO) {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    decoder.isMutableRequired = false
                }
            } else {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream)
                } ?: throw IllegalStateException("Could not open image stream")
            }

            val width = rawBitmap.width
            val height = rawBitmap.height
            val longestSide = max(width, height)
            if (longestSide <= MAX_DIMENSION_PX) {
                rawBitmap
            } else {
                val scale = MAX_DIMENSION_PX.toFloat() / longestSide.toFloat()
                val newW = (width * scale).roundToInt().coerceAtLeast(1)
                val newH = (height * scale).roundToInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rawBitmap, newW, newH, true).also {
                    if (it != rawBitmap) rawBitmap.recycle()
                }
            }
        }
}
