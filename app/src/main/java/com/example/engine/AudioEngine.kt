package com.example.engine

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import com.example.model.AudioTrackClip
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class DecodedAudioMetadata(
  val durationMs: Long,
  val waveformPeaks: List<Float>,
  val pcmFileName: String,
)

/**
 * Pure Kotlin/JVM PCM mixing and waveform computation utilities.
 */
object AudioClipMixer {
  const val TARGET_SAMPLE_RATE = 44_100
  const val TARGET_CHANNELS = 2
  const val BYTES_PER_FRAME = TARGET_CHANNELS * 2 // 16-bit stereo = 4 bytes per stereo frame

  fun msToFrames(ms: Long, sampleRate: Int = TARGET_SAMPLE_RATE): Long =
    ((ms.coerceAtLeast(0L) * sampleRate) / 1000L)

  fun computeWaveformPeaks(stereoSamples: ShortArray, numBars: Int = 140): List<Float> {
    if (stereoSamples.isEmpty() || numBars <= 0) return List(max(1, numBars)) { 0.1f }
    val totalFrames = stereoSamples.size / 2
    if (totalFrames <= 0) return List(numBars) { 0.1f }
    val peaks = FloatArray(numBars)
    var maxPeak = 0.001f

    for (bar in 0 until numBars) {
      val fStart = (bar.toLong() * totalFrames / numBars).toInt()
      val fEnd = (((bar + 1).toLong() * totalFrames / numBars).toInt()).coerceAtLeast(fStart + 1).coerceAtMost(totalFrames)
      val step = max(1, (fEnd - fStart) / 64)
      var peak = 0f
      var f = fStart
      while (f < fEnd) {
        val idx = f * 2
        val l = abs(stereoSamples[idx].toInt()) / 32768f
        val r = if (idx + 1 < stereoSamples.size) abs(stereoSamples[idx + 1].toInt()) / 32768f else l
        val mag = max(l, r)
        if (mag > peak) peak = mag
        f += step
      }
      peaks[bar] = peak
      if (peak > maxPeak) maxPeak = peak
    }
    return peaks.map { (it / maxPeak).coerceIn(0.06f, 1f) }
  }

  /**
   * Mixes multiple in-memory trimmed/positioned 16-bit stereo PCM sources into [outStereoSamples].
   */
  data class InMemoryMixSource(
    val clip: AudioTrackClip,
    val stereoSamples: ShortArray,
  )

