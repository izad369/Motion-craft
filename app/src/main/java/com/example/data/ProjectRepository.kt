package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import com.example.engine.SceneRenderer
import com.example.model.AnimationPreset
import com.example.model.AnimationTrack
import com.example.model.AspectPreset
import com.example.model.BackgroundType
import com.example.model.GradientDirection
import com.example.model.LoopMode
import com.example.model.ObjectType
import com.example.model.SceneBackground
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.model.TextAlignOption
import com.example.engine.MotionRecorderProcessor
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

data class ImportedAssetInfo(
  val fileName: String,
  val isGif: Boolean,
  val width: Int,
  val height: Int,
)

class ProjectRepository(
  private val context: Context,
) {
  private val moshi = Moshi.Builder()
    .addLast(KotlinJsonAdapterFactory())
    .build()
  private val projectAdapter = moshi.adapter(SceneProject::class.java)
  private val summaryAdapter = moshi.adapter(ProjectSummaryList::class.java)

  @com.squareup.moshi.JsonClass(generateAdapter = true)
  data class ProjectSummaryList(
    val lastOpenedId: String? = null,
    val darkTheme: Boolean = true,
  )

  private val projectsRoot: File
    get() = File(context.filesDir, "projects").apply { mkdirs() }

  private val prefsFile: File
    get() = File(context.filesDir, "studio_prefs.json")

  fun getProjectDir(projectId: String): File =
    File(projectsRoot, projectId).apply {
      mkdirs()
      File(this, "assets").mkdirs()
    }

  suspend fun loadPreferences(): ProjectSummaryList = withContext(Dispatchers.IO) {
    if (!prefsFile.exists()) return@withContext ProjectSummaryList()
    runCatching { summaryAdapter.fromJson(prefsFile.readText()) }.getOrNull() ?: ProjectSummaryList()
  }

  suspend fun savePreferences(prefs: ProjectSummaryList) = withContext(Dispatchers.IO) {
    runCatching { prefsFile.writeText(summaryAdapter.toJson(prefs)) }
  }

  suspend fun listRecentProjects(): List<com.example.model.ProjectSummary> = withContext(Dispatchers.IO) {
    val dirs = projectsRoot.listFiles { f -> f.isDirectory } ?: return@withContext emptyList()
    dirs.mapNotNull { dir ->
      val jsonFile = File(dir, "project.json")
      if (!jsonFile.exists()) return@mapNotNull null
      runCatching {
        val p = projectAdapter.fromJson(jsonFile.readText()) ?: return@mapNotNull null
        val thumb = File(dir, "thumbnail.png")
        com.example.model.ProjectSummary(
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
    tmpFile.writeText(projectAdapter.toJson(updated))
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
    runCatching { projectAdapter.fromJson(file.readText()) }.getOrNull()
  }

  suspend fun duplicateProject(
    source: SceneProject,
    newName: String = "${source.name} Copy",
    renderer: SceneRenderer? = null,
  ): SceneProject = withContext(Dispatchers.IO) {
    val newId = UUID.randomUUID().toString()
    val srcDir = getProjectDir(source.id)
    val dstDir = getProjectDir(newId)
    val srcAssets = File(srcDir, "assets")
    val dstAssets = File(dstDir, "assets")
    if (srcAssets.exists()) {
      srcAssets.listFiles()?.forEach { f ->
        if (f.isFile) f.copyTo(File(dstAssets, f.name), overwrite = true)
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
            com.example.model.Keyframe(timeMs = 0L, property = com.example.model.KeyframeProperty.X, value = 240f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 0L, property = com.example.model.KeyframeProperty.Y, value = 480f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 0L, property = com.example.model.KeyframeProperty.ROTATION, value = 36f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 1800L, property = com.example.model.KeyframeProperty.X, value = 640f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 1800L, property = com.example.model.KeyframeProperty.Y, value = 290f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 1800L, property = com.example.model.KeyframeProperty.ROTATION, value = 48f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 3600L, property = com.example.model.KeyframeProperty.X, value = 1040f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 3600L, property = com.example.model.KeyframeProperty.Y, value = 420f, easing = com.example.model.EasingType.SMOOTH),
            com.example.model.Keyframe(timeMs = 3600L, property = com.example.model.KeyframeProperty.ROTATION, value = 20f, easing = com.example.model.EasingType.SMOOTH),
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
