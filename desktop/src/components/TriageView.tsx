import React, { useEffect, useRef, useState } from "react";
import {
  ArrowLeft,
  ChevronLeft,
  ChevronRight,
  Compass,
  Eye,
  EyeOff,
  FolderInput,
  FolderOpen,
  Maximize2,
  RotateCcw,
  Trash2,
  Volume2,
  VolumeX,
  X,
} from "lucide-react";
import { buildMediaUrl } from "../api";
import {
  BUCKET_META,
  formatBytes,
  formatDuration,
  type CategoryTarget,
  type MediaItem,
} from "../types";

interface TriageViewProps {
  items: MediaItem[];
  startIndex: number;
  categories: CategoryTarget[];
  mediaBaseUrl: string;
  mediaToken: string;
  discreetMode: boolean;
  disguisePrivateNames: boolean;
  fourWayMode: boolean;
  onToggleDiscreet: () => void;
  onToggleFourWay: () => void;
  onCategorize: (path: string, categoryId: string) => Promise<void>;
  onTrash: (path: string) => Promise<void>;
  onOpenCrossFolder: (paths: string[]) => void;
  onRevealFile: (path: string) => void;
  onUndoLast: () => void;
  onClose: () => void;
}

export const TriageView: React.FC<TriageViewProps> = ({
  items,
  startIndex,
  categories,
  mediaBaseUrl,
  mediaToken,
  discreetMode,
  disguisePrivateNames,
  fourWayMode,
  onToggleDiscreet,
  onToggleFourWay,
  onCategorize,
  onTrash,
  onOpenCrossFolder,
  onRevealFile,
  onUndoLast,
  onClose,
}) => {
  const [index, setIndex] = useState(Math.min(startIndex, Math.max(0, items.length - 1)));
  const [scale, setScale] = useState(1);
  const [pan, setPan] = useState({ x: 0, y: 0 });
  const [dragging, setDragging] = useState(false);
  const [peeking, setPeeking] = useState(false);
  const [muted, setMuted] = useState(true);
  const [playbackRate, setPlaybackRate] = useState(1);
  const dragOrigin = useRef({ x: 0, y: 0, px: 0, py: 0 });
  const videoRef = useRef<HTMLVideoElement | null>(null);

  const safeIndex = Math.min(index, Math.max(0, items.length - 1));
  const current = items[safeIndex];

  // Reset zoom/pan when switching file
  useEffect(() => {
    setScale(1);
    setPan({ x: 0, y: 0 });
    setPeeking(false);
  }, [current?.path]);

  // Preload next 3 images for instant switching
  useEffect(() => {
    for (let offset = 1; offset <= 3; offset++) {
      const next = items[safeIndex + offset];
      if (next && next.mediaType !== "VIDEO") {
        const img = new Image();
        img.src = buildMediaUrl(mediaBaseUrl, mediaToken, next.path);
      }
    }
  }, [safeIndex, items, mediaBaseUrl, mediaToken]);

  useEffect(() => {
    if (videoRef.current) {
      videoRef.current.playbackRate = playbackRate;
    }
  }, [playbackRate, current?.path]);

  const catForDirection = (dir: string) =>
    categories.find((c) => c.gestureDirection === dir);

  const displayName = (c: CategoryTarget) =>
    disguisePrivateNames && c.isPrivate ? c.disguisedName : c.name;

  // Desktop keyboard triage shortcuts
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.target instanceof HTMLInputElement || e.target instanceof HTMLTextAreaElement) return;
      if (!current) {
        if (e.key === "Escape") onClose();
        return;
      }

      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === "z") {
        e.preventDefault();
        onUndoLast();
        return;
      }

      if (e.key === "Escape") {
        e.preventDefault();
        onClose();
        return;
      }

      if (e.key.toLowerCase() === "b") {
        e.preventDefault();
        onToggleDiscreet();
        return;
      }

      if (e.key.toLowerCase() === "f") {
        e.preventDefault();
        setScale((s) => (s > 1.05 ? 1 : 2));
        setPan({ x: 0, y: 0 });
        return;
      }

      if (e.key.toLowerCase() === "m") {
        e.preventDefault();
        onOpenCrossFolder([current.path]);
        return;
      }

      if (e.key === "Delete" || e.key === "Backspace") {
        e.preventDefault();
        void onTrash(current.path);
        return;
      }

      if (e.key === " ") {
        e.preventDefault();
        if (discreetMode) {
          setPeeking(true);
        } else if (videoRef.current) {
          if (videoRef.current.paused) void videoRef.current.play();
          else videoRef.current.pause();
        }
        return;
      }

      // Hotkeys 1..9 and 0 map directly to categories
      if (/^[0-9]$/.test(e.key) && !e.ctrlKey && !e.altKey) {
        const target = categories.find((c) => c.hotkey === e.key);
        if (target) {
          e.preventDefault();
          void onCategorize(current.path, target.id);
          return;
        }
      }

      // Arrow keys: 4-way classify when fourWayMode ON, else navigate prev/next
      if (fourWayMode) {
        if (e.key === "ArrowUp" || e.key.toLowerCase() === "w") {
          const c = catForDirection("UP");
          if (c) {
            e.preventDefault();
            void onCategorize(current.path, c.id);
          }
          return;
        }
        if (e.key === "ArrowRight" || e.key.toLowerCase() === "d") {
          const c = catForDirection("RIGHT");
          if (c) {
            e.preventDefault();
            void onCategorize(current.path, c.id);
          }
          return;
        }
        if (e.key === "ArrowLeft" || e.key.toLowerCase() === "a") {
          const c = catForDirection("LEFT");
          if (c) {
            e.preventDefault();
            void onCategorize(current.path, c.id);
          }
          return;
        }
        if (e.key === "ArrowDown" || e.key.toLowerCase() === "s") {
          e.preventDefault();
          const c = catForDirection("DOWN");
          if (c) void onCategorize(current.path, c.id);
          else void onTrash(current.path);
          return;
        }
      } else {
        if (e.key === "ArrowLeft" || e.key.toLowerCase() === "a") {
          e.preventDefault();
          setIndex((i) => Math.max(0, i - 1));
          return;
        }
        if (e.key === "ArrowRight" || e.key.toLowerCase() === "d") {
          e.preventDefault();
          setIndex((i) => Math.min(items.length - 1, i + 1));
          return;
        }
      }
    };

    const onKeyUp = (e: KeyboardEvent) => {
      if (e.key === " " && discreetMode) {
        setPeeking(false);
      }
    };

    window.addEventListener("keydown", onKeyDown);
    window.addEventListener("keyup", onKeyUp);
    return () => {
      window.removeEventListener("keydown", onKeyDown);
      window.removeEventListener("keyup", onKeyUp);
    };
  }, [current, categories, items.length, fourWayMode, discreetMode]);

  const handleWheel = (e: React.WheelEvent) => {
    if (!current || current.mediaType === "VIDEO") return;
    e.preventDefault();
    const factor = e.deltaY < 0 ? 1.16 : 0.86;
    setScale((prev) => {
      const next = Math.min(5, Math.max(1, prev * factor));
      if (next <= 1.01) setPan({ x: 0, y: 0 });
      return next;
    });
  };

  const handlePointerDown = (e: React.PointerEvent) => {
    if (discreetMode) {
      setPeeking(true);
    }
    if (scale <= 1.02) return;
    setDragging(true);
    dragOrigin.current = { x: e.clientX, y: e.clientY, px: pan.x, py: pan.y };
  };

  const handlePointerMove = (e: React.PointerEvent) => {
    if (!dragging) return;
    const dx = e.clientX - dragOrigin.current.x;
    const dy = e.clientY - dragOrigin.current.y;
    setPan({ x: dragOrigin.current.px + dx, y: dragOrigin.current.py + dy });
  };

  const handlePointerUp = () => {
    setDragging(false);
    if (discreetMode) setPeeking(false);
  };

  const seekVideo = (deltaSec: number) => {
    const v = videoRef.current;
    if (!v) return;
    v.currentTime = Math.max(0, Math.min(v.duration || 0, v.currentTime + deltaSec));
  };

  if (!current) {
    return (
      <div className="triage-overlay" style={{ alignItems: "center", justifyContent: "center", gap: 16 }}>
        <div style={{ fontSize: 22, fontWeight: 700 }}>当前筛选列表已全部整理完成！</div>
        <button className="btn btn-primary" onClick={onClose}>
          <ArrowLeft size={16} /> 返回文件网格
        </button>
      </div>
    );
  }

  const mediaUrl = buildMediaUrl(mediaBaseUrl, mediaToken, current.path);
  const shouldBlur = discreetMode && !peeking;
  const bucketInfo = BUCKET_META[current.bucket];

  return (
    <div className="triage-overlay">
      {/* Top HUD */}
      <div className="triage-topbar">
        <div style={{ display: "flex", alignItems: "center", gap: 10, minWidth: 0 }}>
          <button className="btn" onClick={onClose} title="返回网格 (Esc)">
            <ArrowLeft size={15} /> 返回
          </button>
          <span
            style={{
              padding: "3px 10px",
              borderRadius: 999,
              background: "rgba(255,255,255,0.1)",
              fontWeight: 700,
              fontSize: 12,
            }}
          >
            {safeIndex + 1} / {items.length}
          </span>
          <span
            style={{
              padding: "3px 9px",
              borderRadius: 6,
              background: bucketInfo.color,
              color: "#fff",
              fontSize: 11.5,
              fontWeight: 700,
            }}
          >
            {bucketInfo.label}
          </span>
          <span
            style={{
              fontWeight: 600,
              overflow: "hidden",
              textOverflow: "ellipsis",
              whiteSpace: "nowrap",
              maxWidth: 360,
            }}
          >
            {current.name}
          </span>
          <span style={{ color: "#94a3b8", fontSize: 12 }}>
            {current.width > 0 ? `${current.width}×${current.height} · ` : ""}
            {formatBytes(current.sizeBytes)}
            {current.durationMs > 0 ? ` · ${formatDuration(current.durationMs)}` : ""}
          </span>
        </div>

        <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
          <button
            className={`btn ${fourWayMode ? "btn-active" : ""}`}
            onClick={onToggleFourWay}
            title="开启后，方向键 / WASD 直接四向分类"
          >
            <Compass size={15} /> 四向键分类：{fourWayMode ? "开" : "关"}
          </button>
          <button
            className={`btn ${discreetMode ? "btn-danger" : ""}`}
            onClick={onToggleDiscreet}
            title="一键防社死模糊 (快捷键 B，按住空格或鼠标临时预览)"
          >
            {discreetMode ? <EyeOff size={15} /> : <Eye size={15} />}
            {discreetMode ? "模糊中 (按住预览)" : "防社死 (B)"}
          </button>
          <button className="btn" onClick={() => onOpenCrossFolder([current.path])} title="跨文件夹移动/复制 (M)">
            <FolderInput size={15} /> 跨目录 (M)
          </button>
          <button className="btn" onClick={() => onRevealFile(current.path)} title="在资源管理器中定位">
            <FolderOpen size={15} />
          </button>
          <button className="btn" onClick={onUndoLast} title="撤销上一步 (Ctrl+Z)">
            <RotateCcw size={15} /> 撤销
          </button>
          <button className="btn btn-icon" onClick={onClose} title="关闭 (Esc)">
            <X size={16} />
          </button>
        </div>
      </div>

      {/* Optional Fused Visual & Local AI Readout Strip */}
      {(current.visual.analyzed || current.visual.aiAnalyzed) && (
        <div
          style={{
            display: "flex",
            alignItems: "center",
            gap: 8,
            flexWrap: "wrap",
            padding: "6px 16px",
            background: "rgba(15, 23, 42, 0.78)",
            borderBottom: "1px solid rgba(148,163,184,0.16)",
            fontSize: 12,
          }}
        >
          {current.visual.vlmSuggestedCategory && (() => {
            const matchedCat = categories.find(
              (c) =>
                c.name === current.visual.vlmSuggestedCategory ||
                c.disguisedName === current.visual.vlmSuggestedCategory
            );
            return matchedCat ? (
              <button
                className="btn btn-primary"
                style={{ height: 24, padding: "0 10px", fontSize: 11.5 }}
                onClick={() => void onCategorize(current.path, matchedCat.id)}
                title="一键按 AI 建议归入该分类"
              >
                ✦ AI 建议：{displayName(matchedCat)}（点击归类）
              </button>
            ) : (
              <span
                style={{
                  padding: "2px 9px",
                  borderRadius: 999,
                  background: "rgba(139,92,246,0.24)",
                  border: "1px solid rgba(139,92,246,0.5)",
                  color: "#ddd6fe",
                  fontWeight: 600,
                }}
              >
                ✦ AI 建议：{current.visual.vlmSuggestedCategory}
              </span>
            );
          })()}

          {Boolean(current.visual.faceCount && current.visual.faceCount > 0) && (
            <span style={{ padding: "2px 8px", borderRadius: 999, background: "rgba(16,185,129,0.22)", color: "#6ee7b7", fontWeight: 600 }}>
              人脸 ×{current.visual.faceCount}
            </span>
          )}

          {Boolean(current.visual.ocrCharCount && current.visual.ocrCharCount > 0) && (
            <span
              style={{ padding: "2px 8px", borderRadius: 999, background: "rgba(59,130,246,0.22)", color: "#93c5fd", fontWeight: 600 }}
              title={current.visual.ocrSnippet || undefined}
            >
              OCR {current.visual.ocrCharCount} 字
            </span>
          )}

          {current.visual.hasSensitiveHint && (
            <span style={{ padding: "2px 8px", borderRadius: 999, background: "rgba(244,63,94,0.24)", color: "#fda4af", fontWeight: 700 }}>
              疑似敏感提示
            </span>
          )}

          {current.visual.tags.slice(0, 4).map((tag) => (
            <span
              key={tag}
              style={{
                padding: "2px 8px",
                borderRadius: 999,
                background: "rgba(255,255,255,0.08)",
                color: "#cbd5e1",
              }}
            >
              {tag}
            </span>
          ))}

          {current.visual.vlmSummary && (
            <span style={{ color: "#94a3b8", overflow: "hidden", textOverflow: "ellipsis", whiteSpace: "nowrap", maxWidth: 320 }}>
              摘要：{current.visual.vlmSummary}
            </span>
          )}

          {current.visual.enginesUsed && current.visual.enginesUsed.length > 0 && (
            <span style={{ marginLeft: "auto", color: "#64748b", fontSize: 11 }}>
              引擎：{current.visual.enginesUsed.join(" + ")}
            </span>
          )}
        </div>
      )}

      {/* Main Viewer Stage */}
      <div
        className="triage-stage"
        onWheel={handleWheel}
        onPointerDown={handlePointerDown}
        onPointerMove={handlePointerMove}
        onPointerUp={handlePointerUp}
        onPointerLeave={handlePointerUp}
        onDoubleClick={() => {
          setScale((s) => (s > 1.05 ? 1 : 2));
          setPan({ x: 0, y: 0 });
        }}
      >
        {/* Previous / Next floating buttons */}
        <button
          className="btn btn-icon"
          style={{ position: "absolute", left: 16, zIndex: 10, width: 42, height: 42, borderRadius: "50%" }}
          disabled={safeIndex <= 0}
          onClick={(e) => {
            e.stopPropagation();
            setIndex((i) => Math.max(0, i - 1));
          }}
          title="上一张 (←)"
        >
          <ChevronLeft size={20} />
        </button>

        <button
          className="btn btn-icon"
          style={{ position: "absolute", right: 16, zIndex: 10, width: 42, height: 42, borderRadius: "50%" }}
          disabled={safeIndex >= items.length - 1}
          onClick={(e) => {
            e.stopPropagation();
            setIndex((i) => Math.min(items.length - 1, i + 1));
          }}
          title="下一张 (→)"
        >
          <ChevronRight size={20} />
        </button>

        {/* Four-way direction hints when active */}
        {fourWayMode && (
          <>
            <div style={{ position: "absolute", top: 14, padding: "4px 14px", borderRadius: 999, background: "rgba(14,165,233,0.22)", border: "1px solid #38bdf8", fontSize: 12, fontWeight: 700, pointerEvents: "none", zIndex: 8 }}>
              ↑ / W · {catForDirection("UP") ? displayName(catForDirection("UP")!) : "未绑定"}
            </div>
            <div style={{ position: "absolute", left: 72, padding: "4px 12px", borderRadius: 999, background: "rgba(244,63,94,0.2)", border: "1px solid #fb7185", fontSize: 12, fontWeight: 700, pointerEvents: "none", zIndex: 8 }}>
              ← / A · {catForDirection("LEFT") ? displayName(catForDirection("LEFT")!) : "未绑定"}
            </div>
            <div style={{ position: "absolute", right: 72, padding: "4px 12px", borderRadius: 999, background: "rgba(236,72,153,0.2)", border: "1px solid #f472b6", fontSize: 12, fontWeight: 700, pointerEvents: "none", zIndex: 8 }}>
              → / D · {catForDirection("RIGHT") ? displayName(catForDirection("RIGHT")!) : "未绑定"}
            </div>
            <div style={{ position: "absolute", bottom: 14, padding: "4px 14px", borderRadius: 999, background: "rgba(244,63,94,0.22)", border: "1px solid #f43f5e", fontSize: 12, fontWeight: 700, pointerEvents: "none", zIndex: 8 }}>
              ↓ / S · {catForDirection("DOWN") ? displayName(catForDirection("DOWN")!) : "移入回收站"}
            </div>
          </>
        )}

        {/* Media Display Container (pan is outside scale -> 1:1 follow!) */}
        {current.mediaType === "VIDEO" ? (
          <div style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: 12, maxWidth: "86%", maxHeight: "88%" }}>
            <video
              ref={videoRef}
              key={current.path}
              src={mediaUrl}
              controls
              autoPlay
              loop
              muted={muted}
              className={shouldBlur ? "discreet-blur" : ""}
              style={{
                maxWidth: "100%",
                maxHeight: "66vh",
                borderRadius: 12,
                background: "#000",
                transition: "filter 160ms ease",
              }}
            />
            <div style={{ display: "flex", alignItems: "center", gap: 8 }}>
              <button className="btn" onClick={() => seekVideo(-10)}>-10s</button>
              <button className="btn" onClick={() => seekVideo(10)}>+10s</button>
              <button className="btn" onClick={() => seekVideo(30)}>+30s</button>
              <button className="btn" onClick={() => setMuted((m) => !m)}>
                {muted ? <VolumeX size={15} /> : <Volume2 size={15} />}
                {muted ? "静音" : "有声"}
              </button>
              <button
                className="btn"
                onClick={() => setPlaybackRate((r) => (r === 1 ? 1.5 : r === 1.5 ? 2 : 1))}
              >
                {playbackRate}x 倍速
              </button>
            </div>
          </div>
        ) : (
          <div
            style={{
              width: "84vw",
              height: "74vh",
              transform: `translate3d(${pan.x}px, ${pan.y}px, 0)`,
              display: "flex",
              alignItems: "center",
              justifyContent: "center",
            }}
          >
            <img
              src={mediaUrl}
              alt={current.name}
              draggable={false}
              className={shouldBlur ? "discreet-blur" : ""}
              style={{
                width: "100%",
                height: "100%",
                objectFit: "contain",
                borderRadius: 8,
                transform: `scale(${scale})`,
                transition: dragging ? "none" : "transform 110ms ease-out, filter 160ms ease",
              }}
            />
          </div>
        )}

        {/* Zoom readout badge */}
        {scale > 1.02 && current.mediaType !== "VIDEO" && (
          <button
            className="btn"
            style={{ position: "absolute", bottom: 14, right: 18, zIndex: 12 }}
            onClick={() => {
              setScale(1);
              setPan({ x: 0, y: 0 });
            }}
          >
            <Maximize2 size={14} /> {Math.round(scale * 100)}% · 双击还原
          </button>
        )}
      </div>

      {/* Bottom Category Quick Dock */}
      <div className="triage-dock">
        <div className="triage-cat-row">
          {categories.map((cat) => (
            <button
              key={cat.id}
              className="cat-slot-btn"
              onClick={() => void onCategorize(current.path, cat.id)}
              title={`移至 ${cat.targetPath}${cat.hotkey ? ` (快捷键 ${cat.hotkey})` : ""}`}
            >
              <span
                style={{
                  width: 9,
                  height: 9,
                  borderRadius: "50%",
                  background: cat.colorHex,
                  display: "inline-block",
                }}
              />
              <span>{displayName(cat)}</span>
              {cat.hotkey && <span className="kbd-badge">{cat.hotkey}</span>}
            </button>
          ))}
          <button
            className="cat-slot-btn"
            style={{ background: "rgba(244,63,94,0.22)", borderColor: "rgba(244,63,94,0.45)", color: "#fda4af" }}
            onClick={() => void onTrash(current.path)}
            title="移入待删除回收站 (Delete)"
          >
            <Trash2 size={14} />
            <span>回收站</span>
            <span className="kbd-badge">Del</span>
          </button>
        </div>
        <div style={{ textAlign: "center", fontSize: 11.5, color: "#64748b" }}>
          快捷键：数字键 1–9/0 一键分类 · ←/→ 切图（或开启四向键分类）· 滚轮缩放 · Del 回收站 · M 跨目录 · B 防社死 · Ctrl+Z 撤销
        </div>
      </div>
    </div>
  );
};