  fun mixInMemoryWindow(
    sources: List<InMemoryMixSource>,
    windowStartMs: Long,
    frameCount: Int,
  ): ShortArray {
    val out = ShortArray(frameCount * TARGET_CHANNELS)
    if (frameCount <= 0 || sources.isEmpty()) return out
    val acc = IntArray(frameCount * TARGET_CHANNELS)
    val windowEndMs = windowStartMs + (frameCount * 1000L) / TARGET_SAMPLE_RATE

    for (src in sources) {
      val c = src.clip
      if (c.muted || c.volume <= 0.001f) continue
      if (c.timelineEndMs <= windowStartMs || c.timelineStartMs >= windowEndMs) continue

      val vol = c.volume.coerceIn(0f, 2f)
      val totalClipFrames = src.stereoSamples.size / TARGET_CHANNELS
      if (totalClipFrames <= 0) continue

      val trimStartFrame = msToFrames(c.trimStartMs).toInt().coerceIn(0, totalClipFrames)
      val trimEndFrame = msToFrames(c.trimEndMs).toInt().coerceIn(trimStartFrame, totalClipFrames)

      for (i in 0 until frameCount) {
        val globalTimeMs = windowStartMs + (i * 1000L) / TARGET_SAMPLE_RATE
        if (globalTimeMs < c.timelineStartMs || globalTimeMs >= c.timelineEndMs) continue
        val offsetInClipMs = globalTimeMs - c.timelineStartMs
        val srcFrame = (trimStartFrame + msToFrames(offsetInClipMs).toInt())
        if (srcFrame < trimStartFrame || srcFrame >= trimEndFrame) continue
        val sIdx = srcFrame * 2
        val oIdx = i * 2
        acc[oIdx] += (src.stereoSamples[sIdx] * vol).roundToInt()
        acc[oIdx + 1] += (src.stereoSamples[sIdx + 1] * vol).roundToInt()
      }
    }

    for (i in out.indices) {
      out[i] = acc[i].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return out
  }

  /**
   * Streams and mixes cached 44.1kHz stereo 16-bit PCM files from disk for [windowStartMs, windowStartMs + frameCount).
   */
  fun mixWindowFromPcmFiles(
    clips: List<AudioTrackClip>,
    audioDir: File,
    windowStartMs: Long,
    frameCount: Int,
  ): ShortArray {
    val out = ShortArray(frameCount * TARGET_CHANNELS)
    if (frameCount <= 0 || clips.isEmpty()) return out
    val windowDurMs = max(1L, (frameCount * 1000L) / TARGET_SAMPLE_RATE)
    val windowEndMs = windowStartMs + windowDurMs

    val activeClips = clips.filter {
      !it.muted && it.volume > 0.001f && it.timelineEndMs > windowStartMs && it.timelineStartMs < windowEndMs
    }
    if (activeClips.isEmpty()) return out

    val acc = IntArray(frameCount * TARGET_CHANNELS)
    val scratch = ByteArray(frameCount * BYTES_PER_FRAME)

    for (clip in activeClips) {
      val pcmFile = File(audioDir, pcmCacheNameFor(clip.assetFileName))
      if (!pcmFile.exists() || pcmFile.length() < BYTES_PER_FRAME) continue

      val totalFileFrames = pcmFile.length() / BYTES_PER_FRAME
      val trimStartFrame = msToFrames(clip.trimStartMs).coerceIn(0L, totalFileFrames)
      val trimEndFrame = msToFrames(clip.trimEndMs).coerceIn(trimStartFrame, totalFileFrames)
      if (trimEndFrame <= trimStartFrame) continue

      val overlapStartMs = max(windowStartMs, clip.timelineStartMs)
      val overlapEndMs = min(windowEndMs, clip.timelineEndMs)
      if (overlapEndMs <= overlapStartMs) continue

      val outStartFrame = msToFrames(overlapStartMs - windowStartMs).toInt().coerceIn(0, frameCount)
      val framesWanted = msToFrames(overlapEndMs - overlapStartMs).toInt().coerceIn(0, frameCount - outStartFrame)
      if (framesWanted <= 0) continue

      val srcOffsetFrame = trimStartFrame + msToFrames(overlapStartMs - clip.timelineStartMs)
      val availFrames = (trimEndFrame - srcOffsetFrame).coerceAtLeast(0L)
      val framesToRead = min(framesWanted.toLong(), availFrames).toInt()
      if (framesToRead <= 0) continue

      val bytesToRead = framesToRead * BYTES_PER_FRAME
      val byteOffset = srcOffsetFrame * BYTES_PER_FRAME

      runCatching {
        RandomAccessFile(pcmFile, "r").use { raf ->
          raf.seek(byteOffset)
          val read = raf.read(scratch, 0, bytesToRead)
          val actualFrames = read / BYTES_PER_FRAME
          val vol = clip.volume.coerceIn(0f, 2f)
          val bb = ByteBuffer.wrap(scratch, 0, actualFrames * BYTES_PER_FRAME).order(ByteOrder.LITTLE_ENDIAN)
          for (f in 0 until actualFrames) {
            val l = bb.short.toInt()
            val r = bb.short.toInt()
            val oIdx = (outStartFrame + f) * 2
            acc[oIdx] += (l * vol).roundToInt()
            acc[oIdx + 1] += (r * vol).roundToInt()
          }
        }
      }
    }

    for (i in out.indices) {
      out[i] = acc[i].coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
    }
    return out
  }

  fun pcmCacheNameFor(assetFileName: String): String = "$assetFileName.pcm"

  fun resampleAndConvertToStereo44100(
    inputSamples: ShortArray,
    sampleCount: Int,
    srcRate: Int,
    srcChannels: Int,
  ): ShortArray {
    if (sampleCount <= 0 || srcChannels <= 0 || srcRate <= 0) return ShortArray(0)
    val srcFrames = sampleCount / srcChannels
    if (srcFrames <= 0) return ShortArray(0)
    val ratio = TARGET_SAMPLE_RATE.toDouble() / srcRate.toDouble()
    val outFrames = max(1, (srcFrames * ratio).toInt())
    val out = ShortArray(outFrames * 2)

    for (i in 0 until outFrames) {
      val srcPos = i / ratio
      val idx0 = srcPos.toInt().coerceIn(0, srcFrames - 1)
      val idx1 = (idx0 + 1).coerceIn(0, srcFrames - 1)
      val frac = (srcPos - idx0).toFloat()

      val l0: Float
      val r0: Float
      val l1: Float
      val r1: Float
      if (srcChannels == 1) {
        l0 = inputSamples[idx0].toFloat()
        r0 = l0
        l1 = inputSamples[idx1].toFloat()
        r1 = l1
      } else {
        l0 = inputSamples[idx0 * srcChannels].toFloat()
        r0 = inputSamples[idx0 * srcChannels + 1].toFloat()
        l1 = inputSamples[idx1 * srcChannels].toFloat()
        r1 = inputSamples[idx1 * srcChannels + 1].toFloat()
      }

      val l = (l0 + (l1 - l0) * frac).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      val r = (r0 + (r1 - r0) * frac).roundToInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
      out[i * 2] = l
      out[i * 2 + 1] = r
    }
    return out
  }
}

object AudioProcessor {

