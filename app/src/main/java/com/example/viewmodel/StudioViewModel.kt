package com.example.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.McnArchiveCodec
import com.example.data.ProjectRepository
import com.example.engine.AnimationEvaluator
import com.example.engine.AssetCache
import com.example.engine.AudioPlaybackEngine
import com.example.engine.EvaluatedTransform
import com.example.engine.ExportResult
import com.example.engine.GifExportConfig
import com.example.engine.MediaExporter
import com.example.engine.MotionRecorderProcessor
import com.example.engine.MotionSample
import com.example.engine.Mp4ExportConfig
import com.example.engine.SceneRenderer
import com.example.i18n.AppLanguage
import com.example.i18n.LocaleResolver
import com.example.i18n.StringsProvider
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
import com.example.model.NormalizedPoint
import com.example.model.ObjectType
import com.example.model.ProjectSummary
import com.example.model.SceneBackground
import com.example.model.SceneObject
import com.example.model.SceneProject
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.model.TextAlignOption
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

enum class RecordingState {
  IDLE,
  RECORDING,
  PAUSED,
}

enum class CanvasToolMode {
  SELECT,
  PAN,
  CROP,
  DRAW_PATH,
}

enum class AlignAction {
  LEFT, CENTER_H, RIGHT, TOP, MIDDLE_V, BOTTOM, DISTRIBUTE_H, DISTRIBUTE_V
}

enum class InspectorTab(val label: String) {
  PROPERTIES("Properties"),
  ANIMATE("Animate"),
  SCENE("Scene"),
}

data class ExportUiState(
  val isExporting: Boolean = false,
  val progress: Float = 0f,
  val statusMessage: String = "",
  val result: ExportResult? = null,
  val errorMessage: String? = null,
)

data class StudioUiState(
  val project: SceneProject = SceneProject(),
  val selectedObjectIds: Set<String> = emptySet(),
  val multiSelectMode: Boolean = false,
  val currentTimeMs: Long = 0L,
  val isPlaying: Boolean = false,
  val loopPlayback: Boolean = true,
  val playbackSpeed: Float = 1f,
  val recordingState: RecordingState = RecordingState.IDLE,
  val recordingElapsedMs: Long = 0L,
  val recordingObjectId: String? = null,
  val liveRecordingTransform: EvaluatedTransform? = null,
  val recordedMotionPathPreview: List<NormalizedPoint> = emptyList(),
  val autoKeyframeEnabled: Boolean = false,
  val selectedEasing: EasingType = EasingType.EASE_IN_OUT,
  val selectedKeyframeTimeMs: Long? = null,
  val canvasToolMode: CanvasToolMode = CanvasToolMode.SELECT,
  val canvasZoom: Float = 1f,
  val canvasPanX: Float = 0f,
  val canvasPanY: Float = 0f,
  val showGrid: Boolean = true,
  val snapToGrid: Boolean = false,
  val snapToGuides: Boolean = true,
  val gridSizePx: Float = 40f,
  val darkTheme: Boolean = true,
  val appLanguagePref: AppLanguage = AppLanguage.AUTO,
  val resolvedLanguage: AppLanguage = AppLanguage.EN,
  val hasCompletedTutorial: Boolean = false,
  val showTutorial: Boolean = false,
  val currentTutorialStep: Int = 0,
  val pendingEncryptedMcnUri: String? = null,
  val mcnPasswordError: String? = null,
  val showLeftPanel: Boolean = true,
  val showRightPanel: Boolean = true,
  val showTimeline: Boolean = true,
  val leftPanelWidthDp: Float = 252f,
  val rightPanelWidthDp: Float = 296f,
  val timelineHeightDp: Float = 228f,
  val timelinePixelsPerSecond: Float = 110f,
  val activeInspectorTab: InspectorTab = InspectorTab.PROPERTIES,
  val customPathDraft: List<NormalizedPoint> = emptyList(),
  val recentProjects: List<ProjectSummary> = emptyList(),
  val customPresets: List<CustomMotionPreset> = emptyList(),
  val customStickers: List<CustomSticker> = emptyList(),
  val selectedAudioClipId: String? = null,
  val isImportingAudio: Boolean = false,
  val insertAtPlayhead: Boolean = false,
  val canUndo: Boolean = false,
  val canRedo: Boolean = false,
  val lastSavedAt: Long? = null,
  val statusBanner: String? = null,
  val exportState: ExportUiState = ExportUiState(),
) {
  val primarySelectedObject: SceneObject?
    get() = selectedObjectIds.firstOrNull()?.let { id -> project.objects.firstOrNull { it.id == id } }

  val selectedObjects: List<SceneObject>
    get() = project.objects.filter { it.id in selectedObjectIds }

  val selectedAudioClip: AudioTrackClip?
    get() = selectedAudioClipId?.let { id -> project.audioClips.firstOrNull { it.id == id } }
}

class StudioViewModel(application: Application) : AndroidViewModel(application) {

  val repository = ProjectRepository(application)
  val assetCache = AssetCache(application)
  val renderer = SceneRenderer(application, assetCache)
  val exporter = MediaExporter(application, renderer)
  private val audioPlayer = AudioPlaybackEngine()

  private val _uiState = MutableStateFlow(StudioUiState())
  val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

  private val undoStack = ArrayDeque<SceneProject>()
  private val redoStack = ArrayDeque<SceneProject>()

  private var playbackJob: Job? = null
  private var recordingJob: Job? = null
  private var autoSaveJob: Job? = null
  private var exportJob: Job? = null
  private var bannerJob: Job? = null

  private val recordedSamples = mutableListOf<MotionSample>()
  private var recordStartTimelineMs: Long = 0L
  private var preRecordBackupObject: SceneObject? = null
  private var lastRecordedObjectId: String? = null

  init {
    viewModelScope.launch {
      val prefs = repository.loadPreferences()
      val sysLocales = LocaleResolver.getSystemLocaleTags(getApplication())
      val langPref = AppLanguage.fromCode(prefs.languageCode)
      val resolvedLang = LocaleResolver.resolveLanguage(prefs.languageCode, sysLocales)
      val recent = repository.listRecentProjects()
      val presets = repository.loadCustomPresets()
      val stickers = repository.loadCustomStickers()
      val initialProject = prefs.lastOpenedId?.let { repository.loadProject(it) }
        ?: recent.firstOrNull()?.let { repository.loadProject(it.id) }
        ?: repository.saveProject(repository.createStarterDemoProject(), renderer)

      val refreshedRecent = repository.listRecentProjects()
      val firstSel = initialProject.objects.firstOrNull { it.type != ObjectType.GROUP }?.id
      _uiState.update {
        it.copy(
          project = initialProject,
          darkTheme = prefs.darkTheme,
          appLanguagePref = langPref,
          resolvedLanguage = resolvedLang,
          hasCompletedTutorial = prefs.hasCompletedTutorial,
          showTutorial = !prefs.hasCompletedTutorial,
          recentProjects = refreshedRecent,
          customPresets = presets,
          customStickers = stickers,
          selectedObjectIds = if (firstSel != null) setOf(firstSel) else emptySet(),
          lastSavedAt = initialProject.updatedAt,
        )
      }
    }
  }

  fun currentProjectDir(): File = repository.getProjectDir(_uiState.value.project.id)

  private fun showBanner(message: String) {
    bannerJob?.cancel()
    _uiState.update { it.copy(statusBanner = message) }
    bannerJob = viewModelScope.launch {
      delay(2800L)
      _uiState.update { it.copy(statusBanner = null) }
    }
  }

