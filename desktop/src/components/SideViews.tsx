import React, { useEffect, useState } from "react";
import {
  Check,
  Copy,
  Cpu,
  Download,
  ExternalLink,
  FolderCog,
  FolderInput,
  FolderOpen,
  FolderPlus,
  Image as ImageIcon,
  KeyRound,
  Lock,
  Plus,
  RefreshCw,
  RotateCcw,
  Shield,
  Sparkles,
  Trash2,
  Upload,
} from "lucide-react";
import {
  api,
  buildThumbUrl,
  openExternalLink,
  pickFileDialog,
  pickImageDialog,
} from "../api";
import {
  ACCENT_PRESETS,
  AUTHOR_URL,
  ISSUES_URL,
  LEGAL_TEXTS,
  RELEASES_URL,
  REPO_URL,
  formatBytes,
  type AiCapabilitiesStatus,
  type AiModelInfo,
  type CategoryFolderStatus,
  type CategoryTarget,
  type ConflictPolicy,
  type OperationRecord,
  type PublicSettings,
  type SettingsPatch,
  type TrashEntry,
  type UpdateCheckResult,
  type VlmTestResult,
} from "../types";
import { RaylineLogo } from "./RaylineLogo";

export const CategoriesView: React.FC<{
  categories: CategoryTarget[];
  statuses: Record<string, CategoryFolderStatus>;
  defaultCategoryRoot: string;
  hasCustomDefaultRoot: boolean;
  disguisePrivateNames: boolean;
  onAdd: () => void;
  onEdit: (cat: CategoryTarget) => void;
  onQuickRebind: (cat: CategoryTarget) => void;
  onDelete: (id: string) => void;
  onReveal: (path: string) => void;
  onDiscoverFolders: () => void;
  onImportSubfolders: () => void;
  onCleanEmptyDefaults: (ids: string[]) => void;
  onPickDefaultRoot: () => void;
  onResetDefaultRoot: () => void;
  onRefreshStatuses: () => void;
}> = ({
  categories,
  statuses,
  defaultCategoryRoot,
  hasCustomDefaultRoot,
  disguisePrivateNames,
  onAdd,
  onEdit,
  onQuickRebind,
  onDelete,
  onReveal,
  onDiscoverFolders,
  onImportSubfolders,
  onCleanEmptyDefaults,
  onPickDefaultRoot,
  onResetDefaultRoot,
  onRefreshStatuses,
}) => {
  const [confirmClean, setConfirmClean] = useState(false);

  const emptyDefaultIds = categories
    .filter((c) => {
      const st = statuses[c.id];
      return st ? st.isDefaultPreset && (!st.exists || st.mediaCount === 0) : false;
    })
    .map((c) => c.id);

  return (
    <div className="page-wrap">
      {/* Top Import & Default Root Management Panel */}
      <div className="card-panel">
        <div className="card-panel-title" style={{ flexWrap: "wrap", gap: 10 }}>
          <span>分类目标管理（{categories.length} 个分类）</span>
          <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
            <button className="btn" onClick={onDiscoverFolders} title="自动发现系统与磁盘中已有的媒体文件夹并批量勾选导入">
              <FolderPlus size={14} /> 导入已有媒体目录
            </button>
            <button className="btn" onClick={onImportSubfolders} title="选择一个总目录，一键批量导入其所有子文件夹为分类目标">
              <FolderInput size={14} /> 批量导入子目录
            </button>
            {emptyDefaultIds.length > 0 && (
              <button
                className="btn"
                style={{ borderColor: "rgba(245,158,11,0.5)", color: "#f59e0b" }}
                onClick={() => setConfirmClean(true)}
                title="仅从分类列表移除未使用的空默认分类，绝不删除磁盘文件"
              >
                <Trash2 size={14} /> 清理空默认分类 ({emptyDefaultIds.length})
              </button>
            )}
            <button className="btn btn-icon" onClick={onRefreshStatuses} title="刷新各目录文件数与状态">
              <RefreshCw size={14} />
            </button>
            <button className="btn btn-primary" onClick={onAdd}>
              <Plus size={15} /> 新建 / 绑定分类
            </button>
          </div>
        </div>

        {/* Inline safe confirmation banner for cleaning unused empty default categories */}
        {confirmClean && emptyDefaultIds.length > 0 && (
          <div
            style={{
              display: "flex",
              alignItems: "center",
              justifyContent: "space-between",
              gap: 12,
              padding: "10px 14px",
              marginBottom: 12,
              borderRadius: 10,
              background: "rgba(245,158,11,0.12)",
              border: "1px solid rgba(245,158,11,0.38)",
              fontSize: 13,
            }}
          >
            <span>
              将从分类列表移除 <strong>{emptyDefaultIds.length}</strong> 个未使用的空默认预设分类（<strong>绝不删除</strong>硬盘上任何文件或目录），让列表只保留你实际在用的文件夹。
            </span>
            <div style={{ display: "flex", gap: 8, flexShrink: 0 }}>
              <button className="btn" onClick={() => setConfirmClean(false)}>取消</button>
              <button
                className="btn btn-primary"
                onClick={() => {
                  onCleanEmptyDefaults(emptyDefaultIds);
                  setConfirmClean(false);
                }}
              >
                确认清理
              </button>
            </div>
          </div>
        )}

        {/* Default Root Directory Strip (#5) */}
        <div
          style={{
            display: "flex",
            alignItems: "center",
            justifyContent: "space-between",
            gap: 12,
            padding: "10px 14px",
            marginBottom: 14,
            borderRadius: 10,
            background: "var(--surface-2)",
            border: "1px dashed var(--border)",
          }}
        >
          <div style={{ minWidth: 0 }}>
            <div style={{ fontSize: 12.5, fontWeight: 700, display: "flex", alignItems: "center", gap: 6 }}>
              <FolderCog size={14} /> 新建分类默认总目录
              <span className="nav-badge">{hasCustomDefaultRoot ? "已自定义" : "系统默认"}</span>
            </div>
            <div
              style={{
                fontSize: 12,
                color: "var(--text-muted)",
                marginTop: 2,
                overflow: "hidden",
                textOverflow: "ellipsis",
                whiteSpace: "nowrap",
              }}
              title={defaultCategoryRoot}
            >
              {defaultCategoryRoot}
            </div>
          </div>
          <div style={{ display: "flex", gap: 6, flexShrink: 0 }}>
            <button className="btn" onClick={onPickDefaultRoot}>更改默认总目录</button>
            {hasCustomDefaultRoot && (
              <button className="btn" onClick={onResetDefaultRoot}>恢复默认</button>
            )}
          </div>
        </div>

        {/* Category Target List */}
        <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
          {categories.map((cat) => {
            const st = statuses[cat.id];
            const statusLabel = !st
              ? null
              : st.exists && st.mediaCount > 0
                ? `已有 · ${st.mediaCount} 项`
                : st.exists
                  ? "空目录"
                  : "未创建";
            const statusStyle: React.CSSProperties = !st
              ? {}
              : st.exists && st.mediaCount > 0
                ? { background: "rgba(16,185,129,0.16)", color: "#10b981", border: "1px solid rgba(16,185,129,0.35)" }
                : st.exists
                  ? { background: "rgba(245,158,11,0.14)", color: "#f59e0b", border: "1px solid rgba(245,158,11,0.3)" }
                  : { background: "rgba(148,163,184,0.14)", color: "var(--text-muted)", border: "1px solid var(--border)" };

            return (
              <div
                key={cat.id}
                style={{
                  display: "flex",
                  alignItems: "center",
                  justifyContent: "space-between",
                  gap: 12,
                  padding: "11px 14px",
                  borderRadius: 10,
                  background: "var(--surface-2)",
                  border: "1px solid var(--border)",
                }}
              >
                <div style={{ display: "flex", alignItems: "center", gap: 12, minWidth: 0 }}>
                  <span
                    style={{
                      width: 14,
                      height: 14,
                      borderRadius: 4,
                      background: cat.colorHex,
                      flexShrink: 0,
                    }}
                  />
                  <div style={{ minWidth: 0 }}>
                    <div style={{ fontWeight: 700, display: "flex", alignItems: "center", gap: 6, flexWrap: "wrap" }}>
                      <span>{disguisePrivateNames && cat.isPrivate ? cat.disguisedName : cat.name}</span>
                      {statusLabel && (
                        <span
                          style={{
                            fontSize: 11,
                            fontWeight: 600,
                            padding: "1px 7px",
                            borderRadius: 999,
                            ...statusStyle,
                          }}
                        >
                          {statusLabel}
                        </span>
                      )}
                      {cat.hotkey && <span className="nav-badge">快捷键 {cat.hotkey}</span>}
                      {cat.gestureDirection && <span className="nav-badge">四向 {cat.gestureDirection}</span>}
                      {cat.createNoMedia && <span className="nav-badge">.nomedia</span>}
                      {cat.isPrivate && <span className="nav-badge">私密</span>}
                    </div>
                    <div
                      style={{
                        fontSize: 12,
                        color: "var(--text-muted)",
                        marginTop: 2,
                        overflow: "hidden",
                        textOverflow: "ellipsis",
                        whiteSpace: "nowrap",
                      }}
                      title={cat.targetPath}
                    >
                      {cat.targetPath}
                    </div>
                  </div>
                </div>
                <div style={{ display: "flex", gap: 6, flexShrink: 0 }}>
                  <button
                    className="btn"
                    onClick={() => onQuickRebind(cat)}
                    title="快速换绑到电脑上原本已有的文件夹（旧目录有文件时自动提示是否一并迁移）"
                  >
                    <FolderInput size={14} /> 换目录
                  </button>
                  <button className="btn" onClick={() => onReveal(cat.targetPath)} title="在资源管理器中打开">
                    <FolderOpen size={14} />
                  </button>
                  <button className="btn" onClick={() => onEdit(cat)}>编辑</button>
                  <button className="btn btn-danger" onClick={() => onDelete(cat.id)} title="删除分类">
                    <Trash2 size={14} />
                  </button>
                </div>
              </div>
            );
          })}
        </div>
      </div>
    </div>
  );
};

