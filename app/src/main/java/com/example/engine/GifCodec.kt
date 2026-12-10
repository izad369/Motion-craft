package com.example.engine

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class GifFrame(
  val bitmap: Bitmap,
  val delayMs: Int,
)

data class GifValidationResult(
  val valid: Boolean,
  val frameCount: Int = 0,
  val width: Int = 0,
  val height: Int = 0,
  val hasNetscapeLoop: Boolean = false,
  val hasTrailer: Boolean = false,
  val error: String? = null,
)

/**
 * Pure-Kotlin GIF89a Decoder, LZW Decompressor, and Binary Structural Validator.
 */
object GifDecoder {

  fun decode(input: InputStream, maxDimension: Int = 1024): List<GifFrame> {
    val bytes = input.readBytes()
    if (bytes.size < 14) return emptyList()
    val header = String(bytes, 0, 6, Charsets.US_ASCII)
    if (!header.startsWith("GIF")) return emptyList()

    var pos = 6
    val logicalW = u16(bytes, pos); pos += 2
    val logicalH = u16(bytes, pos); pos += 2
    if (logicalW <= 0 || logicalH <= 0 || logicalW > 4096 || logicalH > 4096) return emptyList()

    val packed = bytes[pos++].toInt() and 0xFF
    val hasGct = (packed and 0x80) != 0
    val gctSize = 1 shl ((packed and 0x07) + 1)
    pos += 1 // bg color index
    pos += 1 // pixel aspect ratio

    var gct: IntArray? = null
    if (hasGct && pos + gctSize * 3 <= bytes.size) {
      gct = readColorTable(bytes, pos, gctSize)
      pos += gctSize * 3
    }

    val scaleRatio = max(logicalW, logicalH).let { maxDim ->
      if (maxDim > maxDimension) maxDimension.toFloat() / maxDim.toFloat() else 1f
    }

    val frames = mutableListOf<GifFrame>()
    var canvasBitmap = Bitmap.createBitmap(logicalW, logicalH, Bitmap.Config.ARGB_8888)
    var previousBitmap: Bitmap? = null
    val canvas = Canvas(canvasBitmap)
    val clearPaint = Paint().apply { xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.CLEAR) }

    var delayMs = 100
    var disposalMethod = 0
    var transparentIndex = -1

