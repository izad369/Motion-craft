package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.net.Uri
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import androidx.core.content.FileProvider
import com.example.model.BackgroundType
import com.example.model.SceneProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.coroutineContext
import kotlin.math.max
import kotlin.math.roundToInt

data class Mp4ExportConfig(
  val width: Int,
  val height: Int,
  val fps: Int = 30,
  val startMs: Long = 0L,
  val endMs: Long = 5000L,
  val bitrateBps: Int = 6_000_000,
)

data class GifExportConfig(
  val width: Int,
  val height: Int,
  val fps: Int = 15,
  val startMs: Long = 0L,
  val endMs: Long = 5000L,
  val loopCount: Int = 0, // 0 = infinite, -1 = once
  val maxColors: Int = 128,
  val dither: Boolean = true,
)

data class ExportResult(
  val file: File,
  val shareUri: Uri,
  val mediaStoreUri: Uri?,
  val displayLocation: String,
  val sizeBytes: Long,
  val frameCount: Int,
)

class MediaExporter(
  private val context: Context,
  private val renderer: SceneRenderer,
) {

  fun estimateResourceWarning(width: Int, height: Int, fps: Int, durationMs: Long, isGif: Boolean): String? {
    val frames = max(1, ((durationMs / 1000.0) * fps).roundToInt())
    val pixels = width.toLong() * height.toLong()
    return when {
      isGif && frames > 240 ->
        "High frame count ($frames frames). GIF encoding may take a moment and produce a large file."
      isGif && pixels > 900_000L ->
        "Large GIF dimensions (${width}x${height}). Consider 480px–720px for fast sharing and smaller file size."
      !isGif && pixels > 2_100_000L && frames > 600 ->
        "Long high-resolution export ($frames frames at ${width}x${height}). Keep tablet awake during export."
      else -> null
    }
  }

  suspend fun exportMp4(
    project: SceneProject,
    projectDir: File,
    config: Mp4ExportConfig,
    onProgress: (Float, String) -> Unit,
  ): ExportResult = withContext(Dispatchers.Default) {
    val exportW = ensureEven(config.width.coerceIn(128, 1920))
    val exportH = ensureEven(config.height.coerceIn(128, 1920))
    val fps = config.fps.coerceIn(12, 60)
    val startMs = config.startMs.coerceIn(0L, project.durationMs)
    val endMs = config.endMs.coerceIn(startMs + 200L, max(startMs + 200L, project.durationMs))
    val totalFrames = max(2, (((endMs - startMs) / 1000.0) * fps).roundToInt())

    val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
    val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "animation" }
    val outFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")

    onProgress(0.02f, "Initializing H.264 video encoder...")

    val surfaceSuccess = runCatching {
      encodeMp4ViaEglSurface(
        project = project,
        projectDir = projectDir,
        outFile = outFile,
        width = exportW,
        height = exportH,
        fps = fps,
        bitrate = config.bitrateBps,
        startMs = startMs,
        endMs = endMs,
        totalFrames = totalFrames,
        onProgress = onProgress,
      )
    }.isSuccess

    if (!surfaceSuccess || !outFile.exists() || outFile.length() < 512L) {
      outFile.delete()
      onProgress(0.05f, "Switching to software YUV420 encoder...")
      encodeMp4ViaYuvBuffers(
        project = project,
        projectDir = projectDir,
        outFile = outFile,
        width = exportW,
        height = exportH,
        fps = fps,
        bitrate = config.bitrateBps,
        startMs = startMs,
        endMs = endMs,
        totalFrames = totalFrames,
        onProgress = onProgress,
      )
    }

    if (!outFile.exists() || outFile.length() < 512L) {
      throw IllegalStateException("MP4 verification failed: generated video file is empty.")
    }

    onProgress(0.96f, "Saving video to Movies/MotionCraft...")
    val mediaUri = saveToMediaStoreVideo(outFile, outFile.name)
    val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)

    onProgress(1f, "MP4 export complete")
    ExportResult(
      file = outFile,
      shareUri = shareUri,
      mediaStoreUri = mediaUri,
      displayLocation = if (mediaUri != null) "Movies/MotionCraft/${outFile.name}" else outFile.absolutePath,
      sizeBytes = outFile.length(),
      frameCount = totalFrames,
    )
  }

  suspend fun exportGif(
    project: SceneProject,
    projectDir: File,
    config: GifExportConfig,
    onProgress: (Float, String) -> Unit,
  ): ExportResult = withContext(Dispatchers.Default) {
    val exportW = config.width.coerceIn(64, 1440)
    val exportH = config.height.coerceIn(64, 1440)
    val fps = config.fps.coerceIn(4, 30)
    val startMs = config.startMs.coerceIn(0L, project.durationMs)
    val endMs = config.endMs.coerceIn(startMs + 200L, max(startMs + 200L, project.durationMs))
    val totalFrames = max(2, (((endMs - startMs) / 1000.0) * fps).roundToInt())
    val frameDelayMs = max(20, (1000f / fps).roundToInt())

    val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
    val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "animation" }
    val outFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.gif")

    val isTransparent = project.background.type == BackgroundType.TRANSPARENT
    val reusableBitmap = Bitmap.createBitmap(exportW, exportH, Bitmap.Config.ARGB_8888)

    try {
      BufferedOutputStream(FileOutputStream(outFile), 64 * 1024).use { bos ->
        val encoder = GifEncoder(
          output = bos,
          width = exportW,
          height = exportH,
          loopCount = config.loopCount,
          maxColors = config.maxColors,
          transparentBackground = isTransparent,
          dither = config.dither,
        )

        for (i in 0 until totalFrames) {
          coroutineContext.ensureActive()
          val progress = i.toFloat() / totalFrames.toFloat()
          onProgress(progress * 0.92f, "Encoding GIF frame ${i + 1} / $totalFrames")
          val t = startMs + ((endMs - startMs) * i) / max(1, totalFrames - 1)
          renderer.renderToBitmap(
            project = project,
            projectDir = projectDir,
            timeMs = t,
            outWidth = exportW,
            outHeight = exportH,
            drawTransparentCheckerboard = false,
            opaqueFallbackForTransparent = null,
            targetBitmap = reusableBitmap,
          )
          encoder.addFrame(reusableBitmap, frameDelayMs)
        }
        encoder.finish()
      }
    } finally {
      reusableBitmap.recycle()
    }

    // Verify GIF89a header
    val headerValid = runCatching {
      FileInputStream(outFile).use { fis ->
        val buf = ByteArray(6)
        fis.read(buf) == 6 && String(buf, Charsets.US_ASCII) == "GIF89a"
      }
    }.getOrDefault(false)

    if (!headerValid || outFile.length() < 64L) {
      throw IllegalStateException("GIF verification failed: invalid GIF89a output.")
    }

    onProgress(0.96f, "Saving GIF to Pictures/MotionCraft...")
    val mediaUri = saveToMediaStoreGif(outFile, outFile.name)
    val shareUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)

    onProgress(1f, "GIF export complete")
    ExportResult(
      file = outFile,
      shareUri = shareUri,
      mediaStoreUri = mediaUri,
      displayLocation = if (mediaUri != null) "Pictures/MotionCraft/${outFile.name}" else outFile.absolutePath,
      sizeBytes = outFile.length(),
      frameCount = totalFrames,
    )
  }

  private suspend fun encodeMp4ViaEglSurface(
    project: SceneProject,
    projectDir: File,
    outFile: File,
    width: Int,
    height: Int,
    fps: Int,
    bitrate: Int,
    startMs: Long,
    endMs: Long,
    totalFrames: Int,
    onProgress: (Float, String) -> Unit,
  ) {
    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
      setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
      setInteger(MediaFormat.KEY_FRAME_RATE, fps)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }

    val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    var inputSurface: Surface? = null
    var eglHelper: EglBitmapBlitter? = null
    var muxer: MediaMuxer? = null
    var trackIndex = -1
    var muxerStarted = false
    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

    try {
      encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      inputSurface = encoder.createInputSurface()
      eglHelper = EglBitmapBlitter(inputSurface, width, height)
      encoder.start()
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

      val bufferInfo = MediaCodec.BufferInfo()

      fun drainEncoder(endOfStream: Boolean) {
        if (endOfStream) encoder.signalEndOfInputStream()
        while (true) {
          val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
          if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (!endOfStream) break
          } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (muxerStarted) throw IllegalStateException("Format changed twice")
            trackIndex = muxer!!.addTrack(encoder.outputFormat)
            muxer.start()
            muxerStarted = true
          } else if (outIdx >= 0) {
            val encoded = encoder.getOutputBuffer(outIdx)
              ?: throw IllegalStateException("Null encoder output buffer")
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) {
              bufferInfo.size = 0
            }
            if (bufferInfo.size != 0 && muxerStarted) {
              encoded.position(bufferInfo.offset)
              encoded.limit(bufferInfo.offset + bufferInfo.size)
              muxer!!.writeSampleData(trackIndex, encoded, bufferInfo)
            }
            encoder.releaseOutputBuffer(outIdx, false)
            if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
          }
        }
      }

      for (i in 0 until totalFrames) {
        coroutineContext.ensureActive()
        onProgress((i.toFloat() / totalFrames.toFloat()) * 0.92f, "Rendering MP4 frame ${i + 1} / $totalFrames")
        val sceneTimeMs = startMs + ((endMs - startMs) * i) / max(1, totalFrames - 1)
        renderer.renderToBitmap(
          project = project,
          projectDir = projectDir,
          timeMs = sceneTimeMs,
          outWidth = width,
          outHeight = height,
          drawTransparentCheckerboard = false,
          opaqueFallbackForTransparent = Color.BLACK,
          targetBitmap = frameBitmap,
        )
        val ptsNanos = (i.toLong() * 1_000_000_000L) / fps.toLong()
        eglHelper.drawBitmapAndSwap(frameBitmap, ptsNanos)
        drainEncoder(false)
      }
      drainEncoder(true)
    } catch (e: CancellationException) {
      throw e
    } finally {
      frameBitmap.recycle()
      runCatching { eglHelper?.release() }
      runCatching { inputSurface?.release() }
      runCatching { encoder.stop() }
      runCatching { encoder.release() }
      runCatching { if (muxerStarted) muxer?.stop() }
      runCatching { muxer?.release() }
    }
  }

  private suspend fun encodeMp4ViaYuvBuffers(
    project: SceneProject,
    projectDir: File,
    outFile: File,
    width: Int,
    height: Int,
    fps: Int,
    bitrate: Int,
    startMs: Long,
    endMs: Long,
    totalFrames: Int,
    onProgress: (Float, String) -> Unit,
  ) {
    val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
      setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
      setInteger(MediaFormat.KEY_FRAME_RATE, fps)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
    }

    val encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    var muxer: MediaMuxer? = null
    var trackIndex = -1
    var muxerStarted = false
    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val argb = IntArray(width * height)

    try {
      encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      encoder.start()
      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val info = MediaCodec.BufferInfo()

      var inputDone = false
      var outputDone = false
      var frameIdx = 0

      while (!outputDone) {
        coroutineContext.ensureActive()
        if (!inputDone) {
          val inIdx = encoder.dequeueInputBuffer(10_000L)
          if (inIdx >= 0) {
            if (frameIdx >= totalFrames) {
              val ptsUs = (frameIdx.toLong() * 1_000_000L) / fps.toLong()
              encoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              inputDone = true
            } else {
              onProgress((frameIdx.toFloat() / totalFrames.toFloat()) * 0.92f, "Encoding frame ${frameIdx + 1} / $totalFrames")
              val sceneTimeMs = startMs + ((endMs - startMs) * frameIdx) / max(1, totalFrames - 1)
              renderer.renderToBitmap(
                project = project,
                projectDir = projectDir,
                timeMs = sceneTimeMs,
                outWidth = width,
                outHeight = height,
                drawTransparentCheckerboard = false,
                opaqueFallbackForTransparent = Color.BLACK,
                targetBitmap = frameBitmap,
              )
              frameBitmap.getPixels(argb, 0, width, 0, 0, width, height)
              val img = encoder.getInputImage(inIdx)
              val bytesWritten = if (img != null) {
                fillYuvImageFromArgb(img, argb, width, height)
                img.close()
                (width * height * 3) / 2
              } else {
                val buf = encoder.getInputBuffer(inIdx)!!
                fillYuv420PlanarBuffer(buf, argb, width, height)
              }
              val ptsUs = (frameIdx.toLong() * 1_000_000L) / fps.toLong()
              encoder.queueInputBuffer(inIdx, 0, bytesWritten, ptsUs, 0)
              frameIdx++
            }
          }
        }

        val outIdx = encoder.dequeueOutputBuffer(info, 10_000L)
        if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          trackIndex = muxer.addTrack(encoder.outputFormat)
          muxer.start()
          muxerStarted = true
        } else if (outIdx >= 0) {
          val encoded = encoder.getOutputBuffer(outIdx)!!
          if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
          if (info.size != 0 && muxerStarted) {
            encoded.position(info.offset)
            encoded.limit(info.offset + info.size)
            muxer.writeSampleData(trackIndex, encoded, info)
          }
          encoder.releaseOutputBuffer(outIdx, false)
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            outputDone = true
          }
        }
      }
    } finally {
      frameBitmap.recycle()
      runCatching { encoder.stop() }
      runCatching { encoder.release() }
      runCatching { if (muxerStarted) muxer?.stop() }
      runCatching { muxer?.release() }
    }
  }

  private fun fillYuvImageFromArgb(image: Image, argb: IntArray, w: Int, h: Int) {
    val planes = image.planes
    val yPlane = planes[0]
    val uPlane = planes[1]
    val vPlane = planes[2]

    val yBuf = yPlane.buffer
    val uBuf = uPlane.buffer
    val vBuf = vPlane.buffer
    val yRowStride = yPlane.rowStride
    val yPixStride = yPlane.pixelStride
    val uRowStride = uPlane.rowStride
    val uPixStride = uPlane.pixelStride
    val vRowStride = vPlane.rowStride
    val vPixStride = vPlane.pixelStride

    for (j in 0 until h) {
      for (i in 0 until w) {
        val c = argb[j * w + i]
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
        yBuf.put(j * yRowStride + i * yPixStride, y.toByte())
        if ((j and 1) == 0 && (i and 1) == 0) {
          val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
          val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
          val cj = j shr 1
          val ci = i shr 1
          uBuf.put(cj * uRowStride + ci * uPixStride, u.toByte())
          vBuf.put(cj * vRowStride + ci * vPixStride, v.toByte())
        }
      }
    }
  }

  private fun fillYuv420PlanarBuffer(buf: ByteBuffer, argb: IntArray, w: Int, h: Int): Int {
    buf.clear()
    val frameSize = w * h
    var yIndex = 0
    var uIndex = frameSize
    var vIndex = frameSize + frameSize / 4
    for (j in 0 until h) {
      for (i in 0 until w) {
        val c = argb[j * w + i]
        val r = (c shr 16) and 0xFF
        val g = (c shr 8) and 0xFF
        val b = c and 0xFF
        val y = (((66 * r + 129 * g + 25 * b + 128) shr 8) + 16).coerceIn(0, 255)
        buf.put(yIndex++, y.toByte())
        if ((j and 1) == 0 && (i and 1) == 0) {
          val u = (((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128).coerceIn(0, 255)
          val v = (((112 * r - 94 * g - 18 * b + 128) shr 8) + 128).coerceIn(0, 255)
          buf.put(uIndex++, u.toByte())
          buf.put(vIndex++, v.toByte())
        }
      }
    }
    return frameSize + frameSize / 2
  }

  private fun saveToMediaStoreVideo(source: File, fileName: String): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      val destDir = context.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: return null
      destDir.mkdirs()
      val dest = File(destDir, fileName)
      source.copyTo(dest, overwrite = true)
      return Uri.fromFile(dest)
    }
    val resolver = context.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Video.Media.DISPLAY_NAME, fileName)
      put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
      put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/MotionCraft")
      put(MediaStore.Video.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    return runCatching {
      resolver.openOutputStream(uri)?.use { out ->
        FileInputStream(source).use { inp -> inp.copyTo(out) }
      }
      values.clear()
      values.put(MediaStore.Video.Media.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      uri
    }.getOrNull()
  }

  private fun saveToMediaStoreGif(source: File, fileName: String): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
      val destDir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: return null
      destDir.mkdirs()
      val dest = File(destDir, fileName)
      source.copyTo(dest, overwrite = true)
      return Uri.fromFile(dest)
    }
    val resolver = context.contentResolver
    val values = ContentValues().apply {
      put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
      put(MediaStore.Images.Media.MIME_TYPE, "image/gif")
      put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/MotionCraft")
      put(MediaStore.Images.Media.IS_PENDING, 1)
    }
    val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return null
    return runCatching {
      resolver.openOutputStream(uri)?.use { out ->
        FileInputStream(source).use { inp -> inp.copyTo(out) }
      }
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      uri
    }.getOrNull()
  }

  private fun ensureEven(v: Int): Int = if (v % 2 == 0) v else v - 1
}

