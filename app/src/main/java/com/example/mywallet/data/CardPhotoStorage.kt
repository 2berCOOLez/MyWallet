package com.example.mywallet.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.os.Build
import android.util.LruCache
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ExecutionException
import java.util.concurrent.FutureTask

object CardPhotoStorage {
    private const val MAX_SIZE = 768
    private data class ThumbnailKey(val uri: String, val maxSize: Int)

    private val thumbnails = object : LruCache<ThumbnailKey, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 16).coerceIn(1024 * 1024, 8 * 1024 * 1024).toInt()
    ) {
        override fun sizeOf(key: ThumbnailKey, value: Bitmap): Int = value.allocationByteCount
    }
    private val thumbnailLoads = ConcurrentHashMap<ThumbnailKey, FutureTask<Bitmap?>>()

    fun loadThumbnail(context: Context, uri: Uri, maxSize: Int): Bitmap? {
        require(maxSize > 0) { "Размер фото должен быть положительным" }
        val key = ThumbnailKey(uri.toString(), maxSize)
        thumbnails.get(key)?.let { return it }
        val task = FutureTask {
            thumbnails.get(key) ?: load(context, uri, maxSize)?.also { thumbnails.put(key, it) }
        }
        val active = thumbnailLoads.putIfAbsent(key, task) ?: task
        if (active === task) task.run()
        return try {
            active.get()
        } catch (error: ExecutionException) {
            throw error.cause ?: error
        } catch (error: InterruptedException) {
            Thread.currentThread().interrupt()
            throw error
        } finally {

            if (active.isDone) thumbnailLoads.remove(key, active)
        }
    }

    fun import(context: Context, uri: Uri, maxSize: Int = MAX_SIZE): String {
        val bitmap = requireNotNull(load(context, uri, maxSize)) { "Не удалось открыть фото" }
        val directory = File(context.filesDir, "card_photos").apply { mkdirs() }
        val file = File(directory, "${UUID.randomUUID()}.jpg")
        try {
            file.outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)) }
            return Uri.fromFile(file).toString()
        } catch (error: Exception) {
            file.delete()
            throw error
        } finally {
            bitmap.recycle()
        }
    }

    fun discardDraft(context: Context, uris: List<String>) {
        val directory = File(context.filesDir, "card_photos").canonicalFile
        uris.forEach { value ->
            val uri = Uri.parse(value)
            if (uri.scheme == "file") {
                uri.path?.let { path ->
                    val file = File(path).canonicalFile
                    if (file.parentFile == directory) file.delete()
                }
            }
        }
    }

    fun load(context: Context, uri: Uri, maxSize: Int = MAX_SIZE): Bitmap? {
        require(maxSize > 0) { "Размер фото должен быть положительным" }
        return if (Build.VERSION.SDK_INT >= 28) {
            ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                val scale = minOf(1f, maxSize.toFloat() / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1)
                )
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            options.inSampleSize = 1
            while (maxOf(options.outWidth, options.outHeight) / options.inSampleSize > maxSize) {
                options.inSampleSize *= 2
            }
            options.inJustDecodeBounds = false
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, options)
            } ?: return null
            val orientation = context.contentResolver.openInputStream(uri)?.use {
                runCatching { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, 1) }.getOrDefault(1)
            }
            val matrix = Matrix().apply {
                when (orientation) {
                    2 -> setScale(-1f, 1f)
                    3 -> setRotate(180f)
                    4 -> setScale(1f, -1f)
                    5 -> { setRotate(90f); postScale(-1f, 1f) }
                    6 -> setRotate(90f)
                    7 -> { setRotate(-90f); postScale(-1f, 1f) }
                    8 -> setRotate(-90f)
                }
            }
            if (matrix.isIdentity) bitmap else {
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true).also {
                    if (it !== bitmap) bitmap.recycle()
                }
            }
        }
    }
}
