use crate::models::{ConflictPolicy, MediaType, OperationAction, OperationRecord, TrashEntry};
use std::fs::{self, OpenOptions};
use std::path::{Path, PathBuf};
use std::time::{SystemTime, UNIX_EPOCH};

pub fn now_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

pub fn new_id(prefix: &str) -> String {
    let r: u32 = rand::random();
    format!("{}_{}_{:08x}", prefix, now_ms(), r)
}

pub fn ensure_nomedia(dir: &Path, enabled: bool) -> Result<(), String> {
    fs::create_dir_all(dir).map_err(|e| format!("无法创建目录: {}", e))?;
    let marker = dir.join(".nomedia");
    if enabled {
        if !marker.exists() {
            fs::write(&marker, b"").map_err(|e| format!("写入 .nomedia 失败: {}", e))?;
        }
    } else if marker.exists() {
        let _ = fs::remove_file(&marker);
    }
    Ok(())
}

pub fn resolve_conflict(dest_dir: &Path, file_name: &str, policy: ConflictPolicy) -> Option<PathBuf> {
    let candidate = dest_dir.join(file_name);
    if !candidate.exists() {
        return Some(candidate);
    }
    match policy {
        ConflictPolicy::Skip => None,
        ConflictPolicy::Overwrite => Some(candidate),
        ConflictPolicy::AutoRename => {
            let p = Path::new(file_name);
            let stem = p.file_stem().and_then(|s| s.to_str()).unwrap_or("file");
            let ext = p.extension().and_then(|s| s.to_str());
            for idx in 1..=9999 {
                let next_name = match ext {
                    Some(e) if !e.is_empty() => format!("{} ({}).{}", stem, idx, e),
                    _ => format!("{} ({})", stem, idx),
                };
                let next = dest_dir.join(next_name);
                if !next.exists() {
                    return Some(next);
                }
            }
            None
        }
    }
}

fn apply_mtime(dest: &Path, mtime: Option<SystemTime>) {
    if let Some(mt) = mtime {
        if let Ok(f) = OpenOptions::new().write(true).open(dest) {
            let _ = f.set_modified(mt);
        }
    }
}

/// Moves a file safely across same or different drives while preserving its original modification timestamp.
pub fn safe_move(src: &Path, dest: &Path) -> Result<(), String> {
    if src == dest {
        return Ok(());
    }
    if let Some(parent) = dest.parent() {
        fs::create_dir_all(parent).map_err(|e| format!("创建目标目录失败: {}", e))?;
    }
    let orig_mtime = fs::metadata(src).ok().and_then(|m| m.modified().ok());

    if dest.exists() {
        let _ = fs::remove_file(dest);
    }

    match fs::rename(src, dest) {
        Ok(()) => {
            apply_mtime(dest, orig_mtime);
            Ok(())
        }
        Err(_) => {
            // Cross-device/volume fallback: copy -> preserve mtime -> remove source
            fs::copy(src, dest).map_err(|e| format!("跨盘复制失败: {}", e))?;
            apply_mtime(dest, orig_mtime);
            fs::remove_file(src).map_err(|e| format!("删除源文件失败: {}", e))?;
            Ok(())
        }
    }
}

/// Copies a file safely while preserving its original modification timestamp.
pub fn safe_copy(src: &Path, dest: &Path) -> Result<(), String> {
    if src == dest {
        return Ok(());
    }
    if let Some(parent) = dest.parent() {
        fs::create_dir_all(parent).map_err(|e| format!("创建目标目录失败: {}", e))?;
    }
    let orig_mtime = fs::metadata(src).ok().and_then(|m| m.modified().ok());
    fs::copy(src, dest).map_err(|e| format!("复制文件失败: {}", e))?;
    apply_mtime(dest, orig_mtime);
    Ok(())
}

pub fn execute_transfer(
    source: &Path,
    dest_dir: &Path,
    action: OperationAction,
    policy: ConflictPolicy,
    batch_id: &str,
    label: &str,
    create_nomedia: bool,
) -> Result<Option<OperationRecord>, String> {
    if !source.exists() {
        return Err("源文件不存在".to_string());
    }
    if create_nomedia {
        let _ = ensure_nomedia(dest_dir, true);
    } else {
        fs::create_dir_all(dest_dir).map_err(|e| format!("创建目录失败: {}", e))?;
    }

    let file_name = source
        .file_name()
        .and_then(|s| s.to_str())
        .ok_or_else(|| "无效文件名".to_string())?;

    // If source is already inside dest_dir and action is Move, skip cleanly
    if action == OperationAction::Move {
        if let Some(parent) = source.parent() {
            if same_path(parent, dest_dir) {
                return Ok(None);
            }
        }
    }

    let Some(dest_path) = resolve_conflict(dest_dir, file_name, policy) else {
        return Ok(None);
    };

    match action {
        OperationAction::Move | OperationAction::Trash => safe_move(source, &dest_path)?,
        OperationAction::Copy => safe_copy(source, &dest_path)?,
    }

    Ok(Some(OperationRecord {
        id: new_id("op"),
        batch_id: batch_id.to_string(),
        action,
        source_path: source.to_string_lossy().to_string(),
        dest_path: dest_path.to_string_lossy().to_string(),
        label: label.to_string(),
        timestamp_ms: now_ms(),
        undone: false,
    }))
}

