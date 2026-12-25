import React, { useState } from "react";
import {
  Check,
  Copy,
  Download,
  ExternalLink,
  FolderOpen,
  Image as ImageIcon,
  KeyRound,
  Lock,
  Plus,
  RefreshCw,
  RotateCcw,
  Shield,
  Trash2,
} from "lucide-react";
import { buildThumbUrl, openExternalLink, pickImageDialog } from "../api";
import {
  ACCENT_PRESETS,
  AUTHOR_URL,
  ISSUES_URL,
  LEGAL_TEXTS,
  RELEASES_URL,
  REPO_URL,
  formatBytes,
  type CategoryTarget,
  type ConflictPolicy,
  type OperationRecord,
  type PublicSettings,
  type TrashEntry,
  type UpdateCheckResult,
} from "../types";
import { RaylineLogo } from "./RaylineLogo";

export const CategoriesView: React.FC<{
  categories: CategoryTarget[];
  disguisePrivateNames: boolean;
  onAdd: () => void;
  onEdit: (cat: CategoryTarget) => void;
  onDelete: (id: string) => void;
  onReveal: (path: string) => void;
}> = ({ categories, disguisePrivateNames, onAdd, onEdit, onDelete, onReveal }) => (
  <div className="page-wrap">
    <div className="card-panel">
      <div className="card-panel-title">
        <span>分类目标管理（{categories.length} 个分类）</span>
        <button className="btn btn-primary" onClick={onAdd}>
          <Plus size={15} /> 新建分类
        </button>
      </div>
      <div style={{ display: "flex", flexDirection: "column", gap: 8 }}>
        {categories.map((cat) => (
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
                <div style={{ fontWeight: 700, display: "flex", alignItems: "center", gap: 8 }}>
                  <span>{disguisePrivateNames && cat.isPrivate ? cat.disguisedName : cat.name}</span>
                  {cat.hotkey && <span className="nav-badge">快捷键 {cat.hotkey}</span>}
                  {cat.gestureDirection && <span className="nav-badge">四向 {cat.gestureDirection}</span>}
                  {cat.createNoMedia && <span className="nav-badge">.nomedia</span>}
                  {cat.isPrivate && <span className="nav-badge">私密</span>}
                </div>
                <div
                  style={{
                    fontSize: 12,
                    color: "var(--text-muted)",
                    overflow: "hidden",
                    textOverflow: "ellipsis",
                    whiteSpace: "nowrap",
                  }}
                >
                  {cat.targetPath}
                </div>
              </div>
            </div>
            <div style={{ display: "flex", gap: 6, flexShrink: 0 }}>
              <button className="btn" onClick={() => onReveal(cat.targetPath)} title="打开目录">
                <FolderOpen size={14} />
              </button>
              <button className="btn" onClick={() => onEdit(cat)}>编辑</button>
              <button className="btn btn-danger" onClick={() => onDelete(cat.id)}>
                <Trash2 size={14} />
              </button>
            </div>
          </div>
        ))}
      </div>
    </div>
  </div>
);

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
