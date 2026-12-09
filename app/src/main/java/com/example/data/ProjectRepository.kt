package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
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

    val prefs = loadPreferences()
    savePreferences(prefs.copy(lastOpenedId = updated.id))
    updated
  }

  suspend fun loadProject(projectId: String): SceneProject? = withContext(Dispatchers.IO) {
    val file = File(getProjectDir(projectId), "project.json")
    if (!file.exists()) return@withContext null
    MotionCraftSerializer.projectFromJson(file.readText())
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
