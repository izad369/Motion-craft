package com.example.engine

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioFormat
import android.media.Image
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaExtractor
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
import kotlin.math.min
import kotlin.math.roundToInt

data class Mp4ExportConfig(
  val width: Int,
  val height: Int,
  val fps: Int = 30,
  val startMs: Long = 0L,
  val endMs: Long = 5000L,
  val bitrateBps: Int = 4_000_000,
  val compatibilityMode: Boolean = true,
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

/**
 * Pure-Kotlin compatibility constraint & ISO-BMFF box inspection utilities (unit-testable on JVM).
 */
object Mp4CompatibilitySpec {
  data class EffectiveParams(
    val width: Int,
    val height: Int,
    val fps: Int,
    val bitrateBps: Int,
    val preferBaselineProfile: Boolean,
  )

  fun ensureEven(v: Int): Int = if (v % 2 == 0) v else (v - 1).coerceAtLeast(2)

  /**
   * Tablet Compatibility Mode (targets broad Android 11 / Samsung Tab A SM-T295 hardware decoders):
   * - Caps longest side <= 1280 and pixel budget <= 1280*720 while preserving aspect ratio
   * - Guarantees even width & height (H.264 macroblock alignment)
   * - Caps fps <= 30
   * - Keeps bitrate in safe 1.5 Mbps .. 3.2 Mbps band
   * - Requests H.264 Baseline Profile Level 3.1
   */
  fun computeEffectiveParams(
    width: Int,
    height: Int,
    fps: Int,
    bitrateBps: Int,
    compatibilityMode: Boolean,
  ): EffectiveParams {
    var w = width.coerceIn(128, 1920)
    var h = height.coerceIn(128, 1920)
    var effectiveFps = fps.coerceIn(12, 60)
    var effectiveBitrate = bitrateBps.coerceIn(800_000, 12_000_000)

    if (compatibilityMode) {
      val maxDim = max(w, h)
      if (maxDim > 1280) {
        val scale = 1280f / maxDim.toFloat()
        w = (w * scale).roundToInt()
        h = (h * scale).roundToInt()
      }
      val maxPixels = 1280.0 * 720.0
      val pixels = w.toDouble() * h.toDouble()
      if (pixels > maxPixels) {
        val s = kotlin.math.sqrt(maxPixels / pixels)
        w = (w * s).roundToInt()
        h = (h * s).roundToInt()
      }
      w = ensureEven(w.coerceIn(128, 1280))
      h = ensureEven(h.coerceIn(128, 1280))
      effectiveFps = min(effectiveFps, 30)
      effectiveBitrate = effectiveBitrate.coerceIn(1_200_000, 3_200_000)
    } else {
      w = ensureEven(w)
      h = ensureEven(h)
    }

    return EffectiveParams(
      width = w,
      height = h,
      fps = effectiveFps,
      bitrateBps = effectiveBitrate,
      preferBaselineProfile = compatibilityMode,
    )
  }

  /**
   * Validates top-level ISO BMFF structure of an MP4 container without requiring Android MediaExtractor:
   * Confirms presence of an 'ftyp' box, non-zero 'mdat' box, and valid 'moov' atom.
   */
  fun validateIsoBmffStructure(bytes: ByteArray): Result<Unit> {
    if (bytes.size < 32) {
      return Result.failure(IllegalStateException("MP4 file is too small (${bytes.size} bytes)."))
    }
    var pos = 0
    var hasFtyp = false
    var hasMoov = false
    var hasMdat = false

    while (pos + 8 <= bytes.size) {
      val boxSize = readU32(bytes, pos)
      val boxType = String(bytes, pos + 4, 4, Charsets.US_ASCII)
      val actualSize = when {
        boxSize == 0L -> (bytes.size - pos).toLong()
        boxSize == 1L && pos + 16 <= bytes.size -> {
          // 64-bit extended box size
          val hi = readU32(bytes, pos + 8)
          val lo = readU32(bytes, pos + 12)
          (hi shl 32) or lo
        }
        else -> boxSize
      }
      if (actualSize < 8L || pos + actualSize > bytes.size) {
        return Result.failure(IllegalStateException("Corrupted MP4 box '$boxType' at offset $pos (size=$actualSize)."))
      }
      when (boxType) {
        "ftyp" -> hasFtyp = true
        "moov" -> hasMoov = true
        "mdat" -> if (actualSize > 16L) hasMdat = true
      }
      pos += actualSize.toInt()
    }

    if (!hasFtyp) return Result.failure(IllegalStateException("MP4 missing 'ftyp' header box."))
    if (!hasMoov) return Result.failure(IllegalStateException("MP4 missing 'moov' metadata index box."))
    if (!hasMdat) return Result.failure(IllegalStateException("MP4 missing media sample data ('mdat')."))
    return Result.success(Unit)
  }

  private fun readU32(b: ByteArray, offset: Int): Long {
    return ((b[offset].toLong() and 0xFF) shl 24) or
      ((b[offset + 1].toLong() and 0xFF) shl 16) or
      ((b[offset + 2].toLong() and 0xFF) shl 8) or
      (b[offset + 3].toLong() and 0xFF)
  }
}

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

  private data class SelectedAvcCodec(
    val codecName: String?,
    val supportsBaseline31: Boolean,
    val yuvColorFormat: Int,
  )

  private fun findAvcEncoders(width: Int, height: Int, preferBaseline: Boolean): List<SelectedAvcCodec> {
    val list = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
      .filter { it.isEncoder && it.supportedTypes.any { t -> t.equals(MediaFormat.MIMETYPE_VIDEO_AVC, true) } }

    // Prefer hardware encoders first, then software fallback encoders
    val ordered = list.sortedBy { info ->
      val name = info.name.lowercase()
      val isSoftware = name.contains("google") || name.contains("sw") || name.contains("c2.android")
      if (isSoftware) 1 else 0
    }

    val candidates = mutableListOf<SelectedAvcCodec>()
    for (info in ordered) {
      val caps = runCatching { info.getCapabilitiesForType(MediaFormat.MIMETYPE_VIDEO_AVC) }.getOrNull() ?: continue
      val vCaps = caps.videoCapabilities
      if (vCaps != null && !vCaps.isSizeSupported(width, height)) continue

      val supportsBaseline31 = if (preferBaseline) {
        caps.profileLevels.any { pl ->
          pl.profile == MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline &&
            pl.level >= MediaCodecInfo.CodecProfileLevel.AVCLevel31
        }
      } else false

      val formats = caps.colorFormats
      val yuvFmt = when {
        formats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar) ->
          MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar
        formats.contains(MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar) ->
          MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Planar
        else -> MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible
      }
      candidates.add(SelectedAvcCodec(info.name, supportsBaseline31, yuvFmt))
    }

    if (candidates.isEmpty()) {
      candidates.add(
        SelectedAvcCodec(
          codecName = null,
          supportsBaseline31 = false,
          yuvColorFormat = MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible,
        )
      )
    }
    return candidates
  }

  suspend fun exportMp4(
    project: SceneProject,
    projectDir: File,
    config: Mp4ExportConfig,
    onProgress: (Float, String) -> Unit,
  ): ExportResult = withContext(Dispatchers.Default) {
    val effective = Mp4CompatibilitySpec.computeEffectiveParams(
      width = config.width,
      height = config.height,
      fps = config.fps,
      bitrateBps = config.bitrateBps,
      compatibilityMode = config.compatibilityMode,
    )
    val exportW = effective.width
    val exportH = effective.height
    val fps = effective.fps
    val bitrate = effective.bitrateBps

    val startMs = config.startMs.coerceIn(0L, project.durationMs)
    val endMs = config.endMs.coerceIn(startMs + 200L, max(startMs + 200L, project.durationMs))
    val totalFrames = max(2, (((endMs - startMs) / 1000.0) * fps).roundToInt())

    val exportsDir = File(context.filesDir, "exports").apply { mkdirs() }
    val safeName = project.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "animation" }
    val outFile = File(exportsDir, "${safeName}_${System.currentTimeMillis()}.mp4")
    val hasAudibleAudio = hasAudibleAudioInRange(project, projectDir, startMs, endMs)

    onProgress(0.02f, "Initializing H.264 encoder (${exportW}x$exportH @ ${fps}fps)...")

    val codecs = findAvcEncoders(exportW, exportH, effective.preferBaselineProfile)
    var lastError: Throwable? = null
    var encodedAndVerified = false

    // Strategy 1: EGL Surface input across candidate AVC encoders (preferring H.264 Baseline 3.1 when compat mode ON)
    for (codecSpec in codecs) {
      if (encodedAndVerified) break
      outFile.delete()
      val attempt = runCatching {
        encodeMp4ViaEglSurface(
          project = project,
          projectDir = projectDir,
          outFile = outFile,
          width = exportW,
          height = exportH,
          fps = fps,
          bitrate = bitrate,
          codecSpec = codecSpec,
          startMs = startMs,
          endMs = endMs,
          totalFrames = totalFrames,
          includeAudio = hasAudibleAudio,
          onProgress = onProgress,
        )
        verifyGeneratedMp4(outFile, exportW, exportH, hasAudibleAudio)
      }
      if (attempt.isSuccess) {
        encodedAndVerified = true
      } else {
        lastError = attempt.exceptionOrNull()
        if (lastError is CancellationException) throw lastError
      }
    }

    // Strategy 2: YUV420 Buffer input fallback supporting both NV12 (SemiPlanar) and I420 (Planar)
    if (!encodedAndVerified) {
      for (codecSpec in codecs.reversed()) {
        if (encodedAndVerified) break
        outFile.delete()
        onProgress(0.05f, "Using YUV420 fallback encoder...")
        val attempt = runCatching {
          encodeMp4ViaYuvBuffers(
            project = project,
            projectDir = projectDir,
            outFile = outFile,
            width = exportW,
            height = exportH,
            fps = fps,
            bitrate = bitrate,
            codecSpec = codecSpec,
            startMs = startMs,
            endMs = endMs,
            totalFrames = totalFrames,
            includeAudio = hasAudibleAudio,
            onProgress = onProgress,
          )
          verifyGeneratedMp4(outFile, exportW, exportH, hasAudibleAudio)
        }
        if (attempt.isSuccess) {
          encodedAndVerified = true
        } else {
          lastError = attempt.exceptionOrNull()
          if (lastError is CancellationException) throw lastError
        }
      }
    }

    if (!encodedAndVerified) {
      outFile.delete()
      throw IllegalStateException(
        "MP4 export verification failed: ${lastError?.message ?: "Unable to produce playable H.264 MP4."}",
        lastError,
      )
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

  private fun verifyGeneratedMp4(
    outFile: File,
    expectedW: Int,
    expectedH: Int,
    expectAudio: Boolean,
  ) {
    if (!outFile.exists() || outFile.length() < 512L) {
      error("Generated MP4 file is missing or empty.")
    }
    // 1. Validate ISO BMFF top-level ftyp / moov / mdat boxes
    Mp4CompatibilitySpec.validateIsoBmffStructure(outFile.readBytes()).getOrThrow()

    // 2. Validate via Android MediaExtractor: readable H.264 track, CSD-0 config, non-zero duration & first sample
    val extractor = MediaExtractor()
    try {
      extractor.setDataSource(outFile.absolutePath)
      val trackCount = extractor.trackCount
      if (trackCount <= 0) error("MediaExtractor found 0 tracks in MP4.")

      var videoIdx = -1
      var audioIdx = -1
      for (i in 0 until trackCount) {
        val fmt = extractor.getTrackFormat(i)
        val mime = fmt.getString(MediaFormat.KEY_MIME) ?: ""
        if (mime.startsWith("video/") && videoIdx < 0) {
          videoIdx = i
          val w = if (fmt.containsKey(MediaFormat.KEY_WIDTH)) fmt.getInteger(MediaFormat.KEY_WIDTH) else 0
          val h = if (fmt.containsKey(MediaFormat.KEY_HEIGHT)) fmt.getInteger(MediaFormat.KEY_HEIGHT) else 0
          if (w <= 0 || h <= 0) error("Invalid video track dimensions ${w}x${h}.")
          if (w != expectedW || h != expectedH) {
            error("Track dimension mismatch: expected ${expectedW}x$expectedH, got ${w}x$h.")
          }
          if (!fmt.containsKey("csd-0")) error("MP4 video track missing AVC csd-0 decoder config.")
        } else if (mime.startsWith("audio/") && audioIdx < 0) {
          audioIdx = i
        }
      }
      if (videoIdx < 0) error("No video track present in MP4.")
      if (expectAudio && audioIdx < 0) error("Expected AAC audio track missing in MP4.")

      extractor.selectTrack(videoIdx)
      val probeBuf = ByteBuffer.allocate(256 * 1024)
      val sampleBytes = extractor.readSampleData(probeBuf, 0)
      if (sampleBytes <= 0) error("MP4 video track contains no readable samples.")
    } finally {
      runCatching { extractor.release() }
    }
  }

  private fun hasAudibleAudioInRange(
    project: SceneProject,
    projectDir: File,
    startMs: Long,
    endMs: Long,
  ): Boolean {
    val audioDir = File(projectDir, "audio")
    return project.audioClips.any { clip ->
      !clip.muted &&
        clip.volume > 0.001f &&
        clip.timelineEndMs > startMs &&
        clip.timelineStartMs < endMs &&
        File(audioDir, AudioClipMixer.pcmCacheNameFor(clip.assetFileName)).exists()
    }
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
          onProgress(progress * 0.90f, "Encoding GIF frame ${i + 1} / $totalFrames")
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

    onProgress(0.93f, "Validating GIF89a LZW integrity...")
    val validation = GifStructuralValidator.validate(
      bytes = outFile.readBytes(),
      expectedWidth = exportW,
      expectedHeight = exportH,
      expectedMinFrames = totalFrames,
    )
    if (!validation.valid) {
      outFile.delete()
      throw IllegalStateException("GIF verification failed: ${validation.error}")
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

  private fun buildVideoFormat(
    width: Int,
    height: Int,
    fps: Int,
    bitrate: Int,
    colorFormat: Int,
    useBaseline31: Boolean,
  ): MediaFormat {
    return MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
      setInteger(MediaFormat.KEY_COLOR_FORMAT, colorFormat)
      setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
      setInteger(MediaFormat.KEY_FRAME_RATE, fps)
      setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
      if (useBaseline31) {
        setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline)
        setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel31)
      }
    }
  }

  private fun createEncoder(codecName: String?): MediaCodec {
    return if (codecName != null) {
      runCatching { MediaCodec.createByCodecName(codecName) }
        .getOrElse { MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC) }
    } else {
      MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
    }
  }

  private suspend fun encodeMp4ViaEglSurface(
    project: SceneProject,
    projectDir: File,
    outFile: File,
    width: Int,
    height: Int,
    fps: Int,
    bitrate: Int,
    codecSpec: SelectedAvcCodec,
    startMs: Long,
    endMs: Long,
    totalFrames: Int,
    includeAudio: Boolean,
    onProgress: (Float, String) -> Unit,
  ) {
    val videoEncoder = createEncoder(codecSpec.codecName)
    var audioEncoder: MediaCodec? = null
    var inputSurface: Surface? = null
    var eglHelper: EglBitmapBlitter? = null
    var muxer: MediaMuxer? = null
    var videoTrackIdx = -1
    var audioTrackIdx = -1
    var videoFormat: MediaFormat? = null
    var audioFormat: MediaFormat? = null
    var muxerStarted = false

    val pendingVideoSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
    val pendingAudioSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val audioDir = File(projectDir, "audio")
    val durationMs = max(200L, endMs - startMs)
    val totalAudioFrames = AudioClipMixer.msToFrames(durationMs)
    var audioFramesFed = 0L
    var audioInputDone = !includeAudio
    var audioOutputDone = !includeAudio
    var lastVideoPtsUs = -1L
    var lastAudioPtsUs = -1L
    val reusableAudioByteBuf = ByteBuffer.allocate(1024 * AudioClipMixer.BYTES_PER_FRAME).order(ByteOrder.LITTLE_ENDIAN)

    try {
      val format = buildVideoFormat(
        width = width,
        height = height,
        fps = fps,
        bitrate = bitrate,
        colorFormat = MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface,
        useBaseline31 = codecSpec.supportsBaseline31,
      )
      try {
        videoEncoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      } catch (_: Throwable) {
        // Retry without explicit profile/level if device rejects explicit Baseline keys
        val basic = buildVideoFormat(width, height, fps, bitrate, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface, false)
        videoEncoder.configure(basic, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      }
      inputSurface = videoEncoder.createInputSurface()
      eglHelper = EglBitmapBlitter(inputSurface, width, height)
      videoEncoder.start()

      if (includeAudio) {
        val aFormat = MediaFormat.createAudioFormat(
          MediaFormat.MIMETYPE_AUDIO_AAC,
          AudioClipMixer.TARGET_SAMPLE_RATE,
          AudioClipMixer.TARGET_CHANNELS,
        ).apply {
          setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
          setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
          setInteger(MediaFormat.KEY_CHANNEL_MASK, AudioFormat.CHANNEL_IN_STEREO)
          setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
          configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
          start()
        }
      }

      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val vInfo = MediaCodec.BufferInfo()
      val aInfo = MediaCodec.BufferInfo()

      fun maybeStartMuxer() {
        if (muxerStarted) return
        val vf = videoFormat ?: return
        if (includeAudio && audioFormat == null) return
        videoTrackIdx = muxer.addTrack(vf)
        if (includeAudio) {
          audioTrackIdx = muxer.addTrack(audioFormat!!)
        }
        muxer.start()
        muxerStarted = true
        pendingVideoSamples.forEach { (bytes, info) ->
          muxer.writeSampleData(videoTrackIdx, ByteBuffer.wrap(bytes), info)
        }
        pendingVideoSamples.clear()
        pendingAudioSamples.forEach { (bytes, info) ->
          muxer.writeSampleData(audioTrackIdx, ByteBuffer.wrap(bytes), info)
        }
        pendingAudioSamples.clear()
      }

      fun pumpAudioStep(drainToEnd: Boolean) {
        val aEnc = audioEncoder ?: return
        while (!audioOutputDone) {
          if (!audioInputDone) {
            val inIdx = aEnc.dequeueInputBuffer(if (drainToEnd) 5_000L else 0L)
            if (inIdx >= 0) {
              val inBuf = aEnc.getInputBuffer(inIdx)!!
              if (audioFramesFed >= totalAudioFrames) {
                val ptsUs = (audioFramesFed * 1_000_000L) / AudioClipMixer.TARGET_SAMPLE_RATE
                aEnc.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                audioInputDone = true
              } else {
                val maxFrames = inBuf.capacity() / AudioClipMixer.BYTES_PER_FRAME
                val framesHere = min(maxFrames.toLong(), min(1024L, totalAudioFrames - audioFramesFed)).toInt()
                val windowStart = startMs + (audioFramesFed * 1000L) / AudioClipMixer.TARGET_SAMPLE_RATE
                val mixed = AudioClipMixer.mixWindowFromPcmFiles(project.audioClips, audioDir, windowStart, framesHere)
                inBuf.clear()
                reusableAudioByteBuf.clear()
                for (s in mixed) reusableAudioByteBuf.putShort(s)
                reusableAudioByteBuf.flip()
                inBuf.put(reusableAudioByteBuf)
                val ptsUs = (audioFramesFed * 1_000_000L) / AudioClipMixer.TARGET_SAMPLE_RATE
                aEnc.queueInputBuffer(inIdx, 0, framesHere * AudioClipMixer.BYTES_PER_FRAME, ptsUs, 0)
                audioFramesFed += framesHere
              }
            }
          }

          val outIdx = aEnc.dequeueOutputBuffer(aInfo, if (drainToEnd) 5_000L else 0L)
          if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (!drainToEnd) break
          } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (audioFormat == null) {
              audioFormat = aEnc.outputFormat
              maybeStartMuxer()
            }
          } else if (outIdx >= 0) {
            val encoded = aEnc.getOutputBuffer(outIdx)!!
            if ((aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) aInfo.size = 0
            if (aInfo.size > 0) {
              if (aInfo.presentationTimeUs <= lastAudioPtsUs) {
                aInfo.presentationTimeUs = lastAudioPtsUs + 1L
              }
              lastAudioPtsUs = aInfo.presentationTimeUs
              encoded.position(aInfo.offset)
              encoded.limit(aInfo.offset + aInfo.size)
              if (muxerStarted) {
                muxer.writeSampleData(audioTrackIdx, encoded, aInfo)
              } else {
                val copy = ByteArray(aInfo.size)
                encoded.get(copy)
                val copyInfo = MediaCodec.BufferInfo().apply {
                  set(0, copy.size, aInfo.presentationTimeUs, aInfo.flags)
                }
                pendingAudioSamples.add(copy to copyInfo)
              }
            }
            aEnc.releaseOutputBuffer(outIdx, false)
            if ((aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              audioOutputDone = true
              break
            }
          }
        }
      }

      fun drainVideoEncoder(endOfStream: Boolean) {
        if (endOfStream) videoEncoder.signalEndOfInputStream()
        while (true) {
          val outIdx = videoEncoder.dequeueOutputBuffer(vInfo, 10_000L)
          if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (!endOfStream) break
          } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (videoFormat == null) {
              videoFormat = videoEncoder.outputFormat
              maybeStartMuxer()
            }
          } else if (outIdx >= 0) {
            val encoded = videoEncoder.getOutputBuffer(outIdx)!!
            if ((vInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) vInfo.size = 0
            if (vInfo.size > 0) {
              if (vInfo.presentationTimeUs <= lastVideoPtsUs) {
                vInfo.presentationTimeUs = lastVideoPtsUs + 1L
              }
              lastVideoPtsUs = vInfo.presentationTimeUs
              encoded.position(vInfo.offset)
              encoded.limit(vInfo.offset + vInfo.size)
              if (muxerStarted) {
                muxer.writeSampleData(videoTrackIdx, encoded, vInfo)
              } else {
                val copy = ByteArray(vInfo.size)
                encoded.get(copy)
                val copyInfo = MediaCodec.BufferInfo().apply {
                  set(0, copy.size, vInfo.presentationTimeUs, vInfo.flags)
                }
                pendingVideoSamples.add(copy to copyInfo)
              }
            }
            videoEncoder.releaseOutputBuffer(outIdx, false)
            if ((vInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) break
          }
        }
      }

      if (includeAudio) {
        var safety = 0
        while (audioFormat == null && safety < 24 && !audioOutputDone) {
          pumpAudioStep(drainToEnd = false)
          safety++
        }
      }

      for (i in 0 until totalFrames) {
        coroutineContext.ensureActive()
        onProgress((i.toFloat() / totalFrames.toFloat()) * 0.90f, "Rendering MP4 frame ${i + 1} / $totalFrames")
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
        drainVideoEncoder(false)
        if (includeAudio && !audioOutputDone) pumpAudioStep(drainToEnd = false)
      }
      drainVideoEncoder(true)
      if (includeAudio && !audioOutputDone) {
        onProgress(0.93f, "Mixing AAC audio track...")
        pumpAudioStep(drainToEnd = true)
      }

      if (!muxerStarted) error("MP4 muxer never started (encoder produced no valid output format).")
      muxerStarted = false
      muxer.stop()
    } catch (e: CancellationException) {
      throw e
    } finally {
      frameBitmap.recycle()
      runCatching { eglHelper?.release() }
      runCatching { inputSurface?.release() }
      runCatching { videoEncoder.stop() }
      runCatching { videoEncoder.release() }
      runCatching { audioEncoder?.stop() }
      runCatching { audioEncoder?.release() }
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
    codecSpec: SelectedAvcCodec,
    startMs: Long,
    endMs: Long,
    totalFrames: Int,
    includeAudio: Boolean,
    onProgress: (Float, String) -> Unit,
  ) {
    val videoEncoder = createEncoder(codecSpec.codecName)
    var audioEncoder: MediaCodec? = null
    var muxer: MediaMuxer? = null
    var videoTrackIdx = -1
    var audioTrackIdx = -1
    var videoFormat: MediaFormat? = null
    var audioFormat: MediaFormat? = null
    var muxerStarted = false
    val pendingVideoSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()
    val pendingAudioSamples = mutableListOf<Pair<ByteArray, MediaCodec.BufferInfo>>()

    val frameBitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val argb = IntArray(width * height)
    val audioDir = File(projectDir, "audio")
    val durationMs = max(200L, endMs - startMs)
    val totalAudioFrames = AudioClipMixer.msToFrames(durationMs)
    var audioFramesFed = 0L
    var audioInputDone = !includeAudio
    var audioOutputDone = !includeAudio
    var lastVideoPtsUs = -1L
    var lastAudioPtsUs = -1L
    val reusableAudioByteBuf = ByteBuffer.allocate(1024 * AudioClipMixer.BYTES_PER_FRAME).order(ByteOrder.LITTLE_ENDIAN)
    val chosenColorFmt = codecSpec.yuvColorFormat

    try {
      val format = buildVideoFormat(
        width = width,
        height = height,
        fps = fps,
        bitrate = bitrate,
        colorFormat = chosenColorFmt,
        useBaseline31 = codecSpec.supportsBaseline31,
      )
      try {
        videoEncoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      } catch (_: Throwable) {
        val basic = buildVideoFormat(width, height, fps, bitrate, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible, false)
        videoEncoder.configure(basic, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
      }
      videoEncoder.start()

      if (includeAudio) {
        val aFormat = MediaFormat.createAudioFormat(
          MediaFormat.MIMETYPE_AUDIO_AAC,
          AudioClipMixer.TARGET_SAMPLE_RATE,
          AudioClipMixer.TARGET_CHANNELS,
        ).apply {
          setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
          setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
          setInteger(MediaFormat.KEY_CHANNEL_MASK, AudioFormat.CHANNEL_IN_STEREO)
          setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
        }
        audioEncoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC).apply {
          configure(aFormat, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
          start()
        }
      }

      muxer = MediaMuxer(outFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
      val info = MediaCodec.BufferInfo()
      val aInfo = MediaCodec.BufferInfo()

      fun maybeStartMuxer() {
        if (muxerStarted) return
        val vf = videoFormat ?: return
        if (includeAudio && audioFormat == null) return
        videoTrackIdx = muxer.addTrack(vf)
        if (includeAudio) audioTrackIdx = muxer.addTrack(audioFormat!!)
        muxer.start()
        muxerStarted = true
        pendingVideoSamples.forEach { (bytes, bi) -> muxer.writeSampleData(videoTrackIdx, ByteBuffer.wrap(bytes), bi) }
        pendingVideoSamples.clear()
        pendingAudioSamples.forEach { (bytes, bi) -> muxer.writeSampleData(audioTrackIdx, ByteBuffer.wrap(bytes), bi) }
        pendingAudioSamples.clear()
      }

      fun pumpAudioStep(drainToEnd: Boolean) {
        val aEnc = audioEncoder ?: return
        while (!audioOutputDone) {
          if (!audioInputDone) {
            val inIdx = aEnc.dequeueInputBuffer(if (drainToEnd) 5_000L else 0L)
            if (inIdx >= 0) {
              val inBuf = aEnc.getInputBuffer(inIdx)!!
              if (audioFramesFed >= totalAudioFrames) {
                val ptsUs = (audioFramesFed * 1_000_000L) / AudioClipMixer.TARGET_SAMPLE_RATE
                aEnc.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                audioInputDone = true
              } else {
                val maxFrames = inBuf.capacity() / AudioClipMixer.BYTES_PER_FRAME
                val framesHere = min(maxFrames.toLong(), min(1024L, totalAudioFrames - audioFramesFed)).toInt()
                val windowStart = startMs + (audioFramesFed * 1000L) / AudioClipMixer.TARGET_SAMPLE_RATE
                val mixed = AudioClipMixer.mixWindowFromPcmFiles(project.audioClips, audioDir, windowStart, framesHere)
                inBuf.clear()
                reusableAudioByteBuf.clear()
                for (s in mixed) reusableAudioByteBuf.putShort(s)
                reusableAudioByteBuf.flip()
                inBuf.put(reusableAudioByteBuf)
                val ptsUs = (audioFramesFed * 1_000_000L) / AudioClipMixer.TARGET_SAMPLE_RATE
                aEnc.queueInputBuffer(inIdx, 0, framesHere * AudioClipMixer.BYTES_PER_FRAME, ptsUs, 0)
                audioFramesFed += framesHere
              }
            }
          }
          val outIdx = aEnc.dequeueOutputBuffer(aInfo, if (drainToEnd) 5_000L else 0L)
          if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER) {
            if (!drainToEnd) break
          } else if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
            if (audioFormat == null) {
              audioFormat = aEnc.outputFormat
              maybeStartMuxer()
            }
          } else if (outIdx >= 0) {
            val encoded = aEnc.getOutputBuffer(outIdx)!!
            if ((aInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) aInfo.size = 0
            if (aInfo.size > 0) {
              if (aInfo.presentationTimeUs <= lastAudioPtsUs) {
                aInfo.presentationTimeUs = lastAudioPtsUs + 1L
              }
              lastAudioPtsUs = aInfo.presentationTimeUs
              encoded.position(aInfo.offset)
              encoded.limit(aInfo.offset + aInfo.size)
              if (muxerStarted) {
                muxer.writeSampleData(audioTrackIdx, encoded, aInfo)
              } else {
                val copy = ByteArray(aInfo.size)
                encoded.get(copy)
                val copyInfo = MediaCodec.BufferInfo().apply {
                  set(0, copy.size, aInfo.presentationTimeUs, aInfo.flags)
                }
                pendingAudioSamples.add(copy to copyInfo)
              }
            }
            aEnc.releaseOutputBuffer(outIdx, false)
            if ((aInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
              audioOutputDone = true
              break
            }
          }
        }
      }

      var inputDone = false
      var outputDone = false
      var frameIdx = 0

      while (!outputDone) {
        coroutineContext.ensureActive()
        if (includeAudio && !audioOutputDone) pumpAudioStep(drainToEnd = false)

        if (!inputDone) {
          val inIdx = videoEncoder.dequeueInputBuffer(10_000L)
          if (inIdx >= 0) {
            if (frameIdx >= totalFrames) {
              val ptsUs = (frameIdx.toLong() * 1_000_000L) / fps.toLong()
              videoEncoder.queueInputBuffer(inIdx, 0, 0, ptsUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
              inputDone = true
            } else {
              onProgress((frameIdx.toFloat() / totalFrames.toFloat()) * 0.90f, "Encoding frame ${frameIdx + 1} / $totalFrames")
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
              val img = videoEncoder.getInputImage(inIdx)
              val bytesWritten = if (img != null) {
                fillYuvImageFromArgb(img, argb, width, height)
                img.close()
                (width * height * 3) / 2
              } else {
                val buf = videoEncoder.getInputBuffer(inIdx)!!
                if (chosenColorFmt == MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420SemiPlanar) {
                  fillYuv420SemiPlanarBuffer(buf, argb, width, height)
                } else {
                  fillYuv420PlanarBuffer(buf, argb, width, height)
                }
              }
              val ptsUs = (frameIdx.toLong() * 1_000_000L) / fps.toLong()
              videoEncoder.queueInputBuffer(inIdx, 0, bytesWritten, ptsUs, 0)
              frameIdx++
            }
          }
        }

        val outIdx = videoEncoder.dequeueOutputBuffer(info, 10_000L)
        if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
          if (videoFormat == null) {
            videoFormat = videoEncoder.outputFormat
            maybeStartMuxer()
          }
        } else if (outIdx >= 0) {
          val encoded = videoEncoder.getOutputBuffer(outIdx)!!
          if ((info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0) info.size = 0
          if (info.size > 0) {
            if (info.presentationTimeUs <= lastVideoPtsUs) {
              info.presentationTimeUs = lastVideoPtsUs + 1L
            }
            lastVideoPtsUs = info.presentationTimeUs
            encoded.position(info.offset)
            encoded.limit(info.offset + info.size)
            if (muxerStarted) {
              muxer.writeSampleData(videoTrackIdx, encoded, info)
            } else {
              val copy = ByteArray(info.size)
              encoded.get(copy)
              val copyInfo = MediaCodec.BufferInfo().apply {
                set(0, copy.size, info.presentationTimeUs, info.flags)
              }
              pendingVideoSamples.add(copy to copyInfo)
            }
          }
          videoEncoder.releaseOutputBuffer(outIdx, false)
          if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
            outputDone = true
          }
        }
      }
      if (includeAudio && !audioOutputDone) {
        onProgress(0.93f, "Finalizing AAC audio...")
        pumpAudioStep(drainToEnd = true)
      }
      if (!muxerStarted) error("YUV MP4 muxer never started.")
      muxerStarted = false
      muxer.stop()
    } catch (e: CancellationException) {
      throw e
    } finally {
      frameBitmap.recycle()
      runCatching { videoEncoder.stop() }
      runCatching { videoEncoder.release() }
      runCatching { audioEncoder?.stop() }
      runCatching { audioEncoder?.release() }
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

  private fun fillYuv420SemiPlanarBuffer(buf: ByteBuffer, argb: IntArray, w: Int, h: Int): Int {
    buf.clear()
    val frameSize = w * h
    var yIndex = 0
    var uvIndex = frameSize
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
          buf.put(uvIndex++, u.toByte())
          buf.put(uvIndex++, v.toByte())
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
        out.flush()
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
        out.flush()
      }
      values.clear()
      values.put(MediaStore.Images.Media.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
      uri
    }.getOrNull()
  }
}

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
      0x3142, 1,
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
