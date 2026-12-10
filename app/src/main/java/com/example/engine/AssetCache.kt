package com.example.engine

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import com.example.R
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.min

/**
 * Memory-bounded asset & bitmap cache tuned for 2GB RAM Android tablets (e.g., Galaxy Tab A 8.0 SM-T295).
 */
class AssetCache(private val context: Context) {

  private val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
  private val isLowRamDevice: Boolean = activityManager?.isLowRamDevice == true
  private val cacheBudgetBytes: Int = run {
    val memClassMb = activityManager?.memoryClass ?: 128
    val targetMb = if (isLowRamDevice) min(24, max(12, memClassMb / 6)) else min(56, max(18, memClassMb / 5))
    targetMb * 1024 * 1024
  }

  private val bitmapCache = object : LruCache<String, Bitmap>(cacheBudgetBytes) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
  }

  private val gifCache = object : LruCache<String, List<GifFrame>>(max(12, cacheBudgetBytes / 3)) {
    override fun sizeOf(key: String, value: List<GifFrame>): Int =
      value.sumOf { it.bitmap.allocationByteCount }
  }

  private val builtInCache = ConcurrentHashMap<String, Bitmap>()
  private val customStickerCache = object : LruCache<String, Bitmap>(8 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.allocationByteCount
  }

  fun getProjectBitmap(projectDir: File, fileName: String): Bitmap? {
    val key = "${projectDir.absolutePath}/$fileName"
    synchronized(bitmapCache) {
      bitmapCache.get(key)?.let { if (!it.isRecycled) return it }
    }

    val file = File(File(projectDir, "assets"), fileName)
    if (!file.exists()) return null

    val maxDim = if (isLowRamDevice) 1280 else 1920
    val decoded = decodeSampledBitmap(file, maxDimension = maxDim) ?: return null
    synchronized(bitmapCache) {
      bitmapCache.put(key, decoded)
    }
    return decoded
  }

  fun getCustomStickerBitmap(fileName: String): Bitmap? {
    synchronized(customStickerCache) {
      customStickerCache.get(fileName)?.let { if (!it.isRecycled) return it }
    }
    val file = File(File(context.filesDir, "custom_stickers"), fileName)
    if (!file.exists()) return null
    val maxDim = if (isLowRamDevice) 512 else 1024
    val decoded = decodeSampledBitmap(file, maxDimension = maxDim) ?: return null
    synchronized(customStickerCache) {
      customStickerCache.put(fileName, decoded)
    }
    return decoded
  }

  fun evictCustomSticker(fileName: String) {
    synchronized(customStickerCache) {
      customStickerCache.remove(fileName)
    }
  }

  fun getProjectGifFrames(projectDir: File, fileName: String): List<GifFrame> {
    val key = "${projectDir.absolutePath}/$fileName"
    synchronized(gifCache) {
      gifCache.get(key)?.let { return it }
    }

    val file = File(File(projectDir, "assets"), fileName)
    if (!file.exists()) return emptyList()

    val maxDim = if (isLowRamDevice) 480 else 800
    val frames = runCatching {
      FileInputStream(file).use { GifDecoder.decode(it, maxDimension = maxDim) }
    }.getOrDefault(emptyList())

    if (frames.isNotEmpty()) {
      synchronized(gifCache) {
        gifCache.put(key, frames)
      }
    } else {
      getProjectBitmap(projectDir, fileName)?.let { bmp ->
        val single = listOf(GifFrame(bmp, 100))
        synchronized(gifCache) {
          gifCache.put(key, single)
        }
        return single
      }
    }
    return frames
  }

  fun getGifFrameAtTime(projectDir: File, fileName: String, timeMs: Long): Bitmap? {
    val frames = getProjectGifFrames(projectDir, fileName)
    if (frames.isEmpty()) return null
    if (frames.size == 1) return frames[0].bitmap
    val totalDuration = frames.sumOf { max(20, it.delayMs).toLong() }.coerceAtLeast(100L)
    val t = ((timeMs % totalDuration) + totalDuration) % totalDuration
    var acc = 0L
    for (frame in frames) {
      acc += max(20, frame.delayMs)
      if (t < acc) return frame.bitmap
    }
    return frames.last().bitmap
  }

  fun getBuiltInDrawable(name: String): Bitmap? {
    builtInCache[name]?.let { if (!it.isRecycled) return it }
    val resId = when (name) {
      "img_bg_sunset_studio" -> R.drawable.img_bg_sunset_studio
      "img_bg_space_nebula" -> R.drawable.img_bg_space_nebula
      "img_bg_paper_craft" -> R.drawable.img_bg_paper_craft
      else -> return null
    }
    val opts = BitmapFactory.Options().apply {
      inPreferredConfig = Bitmap.Config.ARGB_8888
      inSampleSize = if (isLowRamDevice) 2 else 1
    }
    val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
    builtInCache[name] = bmp
    return bmp
  }

  fun clearProject(projectDir: File) {
    val prefix = projectDir.absolutePath
    synchronized(bitmapCache) {
      bitmapCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { bitmapCache.remove(it) }
    }
    synchronized(gifCache) {
      gifCache.snapshot().keys.filter { it.startsWith(prefix) }.forEach { gifCache.remove(it) }
    }
  }

  fun trimToMinimum() {
    synchronized(bitmapCache) { bitmapCache.evictAll() }
    synchronized(gifCache) { gifCache.evictAll() }
    synchronized(customStickerCache) { customStickerCache.evictAll() }
  }

  private fun decodeSampledBitmap(file: File, maxDimension: Int): Bitmap? {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.absolutePath, bounds)
    var inSample = 1
    val w = bounds.outWidth
    val h = bounds.outHeight
    if (w > maxDimension || h > maxDimension) {
      val halfW = w / 2
      val halfH = h / 2
      while (halfW / inSample >= maxDimension || halfH / inSample >= maxDimension) {
        inSample *= 2
      }
    }
    val opts = BitmapFactory.Options().apply {
      inSampleSize = inSample
      inPreferredConfig = Bitmap.Config.ARGB_8888
    }
    return BitmapFactory.decodeFile(file.absolutePath, opts)
  }
}
