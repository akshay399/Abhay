package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

object ImageStorageHelper {

    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 85

    fun createCameraTempFile(context: Context): File {
        val cameraDir = File(context.cacheDir, "camera").apply { mkdirs() }
        return File(cameraDir, "leaf_capture_${System.currentTimeMillis()}.jpg")
    }

    suspend fun saveResizedCopyFromUri(context: Context, uri: Uri): String =
        withContext(Dispatchers.IO) {
            val bitmap = decodeResizedBitmap(context, uri)
                ?: throw IllegalStateException("Could not read selected leaf photo.")
            saveBitmapToScans(context, bitmap)
        }

    suspend fun saveResizedCopyFromFile(context: Context, sourceFile: File): String =
        withContext(Dispatchers.IO) {
            val bitmap = decodeResizedBitmapFromFile(sourceFile)
                ?: throw IllegalStateException("Could not read captured leaf photo.")
            saveBitmapToScans(context, bitmap)
        }

    suspend fun loadBitmapFromPath(path: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(path)
        if (!file.exists()) return@withContext null
        decodeResizedBitmapFromFile(file)
    }

    suspend fun deleteFileQuietly(path: String) = withContext(Dispatchers.IO) {
        if (path.isBlank()) return@withContext
        runCatching { File(path).delete() }
    }

    private fun saveBitmapToScans(context: Context, bitmap: Bitmap): String {
        val scansDir = File(context.filesDir, "scans").apply { mkdirs() }
        val target = File(scansDir, "scan_${UUID.randomUUID()}.jpg")
        FileOutputStream(target).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        return target.absolutePath
    }

    private fun decodeResizedBitmap(context: Context, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val rotation = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                exifOrientationToDegrees(
                    exif.getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                )
            } ?: 0f
        }.getOrDefault(0f)

        return scaleDownAndRotate(raw, rotation)
    }

    private fun decodeResizedBitmapFromFile(file: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION_PX)
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val raw = BitmapFactory.decodeFile(file.absolutePath, decodeOpts) ?: return null

        val rotation = runCatching {
            val exif = ExifInterface(file.absolutePath)
            exifOrientationToDegrees(
                exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            )
        }.getOrDefault(0f)

        return scaleDownAndRotate(raw, rotation)
    }

    private fun calculateInSampleSize(width: Int, height: Int, maxDim: Int): Int {
        var inSampleSize = 1
        val largest = max(width, height)
        while (largest / inSampleSize > maxDim * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun exifOrientationToDegrees(orientation: Int): Float = when (orientation) {
        ExifInterface.ORIENTATION_ROTATE_90 -> 90f
        ExifInterface.ORIENTATION_ROTATE_180 -> 180f
        ExifInterface.ORIENTATION_ROTATE_270 -> 270f
        else -> 0f
    }

    private fun scaleDownAndRotate(bitmap: Bitmap, rotationDegrees: Float): Bitmap {
        val largest = max(bitmap.width, bitmap.height)
        val scale = if (largest > MAX_DIMENSION_PX) MAX_DIMENSION_PX.toFloat() / largest else 1f
        if (scale == 1f && rotationDegrees == 0f) return bitmap

        val matrix = Matrix().apply {
            if (scale != 1f) postScale(scale, scale)
            if (rotationDegrees != 0f) postRotate(rotationDegrees)
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
    }
}
