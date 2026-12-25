import { invoke } from "@tauri-apps/api/core";
import { open } from "@tauri-apps/plugin-dialog";
import { openUrl } from "@tauri-apps/plugin-opener";
import type {
  AiCapabilitiesStatus,
  AiModelInfo,
  AppBootstrap,
  BatchActionResult,
  CategoryFolderStatus,
  CategoryTarget,
  ConflictPolicy,
  DiscoveredFolder,
  MediaItem,
  OperationRecord,
  PinnedFolder,
  PublicSettings,
  SettingsPatch,
  SmartBucket,
  TrashEntry,
  UpdateCheckResult,
  VisualSignals,
  VlmTestResult,
} from "./types";

export function isTauriRuntime(): boolean {
  return typeof window !== "undefined" && "__TAURI_INTERNALS__" in window;
}

function encodeUtf8Hex(input: string): string {
  const bytes = new TextEncoder().encode(input);
  let out = "";
  for (let i = 0; i < bytes.length; i++) {
    out += bytes[i].toString(16).padStart(2, "0");
  }
  return out;
}

export function buildMediaUrl(baseUrl: string, token: string, filePath: string): string {
  if (!baseUrl) return filePath;
  return `${baseUrl}/media?token=${token}&p=${encodeUtf8Hex(filePath)}`;
}

export function buildThumbUrl(baseUrl: string, token: string, filePath: string): string {
  if (!baseUrl) return filePath;
  return `${baseUrl}/thumb?token=${token}&p=${encodeUtf8Hex(filePath)}`;
}

export function buildBgUrl(baseUrl: string, token: string, cacheBust: number): string {
  if (!baseUrl) return "";
  return `${baseUrl}/bg?token=${token}&v=${cacheBust}`;
}

export async function pickFolderDialog(title: string): Promise<string | null> {
  if (!isTauriRuntime()) {
    return "D:\\我的媒体库\\壁纸收藏";
  }
  const picked = await open({ directory: true, multiple: false, title });
  return typeof picked === "string" ? picked : null;
}

export async function pickImageDialog(title: string): Promise<string | null> {
  if (!isTauriRuntime()) {
    return null;
  }
  const picked = await open({
    directory: false,
    multiple: false,
    title,
    filters: [{ name: "图片", extensions: ["png", "jpg", "jpeg", "webp", "bmp"] }],
  });
  return typeof picked === "string" ? picked : null;
}

export async function pickFileDialog(
  title: string,
  filterName: string,
  extensions: string[]
): Promise<string | null> {
  if (!isTauriRuntime()) {
    return null;
  }
  const picked = await open({
    directory: false,
    multiple: false,
    title,
    filters: [{ name: filterName, extensions }],
  });
  return typeof picked === "string" ? picked : null;
}

export async function openExternalLink(url: string): Promise<void> {
  if (isTauriRuntime()) {
    await openUrl(url);
  } else {
    window.open(url, "_blank", "noopener,noreferrer");
  }
}

