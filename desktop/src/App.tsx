import React, { useEffect, useMemo, useState } from "react";
import {
  Check,
  CheckSquare,
  Cpu,
  Eye,
  EyeOff,
  Film,
  FolderInput,
  FolderOpen,
  FolderPlus,
  History,
  Home,
  Info,
  Layers,
  Moon,
  Palette,
  Pin,
  PinOff,
  Play,
  RefreshCw,
  RotateCcw,
  Search,
  Shield,
  Sparkles,
  Sun,
  Trash2,
} from "lucide-react";
import {
  api,
  buildBgUrl,
  buildThumbUrl,
  pickFolderDialog,
} from "./api";
import {
  BatchImportFoldersModal,
  CategoryEditorModal,
  CrossFolderModal,
  LegalConsentModal,
  PinLockOverlay,
  RebindMigrationModal,
} from "./components/Modals";
import { RaylineLogo } from "./components/RaylineLogo";
import {
  AboutView,
  AiEngineView,
  AppearanceView,
  CategoriesView,
  HistoryView,
  PrivacyView,
  TrashView,
} from "./components/SideViews";
import { TriageView } from "./components/TriageView";
import {
  BUCKET_META,
  CURRENT_CONSENT_VERSION,
  DEFAULT_FILTER,
  filterAndSortItems,
  formatBytes,
  formatDuration,
  normalizePathClient,
  type AiFeatureFilter,
  type AiModelInfo,
  type AppBootstrap,
  type CategoryFolderStatus,
  type CategoryTarget,
  type ConflictPolicy,
  type DiscoveredFolder,
  type FilterState,
  type MediaItem,
  type OperationRecord,
  type SettingsPatch,
  type SmartBucket,
  type TrashEntry,
  type UpdateCheckResult,
} from "./types";

type ActiveTab =
  | "HOME"
  | "WORKSPACE"
  | "CATEGORIES"
  | "AI"
  | "TRASH"
  | "HISTORY"
  | "APPEARANCE"
  | "PRIVACY"
  | "ABOUT";