    while (pos < bytes.size) {
      val blockId = bytes[pos++].toInt() and 0xFF
      when (blockId) {
        0x3B -> break // Trailer
        0x21 -> { // Extension
          if (pos >= bytes.size) break
          val label = bytes[pos++].toInt() and 0xFF
          if (label == 0xF9 && pos + 5 <= bytes.size) {
            val blockSize = bytes[pos++].toInt() and 0xFF
            if (blockSize == 4 && pos + 4 <= bytes.size) {
              val gcePacked = bytes[pos++].toInt() and 0xFF
              disposalMethod = (gcePacked shr 2) and 0x07
              val hasTrans = (gcePacked and 0x01) != 0
              val delayCs = u16(bytes, pos); pos += 2
              delayMs = if (delayCs <= 1) 100 else delayCs * 10
              val tIdx = bytes[pos++].toInt() and 0xFF
              transparentIndex = if (hasTrans) tIdx else -1
            } else {
              pos += blockSize
            }
            pos = skipSubBlocks(bytes, pos)
          } else {
            pos = skipSubBlocks(bytes, pos)
          }
        }
        0x2C -> { // Image Descriptor
          if (pos + 9 > bytes.size) break
          val ix = u16(bytes, pos); pos += 2
          val iy = u16(bytes, pos); pos += 2
          val iw = u16(bytes, pos); pos += 2
          val ih = u16(bytes, pos); pos += 2
          val imgPacked = bytes[pos++].toInt() and 0xFF
          val hasLct = (imgPacked and 0x80) != 0
          val interlaced = (imgPacked and 0x40) != 0
          val lctSize = 1 shl ((imgPacked and 0x07) + 1)

          val activeTable = if (hasLct && pos + lctSize * 3 <= bytes.size) {
            val t = readColorTable(bytes, pos, lctSize)
            pos += lctSize * 3
            t
          } else {
            gct
          }
          if (pos >= bytes.size) break
          val minCodeSize = bytes[pos++].toInt() and 0xFF
          val lzwData = readSubBlocks(bytes, pos)
          pos = lzwData.second

          if (disposalMethod == 3) {
            previousBitmap = canvasBitmap.copy(Bitmap.Config.ARGB_8888, true)
          }

          if (iw > 0 && ih > 0 && activeTable != null) {
            val indices = decodeLzw(lzwData.first, iw * ih, minCodeSize).pixels
            val pixels = IntArray(iw * ih)
            for (y in 0 until ih) {
              val srcRow = if (!interlaced) y else mapInterlaceRow(y, ih)
              for (x in 0 until iw) {
                val colorIdx = indices[srcRow * iw + x].toInt() and 0xFF
                pixels[y * iw + x] = if (colorIdx == transparentIndex) {
                  Color.TRANSPARENT
                } else if (colorIdx < activeTable.size) {
                  activeTable[colorIdx]
                } else {
                  Color.TRANSPARENT
                }
              }
            }
            val patch = Bitmap.createBitmap(pixels, iw, ih, Bitmap.Config.ARGB_8888)
            canvas.drawBitmap(patch, ix.toFloat(), iy.toFloat(), null)
            patch.recycle()
          }

          val frameBmp = if (scaleRatio < 0.99f) {
            val outW = max(1, (logicalW * scaleRatio).toInt())
            val outH = max(1, (logicalH * scaleRatio).toInt())
            Bitmap.createScaledBitmap(canvasBitmap, outW, outH, true)
          } else {
            canvasBitmap.copy(Bitmap.Config.ARGB_8888, false)
          }
          frames.add(GifFrame(frameBmp, delayMs))

          when (disposalMethod) {
            2 -> {
              canvas.drawRect(ix.toFloat(), iy.toFloat(), (ix + iw).toFloat(), (iy + ih).toFloat(), clearPaint)
            }
            3 -> {
              previousBitmap?.let { prev ->
                canvasBitmap.recycle()
                canvasBitmap = prev
                canvas.setBitmap(canvasBitmap)
                previousBitmap = null
              }
            }
          }
          disposalMethod = 0
          transparentIndex = -1
          delayMs = 100
        }
        else -> break
      }
    }
    canvasBitmap.recycle()
    previousBitmap?.recycle()
    return frames
  }

  data class LzwDecodeResult(
    val pixels: ByteArray,
    val decodedCount: Int,
    val reachedEoiOrFilled: Boolean,
  )

  fun decodeLzw(data: ByteArray, pixelCount: Int, minCodeSize: Int): LzwDecodeResult {
    val out = ByteArray(pixelCount)
    if (minCodeSize !in 2..8 || pixelCount <= 0) {
      return LzwDecodeResult(out, 0, pixelCount == 0)
    }
    val clearCode = 1 shl minCodeSize
    val eoiCode = clearCode + 1
    var availableCode = clearCode + 2
    var oldCode = -1
    var codeSize = minCodeSize + 1
    var codeMask = (1 shl codeSize) - 1

    val prefix = IntArray(4096)
    val suffix = IntArray(4096)
    val stack = IntArray(4097)
    for (i in 0 until clearCode) {
      prefix[i] = 0
      suffix[i] = i
    }

    var bitPos = 0
    val totalBits = data.size * 8
    var outIdx = 0
    var firstChar = 0
    var sawEoi = false

    fun nextCode(): Int {
      if (bitPos + codeSize > totalBits) return -1
      var code = 0
      for (i in 0 until codeSize) {
        val byteIdx = (bitPos + i) shr 3
        val bitIdx = (bitPos + i) and 7
        if (((data[byteIdx].toInt() ushr bitIdx) and 1) != 0) {
          code = code or (1 shl i)
        }
      }
      bitPos += codeSize
      return code and codeMask
    }

    while (outIdx < pixelCount) {
      val code = nextCode()
      if (code < 0) break
      if (code == eoiCode) {
        sawEoi = true
        break
      }
      if (code == clearCode) {
        codeSize = minCodeSize + 1
        codeMask = (1 shl codeSize) - 1
        availableCode = clearCode + 2
        oldCode = -1
        continue
      }
      if (oldCode == -1) {
        if (code >= clearCode) break
        out[outIdx++] = suffix[code].toByte()
        oldCode = code
        firstChar = code
        continue
      }
      val inCode = code
      var top = 0
      var cur = code
      if (cur > availableCode) break
      if (cur == availableCode) {
        stack[top++] = firstChar
        cur = oldCode
      }
      while (cur >= clearCode && top < 4096) {
        stack[top++] = suffix[cur]
        cur = prefix[cur]
      }
      firstChar = suffix[cur] and 0xFF
      stack[top++] = firstChar
      if (availableCode < 4096) {
        prefix[availableCode] = oldCode
        suffix[availableCode] = firstChar
        availableCode++
        if ((availableCode and codeMask) == 0 && availableCode < 4096) {
          codeSize++
          codeMask = (1 shl codeSize) - 1
        }
      }
      oldCode = inCode
      while (top > 0 && outIdx < pixelCount) {
        out[outIdx++] = stack[--top].toByte()
      }
    }
    return LzwDecodeResult(
      pixels = out,
      decodedCount = outIdx,
      reachedEoiOrFilled = sawEoi || outIdx == pixelCount,
    )
  }

  private fun mapInterlaceRow(targetY: Int, height: Int): Int {
    var pass = 0
    var start = 0
    var step = 8
    var srcIdx = 0
    while (pass < 4) {
      var y = start
      while (y < height) {
        if (y == targetY) return srcIdx
        srcIdx++
        y += step
      }
      pass++
      when (pass) {
        1 -> { start = 4; step = 8 }
        2 -> { start = 2; step = 4 }
        3 -> { start = 1; step = 2 }
      }
    }
    return targetY
  }

  internal fun u16(b: ByteArray, pos: Int): Int =
    (b[pos].toInt() and 0xFF) or ((b[pos + 1].toInt() and 0xFF) shl 8)

  private fun readColorTable(b: ByteArray, offset: Int, count: Int): IntArray {
    val out = IntArray(count)
    var p = offset
    for (i in 0 until count) {
      val r = b[p++].toInt() and 0xFF
      val g = b[p++].toInt() and 0xFF
      val bl = b[p++].toInt() and 0xFF
      out[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
    }
    return out
  }

  private fun skipSubBlocks(b: ByteArray, startPos: Int): Int {
    var pos = startPos
    while (pos < b.size) {
      val size = b[pos++].toInt() and 0xFF
      if (size == 0) break
      pos = min(b.size, pos + size)
    }
    return pos
  }

  internal fun readSubBlocks(b: ByteArray, startPos: Int): Pair<ByteArray, Int> {
    val out = ByteArrayOutputStream()
    var pos = startPos
    var sawTerminator = false
    while (pos < b.size) {
      val size = b[pos++].toInt() and 0xFF
      if (size == 0) {
        sawTerminator = true
        break
      }
      val len = min(size, b.size - pos)
      out.write(b, pos, len)
      pos += len
    }
    return out.toByteArray() to (if (sawTerminator) pos else -1)
  }
}

