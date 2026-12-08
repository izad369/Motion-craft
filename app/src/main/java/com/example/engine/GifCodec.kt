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

/**
 * Pure-Kotlin GIF89a Decoder & Encoder (zero external native dependencies, API 24+).
 */
object GifDecoder {

  fun decode(input: InputStream): List<GifFrame> {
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

    val frames = mutableListOf<GifFrame>()
    var canvasBitmap = Bitmap.createBitmap(logicalW, logicalH, Bitmap.Config.ARGB_8888)
    var previousBitmap: Bitmap? = null
    val canvas = Canvas(canvasBitmap)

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
            // Skip sub-block terminator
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
            val indices = decodeLzw(lzwData.first, iw * ih, minCodeSize)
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

          frames.add(GifFrame(canvasBitmap.copy(Bitmap.Config.ARGB_8888, false), delayMs))

          // Apply disposal for next frame
          when (disposalMethod) {
            2 -> {
              val clearPaint = Paint().apply { xfermode = android.graphics.PorterDuffXfermode(PorterDuff.Mode.CLEAR) }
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

  private fun mapInterlaceRow(targetY: Int, height: Int): Int {
    // Reconstruct pass row order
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

  private fun u16(b: ByteArray, pos: Int): Int =
    (b[pos].toInt() and 0xFF) or ((b[pos + 1].toInt() and 0xFF) shl 8)

  private fun readColorTable(b: ByteArray, offset: Int, count: Int): IntArray {
    val out = IntArray(count)
    var p = offset
    for (i in 0 until count) {
      val r = b[p++].toInt() and 0xFF
      val g = b[p++].toInt() and 0xFF
      val bl = b[p++].toInt() and 0xFF
      out[i] = Color.rgb(r, g, bl)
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

  private fun readSubBlocks(b: ByteArray, startPos: Int): Pair<ByteArray, Int> {
    val out = ByteArrayOutputStream()
    var pos = startPos
    while (pos < b.size) {
      val size = b[pos++].toInt() and 0xFF
      if (size == 0) break
      val len = min(size, b.size - pos)
      out.write(b, pos, len)
      pos += len
    }
    return out.toByteArray() to pos
  }

  private fun decodeLzw(data: ByteArray, pixelCount: Int, minCodeSize: Int): ByteArray {
    val out = ByteArray(pixelCount)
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

    fun nextCode(): Int {
      if (bitPos + codeSize > totalBits) return eoiCode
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
      if (code == eoiCode) break
      if (code == clearCode) {
        codeSize = minCodeSize + 1
        codeMask = (1 shl codeSize) - 1
        availableCode = clearCode + 2
        oldCode = -1
        continue
      }
      if (oldCode == -1) {
        out[outIdx++] = suffix[code].toByte()
        oldCode = code
        firstChar = code
        continue
      }
      val inCode = code
      var top = 0
      var cur = code
      if (cur >= availableCode) {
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
    return out
  }
}

/**
 * Pure-Kotlin GIF89a Encoder with Median-Cut quantization, optional Floyd-Steinberg dithering,
 * transparency support, NETSCAPE2.0 looping, and LZW compression.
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

  fun addFrame(bitmap: Bitmap, delayMs: Int) {
    val scaled = if (bitmap.width == width && bitmap.height == height) {
      bitmap
    } else {
      Bitmap.createScaledBitmap(bitmap, width, height, true)
    }

    val pixels = IntArray(width * height)
    scaled.getPixels(pixels, 0, width, 0, 0, width, height)
    if (scaled !== bitmap) scaled.recycle()

    val paletteSize = maxColors.coerceIn(16, 256)
    val usableColors = if (transparentBackground) paletteSize - 1 else paletteSize
    val paletteColors = buildMedianCutPalette(pixels, usableColors)

    // Pad palette to power of 2 (at least 2, max 256)
    var tableBits = 1
    while ((1 shl tableBits) < paletteSize && tableBits < 8) tableBits++
    val tableSize = 1 shl tableBits
    val colorTable = IntArray(tableSize)
    val transIdx = if (transparentBackground) tableSize - 1 else -1

    for (i in paletteColors.indices) {
      if (i < tableSize) colorTable[i] = paletteColors[i]
    }

    if (!headerWritten) {
      writeHeader(tableBits, colorTable)
      headerWritten = true
    }

    // Graphic Control Extension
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
      output.write(Color.red(c))
      output.write(Color.green(c))
      output.write(Color.blue(c))
    }

    val indexed = mapPixelsToIndices(pixels, colorTable, paletteColors.size, transIdx)
    val minCodeSize = max(2, tableBits)
    output.write(minCodeSize)
    encodeLzw(indexed, minCodeSize)
    output.write(0x00) // Block terminator
  }

  fun finish() {
    if (!headerWritten) {
      writeHeader(1, IntArray(2))
    }
    output.write(0x3B) // GIF Trailer
    output.flush()
  }

  private fun writeHeader(tableBits: Int, globalTable: IntArray) {
    output.write("GIF89a".toByteArray(Charsets.US_ASCII))
    writeShort(width)
    writeShort(height)
    output.write(0x80 or 0x70 or (tableBits - 1))
    output.write(0x00)
    output.write(0x00)
    for (c in globalTable) {
      output.write(Color.red(c))
      output.write(Color.green(c))
      output.write(Color.blue(c))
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
    // Subsample large frames to <= 16k opaque pixels for fast, high-quality palette extraction
    val stride = max(1, pixels.size / 16384)
    val sampled = ArrayList<Int>(min(16384, pixels.size))
    var i = 0
    while (i < pixels.size) {
      val p = pixels[i]
      if (!transparentBackground || Color.alpha(p) >= 64) {
        sampled.add(p)
      }
      i += stride
    }
    if (sampled.isEmpty()) return intArrayOf(Color.BLACK)

    class Box(val list: MutableList<Int>) {
      var rMin = 255; var rMax = 0
      var gMin = 255; var gMax = 0
      var bMin = 255; var bMax = 0
      init {
        for (c in list) {
          val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
          if (r < rMin) rMin = r; if (r > rMax) rMax = r
          if (g < gMin) gMin = g; if (g > gMax) gMax = g
          if (b < bMin) bMin = b; if (b > bMax) bMax = b
        }
      }
      fun longestSpan(): Int = max(rMax - rMin, max(gMax - gMin, bMax - bMin))
      fun average(): Int {
        var rSum = 0L; var gSum = 0L; var bSum = 0L
        for (c in list) {
          rSum += Color.red(c); gSum += Color.green(c); bSum += Color.blue(c)
        }
        val n = max(1, list.size)
        return Color.rgb((rSum / n).toInt(), (gSum / n).toInt(), (bSum / n).toInt())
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
          rSpan >= gSpan && rSpan >= bSpan -> Color.red(c)
          gSpan >= bSpan -> Color.green(c)
          else -> Color.blue(c)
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
    val out = ByteArray(pixels.size)
    val paletteR = IntArray(activeCount) { Color.red(table[it]) }
    val paletteG = IntArray(activeCount) { Color.green(table[it]) }
    val paletteB = IntArray(activeCount) { Color.blue(table[it]) }

    // 15-bit RGB lookup cache for blazingly fast pixel mapping
    val cache = IntArray(32768) { -1 }

    fun nearestIndex(r: Int, g: Int, b: Int): Int {
      val key = ((r shr 3) shl 10) or ((g shr 3) shl 5) or (b shr 3)
      val cached = cache[key]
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
      cache[key] = bestIdx
      return bestIdx
    }

    if (!dither) {
      for (i in pixels.indices) {
        val p = pixels[i]
        if (transIdx >= 0 && Color.alpha(p) < 64) {
          out[i] = transIdx.toByte()
        } else {
          out[i] = nearestIndex(Color.red(p), Color.green(p), Color.blue(p)).toByte()
        }
      }
      return out
    }

    val errR = IntArray(width + 2)
    val errG = IntArray(width + 2)
    val errB = IntArray(width + 2)
    var nextErrR = IntArray(width + 2)
    var nextErrG = IntArray(width + 2)
    var nextErrB = IntArray(width + 2)

    for (y in 0 until height) {
      nextErrR.fill(0); nextErrG.fill(0); nextErrB.fill(0)
      for (x in 0 until width) {
        val idx = y * width + x
        val p = pixels[idx]
        if (transIdx >= 0 && Color.alpha(p) < 64) {
          out[idx] = transIdx.toByte()
          continue
        }
        val r = (Color.red(p) + (errR[x + 1] shr 4)).coerceIn(0, 255)
        val g = (Color.green(p) + (errG[x + 1] shr 4)).coerceIn(0, 255)
        val b = (Color.blue(p) + (errB[x + 1] shr 4)).coerceIn(0, 255)
        val ci = nearestIndex(r, g, b)
        out[idx] = ci.toByte()

        val qr = r - paletteR[ci]
        val qg = g - paletteG[ci]
        val qb = b - paletteB[ci]
        // Clamp diffusion slightly to avoid bleed artifacts on flat regions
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
    return out
  }

  private fun encodeLzw(pixels: ByteArray, minCodeSize: Int) {
    val clearCode = 1 shl minCodeSize
    val eoiCode = clearCode + 1
    var codeSize = minCodeSize + 1
    var nextCode = eoiCode + 1
    var maxCode = 1 shl codeSize

    val hashSize = 5003
    val hashKeys = IntArray(hashSize) { -1 }
    val hashVals = IntArray(hashSize)

    val subBlock = ByteArray(256)
    var subLen = 0
    var bitBuffer = 0
    var bitCount = 0

    fun flushBits(force: Boolean) {
      while (bitCount >= 8 || (force && bitCount > 0)) {
        subBlock[subLen++] = (bitBuffer and 0xFF).toByte()
        bitBuffer = bitBuffer ushr 8
        bitCount = max(0, bitCount - 8)
        if (subLen == 255) {
          output.write(255)
          output.write(subBlock, 0, 255)
          subLen = 0
        }
      }
      if (force && subLen > 0) {
        output.write(subLen)
        output.write(subBlock, 0, subLen)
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
      while (hashKeys[hIdx] != -1) {
        if (hashKeys[hIdx] == key) {
          prefix = hashVals[hIdx]
          found = true
          break
        }
        hIdx -= step
        if (hIdx < 0) hIdx += hashSize
      }

      if (!found) {
        writeCode(prefix)
        if (nextCode < 4096) {
          hashKeys[hIdx] = key
          hashVals[hIdx] = nextCode++
          if (nextCode > maxCode && codeSize < 12) {
            codeSize++
            maxCode = 1 shl codeSize
          }
        } else {
          writeCode(clearCode)
          hashKeys.fill(-1)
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