export const App: React.FC = () => {
  const [boot, setBoot] = useState<AppBootstrap | null>(null);
  const [activeTab, setActiveTab] = useState<ActiveTab>("HOME");
  const [locked, setLocked] = useState(false);

  // Workspace state
  const [currentFolder, setCurrentFolder] = useState<string>("");
  const [includeSubfolders, setIncludeSubfolders] = useState(false);
  const [items, setItems] = useState<MediaItem[]>([]);
  const [scanning, setScanning] = useState(false);
  const [analyzingVisual, setAnalyzingVisual] = useState(false);
  const [analyzingAi, setAnalyzingAi] = useState(false);
  const [filter, setFilter] = useState<FilterState>(DEFAULT_FILTER);
  const [selectedPaths, setSelectedPaths] = useState<Set<string>>(new Set());
  const [lastClickedIdx, setLastClickedIdx] = useState<number | null>(null);
  const [gridCols, setGridCols] = useState(5);

  // Overlays & modals
  const [triageIndex, setTriageIndex] = useState<number | null>(null);
  const [crossFolderPaths, setCrossFolderPaths] = useState<string[] | null>(null);
  const [editingCategory, setEditingCategory] = useState<{ open: boolean; cat: CategoryTarget | null }>({
    open: false,
    cat: null,
  });
  const [batchImportModal, setBatchImportModal] = useState<{
    title: string;
    subtitle: string;
    candidates: DiscoveredFolder[];
  } | null>(null);
  const [rebindModal, setRebindModal] = useState<{
    cat: CategoryTarget;
    newPath: string;
    fileCount: number;
  } | null>(null);

  // Secondary view states
  const [categoryStatuses, setCategoryStatuses] = useState<Record<string, CategoryFolderStatus>>({});
  const [aiModels, setAiModels] = useState<AiModelInfo[]>([]);
  const [trashEntries, setTrashEntries] = useState<TrashEntry[]>([]);
  const [historyRecords, setHistoryRecords] = useState<OperationRecord[]>([]);
  const [checkingUpdate, setCheckingUpdate] = useState(false);
  const [updateResult, setUpdateResult] = useState<UpdateCheckResult | null>(null);
  const [bgVersion, setBgVersion] = useState(1);

  // Toast with optional batch undo
  const [toast, setToast] = useState<{ text: string; batchId?: string } | null>(null);
  const [lastBatchId, setLastBatchId] = useState<string | null>(null);

  const showToast = (text: string, batchId?: string) => {
    setToast({ text, batchId });
    if (batchId) setLastBatchId(batchId);
  };

  useEffect(() => {
    if (!toast) return;
    const timer = setTimeout(() => setToast(null), 4800);
    return () => clearTimeout(timer);
  }, [toast]);

  const refreshCategoryStatuses = async () => {
    try {
      setCategoryStatuses(await api.inspectCategoryStatuses());
    } catch {
      // Non-fatal
    }
  };

  const refreshAiData = async () => {
    try {
      const [status, models] = await Promise.all([api.getAiStatus(), api.listAiModels()]);
      setAiModels(models);
      setBoot((prev) => (prev ? { ...prev, aiStatus: status } : prev));
    } catch {
      // Non-fatal
    }
  };

  const reloadBootstrap = async (initial = false) => {
    const data = await api.bootstrap();
    setBoot(data);
    if (initial && data.settings.hasPin && data.settings.appLockOnLaunch) {
      setLocked(true);
    }
    void refreshCategoryStatuses();
  };

  useEffect(() => {
    void reloadBootstrap(true);
    void refreshAiData();
  }, []);

  // Apply dynamic theme CSS variables (Dark / Light / System / Auto-BG + Monet Accent)
  const settings = boot?.settings;
  const resolvedDark = useMemo(() => {
    if (!settings) return true;
    if (settings.themeMode === "LIGHT") return false;
    if (settings.themeMode === "DARK") return true;
    if (settings.themeMode === "AUTO_BG" && settings.hasBgImage) {
      return settings.bgIsDarkRecommended;
    }
    return window.matchMedia?.("(prefers-color-scheme: dark)").matches ?? true;
  }, [settings]);

  useEffect(() => {
    if (!settings) return;
    const root = document.documentElement;
    root.setAttribute("data-theme", resolvedDark ? "dark" : "light");
    root.style.setProperty("--accent", settings.accentHex);
    root.style.setProperty("--accent-soft", `${settings.accentHex}29`);
    if (settings.hasBgImage) {
      const a = settings.cardOpacity;
      root.style.setProperty(
        "--surface",
        resolvedDark ? `rgba(18, 24, 38, ${a})` : `rgba(255, 255, 255, ${a})`
      );
      root.style.setProperty(
        "--surface-2",
        resolvedDark ? `rgba(26, 35, 54, ${Math.min(0.96, a + 0.04)})` : `rgba(241, 245, 249, ${Math.min(0.96, a + 0.04)})`
      );
    } else {
      root.style.removeProperty("--surface");
      root.style.removeProperty("--surface-2");
    }
  }, [settings, resolvedDark]);

  // Global desktop shortcuts when in Workspace Grid (Boss Key B, Ctrl+A Select/Deselect, Ctrl+Z Undo)
  const filteredItems = useMemo(() => filterAndSortItems(items, filter), [items, filter]);

  const boundCategoryPaths = useMemo(
    () => new Set((boot?.categories ?? []).map((c) => normalizePathClient(c.targetPath))),
    [boot?.categories]
  );

  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (triageIndex !== null || locked || crossFolderPaths || editingCategory.open || batchImportModal || rebindModal) return;
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return;

      if (e.key.toLowerCase() === "b" && !e.ctrlKey && !e.metaKey && settings) {
        e.preventDefault();
        void handleUpdateSettings({ discreetMode: !settings.discreetMode });
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "a" && activeTab === "WORKSPACE") {
        e.preventDefault();
        toggleSelectAll();
      } else if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "z" && lastBatchId) {
        e.preventDefault();
        void handleUndoBatch(lastBatchId);
      } else if (e.key === "Delete" && activeTab === "WORKSPACE" && selectedPaths.size > 0) {
        e.preventDefault();
        void handleTrash(Array.from(selectedPaths));
      }
    };
    window.addEventListener("keydown", onKeyDown);
    return () => window.removeEventListener("keydown", onKeyDown);
  }, [triageIndex, locked, crossFolderPaths, editingCategory.open, batchImportModal, rebindModal, settings, activeTab, filteredItems, selectedPaths, lastBatchId]);

  const openFolder = async (folderPath: string, sub = includeSubfolders) => {
    setCurrentFolder(folderPath);
    setIncludeSubfolders(sub);
    setActiveTab("WORKSPACE");
    setFilter(DEFAULT_FILTER);
    setSelectedPaths(new Set());
    setScanning(true);
    try {
      const scanned = await api.scanFolder(folderPath, sub);
      setItems(scanned);
      await reloadBootstrap(false);
    } catch (err) {
      showToast(`扫描失败：${String(err)}`);
    } finally {
      setScanning(false);
    }
  };

  const browseAndOpenFolder = async (alsoPin = false) => {
    const picked = await pickFolderDialog("选择包含混杂图片和视频的本地文件夹");
    if (!picked) return;
    if (alsoPin) {
      await api.pinFolder(picked, includeSubfolders);
    }
    await openFolder(picked, includeSubfolders);
  };

  const handleUpdateSettings = async (patch: SettingsPatch) => {
    const updated = await api.updateSettings(patch);
    setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
  };

  const handleVisualAnalyze = async () => {
    const targets = filteredItems.filter((i) => i.mediaType !== "VIDEO" && !i.visual.analyzed).map((i) => i.path);
    if (targets.length === 0) {
      showToast("当前列表图片均已完成离线视觉特征分析");
      return;
    }
    setAnalyzingVisual(true);
    try {
      const map = await api.analyzeVisualBatch(targets.slice(0, 200));
      const count = Object.keys(map).length;
      setItems((prev) =>
        prev.map((item) => {
          const hit = map[item.path];
          if (!hit) return item;
          return { ...item, visual: hit[0], bucket: hit[1] };
        })
      );
      showToast(`离线视觉特征分析完成：更新 ${count} 张图片特征与智能分桶`);
    } catch (err) {
      showToast(`视觉分析失败：${String(err)}`);
    } finally {
      setAnalyzingVisual(false);
    }
  };

  const handleAiAnalyze = async () => {
    const targets = filteredItems.filter((i) => i.mediaType !== "VIDEO" && !i.visual.aiAnalyzed).map((i) => i.path);
    if (targets.length === 0) {
      showToast("当前列表图片均已完成本地 AI 模型识别");
      return;
    }
    setAnalyzingAi(true);
    try {
      const useVlm = Boolean(settings?.vlmEnabled);
      const batchSize = useVlm ? 40 : 120;
      const map = await api.analyzeAiBatch(targets.slice(0, batchSize), useVlm);
      const entries = Object.values(map);
      const enginesSet = new Set<string>();
      for (const [sig] of entries) {
        for (const e of sig.enginesUsed ?? []) enginesSet.add(e);
      }
      setItems((prev) =>
        prev.map((item) => {
          const hit = map[item.path];
          if (!hit) return item;
          return { ...item, visual: hit[0], bucket: hit[1] };
        })
      );
      const engStr = enginesSet.size > 0 ? `（${Array.from(enginesSet).join(" + ")}）` : "";
      showToast(`本地 AI 识别完成：更新 ${entries.length} 张图片${engStr}`);
    } catch (err) {
      showToast(`本地 AI 识别失败：${String(err)}`);
    } finally {
      setAnalyzingAi(false);
    }
  };

  const handlePromoteFolder = async (folderPath: string) => {
    try {
      const [, msg] = await api.promoteFolderToCategory(folderPath);
      await reloadBootstrap(false);
      showToast(msg);
    } catch (err) {
      showToast(`设为分类目标失败：${String(err)}`);
    }
  };

  const handleQuickRebind = async (cat: CategoryTarget) => {
    const picked = await pickFolderDialog(`为分类「${cat.name}」选择已有目标文件夹`);
    if (!picked) return;
    if (normalizePathClient(picked) === normalizePathClient(cat.targetPath)) {
      showToast("所选目录与当前目录相同");
      return;
    }
    const oldCount = await api.countFolderMedia(cat.targetPath);
    if (oldCount > 0) {
      setRebindModal({ cat, newPath: picked, fileCount: oldCount });
    } else {
      const [, msg] = await api.rebindCategoryFolder(cat.id, picked, false);
      await reloadBootstrap(false);
      showToast(msg);
    }
  };

  const handleDiscoverExistingFolders = async () => {
    try {
      const found = await api.discoverExistingMediaFolders();
      if (found.length === 0) {
        showToast("未在常见目录发现包含媒体的已有文件夹，可直接使用「批量导入子目录」");
        return;
      }
      setBatchImportModal({
        title: "导入电脑上已有的媒体文件夹",
        subtitle: `已自动发现 ${found.length} 个包含图片或视频的文件夹，勾选即可一键设为分类目标并自动分配快捷键`,
        candidates: found,
      });
    } catch (err) {
      showToast(`扫描已有目录失败：${String(err)}`);
    }
  };

  const handleImportSubfolders = async () => {
    const parent = await pickFolderDialog("选择存放多个已分类子文件夹的总目录");
    if (!parent) return;
    try {
      const children = await api.listChildSubfolders(parent);
      if (children.length === 0) {
        showToast("该目录下没有子文件夹");
        return;
      }
      setBatchImportModal({
        title: `批量导入子目录（${parent.split(/[\\/]/).pop() || parent}）`,
        subtitle: `发现 ${children.length} 个一级子文件夹，勾选要设为分类目标的文件夹`,
        candidates: children,
      });
    } catch (err) {
      showToast(`读取子目录失败：${String(err)}`);
    }
  };

  const handleCleanEmptyDefaults = async (ids: string[]) => {
    if (ids.length === 0) return;
    const [, msg] = await api.cleanEmptyDefaultCategories(ids);
    await reloadBootstrap(false);
    showToast(msg);
  };

  const handlePickDefaultRoot = async () => {
    const picked = await pickFolderDialog("选择新建分类的默认总目录");
    if (!picked) return;
    await handleUpdateSettings({ defaultCategoryRoot: picked });
    showToast(`已更新新建分类默认总目录为：${picked}`);
  };

  const handleResetDefaultRoot = async () => {
    await handleUpdateSettings({ defaultCategoryRoot: "" });
    await reloadBootstrap(false);
    showToast("已恢复系统默认分类总目录");
  };

  const removePathsFromWorkspace = (moved: string[]) => {
    if (moved.length === 0) return;
    const set = new Set(moved);
    setItems((prev) => prev.filter((i) => !set.has(i.path)));
    setSelectedPaths((prev) => {
      const next = new Set(prev);
      moved.forEach((p) => next.delete(p));
      return next;
    });
  };

  const handleCategorize = async (paths: string[], categoryId: string) => {
    if (paths.length === 0) return;
    const res = await api.categorizeFiles(paths, categoryId);
    removePathsFromWorkspace(res.movedPaths);
    showToast(res.message, res.succeeded > 0 ? res.batchId : undefined);
    await reloadBootstrap(false);
  };

  const handleCrossTransfer = async (
    paths: string[],
    destFolder: string,
    copyMode: boolean,
    policy: ConflictPolicy
  ) => {
    setCrossFolderPaths(null);
    const res = await api.transferFiles(paths, destFolder, copyMode, policy);
    if (!copyMode) removePathsFromWorkspace(res.movedPaths);
    showToast(res.message, res.succeeded > 0 ? res.batchId : undefined);
    await reloadBootstrap(false);
  };

  const handleTrash = async (paths: string[]) => {
    if (paths.length === 0) return;
    const res = await api.trashFiles(paths);
    removePathsFromWorkspace(res.movedPaths);
    showToast(res.message, res.succeeded > 0 ? res.batchId : undefined);
    await reloadBootstrap(false);
  };

  const handleUndoBatch = async (batchId: string) => {
    try {
      const msg = await api.undoBatch(batchId);
      showToast(msg);
      if (activeTab === "HISTORY") {
        setHistoryRecords(await api.listHistory());
      }
      if (currentFolder) {
        setItems(await api.scanFolder(currentFolder, includeSubfolders));
      }
      await reloadBootstrap(false);
    } catch (err) {
      showToast(String(err));
    }
  };

  const allFilteredSelected =
    filteredItems.length > 0 && filteredItems.every((i) => selectedPaths.has(i.path));

  const toggleSelectAll = () => {
    if (allFilteredSelected) {
      setSelectedPaths(new Set());
    } else {
      setSelectedPaths(new Set(filteredItems.map((i) => i.path)));
    }
  };

  const invertSelection = () => {
    const next = new Set<string>();
    filteredItems.forEach((i) => {
      if (!selectedPaths.has(i.path)) next.add(i.path);
    });
    setSelectedPaths(next);
  };

  const handleTileSelect = (idx: number, e: React.MouseEvent) => {
    e.stopPropagation();
    const target = filteredItems[idx];
    if (!target) return;
    setSelectedPaths((prev) => {
      const next = new Set(prev);
      if (e.shiftKey && lastClickedIdx !== null) {
        const [a, b] = [Math.min(lastClickedIdx, idx), Math.max(lastClickedIdx, idx)];
        for (let i = a; i <= b; i++) next.add(filteredItems[i].path);
      } else {
        if (next.has(target.path)) next.delete(target.path);
        else next.add(target.path);
      }
      return next;
    });
    setLastClickedIdx(idx);
  };

  const isCurrentPinned = boot?.pinnedFolders.some((p) => p.path === currentFolder) ?? false;

  const bucketCounts = useMemo(() => {
    const map: Record<string, number> = {};
    for (const i of items) {
      map[i.bucket] = (map[i.bucket] ?? 0) + 1;
    }
    return map;
  }, [items]);

  if (!boot || !settings) {
    return (
      <div style={{ width: "100%", height: "100%", display: "flex", alignItems: "center", justifyContent: "center", gap: 12 }}>
        <RaylineLogo size={38} radius={10} />
        <span style={{ fontWeight: 700, fontSize: 16 }}>正在启动 折光归序 · Rayline…</span>
      </div>
    );
  }

  const bgUrl = settings.hasBgImage ? buildBgUrl(boot.mediaBaseUrl, boot.mediaToken, bgVersion) : "";

  return (
    <>
      {/* Optional Custom Background Wallpaper & Adaptive Contrast Scrim */}
      {settings.hasBgImage && bgUrl && (
        <>
          <div
            className="bg-wallpaper-layer"
            style={{
              backgroundImage: `url("${bgUrl}")`,
              filter: `blur(${settings.bgBlurPx}px)`,
            }}
          />
          <div
            className="bg-scrim-layer"
            style={{
              background: resolvedDark
                ? `rgba(10, 14, 24, ${settings.bgScrimAlpha})`
                : `rgba(244, 247, 252, ${settings.bgScrimAlpha})`,
            }}
          />
        </>
      )}

      <div className="app-shell">
        {/* Left Navigation Rail */}
        <aside className="sidebar">
          <div className="brand-header">
            <RaylineLogo size={36} radius={10} />
            <div style={{ minWidth: 0 }}>
              <div className="brand-title">折光归序 · Rayline</div>
              <div className="brand-sub">v{boot.version} · 离线媒体整理</div>
            </div>
          </div>

          <button className="btn btn-primary" style={{ width: "100%" }} onClick={() => void browseAndOpenFolder(false)}>
            <FolderOpen size={15} /> 打开本地文件夹
          </button>

          <div className="sidebar-section">
            <button
              className={`nav-item ${activeTab === "HOME" ? "active" : ""}`}
              onClick={() => setActiveTab("HOME")}
            >
              <Home size={16} />
              <span className="nav-text">主页与目录中心</span>
            </button>
            {currentFolder && (
              <button
                className={`nav-item ${activeTab === "WORKSPACE" ? "active" : ""}`}
                onClick={() => setActiveTab("WORKSPACE")}
              >
                <Layers size={16} />
                <span className="nav-text">当前整理：{currentFolder.split(/[\\/]/).pop()}</span>
                <span className="nav-badge">{items.length}</span>
              </button>
            )}
          </div>

          {boot.pinnedFolders.length > 0 && (
            <div className="sidebar-section">
              <div className="sidebar-label">
                <span>已固定目录</span>
              </div>
              {boot.pinnedFolders.map((pf) => (
                <button
                  key={pf.path}
                  className={`nav-item ${activeTab === "WORKSPACE" && currentFolder === pf.path ? "active" : ""}`}
                  onClick={() => void openFolder(pf.path, pf.includeSubfolders)}
                  title={pf.path}
                >
                  <Pin size={14} />
                  <span className="nav-text">{pf.displayName}</span>
                </button>
              ))}
            </div>
          )}

          <div className="sidebar-section">
            <div className="sidebar-label"><span>管理与保护</span></div>
            <button
              className={`nav-item ${activeTab === "CATEGORIES" ? "active" : ""}`}
              onClick={() => {
                setActiveTab("CATEGORIES");
                void refreshCategoryStatuses();
              }}
            >
              <FolderInput size={16} />
              <span className="nav-text">分类目标与快捷键</span>
              <span className="nav-badge">{boot.categories.length}</span>
            </button>
            <button
              className={`nav-item ${activeTab === "AI" ? "active" : ""}`}
              onClick={() => {
                setActiveTab("AI");
                void refreshAiData();
              }}
            >
              <Cpu size={16} />
              <span className="nav-text">AI 与视觉引擎</span>
              <span className="nav-badge">
                {settings.vlmEnabled ? "VLM" : boot.aiStatus.builtinFaceReady || boot.aiStatus.builtinClassifierReady ? "ONNX" : "视觉"}
              </span>
            </button>
            <button
              className={`nav-item ${activeTab === "TRASH" ? "active" : ""}`}
              onClick={async () => {
                setActiveTab("TRASH");
                setTrashEntries(await api.listTrash());
              }}
            >
              <Trash2 size={16} />
              <span className="nav-text">待删除回收站</span>
              {boot.trashCount > 0 && <span className="nav-badge">{boot.trashCount}</span>}
            </button>
            <button
              className={`nav-item ${activeTab === "HISTORY" ? "active" : ""}`}
              onClick={async () => {
                setActiveTab("HISTORY");
                setHistoryRecords(await api.listHistory());
              }}
            >
              <History size={16} />
              <span className="nav-text">操作历史与撤销</span>
              {boot.historyCount > 0 && <span className="nav-badge">{boot.historyCount}</span>}
            </button>
            <button
              className={`nav-item ${activeTab === "APPEARANCE" ? "active" : ""}`}
              onClick={() => setActiveTab("APPEARANCE")}
            >
              <Palette size={16} />
              <span className="nav-text">外观与背景取色</span>
            </button>
            <button
              className={`nav-item ${activeTab === "PRIVACY" ? "active" : ""}`}
              onClick={() => setActiveTab("PRIVACY")}
            >
              <Shield size={16} />
              <span className="nav-text">隐私锁与防社死</span>
            </button>
            <button
              className={`nav-item ${activeTab === "ABOUT" ? "active" : ""}`}
              onClick={() => setActiveTab("ABOUT")}
            >
              <Info size={16} />
              <span className="nav-text">关于 · 更新与声明</span>
            </button>
          </div>

          <div className="sidebar-footer">
            <div style={{ display: "flex", gap: 6 }}>
              <button
                className="btn"
                style={{ flex: 1 }}
                onClick={() => void handleUpdateSettings({ themeMode: resolvedDark ? "LIGHT" : "DARK" })}
                title="快速切换日夜模式"
              >
                {resolvedDark ? <Sun size={14} /> : <Moon size={14} />}
                {resolvedDark ? "浅色" : "深色"}
              </button>
              <button
                className={`btn ${settings.discreetMode ? "btn-danger" : ""}`}
                style={{ flex: 1 }}
                onClick={() => void handleUpdateSettings({ discreetMode: !settings.discreetMode })}
                title="一键防社死模糊 (快捷键 B)"
              >
                {settings.discreetMode ? <EyeOff size={14} /> : <Eye size={14} />}
                防社死
              </button>
            </div>
          </div>
        </aside>

        {/* Main Workspace Pane */}
        <main className="main-pane">
          {/* Top Bar */}
          <header className="topbar">
            <div className="topbar-left">
              {activeTab === "WORKSPACE" && currentFolder ? (
                <div style={{ minWidth: 0 }}>
                  <div className="folder-heading">{currentFolder.split(/[\\/]/).pop() || currentFolder}</div>
                  <div className="folder-path-sub">
                    {currentFolder} · 显示 {filteredItems.length} / {items.length} 项
                  </div>
                </div>
              ) : (
                <div className="folder-heading">
                  {activeTab === "HOME" && "折光归序 · Rayline 桌面整理台"}
                  {activeTab === "CATEGORIES" && "分类目标、已有目录绑定与快捷键"}
                  {activeTab === "AI" && "本地 AI 模型与视觉特征引擎"}
                  {activeTab === "TRASH" && "安全待删除回收站"}
                  {activeTab === "HISTORY" && "操作历史与整批撤销"}
                  {activeTab === "APPEARANCE" && "外观、深浅模式与自定义背景取色"}
                  {activeTab === "PRIVACY" && "隐私保护、密码锁与双重找回"}
                  {activeTab === "ABOUT" && "关于折光归序 · 更新与法律声明"}
                </div>
              )}
            </div>

            {activeTab === "WORKSPACE" && currentFolder && (
              <div className="topbar-right">
                <label style={{ display: "inline-flex", alignItems: "center", gap: 5, fontSize: 12, color: "var(--text-muted)", cursor: "pointer" }}>
                  <input
                    type="checkbox"
                    checked={includeSubfolders}
                    onChange={(e) => void openFolder(currentFolder, e.target.checked)}
                  />
                  含子文件夹
                </label>
                <button
                  className={`btn ${isCurrentPinned ? "btn-active" : ""}`}
                  onClick={async () => {
                    if (isCurrentPinned) await api.unpinFolder(currentFolder);
                    else await api.pinFolder(currentFolder, includeSubfolders);
                    await reloadBootstrap(false);
                    showToast(isCurrentPinned ? "已取消固定" : "已固定至左侧栏与主页");
                  }}
                >
                  {isCurrentPinned ? <PinOff size={14} /> : <Pin size={14} />}
                  {isCurrentPinned ? "取消固定" : "固定目录"}
                </button>
                <button
                  className={`btn ${boundCategoryPaths.has(normalizePathClient(currentFolder)) ? "btn-active" : ""}`}
                  onClick={() => {
                    if (boundCategoryPaths.has(normalizePathClient(currentFolder))) {
                      setActiveTab("CATEGORIES");
                      void refreshCategoryStatuses();
                    } else {
                      void handlePromoteFolder(currentFolder);
                    }
                  }}
                  title="把当前打开的文件夹直接设为分类目标，之后其他目录的文件可一键归类到这里"
                >
                  <FolderPlus size={14} />
                  {boundCategoryPaths.has(normalizePathClient(currentFolder)) ? "已是分类目标" : "设为分类目标"}
                </button>
                <button
                  className="btn"
                  disabled={analyzingVisual || analyzingAi || items.length === 0}
                  onClick={() => void handleVisualAnalyze()}
                  title="零模型毫秒级像素特征分析（色彩饱和度、边缘纹理、文字行与肤色），保留原有离线能力"
                >
                  <Sparkles size={14} /> {analyzingVisual ? "视觉分析中…" : "离线视觉分析"}
                </button>
                <button
                  className="btn"
                  disabled={analyzingAi || analyzingVisual || items.length === 0}
                  onClick={() => void handleAiAnalyze()}
                  title="运行本地 AI 模型（YuNet 人脸 + MobileNetV2 + Windows OCR + 可选扩展模型/本机大模型），结果自动融合视觉特征"
                >
                  <Cpu size={14} /> {analyzingAi ? "AI 识别中…" : "本地 AI 识别"}
                </button>
                <button
                  className={`btn ${allFilteredSelected ? "btn-active" : ""}`}
                  onClick={toggleSelectAll}
                  title="全选 / 取消全选 (Ctrl+A)"
                >
                  <CheckSquare size={14} /> {allFilteredSelected ? "取消全选" : "全选"}
                </button>
                <button
                  className="btn btn-primary"
                  disabled={filteredItems.length === 0}
                  onClick={() => setTriageIndex(0)}
                >
                  <Play size={14} /> 极速精分
                </button>
                <button className="btn btn-icon" onClick={() => void openFolder(currentFolder, includeSubfolders)} title="重新扫描">
                  <RefreshCw size={14} />
                </button>
              </div>
            )}
          </header>

          {/* Filter Strip (Workspace Only) */}
          {activeTab === "WORKSPACE" && (
            <div className="filter-strip">
              <div className="bucket-row">
                <button
                  className={`chip ${filter.bucket === "ALL" ? "active" : ""}`}
                  onClick={() => setFilter((f) => ({ ...f, bucket: "ALL" }))}
                >
                  全部 {items.length}
                </button>
                {(Object.keys(BUCKET_META) as SmartBucket[]).map((b) => {
                  const cnt = bucketCounts[b] ?? 0;
                  if (cnt === 0) return null;
                  return (
                    <button
                      key={b}
                      className={`chip ${filter.bucket === b ? "active" : ""}`}
                      onClick={() => setFilter((f) => ({ ...f, bucket: f.bucket === b ? "ALL" : b }))}
                    >
                      <span
                        style={{
                          width: 7,
                          height: 7,
                          borderRadius: "50%",
                          background: filter.bucket === b ? "#fff" : BUCKET_META[b].color,
                        }}
                      />
                      {BUCKET_META[b].label} {cnt}
                    </button>
                  );
                })}
              </div>

              <div className="filter-controls">
                <div className="search-box">
                  <Search size={14} />
                  <input
                    className="input"
                    value={filter.searchQuery}
                    onChange={(e) => setFilter((f) => ({ ...f, searchQuery: e.target.value }))}
                    placeholder="搜索文件名/相机/OCR/AI标签（支持 pixiv|twitter 或 /正则/）"
                  />
                </div>
                <select
                  className="select"
                  value={filter.mediaType}
                  onChange={(e) => setFilter((f) => ({ ...f, mediaType: e.target.value as FilterState["mediaType"] }))}
                >
                  <option value="ALL">全部类型</option>
                  <option value="IMAGE">仅图片</option>
                  <option value="GIF">仅动图/GIF</option>
                  <option value="VIDEO">仅视频</option>
                </select>
                <select
                  className="select"
                  value={filter.orientation}
                  onChange={(e) => setFilter((f) => ({ ...f, orientation: e.target.value as FilterState["orientation"] }))}
                >
                  <option value="ALL">全部方向</option>
                  <option value="LANDSCAPE">横图/横屏</option>
                  <option value="PORTRAIT">竖图/竖屏</option>
                  <option value="SQUARE">方形图</option>
                </select>
                <select
                  className="select"
                  value={filter.duration}
                  onChange={(e) => setFilter((f) => ({ ...f, duration: e.target.value as FilterState["duration"] }))}
                >
                  <option value="ALL">视频时长</option>
                  <option value="SHORT">≤ 1 分钟短视频</option>
                  <option value="MEDIUM">1–15 分钟</option>
                  <option value="ANIME_EP">15–40 分钟番剧档</option>
                  <option value="LONG">&gt; 40 分钟长片</option>
                </select>
                <select
                  className="select"
                  value={filter.aiFilter}
                  onChange={(e) => setFilter((f) => ({ ...f, aiFilter: e.target.value as AiFeatureFilter }))}
                >
                  <option value="ALL">AI / 视觉特征</option>
                  <option value="HAS_FACE">含人脸 (YuNet)</option>
                  <option value="HEAVY_TEXT">含多文字 / 截图 OCR</option>
                  <option value="ANIME_STYLE">二次元 / 插画画风</option>
                  <option value="SCENERY">风景 / 壁纸感</option>
                  <option value="SENSITIVE_HINT">疑似敏感提示</option>
                  <option value="VISUAL_ANIME">视觉特征·高二次元分</option>
                  <option value="VISUAL_SCREENSHOT">视觉特征·高截图分</option>
                  <option value="ANALYZED_ONLY">仅已分析图片</option>
                </select>
                <select
                  className="select"
                  value={filter.sortBy}
                  onChange={(e) => setFilter((f) => ({ ...f, sortBy: e.target.value as FilterState["sortBy"] }))}
                >
                  <option value="DATE_DESC">最新修改优先</option>
                  <option value="DATE_ASC">最早修改优先</option>
                  <option value="SIZE_DESC">体积从大到小</option>
                  <option value="NAME_ASC">文件名 A–Z</option>
                </select>
                <label style={{ display: "inline-flex", alignItems: "center", gap: 5, fontSize: 12, color: "var(--text-muted)", cursor: "pointer" }}>
                  <input
                    type="checkbox"
                    checked={filter.exifOnly}
                    onChange={(e) => setFilter((f) => ({ ...f, exifOnly: e.target.checked }))}
                  />
                  仅含相机 EXIF
                </label>
                <div style={{ marginLeft: "auto", display: "flex", alignItems: "center", gap: 6, fontSize: 12, color: "var(--text-muted)" }}>
                  <span>列数</span>
                  <input
                    type="range"
                    min={3}
                    max={7}
                    value={gridCols}
                    onChange={(e) => setGridCols(Number(e.target.value))}
                    style={{ width: 68 }}
                  />
                </div>
              </div>
            </div>
          )}

          {/* Main Scroll Body */}
          <div className="workspace-scroll">
            {activeTab === "HOME" && (
              <div className="page-wrap">
                <div className="card-panel" style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 18 }}>
                  <div>
                    <h1 style={{ fontSize: 22, fontWeight: 800, marginBottom: 6 }}>
                      混乱入光，井然归序
                    </h1>
                    <div style={{ color: "var(--text-muted)", fontSize: 13.5, maxWidth: 640 }}>
                      选择一个混杂着照片、壁纸、截图、表情包、二次元插画、短视频与番剧的本地文件夹，智能预筛 9 大类别，结合像素视觉特征与纯本地 ONNX / Windows OCR / 可选大模型辅助极速分拣；电脑上原本已有的文件夹也可一键设为分类目标。
                    </div>
                  </div>
                  <div style={{ display: "flex", gap: 10, flexShrink: 0, flexWrap: "wrap" }}>
                    <button className="btn btn-primary" style={{ height: 40, padding: "0 18px" }} onClick={() => void browseAndOpenFolder(false)}>
                      <FolderOpen size={16} /> 浏览并整理文件夹
                    </button>
                    <button className="btn" style={{ height: 40 }} onClick={() => void browseAndOpenFolder(true)}>
                      <Pin size={15} /> 选择并固定
                    </button>
                  </div>
                </div>

                {boot.pinnedFolders.length > 0 && (
                  <div className="card-panel">
                    <div className="card-panel-title">
                      <span>已固定目录（常驻主页）</span>
                    </div>
                    <div className="folder-grid">
                      {boot.pinnedFolders.map((pf) => {
                        const isBound = boundCategoryPaths.has(normalizePathClient(pf.path));
                        return (
                          <div key={pf.path} className="folder-tile" onClick={() => void openFolder(pf.path, pf.includeSubfolders)}>
                            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 6 }}>
                              <span style={{ fontWeight: 700, fontSize: 14, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{pf.displayName}</span>
                              <div style={{ display: "flex", gap: 4, flexShrink: 0 }}>
                                <button
                                  className={`btn ${isBound ? "btn-active" : ""}`}
                                  style={{ height: 24, padding: "0 7px", fontSize: 11 }}
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    if (isBound) {
                                      setActiveTab("CATEGORIES");
                                      void refreshCategoryStatuses();
                                    } else {
                                      void handlePromoteFolder(pf.path);
                                    }
                                  }}
                                  title="将此已有目录一键设为分类目标"
                                >
                                  <FolderPlus size={12} /> {isBound ? "已是目标" : "设为目标"}
                                </button>
                                <button
                                  className="btn btn-icon"
                                  style={{ width: 24, height: 24 }}
                                  onClick={async (e) => {
                                    e.stopPropagation();
                                    await api.unpinFolder(pf.path);
                                    await reloadBootstrap(false);
                                  }}
                                  title="取消固定"
                                >
                                  <PinOff size={12} />
                                </button>
                              </div>
                            </div>
                            <div style={{ fontSize: 11.5, color: "var(--text-muted)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                              {pf.path}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}

                {boot.recentFolders.length > 0 && (
                  <div className="card-panel">
                    <div className="card-panel-title"><span>最近整理目录</span></div>
                    <div className="folder-grid">
                      {boot.recentFolders.slice(0, 6).map((rf) => {
                        const isBound = boundCategoryPaths.has(normalizePathClient(rf.path));
                        return (
                          <div key={rf.path} className="folder-tile" onClick={() => void openFolder(rf.path, false)}>
                            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 6 }}>
                              <span style={{ fontWeight: 700, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{rf.displayName}</span>
                              <div style={{ display: "flex", alignItems: "center", gap: 6, flexShrink: 0 }}>
                                <span className="nav-badge">{rf.itemCount} 项</span>
                                <button
                                  className={`btn ${isBound ? "btn-active" : ""}`}
                                  style={{ height: 24, padding: "0 7px", fontSize: 11 }}
                                  onClick={(e) => {
                                    e.stopPropagation();
                                    if (isBound) {
                                      setActiveTab("CATEGORIES");
                                      void refreshCategoryStatuses();
                                    } else {
                                      void handlePromoteFolder(rf.path);
                                    }
                                  }}
                                  title="将此已有目录一键设为分类目标"
                                >
                                  <FolderPlus size={12} /> {isBound ? "已是目标" : "设为目标"}
                                </button>
                              </div>
                            </div>
                            <div style={{ fontSize: 11.5, color: "var(--text-muted)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                              {rf.path}
                            </div>
                          </div>
                        );
                      })}
                    </div>
                  </div>
                )}

                <div className="card-panel">
                  <div className="card-panel-title"><span>系统常见媒体目录</span></div>
                  <div className="folder-grid">
                    {boot.systemFolders.map((sf) => {
                      const isBound = boundCategoryPaths.has(normalizePathClient(sf.path));
                      return (
                        <div key={sf.path} className="folder-tile" onClick={() => void openFolder(sf.path, false)}>
                          <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 6 }}>
                            <span style={{ fontWeight: 700, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>{sf.displayName}</span>
                            <div style={{ display: "flex", alignItems: "center", gap: 6, flexShrink: 0 }}>
                              <span className="nav-badge">{sf.mediaCount} 项</span>
                              <button
                                className={`btn ${isBound ? "btn-active" : ""}`}
                                style={{ height: 24, padding: "0 7px", fontSize: 11 }}
                                onClick={(e) => {
                                  e.stopPropagation();
                                  if (isBound) {
                                    setActiveTab("CATEGORIES");
                                    void refreshCategoryStatuses();
                                  } else {
                                    void handlePromoteFolder(sf.path);
                                  }
                                }}
                                title="将此已有目录一键设为分类目标"
                              >
                                <FolderPlus size={12} /> {isBound ? "已是目标" : "设为目标"}
                              </button>
                            </div>
                          </div>
                          <div style={{ fontSize: 11.5, color: "var(--text-muted)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                            {sf.path}
                          </div>
                        </div>
                      );
                    })}
                  </div>
                </div>
              </div>
            )}

            {activeTab === "WORKSPACE" && (
              <>
                {scanning ? (
                  <div className="drop-hint">正在高速并行扫描目录并解析图片尺寸、EXIF 与视频时长…</div>
                ) : filteredItems.length === 0 ? (
                  <div className="drop-hint">
                    <div>当前筛选条件下没有匹配文件</div>
                    <button className="btn" onClick={() => setFilter(DEFAULT_FILTER)}>重置所有筛选条件</button>
                  </div>
                ) : (
                  <div
                    className="media-grid"
                    style={{ gridTemplateColumns: `repeat(${gridCols}, minmax(0, 1fr))` }}
                  >
                    {filteredItems.map((item, idx) => {
                      const selected = selectedPaths.has(item.path);
                      const bucketInfo = BUCKET_META[item.bucket];
                      return (
                        <div
                          key={item.path}
                          className={`media-card ${selected ? "selected" : ""}`}
                          onClick={(e) => {
                            if (e.ctrlKey || e.metaKey || e.shiftKey || selectedPaths.size > 0) {
                              handleTileSelect(idx, e);
                            } else {
                              setTriageIndex(idx);
                            }
                          }}
                          onDoubleClick={() => setTriageIndex(idx)}
                        >
                          <div className="media-thumb-box">
                            {item.mediaType === "VIDEO" ? (
                              <div
                                className={settings.discreetMode ? "discreet-blur" : ""}
                                style={{
                                  width: "100%",
                                  height: "100%",
                                  display: "flex",
                                  flexDirection: "column",
                                  alignItems: "center",
                                  justifyContent: "center",
                                  gap: 8,
                                  background: "linear-gradient(145deg, #131c31, #1e2d4d)",
                                  color: "#7dd3fc",
                                }}
                              >
                                <Film size={32} />
                                <span style={{ fontSize: 12, fontWeight: 700, color: "#e2e8f0" }}>
                                  {item.ext.toUpperCase()} {item.durationMs > 0 ? `· ${formatDuration(item.durationMs)}` : ""}
                                </span>
                              </div>
                            ) : (
                              <img
                                src={buildThumbUrl(boot.mediaBaseUrl, boot.mediaToken, item.path)}
                                alt={item.name}
                                loading="lazy"
                                className={`media-thumb-img ${settings.discreetMode ? "discreet-blur" : ""}`}
                              />
                            )}

                            <div className="thumb-overlay-top">
                              <span
                                className="bucket-pill"
                                style={{ borderLeft: `3px solid ${bucketInfo.color}` }}
                              >
                                {bucketInfo.label}
                              </span>
                              <div
                                className="select-circle"
                                onClick={(e) => handleTileSelect(idx, e)}
                                title="选择 / 取消选择（Shift 连选）"
                              >
                                {selected && <Check size={14} strokeWidth={3} />}
                              </div>
                            </div>

                            <div className="thumb-overlay-bottom">
                              {item.visual.hasSensitiveHint && (
                                <span className="video-badge" style={{ background: "rgba(244,63,94,0.88)" }}>
                                  敏感提示
                                </span>
                              )}
                              {item.visual.vlmSuggestedCategory ? (
                                <span className="video-badge" style={{ background: "rgba(139,92,246,0.88)" }}>
                                  AI→{item.visual.vlmSuggestedCategory}
                                </span>
                              ) : item.visual.faceCount && item.visual.faceCount > 0 ? (
                                <span className="video-badge" style={{ background: "rgba(16,185,129,0.88)" }}>
                                  人脸×{item.visual.faceCount}
                                </span>
                              ) : item.visual.tags.length > 0 ? (
                                <span className="video-badge" style={{ background: "rgba(14,165,233,0.85)" }}>
                                  ✦ {item.visual.tags[0]}
                                </span>
                              ) : null}
                              {item.mediaType === "VIDEO" && item.durationMs > 0 && (
                                <span className="video-badge">{formatDuration(item.durationMs)}</span>
                              )}
                            </div>
                          </div>

                          <div className="media-meta">
                            <div className="media-name" title={item.name}>{item.name}</div>
                            <div className="media-sub">
                              <span>{item.width > 0 ? `${item.width}×${item.height}` : item.ext.toUpperCase()}</span>
                              <span>{formatBytes(item.sizeBytes)}</span>
                            </div>
                          </div>
                        </div>
                      );
                    })}
                  </div>
                )}
              </>
            )}

            {activeTab === "CATEGORIES" && (
              <CategoriesView
                categories={boot.categories}
                statuses={categoryStatuses}
                defaultCategoryRoot={settings.defaultCategoryRoot}
                hasCustomDefaultRoot={settings.hasCustomDefaultRoot}
                disguisePrivateNames={settings.disguisePrivateNames}
                onAdd={() => setEditingCategory({ open: true, cat: null })}
                onEdit={(cat) => setEditingCategory({ open: true, cat })}
                onQuickRebind={(cat) => void handleQuickRebind(cat)}
                onDelete={async (id) => {
                  await api.deleteCategory(id);
                  await reloadBootstrap(false);
                  showToast("已删除分类目标");
                }}
                onReveal={(path) => void api.revealFile(path)}
                onDiscoverFolders={() => void handleDiscoverExistingFolders()}
                onImportSubfolders={() => void handleImportSubfolders()}
                onCleanEmptyDefaults={(ids) => void handleCleanEmptyDefaults(ids)}
                onPickDefaultRoot={() => void handlePickDefaultRoot()}
                onResetDefaultRoot={() => void handleResetDefaultRoot()}
                onRefreshStatuses={() => void refreshCategoryStatuses()}
              />
            )}

            {activeTab === "AI" && (
              <AiEngineView
                settings={settings}
                aiStatus={boot.aiStatus}
                models={aiModels}
                onUpdateSettings={handleUpdateSettings}
                onRefreshAi={refreshAiData}
                onRevealModelsDir={() => void api.revealFile(boot.aiStatus.modelsDir)}
                onShowToast={(msg) => showToast(msg)}
              />
            )}

            {activeTab === "TRASH" && (
              <TrashView
                entries={trashEntries}
                mediaBaseUrl={boot.mediaBaseUrl}
                mediaToken={boot.mediaToken}
                discreetMode={settings.discreetMode}
                onRestore={async (ids) => {
                  const msg = await api.restoreTrashItems(ids);
                  setTrashEntries(await api.listTrash());
                  await reloadBootstrap(false);
                  showToast(msg);
                }}
                onEmpty={async (ids) => {
                  const msg = await api.emptyTrash(ids);
                  setTrashEntries(await api.listTrash());
                  await reloadBootstrap(false);
                  showToast(msg);
                }}
              />
            )}

            {activeTab === "HISTORY" && (
              <HistoryView records={historyRecords} onUndoBatch={(id) => void handleUndoBatch(id)} />
            )}

            {activeTab === "APPEARANCE" && (
              <AppearanceView
                settings={settings}
                onUpdateSettings={(patch) => void handleUpdateSettings(patch)}
                onPickBackground={async (src) => {
                  const updated = await api.setCustomBackground(src);
                  setBgVersion((v) => v + 1);
                  setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
                  showToast("已应用自定义背景并自动提取主题色");
                }}
                onClearBackground={async () => {
                  const updated = await api.clearCustomBackground();
                  setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
                  showToast("已恢复纯色背景");
                }}
              />
            )}

            {activeTab === "PRIVACY" && (
              <PrivacyView
                settings={settings}
                onUpdateSettings={(patch) => void handleUpdateSettings(patch)}
                onSetPin={async (p) => {
                  const updated = await api.setPin(p);
                  setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
                  showToast("4 位隐私密码已保存");
                }}
                onClearPin={async () => {
                  const updated = await api.clearPin();
                  setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
                  showToast("已清除隐私密码");
                }}
                onSetSecurityQuestion={async (q, a) => {
                  const updated = await api.setSecurityQuestion(q, a);
                  setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
                  showToast("密保问题已加密保存");
                }}
                onGenerateRecoveryCode={async () => {
                  const [code, updated] = await api.generateRecoveryCode();
                  setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
                  showToast("已生成 12 位备用恢复码，请妥善保存");
                  return code;
                }}
              />
            )}

            {activeTab === "ABOUT" && (
              <AboutView
                version={boot.version}
                settings={settings}
                checkingUpdate={checkingUpdate}
                updateResult={updateResult}
                onCheckUpdate={async () => {
                  setCheckingUpdate(true);
                  try {
                    setUpdateResult(await api.checkForUpdates());
                  } finally {
                    setCheckingUpdate(false);
                  }
                }}
              />
            )}
          </div>

          {/* Floating Batch Selection Action Bar */}
          {activeTab === "WORKSPACE" && selectedPaths.size > 0 && (
            <div className="batch-bar">
              <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
                <span style={{ fontWeight: 700, color: "var(--accent)" }}>已选 {selectedPaths.size} 项</span>
                <button className="btn" onClick={toggleSelectAll}>
                  {allFilteredSelected ? "全不选" : "全选当前"}
                </button>
                <button className="btn" onClick={invertSelection}>反选</button>
              </div>
              <div style={{ display: "flex", alignItems: "center", gap: 6, flexWrap: "wrap", justifyContent: "flex-end" }}>
                {boot.categories.slice(0, 6).map((cat) => (
                  <button
                    key={cat.id}
                    className="btn"
                    onClick={() => void handleCategorize(Array.from(selectedPaths), cat.id)}
                  >
                    <span style={{ width: 8, height: 8, borderRadius: "50%", background: cat.colorHex }} />
                    {settings.disguisePrivateNames && cat.isPrivate ? cat.disguisedName : cat.name}
                  </button>
                ))}
                <button
                  className="btn btn-primary"
                  onClick={() => setCrossFolderPaths(Array.from(selectedPaths))}
                >
                  <FolderInput size={14} /> 跨目录移动/复制
                </button>
                <button
                  className="btn btn-danger"
                  onClick={() => void handleTrash(Array.from(selectedPaths))}
                >
                  <Trash2 size={14} /> 回收站
                </button>
              </div>
            </div>
          )}
        </main>
      </div>

      {/* Fullscreen Triage Mode Overlay */}
      {triageIndex !== null && (
        <TriageView
          items={filteredItems}
          startIndex={triageIndex}
          categories={boot.categories}
          mediaBaseUrl={boot.mediaBaseUrl}
          mediaToken={boot.mediaToken}
          discreetMode={settings.discreetMode}
          disguisePrivateNames={settings.disguisePrivateNames}
          fourWayMode={settings.fourWayMode}
          onToggleDiscreet={() => void handleUpdateSettings({ discreetMode: !settings.discreetMode })}
          onToggleFourWay={() => void handleUpdateSettings({ fourWayMode: !settings.fourWayMode })}
          onCategorize={(path, catId) => handleCategorize([path], catId)}
          onTrash={(path) => handleTrash([path])}
          onOpenCrossFolder={(paths) => setCrossFolderPaths(paths)}
          onRevealFile={(path) => void api.revealFile(path)}
          onUndoLast={() => lastBatchId && void handleUndoBatch(lastBatchId)}
          onClose={() => setTriageIndex(null)}
        />
      )}

      {/* Cross-Folder Transfer Modal */}
      {crossFolderPaths && (
        <CrossFolderModal
          selectedCount={crossFolderPaths.length}
          pinnedFolders={boot.pinnedFolders}
          recentFolders={boot.recentFolders}
          defaultPolicy={settings.conflictPolicy}
          onConfirm={(dest, copy, pol) => void handleCrossTransfer(crossFolderPaths, dest, copy, pol)}
          onClose={() => setCrossFolderPaths(null)}
        />
      )}

      {/* Category Editor Modal */}
      {editingCategory.open && (
        <CategoryEditorModal
          initial={editingCategory.cat}
          defaultCategoryRoot={settings.defaultCategoryRoot}
          onSave={async (cat) => {
            await api.saveCategory(cat);
            setEditingCategory({ open: false, cat: null });
            await reloadBootstrap(false);
            showToast(`已保存分类「${cat.name}」`);
          }}
          onRebindWithMigration={async (catWithOldPath, newPath, migrate) => {
            await api.saveCategory(catWithOldPath);
            const [, msg, batchId] = await api.rebindCategoryFolder(catWithOldPath.id, newPath, migrate);
            setEditingCategory({ open: false, cat: null });
            await reloadBootstrap(false);
            showToast(msg, batchId ?? undefined);
          }}
          onClose={() => setEditingCategory({ open: false, cat: null })}
        />
      )}

      {/* Batch Import Existing Folders Modal */}
      {batchImportModal && (
        <BatchImportFoldersModal
          title={batchImportModal.title}
          subtitle={batchImportModal.subtitle}
          candidates={batchImportModal.candidates}
          boundPaths={boundCategoryPaths}
          onImport={async (paths) => {
            const [, msg] = await api.importFoldersAsCategories(paths);
            await reloadBootstrap(false);
            showToast(msg);
          }}
          onClose={() => setBatchImportModal(null)}
        />
      )}

      {/* Quick Rebind Migration Prompt Modal */}
      {rebindModal && (
        <RebindMigrationModal
          categoryName={rebindModal.cat.name}
          oldPath={rebindModal.cat.targetPath}
          newPath={rebindModal.newPath}
          fileCount={rebindModal.fileCount}
          onDecide={async (migrate) => {
            const target = rebindModal;
            setRebindModal(null);
            const [, msg, batchId] = await api.rebindCategoryFolder(target.cat.id, target.newPath, migrate);
            await reloadBootstrap(false);
            showToast(msg, batchId ?? undefined);
          }}
          onClose={() => setRebindModal(null)}
        />
      )}

      {/* First-Launch Legal Consent Gate */}
      {settings.legalConsentVersion < CURRENT_CONSENT_VERSION && (
        <LegalConsentModal
          onAccept={async (v) => {
            const updated = await api.acceptLegalConsent(v);
            setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
          }}
        />
      )}

      {/* Launch PIN Lock & Dual Recovery Overlay */}
      {locked && settings.hasPin && settings.legalConsentVersion >= CURRENT_CONSENT_VERSION && (
        <PinLockOverlay
          settings={settings}
          onVerifyPin={(p) => api.verifyPin(p)}
          onRecoverQuestion={async (ans, np) => {
            const updated = await api.recoverViaQuestion(ans, np);
            setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
            showToast("已通过密保验证重置密码");
          }}
          onRecoverCode={async (code, np) => {
            const updated = await api.recoverViaCode(code, np);
            setBoot((prev) => (prev ? { ...prev, settings: updated } : prev));
            showToast("已通过恢复码重置密码");
          }}
          onUnlocked={() => setLocked(false)}
        />
      )}

      {/* Action Toast with Quick Undo */}
      {toast && (
        <div className="toast-banner">
          <span>{toast.text}</span>
          {toast.batchId && (
            <button
              className="btn btn-primary"
              style={{ height: 26, padding: "0 10px", fontSize: 12 }}
              onClick={() => void handleUndoBatch(toast.batchId!)}
            >
              <RotateCcw size={12} /> 撤销
            </button>
          )}
        </div>
      )}
    </>
  );
};