  /**
   * Decodes MP3, WAV, AAC, M4A, OGG etc. via MediaExtractor + MediaCodec into a seekable
   * 44.1kHz stereo 16-bit PCM file and extracts normalized waveform peaks.
   */
  suspend fun decodeAudioAsset(
    sourceFile: File,
    audioDir: File,
    assetFileName: String,
  ): Result<DecodedAudioMetadata> = withContext(Dispatchers.IO) {
    runCatching {
      audioDir.mkdirs()
      val pcmFileName = AudioClipMixer.pcmCacheNameFor(assetFileName)
      val pcmFile = File(audioDir, pcmFileName)

      val extractor = MediaExtractor()
      var codec: MediaCodec? = null
      try {
        extractor.setDataSource(sourceFile.absolutePath)
        var audioTrackIdx = -1
        var format: MediaFormat? = null
        for (i in 0 until extractor.trackCount) {
          val f = extractor.getTrackFormat(i)
          val mime = f.getString(MediaFormat.KEY_MIME) ?: ""
          if (mime.startsWith("audio/")) {
            audioTrackIdx = i
            format = f
            break
          }
        }
        require(audioTrackIdx >= 0 && format != null) { "No audio track found in file." }
        extractor.selectTrack(audioTrackIdx)

        val mime = format.getString(MediaFormat.KEY_MIME) ?: error("Unknown audio MIME type")
        var srcSampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var srcChannels = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)

        codec = MediaCodec.createDecoderByType(mime)
        codec.configure(format, null, null, 0)
        codec.start()

        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false

        // Track downsampled peaks dynamically without storing huge uncompressed arrays for long files
        val barBuckets = FloatArray(140)
        var totalOutFrames = 0L

        // Accumulate small chunks and flush directly to buffered PCM file
        val chunkShorts = ShortArray(32_768)
        BufferedOutputStream(FileOutputStream(pcmFile), 64 * 1024).use { bos ->
          val outByteBuf = ByteBuffer.allocate(65_536).order(ByteOrder.LITTLE_ENDIAN)

          while (!outputDone) {
            if (!inputDone) {
              val inIdx = codec.dequeueInputBuffer(10_000L)
              if (inIdx >= 0) {
                val inBuf = codec.getInputBuffer(inIdx)!!
                val sampleSize = extractor.readSampleData(inBuf, 0)
                if (sampleSize < 0) {
                  codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                  inputDone = true
                } else {
                  codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                  extractor.advance()
                }
              }
            }

            val outIdx = codec.dequeueOutputBuffer(info, 10_000L)
            if (outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
              val outFmt = codec.outputFormat
              if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                srcSampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
              }
              if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                srcChannels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
              }
            } else if (outIdx >= 0) {
              val outBuf = codec.getOutputBuffer(outIdx)
              if (outBuf != null && info.size > 0) {
                outBuf.position(info.offset)
                outBuf.limit(info.offset + info.size)
                val sb = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                val shortCount = sb.remaining()
                val srcArr = if (shortCount <= chunkShorts.size) chunkShorts else ShortArray(shortCount)
                sb.get(srcArr, 0, shortCount)

                val converted = AudioClipMixer.resampleAndConvertToStereo44100(
                  inputSamples = srcArr,
                  sampleCount = shortCount,
                  srcRate = srcSampleRate,
                  srcChannels = srcChannels,
                )
                val frames = converted.size / 2
                totalOutFrames += frames

                // Update coarse histogram (we'll recompute crisp bars if short, else refine)
                outByteBuf.clear()
                var off = 0
                while (off < converted.size) {
                  val batch = min(converted.size - off, outByteBuf.capacity() / 2)
                  outByteBuf.clear()
                  for (k in 0 until batch) {
                    outByteBuf.putShort(converted[off + k])
                  }
                  bos.write(outByteBuf.array(), 0, batch * 2)
                  off += batch
                }
              }
              codec.releaseOutputBuffer(outIdx, false)
              if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                outputDone = true
              }
            }
          }
        }

