export type MediaType = "IMAGE" | "GIF" | "VIDEO";

export type SmartBucket =
  | "REAL_PHOTO"
  | "SCREENSHOT"
  | "WALLPAPER"
  | "MEME_STICKER"
  | "ANIME_ART"
  | "RECORDED_VIDEO"
  | "ANIME_EPISODE"
  | "DOWNLOADED_VIDEO"
  | "OTHER_DOWNLOAD";

export type Orientation = "PORTRAIT" | "LANDSCAPE" | "SQUARE" | "UNKNOWN";
export type ResolutionTier = "LOW" | "HD" | "TWO_K" | "FOUR_K" | "UNKNOWN";
export type ConflictPolicy = "AUTO_RENAME" | "SKIP" | "OVERWRITE";
export type OperationAction = "MOVE" | "COPY" | "TRASH";

export interface VisualSignals {
  analyzed: boolean;
  animeScore: number;
  screenshotScore: number;
  photoScore: number;
  tags: string[];
  aiAnalyzed?: boolean;
  faceCount?: number;
  ocrCharCount?: number;
  ocrSnippet?: string;
  isAnimeStyle?: boolean;
  hasHeavyText?: boolean;
  hasScenery?: boolean;
  hasSensitiveHint?: boolean;
  aiLabels?: string[];
  vlmSuggestedCategory?: string | null;
  vlmSummary?: string | null;
  enginesUsed?: string[];
}

export interface MediaItem {
  path: string;
  name: string;
  ext: string;
  mediaType: MediaType;
  sizeBytes: number;
  modifiedMs: number;
  width: number;
  height: number;
  durationMs: number;
  isAnimated: boolean;
  hasExifCamera: boolean;
  cameraModel?: string | null;
  bucket: SmartBucket;
  orientation: Orientation;
  resolutionTier: ResolutionTier;
  visual: VisualSignals;
}

export interface CategoryTarget {
  id: string;
  name: string;
  disguisedName: string;
  targetPath: string;
  colorHex: string;
  iconKey: string;
  createNoMedia: boolean;
  isPrivate: boolean;
  sortOrder: number;
  hotkey?: string | null;
  gestureDirection?: string | null;
}

export interface CategoryFolderStatus {
  exists: boolean;
  mediaCount: number;
  hasNoMedia: boolean;
  isDefaultPreset: boolean;
}

export interface DiscoveredFolder {
  path: string;
  name: string;
  mediaCount: number;
  childDirCount: number;
  hasNoMedia: boolean;
}

export interface PinnedFolder {
  path: string;
  displayName: string;
  includeSubfolders: boolean;
  pinnedAtMs: number;
}

export interface RecentFolder {
  path: string;
  displayName: string;
  itemCount: number;
  lastOpenedMs: number;
}

export interface FolderSummary {
  path: string;
  displayName: string;
  mediaCount: number;
  exists: boolean;
}

export interface TrashEntry {
  id: string;
  originalPath: string;
  trashPath: string;
  fileName: string;
  sizeBytes: number;
  trashedAtMs: number;
  mediaType: MediaType;
}

export interface OperationRecord {
  id: string;
  batchId: string;
  action: OperationAction;
  sourcePath: string;
  destPath: string;
  label: string;
  timestampMs: number;
  undone: boolean;
}

export interface AiModelInfo {
  id: string;
  name: string;
  description: string;
  category: "BUILTIN" | "EXTENSION" | "CUSTOM" | string;
  filename: string;
  sizeMb: number;
  builtin: boolean;
  installed: boolean;
  activePath?: string | null;
  downloadUrlHf?: string | null;
  downloadUrlMirror?: string | null;
  sha256?: string | null;
}

export interface AiCapabilitiesStatus {
  visualEngineReady: boolean;
  windowsOcrAvailable: boolean;
  builtinFaceReady: boolean;
  builtinClassifierReady: boolean;
  animeExtReady: boolean;
  ratingExtReady: boolean;
  customOnnxCount: number;
  vlmEnabled: boolean;
  vlmModel: string;
  modelsDir: string;
}

export interface VlmTestResult {
  ok: boolean;
  message: string;
  models: string[];
}

