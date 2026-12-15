package com.example.luma.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

suspend fun encodeProfilePhotoUriToBase64(
    context: Context,
    uri: Uri,
    targetSizePx: Int = 160,
    jpegQuality: Int = 75
): Result<String> = withContext(Dispatchers.IO) {
    runCatching {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val decoded = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val srcWidth = info.size.width.coerceAtLeast(1)
            val srcHeight = info.size.height.coerceAtLeast(1)
            val minSide = minOf(srcWidth, srcHeight)
            val scale = targetSizePx.toFloat() / minSide.toFloat()
            decoder.setTargetSize(
                (srcWidth * scale).roundToInt().coerceAtLeast(1),
                (srcHeight * scale).roundToInt().coerceAtLeast(1)
            )
        }

        val side = minOf(decoded.width, decoded.height)
        val offsetX = (decoded.width - side) / 2
        val offsetY = (decoded.height - side) / 2
        val cropped = Bitmap.createBitmap(decoded, offsetX, offsetY, side, side)
        val scaled = if (cropped.width != targetSizePx || cropped.height != targetSizePx) {
            Bitmap.createScaledBitmap(cropped, targetSizePx, targetSizePx, true)
        } else {
            cropped
        }

        val output = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, jpegQuality, output)
        if (scaled !== cropped) scaled.recycle()
        if (cropped !== decoded) cropped.recycle()
        decoded.recycle()

        Base64.encodeToString(output.toByteArray(), Base64.NO_WRAP)
    }
}

fun decodeBase64ToImageBitmap(photoBase64: String): ImageBitmap? {
    if (photoBase64.isBlank()) return null
    return runCatching {
        val bytes = Base64.decode(photoBase64, Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    }.getOrNull()
}
