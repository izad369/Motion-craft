package com.example.i18n

import com.example.model.AnimationPreset
import com.example.model.AspectPreset
import com.example.model.BackgroundType
import com.example.model.EasingType
import com.example.model.GradientDirection
import com.example.model.KeyframeProperty
import com.example.model.LoopMode
import com.example.model.OutlineDashStyle
import com.example.model.ShapeKind
import com.example.model.StickerKind
import com.example.model.TextAlignOption
import com.example.viewmodel.InspectorTab

val PersianStrings = appStrings {
  appName = "MotionCraft"
  languageCode = "fa"
  save = "ذخیره"
  cancel = "لغو"
  close = "بستن"
  done = "انجام شد"
  apply = "اعمال"
  setLabel = "تنظیم"
  reset = "بازنشانی"
  rename = "تغییر نام"
  duplicate = "تکثیر"
  delete = "حذف"
  clear = "پاک کردن"
  change = "تغییر"
  custom = "سفارشی"
  undo = "بازگشت"
  redo = "انجام مجدد"
  projectsHubMenu = "مدیریت پروژه‌ها (جدید / باز کردن / اخیر)"
  saveProject = "ذخیره پروژه"
  saveAsCopy = "ذخیره با نام دیگر..."
  renameProject = "تغییر نام پروژه..."
  duplicateProject = "تکثیر پروژه"
  exportMcnMenu = "خروجی پروژه (.mcn)..."
  importMcnMenu = "وارد کردن پروژه (.mcn)..."
  languageSettingsMenu = "زبان و تنظیمات"
  replayTutorialMenu = "آموزش تعاملی"
  imageBtn = "تصویر"
  gifBtn = "گیف"
  textBtn = "متن"
  shapeBtn = "شکل"
  stickerBtn = "استیکر"
  audioBtn = "صدا"
  drawBtn = "رسم"
  alignBtn = "تراز"
  alignLeft = "تراز از چپ"
  centerHorizontally = "وسط‌چین افقی"
  alignRight = "تراز از راست"
  alignTop = "تراز از بالا"
  centerVertically = "وسط‌چین عمودی"
  alignBottom = "تراز از پایین"
  distributeH = "توزیع افقی (+۳)"
  distributeV = "توزیع عمودی (+۳)"
  showGrid = "نمایش شبکه"
  snapToGrid = "چسبیدن به شبکه"
  smartGuides = "خطوط راهنمای هوشمند"
  panCanvasDesc = "جابه‌جایی بوم"
  multiSelectDesc = "انتخاب چندتایی"
  toggleGridDesc = "تغییر نمایش شبکه"
  zoomOutDesc = "کوچک‌نمایی"
  zoomInDesc = "بزرگ‌نمایی"
  recordBtn = "ضبط"
  stopBtn = "توقف"
  playBtn = "پخش"
  pauseBtn = "مکث"
  exportBtn = "خروجی"
  exportMp4Menu = "خروجی ویدیو MP4"
  exportGifMenu = "خروجی تصویر متحرک GIF"
  toggleLayersDesc = "نمایش/مخفی کردن لایه‌ها"
  toggleInspectorDesc = "نمایش/مخفی کردن ویژگی‌ها"
  toggleTimelineDesc = "نمایش/مخفی کردن خط زمان"
  switchThemeDesc = "تغییر پوسته"
  layersTitle = "لایه‌ها"
  multiShort = "چندتایی"
  groupShort = "گروه"
  ungroupShort = "لغو گروه"
  noLayersTitle = "هنوز لایه‌ای وجود ندارد"
  noLayersSubtitle = "از نوار بالا تصویر، گیف، متن، شکل یا استیکر اضافه کنید."
  addTextLayer = "افزودن لایه متن"
  addShapeLayer = "افزودن لایه شکل"
  addStickerLayer = "افزودن لایه استیکر"
  recordedBadge = "ضبط‌شده"
  kfShort = "کلید"
  bringForward = "آوردن به جلو"
  sendBackward = "فرستادن به عقب"
  bringToFront = "آوردن به بالاترین سطح"
  sendToBack = "فرستادن به پایین‌ترین سطح"
  renameLayerTitle = "تغییر نام لایه"
  layerNameLabel = "نام لایه"
  tabProperties = "ویژگی‌ها"
  tabAnimate = "انیمیشن"
  tabScene = "صحنه"
  selectObjectHint = "یک شیء را روی بوم یا در پنل لایه‌ها انتخاب کنید تا ویژگی‌هایش را ویرایش کنید."
  selectAnimateHint = "یک شیء را برای ویرایش فریم‌های کلیدی، پیش‌تنظیم‌ها و ضبط حرکت انتخاب کنید."
  transformHeader = "تبدیل و موقعیت"
  positionX = "موقعیت X"
  positionY = "موقعیت Y"
  widthLabel = "عرض"
  heightLabel = "ارتفاع"
  rotationLabel = "چرخش"
  scaleLabel = "مقیاس"
  opacityLabel = "شفافیت"
  flipH = "قرینه افقی"
  flipV = "قرینه عمودی"
  timelineVisibilityHeader = "بازه نمایش در خط زمان"
  appearAtStart = "زمان ظاهر شدن (شروع)"
  visibleUntilEnd = "نمایش تا پایان پروژه"
  disappearAtEnd = "زمان ناپدید شدن (پایان)"
  startAtPlayhead = "شروع @"
  endAtPlayhead = "پایان @"
  imageCropHeader = "تصویر و برش"
  cropOnCanvas = "برش روی بوم"
  doneCropping = "پایان برش"
  cornerRadius = "گردی گوشه"
  borderWidth = "ضخامت حاشیه"
  borderColor = "رنگ حاشیه"
  shapeStyleHeader = "سبک شکل"
  fillColor = "رنگ پرکننده"
  strokeWidth = "ضخامت خط دور"
  strokeColor = "رنگ خط دور"
  starPoints = "تعداد پره‌های ستاره"
  stickerStyleHeader = "سبک استیکر"
  customStickerHint = "استیکر شفاف سفارشی (PNG / WebP) با حفظ کانال شفافیت."
  chooseStickerLibrary = "انتخاب از کتابخانه استیکرها"
  primaryColor = "رنگ اصلی"
  accentColor = "رنگ مکمل"
  textTypographyHeader = "متن و تایپوگرافی"
  editPopup = "ویرایش در پنجره"
  textContentLabel = "محتوای متن"
  fontFamily = "قلم"
  fontSize = "اندازه قلم"
  letterSpacing = "فاصله حروف"
  lineHeight = "ارتفاع خط"
  textColor = "رنگ متن"
  outlineWidth = "ضخامت حاشیه متن"
  outlineColor = "رنگ حاشیه متن"
  dropShadow = "سایه متن"
  textBoxFill = "رنگ پس‌زمینه کادر متن"
  groupContainerHeader = "گروه لایه‌ها"
  groupContainerHint = "تغییرات اعمالی به این گروه، همه لایه‌های زیرمجموعه را با هم متحرک می‌کند."
  visualEffectsHeader = "جلوه‌های بصری شکل"
  outlineStyle = "نوع خط دور"
  multiColorGradient = "گرادیانت چندرنگ"
  linearLabel = "خطی"
  radialLabel = "شعاعی"
  twoStops = "۲ رنگ"
  threeStops = "۳ رنگ"
  angleLabel = "زاویه"
  stopPrefix = "رنگ"
  bevelTitle = "برجستگی (سه‌بعدی)"
  depthLabel = "عمق"
  lightDirection = "جهت نور"
  highlightLabel = "روشنایی"
  shadowLabel = "سایه"
  glowTitle = "درخشش"
  glowColor = "رنگ درخشش"
  radiusLabel = "شعاع"
  intensityLabel = "شدت"
  transparencyLabel = "شفافیت"
  blurRadius = "شعاع محوشدگی"
  offsetX = "انحراف افقی"
  offsetY = "انحراف عمودی"
  floorReflection = "بازتاب کف"
  gapLabel = "فاصله"
  lengthLabel = "طول"
  touchMotionRecording = "ضبط حرکت لمسی"
  recordingInstructions = "دکمه ضبط را بزنید و شیء را بکشید، بچرخانید، بزرگ‌نمایی کنید یا ویژگی‌هایش را همزمان تغییر دهید."
  recordMotionBtn = "ضبط حرکت"
  replayBtn = "پخش مجدد"
  recordAgainBtn = "ضبط دوباره"
  resumeBtn = "ادامه"
  restartRecBtn = "ضبط از نو"
  liveOpacity = "شفافیت زنده"
  recPausedBanner = "ضبط متوقف شد"
  recordingMotionBanner = "در حال ضبط حرکت"
  recordingDragHint = "• کشیدن / چرخش / مقیاس یا ویرایش ویژگی‌ها"
  trackTimingLoop = "زمان‌بندی و تکرار"
  playbackSpeed = "سرعت پخش"
  reverseBtn = "معکوس"
  speedUpBtn = "سریع‌تر"
  slowDownBtn = "آهسته‌تر"
  manualKeyframesHeader = "فریم‌های کلیدی دستی"
  autoKeyframeOnEdit = "کلیدگذاری خودکار هنگام ویرایش"
  addKeyframeAt = "افزودن کلید در"
  easingCurve = "منحنی شتاب"
  keyframeSingleProp = "کلید برای یک ویژگی"
  keyframesAtHeader = "کلیدها @"
  tapToCycleEasing = "لمس برای تغییر منحنی"
  customMotionLibrary = "کتابخانه حرکات سفارشی"
  saveMotionAsPreset = "ذخیره حرکت به‌عنوان پیش‌تنظیم"
  presetDurationSpeed = "مدت و سرعت پیش‌تنظیم"
  durationLabel = "مدت"
  speedLabel = "سرعت"
  customPresetsEmptyHint = "حرکت هر شیء را روی بوم ضبط کنید و اینجا ذخیره کنید تا در پروژه‌های دیگر هم استفاده شود."
  previewBtn = "پیش‌نمایش"
  saveCustomPresetTitle = "ذخیره پیش‌تنظیم حرکت سفارشی"
  presetNameLabel = "نام پیش‌تنظیم"
  savePresetBtn = "ذخیره پیش‌تنظیم"
  renamePresetTitle = "تغییر نام پیش‌تنظیم"
  builtInPresetsHeader = "پیش‌تنظیم‌های انیمیشن آماده"
  presetDuration = "مدت پیش‌تنظیم"
  presetIntensity = "شدت پیش‌تنظیم"
  targetColor = "رنگ مقصد"
  catAll = "همه"
  catPosition = "موقعیت"
  catRotation = "چرخش"
  catScale = "مقیاس"
  catColor = "رنگ"
  canvasDimensionsHeader = "ابعاد بوم"
  timelineDurationLabel = "مدت خط زمان"
  frameRateFps = "نرخ فریم (FPS)"
  sceneBackgroundHeader = "پس‌زمینه صحنه"
  backgroundColor = "رنگ پس‌زمینه"
  gradientStart = "شروع گرادیانت"
  gradientEnd = "پایان گرادیانت"
  builtInBackdrops = "پس‌زمینه‌های آماده استودیو"
  importCustomBgImage = "وارد کردن تصویر پس‌زمینه دلخواه"
  imageOpacity = "شفافیت تصویر"
  transparentBgHint = "بوم شفاف هنگام خروجی گیف متحرک، پس‌زمینه بدون رنگ (آلفا) خواهد داشت."
  gridAlignmentHeader = "شبکه و ترازبندی"
  appSettingsHeader = "زبان و راهنما"
  appLanguageLabel = "زبان برنامه"
  activeLanguageHint = "زبان فعال"
  replayTutorialBtn = "پخش دوباره آموزش تعاملی"
  showTimelineBar = "▲ نمایش خط زمان و کنترل‌های پخش"
  objectsLabel = "اشیاء"
  audioTracksLabel = "لایه صدا"
  addShort = "+ افزودن"
  audioDragHint = "کلیپ صدا را برای جابه‌جایی و لبه‌های آن را برای برش بکشید"
  volShort = "صدا"
  atPlayhead = "در مکان‌نما"
  inShort = "ورود"
  outShort = "خروج"
  addKeyframeShort = "+ فریم کلیدی"
  addAudioShort = "+ صدا"
  projectsHubTitle = "مرکز پروژه‌ها"
  recentProjectsTab = "پروژه‌های اخیر"
  createNewProjectTab = "ایجاد پروژه جدید"
  noSavedProjects = "هنوز پروژه‌ای ذخیره نشده است."
  projectNameLabel = "نام پروژه"
  aspectPresetLabel = "نسبت تصویر"
  widthPx = "عرض (پیکسل)"
  heightPx = "ارتفاع (پیکسل)"
  secShort = "ثانیه"
  includeStarterObjects = "افزودن اشیاء نمونه متحرک به صحنه"
  createProjectBtn = "ساخت پروژه"
  renameProjectTitle = "تغییر نام پروژه"
  saveProjectAsTitle = "ذخیره کپی پروژه"
  saveCopyBtn = "ذخیره کپی"
  editTextTitle = "ویرایش متن"
  addShapeTitle = "افزودن شکل"
  stickerLibraryTitle = "کتابخانه استیکرها و عناصر گرافیکی"
  builtInTab = "آماده"
  myStickersTab = "استیکرهای من"
  importCustomStickerBtn = "وارد کردن استیکر شفاف PNG / WebP"
  noCustomStickersHint = "هنوز استیکر سفارشی ندارید. تصاویر شفاف PNG یا WebP را به کتابخانه خود اضافه کنید."
  renameStickerTitle = "تغییر نام استیکر"
  stickerNameLabel = "نام استیکر"
  drawPathTapHint = "برای افزودن نقطه روی بوم ضربه بزنید"
  closeShapeBtn = "بستن شکل"
  openLineBtn = "خط باز"
  exportMp4Title = "خروجی ویدیو MP4"
  exportGifTitle = "خروجی گیف متحرک (GIF)"
  resolutionLabel = "وضوح تصویر"
  dimensionsLabel = "ابعاد"
  frameRateLabel = "نرخ فریم"
  rangeLabel = "بازه"
  compatibilityModeLabel = "حالت سازگاری تبلت (H.264 Baseline 3.1)"
  compatibilityModeSub = "محدودسازی به 720p @ 30fps برای پخش بدون خطا در تبلت‌های سامسونگ و اندروید"
  loopingLabel = "تکرار حلقه"
  loopInfinite = "نامحدود"
  loopOnce = "یک بار"
  loopThree = "۳ بار"
  paletteOptimization = "بهینه‌سازی پالت رنگ و حجم"
  ditheringLabel = "هموارسازی فلوید-اشتاینبرگ (گرادیانت نرم‌تر)"
  exportMp4Btn = "شروع خروجی MP4"
  exportGifBtn = "شروع خروجی GIF"
  cancelExportBtn = "لغو خروجی"
  savedToDevice = "در دستگاه ذخیره شد"
  locationPrefix = "مسیر"
  framesPrefix = "فریم‌ها"
  sizePrefix = "حجم"
  shareOpenFile = "اشتراک‌گذاری / باز کردن فایل"
  exportMcnTitle = "خروجی فایل پروژه بومی (.mcn)"
  exportMcnSubtitle = "تمام پروژه، تصاویر، فایل‌های صوتی و انیمیشن‌ها را در یک فایل فشرده .mcn بسته‌بندی می‌کند."
  protectWithPassword = "رمزگذاری با گذرواژه (AES-GCM)"
  passwordOptionalLabel = "گذرواژه"
  confirmPasswordLabel = "تکرار گذرواژه"
  passwordMismatchError = "گذرواژه‌ها با هم مطابقت ندارند."
  exportMcnBtn = "ذخیره فایل .mcn"
  enterMcnPasswordTitle = "پروژه رمزگذاری‌شده .mcn"
  enterMcnPasswordHint = "برای رمزگشایی و باز کردن این فایل .mcn گذرواژه پروژه را وارد کنید."
  unlockAndImport = "بازگشایی و ورود"
  mcnWrongPasswordError = "گذرواژه واردشده برای این فایل .mcn نادرست است."
  mcnCorruptedError = "فایل .mcn نامعتبر یا آسیب‌دیده است."
  mcnUnsupportedVersionError = "این فایل .mcn با نسخه جدیدتری ساخته شده که پشتیبانی نمی‌شود."
  mcnExportSuccess = "فایل پروژه .mcn با موفقیت ذخیره شد."
  mcnImportSuccess = "فایل پروژه .mcn با موفقیت وارد شد."
  tutorialSkip = "رد کردن"
  tutorialPrevious = "قبلی"
  tutorialNext = "بعدی"
  tutorialFinish = "پایان"
  tutorialStepOf = "مرحله"
  tutorialSteps = listOf(
    TutorialStepCopy("بوم اصلی", "برای انتخاب هر شیء ضربه بزنید، برای جابه‌جایی بکشید و با دستگیره‌های گوشه اندازه و چرخش را حتی برای اشیاء دارای انیمیشن تغییر دهید."),
    TutorialStepCopy("نوار ابزار بالا", "تصویر، گیف متحرک، متن، شکل، استیکر، مسیر سفارشی و صدا اضافه کنید و شبکه، تراز و بزرگ‌نمایی را کنترل نمایید."),
    TutorialStepCopy("پنل لایه‌ها", "ترتیب لایه‌ها را تغییر دهید، نمایش یا قفل را مدیریت کنید، نام لایه‌ها را عوض کنید و آن‌ها را گروه‌بندی نمایید."),
    TutorialStepCopy("پنل ویژگی‌ها", "مختصات دقیق، اندازه، چرخش، رنگ، تایپوگرافی، جلوه‌های ویژه و بازه زمانی حضور هر شیء را تنظیم کنید."),
    TutorialStepCopy("خط زمان انیمیشن", "مکان‌نما را حرکت دهید، زمان ظاهر و ناپدید شدن اشیاء را تنظیم کنید، کلیدها را بکشید و صداها را هماهنگ نمایید."),
    TutorialStepCopy("کنترل‌های فریم کلیدی", "در موقعیت مکان‌نما فریم کلیدی بسازید، کلیدگذاری خودکار را فعال کنید و منحنی‌های حرکت نرم یا جهشی را برگزینید."),
    TutorialStepCopy("پیش‌تنظیم‌های انیمیشن", "انیمیشن‌های آماده موقعیت، چرخش، مقیاس و رنگ را اعمال کرده و مدت، شدت و رنگ مقصد را سفارشی کنید."),
    TutorialStepCopy("ضبط حرکت (Motion Recorder)", "دکمه ضبط را بزنید تا حرکت لمسی یا قلم و تغییرات زنده ویژگی‌ها به صورت خودکار در فریم‌های کلیدی ثبت شوند."),
    TutorialStepCopy("ذخیره و باز کردن (.mcn)", "از منوی پروژه فایل بومی و رمزگذاری‌شده .mcn ذخیره و بازیابی کنید یا زبان رابط کاربری را تغییر دهید."),
    TutorialStepCopy("خروجی MP4 و GIF", "ویدیوهای سازگار H.264 MP4 همراه با صدا یا گیف‌های متحرک باکیفیت را مستقیماً در گالری تبلت ذخیره کنید."),
  )
  redShort = "ق"
  greenShort = "س"
  blueShort = "آ"
  alphaLabel = "شفافیت"
  inspectorTabLabels = mapOf(
    InspectorTab.PROPERTIES to "ویژگی‌ها",
    InspectorTab.ANIMATE to "انیمیشن",
    InspectorTab.SCENE to "صحنه",
  )
  aspectLabels = mapOf(
    AspectPreset.LANDSCAPE_16_9 to "۱۶:۹ افقی",
    AspectPreset.PORTRAIT_9_16 to "۹:۱۶ عمودی",
    AspectPreset.SQUARE_1_1 to "۱:۱ مربع",
    AspectPreset.CLASSIC_4_3 to "۴:۳ کلاسیک",
    AspectPreset.CUSTOM to "سفارشی",
  )
  backgroundTypeLabels = mapOf(
    BackgroundType.SOLID to "تک‌رنگ",
    BackgroundType.GRADIENT to "گرادیانت",
    BackgroundType.IMAGE to "تصویر",
    BackgroundType.TRANSPARENT to "شفاف",
  )
  gradientDirLabels = mapOf(
    GradientDirection.TOP_TO_BOTTOM to "عمودی",
    GradientDirection.LEFT_TO_RIGHT to "افقی",
    GradientDirection.DIAGONAL_TL_BR to "مورب",
    GradientDirection.RADIAL to "شعاعی",
  )
  dashStyleLabels = mapOf(
    OutlineDashStyle.SOLID to "پیوسته",
    OutlineDashStyle.DASHED to "خط‌چین",
    OutlineDashStyle.DOTTED to "نقطه‌چین",
  )
  keyframePropLabels = mapOf(
    KeyframeProperty.X to "موقعیت X",
    KeyframeProperty.Y to "موقعیت Y",
    KeyframeProperty.WIDTH to "عرض",
    KeyframeProperty.HEIGHT to "ارتفاع",
    KeyframeProperty.ROTATION to "چرخش",
    KeyframeProperty.SCALE_X to "مقیاس X",
    KeyframeProperty.SCALE_Y to "مقیاس Y",
    KeyframeProperty.OPACITY to "شفافیت",
    KeyframeProperty.FILL_COLOR to "رنگ پرکننده",
    KeyframeProperty.STROKE_COLOR to "رنگ خط دور",
  )
  easingLabels = mapOf(
    EasingType.LINEAR to "خطی",
    EasingType.EASE_IN to "شروع آرام",
    EasingType.EASE_OUT to "پایان آرام",
    EasingType.EASE_IN_OUT to "آرام دوطرفه",
    EasingType.SMOOTH to "نرم",
    EasingType.BOUNCE to "جهشی",
    EasingType.ELASTIC to "کشسانی",
  )
  loopModeLabels = mapOf(
    LoopMode.NONE to "یک بار",
    LoopMode.LOOP to "تکرار",
    LoopMode.PING_PONG to "رفت‌وبرگشت",
  )
  presetLabels = mapOf(
    AnimationPreset.MOVE_LEFT to "حرکت به چپ",
    AnimationPreset.MOVE_RIGHT to "حرکت به راست",
    AnimationPreset.MOVE_UP to "حرکت به بالا",
    AnimationPreset.MOVE_DOWN to "حرکت به پایین",
    AnimationPreset.MOVE_IN to "ورود لغزشی",
    AnimationPreset.MOVE_OUT to "خروج لغزشی",
    AnimationPreset.BOUNCE to "جهش",
    AnimationPreset.SHAKE to "لرزش",
    AnimationPreset.FLOATING to "شناور",
    AnimationPreset.ROTATE_CW to "چرخش ساعتگرد",
    AnimationPreset.ROTATE_CCW to "چرخش پادساعتگرد",
    AnimationPreset.CONTINUOUS_SPIN to "چرخش پیوسته",
    AnimationPreset.SWING to "تاب خوردن",
    AnimationPreset.GROW to "بزرگ شدن",
    AnimationPreset.SHRINK to "کوچک شدن",
    AnimationPreset.PULSE to "ضربان",
    AnimationPreset.POP_IN to "ورود ناگهانی",
    AnimationPreset.POP_OUT to "خروج ناگهانی",
    AnimationPreset.ZOOM_IN to "زوم ورود",
    AnimationPreset.ZOOM_OUT to "زوم خروج",
    AnimationPreset.COLOR_TRANSITION to "تغییر رنگ",
    AnimationPreset.FADE_BETWEEN_COLORS to "محو بین دو رنگ",
    AnimationPreset.COLOR_CYCLING to "چرخه رنگ‌ها",
    AnimationPreset.FLASH_HIGHLIGHT to "چشمک درخشان",
    AnimationPreset.FADE_IN to "پدیدار شدن",
    AnimationPreset.FADE_OUT to "محو شدن",
  )
  shapeLabels = mapOf(
    ShapeKind.RECTANGLE to "مستطیل",
    ShapeKind.ROUNDED_RECT to "مستطیل گرد",
    ShapeKind.CIRCLE to "دایره",
    ShapeKind.ELLIPSE to "بیضی",
    ShapeKind.TRIANGLE to "مثلث",
    ShapeKind.LINE to "خط",
    ShapeKind.ARROW to "فلش",
    ShapeKind.DOUBLE_ARROW to "فلش دوسویه",
    ShapeKind.PENTAGON to "پنج‌ضلعی",
    ShapeKind.HEXAGON to "شش‌ضلعی",
    ShapeKind.STAR to "ستاره",
    ShapeKind.DIAMOND to "لوزی",
    ShapeKind.SPEECH_BUBBLE to "حباب گفتگو",
    ShapeKind.HEART to "قلب",
    ShapeKind.CROSS to "ضربدر",
    ShapeKind.CUSTOM_PATH to "مسیر سفارشی",
  )
  stickerLabels = mapOf(
    StickerKind.ROCKET to "موشک",
    StickerKind.SPARKLE to "درخشش",
    StickerKind.CROWN to "تاج",
    StickerKind.TROPHY to "جام",
    StickerKind.LIGHTNING to "آذرخش",
    StickerKind.SUN to "خورشید",
    StickerKind.CLOUD to "ابر",
    StickerKind.FIRE to "شعله",
    StickerKind.MUSIC_NOTE to "موسیقی",
    StickerKind.CAMERA to "دوربین",
    StickerKind.PLAY_BADGE to "پخش",
    StickerKind.POINTER to "اشاره‌گر",
    StickerKind.CHECK_BADGE to "تأییدشده",
    StickerKind.RIBBON to "نشان",
    StickerKind.PLANET to "سیاره",
    StickerKind.BUTTERFLY to "پروانه",
    StickerKind.LEAF to "برگ",
    StickerKind.GEAR to "چرخ‌دنده",
    StickerKind.TARGET to "هدف",
    StickerKind.FLAG to "پرچم",
    StickerKind.MEGAPHONE to "اعلان",
    StickerKind.BELL to "زنگ",
    StickerKind.CHAT_HEART to "عشق",
    StickerKind.EXPLOSION to "انفجار",
  )
  textAlignLabels = mapOf(
    TextAlignOption.LEFT to "چپ",
    TextAlignOption.CENTER to "وسط",
    TextAlignOption.RIGHT to "راست",
  )
}