export interface PublicSettings {
  themeMode: "DARK" | "LIGHT" | "SYSTEM" | "AUTO_BG" | string;
  accentHex: string;
  hasBgImage: boolean;
  bgExtractedPalette: string[];
  bgIsDarkRecommended: boolean;
  bgScrimAlpha: number;
  bgBlurPx: number;
  cardOpacity: number;
  conflictPolicy: ConflictPolicy;
  discreetMode: boolean;
  disguisePrivateNames: boolean;
  fourWayMode: boolean;
  defaultCategoryRoot: string;
  hasCustomDefaultRoot: boolean;
  aiUseOnnxBuiltin: boolean;
  aiUseWindowsOcr: boolean;
  aiUseExtensionModels: boolean;
  aiHfMirror: boolean;
  vlmEnabled: boolean;
  vlmProvider: "OLLAMA" | "OPENAI_COMPAT" | string;
  vlmBaseUrl: string;
  vlmModel: string;
  hasVlmApiKey: boolean;
  hasPin: boolean;
  appLockOnLaunch: boolean;
  protectPrivateCategories: boolean;
  hasSecurityQuestion: boolean;
  securityQuestion: string;
  hasRecoveryCode: boolean;
  legalConsentVersion: number;
  isPortableMode: boolean;
  dataDir: string;
}

export type SettingsPatch = Partial<PublicSettings> & {
  vlmApiKey?: string;
};

export interface AppBootstrap {
  version: string;
  mediaBaseUrl: string;
  mediaToken: string;
  settings: PublicSettings;
  categories: CategoryTarget[];
  pinnedFolders: PinnedFolder[];
  recentFolders: RecentFolder[];
  systemFolders: FolderSummary[];
  trashCount: number;
  historyCount: number;
  aiStatus: AiCapabilitiesStatus;
}

export interface BatchActionResult {
  batchId: string;
  succeeded: number;
  skipped: number;
  failed: number;
  movedPaths: string[];
  message: string;
}

export interface UpdateCheckResult {
  status: "UPDATE_AVAILABLE" | "UP_TO_DATE" | "ERROR" | string;
  currentVersion: string;
  latestTag?: string | null;
  title?: string | null;
  releaseNotes?: string | null;
  releasePageUrl?: string | null;
  windowsInstallerUrl?: string | null;
  windowsInstallerName?: string | null;
  windowsPortableUrl?: string | null;
  windowsPortableName?: string | null;
  errorMessage?: string | null;
}

export type AiFeatureFilter =
  | "ALL"
  | "HAS_FACE"
  | "HEAVY_TEXT"
  | "ANIME_STYLE"
  | "SCENERY"
  | "SENSITIVE_HINT"
  | "VISUAL_ANIME"
  | "VISUAL_SCREENSHOT"
  | "ANALYZED_ONLY";

export interface FilterState {
  bucket: SmartBucket | "ALL";
  mediaType: MediaType | "ALL";
  orientation: Orientation | "ALL";
  resolution: ResolutionTier | "ALL";
  duration: "ALL" | "SHORT" | "MEDIUM" | "ANIME_EP" | "LONG";
  exifOnly: boolean;
  aiFilter: AiFeatureFilter;
  searchQuery: string;
  sortBy: "DATE_DESC" | "DATE_ASC" | "SIZE_DESC" | "NAME_ASC";
}

export const DEFAULT_FILTER: FilterState = {
  bucket: "ALL",
  mediaType: "ALL",
  orientation: "ALL",
  resolution: "ALL",
  duration: "ALL",
  exifOnly: false,
  aiFilter: "ALL",
  searchQuery: "",
  sortBy: "DATE_DESC",
};

export const BUCKET_META: Record<SmartBucket, { label: string; color: string }> = {
  REAL_PHOTO: { label: "实拍照片", color: "#10B981" },
  SCREENSHOT: { label: "屏幕截图", color: "#3B82F6" },
  WALLPAPER: { label: "高清壁纸", color: "#0EA5E9" },
  MEME_STICKER: { label: "表情包动图", color: "#F59E0B" },
  ANIME_ART: { label: "二次元插画", color: "#EC4899" },
  RECORDED_VIDEO: { label: "拍摄视频", color: "#14B8A6" },
  ANIME_EPISODE: { label: "动漫长剧集", color: "#6366F1" },
  DOWNLOADED_VIDEO: { label: "下载短视频", color: "#0284C7" },
  OTHER_DOWNLOAD: { label: "其他下载图", color: "#64748B" },
};

export const ACCENT_PRESETS = [
  { name: "天光蓝", hex: "#0EA5E9" },
  { name: "翠微青", hex: "#10B981" },
  { name: "琥珀金", hex: "#F59E0B" },
  { name: "珊瑚红", hex: "#F43F5E" },
  { name: "湖水青", hex: "#14B8A6" },
  { name: "群青蓝", hex: "#2563EB" },
  { name: "枫叶橘", hex: "#EA580C" },
  { name: "岩墨灰", hex: "#475569" },
];

export const REPO_URL = "https://github.com/UID000000001/Rayline";
export const AUTHOR_URL = "https://github.com/UID000000001";
export const RELEASES_URL = "https://github.com/UID000000001/Rayline/releases";
export const ISSUES_URL = "https://github.com/UID000000001/Rayline/issues";
export const CURRENT_CONSENT_VERSION = 1;