export const AiEngineView: React.FC<{
  settings: PublicSettings;
  aiStatus: AiCapabilitiesStatus;
  models: AiModelInfo[];
  onUpdateSettings: (patch: SettingsPatch) => Promise<void>;
  onRefreshAi: () => Promise<void>;
  onRevealModelsDir: () => void;
  onShowToast: (msg: string) => void;
}> = ({
  settings,
  aiStatus,
  models,
  onUpdateSettings,
  onRefreshAi,
  onRevealModelsDir,
  onShowToast,
}) => {
  const [downloadingId, setDownloadingId] = useState<string | null>(null);
  const [importingCustom, setImportingCustom] = useState(false);

  // VLM local draft form
  const [vlmProvider, setVlmProvider] = useState(settings.vlmProvider || "OLLAMA");
  const [vlmBaseUrl, setVlmBaseUrl] = useState(settings.vlmBaseUrl || "http://127.0.0.1:11434");
  const [vlmModel, setVlmModel] = useState(settings.vlmModel || "qwen2.5vl:7b");
  const [vlmApiKey, setVlmApiKey] = useState("");
  const [testingVlm, setTestingVlm] = useState(false);
  const [vlmTestResult, setVlmTestResult] = useState<VlmTestResult | null>(null);

  useEffect(() => {
    setVlmProvider(settings.vlmProvider || "OLLAMA");
    setVlmBaseUrl(settings.vlmBaseUrl || "http://127.0.0.1:11434");
    setVlmModel(settings.vlmModel || "qwen2.5vl:7b");
  }, [settings.vlmProvider, settings.vlmBaseUrl, settings.vlmModel]);

  const isLocalhost = /^https?:\/\/(127\.0\.0\.1|localhost|\[::1\])(?::\d+)?/i.test(vlmBaseUrl.trim());

  const handleDownloadModel = async (m: AiModelInfo) => {
    setDownloadingId(m.id);
    try {
      await api.downloadAiModel(m.id, settings.aiHfMirror);
      await onRefreshAi();
      onShowToast(`已下载并通过 SHA-256 校验：${m.name}`);
    } catch (err) {
      onShowToast(`模型下载失败：${String(err)}`);
    } finally {
      setDownloadingId(null);
    }
  };

  const handleDeleteModel = async (m: AiModelInfo) => {
    try {
      await api.deleteAiModel(m.id);
      await onRefreshAi();
      onShowToast(`已移除扩展模型：${m.name}`);
    } catch (err) {
      onShowToast(`删除失败：${String(err)}`);
    }
  };

  const handleImportCustomOnnx = async () => {
    const onnxPath = await pickFileDialog("选择自定义 ONNX 模型文件 (.onnx)", "ONNX 模型", ["onnx"]);
    if (!onnxPath) return;
    const labelsPath = await pickFileDialog(
      "可选：选择对应标签文件 (.txt / .csv / .json)，点击取消可跳过",
      "标签文件",
      ["txt", "csv", "json"]
    );
    setImportingCustom(true);
    try {
      const info = await api.importCustomOnnxModel(onnxPath, labelsPath);
      await onRefreshAi();
      onShowToast(`已导入自定义 ONNX 模型：${info.name}`);
    } catch (err) {
      onShowToast(`导入失败：${String(err)}`);
    } finally {
      setImportingCustom(false);
    }
  };

  const handleTestVlm = async () => {
    setTestingVlm(true);
    setVlmTestResult(null);
    try {
      const res = await api.fetchVlmModels(vlmProvider, vlmBaseUrl.trim(), vlmApiKey.trim());
      setVlmTestResult(res);
      if (res.ok && res.models.length > 0 && !res.models.includes(vlmModel)) {
        setVlmModel(res.models[0]);
      }
    } catch (err) {
      setVlmTestResult({ ok: false, message: String(err), models: [] });
    } finally {
      setTestingVlm(false);
    }
  };

  const handleSaveVlm = async () => {
    const patch: SettingsPatch = {
      vlmProvider,
      vlmBaseUrl: vlmBaseUrl.trim(),
      vlmModel: vlmModel.trim(),
    };
    if (vlmApiKey.trim()) {
      patch.vlmApiKey = vlmApiKey.trim();
    }
    await onUpdateSettings(patch);
    setVlmApiKey("");
    await onRefreshAi();
    onShowToast("本机视觉大模型配置已保存");
  };

  const badge = (ready: boolean, okText: string, offText: string) => (
    <span
      style={{
        fontSize: 11,
        fontWeight: 700,
        padding: "2px 8px",
        borderRadius: 999,
        background: ready ? "rgba(16,185,129,0.16)" : "rgba(148,163,184,0.16)",
        color: ready ? "#10b981" : "var(--text-muted)",
        border: ready ? "1px solid rgba(16,185,129,0.35)" : "1px solid var(--border)",
      }}
    >
      {ready ? okText : offText}
    </span>
  );

  return (
    <div className="page-wrap">
      {/* Layer 0 - Layer 4 Overview */}
      <div className="card-panel">
        <div className="card-panel-title">
          <span style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <Cpu size={16} /> 离线 AI 与视觉特征四层混合引擎
          </span>
          <div style={{ display: "flex", gap: 8 }}>
            <button className="btn" onClick={onRevealModelsDir}>
              <FolderOpen size={14} /> 打开模型目录
            </button>
            <button className="btn" onClick={() => void onRefreshAi()}>
              <RefreshCw size={14} /> 刷新状态
            </button>
          </div>
        </div>

        <div style={{ display: "grid", gridTemplateColumns: "repeat(2, minmax(0, 1fr))", gap: 12 }}>
          <div style={{ padding: 14, borderRadius: 12, background: "var(--surface-2)", border: "1px solid var(--border)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 6 }}>
              <strong style={{ fontSize: 13.5 }}>Layer 0 · 本地像素视觉特征（始终保留）</strong>
              {badge(aiStatus.visualEngineReady, "已就绪 · 毫秒级", "不可用")}
            </div>
            <div style={{ fontSize: 12, color: "var(--text-muted)", lineHeight: 1.55 }}>
              零模型依赖的纯像素统计：色相/饱和度分布、边缘线条密度、水平文字行峰值与肤色占比，在工作区可随时一键触发「离线视觉分析」。
            </div>
          </div>

          <div style={{ padding: 14, borderRadius: 12, background: "var(--surface-2)", border: "1px solid var(--border)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 6 }}>
              <strong style={{ fontSize: 13.5 }}>Layer 1 · Windows 10/11 原生离线 OCR</strong>
              {badge(aiStatus.windowsOcrAvailable, "原生可用", "非 Windows 环境")}
            </div>
            <div style={{ fontSize: 12, color: "var(--text-muted)", lineHeight: 1.55, marginBottom: 8 }}>
              直接调用系统内置 WinRT OCR 引擎识别中英文聊天截图、文档与表情包文字，零额外体积开销。
            </div>
            <label style={{ display: "inline-flex", alignItems: "center", gap: 6, fontSize: 12.5, cursor: "pointer" }}>
              <input
                type="checkbox"
                checked={settings.aiUseWindowsOcr}
                onChange={(e) => void onUpdateSettings({ aiUseWindowsOcr: e.target.checked })}
              />
              本地 AI 识别时启用 Windows 原生 OCR
            </label>
          </div>

          <div style={{ padding: 14, borderRadius: 12, background: "var(--surface-2)", border: "1px solid var(--border)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 6 }}>
              <strong style={{ fontSize: 13.5 }}>Layer 2/3 · 纯 Rust ONNX 神经网络（零 DLL）</strong>
              {badge(
                aiStatus.builtinFaceReady || aiStatus.builtinClassifierReady,
                `内置 ${(aiStatus.builtinFaceReady ? 1 : 0) + (aiStatus.builtinClassifierReady ? 1 : 0)}/2 · 扩展 ${(aiStatus.animeExtReady ? 1 : 0) + (aiStatus.ratingExtReady ? 1 : 0) + aiStatus.customOnnxCount}`,
                "待加载"
              )}
            </div>
            <div style={{ fontSize: 12, color: "var(--text-muted)", lineHeight: 1.55, marginBottom: 8 }}>
              内置 YuNet 人脸检测与 MobileNetV2 1000 类图像语义标签，并支持下载二次元/敏感度扩展模型及导入自定义 `.onnx` 模型。
            </div>
            <div style={{ display: "flex", gap: 14, flexWrap: "wrap", fontSize: 12.5 }}>
              <label style={{ display: "inline-flex", alignItems: "center", gap: 6, cursor: "pointer" }}>
                <input
                  type="checkbox"
                  checked={settings.aiUseOnnxBuiltin}
                  onChange={(e) => void onUpdateSettings({ aiUseOnnxBuiltin: e.target.checked })}
                />
                启用内置 ONNX
              </label>
              <label style={{ display: "inline-flex", alignItems: "center", gap: 6, cursor: "pointer" }}>
                <input
                  type="checkbox"
                  checked={settings.aiUseExtensionModels}
                  onChange={(e) => void onUpdateSettings({ aiUseExtensionModels: e.target.checked })}
                />
                启用扩展/自定义 ONNX
              </label>
            </div>
          </div>

          <div style={{ padding: 14, borderRadius: 12, background: "var(--surface-2)", border: "1px solid var(--border)" }}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 6 }}>
              <strong style={{ fontSize: 13.5 }}>Layer 4 · 本机视觉大模型（Ollama / LM Studio）</strong>
              {badge(settings.vlmEnabled, `已启用 · ${settings.vlmModel || "未选模型"}`, "按需开启")}
            </div>
            <div style={{ fontSize: 12, color: "var(--text-muted)", lineHeight: 1.55, marginBottom: 8 }}>
              连接你电脑上运行的 Qwen2.5-VL / MiniCPM-V / LLaVA，按你现有的真实分类列表直接给出精准分类建议与内容摘要。
            </div>
            <label style={{ display: "inline-flex", alignItems: "center", gap: 6, fontSize: 12.5, cursor: "pointer" }}>
              <input
                type="checkbox"
                checked={settings.vlmEnabled}
                onChange={(e) => void onUpdateSettings({ vlmEnabled: e.target.checked })}
              />
              点击「本地 AI 识别」时叠加本机视觉大模型
            </label>
          </div>
        </div>
      </div>

      {/* Built-in & Optional ONNX Model Catalog */}
      <div className="card-panel">
        <div className="card-panel-title" style={{ flexWrap: "wrap", gap: 10 }}>
          <span style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <Sparkles size={16} /> 本地 ONNX 模型库与扩展包（SHA-256 校验）
          </span>
          <div style={{ display: "flex", alignItems: "center", gap: 10, flexWrap: "wrap" }}>
            <label style={{ display: "inline-flex", alignItems: "center", gap: 6, fontSize: 12.5, color: "var(--text-muted)", cursor: "pointer" }}>
              <input
                type="checkbox"
                checked={settings.aiHfMirror}
                onChange={(e) => void onUpdateSettings({ aiHfMirror: e.target.checked })}
              />
              使用国内镜像加速 (hf-mirror.com)
            </label>
            <button className="btn" disabled={importingCustom} onClick={() => void handleImportCustomOnnx()}>
              <Upload size={14} /> {importingCustom ? "导入中…" : "导入自定义 .onnx"}
            </button>
          </div>
        </div>

        <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
          {models.map((m) => (
            <div
              key={m.id}
              style={{
                display: "flex",
                alignItems: "center",
                justifyContent: "space-between",
                gap: 14,
                padding: "12px 14px",
                borderRadius: 10,
                background: "var(--surface-2)",
                border: "1px solid var(--border)",
              }}
            >
              <div style={{ minWidth: 0 }}>
                <div style={{ fontWeight: 700, display: "flex", alignItems: "center", gap: 7, flexWrap: "wrap" }}>
                  <span>{m.name}</span>
                  <span className="nav-badge">
                    {m.category === "BUILTIN" ? "内置随包" : m.category === "CUSTOM" ? "自定义导入" : "可选扩展包"}
                  </span>
                  <span className="nav-badge">{m.sizeMb.toFixed(m.sizeMb < 1 ? 2 : 1)} MB</span>
                  {badge(m.installed, "已就绪", "未下载")}
                </div>
                <div style={{ fontSize: 12, color: "var(--text-muted)", marginTop: 3 }}>
                  {m.description}
                </div>
                <div style={{ fontSize: 11.5, color: "var(--text-muted)", opacity: 0.8, marginTop: 2 }}>
                  文件名：{m.filename}{m.activePath ? ` · 路径：${m.activePath}` : ""}
                </div>
              </div>
              <div style={{ display: "flex", gap: 6, flexShrink: 0 }}>
                {!m.installed && m.downloadUrlHf && (
                  <button
                    className="btn btn-primary"
                    disabled={downloadingId !== null}
                    onClick={() => void handleDownloadModel(m)}
                  >
                    <Download size={14} />
                    {downloadingId === m.id ? "下载校验中…" : "一键下载"}
                  </button>
                )}
                {m.installed && !m.builtin && (
                  <button className="btn btn-danger" onClick={() => void handleDeleteModel(m)} title="删除已下载模型">
                    <Trash2 size={14} /> 删除
                  </button>
                )}
              </div>
            </div>
          ))}
        </div>
      </div>

      {/* Local Vision LLM Configuration (Ollama / LM Studio / OpenAI-Compatible) */}
      <div className="card-panel">
        <div className="card-panel-title" style={{ flexWrap: "wrap", gap: 10 }}>
          <span>本机视觉大模型接口配置（Ollama / LM Studio / OpenAI 兼容）</span>
          <div style={{ display: "flex", gap: 6 }}>
            <button
              className="btn"
              onClick={() => {
                setVlmProvider("OLLAMA");
                setVlmBaseUrl("http://127.0.0.1:11434");
                setVlmModel("qwen2.5vl:7b");
              }}
            >
              预设：Ollama 本机
            </button>
            <button
              className="btn"
              onClick={() => {
                setVlmProvider("OPENAI_COMPAT");
                setVlmBaseUrl("http://127.0.0.1:1234/v1");
                setVlmModel("qwen2.5-vl-7b-instruct");
              }}
            >
              预设：LM Studio 本机
            </button>
          </div>
        </div>

        <div style={{ display: "grid", gridTemplateColumns: "180px 1fr 1fr", gap: 12, marginBottom: 12 }}>
          <div className="field-group">
            <label className="field-label">协议类型</label>
            <select
              className="select"
              value={vlmProvider}
              onChange={(e) => setVlmProvider(e.target.value)}
            >
              <option value="OLLAMA">Ollama 原生 (/api/chat)</option>
              <option value="OPENAI_COMPAT">OpenAI 兼容 (/chat/completions)</option>
            </select>
          </div>

          <div className="field-group">
            <label className="field-label">服务地址 Base URL</label>
            <input
              className="input"
              value={vlmBaseUrl}
              onChange={(e) => setVlmBaseUrl(e.target.value)}
              placeholder="http://127.0.0.1:11434"
            />
          </div>

          <div className="field-group">
            <label className="field-label">视觉模型名称</label>
            <input
              className="input"
              list="vlm-discovered-models"
              value={vlmModel}
              onChange={(e) => setVlmModel(e.target.value)}
              placeholder="例如 qwen2.5vl:7b / minicpm-v"
            />
            {vlmTestResult && vlmTestResult.models.length > 0 && (
              <datalist id="vlm-discovered-models">
                {vlmTestResult.models.map((m) => (
                  <option key={m} value={m} />
                ))}
              </datalist>
            )}
          </div>
        </div>

        <div style={{ display: "grid", gridTemplateColumns: "1fr auto", gap: 12, alignItems: "end", marginBottom: 12 }}>
          <div className="field-group">
            <label className="field-label">
              API Key（本机 Ollama / LM Studio 留空即可{settings.hasVlmApiKey ? " · 已保存密钥" : ""}）
            </label>
            <input
              className="input"
              type="password"
              value={vlmApiKey}
              onChange={(e) => setVlmApiKey(e.target.value)}
              placeholder={settings.hasVlmApiKey ? "留空保持现有密钥不变，输入新值可覆盖" : "可选：仅当服务需要鉴权时填写"}
            />
          </div>
          <div style={{ display: "flex", gap: 8 }}>
            <button className="btn" disabled={testingVlm} onClick={() => void handleTestVlm()}>
              <RefreshCw size={14} /> {testingVlm ? "连接中…" : "拉取模型 & 测试连接"}
            </button>
            <button className="btn btn-primary" onClick={() => void handleSaveVlm()}>
              保存配置
            </button>
          </div>
        </div>

        <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", flexWrap: "wrap", gap: 8, fontSize: 12 }}>
          <span style={{ color: isLocalhost ? "#10b981" : "#f59e0b", fontWeight: 600 }}>
            {isLocalhost
              ? "✓ 当前为本机回环地址（127.0.0.1 / localhost），图片缩略图完全在本机处理，绝不上传外网。"
              : "⚠ 当前填写的不是本机地址，启用后分析图片的缩放副本将发送至该地址，请注意隐私边界。"}
          </span>
          {vlmTestResult && (
            <span style={{ color: vlmTestResult.ok ? "#10b981" : "var(--danger)", fontWeight: 600 }}>
              {vlmTestResult.ok ? "✓ " : "✕ "}
              {vlmTestResult.message}
            </span>
          )}
        </div>

        {vlmTestResult && vlmTestResult.models.length > 0 && (
          <div style={{ marginTop: 10, display: "flex", gap: 6, flexWrap: "wrap", alignItems: "center" }}>
            <span style={{ fontSize: 12, color: "var(--text-muted)" }}>已发现本机模型（点击选用）：</span>
            {vlmTestResult.models.slice(0, 12).map((m) => (
              <button
                key={m}
                className={`chip ${vlmModel === m ? "active" : ""}`}
                onClick={() => setVlmModel(m)}
              >
                {m}
              </button>
            ))}
          </div>
        )}
      </div>
    </div>
  );
};

export const TrashView: React.FC<{
  entries: TrashEntry[];
  mediaBaseUrl: string;
  mediaToken: string;
  discreetMode: boolean;
  onRestore: (ids: string[]) => void;
  onEmpty: (ids: string[]) => void;
}> = ({ entries, mediaBaseUrl, mediaToken, discreetMode, onRestore, onEmpty }) => (
  <div className="page-wrap">
    <div className="card-panel">
      <div className="card-panel-title">
        <span>待删除回收站（{entries.length} 项）</span>
        <div style={{ display: "flex", gap: 8 }}>
          <button className="btn" disabled={entries.length === 0} onClick={() => onRestore([])}>
            <RotateCcw size={14} /> 全部原路还原
          </button>
          <button className="btn btn-danger" disabled={entries.length === 0} onClick={() => onEmpty([])}>
            <Trash2 size={14} /> 永久清空回收站
          </button>
        </div>
      </div>
      {entries.length === 0 ? (
        <div className="drop-hint">回收站为空，标记删除的文件会先安全暂存在 .Rayline_Trash 中。</div>
      ) : (
        <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
          {entries.map((entry) => (
            <div
              key={entry.id}
              style={{
                display: "flex",
                alignItems: "center",
                gap: 12,
                padding: 10,
                borderRadius: 10,
                background: "var(--surface-2)",
                border: "1px solid var(--border)",
              }}
            >
              <img
                src={buildThumbUrl(mediaBaseUrl, mediaToken, entry.trashPath)}
                alt={entry.fileName}
                className={discreetMode ? "discreet-blur" : ""}
                style={{ width: 54, height: 42, objectFit: "cover", borderRadius: 6, background: "#090d18" }}
              />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontWeight: 600, overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                  {entry.fileName}
                </div>
                <div style={{ fontSize: 11.5, color: "var(--text-muted)", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap" }}>
                  原位置：{entry.originalPath} · {formatBytes(entry.sizeBytes)}
                </div>
              </div>
              <button className="btn" onClick={() => onRestore([entry.id])}>还原</button>
              <button className="btn btn-danger" onClick={() => onEmpty([entry.id])}>彻底删除</button>
            </div>
          ))}
        </div>
      )}
    </div>
  </div>
);

export const HistoryView: React.FC<{
  records: OperationRecord[];
  onUndoBatch: (batchId: string) => void;
}> = ({ records, onUndoBatch }) => {
  const grouped = React.useMemo(() => {
    const map = new Map<string, OperationRecord[]>();
    for (const r of records) {
      const list = map.get(r.batchId) ?? [];
      list.push(r);
      map.set(r.batchId, list);
    }
    return Array.from(map.entries());
  }, [records]);

  return (
    <div className="page-wrap">
      <div className="card-panel">
        <div className="card-panel-title">
          <span>操作历史与整批撤销（共 {grouped.length} 个批次）</span>
        </div>
        {grouped.length === 0 ? (
          <div className="drop-hint">暂无文件整理记录。</div>
        ) : (
          <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
            {grouped.map(([batchId, ops]) => {
              const first = ops[0];
              const allUndone = ops.every((o) => o.undone);
              return (
                <div
                  key={batchId}
                  style={{
                    display: "flex",
                    alignItems: "center",
                    justifyContent: "space-between",
                    gap: 12,
                    padding: "11px 14px",
                    borderRadius: 10,
                    background: "var(--surface-2)",
                    border: "1px solid var(--border)",
                    opacity: allUndone ? 0.55 : 1,
                  }}
                >
                  <div>
                    <div style={{ fontWeight: 700 }}>
                      {first.label} · {ops.length} 项 {allUndone ? "（已撤销）" : ""}
                    </div>
                    <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
                      {new Date(first.timestampMs).toLocaleString()} · 示例：{first.sourcePath.split(/[\\/]/).pop()}
                    </div>
                  </div>
                  <button
                    className="btn"
                    disabled={allUndone}
                    onClick={() => onUndoBatch(batchId)}
                  >
                    <RotateCcw size={14} /> 整批撤销
                  </button>
                </div>
              );
            })}
          </div>
        )}
      </div>
    </div>
  );
};

export const PrivacyView: React.FC<{
  settings: PublicSettings;
  onUpdateSettings: (patch: Partial<PublicSettings>) => void;
  onSetPin: (pin: string) => Promise<void>;
  onClearPin: () => Promise<void>;
  onSetSecurityQuestion: (q: string, a: string) => Promise<void>;
  onGenerateRecoveryCode: () => Promise<string>;
}> = ({
  settings,
  onUpdateSettings,
  onSetPin,
  onClearPin,
  onSetSecurityQuestion,
  onGenerateRecoveryCode,
}) => {
  const [pinInput, setPinInput] = useState("");
  const [qText, setQText] = useState(settings.securityQuestion || "");
  const [aText, setAText] = useState("");
  const [latestCode, setLatestCode] = useState<string | null>(null);
  const [copied, setCopied] = useState(false);

  return (
    <div className="page-wrap">
      <div className="card-panel">
        <div className="card-panel-title">
          <span style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <Shield size={16} /> 隐私防护与文件安全策略
          </span>
        </div>

        <div className="setting-row">
          <div>
            <div style={{ fontWeight: 600 }}>防社死模糊遮罩（老板键 B）</div>
            <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
              开启后所有缩略图与大图自动高斯模糊，精分模式按住空格或鼠标可临时偷看
            </div>
          </div>
          <input
            type="checkbox"
            checked={settings.discreetMode}
            onChange={(e) => onUpdateSettings({ discreetMode: e.target.checked })}
          />
        </div>

        <div className="setting-row">
          <div>
            <div style={{ fontWeight: 600 }}>敏感分类名称伪装</div>
            <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
              将标为私密的分类名称替换为伪装名（如「私密收藏」→「系统归档」）
            </div>
          </div>
          <input
            type="checkbox"
            checked={settings.disguisePrivateNames}
            onChange={(e) => onUpdateSettings({ disguisePrivateNames: e.target.checked })}
          />
        </div>

        <div className="setting-row">
          <div>
            <div style={{ fontWeight: 600 }}>默认同名文件冲突策略</div>
            <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
              目标目录已存在同名文件时的默认处理方式
            </div>
          </div>
          <select
            className="select"
            value={settings.conflictPolicy}
            onChange={(e) => onUpdateSettings({ conflictPolicy: e.target.value as ConflictPolicy })}
          >
            <option value="AUTO_RENAME">自动重命名（推荐）</option>
            <option value="SKIP">跳过</option>
            <option value="OVERWRITE">覆盖</option>
          </select>
        </div>
      </div>

      <div className="card-panel">
        <div className="card-panel-title">
          <span style={{ display: "flex", alignItems: "center", gap: 8 }}>
            <Lock size={16} /> 4 位隐私密码与双重忘记密码找回
          </span>
          <span className="nav-badge">{settings.hasPin ? "已开启密码保护" : "未设置密码"}</span>
        </div>

        <div style={{ display: "flex", gap: 8, alignItems: "center", marginBottom: 12 }}>
          <input
            className="input"
            type="password"
            maxLength={4}
            value={pinInput}
            onChange={(e) => setPinInput(e.target.value.replace(/\D/g, ""))}
            placeholder={settings.hasPin ? "输入新 4 位密码以修改" : "设置 4 位数字密码"}
            style={{ width: 220 }}
          />
          <button
            className="btn btn-primary"
            disabled={pinInput.length !== 4}
            onClick={async () => {
              await onSetPin(pinInput);
              setPinInput("");
            }}
          >
            {settings.hasPin ? "修改密码" : "设置密码"}
          </button>
          {settings.hasPin && (
            <button className="btn btn-danger" onClick={() => void onClearPin()}>
              清除密码
            </button>
          )}
        </div>

        {settings.hasPin && (
          <div className="setting-row">
            <div>
              <div style={{ fontWeight: 600 }}>启动折光归序时要求验证密码</div>
              <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
                每次打开电脑版客户端先输入 4 位密码才能进入
              </div>
            </div>
            <input
              type="checkbox"
              checked={settings.appLockOnLaunch}
              onChange={(e) => onUpdateSettings({ appLockOnLaunch: e.target.checked })}
            />
          </div>
        )}

        <div style={{ display: "grid", gridTemplateColumns: "1fr 1fr", gap: 14, marginTop: 14 }}>
          <div style={{ padding: 14, borderRadius: 12, background: "var(--surface-2)", border: "1px solid var(--border)", display: "flex", flexDirection: "column", gap: 8 }}>
            <div style={{ fontWeight: 700, display: "flex", alignItems: "center", gap: 6 }}>
              <KeyRound size={15} /> 找回方式一：密保问题
              {settings.hasSecurityQuestion && <span className="nav-badge">已设置</span>}
            </div>
            <input
              className="input"
              value={qText}
              onChange={(e) => setQText(e.target.value)}
              placeholder="例如：我最喜欢的动漫角色？"
            />
            <input
              className="input"
              value={aText}
              onChange={(e) => setAText(e.target.value)}
              placeholder="密保答案（加盐 SHA-256 哈希存储）"
            />
            <button
              className="btn"
              disabled={qText.trim().length < 2 || !aText.trim()}
              onClick={async () => {
                await onSetSecurityQuestion(qText, aText);
                setAText("");
              }}
            >
              保存密保问题
            </button>
          </div>

          <div style={{ padding: 14, borderRadius: 12, background: "var(--surface-2)", border: "1px solid var(--border)", display: "flex", flexDirection: "column", gap: 8 }}>
            <div style={{ fontWeight: 700, display: "flex", alignItems: "center", gap: 6 }}>
              <Shield size={15} /> 找回方式二：12 位备用恢复码
              {settings.hasRecoveryCode && <span className="nav-badge">已生成</span>}
            </div>
            <div style={{ fontSize: 12, color: "var(--text-muted)" }}>
              可与密保同时开启，忘密码时完成任一验证即可无损重置密码。
            </div>
            {latestCode && (
              <div style={{ display: "flex", alignItems: "center", justifyContent: "space-between", padding: "8px 12px", borderRadius: 8, background: "var(--accent-soft)", fontFamily: "ui-monospace, Consolas, monospace", fontWeight: 700, fontSize: 15 }}>
                <span>{latestCode}</span>
                <button
                  className="btn btn-icon"
                  onClick={() => {
                    void navigator.clipboard.writeText(latestCode);
                    setCopied(true);
                    setTimeout(() => setCopied(false), 1800);
                  }}
                >
                  {copied ? <Check size={14} /> : <Copy size={14} />}
                </button>
              </div>
            )}
            <button
              className="btn"
              onClick={async () => {
                const c = await onGenerateRecoveryCode();
                setLatestCode(c);
              }}
            >
              {settings.hasRecoveryCode ? "重新生成 12 位恢复码" : "生成 12 位恢复码"}
            </button>
          </div>
        </div>
      </div>
    </div>
  );
};

export const AppearanceView: React.FC<{
  settings: PublicSettings;
  onUpdateSettings: (patch: Partial<PublicSettings>) => void;
  onPickBackground: (path: string) => Promise<void>;
  onClearBackground: () => Promise<void>;
}> = ({ settings, onUpdateSettings, onPickBackground, onClearBackground }) => (
  <div className="page-wrap">
    <div className="card-panel">
      <div className="card-panel-title">
        <span>浅色 / 深色模式</span>
      </div>
      <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
        {[
          ["DARK", "深色模式"],
          ["LIGHT", "浅色模式"],
          ["SYSTEM", "跟随系统"],
          ["AUTO_BG", "随背景明暗自动优化"],
        ].map(([mode, label]) => (
          <button
            key={mode}
            className={`btn ${settings.themeMode === mode ? "btn-primary" : ""}`}
            onClick={() => onUpdateSettings({ themeMode: mode })}
          >
            {label}
          </button>
        ))}
      </div>
    </div>

    <div className="card-panel">
      <div className="card-panel-title">
        <span>自定义背景图与智能取色</span>
        <div style={{ display: "flex", gap: 8 }}>
          <button
            className="btn btn-primary"
            onClick={async () => {
              const picked = await pickImageDialog("选择自定义背景图片");
              if (picked) await onPickBackground(picked);
            }}
          >
            <ImageIcon size={15} /> 选择背景图片
          </button>
          {settings.hasBgImage && (
            <button className="btn btn-danger" onClick={() => void onClearBackground()}>
              恢复纯色
            </button>
          )}
        </div>
      </div>

      {settings.bgExtractedPalette.length > 0 && (
        <div style={{ marginBottom: 14 }}>
          <div className="field-label" style={{ marginBottom: 8 }}>
            从背景自动提取的和谐主题色（推荐{settings.bgIsDarkRecommended ? "深色" : "浅色"}字色模式）
          </div>
          <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
            {settings.bgExtractedPalette.map((hex) => (
              <button
                key={hex}
                className={`swatch-dot ${settings.accentHex.toUpperCase() === hex.toUpperCase() ? "active" : ""}`}
                style={{ background: hex }}
                onClick={() => onUpdateSettings({ accentHex: hex })}
                title={hex}
              />
            ))}
          </div>
        </div>
      )}

      {settings.hasBgImage && (
        <div style={{ display: "grid", gridTemplateColumns: "repeat(3, 1fr)", gap: 16, marginBottom: 16 }}>
          <div className="field-group">
            <label className="field-label">防反差遮罩强度：{Math.round(settings.bgScrimAlpha * 100)}%</label>
            <input
              type="range"
              min={0.1}
              max={0.85}
              step={0.02}
              value={settings.bgScrimAlpha}
              onChange={(e) => onUpdateSettings({ bgScrimAlpha: parseFloat(e.target.value) })}
            />
          </div>
          <div className="field-group">
            <label className="field-label">背景模糊度：{Math.round(settings.bgBlurPx)} px</label>
            <input
              type="range"
              min={0}
              max={28}
              step={1}
              value={settings.bgBlurPx}
              onChange={(e) => onUpdateSettings({ bgBlurPx: parseFloat(e.target.value) })}
            />
          </div>
          <div className="field-group">
            <label className="field-label">卡片毛玻璃不透明度：{Math.round(settings.cardOpacity * 100)}%</label>
            <input
              type="range"
              min={0.55}
              max={0.98}
              step={0.02}
              value={settings.cardOpacity}
              onChange={(e) => onUpdateSettings({ cardOpacity: parseFloat(e.target.value) })}
            />
          </div>
        </div>
      )}

      <div className="field-label" style={{ marginBottom: 8 }}>精选预设主题色</div>
      <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
        {ACCENT_PRESETS.map((p) => (
          <button
            key={p.hex}
            className={`swatch-dot ${settings.accentHex.toUpperCase() === p.hex.toUpperCase() ? "active" : ""}`}
            style={{ background: p.hex }}
            onClick={() => onUpdateSettings({ accentHex: p.hex })}
            title={p.name}
          />
        ))}
      </div>
    </div>
  </div>
);

export const AboutView: React.FC<{
  version: string;
  settings: PublicSettings;
  checkingUpdate: boolean;
  updateResult: UpdateCheckResult | null;
  onCheckUpdate: () => void;
}> = ({ version, settings, checkingUpdate, updateResult, onCheckUpdate }) => {
  const [legalTab, setLegalTab] = useState<"agreement" | "privacy" | "disclaimer">("agreement");

  return (
    <div className="page-wrap">
      <div className="card-panel" style={{ display: "flex", alignItems: "center", justifyContent: "space-between", gap: 16 }}>
        <div style={{ display: "flex", alignItems: "center", gap: 16 }}>
          <RaylineLogo size={62} radius={16} />
          <div>
            <div style={{ fontSize: 20, fontWeight: 800 }}>折光归序 · Rayline 电脑版</div>
            <div style={{ fontSize: 13, color: "var(--accent)", fontWeight: 600 }}>
              版本 v{version} · {settings.isPortableMode ? "免安装便携模式" : "标准安装模式"}
            </div>
            <div style={{ fontSize: 12, color: "var(--text-muted)", marginTop: 2 }}>
              本地数据目录：{settings.dataDir}
            </div>
          </div>
        </div>
        <div style={{ display: "flex", gap: 8 }}>
          <button className="btn btn-primary" disabled={checkingUpdate} onClick={onCheckUpdate}>
            <RefreshCw size={15} /> {checkingUpdate ? "检测中…" : "检查新版本"}
          </button>
          <button className="btn" onClick={() => void openExternalLink(RELEASES_URL)}>
            发布历史 <ExternalLink size={14} />
          </button>
        </div>
      </div>

      {updateResult && (
        <div className="card-panel">
          {updateResult.status === "UPDATE_AVAILABLE" ? (
            <div style={{ display: "flex", flexDirection: "column", gap: 10 }}>
              <div style={{ fontWeight: 700, fontSize: 15, color: "var(--accent)" }}>
                发现新版本 {updateResult.latestTag}（当前 v{updateResult.currentVersion}）
              </div>
              <pre style={{ whiteSpace: "pre-wrap", fontFamily: "inherit", fontSize: 12.5, color: "var(--text-muted)", maxHeight: 160, overflowY: "auto" }}>
                {updateResult.releaseNotes}
              </pre>
              <div style={{ display: "flex", gap: 8, flexWrap: "wrap" }}>
                {updateResult.windowsInstallerUrl && (
                  <button className="btn btn-primary" onClick={() => void openExternalLink(updateResult.windowsInstallerUrl!)}>
                    <Download size={14} /> 下载 Windows 安装包 ({updateResult.windowsInstallerName})
                  </button>
                )}
                {updateResult.windowsPortableUrl && (
                  <button className="btn" onClick={() => void openExternalLink(updateResult.windowsPortableUrl!)}>
                    <Download size={14} /> 下载便携免安装版 ({updateResult.windowsPortableName})
                  </button>
                )}
                {updateResult.releasePageUrl && (
                  <button className="btn" onClick={() => void openExternalLink(updateResult.releasePageUrl!)}>
                    前往 Release 页面 <ExternalLink size={14} />
                  </button>
                )}
              </div>
            </div>
          ) : updateResult.status === "UP_TO_DATE" ? (
            <div style={{ color: "var(--success)", fontWeight: 600 }}>
              ✓ 当前已是最新版本（v{updateResult.currentVersion}，最新标签 {updateResult.latestTag}）
            </div>
          ) : (
            <div style={{ color: "var(--danger)", fontWeight: 600 }}>{updateResult.errorMessage}</div>
          )}
        </div>
      )}

      <div className="card-panel">
        <div className="card-panel-title"><span>开源仓库与作者信息</span></div>
        <div style={{ display: "flex", gap: 10, flexWrap: "wrap" }}>
          <button className="btn" onClick={() => void openExternalLink(REPO_URL)}>
            GitHub 项目仓库 (UID000000001/Rayline) <ExternalLink size={14} />
          </button>
          <button className="btn" onClick={() => void openExternalLink(AUTHOR_URL)}>
            作者主页 (UID000000001) <ExternalLink size={14} />
          </button>
          <button className="btn" onClick={() => void openExternalLink(ISSUES_URL)}>
            问题反馈 (Issues) <ExternalLink size={14} />
          </button>
        </div>
      </div>

      <div className="card-panel">
        <div className="card-panel-title">
          <span>用户协议、隐私政策与免责声明</span>
          <div style={{ display: "flex", gap: 6 }}>
            {[
              ["agreement", "用户协议"],
              ["privacy", "隐私政策"],
              ["disclaimer", "重要免责声明"],
            ].map(([k, lbl]) => (
              <button
                key={k}
                className={`chip ${legalTab === k ? "active" : ""}`}
                onClick={() => setLegalTab(k as typeof legalTab)}
              >
                {lbl}
              </button>
            ))}
          </div>
        </div>
        <pre
          style={{
            whiteSpace: "pre-wrap",
            fontFamily: "inherit",
            fontSize: 12.5,
            lineHeight: 1.65,
            color: "var(--text-muted)",
            background: "var(--surface-2)",
            padding: 14,
            borderRadius: 10,
          }}
        >
          {LEGAL_TEXTS[legalTab]}
        </pre>
      </div>
    </div>
  );
};
