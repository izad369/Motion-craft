package com.example.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.example.R
import java.io.File
import java.io.FileInputStream
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

class AssetCache(private val context: Context) {

  private val bitmapCache = ConcurrentHashMap<String, Bitmap>()
  private val gifCache = ConcurrentHashMap<String, List<GifFrame>>()
  private val builtInCache = ConcurrentHashMap<String, Bitmap>()
  private val customStickerCache = ConcurrentHashMap<String, Bitmap>()

  fun getProjectBitmap(projectDir: File, fileName: String): Bitmap? {
    val key = "${projectDir.absolutePath}/$fileName"
    bitmapCache[key]?.let { if (!it.isRecycled) return it }

    val file = File(File(projectDir, "assets"), fileName)
    if (!file.exists()) return null

    val decoded = decodeSampledBitmap(file, maxDimension = 2048) ?: return null
    bitmapCache[key] = decoded
    return decoded
  }

  fun getCustomStickerBitmap(fileName: String): Bitmap? {
    customStickerCache[fileName]?.let { if (!it.isRecycled) return it }
    val file = File(File(context.filesDir, "custom_stickers"), fileName)
    if (!file.exists()) return null
    val decoded = decodeSampledBitmap(file, maxDimension = 1024) ?: return null
    customStickerCache[fileName] = decoded
    return decoded
  }

  fun evictCustomSticker(fileName: String) {
    customStickerCache.remove(fileName)
  }

  fun getProjectGifFrames(projectDir: File, fileName: String): List<GifFrame> {
    val key = "${projectDir.absolutePath}/$fileName"
    gifCache[key]?.let { return it }

    val file = File(File(projectDir, "assets"), fileName)
    if (!file.exists()) return emptyList()

    val frames = runCatching {
      FileInputStream(file).use { GifDecoder.decode(it) }
    }.getOrDefault(emptyList())

    if (frames.isNotEmpty()) {
      gifCache[key] = frames
    } else {
      getProjectBitmap(projectDir, fileName)?.let { bmp ->
        val single = listOf(GifFrame(bmp, 100))
        gifCache[key] = single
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
    val opts = BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 }
    val bmp = BitmapFactory.decodeResource(context.resources, resId, opts) ?: return null
    builtInCache[name] = bmp
    return bmp
  }

  fun clearProject(projectDir: File) {
    val prefix = projectDir.absolutePath
    bitmapCache.keys.filter { it.startsWith(prefix) }.forEach { bitmapCache.remove(it) }
    gifCache.keys.filter { it.startsWith(prefix) }.forEach { gifCache.remove(it) }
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