/**
 * Pure-Kotlin structural validator verifying GIF89a container syntax, color tables,
 * Netscape loop block, Graphic Control Extensions, per-frame LZW decodability, and trailer (0x3B).
 */
object GifStructuralValidator {
  fun validate(
    bytes: ByteArray,
    expectedWidth: Int? = null,
    expectedHeight: Int? = null,
    expectedMinFrames: Int = 1,
  ): GifValidationResult {
    if (bytes.size < 14) {
      return GifValidationResult(valid = false, error = "GIF file is truncated (${bytes.size} bytes).")
    }
    val header = String(bytes, 0, 6, Charsets.US_ASCII)
    if (header != "GIF89a" && header != "GIF87a") {
      return GifValidationResult(valid = false, error = "Invalid GIF header: $header")
    }

    var pos = 6
    val logicalW = GifDecoder.u16(bytes, pos); pos += 2
    val logicalH = GifDecoder.u16(bytes, pos); pos += 2
    if (logicalW <= 0 || logicalH <= 0) {
      return GifValidationResult(valid = false, error = "Invalid GIF dimensions: ${logicalW}x${logicalH}")
    }
    if (expectedWidth != null && logicalW != expectedWidth) {
      return GifValidationResult(valid = false, error = "GIF width mismatch: expected $expectedWidth, got $logicalW")
    }
    if (expectedHeight != null && logicalH != expectedHeight) {
      return GifValidationResult(valid = false, error = "GIF height mismatch: expected $expectedHeight, got $logicalH")
    }

    val packed = bytes[pos++].toInt() and 0xFF
    val hasGct = (packed and 0x80) != 0
    val gctSize = 1 shl ((packed and 0x07) + 1)
    pos += 2 // bg index + pixel aspect

    if (hasGct) {
      if (pos + gctSize * 3 > bytes.size) {
        return GifValidationResult(valid = false, error = "Truncated GIF Global Color Table.")
      }
      pos += gctSize * 3
    }

    var frameCount = 0
    var hasNetscapeLoop = false
    var hasTrailer = false

    while (pos < bytes.size) {
      val blockId = bytes[pos++].toInt() and 0xFF
      when (blockId) {
        0x3B -> {
          hasTrailer = true
          break
        }
        0x21 -> {
          if (pos >= bytes.size) {
            return GifValidationResult(valid = false, error = "Truncated extension header.")
          }
          val label = bytes[pos++].toInt() and 0xFF
          if (label == 0xFF) {
            if (pos >= bytes.size) return GifValidationResult(valid = false, error = "Truncated application block.")
            val appSize = bytes[pos++].toInt() and 0xFF
            if (pos + appSize > bytes.size) return GifValidationResult(valid = false, error = "Truncated app extension data.")
            val appName = String(bytes, pos, min(appSize, bytes.size - pos), Charsets.US_ASCII)
            if (appName.startsWith("NETSCAPE2.0")) hasNetscapeLoop = true
            pos += appSize
            val sub = GifDecoder.readSubBlocks(bytes, pos)
            if (sub.second < 0) return GifValidationResult(valid = false, error = "Unterminated application sub-block.")
            pos = sub.second
          } else if (label == 0xF9) {
            if (pos >= bytes.size) return GifValidationResult(valid = false, error = "Truncated GCE block.")
            val size = bytes[pos++].toInt() and 0xFF
            if (size != 4 || pos + 5 > bytes.size) {
              return GifValidationResult(valid = false, error = "Invalid GCE block length: $size")
            }
            pos += 4
            val term = bytes[pos++].toInt() and 0xFF
            if (term != 0) return GifValidationResult(valid = false, error = "Missing GCE terminator.")
          } else {
            val sub = GifDecoder.readSubBlocks(bytes, pos)
            if (sub.second < 0) return GifValidationResult(valid = false, error = "Unterminated extension sub-block.")
            pos = sub.second
          }
        }
        0x2C -> {
          if (pos + 9 > bytes.size) {
            return GifValidationResult(valid = false, error = "Truncated GIF Image Descriptor.")
          }
          val ix = GifDecoder.u16(bytes, pos); pos += 2
          val iy = GifDecoder.u16(bytes, pos); pos += 2
          val iw = GifDecoder.u16(bytes, pos); pos += 2
          val ih = GifDecoder.u16(bytes, pos); pos += 2
          if (iw <= 0 || ih <= 0 || ix + iw > logicalW || iy + ih > logicalH) {
            return GifValidationResult(valid = false, error = "Invalid frame rect (${ix},${iy},${iw}x${ih}).")
          }
          val imgPacked = bytes[pos++].toInt() and 0xFF
          val hasLct = (imgPacked and 0x80) != 0
          val lctSize = 1 shl ((imgPacked and 0x07) + 1)
          if (hasLct) {
            if (pos + lctSize * 3 > bytes.size) {
              return GifValidationResult(valid = false, error = "Truncated Local Color Table on frame $frameCount.")
            }
            pos += lctSize * 3
          } else if (!hasGct) {
            return GifValidationResult(valid = false, error = "Frame $frameCount has neither LCT nor GCT.")
          }
          if (pos >= bytes.size) return GifValidationResult(valid = false, error = "Missing LZW minCodeSize on frame $frameCount.")
          val minCodeSize = bytes[pos++].toInt() and 0xFF
          if (minCodeSize !in 2..8) {
            return GifValidationResult(valid = false, error = "Invalid LZW minCodeSize $minCodeSize on frame $frameCount.")
          }
          val lzw = GifDecoder.readSubBlocks(bytes, pos)
          if (lzw.second < 0) {
            return GifValidationResult(valid = false, error = "Unterminated LZW data sub-blocks on frame $frameCount.")
          }
          pos = lzw.second

          val decoded = GifDecoder.decodeLzw(lzw.first, iw * ih, minCodeSize)
          if (decoded.decodedCount != iw * ih) {
            return GifValidationResult(
              valid = false,
              frameCount = frameCount,
              width = logicalW,
              height = logicalH,
              error = "LZW pixel count mismatch on frame $frameCount: decoded ${decoded.decodedCount}, expected ${iw * ih}."
            )
          }
          frameCount++
        }
        else -> {
          return GifValidationResult(
            valid = false,
            frameCount = frameCount,
            width = logicalW,
            height = logicalH,
            error = "Unexpected GIF block marker 0x${blockId.toString(16)} at offset ${pos - 1}."
          )
        }
      }
    }

    if (!hasTrailer) {
      return GifValidationResult(
        valid = false,
        frameCount = frameCount,
        width = logicalW,
        height = logicalH,
        error = "Missing GIF 0x3B trailer.",
      )
    }
    if (frameCount < expectedMinFrames) {
      return GifValidationResult(
        valid = false,
        frameCount = frameCount,
        width = logicalW,
        height = logicalH,
        error = "Expected at least $expectedMinFrames GIF frames, found $frameCount.",
      )
    }

    return GifValidationResult(
      valid = true,
      frameCount = frameCount,
      width = logicalW,
      height = logicalH,
      hasNetscapeLoop = hasNetscapeLoop,
      hasTrailer = true,
    )
  }
}