pub fn move_to_trash(
    source: &Path,
    trash_dir: &Path,
    media_type: MediaType,
    batch_id: &str,
) -> Result<(TrashEntry, OperationRecord), String> {
    ensure_nomedia(trash_dir, true)?;
    let size_bytes = fs::metadata(source).map(|m| m.len()).unwrap_or(0);
    let file_name = source
        .file_name()
        .and_then(|s| s.to_str())
        .unwrap_or("file")
        .to_string();

    let dest = resolve_conflict(trash_dir, &file_name, ConflictPolicy::AutoRename)
        .ok_or_else(|| "无法分配回收站文件名".to_string())?;
    safe_move(source, &dest)?;

    let ts = now_ms();
    let trash_entry = TrashEntry {
        id: new_id("tr"),
        original_path: source.to_string_lossy().to_string(),
        trash_path: dest.to_string_lossy().to_string(),
        file_name,
        size_bytes,
        trashed_at_ms: ts,
        media_type,
    };
    let op = OperationRecord {
        id: new_id("op"),
        batch_id: batch_id.to_string(),
        action: OperationAction::Trash,
        source_path: source.to_string_lossy().to_string(),
        dest_path: dest.to_string_lossy().to_string(),
        label: "移入回收站".to_string(),
        timestamp_ms: ts,
        undone: false,
    };
    Ok((trash_entry, op))
}

pub fn restore_trash_entry(entry: &TrashEntry) -> Result<PathBuf, String> {
    let trash_path = Path::new(&entry.trash_path);
    if !trash_path.exists() {
        return Err("回收站文件已不存在".to_string());
    }
    let orig = Path::new(&entry.original_path);
    let parent = orig
        .parent()
        .ok_or_else(|| "原路径无效".to_string())?;
    fs::create_dir_all(parent).map_err(|e| format!("无法重建原目录: {}", e))?;
    let name = orig
        .file_name()
        .and_then(|s| s.to_str())
        .unwrap_or(&entry.file_name);
    let restored = resolve_conflict(parent, name, ConflictPolicy::AutoRename)
        .ok_or_else(|| "还原路径冲突".to_string())?;
    safe_move(trash_path, &restored)?;
    Ok(restored)
}

pub fn undo_operation(op: &OperationRecord) -> Result<(), String> {
    let src = Path::new(&op.source_path);
    let dst = Path::new(&op.dest_path);
    match op.action {
        OperationAction::Move | OperationAction::Trash => {
            if !dst.exists() {
                return Err("目标文件已移动或删除，无法撤销".to_string());
            }
            let parent = src.parent().ok_or_else(|| "源目录无效".to_string())?;
            fs::create_dir_all(parent).map_err(|e| format!("无法恢复源目录: {}", e))?;
            let fname = src
                .file_name()
                .and_then(|s| s.to_str())
                .ok_or_else(|| "无效文件名".to_string())?;
            let restore_target = resolve_conflict(parent, fname, ConflictPolicy::AutoRename)
                .ok_or_else(|| "撤销冲突".to_string())?;
            safe_move(dst, &restore_target)
        }
        OperationAction::Copy => {
            if dst.exists() {
                fs::remove_file(dst).map_err(|e| format!("撤销复制删除副本失败: {}", e))?;
            }
            Ok(())
        }
    }
}

fn same_path(a: &Path, b: &Path) -> bool {
    match (fs::canonicalize(a), fs::canonicalize(b)) {
        (Ok(ca), Ok(cb)) => ca == cb,
        _ => a == b,
    }
}

/// Opens a file's folder and highlights the file in the OS file explorer (Windows Explorer / Finder / Linux).
pub fn reveal_in_explorer(path: &Path) -> Result<(), String> {
    #[cfg(target_os = "windows")]
    {
        if path.is_dir() {
            std::process::Command::new("explorer")
                .arg(path)
                .spawn()
                .map_err(|e| e.to_string())?;
        } else {
            std::process::Command::new("explorer")
                .args(["/select,", &path.to_string_lossy()])
                .spawn()
                .map_err(|e| e.to_string())?;
        }
        return Ok(());
    }
    #[cfg(target_os = "macos")]
    {
        std::process::Command::new("open")
            .args(["-R", &path.to_string_lossy()])
            .spawn()
            .map_err(|e| e.to_string())?;
        return Ok(());
    }
    #[cfg(all(unix, not(target_os = "macos")))]
    {
        let target = if path.is_dir() {
            path
        } else {
            path.parent().unwrap_or(path)
        };
        std::process::Command::new("xdg-open")
            .arg(target)
            .spawn()
            .map_err(|e| e.to_string())?;
        return Ok(());
    }
}