function makePreviewSvg(bg1: string, bg2: string, label: string): string {
  const svg = `<svg xmlns='http://www.w3.org/2000/svg' viewBox='0 0 400 300'><defs><linearGradient id='g' x1='0' y1='0' x2='1' y2='1'><stop offset='0%' stop-color='${bg1}'/><stop offset='100%' stop-color='${bg2}'/></linearGradient></defs><rect width='400' height='300' fill='url(#g)'/><circle cx='280' cy='95' r='36' fill='#FFFFFF' opacity='0.28'/><path d='M0 245 L125 140 L230 215 L315 155 L400 225 L400 300 L0 300 Z' fill='#0F172A' opacity='0.35'/><text x='24' y='272' fill='#FFFFFF' font-family='sans-serif' font-size='20' font-weight='700' opacity='0.9'>${label}</text></svg>`;
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg)}`;
}

const PREVIEW_ITEMS: MediaItem[] = [
  { path: makePreviewSvg("#0284C7", "#38BDF8", "Alpine 4K"), name: "Wallpaper_Alpine_4K.jpg", ext: "jpg", mediaType: "IMAGE", sizeBytes: 4_820_000, modifiedMs: Date.now() - 1000, width: 3840, height: 2160, durationMs: 0, isAnimated: false, hasExifCamera: false, cameraModel: null, bucket: "WALLPAPER", orientation: "LANDSCAPE", resolutionTier: "FOUR_K", visual: { analyzed: true, aiAnalyzed: true, animeScore: 0.15, screenshotScore: 0.1, photoScore: 0.8, tags: ["高饱和色彩", "风景/壁纸感"], hasScenery: true, enginesUsed: ["视觉特征", "MobileNetV2"] } },
  { path: makePreviewSvg("#DB2777", "#F472B6", "Pixiv Art"), name: "pixiv_12948102_p0.png", ext: "png", mediaType: "IMAGE", sizeBytes: 2_310_000, modifiedMs: Date.now() - 2000, width: 2048, height: 2890, durationMs: 0, isAnimated: false, hasExifCamera: false, cameraModel: null, bucket: "ANIME_ART", orientation: "PORTRAIT", resolutionTier: "TWO_K", visual: { analyzed: true, aiAnalyzed: true, animeScore: 0.86, screenshotScore: 0.12, photoScore: 0.2, tags: ["疑似二次元/插画", "AI·二次元插画"], isAnimeStyle: true, enginesUsed: ["视觉特征", "二次元/实拍模型"] } },
  { path: makePreviewSvg("#1D4ED8", "#60A5FA", "Screenshot"), name: "Screenshot_2026_1224.png", ext: "png", mediaType: "IMAGE", sizeBytes: 640_000, modifiedMs: Date.now() - 3000, width: 2560, height: 1440, durationMs: 0, isAnimated: false, hasExifCamera: false, cameraModel: null, bucket: "SCREENSHOT", orientation: "LANDSCAPE", resolutionTier: "TWO_K", visual: { analyzed: true, aiAnalyzed: true, animeScore: 0.1, screenshotScore: 0.88, photoScore: 0.1, tags: ["疑似截图/多文字", "OCR多文字(64字)"], hasHeavyText: true, ocrCharCount: 64, enginesUsed: ["视觉特征", "Windows OCR"] } },
  { path: makePreviewSvg("#D97706", "#FBBF24", "Meme GIF"), name: "cat_shock_meme.gif", ext: "gif", mediaType: "GIF", sizeBytes: 385_000, modifiedMs: Date.now() - 4000, width: 360, height: 360, durationMs: 0, isAnimated: true, hasExifCamera: false, cameraModel: null, bucket: "MEME_STICKER", orientation: "SQUARE", resolutionTier: "LOW", visual: { analyzed: false, animeScore: 0, screenshotScore: 0, photoScore: 0, tags: [] } },
  { path: makePreviewSvg("#059669", "#34D399", "Sony A7M4"), name: "IMG_20261220_1732.jpg", ext: "jpg", mediaType: "IMAGE", sizeBytes: 6_140_000, modifiedMs: Date.now() - 5000, width: 4032, height: 3024, durationMs: 0, isAnimated: false, hasExifCamera: true, cameraModel: "SONY ILCE-7M4", bucket: "REAL_PHOTO", orientation: "LANDSCAPE", resolutionTier: "FOUR_K", visual: { analyzed: true, aiAnalyzed: true, animeScore: 0.1, screenshotScore: 0.08, photoScore: 0.91, tags: ["实拍画风", "人脸×1"], faceCount: 1, enginesUsed: ["视觉特征", "YuNet人脸"] } },
  { path: makePreviewSvg("#1E3A5F", "#0EA5E9", "Anime EP07"), name: "Anime_EP07_1080p_HEVC.mp4", ext: "mp4", mediaType: "VIDEO", sizeBytes: 428_000_000, modifiedMs: Date.now() - 6000, width: 1920, height: 1080, durationMs: 1_452_000, isAnimated: false, hasExifCamera: false, cameraModel: null, bucket: "ANIME_EPISODE", orientation: "LANDSCAPE", resolutionTier: "HD", visual: { analyzed: false, animeScore: 0, screenshotScore: 0, photoScore: 0, tags: [] } },
  { path: makePreviewSvg("#BE123C", "#FB7185", "Short Clip"), name: "douyin_clip_720p.mp4", ext: "mp4", mediaType: "VIDEO", sizeBytes: 16_400_000, modifiedMs: Date.now() - 7000, width: 1080, height: 1920, durationMs: 28_000, isAnimated: false, hasExifCamera: false, cameraModel: null, bucket: "DOWNLOADED_VIDEO", orientation: "PORTRAIT", resolutionTier: "HD", visual: { analyzed: false, animeScore: 0, screenshotScore: 0, photoScore: 0, tags: [] } },
  { path: makePreviewSvg("#0F766E", "#2DD4BF", "Pixiv Illus"), name: "illust_99214_p1.webp", ext: "webp", mediaType: "IMAGE", sizeBytes: 1_520_000, modifiedMs: Date.now() - 8000, width: 1800, height: 2400, durationMs: 0, isAnimated: false, hasExifCamera: false, cameraModel: null, bucket: "ANIME_ART", orientation: "PORTRAIT", resolutionTier: "TWO_K", visual: { analyzed: true, animeScore: 0.81, screenshotScore: 0.1, photoScore: 0.25, tags: ["疑似二次元/插画"] } },
];

const DEMO_MODELS: AiModelInfo[] = [
  { id: "yunet_face", name: "YuNet 离线人脸检测模型", description: "MIT 开源超轻量人脸检测网络（228 KB），辅助精准区分实拍人像与非人像图。", category: "BUILTIN", filename: "face_detection_yunet_2023mar.onnx", sizeMb: 0.23, builtin: true, installed: true, activePath: "models/face_detection_yunet_2023mar.onnx" },
  { id: "mobilenet_v2", name: "MobileNetV2 1000 类图像语义标签", description: "Apache-2.0 通用图像识别网络（13.5 MB），离线识别风景壁纸、动植物、服饰、动漫书籍等语义标签。", category: "BUILTIN", filename: "mobilenetv2-12.onnx", sizeMb: 13.5, builtin: true, installed: true, activePath: "models/mobilenetv2-12.onnx" },
  { id: "anime_real_cls", name: "二次元插画 / 实拍高精度辨别模型（扩展包）", description: "专精二次元动漫插画与真人实拍区分的 MobileNetV3 神经网络（16 MB）。", category: "EXTENSION", filename: "anime_real_mv3.onnx", sizeMb: 16.0, builtin: false, installed: false },
  { id: "anime_rating_cls", name: "疑似敏感度分级辅助模型（扩展包）", description: "本地离线识别常规 / 擦边 / 疑似敏感内容（safe / r15 / r18，16 MB）。", category: "EXTENSION", filename: "anime_rating_mv3.onnx", sizeMb: 16.0, builtin: false, installed: false },
];

export const api = {
  async bootstrap(): Promise<AppBootstrap> {
    if (!isTauriRuntime()) {
      return {
        version: "1.5.0",
        mediaBaseUrl: "",
        mediaToken: "",
        settings: {
          themeMode: "DARK",
          accentHex: "#0EA5E9",
          hasBgImage: false,
          bgExtractedPalette: [],
          bgIsDarkRecommended: true,
          bgScrimAlpha: 0.52,
          bgBlurPx: 12,
          cardOpacity: 0.88,
          conflictPolicy: "AUTO_RENAME",
          discreetMode: false,
          disguisePrivateNames: false,
          fourWayMode: false,
          defaultCategoryRoot: "C:\\Users\\Demo\\Pictures\\Rayline",
          hasCustomDefaultRoot: false,
          aiUseOnnxBuiltin: true,
          aiUseWindowsOcr: true,
          aiUseExtensionModels: true,
          aiHfMirror: false,
          vlmEnabled: false,
          vlmProvider: "OLLAMA",
          vlmBaseUrl: "http://127.0.0.1:11434",
          vlmModel: "qwen2.5vl:7b",
          hasVlmApiKey: false,
          hasPin: false,
          appLockOnLaunch: false,
          protectPrivateCategories: true,
          hasSecurityQuestion: false,
          securityQuestion: "",
          hasRecoveryCode: false,
          legalConsentVersion: 1,
          isPortableMode: false,
          dataDir: "C:\\Users\\Demo\\AppData\\Roaming\\Rayline",
        },
        categories: [
          { id: "cat_photo", name: "照片", disguisedName: "照片", targetPath: "C:\\Users\\Demo\\Pictures\\Rayline\\照片", colorHex: "#10B981", iconKey: "camera", createNoMedia: false, isPrivate: false, sortOrder: 0, hotkey: "1", gestureDirection: null },
          { id: "cat_wall", name: "壁纸", disguisedName: "壁纸", targetPath: "D:\\我的图库\\4K壁纸", colorHex: "#0EA5E9", iconKey: "image", createNoMedia: false, isPrivate: false, sortOrder: 1, hotkey: "2", gestureDirection: "UP" },
          { id: "cat_shot", name: "截图", disguisedName: "截图", targetPath: "C:\\Users\\Demo\\Pictures\\Rayline\\截图", colorHex: "#3B82F6", iconKey: "monitor", createNoMedia: false, isPrivate: false, sortOrder: 2, hotkey: "3", gestureDirection: null },
          { id: "cat_meme", name: "表情包", disguisedName: "表情包", targetPath: "D:\\我的图库\\斗图表情包", colorHex: "#F59E0B", iconKey: "smile", createNoMedia: true, isPrivate: false, sortOrder: 3, hotkey: "4", gestureDirection: null },
          { id: "cat_anime", name: "二次元", disguisedName: "二次元", targetPath: "C:\\Users\\Demo\\Pictures\\Rayline\\二次元", colorHex: "#EC4899", iconKey: "sparkles", createNoMedia: false, isPrivate: false, sortOrder: 4, hotkey: "5", gestureDirection: "RIGHT" },
          { id: "cat_priv", name: "私密收藏", disguisedName: "系统归档", targetPath: "C:\\Users\\Demo\\Pictures\\Rayline\\.PrivateVault", colorHex: "#F43F5E", iconKey: "lock", createNoMedia: true, isPrivate: true, sortOrder: 5, hotkey: "6", gestureDirection: "LEFT" },
        ],
        pinnedFolders: [
          { path: "C:\\Users\\Demo\\Pictures\\微信图片", displayName: "微信图片", includeSubfolders: false, pinnedAtMs: Date.now() },
          { path: "C:\\Users\\Demo\\Pictures\\QQ图片", displayName: "QQ图片", includeSubfolders: false, pinnedAtMs: Date.now() },
        ],
        recentFolders: [
          { path: "C:\\Users\\Demo\\Downloads", displayName: "Downloads", itemCount: 8, lastOpenedMs: Date.now() },
        ],
        systemFolders: [
          { path: "C:\\Users\\Demo\\Downloads", displayName: "下载 (Downloads)", mediaCount: 4826, exists: true },
          { path: "C:\\Users\\Demo\\Pictures", displayName: "图片 (Pictures)", mediaCount: 1240, exists: true },
          { path: "C:\\Users\\Demo\\Videos", displayName: "视频 (Videos)", mediaCount: 186, exists: true },
        ],
        trashCount: 2,
        historyCount: 5,
        aiStatus: {
          visualEngineReady: true,
          windowsOcrAvailable: true,
          builtinFaceReady: true,
          builtinClassifierReady: true,
          animeExtReady: false,
          ratingExtReady: false,
          customOnnxCount: 0,
          vlmEnabled: false,
          vlmModel: "qwen2.5vl:7b",
          modelsDir: "C:\\Users\\Demo\\AppData\\Roaming\\Rayline\\models",
        },
      };
    }
    return invoke<AppBootstrap>("bootstrap_app");
  },

  async scanFolder(path: string, includeSubfolders: boolean): Promise<MediaItem[]> {
    if (!isTauriRuntime()) return PREVIEW_ITEMS;
    return invoke<MediaItem[]>("scan_folder", { path, includeSubfolders });
  },

  async analyzeVisualBatch(paths: string[]): Promise<Record<string, [VisualSignals, SmartBucket]>> {
    if (!isTauriRuntime()) return {};
    return invoke<Record<string, [VisualSignals, SmartBucket]>>("analyze_visual_batch", { paths });
  },

  async analyzeAiBatch(
    paths: string[],
    includeVlm: boolean
  ): Promise<Record<string, [VisualSignals, SmartBucket]>> {
    if (!isTauriRuntime()) return {};
    return invoke<Record<string, [VisualSignals, SmartBucket]>>("analyze_ai_batch", { paths, includeVlm });
  },

  async listAiModels(): Promise<AiModelInfo[]> {
    if (!isTauriRuntime()) return DEMO_MODELS;
    return invoke<AiModelInfo[]>("list_ai_models");
  },

  async getAiStatus(): Promise<AiCapabilitiesStatus> {
    if (!isTauriRuntime()) {
      const b = await this.bootstrap();
      return b.aiStatus;
    }
    return invoke<AiCapabilitiesStatus>("get_ai_status");
  },

  async downloadAiModel(modelId: string, useMirror: boolean): Promise<AiModelInfo> {
    return invoke<AiModelInfo>("download_ai_model", { modelId, useMirror });
  },

  async importCustomOnnxModel(onnxPath: string, labelsPath?: string | null): Promise<AiModelInfo> {
    return invoke<AiModelInfo>("import_custom_onnx_model", { onnxPath, labelsPath: labelsPath ?? null });
  },

  async deleteAiModel(modelId: string): Promise<AiModelInfo[]> {
    return invoke<AiModelInfo[]>("delete_ai_model", { modelId });
  },

  async fetchVlmModels(provider: string, baseUrl: string, apiKey: string): Promise<VlmTestResult> {
    if (!isTauriRuntime()) {
      return { ok: true, message: "演示模式：发现 2 个本机模型", models: ["qwen2.5vl:7b", "minicpm-v:latest"] };
    }
    return invoke<VlmTestResult>("fetch_vlm_models_cmd", { provider, baseUrl, apiKey });
  },

  async inspectCategoryStatuses(): Promise<Record<string, CategoryFolderStatus>> {
    if (!isTauriRuntime()) {
      return {
        cat_photo: { exists: false, mediaCount: 0, hasNoMedia: false, isDefaultPreset: true },
        cat_wall: { exists: true, mediaCount: 342, hasNoMedia: false, isDefaultPreset: false },
        cat_shot: { exists: false, mediaCount: 0, hasNoMedia: false, isDefaultPreset: true },
        cat_meme: { exists: true, mediaCount: 189, hasNoMedia: true, isDefaultPreset: false },
        cat_anime: { exists: true, mediaCount: 0, hasNoMedia: false, isDefaultPreset: true },
        cat_priv: { exists: false, mediaCount: 0, hasNoMedia: true, isDefaultPreset: true },
      };
    }
    return invoke<Record<string, CategoryFolderStatus>>("inspect_category_statuses");
  },

  async countFolderMedia(path: string): Promise<number> {
    if (!isTauriRuntime()) return 0;
    return invoke<number>("count_folder_media", { path });
  },

  async discoverExistingMediaFolders(): Promise<DiscoveredFolder[]> {
    if (!isTauriRuntime()) {
      return [
        { path: "D:\\我的图库\\4K壁纸", name: "4K壁纸", mediaCount: 342, childDirCount: 0, hasNoMedia: false },
        { path: "D:\\我的图库\\Pixiv收藏", name: "Pixiv收藏", mediaCount: 518, childDirCount: 2, hasNoMedia: false },
        { path: "D:\\我的图库\\聊天表情包", name: "聊天表情包", mediaCount: 204, childDirCount: 0, hasNoMedia: true },
      ];
    }
    return invoke<DiscoveredFolder[]>("discover_existing_media_folders_cmd");
  },

  async listChildSubfolders(parentPath: string): Promise<DiscoveredFolder[]> {
    if (!isTauriRuntime()) {
      return [
        { path: `${parentPath}\\风景壁纸`, name: "风景壁纸", mediaCount: 120, childDirCount: 0, hasNoMedia: false },
        { path: `${parentPath}\\二次元立绘`, name: "二次元立绘", mediaCount: 84, childDirCount: 0, hasNoMedia: false },
      ];
    }
    return invoke<DiscoveredFolder[]>("list_child_subfolders_cmd", { parentPath });
  },

  async importFoldersAsCategories(paths: string[]): Promise<[CategoryTarget[], string]> {
    if (!isTauriRuntime()) return [[], `已演示批量导入 ${paths.length} 个目录`];
    return invoke<[CategoryTarget[], string]>("import_folders_as_categories", { paths });
  },

  async promoteFolderToCategory(path: string): Promise<[CategoryTarget[], string]> {
    if (!isTauriRuntime()) return [[], `已将「${path.split(/[\\/]/).pop()}」设为分类目标`];
    return invoke<[CategoryTarget[], string]>("promote_folder_to_category", { path });
  },

  async rebindCategoryFolder(
    categoryId: string,
    newPath: string,
    migrateExistingFiles: boolean
  ): Promise<[CategoryTarget[], string, string | null]> {
    if (!isTauriRuntime()) return [[], "已更换目录", null];
    return invoke<[CategoryTarget[], string, string | null]>("rebind_category_folder", {
      categoryId,
      newPath,
      migrateExistingFiles,
    });
  },

  async cleanEmptyDefaultCategories(ids: string[]): Promise<[CategoryTarget[], string]> {
    if (!isTauriRuntime()) return [[], `已清理 ${ids.length} 个空默认分类`];
    return invoke<[CategoryTarget[], string]>("clean_empty_default_categories", { ids });
  },

  async categorizeFiles(paths: string[], categoryId: string): Promise<BatchActionResult> {
    if (!isTauriRuntime()) {
      return { batchId: "demo_b", succeeded: paths.length, skipped: 0, failed: 0, movedPaths: paths, message: `已演示归类 ${paths.length} 项` };
    }
    return invoke<BatchActionResult>("categorize_files", { paths, categoryId });
  },

  async transferFiles(
    paths: string[],
    destFolder: string,
    copyMode: boolean,
    policyOverride?: ConflictPolicy
  ): Promise<BatchActionResult> {
    if (!isTauriRuntime()) {
      return { batchId: "demo_t", succeeded: paths.length, skipped: 0, failed: 0, movedPaths: copyMode ? [] : paths, message: `已演示转移 ${paths.length} 项` };
    }
    return invoke<BatchActionResult>("transfer_files", { paths, destFolder, copyMode, policyOverride: policyOverride ?? null });
  },

  async trashFiles(paths: string[]): Promise<BatchActionResult> {
    if (!isTauriRuntime()) {
      return { batchId: "demo_tr", succeeded: paths.length, skipped: 0, failed: 0, movedPaths: paths, message: `已移入回收站 ${paths.length} 项` };
    }
    return invoke<BatchActionResult>("trash_files", { paths });
  },

  async undoBatch(batchId: string): Promise<string> {
    if (!isTauriRuntime()) return "已撤销操作";
    return invoke<string>("undo_batch", { batchId });
  },

  async listTrash(): Promise<TrashEntry[]> {
    if (!isTauriRuntime()) return [];
    return invoke<TrashEntry[]>("list_trash");
  },

  async restoreTrashItems(ids: string[]): Promise<string> {
    if (!isTauriRuntime()) return "已还原";
    return invoke<string>("restore_trash_items", { ids });
  },

  async emptyTrash(ids: string[]): Promise<string> {
    if (!isTauriRuntime()) return "已清空";
    return invoke<string>("empty_trash", { ids });
  },

  async listHistory(): Promise<OperationRecord[]> {
    if (!isTauriRuntime()) return [];
    return invoke<OperationRecord[]>("list_history");
  },

  async saveCategory(cat: CategoryTarget): Promise<CategoryTarget[]> {
    if (!isTauriRuntime()) return [cat];
    return invoke<CategoryTarget[]>("save_category", { cat });
  },

  async deleteCategory(id: string): Promise<CategoryTarget[]> {
    if (!isTauriRuntime()) return [];
    return invoke<CategoryTarget[]>("delete_category", { id });
  },

  async pinFolder(path: string, includeSubfolders: boolean): Promise<PinnedFolder[]> {
    if (!isTauriRuntime()) return [{ path, displayName: path.split(/[\\/]/).pop() || path, includeSubfolders, pinnedAtMs: Date.now() }];
    return invoke<PinnedFolder[]>("pin_folder", { path, includeSubfolders });
  },

  async unpinFolder(path: string): Promise<PinnedFolder[]> {
    if (!isTauriRuntime()) return [];
    return invoke<PinnedFolder[]>("unpin_folder", { path });
  },

  async updateSettings(patch: SettingsPatch): Promise<PublicSettings> {
    if (!isTauriRuntime()) {
      const b = await this.bootstrap();
      return { ...b.settings, ...patch };
    }
    return invoke<PublicSettings>("update_settings", { patch });
  },

  async setCustomBackground(sourcePath: string): Promise<PublicSettings> {
    return invoke<PublicSettings>("set_custom_background", { sourcePath });
  },

  async clearCustomBackground(): Promise<PublicSettings> {
    return invoke<PublicSettings>("clear_custom_background");
  },

  async setPin(pin: string): Promise<PublicSettings> {
    return invoke<PublicSettings>("set_pin", { pin });
  },

  async clearPin(): Promise<PublicSettings> {
    return invoke<PublicSettings>("clear_pin");
  },

  async verifyPin(pin: string): Promise<boolean> {
    if (!isTauriRuntime()) return true;
    return invoke<boolean>("verify_pin_cmd", { pin });
  },

  async setSecurityQuestion(question: string, answer: string): Promise<PublicSettings> {
    return invoke<PublicSettings>("set_security_question", { question, answer });
  },

  async generateRecoveryCode(): Promise<[string, PublicSettings]> {
    return invoke<[string, PublicSettings]>("generate_recovery_code_cmd");
  },

  async recoverViaQuestion(answer: string, newPin: string): Promise<PublicSettings> {
    return invoke<PublicSettings>("recover_pin_via_security_question", { answer, newPin });
  },

  async recoverViaCode(code: string, newPin: string): Promise<PublicSettings> {
    return invoke<PublicSettings>("recover_pin_via_recovery_code", { code, newPin });
  },

  async acceptLegalConsent(version: number): Promise<PublicSettings> {
    if (!isTauriRuntime()) {
      const b = await this.bootstrap();
      return { ...b.settings, legalConsentVersion: version };
    }
    return invoke<PublicSettings>("accept_legal_consent", { version });
  },

  async revealFile(path: string): Promise<void> {
    if (!isTauriRuntime()) return;
    return invoke<void>("reveal_file", { path });
  },

  async checkForUpdates(): Promise<UpdateCheckResult> {
    if (!isTauriRuntime()) {
      return { status: "UP_TO_DATE", currentVersion: "1.5.0", latestTag: "v1.5.0" };
    }
    return invoke<UpdateCheckResult>("check_for_updates");
  },
};