/**
 * Minimal EGL14 + OpenGL ES 2.0 helper to upload rendered Bitmaps directly onto MediaCodec's InputSurface
 * with exact presentation timestamps (eglPresentationTimeANDROID).
 */
private class EglBitmapBlitter(
  surface: Surface,
  private val width: Int,
  private val height: Int,
) {
  private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
  private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
  private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
  private val textureIds = IntArray(1)
  private var program = 0
  private val vertexBuffer: FloatBuffer

  init {
    val coords = floatArrayOf(
      // X, Y, U, V (flip V so Bitmap top maps to GL top)
      -1f, -1f, 0f, 1f,
       1f, -1f, 1f, 1f,
      -1f,  1f, 0f, 0f,
       1f,  1f, 1f, 0f,
    )
    vertexBuffer = ByteBuffer.allocateDirect(coords.size * 4)
      .order(ByteOrder.nativeOrder())
      .asFloatBuffer()
      .apply { put(coords); position(0) }

    eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    val version = IntArray(2)
    check(EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) { "eglInitialize failed" }

    val attribList = intArrayOf(
      EGL14.EGL_RED_SIZE, 8,
      EGL14.EGL_GREEN_SIZE, 8,
      EGL14.EGL_BLUE_SIZE, 8,
      EGL14.EGL_ALPHA_SIZE, 8,
      EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
      0x3142, 1, // EGL_RECORDABLE_ANDROID
      EGL14.EGL_NONE,
    )
    val configs = arrayOfNulls<EGLConfig>(1)
    val numConfigs = IntArray(1)
    check(EGL14.eglChooseConfig(eglDisplay, attribList, 0, configs, 0, 1, numConfigs, 0)) {
      "eglChooseConfig failed"
    }

    val ctxAttribs = intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE)
    eglContext = EGL14.eglCreateContext(eglDisplay, configs[0], EGL14.EGL_NO_CONTEXT, ctxAttribs, 0)
    check(eglContext != EGL14.EGL_NO_CONTEXT) { "eglCreateContext failed" }

    val surfAttribs = intArrayOf(EGL14.EGL_NONE)
    eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, configs[0], surface, surfAttribs, 0)
    check(eglSurface != EGL14.EGL_NO_SURFACE) { "eglCreateWindowSurface failed" }

    check(EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) { "eglMakeCurrent failed" }

    val vs = compileShader(
      GLES20.GL_VERTEX_SHADER,
      "attribute vec2 aPos; attribute vec2 aTex; varying vec2 vTex; " +
        "void main() { gl_Position = vec4(aPos, 0.0, 1.0); vTex = aTex; }"
    )
    val fs = compileShader(
      GLES20.GL_FRAGMENT_SHADER,
      "precision mediump float; varying vec2 vTex; uniform sampler2D uTex; " +
        "void main() { gl_FragColor = texture2D(uTex, vTex); }"
    )
    program = GLES20.glCreateProgram()
    GLES20.glAttachShader(program, vs)
    GLES20.glAttachShader(program, fs)
    GLES20.glLinkProgram(program)

    GLES20.glGenTextures(1, textureIds, 0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
    GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
  }

  fun drawBitmapAndSwap(bitmap: Bitmap, ptsNanos: Long) {
    EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
    GLES20.glViewport(0, 0, width, height)
    GLES20.glClearColor(0f, 0f, 0f, 1f)
    GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

    GLES20.glUseProgram(program)
    GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textureIds[0])
    GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)

    val aPos = GLES20.glGetAttribLocation(program, "aPos")
    val aTex = GLES20.glGetAttribLocation(program, "aTex")
    val uTex = GLES20.glGetUniformLocation(program, "uTex")
    GLES20.glUniform1i(uTex, 0)

    vertexBuffer.position(0)
    GLES20.glEnableVertexAttribArray(aPos)
    GLES20.glVertexAttribPointer(aPos, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

    vertexBuffer.position(2)
    GLES20.glEnableVertexAttribArray(aTex)
    GLES20.glVertexAttribPointer(aTex, 2, GLES20.GL_FLOAT, false, 16, vertexBuffer)

    GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, ptsNanos)
    EGL14.eglSwapBuffers(eglDisplay, eglSurface)
  }

  fun release() {
    if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
      EGL14.eglMakeCurrent(eglDisplay, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
      if (eglSurface != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(eglDisplay, eglSurface)
      if (eglContext != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(eglDisplay, eglContext)
      EGL14.eglReleaseThread()
      EGL14.eglTerminate(eglDisplay)
    }
    eglDisplay = EGL14.EGL_NO_DISPLAY
    eglContext = EGL14.EGL_NO_CONTEXT
    eglSurface = EGL14.EGL_NO_SURFACE
  }

  private fun compileShader(type: Int, src: String): Int {
    val shader = GLES20.glCreateShader(type)
    GLES20.glShaderSource(shader, src)
    GLES20.glCompileShader(shader)
    return shader
  }
}
