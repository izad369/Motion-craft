package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.engine.AudioClipMixer
import com.example.engine.AudioProcessor
import com.example.engine.MotionRecorderProcessor
import com.example.engine.SceneRenderer
import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.AspectPreset
import com.example.model.AudioTrackClip
import com.example.model.BackgroundType
import com.example.model.CustomMotionPreset
import com.example.model.CustomSticker
import com.example.model.EasingType
import com.example.model.GradientDirection
import com.example.model.Keyframe
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.ProjectSummary
import com.example.model.SceneBackground
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.model.TextAlignOption
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max

data class ImportedAssetInfo(
  val fileName: String,
  val isGif: Boolean,
  val width: Int,
  val height: Int,
)

@JsonClass(generateAdapter = true)
data class CustomMotionPresetList(
  val presets: List<CustomMotionPreset> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class CustomStickerList(
  val stickers: List<CustomSticker> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class ProjectSummaryList(
  val lastOpenedId: String? = null,
  val darkTheme: Boolean = true,
  val languageCode: String = "auto",
  val hasCompletedTutorial: Boolean = false,
)

object MotionCraftSerializer {
  val moshi: Moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()

  val projectAdapter = moshi.adapter(SceneProject::class.java)
  val summaryAdapter = moshi.adapter(ProjectSummaryList::class.java)
  val customPresetListAdapter = moshi.adapter(CustomMotionPresetList::class.java)
  val customStickerListAdapter = moshi.adapter(CustomStickerList::class.java)

  fun projectToJson(project: SceneProject): String = projectAdapter.toJson(project)
  fun projectFromJson(json: String): SceneProject? = runCatching { projectAdapter.fromJson(json) }.getOrNull()

  fun customPresetsToJson(list: List<CustomMotionPreset>): String =
    customPresetListAdapter.toJson(CustomMotionPresetList(list))

  fun customPresetsFromJson(json: String): List<CustomMotionPreset> =
    runCatching { customPresetListAdapter.fromJson(json)?.presets }.getOrNull() ?: emptyList()

  fun customStickersToJson(list: List<CustomSticker>): String =
    customStickerListAdapter.toJson(CustomStickerList(list))

  fun customStickersFromJson(json: String): List<CustomSticker> =
    runCatching { customStickerListAdapter.fromJson(json)?.stickers }.getOrNull() ?: emptyList()
}

class ProjectRepository(
  private val context: Context,
) {
  private val projectsRoot: File
    get() = File(context.filesDir, "projects").apply { mkdirs() }

  private val prefsFile: File
    get() = File(context.filesDir, "studio_prefs.json")

  private val customPresetsFile: File
    get() = File(context.filesDir, "custom_presets.json")

  val customStickersDir: File
    get() = File(context.filesDir, "custom_stickers").apply { mkdirs() }

  private val customStickersIndexFile: File
    get() = File(customStickersDir, "stickers.json")

  fun getProjectDir(projectId: String): File =
    File(projectsRoot, projectId).apply {
      mkdirs()
      File(this, "assets").mkdirs()
      File(this, "audio").mkdirs()
    }

  suspend fun loadPreferences(): ProjectSummaryList = withContext(Dispatchers.IO) {
    if (!prefsFile.exists()) return@withContext ProjectSummaryList()
    runCatching { MotionCraftSerializer.summaryAdapter.fromJson(prefsFile.readText()) }.getOrNull() ?: ProjectSummaryList()
  }

  suspend fun savePreferences(prefs: ProjectSummaryList) = withContext(Dispatchers.IO) {
    runCatching { prefsFile.writeText(MotionCraftSerializer.summaryAdapter.toJson(prefs)) }
  }

  // --- Custom Motion Presets Library ---

  suspend fun loadCustomPresets(): List<CustomMotionPreset> = withContext(Dispatchers.IO) {
    if (!customPresetsFile.exists()) return@withContext emptyList()
    MotionCraftSerializer.customPresetsFromJson(customPresetsFile.readText())
      .sortedByDescending { it.createdAt }
  }

  suspend fun saveCustomPresets(presets: List<CustomMotionPreset>) = withContext(Dispatchers.IO) {
    val tmp = File(context.filesDir, "custom_presets.json.tmp")
    tmp.writeText(MotionCraftSerializer.customPresetsToJson(presets))
    tmp.renameTo(customPresetsFile)
  }

  // --- Custom Sticker Library ---

  suspend fun loadCustomStickers(): List<CustomSticker> = withContext(Dispatchers.IO) {
    if (!customStickersIndexFile.exists()) return@withContext emptyList()
    MotionCraftSerializer.customStickersFromJson(customStickersIndexFile.readText())
      .filter { File(customStickersDir, it.fileName).exists() }
      .sortedByDescending { it.createdAt }
  }

  suspend fun saveCustomStickers(stickers: List<CustomSticker>) = withContext(Dispatchers.IO) {
    val tmp = File(customStickersDir, "stickers.json.tmp")
    tmp.writeText(MotionCraftSerializer.customStickersToJson(stickers))
    tmp.renameTo(customStickersIndexFile)
  }

  suspend fun importCustomSticker(uri: Uri, preferredName: String? = null): Result<CustomSticker> = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.contentResolver
      val mime = resolver.getType(uri) ?: ""
      val origName = queryFileName(uri) ?: "Sticker"
      val baseName = (preferredName ?: origName.substringBeforeLast('.')).trim().ifBlank { "Custom Sticker" }
      val isWebp = mime.contains("webp", ignoreCase = true) || origName.endsWith(".webp", ignoreCase = true)
      val ext = if (isWebp) "webp" else "png"
      val fileName = "sticker_${UUID.randomUUID().toString().take(8)}.$ext"
      val destFile = File(customStickersDir, fileName)

      resolver.openInputStream(uri)?.use { inp ->
        FileOutputStream(destFile).use { out -> inp.copyTo(out) }
      } ?: error("Cannot read selected sticker file")

      val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(destFile.absolutePath, opts)
      require(opts.outWidth > 0 && opts.outHeight > 0) { "Invalid image file for sticker" }

      var finalW = opts.outWidth
      var finalH = opts.outHeight
      var finalFileName = fileName

      // Downscale oversized stickers cleanly while preserving full ARGB alpha channel
      if (max(finalW, finalH) > 1024) {
        val decoded = BitmapFactory.decodeFile(
          destFile.absolutePath,
          BitmapFactory.Options().apply { inPreferredConfig = Bitmap.Config.ARGB_8888 },
        )
        if (decoded != null) {
          val scale = 1024f / max(decoded.width, decoded.height).toFloat()
          finalW = (decoded.width * scale).toInt().coerceAtLeast(1)
          finalH = (decoded.height * scale).toInt().coerceAtLeast(1)
          val scaled = Bitmap.createScaledBitmap(decoded, finalW, finalH, true)
          val pngName = "sticker_${UUID.randomUUID().toString().take(8)}.png"
          val pngFile = File(customStickersDir, pngName)
          FileOutputStream(pngFile).use { fos ->
            scaled.compress(Bitmap.CompressFormat.PNG, 100, fos)
          }
          scaled.recycle()
          decoded.recycle()
          destFile.delete()
          finalFileName = pngName
        }
      }

      val sticker = CustomSticker(
        name = baseName.take(28),
        fileName = finalFileName,
        width = finalW,
        height = finalH,
      )
      val updated = listOf(sticker) + loadCustomStickers()
      saveCustomStickers(updated)
      sticker
    }
  }

  suspend fun deleteCustomStickerFile(fileName: String) = withContext(Dispatchers.IO) {
    runCatching { File(customStickersDir, fileName).delete() }
    Unit
  }

  // --- Audio Import ---

  suspend fun importAudioToProject(projectId: String, uri: Uri): Result<AudioTrackClip> = withContext(Dispatchers.IO) {
    runCatching {
      val resolver = context.contentResolver
      val mime = resolver.getType(uri) ?: ""
      val origName = queryFileName(uri) ?: "Audio Clip"
      val ext = when {
        mime.contains("mpeg", true) || origName.endsWith(".mp3", true) -> "mp3"
        mime.contains("wav", true) || origName.endsWith(".wav", true) -> "wav"
        mime.contains("aac", true) || origName.endsWith(".aac", true) -> "aac"
        mime.contains("mp4", true) || origName.endsWith(".m4a", true) -> "m4a"
        mime.contains("ogg", true) || origName.endsWith(".ogg", true) -> "ogg"
        else -> origName.substringAfterLast('.', "m4a").take(6)
      }
      val audioDir = File(getProjectDir(projectId), "audio").apply { mkdirs() }
      val destName = "audio_${UUID.randomUUID().toString().take(8)}.$ext"
      val destFile = File(audioDir, destName)

      resolver.openInputStream(uri)?.use { inp ->
        FileOutputStream(destFile).use { out -> inp.copyTo(out) }
      } ?: error("Cannot open selected audio file")

      val decoded = AudioProcessor.decodeAudioAsset(destFile, audioDir, destName).getOrElse { err ->
        destFile.delete()
        throw err
      }

      val cleanName = origName.substringBeforeLast('.').trim().ifBlank { "Audio Track" }.take(28)
      AudioTrackClip(
        name = cleanName,
        assetFileName = destName,
        durationMs = decoded.durationMs,
        timelineStartMs = 0L,
        trimStartMs = 0L,
        trimEndMs = decoded.durationMs,
        volume = 1f,
        muted = false,
        waveformPeaks = decoded.waveformPeaks,
      )
    }
  }

  // --- Projects CRUD ---

  suspend fun listRecentProjects(): List<ProjectSummary> = withContext(Dispatchers.IO) {
    val dirs = projectsRoot.listFiles { f -> f.isDirectory } ?: return@withContext emptyList()
    dirs.mapNotNull { dir ->
      val jsonFile = File(dir, "project.json")
      if (!jsonFile.exists()) return@mapNotNull null
      runCatching {
        val p = MotionCraftSerializer.projectFromJson(jsonFile.readText()) ?: return@mapNotNull null
        val thumb = File(dir, "thumbnail.png")
        ProjectSummary(
          id = p.id,
          name = p.name,
          updatedAt = p.updatedAt,
          canvasWidth = p.canvasWidth,
          canvasHeight = p.canvasHeight,
          durationMs = p.durationMs,
          objectCount = p.objects.size,
          thumbnailFileName = if (thumb.exists()) thumb.absolutePath else null,
        )
      }.getOrNull()
    }.sortedByDescending { it.updatedAt }
  }

  suspend fun saveProject(
    project: SceneProject,
    renderer: SceneRenderer? = null,
  ): SceneProject = withContext(Dispatchers.IO) {
    val updated = project.copy(updatedAt = System.currentTimeMillis())
    val dir = getProjectDir(updated.id)
    val jsonFile = File(dir, "project.json")
    val tmpFile = File(dir, "project.json.tmp")
    tmpFile.writeText(MotionCraftSerializer.projectToJson(updated))
    tmpFile.renameTo(jsonFile)

    if (renderer != null) {
      runCatching {
        val thumbW = 320
        val thumbH = ((320f * updated.canvasHeight) / updated.canvasWidth).toInt().coerceIn(120, 480)
        val bmp = renderer.renderToBitmap(
          project = updated,
          projectDir = dir,
          timeMs = 0L,
          outWidth = thumbW,
          outHeight = thumbH,
          drawTransparentCheckerboard = true,
        )
        FileOutputStream(File(dir, "thumbnail.png")).use { fos ->
          bmp.compress(Bitmap.CompressFormat.PNG, 90, fos)
        }
        bmp.recycle()
      }
    }

    // Always maintain native .mcn binary container inside project folder
    runCatching {
      val mcnBytes = packageProjectToMcnBytes(updated, password = null)
      val mcnFile = File(dir, "project.mcn")
      val mcnTmp = File(dir, "project.mcn.tmp")
      mcnTmp.writeBytes(mcnBytes)
      mcnTmp.renameTo(mcnFile)
    }

    val prefs = loadPreferences()
    savePreferences(prefs.copy(lastOpenedId = updated.id))
    updated
  }

  private fun packageProjectToMcnBytes(
    project: SceneProject,
    password: String? = null,
  ): ByteArray {
    val dir = getProjectDir(project.id)
    val assetsMap = linkedMapOf<String, ByteArray>()
    File(dir, "assets").listFiles()?.forEach { f ->
      if (f.isFile && !f.name.endsWith(".tmp")) {
        assetsMap[f.name] = f.readBytes()
      }
    }
    val audioMap = linkedMapOf<String, ByteArray>()
    File(dir, "audio").listFiles()?.forEach { f ->
      if (f.isFile && !f.name.endsWith(".tmp")) {
        audioMap[f.name] = f.readBytes()
      }
    }
    val stickerMap = linkedMapOf<String, ByteArray>()
    project.objects.mapNotNull { it.customStickerFileName }.distinct().forEach { stickerName ->
      val f = File(customStickersDir, stickerName)
      if (f.isFile) {
        stickerMap[stickerName] = f.readBytes()
      }
    }
    val thumbFile = File(dir, "thumbnail.png")
    val thumbBytes = if (thumbFile.isFile) thumbFile.readBytes() else null

    return McnArchiveCodec.encode(
      project = project,
      assets = assetsMap,
      audioFiles = audioMap,
      customStickers = stickerMap,
      thumbnailBytes = thumbBytes,
      password = password,
    )
  }

  suspend fun exportMcnToUri(
    project: SceneProject,
    destUri: Uri,
    password: String? = null,
    renderer: SceneRenderer? = null,
  ): Result<Long> = withContext(Dispatchers.IO) {
    runCatching {
      val saved = saveProject(project, renderer)
      val bytes = packageProjectToMcnBytes(saved, password = password)
      context.contentResolver.openOutputStream(destUri)?.use { out ->
        out.write(bytes)
        out.flush()
      } ?: error("Unable to open output stream for .mcn export")
      bytes.size.toLong()
    }
  }

  suspend fun inspectMcnUri(sourceUri: Uri): McnArchiveCodec.McnHeaderInspection = withContext(Dispatchers.IO) {
    runCatching {
      val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
        ?: return@withContext McnArchiveCodec.McnHeaderInspection.Corrupted("Cannot read .mcn file.")
      McnArchiveCodec.inspectHeader(bytes)
    }.getOrElse {
      McnArchiveCodec.McnHeaderInspection.Corrupted(it.message ?: "Failed to read .mcn file.")
    }
  }

  suspend fun importMcnFromUri(
    sourceUri: Uri,
    password: String? = null,
    renderer: SceneRenderer? = null,
  ): McnArchiveCodec.McnDecodeResult = withContext(Dispatchers.IO) {
    val bytes = runCatching {
      context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
    }.getOrNull() ?: return@withContext McnArchiveCodec.McnDecodeResult.Corrupted("Cannot open .mcn file.")

    when (val decoded = McnArchiveCodec.decode(bytes, password)) {
      is McnArchiveCodec.McnDecodeResult.Success -> {
        val payload = decoded.payload
        // Assign a fresh ID when importing so existing workspace projects aren't clobbered
        val importedId = UUID.randomUUID().toString()
        val dir = getProjectDir(importedId)
        val assetsDir = File(dir, "assets").apply { mkdirs() }
        val audioDir = File(dir, "audio").apply { mkdirs() }

        payload.assets.forEach { (name, data) ->
          File(assetsDir, name).writeBytes(data)
        }
        payload.audioFiles.forEach { (name, data) ->
          File(audioDir, name).writeBytes(data)
        }
        // Ensure PCM cache exists for every imported audio clip if only raw audio was packaged
        for (clip in payload.project.audioClips) {
          val rawFile = File(audioDir, clip.assetFileName)
          val pcmFile = File(audioDir, AudioClipMixer.pcmCacheNameFor(clip.assetFileName))
          if (rawFile.exists() && !pcmFile.exists()) {
            AudioProcessor.decodeAudioAsset(rawFile, audioDir, clip.assetFileName)
          }
        }
        // Unpack and register any referenced custom stickers
        if (payload.customStickers.isNotEmpty()) {
          val existingStickers = loadCustomStickers().toMutableList()
          payload.customStickers.forEach { (name, data) ->
            val destSticker = File(customStickersDir, name)
            if (!destSticker.exists()) {
              destSticker.writeBytes(data)
            }
            if (existingStickers.none { it.fileName == name }) {
              val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
              BitmapFactory.decodeFile(destSticker.absolutePath, bounds)
              existingStickers.add(
                0,
                CustomSticker(
                  name = name.substringBeforeLast('.').take(28),
                  fileName = name,
                  width = bounds.outWidth.coerceAtLeast(64),
                  height = bounds.outHeight.coerceAtLeast(64),
                )
              )
            }
          }
          saveCustomStickers(existingStickers)
        }

        payload.thumbnailBytes?.let { tb ->
          File(dir, "thumbnail.png").writeBytes(tb)
        }

        val importedProject = payload.project.copy(
          id = importedId,
          updatedAt = System.currentTimeMillis(),
        )
        val finalized = saveProject(importedProject, renderer)
        McnArchiveCodec.McnDecodeResult.Success(payload.copy(project = finalized))
      }
      else -> decoded
    }
  }

  suspend fun loadProject(projectId: String): SceneProject? = withContext(Dispatchers.IO) {
    val dir = getProjectDir(projectId)
    val jsonFile = File(dir, "project.json")
    if (jsonFile.exists()) {
      val parsed = MotionCraftSerializer.projectFromJson(jsonFile.readText())
      if (parsed != null) return@withContext parsed
    }
    // Fall back to project.mcn if project.json is missing/damaged
    val mcnFile = File(dir, "project.mcn")
    if (mcnFile.exists()) {
      val res = McnArchiveCodec.decode(mcnFile.readBytes())
      if (res is McnArchiveCodec.McnDecodeResult.Success) {
        return@withContext res.payload.project
      }
    }
    null
  }

  suspend fun duplicateProject(
    source: SceneProject,
    newName: String = "${source.name} Copy",
    renderer: SceneRenderer? = null,
  ): SceneProject = withContext(Dispatchers.IO) {
    val newId = UUID.randomUUID().toString()
    val srcDir = getProjectDir(source.id)
    val dstDir = getProjectDir(newId)
    listOf("assets", "audio").forEach { sub ->
      val srcSub = File(srcDir, sub)
      val dstSub = File(dstDir, sub).apply { mkdirs() }
      if (srcSub.exists()) {
        srcSub.listFiles()?.forEach { f ->
          if (f.isFile) f.copyTo(File(dstSub, f.name), overwrite = true)
        }
      }
    }
    val copy = source.copy(
      id = newId,
      name = newName,
      createdAt = System.currentTimeMillis(),
      updatedAt = System.currentTimeMillis(),
    )
    saveProject(copy, renderer)
  }

  suspend fun deleteProject(projectId: String) = withContext(Dispatchers.IO) {
    File(projectsRoot, projectId).deleteRecursively()
  }

  suspend fun importUriToProject(projectId: String, uri: Uri): ImportedAssetInfo? = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: ""
    val origName = queryFileName(uri) ?: "asset_${System.currentTimeMillis()}"
    val isGif = mime.equals("image/gif", ignoreCase = true) || origName.endsWith(".gif", ignoreCase = true)
    val ext = when {
      isGif -> "gif"
      mime.contains("png", true) || origName.endsWith(".png", true) -> "png"
      mime.contains("webp", true) || origName.endsWith(".webp", true) -> "webp"
      else -> "jpg"
    }
    val destName = "asset_${UUID.randomUUID().toString().take(8)}.$ext"
    val destFile = File(File(getProjectDir(projectId), "assets"), destName)

    resolver.openInputStream(uri)?.use { inp ->
      FileOutputStream(destFile).use { out -> inp.copyTo(out) }
    } ?: return@withContext null

    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(destFile.absolutePath, bounds)
    val w = bounds.outWidth.takeIf { it > 0 } ?: 320
    val h = bounds.outHeight.takeIf { it > 0 } ?: 320

    ImportedAssetInfo(fileName = destName, isGif = isGif, width = w, height = h)
  }

  private fun queryFileName(uri: Uri): String? {
    return runCatching {
      context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
        if (c.moveToFirst()) c.getString(0) else null
      }
    }.getOrNull()
  }

  fun createBlankProject(
    name: String = "Untitled Scene",
    preset: AspectPreset = AspectPreset.LANDSCAPE_16_9,
    width: Int = preset.defaultWidth,
    height: Int = preset.defaultHeight,
    durationMs: Long = 6000L,
    fps: Int = 30,
  ): SceneProject {
    return SceneProject(
      name = name,
      canvasWidth = width.coerceIn(240, 3840),
      canvasHeight = height.coerceIn(240, 3840),
      aspectPreset = preset,
      durationMs = durationMs.coerceIn(1000L, 120_000L),
      fps = fps,
      background = SceneBackground(
        type = BackgroundType.GRADIENT,
        gradientStartColor = 0xFF0F172A.toInt(),
        gradientEndColor = 0xFF1E293B.toInt(),
        gradientDirection = GradientDirection.DIAGONAL_TL_BR,
      ),
      objects = emptyList(),
    )
  }

  fun createStarterDemoProject(): SceneProject {
    val w = 1280
    val h = 720
    val planet = SceneObject(
      name = "Ringed Planet",
      type = ObjectType.STICKER,
      stickerKind = StickerKind.PLANET,
      x = 980f,
      y = 210f,
      width = 170f,
      height = 170f,
      fillColor = 0xFF818CF8.toInt(),
      strokeColor = 0xFF38BDF8.toInt(),
      zIndex = 0,
    ).let { obj ->
      obj.copy(
        track = AnimationTrack(
          keyframes = MotionRecorderProcessor.generatePresetKeyframes(
            obj, AnimationPreset.FLOATING, 0L, 2500L, w, h
          ),
          loopMode = LoopMode.PING_PONG,
        )
      )
    }

    val rocket = SceneObject(
      name = "Hero Rocket",
      type = ObjectType.STICKER,
      stickerKind = StickerKind.ROCKET,
      x = 290f,
      y = 430f,
      width = 190f,
      height = 190f,
      rotation = 32f,
      fillColor = 0xFFFF3B5C.toInt(),
      strokeColor = 0xFF38BDF8.toInt(),
      zIndex = 1,
    ).let { obj ->
      obj.copy(
        track = AnimationTrack(
          keyframes = listOf(
            Keyframe(timeMs = 0L, property = KeyframeProperty.X, value = 240f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 0L, property = KeyframeProperty.Y, value = 480f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 0L, property = KeyframeProperty.ROTATION, value = 36f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 1800L, property = KeyframeProperty.X, value = 640f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 1800L, property = KeyframeProperty.Y, value = 290f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 1800L, property = KeyframeProperty.ROTATION, value = 48f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 3600L, property = KeyframeProperty.X, value = 1040f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 3600L, property = KeyframeProperty.Y, value = 420f, easing = EasingType.SMOOTH),
            Keyframe(timeMs = 3600L, property = KeyframeProperty.ROTATION, value = 20f, easing = EasingType.SMOOTH),
          ),
          loopMode = LoopMode.PING_PONG,
        )
      )
    }

    val badge = SceneObject(
      name = "Accent Pill",
      type = ObjectType.SHAPE,
      shapeKind = ShapeKind.ROUNDED_RECT,
      x = 640f,
      y = 560f,
      width = 480f,
      height = 90f,
      fillColor = 0x3338BDF8,
      strokeColor = 0xFF38BDF8.toInt(),
      strokeWidth = 3f,
      cornerRadius = 45f,
      zIndex = 2,
    )

    val title = SceneObject(
      name = "Headline Text",
      type = ObjectType.TEXT,
      text = "Tap Record & Move Objects!",
      fontId = "space_grotesk",
      fontSize = 36f,
      isBold = true,
      textColor = 0xFFFFFFFF.toInt(),
      textAlign = TextAlignOption.CENTER,
      x = 640f,
      y = 560f,
      width = 450f,
      height = 70f,
      zIndex = 3,
    )

    return SceneProject(
      name = "Space Launch Demo",
      canvasWidth = w,
      canvasHeight = h,
      aspectPreset = AspectPreset.LANDSCAPE_16_9,
      durationMs = 6000L,
      fps = 30,
      background = SceneBackground(
        type = BackgroundType.IMAGE,
        builtInDrawableName = "img_bg_space_nebula",
        imageOpacity = 1f,
      ),
      objects = listOf(planet, rocket, badge, title),
    )
  }
}