        val durationMs = ((totalOutFrames * 1000L) / AudioClipMixer.TARGET_SAMPLE_RATE).coerceAtLeast(100L)
        val peaks = computePeaksFromPcmFile(pcmFile, totalOutFrames, barBuckets.size)
        DecodedAudioMetadata(
          durationMs = durationMs,
          waveformPeaks = peaks,
          pcmFileName = pcmFileName,
        )
      } finally {
        runCatching { codec?.stop() }
        runCatching { codec?.release() }
        runCatching { extractor.release() }
      }
    }
  }

  private fun computePeaksFromPcmFile(pcmFile: File, totalFrames: Long, numBars: Int): List<Float> {
    if (!pcmFile.exists() || totalFrames <= 0L) return List(numBars) { 0.1f }
    val peaks = FloatArray(numBars)
    var maxPeak = 0.001f
    val sampleBuf = ByteArray(1024)

    RandomAccessFile(pcmFile, "r").use { raf ->
      for (b in 0 until numBars) {
        val fStart = (b.toLong() * totalFrames) / numBars
        val fEnd = max(fStart + 1L, ((b + 1).toLong() * totalFrames) / numBars)
        val samplesToInspect = min(64L, fEnd - fStart).toInt()
        val bytePos = fStart * AudioClipMixer.BYTES_PER_FRAME
        raf.seek(bytePos)
        val wantBytes = min(sampleBuf.size, samplesToInspect * AudioClipMixer.BYTES_PER_FRAME)
        val read = raf.read(sampleBuf, 0, wantBytes)
        var peak = 0f
        val bb = ByteBuffer.wrap(sampleBuf, 0, max(0, read)).order(ByteOrder.LITTLE_ENDIAN)
        while (bb.remaining() >= 4) {
          val l = abs(bb.short.toInt()) / 32768f
          val r = abs(bb.short.toInt()) / 32768f
          val m = max(l, r)
          if (m > peak) peak = m
        }
        peaks[b] = peak
        if (peak > maxPeak) maxPeak = peak
      }
    }
    return peaks.map { (it / maxPeak).coerceIn(0.06f, 1f) }
  }
}

/**
 * Synchronized real-time AudioTrack mixer for timeline playback preview.
 */
class AudioPlaybackEngine {
  private var streamJob: Job? = null