export const LEGAL_TEXTS = {
  summary: `欢迎使用 折光归序（Rayline）电脑版！在开始使用前，请务必阅读《用户服务协议》《隐私政策》及《重要免责声明》核心要点：

1. 纯本地离线：目录扫描、视觉特征分析、内置 ONNX 模型推理、Windows 原生 OCR 及文件移动/复制均在您的电脑本地完成，绝不上传任何图片、视频或目录路径；仅在您主动点击「检查更新」「下载可选模型包」或手动配置外部视觉大模型地址时发起网络请求。
2. 文件操作风险：移动、复制、换绑迁移、移入回收站及清空删除直接作用于电脑磁盘，整理重要资料前请先做好备份。
3. 隐私边界说明：一键模糊遮罩、分类伪装与 4 位密码锁仅用于日常防误看，不对原文件进行磁盘级加密。
4. 内容合法责任：本软件为中立的本地整理工具，您应确保本地文件来源合法合规。`,
  agreement: `折光归序（Rayline）电脑版用户服务协议
生效日期：2026 年 12 月

一、协议接受与适用范围
本协议是您与开源项目「折光归序（Rayline）」开发者之间关于下载、安装及使用本桌面应用程序所订立的协议。您点击同意或实际使用本软件即视为接受本协议、《隐私政策》与《重要免责声明》。

二、软件性质与服务内容
本软件为免费开源的离线本地图片与视频分类整理工具，按「现状（AS-IS）」提供，核心包含本地目录扫描、智能预筛、视觉特征分析、本地 ONNX / Windows OCR / 可选本机大模型辅助识别、极速精分、已有文件夹绑定与迁移、跨目录移动/复制、回收站暂存与外观主题自定义。

三、用户合规承诺
1. 用户承诺仅使用本软件整理自身合法拥有或获授权的本地文件。
2. 严禁利用本软件存储、处理或传播任何违法违规或侵害第三方合法权益的内容。开发者不接触亦不对任何用户本地文件内容承担责任。

四、开源与非官方修改
本软件源码公开托管于 ${REPO_URL}。任何第三方自行二次编译、修改或分发的版本，其安全性与合法性由分发方自行负责。`,
  privacy: `折光归序（Rayline）电脑版隐私政策
生效日期：2026 年 12 月

折光归序（Rayline）坚持「本地优先、零数据收集」原则：
1. 不收集任何数据：不设远程服务器，无账号注册，绝不上传您的图片、视频、文件名、EXIF 或使用日志。
2. 离线视觉特征与 AI 推理：视觉特征分析、内置 ONNX 模型（YuNet 人脸、MobileNetV2 图像标签）、可选下载的扩展 ONNX 模型与 Windows 原生 OCR 全部在您本机 CPU 中完成，分析缓存与模型仅保存在本地应用数据目录（便携模式下保存在程序旁 rayline-data 目录），可随时手动删除。
3. 本机视觉大模型接口：如您主动启用 Ollama / LM Studio 接口，图片缩略图仅发送至您手动填写的服务地址（默认 127.0.0.1 本机地址）。
4. 密码与恢复信息：4 位隐私密码、密保答案与 12 位备用恢复码均采用本地随机盐值 SHA-256 单向哈希保存，不存明文。
5. 网络请求边界：仅在您主动点击「检查更新」或「下载可选扩展模型包」时连接 GitHub / HuggingFace（或所选镜像源）。`,
  disclaimer: `折光归序（Rayline）电脑版重要免责声明
生效日期：2026 年 12 月

1. 文件操作免责：本软件直接对本地硬盘执行移动、复制、重命名、分类迁移、回收站转移及永久删除操作。尽管内置了同名自动重命名、保留原始修改时间、独立回收站（.Rayline_Trash）与整批撤销等保护，仍受磁盘故障、权限异常、第三方占用、意外断电或误操作影响。请在整理重要资料前自行备份；在法律允许最大范围内，开发者不对任何数据丢失或间接损失承担赔偿责任。
2. 智能分桶、视觉特征与 AI 识别免责：9 类智能分桶、视觉特征分析、ONNX 神经网络、OCR 及本机大模型推理结果均仅作辅助参考，存在误判可能，所有移动与删除操作请由用户自行核对确认。
3. 隐私边界免责：模糊遮罩、伪装名称与 4 位应用锁仅用于降低日常视觉暴露风险，不对原始文件进行磁盘级加密，请勿用于存放高度机密资料。`,
};