val ArabicStrings = appStrings {
  appName = "MotionCraft"
  languageCode = "ar"
  save = "حفظ"
  cancel = "إلغاء"
  close = "إغلاق"
  done = "تم"
  apply = "تطبيق"
  setLabel = "تعيين"
  reset = "إعادة ضبط"
  rename = "إعادة تسمية"
  duplicate = "تكرار"
  delete = "حذف"
  clear = "مسح"
  change = "تغيير"
  custom = "مخصص"
  undo = "تراجع"
  redo = "إعادة"
  projectsHubMenu = "مركز المشاريع (جديد / فتح / الأخيرة)"
  saveProject = "حفظ المشروع"
  saveAsCopy = "حفظ كنسخة..."
  renameProject = "إعادة تسمية المشروع..."
  duplicateProject = "تكرار المشروع"
  exportMcnMenu = "تصدير المشروع (.mcn)..."
  importMcnMenu = "استيراد مشروع (.mcn)..."
  languageSettingsMenu = "اللغة والإعدادات"
  replayTutorialMenu = "الدليل التفاعلي"
  imageBtn = "صورة"
  gifBtn = "GIF"
  textBtn = "نص"
  shapeBtn = "شكل"
  stickerBtn = "ملصق"
  audioBtn = "صوت"
  drawBtn = "رسم"
  alignBtn = "محاذاة"
  alignLeft = "محاذاة لليسار"
  centerHorizontally = "توسيط أفقي"
  alignRight = "محاذاة لليمين"
  alignTop = "محاذاة للأعلى"
  centerVertically = "توسيط عمودي"
  alignBottom = "محاذاة للأسفل"
  distributeH = "توزيع أفقي (+3)"
  distributeV = "توزيع عمودي (+3)"
  showGrid = "إظهار الشبكة"
  snapToGrid = "الالتقاط بالشبكة"
  smartGuides = "أدلة المحاذاة الذكية"
  panCanvasDesc = "تحريك اللوحة"
  multiSelectDesc = "تحديد متعدد"
  toggleGridDesc = "تبديل الشبكة"
  zoomOutDesc = "تصغير"
  zoomInDesc = "تكبير"
  recordBtn = "تسجيل"
  stopBtn = "إيقاف"
  playBtn = "تشغيل"
  pauseBtn = "إيقاف مؤقت"
  exportBtn = "تصدير"
  exportMp4Menu = "تصدير فيديو MP4"
  exportGifMenu = "تصدير صورة GIF متحركة"
  toggleLayersDesc = "إظهار/إخفاء الطبقات"
  toggleInspectorDesc = "إظهار/إخفاء الخصائص"
  toggleTimelineDesc = "إظهار/إخفاء الجدول الزمني"
  switchThemeDesc = "تبديل المظهر"
  layersTitle = "الطبقات"
  multiShort = "متعدد"
  groupShort = "تجميع"
  ungroupShort = "فك التجميع"
  noLayersTitle = "لا توجد طبقات بعد"
  noLayersSubtitle = "أضف صورة أو GIF أو نصاً أو شكلاً أو ملصقاً من الشريط العلوي."
  addTextLayer = "إضافة طبقة نص"
  addShapeLayer = "إضافة طبقة شكل"
  addStickerLayer = "إضافة طبقة ملصق"
  recordedBadge = "مسجل"
  kfShort = "مفتاح"
  bringForward = "تقديم خطوة"
  sendBackward = "إرجاع خطوة"
  bringToFront = "إحضار للأمام"
  sendToBack = "إرسال للخلف"
  renameLayerTitle = "تغيير اسم الطبقة"
  layerNameLabel = "اسم الطبقة"
  tabProperties = "الخصائص"
  tabAnimate = "التحريك"
  tabScene = "المشهد"
  selectObjectHint = "حدد عنصراً على اللوحة أو في الطبقات لتعديل خصائصه."
  selectAnimateHint = "حدد عنصراً لتحرير الإطارات المفتاحية والأنماط وتسجيل الحركة."
  transformHeader = "التحويل والموضع"
  positionX = "الموضع X"
  positionY = "الموضع Y"
  widthLabel = "العرض"
  heightLabel = "الارتفاع"
  rotationLabel = "الدوران"
  scaleLabel = "المقياس"
  opacityLabel = "الشفافية"
  flipH = "قلب أفقي"
  flipV = "قلب عمودي"
  timelineVisibilityHeader = "ظهور الخط الزمني"
  appearAtStart = "الظهور عند (البداية)"
  visibleUntilEnd = "مرئي حتى نهاية المشروع"
  disappearAtEnd = "الاختفاء عند (النهاية)"
  startAtPlayhead = "بدء @"
  endAtPlayhead = "نهاية @"
  imageCropHeader = "الصورة والاقتصاص"
  cropOnCanvas = "اقتصاص على اللوحة"
  doneCropping = "إنهاء الاقتصاص"
  cornerRadius = "استدارة الزوايا"
  borderWidth = "عرض الإطار"
  borderColor = "لون الإطار"
  shapeStyleHeader = "نمط الشكل"
  fillColor = "لون التعبئة"
  strokeWidth = "سُمك الحدود"
  strokeColor = "لون الحدود"
  starPoints = "نقاط النجمة"
  stickerStyleHeader = "نمط الملصق"
  customStickerHint = "ملصق شفاف مخصص (PNG / WebP) يحفظ قناة الشفافية."
  chooseStickerLibrary = "اختر من مكتبة الملصقات"
  primaryColor = "اللون الأساسي"
  accentColor = "اللون الثانوي"
  textTypographyHeader = "النص والخطوط"
  editPopup = "نافذة التحرير"
  textContentLabel = "محتوى النص"
  fontFamily = "نوع الخط"
  fontSize = "حجم الخط"
  letterSpacing = "تباعد الأحرف"
  lineHeight = "ارتفاع السطر"
  textColor = "لون النص"
  outlineWidth = "سمك المخطط"
  outlineColor = "لون المخطط"
  dropShadow = "ظل النص"
  textBoxFill = "لون خلفية النص"
  groupContainerHeader = "حاوية المجموعة"
  groupContainerHint = "التحويلات المطبقة على هذه المجموعة تحرك جميع الطبقات الفرعية معاً."
  visualEffectsHeader = "التأثيرات البصرية للشكل"
  outlineStyle = "نمط الحدود"
  multiColorGradient = "تدرج متعدد الألوان"
  linearLabel = "خطي"
  radialLabel = "شعاعي"
  twoStops = "لونان"
  threeStops = "٣ ألوان"
  angleLabel = "الزاوية"
  stopPrefix = "لون"
  bevelTitle = "تجسيم ثلاثي الأبعاد"
  depthLabel = "العمق"
  lightDirection = "اتجاه الضوء"
  highlightLabel = "إضاءة"
  shadowLabel = "ظل"
  glowTitle = "توهج"
  glowColor = "لون التوهج"
  radiusLabel = "نصف القطر"
  intensityLabel = "الشدة"
  transparencyLabel = "الشفافية"
  blurRadius = "نصف قطر التمويه"
  offsetX = "إزاحة X"
  offsetY = "إزاحة Y"
  floorReflection = "انعكاس الأرضية"
  gapLabel = "الفجوة"
  lengthLabel = "الطول"
  touchMotionRecording = "تسجيل الحركة باللمس"
  recordingInstructions = "اضغط تسجيل ثم اسحب أو دوّر أو كبّر أو عدّل الخصائص مباشرة."
  recordMotionBtn = "تسجيل الحركة"
  replayBtn = "إعادة التشغيل"
  recordAgainBtn = "تسجيل مجدداً"
  resumeBtn = "استئناف"
  restartRecBtn = "إعادة التسجيل"
  liveOpacity = "الشفافية الحية"
  recPausedBanner = "توقف التسجيل مؤقتاً"
  recordingMotionBanner = "جاري تسجيل الحركة"
  recordingDragHint = "• اسحب / قرّب / دوّر أو عدّل الخصائص"
  trackTimingLoop = "التوقيت والتكرار"
  playbackSpeed = "سرعة التشغيل"
  reverseBtn = "عكس"
  speedUpBtn = "تسريع"
  slowDownBtn = "إبطاء"
  manualKeyframesHeader = "الإطارات المفتاحية اليدوية"
  autoKeyframeOnEdit = "إطار مفتاحي تلقائي عند التعديل"
  addKeyframeAt = "إضافة إطار مفتاحي عند"
  easingCurve = "منحنى الحركة"
  keyframeSingleProp = "إطار مفتاحي لخاصية واحدة"
  keyframesAtHeader = "الإطارات @"
  tapToCycleEasing = "انقر للتبديل"
  customMotionLibrary = "مكتبة الحركات المخصصة"
  saveMotionAsPreset = "حفظ الحركة كنمط مخصص"
  presetDurationSpeed = "مدة وسرعة النمط"
  durationLabel = "المدة"
  speedLabel = "السرعة"
  customPresetsEmptyHint = "سجل حركة أي عنصر على اللوحة ثم احفظها هنا لإعادة استخدامها عبر المشاريع."
  previewBtn = "معاينة"
  saveCustomPresetTitle = "حفظ نمط حركة مخصص"
  presetNameLabel = "اسم النمط"
  savePresetBtn = "حفظ النمط"
  renamePresetTitle = "إعادة تسمية النمط"
  builtInPresetsHeader = "أنماط التحريك الجاهزة"
  presetDuration = "مدة النمط"
  presetIntensity = "شدة النمط"
  targetColor = "اللون المستهدف"
  catAll = "الكل"
  catPosition = "الموضع"
  catRotation = "الدوران"
  catScale = "المقياس"
  catColor = "اللون"
  canvasDimensionsHeader = "أبعاد اللوحة"
  timelineDurationLabel = "مدة الجدول الزمني"
  frameRateFps = "معدل الإطارات (FPS)"
  sceneBackgroundHeader = "خلفية المشهد"
  backgroundColor = "لون الخلفية"
  gradientStart = "بداية التدرج"
  gradientEnd = "نهاية التدرج"
  builtInBackdrops = "خلفيات الاستوديو الجاهزة"
  importCustomBgImage = "استيراد صورة خلفية مخصصة"
  imageOpacity = "شفافية الصورة"
  transparentBgHint = "تصدير اللوحة الشفافة يحفظ قناة ألفا في صور GIF المتحركة."
  gridAlignmentHeader = "الشبكة والمحاذاة"
  appSettingsHeader = "اللغة والمساعدة"
  appLanguageLabel = "لغة التطبيق"
  activeLanguageHint = "اللغة النشطة"
  replayTutorialBtn = "إعادة عرض الدليل التفاعلي"
  showTimelineBar = "▲ إظهار الجدول الزمني وأزرار التشغيل"
  objectsLabel = "العناصر"
  audioTracksLabel = "المسارات الصوتية"
  addShort = "+ إضافة"
  audioDragHint = "اسحب المقطع الصوتي لتحريكه • اسحب الحواف لقصه"
  volShort = "الصوت"
  atPlayhead = "عند المؤشر"
  inShort = "دخول"
  outShort = "خروج"
  addKeyframeShort = "+ مفتاح"
  addAudioShort = "+ صوت"
  projectsHubTitle = "مركز المشاريع"
  recentProjectsTab = "المشاريع الأخيرة"
  createNewProjectTab = "إنشاء مشروع جديد"
  noSavedProjects = "لا توجد مشاريع محفوظة بعد."
  projectNameLabel = "اسم المشروع"
  aspectPresetLabel = "نسبة العرض إلى الارتفاع"
  widthPx = "العرض (بكسل)"
  heightPx = "الارتفاع (بكسل)"
  secShort = "ث"
  includeStarterObjects = "تضمين عناصر متحركة جاهزة للبداية"
  createProjectBtn = "إنشاء المشروع"
  renameProjectTitle = "إعادة تسمية المشروع"
  saveProjectAsTitle = "حفظ نسخة من المشروع"
  saveCopyBtn = "حفظ النسخة"
  editTextTitle = "تحرير النص"
  addShapeTitle = "إضافة شكل"
  stickerLibraryTitle = "مكتبة الملصقات والعناصر"
  builtInTab = "جاهزة"
  myStickersTab = "ملصقاتي"
  importCustomStickerBtn = "استيراد ملصق شفاف PNG / WebP"
  noCustomStickersHint = "لا توجد ملصقات مخصصة بعد. استورد صور PNG أو WebP شفافة لمكتبتك."
  renameStickerTitle = "تغيير اسم الملصق"
  stickerNameLabel = "اسم الملصق"
  drawPathTapHint = "انقر على اللوحة لإضافة نقاط المسار"
  closeShapeBtn = "إغلاق الشكل"
  openLineBtn = "خط مفتوح"
  exportMp4Title = "تصدير فيديو MP4"
  exportGifTitle = "تصدير صورة GIF متحركة"
  resolutionLabel = "الدقة"
  dimensionsLabel = "الأبعاد"
  frameRateLabel = "معدل الإطارات"
  rangeLabel = "النطاق"
  compatibilityModeLabel = "وضع توافق الأجهزة اللوحية (H.264 Baseline 3.1)"
  compatibilityModeSub = "يقيد الدقة إلى 720p @ 30fps لتشغيل سلس على أجهزة سامسونج وأندرويد"
  loopingLabel = "التكرار"
  loopInfinite = "لانهائي"
  loopOnce = "مرة واحدة"
  loopThree = "٣ مرات"
  paletteOptimization = "تحسين لوحة الألوان والحجم"
  ditheringLabel = "تنعيم Floyd-Steinberg (تدرجات أنعم)"
  exportMp4Btn = "تصدير MP4"
  exportGifBtn = "تصدير GIF"
  cancelExportBtn = "إلغاء التصدير"
  savedToDevice = "تم الحفظ على الجهاز"
  locationPrefix = "المسار"
  framesPrefix = "الإطارات"
  sizePrefix = "الحجم"
  shareOpenFile = "مشاركة / فتح الملف"
  exportMcnTitle = "تصدير ملف المشروع (.mcn)"
  exportMcnSubtitle = "يجمع المشروع بالكامل والوسائط والصوت والحركات في أرشيف .mcn مضغوط."
  protectWithPassword = "تشفير بكلمة مرور (AES-GCM)"
  passwordOptionalLabel = "كلمة المرور"
  confirmPasswordLabel = "تأكيد كلمة المرور"
  passwordMismatchError = "كلمتا المرور غير متطابقتين."
  exportMcnBtn = "حفظ ملف .mcn"
  enterMcnPasswordTitle = "مشروع .mcn مشفر"
  enterMcnPasswordHint = "أدخل كلمة مرور المشروع لفك تشفير وفتح هذا الملف."
  unlockAndImport = "فتح واستيراد"
  mcnWrongPasswordError = "كلمة المرور غير صحيحة لهذا الملف."
  mcnCorruptedError = "ملف .mcn غير صالح أو تالف."
  mcnUnsupportedVersionError = "تم حفظ ملف .mcn بإصدار أحدث غير مدعوم."
  mcnExportSuccess = "تم تصدير ملف .mcn بنجاح."
  mcnImportSuccess = "تم استيراد مشروع .mcn بنجاح."
  tutorialSkip = "تخطي"
  tutorialPrevious = "السابق"
  tutorialNext = "التالي"
  tutorialFinish = "إنهاء"
  tutorialStepOf = "خطوة"
  tutorialSteps = listOf(
    TutorialStepCopy("اللوحة الرئيسية", "انقر لتحديد أي عنصر واسحب لتحريكه واستخدم مقابض الزوايا لتغيير حجمه وتدويره حتى مع وجود تحريك."),
    TutorialStepCopy("الشريط العلوي", "أضف الصور وملفات GIF والنصوص والأشكال والملصقات والمسارات المرسومة والصوت مع أدوات المحاذاة والشبكة."),
    TutorialStepCopy("لوحة الطبقات", "تحكم بترتيب الطبقات والظهور والقفل وأعد التسمية وجمّع عدة طبقات معاً."),
    TutorialStepCopy("لوحة الخصائص", "اضبط الإحداثيات والحجم والدوران والألوان والخطوط والتأثيرات ونطاق الظهور الزمني بدقة."),
    TutorialStepCopy("الجدول الزمني", "حرّك مؤشر الوقت وحدد متى يظهر ويختفي كل عنصر واسحب الإطارات المفتاحية وامزج الصوت."),
    TutorialStepCopy("الإطارات المفتاحية", "أضف إطارات مفتاحية عند المؤشر أو فعّل الإطارات التلقائية واختر منحنيات الحركة."),
    TutorialStepCopy("أنماط التحريك", "طبّق أنماطاً جاهزة للموضع والدوران والمقياس واللون مع تخصيص المدة والشدة واللون."),
    TutorialStepCopy("مسجل الحركة", "اضغط تسجيل لالتقاط حركات الإصبع أو القلم وتعديلات الخصائص المباشرة إلى إطارات مفتاحية."),
    TutorialStepCopy("حفظ المشروع (.mcn)", "افتح قائمة المشروع لحفظ وفتح ملفات .mcn المشفرة أو تغيير لغة التطبيق."),
    TutorialStepCopy("تصدير MP4 و GIF", "صدّر فيديوهات H.264 MP4 متوافقة مع الصوت أو صور GIF متحركة مباشرة إلى المعرض."),
  )
  redShort = "أح"
  greenShort = "أخ"
  blueShort = "أز"
  alphaLabel = "الشفافية"
  inspectorTabLabels = mapOf(
    InspectorTab.PROPERTIES to "الخصائص",
    InspectorTab.ANIMATE to "التحريك",
    InspectorTab.SCENE to "المشهد",
  )
  aspectLabels = mapOf(
    AspectPreset.LANDSCAPE_16_9 to "16:9 أفقي",
    AspectPreset.PORTRAIT_9_16 to "9:16 عمودي",
    AspectPreset.SQUARE_1_1 to "1:1 مربع",
    AspectPreset.CLASSIC_4_3 to "4:3 كلاسيكي",
    AspectPreset.CUSTOM to "مخصص",
  )
  backgroundTypeLabels = mapOf(
    BackgroundType.SOLID to "لون ثابت",
    BackgroundType.GRADIENT to "تدرج",
    BackgroundType.IMAGE to "صورة",
    BackgroundType.TRANSPARENT to "شفاف",
  )
  gradientDirLabels = mapOf(
    GradientDirection.TOP_TO_BOTTOM to "عمودي",
    GradientDirection.LEFT_TO_RIGHT to "أفقي",
    GradientDirection.DIAGONAL_TL_BR to "قطري",
    GradientDirection.RADIAL to "شعاعي",
  )
  dashStyleLabels = mapOf(
    OutlineDashStyle.SOLID to "متصل",
    OutlineDashStyle.DASHED to "متقطع",
    OutlineDashStyle.DOTTED to "منقط",
  )
  keyframePropLabels = mapOf(
    KeyframeProperty.X to "الموضع X",
    KeyframeProperty.Y to "الموضع Y",
    KeyframeProperty.WIDTH to "العرض",
    KeyframeProperty.HEIGHT to "الارتفاع",
    KeyframeProperty.ROTATION to "الدوران",
    KeyframeProperty.SCALE_X to "المقياس X",
    KeyframeProperty.SCALE_Y to "المقياس Y",
    KeyframeProperty.OPACITY to "الشفافية",
    KeyframeProperty.FILL_COLOR to "لون التعبئة",
    KeyframeProperty.STROKE_COLOR to "لون الحدود",
  )
  easingLabels = mapOf(
    EasingType.LINEAR to "خطي",
    EasingType.EASE_IN to "دخول ناعم",
    EasingType.EASE_OUT to "خروج ناعم",
    EasingType.EASE_IN_OUT to "دخول وخروج",
    EasingType.SMOOTH to "سلس",
    EasingType.BOUNCE to "ارتداد",
    EasingType.ELASTIC to "مرن",
  )
  loopModeLabels = mapOf(
    LoopMode.NONE to "مرة واحدة",
    LoopMode.LOOP to "تكرار",
    LoopMode.PING_PONG to "ذهاب وعودة",
  )
  presetLabels = mapOf(
    AnimationPreset.MOVE_LEFT to "تحرك لليسار",
    AnimationPreset.MOVE_RIGHT to "تحرك لليمين",
    AnimationPreset.MOVE_UP to "تحرك للأعلى",
    AnimationPreset.MOVE_DOWN to "تحرك للأسفل",
    AnimationPreset.MOVE_IN to "انزلاق للداخل",
    AnimationPreset.MOVE_OUT to "انزلاق للخارج",
    AnimationPreset.BOUNCE to "ارتداد",
    AnimationPreset.SHAKE to "اهتزاز",
    AnimationPreset.FLOATING to "طفو",
    AnimationPreset.ROTATE_CW to "دوران مع العقارب",
    AnimationPreset.ROTATE_CCW to "دوران عكس العقارب",
    AnimationPreset.CONTINUOUS_SPIN to "دوران مستمر",
    AnimationPreset.SWING to "تأرجح",
    AnimationPreset.GROW to "تكبير",
    AnimationPreset.SHRINK to "تصغير",
    AnimationPreset.PULSE to "نبض",
    AnimationPreset.POP_IN to "انبثاق دخول",
    AnimationPreset.POP_OUT to "انبثاق خروج",
    AnimationPreset.ZOOM_IN to "تقريب",
    AnimationPreset.ZOOM_OUT to "تبعيد",
    AnimationPreset.COLOR_TRANSITION to "انتقال اللون",
    AnimationPreset.FADE_BETWEEN_COLORS to "تلاشي بين لونين",
    AnimationPreset.COLOR_CYCLING to "دورة الألوان",
    AnimationPreset.FLASH_HIGHLIGHT to "ومضة إبراز",
    AnimationPreset.FADE_IN to "تلاشي للداخل",
    AnimationPreset.FADE_OUT to "تلاشي للخارج",
  )
  shapeLabels = mapOf(
    ShapeKind.RECTANGLE to "مستطيل",
    ShapeKind.ROUNDED_RECT to "مستطيل دائري",
    ShapeKind.CIRCLE to "دائرة",
    ShapeKind.ELLIPSE to "بيضاوي",
    ShapeKind.TRIANGLE to "مثلث",
    ShapeKind.LINE to "خط",
    ShapeKind.ARROW to "سهم",
    ShapeKind.DOUBLE_ARROW to "سهم مزدوج",
    ShapeKind.PENTAGON to "خماسي",
    ShapeKind.HEXAGON to "سداسي",
    ShapeKind.STAR to "نجمة",
    ShapeKind.DIAMOND to "معين",
    ShapeKind.SPEECH_BUBBLE to "فقاعة كلام",
    ShapeKind.HEART to "قلب",
    ShapeKind.CROSS to "تقاطع",
    ShapeKind.CUSTOM_PATH to "مسار مخصص",
  )
  stickerLabels = mapOf(
    StickerKind.ROCKET to "صاروخ",
    StickerKind.SPARKLE to "بريق",
    StickerKind.CROWN to "تاج",
    StickerKind.TROPHY to "كأس",
    StickerKind.LIGHTNING to "برق",
    StickerKind.SUN to "شمس",
    StickerKind.CLOUD to "سحابة",
    StickerKind.FIRE to "شعلة",
    StickerKind.MUSIC_NOTE to "موسيقى",
    StickerKind.CAMERA to "كاميرا",
    StickerKind.PLAY_BADGE to "تشغيل",
    StickerKind.POINTER to "مؤشر",
    StickerKind.CHECK_BADGE to "معتمد",
    StickerKind.RIBBON to "وسام",
    StickerKind.PLANET to "كوكب",
    StickerKind.BUTTERFLY to "فراشة",
    StickerKind.LEAF to "ورقة",
    StickerKind.GEAR to "ترس",
    StickerKind.TARGET to "هدف",
    StickerKind.FLAG to "علم",
    StickerKind.MEGAPHONE to "إعلان",
    StickerKind.BELL to "جرس",
    StickerKind.CHAT_HEART to "حب",
    StickerKind.EXPLOSION to "انفجار",
  )
  textAlignLabels = mapOf(
    TextAlignOption.LEFT to "يسار",
    TextAlignOption.CENTER to "وسط",
    TextAlignOption.RIGHT to "يمين",
  )
}