  @Volatile
  private var latestClips: List<AudioTrackClip> = emptyList()

  @Volatile
  private var latestProjectDir: File? = null

  @Volatile
  private var currentTimelineMs: Long = 0L

  @Volatile
  private var playbackSpeed: Float = 1f

  @Volatile
  private var seekRequestedMs: Long? = null

  fun updateClipsAndSpeed(clips: List<AudioTrackClip>, speed: Float) {
    latestClips = clips
    playbackSpeed = speed.coerceIn(0.25f, 4f)
  }

  fun notifySeek(timeMs: Long) {
    currentTimelineMs = timeMs
    seekRequestedMs = timeMs
  }

  fun start(
    scope: CoroutineScope,
    startTimelineMs: Long,
    speed: Float,
    clips: List<AudioTrackClip>,
    projectDir: File,
    getCurrentTimelineMs: () -> Long,
  ) {
    stop()
    latestClips = clips
    latestProjectDir = projectDir
    currentTimelineMs = startTimelineMs
    playbackSpeed = speed.coerceIn(0.25f, 4f)
    seekRequestedMs = null

    if (clips.none { !it.muted && it.volume > 0.001f }) return

    streamJob = scope.launch(Dispatchers.IO) {
      val sampleRate = AudioClipMixer.TARGET_SAMPLE_RATE
      val chunkMs = 40L
      val chunkFrames = ((sampleRate * chunkMs) / 1000L).toInt()
      val minBufBytes = AudioTrack.getMinBufferSize(
        sampleRate,
        AudioFormat.CHANNEL_OUT_STEREO,
        AudioFormat.ENCODING_PCM_16BIT,
      ).coerceAtLeast(chunkFrames * AudioClipMixer.BYTES_PER_FRAME * 2)

      val track = runCatching {
        AudioTrack.Builder()
          .setAudioAttributes(
            AudioAttributes.Builder()
              .setUsage(AudioAttributes.USAGE_MEDIA)
              .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
              .build()
          )
          .setAudioFormat(
            AudioFormat.Builder()
              .setSampleRate(sampleRate)
              .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
              .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
              .build()
          )
          .setBufferSizeInBytes(minBufBytes)
          .setTransferMode(AudioTrack.MODE_STREAM)
          .build()
      }.getOrNull() ?: return@launch

      var cursorMs = startTimelineMs
      val pcmBytes = ByteArray(chunkFrames * AudioClipMixer.BYTES_PER_FRAME)

      try {
        track.play()
        while (isActive) {
          val pendingSeek = seekRequestedMs
          if (pendingSeek != null) {
            seekRequestedMs = null
            cursorMs = pendingSeek
          } else {
            // Keep tight lock-step within 120ms of the visual timeline clock (handles loop restarts too!)
            val visualMs = getCurrentTimelineMs()
            if (abs(visualMs - cursorMs) > 120L) {
              cursorMs = visualMs
            }
          }

          val dir = latestProjectDir
          val audioDir = if (dir != null) File(dir, "audio") else null
          val mixed = if (audioDir != null && latestClips.any { !it.muted && it.volume > 0.001f }) {
            AudioClipMixer.mixWindowFromPcmFiles(
              clips = latestClips,
              audioDir = audioDir,
              windowStartMs = cursorMs,
              frameCount = chunkFrames,
            )
          } else {
            ShortArray(chunkFrames * 2)
          }

          val bb = ByteBuffer.wrap(pcmBytes).order(ByteOrder.LITTLE_ENDIAN)
          for (s in mixed) bb.putShort(s)
          track.write(pcmBytes, 0, pcmBytes.size, AudioTrack.WRITE_BLOCKING)
          cursorMs += (chunkMs * playbackSpeed).toLong().coerceAtLeast(10L)
        }
      } finally {
        runCatching { track.pause() }
        runCatching { track.flush() }
        runCatching { track.release() }
      }
    }
  }

  fun stop() {
    streamJob?.cancel()
    streamJob = null
  }
}