/**
 * Pure-Kotlin GIF89a Encoder with Median-Cut quantization, optional Floyd-Steinberg dithering,
 * transparency support, NETSCAPE2.0 looping, LZW compression, and reused per-frame scratch buffers.
 */
class GifEncoder(
  private val output: OutputStream,
  private val width: Int,
  private val height: Int,
  private val loopCount: Int = 0, // 0 = infinite, -1 = once, >0 = N loops
  private val maxColors: Int = 256,
  private val transparentBackground: Boolean = false,
  private val dither: Boolean = true,
) {
  private var headerWritten = false

  // Reused scratch buffers across all frames to minimize GC pressure on 2GB RAM tablets
  private val framePixels = IntArray(width * height)
  private val indexedPixels = ByteArray(width * height)
  private val rgbLookupCache = IntArray(32768)
  private val paletteR = IntArray(256)
  private val paletteG = IntArray(256)
  private val paletteB = IntArray(256)
  private val errR = IntArray(width + 2)
  private val errG = IntArray(width + 2)
  private val errB = IntArray(width + 2)
  private val nextErrR = IntArray(width + 2)
  private val nextErrG = IntArray(width + 2)
  private val nextErrB = IntArray(width + 2)
  private val lzwHashKeys = IntArray(5003)
  private val lzwHashVals = IntArray(5003)
  private val lzwSubBlock = ByteArray(256)

  fun addFrame(bitmap: Bitmap, delayMs: Int) {
    val scaled = if (bitmap.width == width && bitmap.height == height) {
      bitmap
    } else {
      Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    scaled.getPixels(framePixels, 0, width, 0, 0, width, height)
    if (scaled !== bitmap) scaled.recycle()

    encodeRawPixelsFrame(framePixels, delayMs)
  }

  /**
   * Pure-Kotlin ARGB pixel array entry point (also enables JVM unit testing without Bitmap allocations).
   */
  fun addArgbFrame(argbPixels: IntArray, delayMs: Int) {
    require(argbPixels.size >= width * height) { "Pixel buffer smaller than ${width}x$height" }
    System.arraycopy(argbPixels, 0, framePixels, 0, width * height)
    encodeRawPixelsFrame(framePixels, delayMs)
  }

  private fun encodeRawPixelsFrame(pixels: IntArray, delayMs: Int) {
    val paletteSize = maxColors.coerceIn(16, 256)
    val usableColors = if (transparentBackground) paletteSize - 1 else paletteSize
    val paletteColors = buildMedianCutPalette(pixels, usableColors)

    var tableBits = 1
    while ((1 shl tableBits) < paletteSize && tableBits < 8) tableBits++
    val tableSize = 1 shl tableBits
    val colorTable = IntArray(tableSize)
    val transIdx = if (transparentBackground) tableSize - 1 else -1

    for (i in paletteColors.indices) {
      if (i < tableSize) colorTable[i] = paletteColors[i]
    }

    if (!headerWritten) {
      writeHeader(tableBits, colorTable, bgIndex = if (transIdx >= 0) transIdx else 0)
      headerWritten = true
    }

    // Graphic Control Extension (10ms units)
    val delayCs = max(2, (delayMs + 5) / 10)
    output.write(0x21)
    output.write(0xF9)
    output.write(0x04)
    val disposal = if (transparentBackground) 2 else 1
    val packedGce = (disposal shl 2) or (if (transparentBackground) 1 else 0)
    output.write(packedGce)
    writeShort(delayCs)
    output.write(if (transIdx >= 0) transIdx else 0)
    output.write(0x00)

    // Image Descriptor
    output.write(0x2C)
    writeShort(0)
    writeShort(0)
    writeShort(width)
    writeShort(height)
    output.write(0x80 or (tableBits - 1)) // Local Color Table

    for (c in colorTable) {
      output.write((c ushr 16) and 0xFF)
      output.write((c ushr 8) and 0xFF)
      output.write(c and 0xFF)
    }

    val indexed = mapPixelsToIndices(pixels, colorTable, paletteColors.size, transIdx)
    val minCodeSize = max(2, tableBits)
    output.write(minCodeSize)
    encodeLzw(indexed, minCodeSize)
    output.write(0x00) // Sub-block terminator
  }

  fun finish() {
    if (!headerWritten) {
      writeHeader(1, IntArray(2), bgIndex = 0)
    }
    output.write(0x3B) // GIF Trailer
    output.flush()
  }

  private fun writeHeader(tableBits: Int, globalTable: IntArray, bgIndex: Int) {
    output.write("GIF89a".toByteArray(Charsets.US_ASCII))
    writeShort(width)
    writeShort(height)
    output.write(0x80 or 0x70 or (tableBits - 1))
    output.write(bgIndex and 0xFF)
    output.write(0x00)
    for (c in globalTable) {
      output.write((c ushr 16) and 0xFF)
      output.write((c ushr 8) and 0xFF)
      output.write(c and 0xFF)
    }
    if (loopCount >= 0) {
      output.write(0x21)
      output.write(0xFF)
      output.write(0x0B)
      output.write("NETSCAPE2.0".toByteArray(Charsets.US_ASCII))
      output.write(0x03)
      output.write(0x01)
      writeShort(loopCount)
      output.write(0x00)
    }
  }

  private fun writeShort(v: Int) {
    output.write(v and 0xFF)
    output.write((v shr 8) and 0xFF)
  }

  private fun buildMedianCutPalette(pixels: IntArray, targetCount: Int): IntArray {
    val stride = max(1, pixels.size / 16384)
    val sampled = ArrayList<Int>(min(16384, pixels.size))
    var i = 0
    while (i < pixels.size) {
      val p = pixels[i]
      if (!transparentBackground || ((p ushr 24) and 0xFF) >= 64) {
        sampled.add(p)
      }
      i += stride
    }
    if (sampled.isEmpty()) return intArrayOf(0xFF000000.toInt())

    class Box(val list: MutableList<Int>) {
      var rMin = 255; var rMax = 0
      var gMin = 255; var gMax = 0
      var bMin = 255; var bMax = 0
      init {
        for (c in list) {
          val r = (c ushr 16) and 0xFF
          val g = (c ushr 8) and 0xFF
          val b = c and 0xFF
          if (r < rMin) rMin = r; if (r > rMax) rMax = r
          if (g < gMin) gMin = g; if (g > gMax) gMax = g
          if (b < bMin) bMin = b; if (b > bMax) bMax = b
        }
      }
      fun longestSpan(): Int = max(rMax - rMin, max(gMax - gMin, bMax - bMin))
      fun average(): Int {
        var rSum = 0L; var gSum = 0L; var bSum = 0L
        for (c in list) {
          rSum += (c ushr 16) and 0xFF
          gSum += (c ushr 8) and 0xFF
          bSum += c and 0xFF
        }
        val n = max(1, list.size)
        val r = (rSum / n).toInt() and 0xFF
        val g = (gSum / n).toInt() and 0xFF
        val b = (bSum / n).toInt() and 0xFF
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
      }
    }

    val boxes = mutableListOf(Box(sampled))
    while (boxes.size < targetCount) {
      val best = boxes.filter { it.list.size > 1 }.maxByOrNull { it.longestSpan() } ?: break
      if (best.longestSpan() == 0) break
      boxes.remove(best)
      val rSpan = best.rMax - best.rMin
      val gSpan = best.gMax - best.gMin
      val bSpan = best.bMax - best.bMin
      best.list.sortBy { c ->
        when {
          rSpan >= gSpan && rSpan >= bSpan -> (c ushr 16) and 0xFF
          gSpan >= bSpan -> (c ushr 8) and 0xFF
          else -> c and 0xFF
        }
      }
      val mid = best.list.size / 2
      boxes.add(Box(best.list.subList(0, mid).toMutableList()))
      boxes.add(Box(best.list.subList(mid, best.list.size).toMutableList()))
    }
    return boxes.map { it.average() }.toIntArray()
  }

  private fun mapPixelsToIndices(
    pixels: IntArray,
    table: IntArray,
    activeCount: Int,
    transIdx: Int,
  ): ByteArray {
    for (i in 0 until activeCount) {
      val c = table[i]
      paletteR[i] = (c ushr 16) and 0xFF
      paletteG[i] = (c ushr 8) and 0xFF
      paletteB[i] = c and 0xFF
    }
    rgbLookupCache.fill(-1)

    fun nearestIndex(r: Int, g: Int, b: Int): Int {
      val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
      val cached = rgbLookupCache[key]
      if (cached >= 0) return cached
      var bestIdx = 0
      var bestDist = Int.MAX_VALUE
      for (i in 0 until activeCount) {
        val dr = r - paletteR[i]
        val dg = g - paletteG[i]
        val db = b - paletteB[i]
        val d = dr * dr + dg * dg + db * db
        if (d < bestDist) {
          bestDist = d
          bestIdx = i
          if (d == 0) break
        }
      }
      rgbLookupCache[key] = bestIdx
      return bestIdx
    }

    if (!dither) {
      for (i in pixels.indices) {
        val p = pixels[i]
        if (transIdx >= 0 && ((p ushr 24) and 0xFF) < 64) {
          indexedPixels[i] = transIdx.toByte()
        } else {
          indexedPixels[i] = nearestIndex((p ushr 16) and 0xFF, (p ushr 8) and 0xFF, p and 0xFF).toByte()
        }
      }
      return indexedPixels
    }

    errR.fill(0); errG.fill(0); errB.fill(0)
    for (y in 0 until height) {
      nextErrR.fill(0); nextErrG.fill(0); nextErrB.fill(0)
      for (x in 0 until width) {
        val idx = y * width + x
        val p = pixels[idx]
        if (transIdx >= 0 && ((p ushr 24) and 0xFF) < 64) {
          indexedPixels[idx] = transIdx.toByte()
          continue
        }
        val r = (((p ushr 16) and 0xFF) + (errR[x + 1] shr 4)).coerceIn(0, 255)
        val g = (((p ushr 8) and 0xFF) + (errG[x + 1] shr 4)).coerceIn(0, 255)
        val b = ((p and 0xFF) + (errB[x + 1] shr 4)).coerceIn(0, 255)
        val ci = nearestIndex(r, g, b)
        indexedPixels[idx] = ci.toByte()

        val qr = r - paletteR[ci]
        val qg = g - paletteG[ci]
        val qb = b - paletteB[ci]
        if (abs(qr) + abs(qg) + abs(qb) > 4) {
          errR[x + 2] += qr * 7; errG[x + 2] += qg * 7; errB[x + 2] += qb * 7
          nextErrR[x] += qr * 3; nextErrG[x] += qg * 3; nextErrB[x] += qb * 3
          nextErrR[x + 1] += qr * 5; nextErrG[x + 1] += qg * 5; nextErrB[x + 1] += qb * 5
          nextErrR[x + 2] += qr; nextErrG[x + 2] += qg; nextErrB[x + 2] += qb
        }
      }
      System.arraycopy(nextErrR, 0, errR, 0, width + 2)
      System.arraycopy(nextErrG, 0, errG, 0, width + 2)
      System.arraycopy(nextErrB, 0, errB, 0, width + 2)
    }
    return indexedPixels
  }

  private fun encodeLzw(pixels: ByteArray, minCodeSize: Int) {
    val clearCode = 1 shl minCodeSize
    val eoiCode = clearCode + 1
    var codeSize = minCodeSize + 1
    var nextCode = eoiCode + 1
    var maxCode = 1 shl codeSize

    val hashSize = lzwHashKeys.size
    lzwHashKeys.fill(-1)

    var subLen = 0
    var bitBuffer = 0
    var bitCount = 0

    fun flushBits(force: Boolean) {
      while (bitCount >= 8 || (force && bitCount > 0)) {
        lzwSubBlock[subLen++] = (bitBuffer and 0xFF).toByte()
        bitBuffer = bitBuffer ushr 8
        bitCount = max(0, bitCount - 8)
        if (subLen == 255) {
          output.write(255)
          output.write(lzwSubBlock, 0, 255)
          subLen = 0
        }
      }
      if (force && subLen > 0) {
        output.write(subLen)
        output.write(lzwSubBlock, 0, subLen)
        subLen = 0
      }
    }

    fun writeCode(code: Int) {
      bitBuffer = bitBuffer or (code shl bitCount)
      bitCount += codeSize
      flushBits(false)
    }

    writeCode(clearCode)
    if (pixels.isEmpty()) {
      writeCode(eoiCode)
      flushBits(true)
      return
    }

    var prefix = pixels[0].toInt() and 0xFF
    for (i in 1 until pixels.size) {
      val suffix = pixels[i].toInt() and 0xFF
      val key = (prefix shl 8) or suffix
      var hIdx = ((suffix shl 4) xor prefix) % hashSize
      if (hIdx < 0) hIdx += hashSize
      val step = if (hIdx == 0) 1 else hashSize - hIdx

      var found = false
      while (lzwHashKeys[hIdx] != -1) {
        if (lzwHashKeys[hIdx] == key) {
          prefix = lzwHashVals[hIdx]
          found = true
          break
        }
        hIdx -= step
        if (hIdx < 0) hIdx += hashSize
      }

      if (!found) {
        writeCode(prefix)
        if (nextCode < 4096) {
          lzwHashKeys[hIdx] = key
          lzwHashVals[hIdx] = nextCode++
          if (nextCode > maxCode && codeSize < 12) {
            codeSize++
            maxCode = 1 shl codeSize
          }
        } else {
          writeCode(clearCode)
          lzwHashKeys.fill(-1)
          codeSize = minCodeSize + 1
          maxCode = 1 shl codeSize
          nextCode = eoiCode + 1
        }
        prefix = suffix
      }
    }

    writeCode(prefix)
    writeCode(eoiCode)
    flushBits(true)
  }
}