  private fun mutateProject(recordUndo: Boolean = true, transform: (SceneProject) -> SceneProject) {
    val current = _uiState.value.project
    val updated = transform(current)
    if (updated == current) return
    if (recordUndo) {
      undoStack.addLast(current)
      while (undoStack.size > 40) undoStack.removeFirst()
      redoStack.clear()
    }
    _uiState.update {
      it.copy(
        project = updated,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
    scheduleAutoSave()
  }

  fun commitSnapshotForDrag(previousProject: SceneProject) {
    if (previousProject == _uiState.value.project) return
    undoStack.addLast(previousProject)
    while (undoStack.size > 40) undoStack.removeFirst()
    redoStack.clear()
    _uiState.update {
      it.copy(canUndo = undoStack.isNotEmpty(), canRedo = redoStack.isNotEmpty())
    }
    scheduleAutoSave()
  }

  fun undo() {
    val prev = undoStack.removeLastOrNull() ?: return
    redoStack.addLast(_uiState.value.project)
    _uiState.update {
      val validIds = it.selectedObjectIds.filter { id -> prev.objects.any { o -> o.id == id } }.toSet()
      it.copy(
        project = prev,
        selectedObjectIds = validIds,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
    scheduleAutoSave()
    showBanner("Undid change")
  }

  fun redo() {
    val next = redoStack.removeLastOrNull() ?: return
    undoStack.addLast(_uiState.value.project)
    _uiState.update {
      val validIds = it.selectedObjectIds.filter { id -> next.objects.any { o -> o.id == id } }.toSet()
      it.copy(
        project = next,
        selectedObjectIds = validIds,
        canUndo = undoStack.isNotEmpty(),
        canRedo = redoStack.isNotEmpty(),
      )
    }
    scheduleAutoSave()
    showBanner("Redid change")
  }

  private fun scheduleAutoSave() {
    autoSaveJob?.cancel()
    autoSaveJob = viewModelScope.launch {
      delay(1600L)
      saveCurrentProject(silent = true)
    }
  }

  fun saveCurrentProject(silent: Boolean = false) {
    viewModelScope.launch {
      val saved = repository.saveProject(_uiState.value.project, renderer)
      val recent = repository.listRecentProjects()
      _uiState.update {
        it.copy(project = saved, recentProjects = recent, lastSavedAt = saved.updatedAt)
      }
      if (!silent) showBanner("Saved \"${saved.name}\"")
    }
  }

  fun saveProjectAs(newName: String) {
    val clean = newName.trim().ifBlank { "Untitled Animation" }
    viewModelScope.launch {
      val saved = repository.duplicateProject(_uiState.value.project, clean, renderer)
      val recent = repository.listRecentProjects()
      undoStack.clear(); redoStack.clear()
      _uiState.update {
        it.copy(
          project = saved,
          recentProjects = recent,
          lastSavedAt = saved.updatedAt,
          canUndo = false,
          canRedo = false,
        )
      }
      showBanner("Saved copy as \"$clean\"")
    }
  }

  fun renameCurrentProject(newName: String) {
    val clean = newName.trim().ifBlank { return }
    mutateProject { it.copy(name = clean) }
    saveCurrentProject(silent = true)
    showBanner("Renamed to \"$clean\"")
  }

  fun createNewProject(
    name: String,
    preset: AspectPreset,
    width: Int,
    height: Int,
    durationMs: Long,
    fps: Int,
    useStarterTemplate: Boolean = false,
  ) {
    stopPlayback()
    cancelRecording()
    viewModelScope.launch {
      val proj = if (useStarterTemplate) {
        repository.createStarterDemoProject().copy(name = name.ifBlank { "Starter Demo" })
      } else {
        repository.createBlankProject(
          name = name.ifBlank { "Untitled Animation" },
          preset = preset,
          width = width,
          height = height,
          durationMs = durationMs,
          fps = fps,
        )
      }
      val saved = repository.saveProject(proj, renderer)
      val recent = repository.listRecentProjects()
      undoStack.clear(); redoStack.clear()
      _uiState.update {
        it.copy(
          project = saved,
          recentProjects = recent,
          selectedObjectIds = saved.objects.firstOrNull()?.let { o -> setOf(o.id) } ?: emptySet(),
          currentTimeMs = 0L,
          canvasZoom = 1f,
          canvasPanX = 0f,
          canvasPanY = 0f,
          canUndo = false,
          canRedo = false,
          lastSavedAt = saved.updatedAt,
        )
      }
      showBanner("Created \"${saved.name}\"")
    }
  }

  fun openProject(projectId: String) {
    stopPlayback()
    cancelRecording()
    viewModelScope.launch {
      repository.saveProject(_uiState.value.project, renderer)
      val loaded = repository.loadProject(projectId) ?: return@launch
      val recent = repository.listRecentProjects()
      undoStack.clear(); redoStack.clear()
      _uiState.update {
        it.copy(
          project = loaded,
          recentProjects = recent,
          selectedObjectIds = loaded.objects.firstOrNull { o -> o.type != ObjectType.GROUP }?.let { o -> setOf(o.id) } ?: emptySet(),
          currentTimeMs = 0L,
          canvasZoom = 1f,
          canvasPanX = 0f,
          canvasPanY = 0f,
          canUndo = false,
          canRedo = false,
          lastSavedAt = loaded.updatedAt,
        )
      }
      showBanner("Opened \"${loaded.name}\"")
    }
  }

  fun duplicateProjectById(projectId: String) {
    viewModelScope.launch {
      val source = if (projectId == _uiState.value.project.id) {
        _uiState.value.project
      } else {
        repository.loadProject(projectId) ?: return@launch
      }
      repository.duplicateProject(source, "${source.name} Copy", renderer)
      val recent = repository.listRecentProjects()
      _uiState.update { it.copy(recentProjects = recent) }
      showBanner("Duplicated project")
    }
  }

  fun deleteProjectById(projectId: String) {
    viewModelScope.launch {
      val isCurrent = projectId == _uiState.value.project.id
      repository.deleteProject(projectId)
      val recent = repository.listRecentProjects()
      if (isCurrent) {
        val next = recent.firstOrNull()?.let { repository.loadProject(it.id) }
          ?: repository.saveProject(repository.createBlankProject("New Animation"), renderer)
        val updatedRecent = repository.listRecentProjects()
        _uiState.update {
          it.copy(
            project = next,
            recentProjects = updatedRecent,
            selectedObjectIds = emptySet(),
            currentTimeMs = 0L,
          )
        }
      } else {
        _uiState.update { it.copy(recentProjects = recent) }
      }
      showBanner("Deleted project")
    }
  }

  // --- Language, Onboarding Tutorial, Theme & Workspace Panels ---

  fun setAppLanguage(language: AppLanguage) {
    val sysLocales = LocaleResolver.getSystemLocaleTags(getApplication())
    val resolved = LocaleResolver.resolveLanguage(language.code, sysLocales)
    _uiState.update { it.copy(appLanguagePref = language, resolvedLanguage = resolved) }
    viewModelScope.launch {
      val prefs = repository.loadPreferences()
      repository.savePreferences(prefs.copy(languageCode = language.code))
    }
    showBanner(resolved.nativeName)
  }

  fun startTutorial() {
    _uiState.update {
      it.copy(
        showTutorial = true,
        currentTutorialStep = 0,
        showLeftPanel = true,
        showRightPanel = true,
        showTimeline = true,
      )
    }
  }

  fun setTutorialStep(stepIndex: Int) {
    val clamped = stepIndex.coerceIn(0, 9)
    _uiState.update { cur ->
      val needLeft = if (clamped == 2) true else cur.showLeftPanel
      val needRight = if (clamped in listOf(3, 5, 6, 7)) true else cur.showRightPanel
      val needTimeline = if (clamped == 4) true else cur.showTimeline
      val targetTab = when (clamped) {
        3 -> InspectorTab.PROPERTIES
        5, 6, 7 -> InspectorTab.ANIMATE
        else -> cur.activeInspectorTab
      }
      cur.copy(
        currentTutorialStep = clamped,
        showLeftPanel = needLeft,
        showRightPanel = needRight,
        showTimeline = needTimeline,
        activeInspectorTab = targetTab,
      )
    }
  }

  fun completeTutorial() {
    _uiState.update { it.copy(showTutorial = false, hasCompletedTutorial = true) }
    viewModelScope.launch {
      val prefs = repository.loadPreferences()
      repository.savePreferences(prefs.copy(hasCompletedTutorial = true))
    }
  }

  // --- Native .mcn Project File Export & Import ---

  fun exportMcnToUri(destUri: Uri, password: String? = null) {
    val strings = StringsProvider.forLanguage(_uiState.value.resolvedLanguage)
    viewModelScope.launch {
      repository.exportMcnToUri(_uiState.value.project, destUri, password, renderer)
        .onSuccess { bytesWritten ->
          val recent = repository.listRecentProjects()
          _uiState.update { it.copy(recentProjects = recent, lastSavedAt = System.currentTimeMillis()) }
          val kb = (bytesWritten / 1024L).coerceAtLeast(1L)
          showBanner("${strings.mcnExportSuccess} (${kb} KB)")
        }
        .onFailure { err ->
          showBanner(err.message ?: strings.mcnCorruptedError)
        }
    }
  }

  fun beginImportMcnFromUri(sourceUri: Uri) {
    val strings = StringsProvider.forLanguage(_uiState.value.resolvedLanguage)
    viewModelScope.launch {
      when (val hdr = repository.inspectMcnUri(sourceUri)) {
        is McnArchiveCodec.McnHeaderInspection.Valid -> {
          if (hdr.isEncrypted) {
            _uiState.update {
              it.copy(pendingEncryptedMcnUri = sourceUri.toString(), mcnPasswordError = null)
            }
          } else {
            executeImportMcn(sourceUri, password = null)
          }
        }
        is McnArchiveCodec.McnHeaderInspection.UnsupportedVersion -> {
          showBanner(strings.mcnUnsupportedVersionError)
        }
        is McnArchiveCodec.McnHeaderInspection.Corrupted -> {
          showBanner("${strings.mcnCorruptedError} (${hdr.reason})")
        }
      }
    }
  }

  fun submitMcnImportPassword(password: String) {
    val uriStr = _uiState.value.pendingEncryptedMcnUri ?: return
    val uri = Uri.parse(uriStr)
    viewModelScope.launch {
      executeImportMcn(uri, password)
    }
  }

  fun dismissMcnPasswordPrompt() {
    _uiState.update { it.copy(pendingEncryptedMcnUri = null, mcnPasswordError = null) }
  }

  private suspend fun executeImportMcn(uri: Uri, password: String?) {
    val strings = StringsProvider.forLanguage(_uiState.value.resolvedLanguage)
    stopPlayback()
    cancelRecording()
    when (val res = repository.importMcnFromUri(uri, password, renderer)) {
      is McnArchiveCodec.McnDecodeResult.Success -> {
        val loaded = res.payload.project
        val recent = repository.listRecentProjects()
        val stickers = repository.loadCustomStickers()
        undoStack.clear(); redoStack.clear()
        _uiState.update {
          it.copy(
            project = loaded,
            recentProjects = recent,
            customStickers = stickers,
            pendingEncryptedMcnUri = null,
            mcnPasswordError = null,
            selectedObjectIds = loaded.objects.firstOrNull { o -> o.type != ObjectType.GROUP }?.let { o -> setOf(o.id) } ?: emptySet(),
            currentTimeMs = 0L,
            canvasZoom = 1f,
            canvasPanX = 0f,
            canvasPanY = 0f,
            canUndo = false,
            canRedo = false,
            lastSavedAt = loaded.updatedAt,
          )
        }
        showBanner("${strings.mcnImportSuccess}: ${loaded.name}")
      }
      is McnArchiveCodec.McnDecodeResult.PasswordRequired -> {
        _uiState.update {
          it.copy(pendingEncryptedMcnUri = uri.toString(), mcnPasswordError = null)
        }
      }
      is McnArchiveCodec.McnDecodeResult.WrongPassword -> {
        _uiState.update {
          it.copy(mcnPasswordError = strings.mcnWrongPasswordError)
        }
      }
      is McnArchiveCodec.McnDecodeResult.UnsupportedVersion -> {
        _uiState.update { it.copy(pendingEncryptedMcnUri = null, mcnPasswordError = null) }
        showBanner(strings.mcnUnsupportedVersionError)
      }
      is McnArchiveCodec.McnDecodeResult.Corrupted -> {
        _uiState.update { it.copy(pendingEncryptedMcnUri = null, mcnPasswordError = null) }
        showBanner("${strings.mcnCorruptedError} (${res.reason})")
      }
    }
  }

  fun onTrimMemory() {
    assetCache.trimToMinimum()
  }

  fun toggleDarkTheme() {
    val next = !_uiState.value.darkTheme
    _uiState.update { it.copy(darkTheme = next) }
    viewModelScope.launch {
      val prefs = repository.loadPreferences()
      repository.savePreferences(prefs.copy(darkTheme = next))
    }
  }

  fun toggleLeftPanel() = _uiState.update { it.copy(showLeftPanel = !it.showLeftPanel) }
  fun toggleRightPanel() = _uiState.update { it.copy(showRightPanel = !it.showRightPanel) }
  fun toggleTimeline() = _uiState.update { it.copy(showTimeline = !it.showTimeline) }

  fun resizeLeftPanel(deltaDp: Float) = _uiState.update {
    it.copy(leftPanelWidthDp = (it.leftPanelWidthDp + deltaDp).coerceIn(190f, 380f))
  }

  fun resizeRightPanel(deltaDp: Float) = _uiState.update {
    it.copy(rightPanelWidthDp = (it.rightPanelWidthDp - deltaDp).coerceIn(220f, 420f))
  }

  fun resizeTimeline(deltaDp: Float) = _uiState.update {
    it.copy(timelineHeightDp = (it.timelineHeightDp - deltaDp).coerceIn(140f, 380f))
  }

  fun setInspectorTab(tab: InspectorTab) = _uiState.update { it.copy(activeInspectorTab = tab) }
  fun setCanvasToolMode(mode: CanvasToolMode) = _uiState.update {
    it.copy(
      canvasToolMode = mode,
      customPathDraft = if (mode == CanvasToolMode.DRAW_PATH) emptyList() else it.customPathDraft,
    )
  }

  fun setGridEnabled(show: Boolean) = _uiState.update { it.copy(showGrid = show) }
  fun setSnapToGrid(snap: Boolean) = _uiState.update { it.copy(snapToGrid = snap) }
  fun setSnapToGuides(snap: Boolean) = _uiState.update { it.copy(snapToGuides = snap) }
  fun toggleMultiSelectMode() = _uiState.update { it.copy(multiSelectMode = !it.multiSelectMode) }

  fun adjustCanvasZoom(factor: Float) = _uiState.update {
    it.copy(canvasZoom = (it.canvasZoom * factor).coerceIn(0.25f, 4f))
  }

  fun panCanvas(dx: Float, dy: Float) = _uiState.update {
    it.copy(canvasPanX = it.canvasPanX + dx, canvasPanY = it.canvasPanY + dy)
  }

  fun resetCanvasView() = _uiState.update {
    it.copy(canvasZoom = 1f, canvasPanX = 0f, canvasPanY = 0f)
  }

  // --- Scene Dimensions & Background ---

  fun updateSceneDimensions(preset: AspectPreset, width: Int, height: Int, durationMs: Long, fps: Int) {
    mutateProject { proj ->
      proj.copy(
        aspectPreset = preset,
        canvasWidth = width.coerceIn(240, 3840),
        canvasHeight = height.coerceIn(240, 3840),
        durationMs = durationMs.coerceIn(1000L, 120_000L),
        fps = fps.coerceIn(12, 60),
      )
    }
    showBanner("Scene updated: ${width}x${height} • ${fps}fps")
  }

  fun updateBackground(transform: (SceneBackground) -> SceneBackground) {
    mutateProject { it.copy(background = transform(it.background)) }
  }

  fun setBackgroundImageFromUri(uri: Uri) {
    viewModelScope.launch {
      val info = repository.importUriToProject(_uiState.value.project.id, uri) ?: return@launch
      updateBackground {
        it.copy(
          type = BackgroundType.IMAGE,
          imageAssetFileName = info.fileName,
          builtInDrawableName = null,
        )
      }
      showBanner("Updated scene background image")
    }
  }

  // --- Adding Objects ---

  fun importMediaObject(uri: Uri) {
    viewModelScope.launch {
      val proj = _uiState.value.project
      val info = repository.importUriToProject(proj.id, uri) ?: run {
        showBanner("Could not import selected media")
        return@launch
      }
      val maxDim = min(proj.canvasWidth, proj.canvasHeight) * 0.45f
      val aspect = info.width.toFloat() / max(1, info.height).toFloat()
      val objW = if (aspect >= 1f) maxDim else maxDim * aspect
      val objH = if (aspect >= 1f) maxDim / aspect else maxDim

      val newObj = SceneObject(
        name = if (info.isGif) "Animated GIF" else "Image ${proj.objects.size + 1}",
        type = if (info.isGif) ObjectType.GIF else ObjectType.IMAGE,
        x = proj.canvasWidth / 2f,
        y = proj.canvasHeight / 2f,
        width = objW.coerceIn(80f, proj.canvasWidth * 0.9f),
        height = objH.coerceIn(80f, proj.canvasHeight * 0.9f),
        zIndex = (proj.objects.maxOfOrNull { it.zIndex } ?: -1) + 1,
        assetFileName = info.fileName,
      )
      addObject(newObj)
    }
  }

  fun addTextObject(
    text: String = "Double-tap or edit text",
    fontId: String = "space_grotesk",
    color: Int = 0xFFFFFFFF.toInt(),
  ) {
    val proj = _uiState.value.project
    val obj = SceneObject(
      name = text.take(18).ifBlank { "Text Layer" },
      type = ObjectType.TEXT,
      text = text,
      fontId = fontId,
      fontSize = 56f,
      textColor = color,
      x = proj.canvasWidth / 2f,
      y = proj.canvasHeight / 2f,
      width = min(540f, proj.canvasWidth * 0.65f),
      height = 130f,
      zIndex = (proj.objects.maxOfOrNull { it.zIndex } ?: -1) + 1,
    )
    addObject(obj)
  }

  fun addShapeObject(kind: ShapeKind, fillColor: Int = 0xFF38BDF8.toInt()) {
    val proj = _uiState.value.project
    val isLine = kind == ShapeKind.LINE || kind == ShapeKind.ARROW || kind == ShapeKind.DOUBLE_ARROW
    val obj = SceneObject(
      name = "${kind.label} ${proj.objects.size + 1}",
      type = ObjectType.SHAPE,
      shapeKind = kind,
      x = proj.canvasWidth / 2f,
      y = proj.canvasHeight / 2f,
      width = if (isLine) 300f else 220f,
      height = if (isLine) 70f else 220f,
      fillColor = fillColor,
      strokeColor = 0xFFFFFFFF.toInt(),
      strokeWidth = if (kind == ShapeKind.LINE) 8f else 0f,
      cornerRadius = if (kind == ShapeKind.ROUNDED_RECT) 28f else 0f,
      zIndex = (proj.objects.maxOfOrNull { it.zIndex } ?: -1) + 1,
    )
    addObject(obj)
  }

  fun addStickerObject(kind: StickerKind, fillColor: Int = 0xFFFF3B5C.toInt()) {
    val proj = _uiState.value.project
    val obj = SceneObject(
      name = kind.label,
      type = ObjectType.STICKER,
      stickerKind = kind,
      x = proj.canvasWidth / 2f,
      y = proj.canvasHeight / 2f,
      width = 200f,
      height = 200f,
      fillColor = fillColor,
      strokeColor = 0xFF38BDF8.toInt(),
      zIndex = (proj.objects.maxOfOrNull { it.zIndex } ?: -1) + 1,
    )
    addObject(obj)
  }

  fun addCustomPathPoint(canvasX: Float, canvasY: Float) {
    val proj = _uiState.value.project
    val pt = NormalizedPoint(
      x = (canvasX / proj.canvasWidth.toFloat()).coerceIn(0f, 1f),
      y = (canvasY / proj.canvasHeight.toFloat()).coerceIn(0f, 1f),
    )
    _uiState.update { it.copy(customPathDraft = it.customPathDraft + pt) }
  }

  fun finishCustomPath(closed: Boolean = true) {
    val pts = _uiState.value.customPathDraft
    if (pts.size < 2) {
      _uiState.update { it.copy(customPathDraft = emptyList(), canvasToolMode = CanvasToolMode.SELECT) }
      return
    }
    val proj = _uiState.value.project
    val minX = pts.minOf { it.x } * proj.canvasWidth
    val maxX = pts.maxOf { it.x } * proj.canvasWidth
    val minY = pts.minOf { it.y } * proj.canvasHeight
    val maxY = pts.maxOf { it.y } * proj.canvasHeight
    val w = max(48f, maxX - minX)
    val h = max(48f, maxY - minY)
    val localPts = pts.map { p ->
      val px = p.x * proj.canvasWidth
      val py = p.y * proj.canvasHeight
      NormalizedPoint((px - minX) / w, (py - minY) / h)
    }
    val obj = SceneObject(
      name = "Custom Shape ${proj.objects.size + 1}",
      type = ObjectType.SHAPE,
      shapeKind = ShapeKind.CUSTOM_PATH,
      x = minX + w / 2f,
      y = minY + h / 2f,
      width = w,
      height = h,
      fillColor = if (closed) 0xFF6366F1.toInt() else 0x00000000,
      strokeColor = 0xFFFFFFFF.toInt(),
      strokeWidth = 6f,
      customPoints = localPts,
      customPathClosed = closed,
      zIndex = (proj.objects.maxOfOrNull { it.zIndex } ?: -1) + 1,
    )
    _uiState.update { it.copy(customPathDraft = emptyList(), canvasToolMode = CanvasToolMode.SELECT) }
    addObject(obj)
  }

  private fun addObject(obj: SceneObject) {
    val st = _uiState.value
    val timedObj = if (st.insertAtPlayhead && st.currentTimeMs > 0L) {
      obj.copy(startTimeMs = st.currentTimeMs.coerceAtMost(max(0L, st.project.durationMs - 200L)))
    } else {
      obj
    }
    mutateProject { proj ->
      proj.copy(objects = proj.objects + timedObj)
    }
    _uiState.update { it.copy(selectedObjectIds = setOf(timedObj.id), activeInspectorTab = InspectorTab.PROPERTIES) }
    showBanner(
      if (timedObj.startTimeMs > 0L) "Added ${timedObj.name} @ ${formatTimeMs(timedObj.startTimeMs)}"
      else "Added ${timedObj.name}"
    )
  }

  // --- Object Visibility Windows (Timeline Clips) ---

  fun toggleInsertAtPlayhead() = _uiState.update { it.copy(insertAtPlayhead = !it.insertAtPlayhead) }

  fun setObjectTimeRange(
    objectId: String,
    startTimeMs: Long,
    endTimeMs: Long?,
    recordUndo: Boolean = true,
  ) {
    val projDur = _uiState.value.project.durationMs
    val cleanStart = startTimeMs.coerceIn(0L, max(0L, projDur - 150L))
    val cleanEnd = endTimeMs?.coerceIn(cleanStart + 150L, projDur)
    mutateProject(recordUndo = recordUndo) { proj ->
      proj.copy(
        objects = proj.objects.map { obj ->
          if (obj.id != objectId) obj
          else obj.copy(startTimeMs = cleanStart, endTimeMs = cleanEnd)
        }
      )
    }
  }

  fun setObjectAppearAtPlayhead(objectId: String) {
    val st = _uiState.value
    val obj = st.project.objects.firstOrNull { it.id == objectId } ?: return
    val newStart = st.currentTimeMs.coerceIn(0L, max(0L, st.project.durationMs - 150L))
    val curEnd = obj.endTimeMs
    val newEnd = if (curEnd != null && curEnd <= newStart + 150L) st.project.durationMs else curEnd
    setObjectTimeRange(objectId, newStart, newEnd, recordUndo = true)
    showBanner("${obj.name} appears at ${formatTimeMs(newStart)}")
  }

  fun setObjectDisappearAtPlayhead(objectId: String) {
    val st = _uiState.value
    val obj = st.project.objects.firstOrNull { it.id == objectId } ?: return
    val newEnd = st.currentTimeMs.coerceIn(obj.startTimeMs + 150L, st.project.durationMs)
    setObjectTimeRange(objectId, obj.startTimeMs, newEnd, recordUndo = true)
    showBanner("${obj.name} disappears at ${formatTimeMs(newEnd)}")
  }

  // --- Audio Tracks Management ---

  fun selectAudioClip(clipId: String?) = _uiState.update { it.copy(selectedAudioClipId = clipId) }

  fun importAudioFromUri(uri: Uri) {
    val projId = _uiState.value.project.id
    val playhead = _uiState.value.currentTimeMs
    _uiState.update { it.copy(isImportingAudio = true) }
    viewModelScope.launch {
      val result = repository.importAudioToProject(projId, uri)
      _uiState.update { it.copy(isImportingAudio = false) }
      result.onSuccess { rawClip ->
        val projDur = _uiState.value.project.durationMs
        val fittedEnd = min(rawClip.durationMs, max(500L, projDur - playhead).coerceAtLeast(rawClip.durationMs.coerceAtMost(projDur)))
        val positionedClip = rawClip.copy(
          timelineStartMs = playhead.coerceIn(0L, max(0L, projDur - 200L)),
          trimEndMs = fittedEnd.coerceIn(100L, rawClip.durationMs),
        )
        mutateProject { proj ->
          proj.copy(audioClips = proj.audioClips + positionedClip)
        }
        _uiState.update { it.copy(selectedAudioClipId = positionedClip.id) }
        audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, _uiState.value.playbackSpeed)
        showBanner("Added audio \"${positionedClip.name}\"")
      }.onFailure { err ->
        showBanner(err.message ?: "Unsupported or invalid audio file")
      }
    }
  }

  fun moveAudioClip(clipId: String, newTimelineStartMs: Long, recordUndo: Boolean = false) {
    val projDur = _uiState.value.project.durationMs
    mutateProject(recordUndo = recordUndo) { proj ->
      proj.copy(
        audioClips = proj.audioClips.map { clip ->
          if (clip.id != clipId) clip
          else {
            val maxStart = max(0L, projDur - 150L)
            clip.copy(timelineStartMs = newTimelineStartMs.coerceIn(0L, maxStart))
          }
        }
      )
    }
    audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, _uiState.value.playbackSpeed)
  }

  fun trimAudioClip(clipId: String, newTrimStartMs: Long, newTrimEndMs: Long, recordUndo: Boolean = false) {
    mutateProject(recordUndo = recordUndo) { proj ->
      proj.copy(
        audioClips = proj.audioClips.map { clip ->
          if (clip.id != clipId) clip
          else {
            val start = newTrimStartMs.coerceIn(0L, max(0L, clip.durationMs - 150L))
            val end = newTrimEndMs.coerceIn(start + 150L, clip.durationMs)
            clip.copy(trimStartMs = start, trimEndMs = end)
          }
        }
      )
    }
    audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, _uiState.value.playbackSpeed)
  }

  fun setAudioClipVolume(clipId: String, volume: Float) {
    mutateProject(recordUndo = false) { proj ->
      proj.copy(
        audioClips = proj.audioClips.map { clip ->
          if (clip.id != clipId) clip else clip.copy(volume = volume.coerceIn(0f, 1.5f))
        }
      )
    }
    audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, _uiState.value.playbackSpeed)
  }