export function formatBytes(bytes: number): string {
  if (bytes < 1024) return `${bytes} B`;
  const kb = bytes / 1024;
  if (kb < 1024) return `${kb.toFixed(1)} KB`;
  const mb = kb / 1024;
  if (mb < 1024) return `${mb.toFixed(1)} MB`;
  return `${(mb / 1024).toFixed(2)} GB`;
}

export function formatDuration(ms: number): string {
  if (!ms || ms <= 0) return "";
  const totalSec = Math.floor(ms / 1000);
  const h = Math.floor(totalSec / 3600);
  const m = Math.floor((totalSec % 3600) / 60);
  const s = totalSec % 60;
  if (h > 0) {
    return `${h}:${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
  }
  return `${String(m).padStart(2, "0")}:${String(s).padStart(2, "0")}`;
}

export function normalizePathClient(path: string): string {
  return path.trim().replace(/[\\/]+$/, "").replace(/\\/g, "/").toLowerCase();
}

export function filterAndSortItems(items: MediaItem[], filter: FilterState): MediaItem[] {
  let regex: RegExp | null = null;
  let terms: string[] = [];
  const raw = filter.searchQuery.trim();
  if (raw.length > 0) {
    if (raw.startsWith("/") && raw.endsWith("/") && raw.length > 2) {
      try {
        regex = new RegExp(raw.slice(1, -1), "i");
      } catch {
        terms = [raw.toLowerCase()];
      }
    } else if (raw.includes("|")) {
      try {
        regex = new RegExp(raw, "i");
      } catch {
        terms = raw.toLowerCase().split(/\s+/).filter(Boolean);
      }
    } else {
      terms = raw.toLowerCase().split(/\s+/).filter(Boolean);
    }
  }

  const filtered = items.filter((item) => {
    if (filter.bucket !== "ALL" && item.bucket !== filter.bucket) return false;
    if (filter.mediaType !== "ALL" && item.mediaType !== filter.mediaType) return false;
    if (filter.orientation !== "ALL" && item.orientation !== filter.orientation) return false;
    if (filter.resolution !== "ALL" && item.resolutionTier !== filter.resolution) return false;
    if (filter.exifOnly && !item.hasExifCamera) return false;
    if (filter.aiFilter !== "ALL") {
      const v = item.visual;
      switch (filter.aiFilter) {
        case "HAS_FACE":
          if (!(v.faceCount && v.faceCount > 0)) return false;
          break;
        case "HEAVY_TEXT":
          if (!v.hasHeavyText) return false;
          break;
        case "ANIME_STYLE":
          if (!(v.isAnimeStyle || v.animeScore >= 0.6)) return false;
          break;
        case "SCENERY":
          if (!v.hasScenery) return false;
          break;
        case "SENSITIVE_HINT":
          if (!v.hasSensitiveHint) return false;
          break;
        case "VISUAL_ANIME":
          if (!(v.analyzed && v.animeScore >= 0.6)) return false;
          break;
        case "VISUAL_SCREENSHOT":
          if (!(v.analyzed && v.screenshotScore >= 0.62)) return false;
          break;
        case "ANALYZED_ONLY":
          if (!(v.analyzed || v.aiAnalyzed)) return false;
          break;
      }
    }
    if (filter.duration !== "ALL") {
      if (item.mediaType !== "VIDEO") return false;
      const sec = item.durationMs / 1000;
      if (filter.duration === "SHORT" && !(sec > 0 && sec <= 60)) return false;
      if (filter.duration === "MEDIUM" && !(sec > 60 && sec < 900)) return false;
      if (filter.duration === "ANIME_EP" && !(sec >= 900 && sec <= 2400)) return false;
      if (filter.duration === "LONG" && !(sec > 2400)) return false;
    }
    if (regex || terms.length > 0) {
      const hay = [
        item.name,
        item.cameraModel ?? "",
        item.visual.tags.join(" "),
        (item.visual.aiLabels ?? []).join(" "),
        item.visual.ocrSnippet ?? "",
        item.visual.vlmSummary ?? "",
        item.visual.vlmSuggestedCategory ?? "",
      ].join(" ");
      if (regex) {
        if (!regex.test(hay)) return false;
      } else {
        const lower = hay.toLowerCase();
        if (!terms.every((t) => lower.includes(t))) return false;
      }
    }
    return true;
  });

  return [...filtered].sort((a, b) => {
    switch (filter.sortBy) {
      case "DATE_ASC":
        return a.modifiedMs - b.modifiedMs;
      case "SIZE_DESC":
        return b.sizeBytes - a.sizeBytes;
      case "NAME_ASC":
        return a.name.localeCompare(b.name, "zh-CN");
      case "DATE_DESC":
      default:
        return b.modifiedMs - a.modifiedMs;
    }
  });
}