  fun toggleAudioClipMute(clipId: String) {
    mutateProject { proj ->
      proj.copy(
        audioClips = proj.audioClips.map { clip ->
          if (clip.id != clipId) clip else clip.copy(muted = !clip.muted)
        }
      )
    }
    audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, _uiState.value.playbackSpeed)
  }

  fun deleteAudioClip(clipId: String) {
    mutateProject { proj ->
      proj.copy(audioClips = proj.audioClips.filterNot { it.id == clipId })
    }
    if (_uiState.value.selectedAudioClipId == clipId) {
      _uiState.update { it.copy(selectedAudioClipId = null) }
    }
    audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, _uiState.value.playbackSpeed)
    showBanner("Removed audio clip")
  }

  // --- Reusable Custom Motion Presets ---

  fun saveRecordedMotionAsPreset(name: String, objectId: String? = _uiState.value.primarySelectedObject?.id) {
    val obj = _uiState.value.project.objects.firstOrNull { it.id == objectId } ?: run {
      showBanner("Select an animated object first")
      return
    }
    val preset = MotionRecorderProcessor.extractCustomPreset(name, obj) ?: run {
      showBanner("Record or add motion keyframes first")
      return
    }
    viewModelScope.launch {
      val updated = listOf(preset) + _uiState.value.customPresets
      repository.saveCustomPresets(updated)
      _uiState.update { it.copy(customPresets = updated) }
      showBanner("Saved preset \"${preset.name}\"")
    }
  }

  fun applyCustomMotionPreset(
    preset: CustomMotionPreset,
    durationMs: Long = preset.durationMs,
    speedMultiplier: Float = 1f,
  ) {
    val st = _uiState.value
    val obj = st.primarySelectedObject ?: run {
      showBanner("Select a target object first")
      return
    }
    val startMs = st.currentTimeMs
    val newTrack = MotionRecorderProcessor.applyCustomPresetToObject(
      targetObj = obj,
      preset = preset,
      startTimeMs = startMs,
      targetDurationMs = durationMs,
      speedMultiplier = speedMultiplier,
    )
    mutateProject { proj ->
      val requiredDur = max(proj.durationMs, startMs + durationMs)
      proj.copy(
        durationMs = requiredDur,
        objects = proj.objects.map { o ->
          if (o.id != obj.id) o
          else o.copy(
            track = newTrack,
            appliedCustomPresetId = preset.id,
            appliedPresetStartMs = startMs,
            appliedPresetDurationMs = durationMs,
          )
        }
      )
    }
    showBanner("Applied \"${preset.name}\" to ${obj.name}")
  }

  fun adjustAppliedPresetTiming(objectId: String, durationMs: Long, speedMultiplier: Float) {
    val st = _uiState.value
    val obj = st.project.objects.firstOrNull { it.id == objectId } ?: return
    val preset = obj.appliedCustomPresetId?.let { pid -> st.customPresets.firstOrNull { it.id == pid } }
    if (preset != null) {
      val startMs = obj.appliedPresetStartMs
      val newTrack = MotionRecorderProcessor.applyCustomPresetToObject(
        targetObj = obj,
        preset = preset,
        startTimeMs = startMs,
        targetDurationMs = durationMs,
        speedMultiplier = speedMultiplier,
      )
      mutateProject(recordUndo = false) { proj ->
        val reqDur = max(proj.durationMs, startMs + durationMs)
        proj.copy(
          durationMs = reqDur,
          objects = proj.objects.map { o ->
            if (o.id != objectId) o else o.copy(track = newTrack, appliedPresetDurationMs = durationMs)
          }
        )
      }
    } else {
      val currentSpan = max(200L, (obj.track.recordedEndMs - obj.track.recordedStartMs).takeIf { it > 0L } ?: 1000L)
      val factor = durationMs.toFloat() / currentSpan.toFloat()
      mutateProject(recordUndo = false) { proj ->
        proj.copy(
          objects = proj.objects.map { o ->
            if (o.id != objectId) o
            else {
              val scaled = MotionRecorderProcessor.scaleTrackDuration(o.track, factor)
                .copy(speedMultiplier = speedMultiplier.coerceIn(0.25f, 4f))
              o.copy(track = scaled, appliedPresetDurationMs = durationMs)
            }
          }
        )
      }
    }
  }

  fun previewCustomMotionPreset(preset: CustomMotionPreset) {
    val st = _uiState.value
    if (st.primarySelectedObject == null) {
      showBanner("Select an object on canvas to preview this preset")
      return
    }
    applyCustomMotionPreset(preset, durationMs = preset.durationMs, speedMultiplier = 1f)
    seekTo(st.currentTimeMs)
    startPlayback()
  }

  fun renameCustomPreset(presetId: String, newName: String) {
    val clean = newName.trim().ifBlank { return }
    val updated = _uiState.value.customPresets.map { if (it.id == presetId) it.copy(name = clean) else it }
    _uiState.update { it.copy(customPresets = updated) }
    viewModelScope.launch { repository.saveCustomPresets(updated) }
  }

  fun deleteCustomPreset(presetId: String) {
    val updated = _uiState.value.customPresets.filterNot { it.id == presetId }
    _uiState.update { it.copy(customPresets = updated) }
    viewModelScope.launch { repository.saveCustomPresets(updated) }
    showBanner("Deleted custom preset")
  }

  // --- Personal Custom Sticker Library (PNG / WebP) ---

  fun importCustomStickerFromUri(uri: Uri, name: String? = null) {
    viewModelScope.launch {
      repository.importCustomSticker(uri, name)
        .onSuccess { sticker ->
          val refreshed = repository.loadCustomStickers()
          _uiState.update { it.copy(customStickers = refreshed) }
          showBanner("Saved sticker \"${sticker.name}\"")
        }
        .onFailure { err ->
          showBanner(err.message ?: "Failed to import custom sticker")
        }
    }
  }

  fun addCustomStickerToScene(sticker: CustomSticker) {
    val proj = _uiState.value.project
    val aspect = sticker.width.toFloat() / max(1, sticker.height).toFloat()
    val maxDim = 220f
    val w = if (aspect >= 1f) maxDim else maxDim * aspect
    val h = if (aspect >= 1f) maxDim / aspect else maxDim
    val obj = SceneObject(
      name = sticker.name,
      type = ObjectType.STICKER,
      customStickerFileName = sticker.fileName,
      x = proj.canvasWidth / 2f,
      y = proj.canvasHeight / 2f,
      width = w.coerceIn(60f, proj.canvasWidth * 0.8f),
      height = h.coerceIn(60f, proj.canvasHeight * 0.8f),
      zIndex = (proj.objects.maxOfOrNull { it.zIndex } ?: -1) + 1,
    )
    addObject(obj)
  }

  fun renameCustomSticker(stickerId: String, newName: String) {
    val clean = newName.trim().ifBlank { return }
    val updated = _uiState.value.customStickers.map { if (it.id == stickerId) it.copy(name = clean) else it }
    _uiState.update { it.copy(customStickers = updated) }
    viewModelScope.launch { repository.saveCustomStickers(updated) }
  }

  fun deleteCustomSticker(stickerId: String) {
    val target = _uiState.value.customStickers.firstOrNull { it.id == stickerId } ?: return
    val updated = _uiState.value.customStickers.filterNot { it.id == stickerId }
    _uiState.update { it.copy(customStickers = updated) }
    assetCache.evictCustomSticker(target.fileName)
    viewModelScope.launch {
      repository.saveCustomStickers(updated)
      repository.deleteCustomStickerFile(target.fileName)
    }
    showBanner("Deleted sticker \"${target.name}\"")
  }

  // --- Selection, Layers, Grouping, Ordering, Alignment ---

  fun selectObject(objectId: String?, additive: Boolean = false) {
    if (objectId == null) {
      _uiState.update { it.copy(selectedObjectIds = emptySet()) }
      return
    }
    val useAdditive = additive || _uiState.value.multiSelectMode
    _uiState.update { state ->
      val next = if (useAdditive) {
        if (objectId in state.selectedObjectIds) state.selectedObjectIds - objectId else state.selectedObjectIds + objectId
      } else {
        setOf(objectId)
      }
      state.copy(selectedObjectIds = next)
    }
  }

  fun selectAllObjects() {
    val ids = _uiState.value.project.objects.filter { it.parentGroupId == null }.map { it.id }.toSet()
    _uiState.update { it.copy(selectedObjectIds = ids) }
  }

  fun renameObject(objectId: String, name: String) {
    val clean = name.trim().ifBlank { return }
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { if (it.id == objectId) it.copy(name = clean) else it })
    }
  }

  fun toggleObjectVisibility(objectId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map {
        if (it.id == objectId || it.parentGroupId == objectId) it.copy(visible = !it.visible) else it
      })
    }
  }

  fun toggleObjectLock(objectId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map {
        if (it.id == objectId || it.parentGroupId == objectId) it.copy(locked = !it.locked) else it
      })
    }
  }

  fun duplicateSelectedObjects() {
    val selected = _uiState.value.selectedObjects
    if (selected.isEmpty()) return
    var maxZ = (_uiState.value.project.objects.maxOfOrNull { it.zIndex } ?: 0)
    val copies = selected.map { src ->
      maxZ++
      src.copy(
        id = UUID.randomUUID().toString(),
        name = "${src.name} Copy",
        x = src.x + 36f,
        y = src.y + 36f,
        zIndex = maxZ,
        parentGroupId = null,
        track = src.track.copy(keyframes = src.track.keyframes.map { it.copy(id = UUID.randomUUID().toString()) }),
      )
    }
    mutateProject { proj -> proj.copy(objects = proj.objects + copies) }
    _uiState.update { it.copy(selectedObjectIds = copies.map { c -> c.id }.toSet()) }
    showBanner("Duplicated ${copies.size} item(s)")
  }

  fun deleteSelectedObjects() {
    val ids = _uiState.value.selectedObjectIds
    if (ids.isEmpty()) return
    mutateProject { proj ->
      proj.copy(objects = proj.objects.filterNot { it.id in ids || it.parentGroupId in ids })
    }
    _uiState.update { it.copy(selectedObjectIds = emptySet()) }
    showBanner("Deleted selected layer(s)")
  }

  fun deleteObjectById(objectId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.filterNot { it.id == objectId || it.parentGroupId == objectId })
    }
    _uiState.update { it.copy(selectedObjectIds = it.selectedObjectIds - objectId) }
  }

  fun duplicateObjectById(objectId: String) {
    val src = _uiState.value.project.objects.firstOrNull { it.id == objectId } ?: return
    val maxZ = (_uiState.value.project.objects.maxOfOrNull { it.zIndex } ?: 0) + 1
    val copy = src.copy(
      id = UUID.randomUUID().toString(),
      name = "${src.name} Copy",
      x = src.x + 36f,
      y = src.y + 36f,
      zIndex = maxZ,
      parentGroupId = null,
      track = src.track.copy(keyframes = src.track.keyframes.map { it.copy(id = UUID.randomUUID().toString()) }),
    )
    mutateProject { it.copy(objects = it.objects + copy) }
    _uiState.update { it.copy(selectedObjectIds = setOf(copy.id)) }
  }

  fun bringForward(objectId: String) = reorderZ(objectId, +1)
  fun sendBackward(objectId: String) = reorderZ(objectId, -1)

  fun bringToFront(objectId: String) {
    mutateProject { proj ->
      val sorted = proj.objects.sortedBy { it.zIndex }.toMutableList()
      val idx = sorted.indexOfFirst { it.id == objectId }
      if (idx == -1 || idx == sorted.lastIndex) return@mutateProject proj
      val item = sorted.removeAt(idx)
      sorted.add(item)
      proj.copy(objects = sorted.mapIndexed { i, o -> o.copy(zIndex = i) })
    }
  }

  fun sendToBack(objectId: String) {
    mutateProject { proj ->
      val sorted = proj.objects.sortedBy { it.zIndex }.toMutableList()
      val idx = sorted.indexOfFirst { it.id == objectId }
      if (idx <= 0) return@mutateProject proj
      val item = sorted.removeAt(idx)
      sorted.add(0, item)
      proj.copy(objects = sorted.mapIndexed { i, o -> o.copy(zIndex = i) })
    }
  }

  private fun reorderZ(objectId: String, delta: Int) {
    mutateProject { proj ->
      val sorted = proj.objects.sortedBy { it.zIndex }.toMutableList()
      val idx = sorted.indexOfFirst { it.id == objectId }
      if (idx == -1) return@mutateProject proj
      val target = (idx + delta).coerceIn(0, sorted.lastIndex)
      if (target == idx) return@mutateProject proj
      val item = sorted.removeAt(idx)
      sorted.add(target, item)
      proj.copy(objects = sorted.mapIndexed { i, o -> o.copy(zIndex = i) })
    }
  }

  fun groupSelectedObjects() {
    val selected = _uiState.value.selectedObjects.filter { it.type != ObjectType.GROUP }
    if (selected.size < 2) {
      showBanner("Select 2 or more objects to group")
      return
    }
    val minX = selected.minOf { it.x - it.width / 2f }
    val maxX = selected.maxOf { it.x + it.width / 2f }
    val minY = selected.minOf { it.y - it.height / 2f }
    val maxY = selected.maxOf { it.y + it.height / 2f }
    val groupId = UUID.randomUUID().toString()
    val groupObj = SceneObject(
      id = groupId,
      name = "Group (${selected.size})",
      type = ObjectType.GROUP,
      x = (minX + maxX) / 2f,
      y = (minY + maxY) / 2f,
      width = max(40f, maxX - minX),
      height = max(40f, maxY - minY),
      zIndex = (selected.maxOfOrNull { it.zIndex } ?: 0) + 1,
    )
    val selIds = selected.map { it.id }.toSet()
    mutateProject { proj ->
      val updatedChildren = proj.objects.map { if (it.id in selIds) it.copy(parentGroupId = groupId) else it }
      proj.copy(objects = updatedChildren + groupObj)
    }
    _uiState.update { it.copy(selectedObjectIds = setOf(groupId)) }
    showBanner("Grouped ${selected.size} objects")
  }

  fun ungroupSelected() {
    val groupIds = _uiState.value.selectedObjects.filter { it.type == ObjectType.GROUP }.map { it.id }.toSet()
    if (groupIds.isEmpty()) return
    val timeMs = _uiState.value.currentTimeMs
    val byId = _uiState.value.project.objects.associateBy { it.id }
    mutateProject { proj ->
      val freedIds = mutableListOf<String>()
      val updated = proj.objects.mapNotNull { obj ->
        if (obj.id in groupIds) null
        else if (obj.parentGroupId in groupIds) {
          val world = AnimationEvaluator.evaluateObject(obj, timeMs, byId)
          freedIds.add(obj.id)
          obj.copy(
            parentGroupId = null,
            x = world.x,
            y = world.y,
            rotation = world.rotation,
            scaleX = world.scaleX,
            scaleY = world.scaleY,
            opacity = world.opacity,
          )
        } else obj
      }
      proj.copy(objects = updated)
    }
    _uiState.update { it.copy(selectedObjectIds = emptySet()) }
    showBanner("Ungrouped objects")
  }

  fun alignSelected(action: AlignAction) {
    val selected = _uiState.value.selectedObjects
    if (selected.isEmpty()) return
    val proj = _uiState.value.project
    val cw = proj.canvasWidth.toFloat()
    val ch = proj.canvasHeight.toFloat()

    mutateProject { p ->
      val updatedMap = mutableMapOf<String, SceneObject>()
      when (action) {
        AlignAction.LEFT -> {
          val targetLeft = if (selected.size == 1) 0f else selected.minOf { it.x - (it.width * it.scaleX) / 2f }
          selected.forEach { o -> updatedMap[o.id] = o.copy(x = targetLeft + (o.width * o.scaleX) / 2f) }
        }
        AlignAction.CENTER_H -> {
          val cx = if (selected.size == 1) cw / 2f else (selected.minOf { it.x } + selected.maxOf { it.x }) / 2f
          selected.forEach { o -> updatedMap[o.id] = o.copy(x = cx) }
        }
        AlignAction.RIGHT -> {
          val targetRight = if (selected.size == 1) cw else selected.maxOf { it.x + (it.width * it.scaleX) / 2f }
          selected.forEach { o -> updatedMap[o.id] = o.copy(x = targetRight - (o.width * o.scaleX) / 2f) }
        }
        AlignAction.TOP -> {
          val targetTop = if (selected.size == 1) 0f else selected.minOf { it.y - (it.height * it.scaleY) / 2f }
          selected.forEach { o -> updatedMap[o.id] = o.copy(y = targetTop + (o.height * o.scaleY) / 2f) }
        }
        AlignAction.MIDDLE_V -> {
          val cy = if (selected.size == 1) ch / 2f else (selected.minOf { it.y } + selected.maxOf { it.y }) / 2f
          selected.forEach { o -> updatedMap[o.id] = o.copy(y = cy) }
        }
        AlignAction.BOTTOM -> {
          val targetBottom = if (selected.size == 1) ch else selected.maxOf { it.y + (it.height * it.scaleY) / 2f }
          selected.forEach { o -> updatedMap[o.id] = o.copy(y = targetBottom - (o.height * o.scaleY) / 2f) }
        }
        AlignAction.DISTRIBUTE_H -> {
          if (selected.size >= 3) {
            val sorted = selected.sortedBy { it.x }
            val minX = sorted.first().x
            val maxX = sorted.last().x
            val step = (maxX - minX) / (sorted.size - 1)
            sorted.forEachIndexed { idx, o -> updatedMap[o.id] = o.copy(x = minX + step * idx) }
          }
        }
        AlignAction.DISTRIBUTE_V -> {
          if (selected.size >= 3) {
            val sorted = selected.sortedBy { it.y }
            val minY = sorted.first().y
            val maxY = sorted.last().y
            val step = (maxY - minY) / (sorted.size - 1)
            sorted.forEachIndexed { idx, o -> updatedMap[o.id] = o.copy(y = minY + step * idx) }
          }
        }
      }
      p.copy(objects = p.objects.map { updatedMap[it.id] ?: it })
    }
  }

  // --- Object Editing, Direct Manipulation & Auto-Keyframe ---

  fun updateSelectedObject(recordUndo: Boolean = true, updater: (SceneObject) -> SceneObject) {
    val primaryId = _uiState.value.primarySelectedObject?.id ?: return
    updateObjectById(primaryId, recordUndo, updater)
  }

  fun updateObjectById(objectId: String, recordUndo: Boolean = true, updater: (SceneObject) -> SceneObject) {
    val state = _uiState.value
    val timeMs = state.currentTimeMs
    val autoKf = state.autoKeyframeEnabled

    // Route live edits cleanly to Motion Recorder when actively recording this object!
    if (state.recordingState == RecordingState.RECORDING && state.recordingObjectId == objectId) {
      val curLive = state.liveRecordingTransform ?: return
      val rawObj = state.project.objects.firstOrNull { it.id == objectId } ?: return
      if (rawObj.locked) return

      val hydrated = rawObj.copy(
        x = curLive.x,
        y = curLive.y,
        width = curLive.width,
        height = curLive.height,
        rotation = curLive.rotation,
        scaleX = curLive.scaleX,
        scaleY = curLive.scaleY,
        opacity = curLive.opacity,
        fillColor = if (rawObj.type == ObjectType.TEXT) rawObj.fillColor else curLive.fillColor,
        textColor = if (rawObj.type == ObjectType.TEXT) curLive.fillColor else rawObj.textColor,
        strokeColor = curLive.strokeColor,
      )
      val edited = updater(hydrated)
      val editedFill = if (edited.type == ObjectType.TEXT) edited.textColor else edited.fillColor
      captureLiveRecordingGesture(
        x = edited.x,
        y = edited.y,
        width = edited.width,
        height = edited.height,
        rotation = edited.rotation,
        scaleX = edited.scaleX,
        scaleY = edited.scaleY,
        opacity = edited.opacity,
        fillColor = editedFill,
        strokeColor = edited.strokeColor,
      )
      // Persist any non-keyframe styling/typography/effect/visibility edits immediately too
      mutateProject(recordUndo = false) { proj ->
        proj.copy(objects = proj.objects.map { o ->
          if (o.id != objectId) o else edited.copy(track = o.track)
        })
      }
      return
    }

    mutateProject(recordUndo = recordUndo) { proj ->
      proj.copy(
        objects = proj.objects.map { obj ->
          if (obj.id != objectId || obj.locked) obj
          else {
            val beforeEval = AnimationEvaluator.evaluateLocal(obj, timeMs)
            val hydrated = obj.copy(
              x = beforeEval.x,
              y = beforeEval.y,
              width = beforeEval.width,
              height = beforeEval.height,
              rotation = beforeEval.rotation,
              scaleX = beforeEval.scaleX,
              scaleY = beforeEval.scaleY,
              opacity = beforeEval.opacity,
              fillColor = if (obj.type == ObjectType.TEXT) obj.fillColor else beforeEval.fillColor,
              textColor = if (obj.type == ObjectType.TEXT) beforeEval.fillColor else obj.textColor,
              strokeColor = beforeEval.strokeColor,
            )
            val edited = updater(hydrated)
            AnimationEvaluator.applyDirectEdits(
              obj = obj,
              beforeEval = beforeEval,
              editedObj = edited,
              timeMs = timeMs,
              autoKeyframe = autoKf,
            )
          }
        }
      )
    }
  }

  private fun upsertKeyframeInList(list: List<Keyframe>, kf: Keyframe): List<Keyframe> {
    val filtered = list.filterNot { it.timeMs == kf.timeMs && it.property == kf.property }
    return (filtered + kf).sortedBy { it.timeMs }
  }

  // --- Manual Keyframes & Presets ---

  fun toggleAutoKeyframe() = _uiState.update { it.copy(autoKeyframeEnabled = !it.autoKeyframeEnabled) }
  fun setSelectedEasing(easing: EasingType) = _uiState.update { it.copy(selectedEasing = easing) }

  fun addManualKeyframeAllProps(objectId: String? = _uiState.value.primarySelectedObject?.id) {
    val id = objectId ?: return
    val state = _uiState.value
    val obj = state.project.objects.firstOrNull { it.id == id } ?: return
    val timeMs = state.currentTimeMs
    val eval = AnimationEvaluator.evaluateLocal(obj, timeMs)
    val easing = state.selectedEasing

    val newKfs = listOf(
      Keyframe(timeMs = timeMs, property = KeyframeProperty.X, value = eval.x, easing = easing),
      Keyframe(timeMs = timeMs, property = KeyframeProperty.Y, value = eval.y, easing = easing),
      Keyframe(timeMs = timeMs, property = KeyframeProperty.ROTATION, value = eval.rotation, easing = easing),
      Keyframe(timeMs = timeMs, property = KeyframeProperty.SCALE_X, value = eval.scaleX, easing = easing),
      Keyframe(timeMs = timeMs, property = KeyframeProperty.SCALE_Y, value = eval.scaleY, easing = easing),
      Keyframe(timeMs = timeMs, property = KeyframeProperty.OPACITY, value = eval.opacity, easing = easing),
    )
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != id) o else {
          var merged = o.track.keyframes
          newKfs.forEach { merged = upsertKeyframeInList(merged, it) }
          o.copy(track = o.track.copy(keyframes = merged))
        }
      })
    }
    _uiState.update { it.copy(selectedKeyframeTimeMs = timeMs) }
    showBanner("Added keyframe at ${formatTimeMs(timeMs)}")
  }

  fun addPropertyKeyframe(objectId: String, property: KeyframeProperty) {
    val state = _uiState.value
    val obj = state.project.objects.firstOrNull { it.id == objectId } ?: return
    val timeMs = state.currentTimeMs
    val eval = AnimationEvaluator.evaluateLocal(obj, timeMs)
    val easing = state.selectedEasing

    val kf = when (property) {
      KeyframeProperty.X -> Keyframe(timeMs = timeMs, property = property, value = eval.x, easing = easing)
      KeyframeProperty.Y -> Keyframe(timeMs = timeMs, property = property, value = eval.y, easing = easing)
      KeyframeProperty.WIDTH -> Keyframe(timeMs = timeMs, property = property, value = eval.width, easing = easing)
      KeyframeProperty.HEIGHT -> Keyframe(timeMs = timeMs, property = property, value = eval.height, easing = easing)
      KeyframeProperty.ROTATION -> Keyframe(timeMs = timeMs, property = property, value = eval.rotation, easing = easing)
      KeyframeProperty.SCALE_X -> Keyframe(timeMs = timeMs, property = property, value = eval.scaleX, easing = easing)
      KeyframeProperty.SCALE_Y -> Keyframe(timeMs = timeMs, property = property, value = eval.scaleY, easing = easing)
      KeyframeProperty.OPACITY -> Keyframe(timeMs = timeMs, property = property, value = eval.opacity, easing = easing)
      KeyframeProperty.FILL_COLOR -> Keyframe(timeMs = timeMs, property = property, colorValue = eval.fillColor, easing = easing)
      KeyframeProperty.STROKE_COLOR -> Keyframe(timeMs = timeMs, property = property, colorValue = eval.strokeColor, easing = easing)
    }

    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != objectId) o else o.copy(track = o.track.copy(keyframes = upsertKeyframeInList(o.track.keyframes, kf)))
      })
    }
    _uiState.update { it.copy(selectedKeyframeTimeMs = timeMs) }
    showBanner("Keyframed ${property.label}")
  }

  fun moveKeyframesAtTime(objectId: String, oldTimeMs: Long, newTimeMs: Long) {
    val clamped = newTimeMs.coerceIn(0L, _uiState.value.project.durationMs)
    if (clamped == oldTimeMs) return
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != objectId) o else {
          val moved = o.track.keyframes.map { kf ->
            if (kf.timeMs == oldTimeMs) kf.copy(timeMs = clamped) else kf
          }.sortedBy { it.timeMs }
          o.copy(track = o.track.copy(keyframes = moved))
        }
      })
    }
    _uiState.update { it.copy(selectedKeyframeTimeMs = clamped) }
  }

  fun deleteKeyframesAtTime(objectId: String, timeMs: Long) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != objectId) o else {
          o.copy(track = o.track.copy(keyframes = o.track.keyframes.filterNot { it.timeMs == timeMs }))
        }
      })
    }
    if (_uiState.value.selectedKeyframeTimeMs == timeMs) {
      _uiState.update { it.copy(selectedKeyframeTimeMs = null) }
    }
  }

  fun deleteSingleKeyframe(objectId: String, keyframeId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != objectId) o else {
          o.copy(track = o.track.copy(keyframes = o.track.keyframes.filterNot { it.id == keyframeId }))
        }
      })
    }
  }

  fun updateKeyframeEasing(objectId: String, keyframeId: String, easing: EasingType) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != objectId) o else {
          o.copy(track = o.track.copy(keyframes = o.track.keyframes.map {
            if (it.id == keyframeId) it.copy(easing = easing) else it
          }))
        }
      })
    }
  }

  fun duplicateKeyframesAtTime(objectId: String, srcTimeMs: Long, targetTimeMs: Long) {
    val clamped = targetTimeMs.coerceIn(0L, _uiState.value.project.durationMs)
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id != objectId) o else {
          val src = o.track.keyframes.filter { it.timeMs == srcTimeMs }
          var merged = o.track.keyframes
          src.forEach { kf ->
            merged = upsertKeyframeInList(merged, kf.copy(id = UUID.randomUUID().toString(), timeMs = clamped))
          }
          o.copy(track = o.track.copy(keyframes = merged))
        }
      })
    }
    showBanner("Copied keyframes to ${formatTimeMs(clamped)}")
  }

  fun selectKeyframeTime(timeMs: Long?) = _uiState.update { it.copy(selectedKeyframeTimeMs = timeMs) }

  fun applyAnimationPreset(
    preset: AnimationPreset,
    durationMs: Long = 1000L,
    intensity: Float = 1f,
    secondaryColor: Int = 0xFFF43F5E.toInt(),
  ) {
    val state = _uiState.value
    val obj = state.primarySelectedObject ?: run {
      showBanner("Select an object first")
      return
    }
    val startMs = state.currentTimeMs
    val newKfs = MotionRecorderProcessor.generatePresetKeyframes(
      obj = obj,
      preset = preset,
      startTimeMs = startMs,
      durationMs = durationMs,
      canvasWidth = state.project.canvasWidth,
      canvasHeight = state.project.canvasHeight,
      intensity = intensity,
      secondaryColor = secondaryColor,
    )
    val recommendedLoop = MotionRecorderProcessor.recommendedLoopModeForPreset(preset)
    mutateProject { proj ->
      val requiredDur = max(proj.durationMs, startMs + durationMs)
      proj.copy(
        durationMs = requiredDur,
        objects = proj.objects.map { o ->
          if (o.id != obj.id) o else {
            var merged = o.track.keyframes
            newKfs.forEach { merged = upsertKeyframeInList(merged, it) }
            val nextLoop = if (o.track.loopMode == LoopMode.NONE && recommendedLoop != LoopMode.NONE) {
              recommendedLoop
            } else {
              o.track.loopMode
            }
            o.copy(track = o.track.copy(keyframes = merged, loopMode = nextLoop))
          }
        },
      )
    }
    val strings = StringsProvider.forLanguage(state.resolvedLanguage)
    showBanner(strings.presetLabels[preset] ?: preset.label)
  }

  fun clearObjectTrack(objectId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id == objectId) o.copy(track = AnimationTrack()) else o
      })
    }
    showBanner("Cleared animation track")
  }

  fun setObjectLoopMode(objectId: String, mode: LoopMode) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id == objectId) o.copy(track = o.track.copy(loopMode = mode)) else o
      })
    }
  }

  fun setObjectSpeedMultiplier(objectId: String, speed: Float) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id == objectId) o.copy(track = o.track.copy(speedMultiplier = speed.coerceIn(0.25f, 4f))) else o
      })
    }
  }

  fun reverseObjectAnimation(objectId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id == objectId) o.copy(track = MotionRecorderProcessor.reverseTrack(o.track)) else o
      })
    }
    showBanner("Reversed animation")
  }

  fun scaleObjectAnimationDuration(objectId: String, factor: Float) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id == objectId) o.copy(track = MotionRecorderProcessor.scaleTrackDuration(o.track, factor)) else o
      })
    }
    showBanner("Adjusted animation timing (${factor}x)")
  }

  fun duplicateObjectAnimation(objectId: String) {
    mutateProject { proj ->
      proj.copy(objects = proj.objects.map { o ->
        if (o.id == objectId) {
          val dupTrack = MotionRecorderProcessor.duplicateTrackCycle(o.track)
          o.copy(track = dupTrack)
        } else o
      })
    }
    showBanner("Duplicated animation cycle")
  }

  // --- Touch-Based Motion Recording (Hero Feature) ---

  fun startRecording() {
    stopPlayback()
    val state = _uiState.value
    val targetObj = state.primarySelectedObject
      ?: state.project.objects.firstOrNull { it.visible && !it.locked && it.type != ObjectType.GROUP }

    if (targetObj == null) {
      showBanner("Add an object before recording motion")
      return
    }
    if (targetObj.locked) {
      showBanner("Unlock \"${targetObj.name}\" to record motion")
      return
    }

    val startMs = state.currentTimeMs
    val initialEval = AnimationEvaluator.evaluateLocal(targetObj, startMs)
    preRecordBackupObject = targetObj
    lastRecordedObjectId = targetObj.id
    recordStartTimelineMs = startMs
    recordedSamples.clear()
    recordedSamples.add(
      MotionSample(
        timeMs = startMs,
        x = initialEval.x,
        y = initialEval.y,
        width = initialEval.width,
        height = initialEval.height,
        rotation = initialEval.rotation,
        scaleX = initialEval.scaleX,
        scaleY = initialEval.scaleY,
        opacity = initialEval.opacity,
        fillColor = initialEval.fillColor,
        strokeColor = initialEval.strokeColor,
      )
    )

    _uiState.update {
      it.copy(
        selectedObjectIds = setOf(targetObj.id),
        recordingState = RecordingState.RECORDING,
        recordingElapsedMs = 0L,
        recordingObjectId = targetObj.id,
        liveRecordingTransform = initialEval,
        recordedMotionPathPreview = listOf(
          NormalizedPoint(initialEval.x / state.project.canvasWidth, initialEval.y / state.project.canvasHeight)
        ),
        canvasToolMode = CanvasToolMode.SELECT,
      )
    }

    launchRecordingClock()
  }

  private fun launchRecordingClock() {
    recordingJob?.cancel()
    recordingJob = viewModelScope.launch {
      var lastTick = System.nanoTime()
      var lastHeartbeatMs = 0L
      while (isActive) {
        delay(16L)
        val st = _uiState.value
        if (st.recordingState != RecordingState.RECORDING) continue
        val now = System.nanoTime()
        val dtMs = ((now - lastTick) / 1_000_000L).coerceIn(1L, 60L)
        lastTick = now

        val newElapsed = st.recordingElapsedMs + dtMs
        val newTimeMs = recordStartTimelineMs + newElapsed
        val extendedDuration = max(st.project.durationMs, newTimeMs + 500L)

        // Heartbeat sample every ~50ms so pauses in finger motion are faithfully preserved
        if (newElapsed - lastHeartbeatMs >= 50L) {
          lastHeartbeatMs = newElapsed
          st.liveRecordingTransform?.let { tr ->
            recordedSamples.add(
              MotionSample(
                timeMs = newTimeMs,
                x = tr.x,
                y = tr.y,
                width = tr.width,
                height = tr.height,
                rotation = tr.rotation,
                scaleX = tr.scaleX,
                scaleY = tr.scaleY,
                opacity = tr.opacity,
                fillColor = tr.fillColor,
                strokeColor = tr.strokeColor,
              )
            )
          }
        }

        _uiState.update { cur ->
          cur.copy(
            recordingElapsedMs = newElapsed,
            currentTimeMs = newTimeMs,
            project = if (extendedDuration > cur.project.durationMs) {
              cur.project.copy(durationMs = extendedDuration)
            } else cur.project,
          )
        }
      }
    }
  }

  fun captureLiveRecordingGesture(
    x: Float? = null,
    y: Float? = null,
    width: Float? = null,
    height: Float? = null,
    rotation: Float? = null,
    scaleX: Float? = null,
    scaleY: Float? = null,
    opacity: Float? = null,
    fillColor: Int? = null,
    strokeColor: Int? = null,
  ) {
    val st = _uiState.value
    if (st.recordingState != RecordingState.RECORDING) return
    val cur = st.liveRecordingTransform ?: return
    val updated = cur.copy(
      x = x ?: cur.x,
      y = y ?: cur.y,
      width = (width ?: cur.width).coerceIn(8f, 3840f),
      height = (height ?: cur.height).coerceIn(8f, 3840f),
      rotation = rotation ?: cur.rotation,
      scaleX = (scaleX ?: cur.scaleX).coerceIn(0.08f, 6f),
      scaleY = (scaleY ?: cur.scaleY).coerceIn(0.08f, 6f),
      opacity = (opacity ?: cur.opacity).coerceIn(0.02f, 1f),
      fillColor = fillColor ?: cur.fillColor,
      strokeColor = strokeColor ?: cur.strokeColor,
    )
    val t = recordStartTimelineMs + st.recordingElapsedMs
    recordedSamples.add(
      MotionSample(
        timeMs = t,
        x = updated.x,
        y = updated.y,
        width = updated.width,
        height = updated.height,
        rotation = updated.rotation,
        scaleX = updated.scaleX,
        scaleY = updated.scaleY,
        opacity = updated.opacity,
        fillColor = updated.fillColor,
        strokeColor = updated.strokeColor,
      )
    )
    val pt = NormalizedPoint(updated.x / st.project.canvasWidth, updated.y / st.project.canvasHeight)
    _uiState.update {
      it.copy(
        liveRecordingTransform = updated,
        recordedMotionPathPreview = (it.recordedMotionPathPreview + pt).takeLast(400),
      )
    }
  }

  fun pauseRecording() {
    if (_uiState.value.recordingState == RecordingState.RECORDING) {
      _uiState.update { it.copy(recordingState = RecordingState.PAUSED) }
    }
  }

  fun resumeRecording() {
    if (_uiState.value.recordingState == RecordingState.PAUSED) {
      _uiState.update { it.copy(recordingState = RecordingState.RECORDING) }
    }
  }

  fun cancelRecording() {
    recordingJob?.cancel()
    val backup = preRecordBackupObject
    if (backup != null) {
      _uiState.update { st ->
        st.copy(
          project = st.project.copy(objects = st.project.objects.map { if (it.id == backup.id) backup else it }),
          currentTimeMs = recordStartTimelineMs,
          recordingState = RecordingState.IDLE,
          recordingElapsedMs = 0L,
          recordingObjectId = null,
          liveRecordingTransform = null,
          recordedMotionPathPreview = emptyList(),
        )
      }
    } else {
      _uiState.update {
        it.copy(
          recordingState = RecordingState.IDLE,
          recordingElapsedMs = 0L,
          recordingObjectId = null,
          liveRecordingTransform = null,
          recordedMotionPathPreview = emptyList(),
        )
      }
    }
    recordedSamples.clear()
    preRecordBackupObject = null
    showBanner("Recording cancelled")
  }

  fun stopRecording() {
    recordingJob?.cancel()
    val st = _uiState.value
    if (st.recordingState == RecordingState.IDLE) return
    val objId = st.recordingObjectId ?: return
    val endTimeMs = recordStartTimelineMs + st.recordingElapsedMs

    st.liveRecordingTransform?.let { tr ->
      recordedSamples.add(
        MotionSample(
          timeMs = endTimeMs,
          x = tr.x,
          y = tr.y,
          width = tr.width,
          height = tr.height,
          rotation = tr.rotation,
          scaleX = tr.scaleX,
          scaleY = tr.scaleY,
          opacity = tr.opacity,
          fillColor = tr.fillColor,
          strokeColor = tr.strokeColor,
        )
      )
    }

    val diag = hypot(st.project.canvasWidth.toFloat(), st.project.canvasHeight.toFloat())
    val generatedKeyframes = MotionRecorderProcessor.processSamplesToKeyframes(recordedSamples, diag)

    mutateProject { proj ->
      proj.copy(
        objects = proj.objects.map { obj ->
          if (obj.id != objId) obj
          else {
            // Replace keyframes overlapping the newly recorded window, keeping keyframes outside it
            val preserved = obj.track.keyframes.filter {
              it.timeMs < recordStartTimelineMs || it.timeMs > endTimeMs
            }
            val merged = (preserved + generatedKeyframes).sortedBy { it.timeMs }
            obj.copy(
              track = obj.track.copy(
                keyframes = merged,
                hasRecordedMotion = true,
                recordedStartMs = recordStartTimelineMs,
                recordedEndMs = max(recordStartTimelineMs + 200L, endTimeMs),
              )
            )
          }
        }
      )
    }

    _uiState.update {
      it.copy(
        recordingState = RecordingState.IDLE,
        recordingElapsedMs = 0L,
        recordingObjectId = null,
        liveRecordingTransform = null,
        recordedMotionPathPreview = emptyList(),
        currentTimeMs = recordStartTimelineMs,
        activeInspectorTab = InspectorTab.ANIMATE,
      )
    }
    recordedSamples.clear()
    preRecordBackupObject = null
    showBanner("Recorded ${generatedKeyframes.size} smooth keyframes")
  }

  fun replayRecordedAnimation() {
    stopRecording()
    val st = _uiState.value
    val obj = st.primarySelectedObject ?: st.project.objects.firstOrNull { it.id == lastRecordedObjectId }
    val startAt = obj?.track?.recordedStartMs ?: 0L
    seekTo(startAt)
    startPlayback()
  }

  fun recordAgain() {
    val st = _uiState.value
    val targetId = st.recordingObjectId ?: st.primarySelectedObject?.id ?: lastRecordedObjectId ?: return
    val backup = preRecordBackupObject
    if (st.recordingState != RecordingState.IDLE && backup != null) {
      recordingJob?.cancel()
      _uiState.update {
        it.copy(
          project = it.project.copy(objects = it.project.objects.map { o -> if (o.id == backup.id) backup else o }),
          currentTimeMs = recordStartTimelineMs,
          recordingState = RecordingState.IDLE,
        )
      }
    } else {
      val obj = st.project.objects.firstOrNull { it.id == targetId }
      val recStart = obj?.track?.recordedStartMs ?: 0L
      val recEnd = obj?.track?.recordedEndMs ?: 0L
      if (obj != null && obj.track.hasRecordedMotion) {
        mutateProject { proj ->
          proj.copy(objects = proj.objects.map { o ->
            if (o.id != targetId) o else o.copy(
              track = o.track.copy(
                keyframes = o.track.keyframes.filter { !it.isRecorded && (it.timeMs < recStart || it.timeMs > recEnd) },
                hasRecordedMotion = false,
              )
            )
          })
        }
      }
      seekTo(recStart)
    }
    _uiState.update { it.copy(selectedObjectIds = setOf(targetId)) }
    startRecording()
  }

  // --- Playback & Timeline ---

  fun togglePlayPause() {
    if (_uiState.value.isPlaying) pausePlayback() else startPlayback()
  }

  fun startPlayback() {
    if (_uiState.value.recordingState != RecordingState.IDLE) return
    playbackJob?.cancel()
    if (_uiState.value.currentTimeMs >= _uiState.value.project.durationMs) {
      _uiState.update { it.copy(currentTimeMs = 0L) }
    }
    val stInit = _uiState.value
    _uiState.update { it.copy(isPlaying = true) }
    audioPlayer.start(
      scope = viewModelScope,
      startTimelineMs = stInit.currentTimeMs,
      speed = stInit.playbackSpeed,
      clips = stInit.project.audioClips,
      projectDir = currentProjectDir(),
      getCurrentTimelineMs = { _uiState.value.currentTimeMs },
    )
    playbackJob = viewModelScope.launch {
      var lastNs = System.nanoTime()
      while (isActive) {
        delay(16L)
        val st = _uiState.value
        if (!st.isPlaying) break
        val now = System.nanoTime()
        val dtMs = (((now - lastNs) / 1_000_000L) * st.playbackSpeed).toLong().coerceAtLeast(1L)
        lastNs = now
        val next = st.currentTimeMs + dtMs
        if (next >= st.project.durationMs) {
          if (st.loopPlayback) {
            _uiState.update { it.copy(currentTimeMs = 0L) }
            audioPlayer.notifySeek(0L)
          } else {
            _uiState.update { it.copy(currentTimeMs = st.project.durationMs, isPlaying = false) }
            audioPlayer.stop()
            break
          }
        } else {
          _uiState.update { it.copy(currentTimeMs = next) }
        }
      }
    }
  }

  fun pausePlayback() {
    playbackJob?.cancel()
    audioPlayer.stop()
    _uiState.update { it.copy(isPlaying = false) }
  }

  fun stopPlayback() {
    playbackJob?.cancel()
    audioPlayer.stop()
    _uiState.update { it.copy(isPlaying = false, currentTimeMs = 0L) }
  }

  fun restartPlayback() {
    seekTo(0L)
    startPlayback()
  }

  fun seekTo(timeMs: Long) {
    val dur = _uiState.value.project.durationMs
    val clamped = timeMs.coerceIn(0L, dur)
    _uiState.update { it.copy(currentTimeMs = clamped) }
    if (_uiState.value.isPlaying) {
      audioPlayer.notifySeek(clamped)
    }
  }

  fun stepFrame(deltaFrames: Int) {
    pausePlayback()
    val st = _uiState.value
    val frameMs = max(16L, (1000f / st.project.fps).toLong())
    seekTo(st.currentTimeMs + deltaFrames * frameMs)
  }

  fun toggleLoopPlayback() = _uiState.update { it.copy(loopPlayback = !it.loopPlayback) }
  fun setPlaybackSpeed(speed: Float) {
    _uiState.update { it.copy(playbackSpeed = speed) }
    audioPlayer.updateClipsAndSpeed(_uiState.value.project.audioClips, speed)
  }
  fun setTimelineZoom(pxPerSec: Float) = _uiState.update {
    it.copy(timelinePixelsPerSecond = pxPerSec.coerceIn(40f, 360f))
  }

  // --- Export MP4 / GIF ---

  fun exportMp4(config: Mp4ExportConfig) {
    stopPlayback()
    exportJob?.cancel()
    _uiState.update {
      it.copy(exportState = ExportUiState(isExporting = true, progress = 0f, statusMessage = "Starting MP4 export..."))
    }
    exportJob = viewModelScope.launch {
      runCatching {
        exporter.exportMp4(
          project = _uiState.value.project,
          projectDir = currentProjectDir(),
          config = config,
          onProgress = { p, msg ->
            _uiState.update { st ->
              st.copy(exportState = st.exportState.copy(progress = p, statusMessage = msg))
            }
          },
        )
      }.onSuccess { res ->
        _uiState.update {
          it.copy(exportState = ExportUiState(isExporting = false, progress = 1f, statusMessage = "Export complete", result = res))
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            exportState = ExportUiState(
              isExporting = false,
              errorMessage = err.message ?: "MP4 export failed",
            )
          )
        }
      }
    }
  }

  fun exportGif(config: GifExportConfig) {
    stopPlayback()
    exportJob?.cancel()
    _uiState.update {
      it.copy(exportState = ExportUiState(isExporting = true, progress = 0f, statusMessage = "Starting GIF export..."))
    }
    exportJob = viewModelScope.launch {
      runCatching {
        exporter.exportGif(
          project = _uiState.value.project,
          projectDir = currentProjectDir(),
          config = config,
          onProgress = { p, msg ->
            _uiState.update { st ->
              st.copy(exportState = st.exportState.copy(progress = p, statusMessage = msg))
            }
          },
        )
      }.onSuccess { res ->
        _uiState.update {
          it.copy(exportState = ExportUiState(isExporting = false, progress = 1f, statusMessage = "Export complete", result = res))
        }
      }.onFailure { err ->
        _uiState.update {
          it.copy(
            exportState = ExportUiState(
              isExporting = false,
              errorMessage = err.message ?: "GIF export failed",
            )
          )
        }
      }
    }
  }

  fun cancelExport() {
    exportJob?.cancel()
    _uiState.update { it.copy(exportState = ExportUiState()) }
  }

  fun clearExportResult() {
    _uiState.update { it.copy(exportState = ExportUiState()) }
  }

  override fun onCleared() {
    super.onCleared()
    playbackJob?.cancel()
    recordingJob?.cancel()
    autoSaveJob?.cancel()
    exportJob?.cancel()
    audioPlayer.stop()
  }
}

fun formatTimeMs(ms: Long): String {
  val totalSec = ms / 1000L
  val mins = totalSec / 60L
  val secs = totalSec % 60L
  val hundredths = (ms % 1000L) / 10L
  return "%02d:%02d.%02d".format(mins, secs, hundredths)
}
