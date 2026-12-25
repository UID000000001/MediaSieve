pub mod ai_engine;
pub mod classifier;
pub mod file_ops;
pub mod media_server;
pub mod models;
pub mod security;
pub mod store;
pub mod updater;

use crate::ai_engine::{fetch_vlm_models, AiCache, AiRuntime};
use crate::classifier::{
    analyze_image_visuals, classify_bucket, extract_image_palette, extract_media_item,
};
use crate::file_ops::{
    ensure_nomedia, execute_transfer, move_to_trash, new_id, now_ms, restore_trash_entry,
    reveal_in_explorer, undo_operation,
};
use crate::media_server::{start_media_server, MediaServerHandle};
use crate::models::{
    AiCapabilitiesStatus, AiModelInfo, AppBootstrap, BatchActionResult, CategoryFolderStatus,
    CategoryTarget, ConflictPolicy, DiscoveredFolder, MediaItem, MediaType, OperationAction,
    OperationRecord, PinnedFolder, PublicSettings, RecentFolder, TrashEntry, UpdateCheckResult,
    VisualSignals, VlmTestResult,
};
use crate::store::{
    build_category_from_existing_folder, count_top_level_media, discover_existing_media_folders,
    discover_system_folders, is_default_preset_path, list_child_subfolders, normalize_path_key,
    AppStore,
};
use rayon::prelude::*;
use std::collections::{HashMap, HashSet};
use std::fs;
use std::path::{Path, PathBuf};
use std::sync::Mutex;
use tauri::State;
use walkdir::WalkDir;

const APP_VERSION: &str = env!("CARGO_PKG_VERSION");

pub struct SharedState {
    pub store: Mutex<AppStore>,
    pub media: MediaServerHandle,
    pub ai_runtime: Mutex<AiRuntime>,
    pub ai_cache: Mutex<AiCache>,
}

#[tauri::command]
fn bootstrap_app(state: State<'_, SharedState>) -> Result<AppBootstrap, String> {
    let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let ai_rt = state.ai_runtime.lock().map_err(|_| "AI锁异常".to_string())?;
    let mut categories = store.state.categories.clone();
    categories.sort_by_key(|c| c.sort_order);

    Ok(AppBootstrap {
        version: APP_VERSION.to_string(),
        media_base_url: state.media.base_url.clone(),
        media_token: state.media.token.clone(),
        settings: store.public_settings(),
        categories,
        pinned_folders: store.state.pinned_folders.clone(),
        recent_folders: store.state.recent_folders.clone(),
        system_folders: discover_system_folders(),
        trash_count: store.state.trash_entries.len(),
        history_count: store.state.operations.iter().filter(|o| !o.undone).count(),
        ai_status: ai_rt.capabilities_status(&store.state.settings),
    })
}

#[tauri::command]
fn scan_folder(
    path: String,
    include_subfolders: bool,
    state: State<'_, SharedState>,
) -> Result<Vec<MediaItem>, String> {
    let root = PathBuf::from(&path);
    if !root.exists() || !root.is_dir() {
        return Err(format!("目录不存在或无法访问：{}", path));
    }

    let max_depth = if include_subfolders { 16 } else { 1 };
    let candidate_paths: Vec<PathBuf> = WalkDir::new(&root)
        .min_depth(1)
        .max_depth(max_depth)
        .follow_links(false)
        .into_iter()
        .filter_entry(|entry| {
            let name = entry.file_name().to_string_lossy();
            name != ".Rayline_Trash" && name != ".MediaSieve_Trash" && !name.starts_with("$RECYCLE")
        })
        .flatten()
        .filter(|e| e.file_type().is_file())
        .map(|e| e.into_path())
        .filter(|p| classifier::detect_media_type(p).is_some())
        .collect();

    let mut items: Vec<MediaItem> = candidate_paths
        .par_iter()
        .filter_map(|p| extract_media_item(p))
        .collect();

    // Hydrate cached visual + AI analysis results automatically
    if let Ok(cache) = state.ai_cache.lock() {
        for item in &mut items {
            if let Some(cached) = cache.get_fresh(&item.path, item.size_bytes, item.modified_ms) {
                item.bucket = classify_bucket(
                    &item.name,
                    &item.ext,
                    item.media_type,
                    item.size_bytes,
                    item.width,
                    item.height,
                    item.duration_ms,
                    item.is_animated,
                    item.has_exif_camera,
                    &cached,
                );
                item.visual = cached;
            }
        }
    }

    items.sort_by(|a, b| b.modified_ms.cmp(&a.modified_ms));

    // Record in recent folders
    if let Ok(mut store) = state.store.lock() {
        let display_name = root
            .file_name()
            .and_then(|s| s.to_str())
            .filter(|s| !s.is_empty())
            .unwrap_or(&path)
            .to_string();
        store.state.recent_folders.retain(|r| r.path != path);
        store.state.recent_folders.insert(
            0,
            RecentFolder {
                path: path.clone(),
                display_name,
                item_count: items.len(),
                last_opened_ms: now_ms(),
            },
        );
        store.state.recent_folders.truncate(12);
        let _ = store.save();
    }

    Ok(items)
}

#[tauri::command]
fn analyze_visual_batch(
    paths: Vec<String>,
    state: State<'_, SharedState>,
) -> Result<HashMap<String, (VisualSignals, models::SmartBucket)>, String> {
    let existing_cache_map: HashMap<String, VisualSignals> = state
        .ai_cache
        .lock()
        .map(|c| {
            paths
                .iter()
                .filter_map(|p| c.entries.get(p).map(|e| (p.clone(), e.signals.clone())))
                .collect()
        })
        .unwrap_or_default();

    let results: Vec<(String, u64, i64, VisualSignals, models::SmartBucket)> = paths
        .par_iter()
        .take(240)
        .filter_map(|p| {
            let pb = PathBuf::from(p);
            let item = extract_media_item(&pb)?;
            if item.media_type == MediaType::Video {
                return None;
            }
            let vis = analyze_image_visuals(&pb)?;
            // Preserve any existing AI model/OCR/VLM signals while refreshing visual feature scores
            let merged = if let Some(prev) = existing_cache_map.get(p) {
                let mut m = prev.clone();
                m.analyzed = true;
                m.anime_score = vis.anime_score;
                m.screenshot_score = vis.screenshot_score;
                m.photo_score = vis.photo_score;
                for t in &vis.tags {
                    if !m.tags.contains(t) {
                        m.tags.push(t.clone());
                    }
                }
                if !m.engines_used.iter().any(|e| e == "视觉特征") {
                    m.engines_used.insert(0, "视觉特征".to_string());
                }
                m
            } else {
                let mut m = vis;
                m.engines_used.push("视觉特征".to_string());
                m
            };
            let new_bucket = classify_bucket(
                &item.name,
                &item.ext,
                item.media_type,
                item.size_bytes,
                item.width,
                item.height,
                item.duration_ms,
                item.is_animated,
                item.has_exif_camera,
                &merged,
            );
            Some((p.clone(), item.size_bytes, item.modified_ms, merged, new_bucket))
        })
        .collect();

    let data_dir = state
        .store
        .lock()
        .map(|s| s.data_dir.clone())
        .unwrap_or_default();

    let mut map = HashMap::new();
    if let Ok(mut cache) = state.ai_cache.lock() {
        for (p, sz, mtime, vis, b) in results {
            cache.put(p.clone(), sz, mtime, vis.clone());
            map.insert(p, (vis, b));
        }
        cache.save(&data_dir);
    }
    Ok(map)
}

#[tauri::command]
fn analyze_ai_batch(
    paths: Vec<String>,
    include_vlm: bool,
    state: State<'_, SharedState>,
) -> Result<HashMap<String, (VisualSignals, models::SmartBucket)>, String> {
    let (settings, cat_names, data_dir) = {
        let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
        let names = store
            .state
            .categories
            .iter()
            .map(|c| c.name.clone())
            .collect::<Vec<_>>();
        (store.state.settings.clone(), names, store.data_dir.clone())
    };

    let limit = if include_vlm && settings.vlm_enabled { 24 } else { 80 };
    let mut rt = state.ai_runtime.lock().map_err(|_| "AI引擎锁异常".to_string())?;
    let mut map = HashMap::new();
    let mut to_cache = Vec::new();

    for p in paths.into_iter().take(limit) {
        let pb = PathBuf::from(&p);
        let Some(item) = extract_media_item(&pb) else {
            continue;
        };
        if item.media_type == MediaType::Video {
            continue;
        }
        if let Ok(sig) = rt.analyze_image_full(&pb, &settings, &cat_names, include_vlm) {
            let new_bucket = classify_bucket(
                &item.name,
                &item.ext,
                item.media_type,
                item.size_bytes,
                item.width,
                item.height,
                item.duration_ms,
                item.is_animated,
                item.has_exif_camera,
                &sig,
            );
            to_cache.push((p.clone(), item.size_bytes, item.modified_ms, sig.clone()));
            map.insert(p, (sig, new_bucket));
        }
    }

    if let Ok(mut cache) = state.ai_cache.lock() {
        for (p, sz, mtime, sig) in to_cache {
            cache.put(p, sz, mtime, sig);
        }
        cache.save(&data_dir);
    }
    Ok(map)
}

#[tauri::command]
fn list_ai_models(state: State<'_, SharedState>) -> Result<Vec<AiModelInfo>, String> {
    let rt = state.ai_runtime.lock().map_err(|_| "AI锁异常".to_string())?;
    Ok(rt.list_models())
}

#[tauri::command]
fn get_ai_status(state: State<'_, SharedState>) -> Result<AiCapabilitiesStatus, String> {
    let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let rt = state.ai_runtime.lock().map_err(|_| "AI锁异常".to_string())?;
    Ok(rt.capabilities_status(&store.state.settings))
}

#[tauri::command]
fn download_ai_model(
    model_id: String,
    use_mirror: bool,
    state: State<'_, SharedState>,
) -> Result<AiModelInfo, String> {
    let mut rt = state.ai_runtime.lock().map_err(|_| "AI锁异常".to_string())?;
    rt.download_catalog_model(&model_id, use_mirror)
}

#[tauri::command]
fn import_custom_onnx_model(
    onnx_path: String,
    labels_path: Option<String>,
    state: State<'_, SharedState>,
) -> Result<AiModelInfo, String> {
    let mut rt = state.ai_runtime.lock().map_err(|_| "AI锁异常".to_string())?;
    rt.import_custom_onnx(
        Path::new(&onnx_path),
        labels_path.as_deref().filter(|s| !s.trim().is_empty()).map(Path::new),
    )
}

#[tauri::command]
fn delete_ai_model(model_id: String, state: State<'_, SharedState>) -> Result<Vec<AiModelInfo>, String> {
    let mut rt = state.ai_runtime.lock().map_err(|_| "AI锁异常".to_string())?;
    rt.delete_model(&model_id)?;
    Ok(rt.list_models())
}

#[tauri::command]
fn fetch_vlm_models_cmd(
    provider: String,
    base_url: String,
    api_key: String,
) -> Result<VlmTestResult, String> {
    fetch_vlm_models(&provider, &base_url, &api_key)
}

#[tauri::command]
fn categorize_files(
    paths: Vec<String>,
    category_id: String,
    state: State<'_, SharedState>,
) -> Result<BatchActionResult, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let cat = store
        .state
        .categories
        .iter()
        .find(|c| c.id == category_id)
        .cloned()
        .ok_or_else(|| "未找到目标分类".to_string())?;
    let policy = store.state.settings.conflict_policy;
    let dest_dir = PathBuf::from(&cat.target_path);
    let batch_id = new_id("batch");

    let mut succeeded = 0usize;
    let mut skipped = 0usize;
    let mut failed = 0usize;
    let mut moved_paths = Vec::new();
    let mut new_ops = Vec::new();

    for p in &paths {
        match execute_transfer(
            Path::new(p),
            &dest_dir,
            OperationAction::Move,
            policy,
            &batch_id,
            &format!("归类至「{}」", cat.name),
            cat.create_no_media,
        ) {
            Ok(Some(op)) => {
                succeeded += 1;
                moved_paths.push(p.clone());
                new_ops.push(op);
            }
            Ok(None) => skipped += 1,
            Err(_) => failed += 1,
        }
    }

    if !new_ops.is_empty() {
        store.state.operations.splice(0..0, new_ops);
        store.state.operations.truncate(500);
        let _ = store.save();
    }

    Ok(BatchActionResult {
        batch_id,
        succeeded,
        skipped,
        failed,
        moved_paths,
        message: format!(
            "已移至「{}」{} 项{}",
            cat.name,
            succeeded,
            if skipped > 0 { format!("（跳过 {} 项）", skipped) } else { String::new() }
        ),
    })
}

#[tauri::command]
fn transfer_files(
    paths: Vec<String>,
    dest_folder: String,
    copy_mode: bool,
    policy_override: Option<ConflictPolicy>,
    state: State<'_, SharedState>,
) -> Result<BatchActionResult, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let policy = policy_override.unwrap_or(store.state.settings.conflict_policy);
    let dest_dir = PathBuf::from(&dest_folder);
    let dest_name = dest_dir
        .file_name()
        .and_then(|s| s.to_str())
        .unwrap_or(&dest_folder)
        .to_string();
    let action = if copy_mode {
        OperationAction::Copy
    } else {
        OperationAction::Move
    };
    let verb = if copy_mode { "复制" } else { "移动" };
    let batch_id = new_id("batch");

    let mut succeeded = 0usize;
    let mut skipped = 0usize;
    let mut failed = 0usize;
    let mut moved_paths = Vec::new();
    let mut new_ops = Vec::new();

    for p in &paths {
        match execute_transfer(
            Path::new(p),
            &dest_dir,
            action,
            policy,
            &batch_id,
            &format!("{}至「{}」", verb, dest_name),
            false,
        ) {
            Ok(Some(op)) => {
                succeeded += 1;
                if !copy_mode {
                    moved_paths.push(p.clone());
                }
                new_ops.push(op);
            }
            Ok(None) => skipped += 1,
            Err(_) => failed += 1,
        }
    }

    if !new_ops.is_empty() {
        store.state.operations.splice(0..0, new_ops);
        store.state.operations.truncate(500);
        let _ = store.save();
    }

    Ok(BatchActionResult {
        batch_id,
        succeeded,
        skipped,
        failed,
        moved_paths,
        message: format!("已{} {} 项至「{}」", verb, succeeded, dest_name),
    })
}

#[tauri::command]
fn trash_files(paths: Vec<String>, state: State<'_, SharedState>) -> Result<BatchActionResult, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let trash_dir = store.trash_dir();
    let batch_id = new_id("batch");

    let mut succeeded = 0usize;
    let mut failed = 0usize;
    let mut moved_paths = Vec::new();
    let mut new_trash = Vec::new();
    let mut new_ops = Vec::new();

    for p in &paths {
        let pb = Path::new(p);
        let mtype = classifier::detect_media_type(pb)
            .map(|(m, _)| m)
            .unwrap_or(MediaType::Image);
        match move_to_trash(pb, &trash_dir, mtype, &batch_id) {
            Ok((tr, op)) => {
                succeeded += 1;
                moved_paths.push(p.clone());
                new_trash.push(tr);
                new_ops.push(op);
            }
            Err(_) => failed += 1,
        }
    }

    if !new_trash.is_empty() {
        store.state.trash_entries.splice(0..0, new_trash);
        store.state.operations.splice(0..0, new_ops);
        store.state.operations.truncate(500);
        let _ = store.save();
    }

    Ok(BatchActionResult {
        batch_id,
        succeeded,
        skipped: 0,
        failed,
        moved_paths,
        message: format!("已移入待删除回收站 {} 项", succeeded),
    })
}

#[tauri::command]
fn undo_batch(batch_id: String, state: State<'_, SharedState>) -> Result<String, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let indices: Vec<usize> = store
        .state
        .operations
        .iter()
        .enumerate()
        .filter(|(_, o)| o.batch_id == batch_id && !o.undone)
        .map(|(i, _)| i)
        .collect();

    if indices.is_empty() {
        return Err("没有可撤销的记录".into());
    }

    let mut ok_count = 0usize;
    let mut restored_trash_paths = Vec::new();
    for idx in indices {
        let op = store.state.operations[idx].clone();
        if undo_operation(&op).is_ok() {
            store.state.operations[idx].undone = true;
            ok_count += 1;
            if op.action == OperationAction::Trash {
                restored_trash_paths.push(op.dest_path);
            }
        }
    }

    if !restored_trash_paths.is_empty() {
        store
            .state
            .trash_entries
            .retain(|t| !restored_trash_paths.contains(&t.trash_path));
    }
    let _ = store.save();
    Ok(format!("已撤销 {} 项操作", ok_count))
}

#[tauri::command]
fn list_trash(state: State<'_, SharedState>) -> Result<Vec<TrashEntry>, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    store
        .state
        .trash_entries
        .retain(|e| Path::new(&e.trash_path).exists());
    let _ = store.save();
    Ok(store.state.trash_entries.clone())
}

#[tauri::command]
fn restore_trash_items(ids: Vec<String>, state: State<'_, SharedState>) -> Result<String, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let mut restored = 0usize;
    let mut remaining = Vec::new();
    for entry in store.state.trash_entries.drain(..) {
        if ids.is_empty() || ids.contains(&entry.id) {
            if restore_trash_entry(&entry).is_ok() {
                restored += 1;
            } else {
                remaining.push(entry);
            }
        } else {
            remaining.push(entry);
        }
    }
    store.state.trash_entries = remaining;
    let _ = store.save();
    Ok(format!("已原路还原 {} 项文件", restored))
}

#[tauri::command]
fn empty_trash(ids: Vec<String>, state: State<'_, SharedState>) -> Result<String, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let mut deleted = 0usize;
    let mut remaining = Vec::new();
    for entry in store.state.trash_entries.drain(..) {
        if ids.is_empty() || ids.contains(&entry.id) {
            let p = Path::new(&entry.trash_path);
            if !p.exists() || fs::remove_file(p).is_ok() {
                deleted += 1;
            } else {
                remaining.push(entry);
            }
        } else {
            remaining.push(entry);
        }
    }
    store.state.trash_entries = remaining;
    let _ = store.save();
    Ok(format!("已永久删除 {} 项文件", deleted))
}

#[tauri::command]
fn list_history(state: State<'_, SharedState>) -> Result<Vec<OperationRecord>, String> {
    let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    Ok(store.state.operations.clone())
}

// ==================== Category & Existing-Folder Workflows ====================

#[tauri::command]
fn inspect_category_statuses(
    state: State<'_, SharedState>,
) -> Result<HashMap<String, CategoryFolderStatus>, String> {
    let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let mut out = HashMap::new();
    for cat in &store.state.categories {
        let dir = Path::new(&cat.target_path);
        let exists = dir.exists() && dir.is_dir();
        let media_count = if exists { count_top_level_media(dir) } else { 0 };
        out.insert(
            cat.id.clone(),
            CategoryFolderStatus {
                exists,
                media_count,
                has_no_media: exists && dir.join(".nomedia").exists(),
                is_default_preset: is_default_preset_path(&cat.target_path),
            },
        );
    }
    Ok(out)
}

#[tauri::command]
fn count_folder_media(path: String) -> usize {
    let p = Path::new(&path);
    if p.exists() && p.is_dir() {
        count_top_level_media(p)
    } else {
        0
    }
}

#[tauri::command]
fn discover_existing_media_folders_cmd() -> Vec<DiscoveredFolder> {
    discover_existing_media_folders()
}

#[tauri::command]
fn list_child_subfolders_cmd(parent_path: String) -> Vec<DiscoveredFolder> {
    list_child_subfolders(Path::new(&parent_path))
}

#[tauri::command]
fn save_category(cat: CategoryTarget, state: State<'_, SharedState>) -> Result<Vec<CategoryTarget>, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let mut cat = cat;
    if cat.id.trim().is_empty() {
        cat.id = new_id("cat");
    }
    if cat.create_no_media {
        let _ = ensure_nomedia(Path::new(&cat.target_path), true);
    } else if Path::new(&cat.target_path).exists() {
        let _ = ensure_nomedia(Path::new(&cat.target_path), false);
    }
    // Keep 4-way gesture direction unique
    if let Some(ref dir) = cat.gesture_direction {
        for other in &mut store.state.categories {
            if other.id != cat.id && other.gesture_direction.as_deref() == Some(dir.as_str()) {
                other.gesture_direction = None;
            }
        }
    }
    if let Some(existing) = store.state.categories.iter_mut().find(|c| c.id == cat.id) {
        *existing = cat;
    } else {
        cat.sort_order = store.state.categories.len() as i32;
        store.state.categories.push(cat);
    }
    store.state.categories.sort_by_key(|c| c.sort_order);
    let _ = store.save();
    Ok(store.state.categories.clone())
}

#[tauri::command]
fn rebind_category_folder(
    category_id: String,
    new_path: String,
    migrate_existing_files: bool,
    state: State<'_, SharedState>,
) -> Result<(Vec<CategoryTarget>, String, Option<String>), String> {
    let clean_new = new_path.trim().to_string();
    if clean_new.is_empty() {
        return Err("目标目录路径不能为空".into());
    }
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let policy = store.state.settings.conflict_policy;

    let (old_path, cat_name, create_nomedia) = {
        let cat = store
            .state
            .categories
            .iter()
            .find(|c| c.id == category_id)
            .ok_or_else(|| "未找到该分类".to_string())?;
        (cat.target_path.clone(), cat.name.clone(), cat.create_no_media)
    };

    let new_dir = PathBuf::from(&clean_new);
    fs::create_dir_all(&new_dir).map_err(|e| format!("无法创建目标目录：{}", e))?;
    if create_nomedia {
        let _ = ensure_nomedia(&new_dir, true);
    }

    let mut moved = 0usize;
    let mut failed = 0usize;
    let mut batch_id_opt = None;

    if migrate_existing_files && normalize_path_key(&old_path) != normalize_path_key(&clean_new) {
        let old_dir = Path::new(&old_path);
        if old_dir.exists() && old_dir.is_dir() {
            let batch_id = new_id("batch");
            let mut new_ops = Vec::new();
            if let Ok(rd) = fs::read_dir(old_dir) {
                for entry in rd.flatten() {
                    let p = entry.path();
                    if p.is_file() && classifier::detect_media_type(&p).is_some() {
                        match execute_transfer(
                            &p,
                            &new_dir,
                            OperationAction::Move,
                            policy,
                            &batch_id,
                            &format!("迁移分类「{}」", cat_name),
                            create_nomedia,
                        ) {
                            Ok(Some(op)) => {
                                moved += 1;
                                new_ops.push(op);
                            }
                            Ok(None) => {}
                            Err(_) => failed += 1,
                        }
                    }
                }
            }
            if !new_ops.is_empty() {
                store.state.operations.splice(0..0, new_ops);
                store.state.operations.truncate(500);
                batch_id_opt = Some(batch_id);
            }
        }
    }

    if let Some(cat) = store.state.categories.iter_mut().find(|c| c.id == category_id) {
        cat.target_path = clean_new.clone();
    }
    let _ = store.save();

    let folder_name = new_dir
        .file_name()
        .and_then(|s| s.to_str())
        .unwrap_or(&clean_new);
    let msg = if migrate_existing_files {
        format!(
            "已将「{}」换绑至「{}」，并迁移 {} 个文件{}",
            cat_name,
            folder_name,
            moved,
            if failed > 0 { format!("（失败 {}）", failed) } else { String::new() }
        )
    } else {
        format!("已将「{}」目标目录更换为「{}」", cat_name, folder_name)
    };
    Ok((store.state.categories.clone(), msg, batch_id_opt))
}

#[tauri::command]
fn import_folders_as_categories(
    paths: Vec<String>,
    state: State<'_, SharedState>,
) -> Result<(Vec<CategoryTarget>, String), String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let mut existing_keys: HashSet<String> = store
        .state
        .categories
        .iter()
        .map(|c| normalize_path_key(&c.target_path))
        .collect();
    let mut used_hotkeys: HashSet<String> = store
        .state
        .categories
        .iter()
        .filter_map(|c| c.hotkey.clone())
        .collect();

    let mut added = 0usize;
    let mut skipped = 0usize;
    for p in paths {
        let key = normalize_path_key(&p);
        if key.is_empty() || !existing_keys.insert(key) {
            skipped += 1;
            continue;
        }
        let sort_order = store.state.categories.len() as i32;
        let cat = build_category_from_existing_folder(&p, sort_order, &mut used_hotkeys);
        store.state.categories.push(cat);
        added += 1;
    }

    if added > 0 {
        let _ = store.save();
    }
    let msg = match (added, skipped) {
        (a, s) if a > 0 && s > 0 => format!("已批量导入 {} 个已有文件夹为分类目标（跳过 {} 个已绑定）", a, s),
        (a, _) if a > 0 => format!("已批量导入 {} 个已有文件夹为分类目标", a),
        _ => "所选文件夹均已在分类目标列表中".to_string(),
    };
    Ok((store.state.categories.clone(), msg))
}

#[tauri::command]
fn promote_folder_to_category(
    path: String,
    state: State<'_, SharedState>,
) -> Result<(Vec<CategoryTarget>, String), String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let key = normalize_path_key(&path);
    if store
        .state
        .categories
        .iter()
        .any(|c| normalize_path_key(&c.target_path) == key)
    {
        return Ok((store.state.categories.clone(), "该文件夹已在分类目标列表中".to_string()));
    }
    let mut used_hotkeys: HashSet<String> = store
        .state
        .categories
        .iter()
        .filter_map(|c| c.hotkey.clone())
        .collect();
    let sort_order = store.state.categories.len() as i32;
    let cat = build_category_from_existing_folder(&path, sort_order, &mut used_hotkeys);
    let label = cat.name.clone();
    store.state.categories.push(cat);
    let _ = store.save();
    Ok((
        store.state.categories.clone(),
        format!("已将「{}」设为分类目标（可在批量分类与全屏精分中使用）", label),
    ))
}

#[tauri::command]
fn clean_empty_default_categories(
    ids: Vec<String>,
    state: State<'_, SharedState>,
) -> Result<(Vec<CategoryTarget>, String), String> {
    if ids.is_empty() {
        let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
        return Ok((store.state.categories.clone(), "没有可清理的空默认分类".to_string()));
    }
    let id_set: HashSet<String> = ids.into_iter().collect();
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let before = store.state.categories.len();
    store.state.categories.retain(|c| !id_set.contains(&c.id));
    let removed = before.saturating_sub(store.state.categories.len());
    for (idx, c) in store.state.categories.iter_mut().enumerate() {
        c.sort_order = idx as i32;
    }
    let _ = store.save();
    Ok((
        store.state.categories.clone(),
        format!("已清理 {} 个未使用的空默认分类（未删除任何文件）", removed),
    ))
}

#[tauri::command]
fn delete_category(id: String, state: State<'_, SharedState>) -> Result<Vec<CategoryTarget>, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    store.state.categories.retain(|c| c.id != id);
    let _ = store.save();
    Ok(store.state.categories.clone())
}

#[tauri::command]
fn pin_folder(
    path: String,
    include_subfolders: bool,
    state: State<'_, SharedState>,
) -> Result<Vec<PinnedFolder>, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let display_name = Path::new(&path)
        .file_name()
        .and_then(|s| s.to_str())
        .filter(|s| !s.is_empty())
        .unwrap_or(&path)
        .to_string();
    store.state.pinned_folders.retain(|p| p.path != path);
    store.state.pinned_folders.insert(
        0,
        PinnedFolder {
            path,
            display_name,
            include_subfolders,
            pinned_at_ms: now_ms(),
        },
    );
    let _ = store.save();
    Ok(store.state.pinned_folders.clone())
}

#[tauri::command]
fn unpin_folder(path: String, state: State<'_, SharedState>) -> Result<Vec<PinnedFolder>, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    store.state.pinned_folders.retain(|p| p.path != path);
    let _ = store.save();
    Ok(store.state.pinned_folders.clone())
}

#[derive(serde::Deserialize)]
#[serde(rename_all = "camelCase")]
struct SettingsPatch {
    theme_mode: Option<String>,
    accent_hex: Option<String>,
    bg_scrim_alpha: Option<f32>,
    bg_blur_px: Option<f32>,
    card_opacity: Option<f32>,
    conflict_policy: Option<ConflictPolicy>,
    discreet_mode: Option<bool>,
    disguise_private_names: Option<bool>,
    four_way_mode: Option<bool>,
    default_category_root: Option<String>,
    ai_use_onnx_builtin: Option<bool>,
    ai_use_windows_ocr: Option<bool>,
    ai_use_extension_models: Option<bool>,
    ai_hf_mirror: Option<bool>,
    vlm_enabled: Option<bool>,
    vlm_provider: Option<String>,
    vlm_base_url: Option<String>,
    vlm_model: Option<String>,
    vlm_api_key: Option<String>,
    app_lock_on_launch: Option<bool>,
    protect_private_categories: Option<bool>,
}

#[tauri::command]
fn update_settings(patch: SettingsPatch, state: State<'_, SharedState>) -> Result<PublicSettings, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let s = &mut store.state.settings;
    if let Some(v) = patch.theme_mode { s.theme_mode = v; }
    if let Some(v) = patch.accent_hex { s.accent_hex = v; }
    if let Some(v) = patch.bg_scrim_alpha { s.bg_scrim_alpha = v.clamp(0.0, 0.9); }
    if let Some(v) = patch.bg_blur_px { s.bg_blur_px = v.clamp(0.0, 32.0); }
    if let Some(v) = patch.card_opacity { s.card_opacity = v.clamp(0.45, 1.0); }
    if let Some(v) = patch.conflict_policy { s.conflict_policy = v; }
    if let Some(v) = patch.discreet_mode { s.discreet_mode = v; }
    if let Some(v) = patch.disguise_private_names { s.disguise_private_names = v; }
    if let Some(v) = patch.four_way_mode { s.four_way_mode = v; }
    if let Some(v) = patch.default_category_root {
        let trimmed = v.trim().to_string();
        s.default_category_root = if trimmed.is_empty() { None } else { Some(trimmed) };
    }
    if let Some(v) = patch.ai_use_onnx_builtin { s.ai_use_onnx_builtin = v; }
    if let Some(v) = patch.ai_use_windows_ocr { s.ai_use_windows_ocr = v; }
    if let Some(v) = patch.ai_use_extension_models { s.ai_use_extension_models = v; }
    if let Some(v) = patch.ai_hf_mirror { s.ai_hf_mirror = v; }
    if let Some(v) = patch.vlm_enabled { s.vlm_enabled = v; }
    if let Some(v) = patch.vlm_provider { s.vlm_provider = v; }
    if let Some(v) = patch.vlm_base_url { s.vlm_base_url = v; }
    if let Some(v) = patch.vlm_model { s.vlm_model = v; }
    if let Some(v) = patch.vlm_api_key { s.vlm_api_key = v; }
    if let Some(v) = patch.app_lock_on_launch { s.app_lock_on_launch = v; }
    if let Some(v) = patch.protect_private_categories { s.protect_private_categories = v; }
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn set_custom_background(source_path: String, state: State<'_, SharedState>) -> Result<PublicSettings, String> {
    let src = Path::new(&source_path);
    if !src.is_file() {
        return Err("背景图片文件不存在".into());
    }
    let (palette, recommend_dark) = extract_image_palette(src)?;

    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let dest = store.custom_bg_file();
    fs::copy(src, &dest).map_err(|e| format!("保存背景副本失败: {}", e))?;

    let s = &mut store.state.settings;
    s.bg_image_path = Some(dest.to_string_lossy().to_string());
    s.bg_extracted_palette = palette.clone();
    s.bg_is_dark_recommended = recommend_dark;
    if let Some(first) = palette.first() {
        s.accent_hex = first.clone();
    }
    s.theme_mode = "AUTO_BG".into();
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn clear_custom_background(state: State<'_, SharedState>) -> Result<PublicSettings, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let bg_file = store.custom_bg_file();
    if bg_file.exists() {
        let _ = fs::remove_file(&bg_file);
    }
    let s = &mut store.state.settings;
    s.bg_image_path = None;
    s.bg_extracted_palette.clear();
    if s.theme_mode == "AUTO_BG" {
        s.theme_mode = "DARK".into();
    }
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn set_pin(pin: String, state: State<'_, SharedState>) -> Result<PublicSettings, String> {
    let trimmed = pin.trim();
    if trimmed.len() != 4 || !trimmed.chars().all(|c| c.is_ascii_digit()) {
        return Err("请输入 4 位纯数字隐私密码".into());
    }
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let salt = security::generate_salt_hex();
    let hash = security::hash_pin(trimmed, &salt);
    store.state.settings.pin_salt = Some(salt);
    store.state.settings.pin_hash = Some(hash);
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn clear_pin(state: State<'_, SharedState>) -> Result<PublicSettings, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let s = &mut store.state.settings;
    s.pin_salt = None;
    s.pin_hash = None;
    s.app_lock_on_launch = false;
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn verify_pin_cmd(pin: String, state: State<'_, SharedState>) -> Result<bool, String> {
    let store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    match (&store.state.settings.pin_salt, &store.state.settings.pin_hash) {
        (Some(salt), Some(hash)) => Ok(security::verify_pin(&pin, salt, hash)),
        _ => Ok(true),
    }
}

#[tauri::command]
fn set_security_question(
    question: String,
    answer: String,
    state: State<'_, SharedState>,
) -> Result<PublicSettings, String> {
    if question.trim().len() < 2 || answer.trim().is_empty() {
        return Err("请填写完整的密保问题与答案".into());
    }
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let salt = security::generate_salt_hex();
    let hash = security::hash_security_answer(&answer, &salt);
    store.state.settings.security_question = question.trim().to_string();
    store.state.settings.security_salt = Some(salt);
    store.state.settings.security_answer_hash = Some(hash);
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn generate_recovery_code_cmd(state: State<'_, SharedState>) -> Result<(String, PublicSettings), String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let code = security::generate_recovery_code();
    let salt = security::generate_salt_hex();
    let hash = security::hash_recovery_code(&code, &salt);
    store.state.settings.recovery_salt = Some(salt);
    store.state.settings.recovery_code_hash = Some(hash);
    let _ = store.save();
    let pub_s = store.public_settings();
    Ok((code, pub_s))
}

#[tauri::command]
fn recover_pin_via_security_question(
    answer: String,
    new_pin: String,
    state: State<'_, SharedState>,
) -> Result<PublicSettings, String> {
    let trimmed = new_pin.trim();
    if trimmed.len() != 4 || !trimmed.chars().all(|c| c.is_ascii_digit()) {
        return Err("新密码必须为 4 位数字".into());
    }
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let ok = match (
        &store.state.settings.security_salt,
        &store.state.settings.security_answer_hash,
    ) {
        (Some(salt), Some(hash)) => security::verify_security_answer(&answer, salt, hash),
        _ => false,
    };
    if !ok {
        return Err("密保答案不正确".into());
    }
    let salt = security::generate_salt_hex();
    store.state.settings.pin_hash = Some(security::hash_pin(trimmed, &salt));
    store.state.settings.pin_salt = Some(salt);
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn recover_pin_via_recovery_code(
    code: String,
    new_pin: String,
    state: State<'_, SharedState>,
) -> Result<PublicSettings, String> {
    let trimmed = new_pin.trim();
    if trimmed.len() != 4 || !trimmed.chars().all(|c| c.is_ascii_digit()) {
        return Err("新密码必须为 4 位数字".into());
    }
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    let ok = match (
        &store.state.settings.recovery_salt,
        &store.state.settings.recovery_code_hash,
    ) {
        (Some(salt), Some(hash)) => security::verify_recovery_code(&code, salt, hash),
        _ => false,
    };
    if !ok {
        return Err("12 位备用恢复码不正确".into());
    }
    let salt = security::generate_salt_hex();
    store.state.settings.pin_hash = Some(security::hash_pin(trimmed, &salt));
    store.state.settings.pin_salt = Some(salt);
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn accept_legal_consent(version: u32, state: State<'_, SharedState>) -> Result<PublicSettings, String> {
    let mut store = state.store.lock().map_err(|_| "状态锁异常".to_string())?;
    store.state.settings.legal_consent_version = version;
    let _ = store.save();
    Ok(store.public_settings())
}

#[tauri::command]
fn reveal_file(path: String) -> Result<(), String> {
    reveal_in_explorer(Path::new(&path))
}

#[tauri::command]
fn check_for_updates() -> UpdateCheckResult {
    updater::check_github_release(APP_VERSION)
}

#[cfg_attr(mobile, tauri::mobile_entry_point)]
pub fn run() {
    let store = AppStore::load();
    let ai_runtime = AiRuntime::new(&store.data_dir);
    let ai_cache = AiCache::load(&store.data_dir);
    let media = start_media_server(store.thumb_cache_dir(), store.custom_bg_file());
    let shared = SharedState {
        store: Mutex::new(store),
        media,
        ai_runtime: Mutex::new(ai_runtime),
        ai_cache: Mutex::new(ai_cache),
    };

    tauri::Builder::default()
        .plugin(tauri_plugin_dialog::init())
        .plugin(tauri_plugin_opener::init())
        .manage(shared)
        .invoke_handler(tauri::generate_handler![
            bootstrap_app,
            scan_folder,
            analyze_visual_batch,
            analyze_ai_batch,
            list_ai_models,
            get_ai_status,
            download_ai_model,
            import_custom_onnx_model,
            delete_ai_model,
            fetch_vlm_models_cmd,
            categorize_files,
            transfer_files,
            trash_files,
            undo_batch,
            list_trash,
            restore_trash_items,
            empty_trash,
            list_history,
            inspect_category_statuses,
            count_folder_media,
            discover_existing_media_folders_cmd,
            list_child_subfolders_cmd,
            save_category,
            rebind_category_folder,
            import_folders_as_categories,
            promote_folder_to_category,
            clean_empty_default_categories,
            delete_category,
            pin_folder,
            unpin_folder,
            update_settings,
            set_custom_background,
            clear_custom_background,
            set_pin,
            clear_pin,
            verify_pin_cmd,
            set_security_question,
            generate_recovery_code_cmd,
            recover_pin_via_security_question,
            recover_pin_via_recovery_code,
            accept_legal_consent,
            reveal_file,
            check_for_updates,
        ])
        .run(tauri::generate_context!())
        .expect("error while running Rayline Desktop");
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::models::{SmartBucket, VisualSignals};
    use tempfile::TempDir;

    #[test]
    fn smart_classifier_handles_all_core_buckets() {
        let empty_v = VisualSignals::default();
        assert_eq!(
            classify_bucket("IMG_20261224.jpg", "jpg", MediaType::Image, 3_000_000, 4032, 3024, 0, false, true, &empty_v),
            SmartBucket::RealPhoto
        );
        assert_eq!(
            classify_bucket("Screenshot_2026.png", "png", MediaType::Image, 600_000, 1920, 1080, 0, false, false, &empty_v),
            SmartBucket::Screenshot
        );
        assert_eq!(
            classify_bucket("alpine_4k.jpg", "jpg", MediaType::Image, 4_500_000, 3840, 2160, 0, false, false, &empty_v),
            SmartBucket::Wallpaper
        );
        assert_eq!(
            classify_bucket("funny_cat.gif", "gif", MediaType::Gif, 320_000, 300, 300, 0, true, false, &empty_v),
            SmartBucket::MemeSticker
        );
        assert_eq!(
            classify_bucket("pixiv_128492_p0.png", "png", MediaType::Image, 1_800_000, 2000, 2800, 0, false, false, &empty_v),
            SmartBucket::AnimeArt
        );
        assert_eq!(
            classify_bucket("EP07_1080p.mp4", "mp4", MediaType::Video, 380_000_000, 1920, 1080, 24 * 60 * 1000, false, false, &empty_v),
            SmartBucket::AnimeEpisode
        );
        assert_eq!(
            classify_bucket("VID_20261224_180000.mp4", "mp4", MediaType::Video, 45_000_000, 1920, 1080, 25_000, false, false, &empty_v),
            SmartBucket::RecordedVideo
        );
        assert_eq!(
            classify_bucket("douyin_clip.mp4", "mp4", MediaType::Video, 12_000_000, 1080, 1920, 18_000, false, false, &empty_v),
            SmartBucket::DownloadedVideo
        );
    }

    #[test]
    fn mp4_mvhd_box_parser_reads_duration() {
        let dir = TempDir::new().unwrap();
        let mp4 = dir.path().join("sample.mp4");
        let mut mvhd = vec![0u8; 32];
        mvhd[0..4].copy_from_slice(&(32u32).to_be_bytes());
        mvhd[4..8].copy_from_slice(b"mvhd");
        mvhd[20..24].copy_from_slice(&(1000u32).to_be_bytes());
        mvhd[24..28].copy_from_slice(&(1_440_000u32).to_be_bytes());

        let mut moov = Vec::new();
        moov.extend_from_slice(&((8 + mvhd.len()) as u32).to_be_bytes());
        moov.extend_from_slice(b"moov");
        moov.extend_from_slice(&mvhd);
        fs::write(&mp4, &moov).unwrap();

        let (dur_ms, _, _) = classifier::parse_mp4_metadata(&mp4).expect("should parse mvhd");
        assert_eq!(dur_ms, 1_440_000);
    }

    #[test]
    fn security_pin_and_dual_recovery_verify_cleanly() {
        let salt = security::generate_salt_hex();
        let pin_hash = security::hash_pin("2580", &salt);
        assert!(security::verify_pin("2580", &salt, &pin_hash));
        assert!(!security::verify_pin("0000", &salt, &pin_hash));

        let q_salt = security::generate_salt_hex();
        let q_hash = security::hash_security_answer("  My  Cat ", &q_salt);
        assert!(security::verify_security_answer("my cat", &q_salt, &q_hash));
        assert!(!security::verify_security_answer("my dog", &q_salt, &q_hash));

        let code = security::generate_recovery_code();
        assert_eq!(code.len(), 14);
        let r_salt = security::generate_salt_hex();
        let r_hash = security::hash_recovery_code(&code, &r_salt);
        assert!(security::verify_recovery_code(
            &code.replace('-', "").to_lowercase(),
            &r_salt,
            &r_hash
        ));
    }

    #[test]
    fn file_ops_move_rename_conflict_trash_restore_and_undo() {
        let dir = TempDir::new().unwrap();
        let src_dir = dir.path().join("src");
        let dst_dir = dir.path().join("dst");
        let trash_dir = dir.path().join(".Rayline_Trash");
        fs::create_dir_all(&src_dir).unwrap();
        fs::create_dir_all(&dst_dir).unwrap();

        let f1 = src_dir.join("photo.jpg");
        let existing = dst_dir.join("photo.jpg");
        fs::write(&f1, b"new-content").unwrap();
        fs::write(&existing, b"old-content").unwrap();

        let op = execute_transfer(
            &f1,
            &dst_dir,
            OperationAction::Move,
            ConflictPolicy::AutoRename,
            "b1",
            "test",
            true,
        )
        .unwrap()
        .expect("should produce op");

        assert!(!f1.exists());
        assert!(dst_dir.join(".nomedia").exists());
        assert!(dst_dir.join("photo (1).jpg").exists());
        assert_eq!(fs::read(&existing).unwrap(), b"old-content");

        undo_operation(&op).unwrap();
        assert!(f1.exists());
        assert!(!dst_dir.join("photo (1).jpg").exists());

        let (tr, _op2) = move_to_trash(&f1, &trash_dir, MediaType::Image, "b2").unwrap();
        assert!(!f1.exists());
        assert!(Path::new(&tr.trash_path).exists());
        assert!(trash_dir.join(".nomedia").exists());

        restore_trash_entry(&tr).unwrap();
        assert!(f1.exists());
        assert!(!Path::new(&tr.trash_path).exists());
    }

    #[test]
    fn semver_update_comparison_works() {
        assert!(updater::is_newer_version("v1.5.0", "1.4.0"));
        assert!(updater::is_newer_version("v1.10.0", "1.4.0"));
        assert!(updater::is_newer_version("1.4.0", "1.4.0-beta1"));
        assert!(!updater::is_newer_version("v1.4.0", "1.4.0"));
        assert!(!updater::is_newer_version("v1.3.0", "1.4.0"));
    }

    #[test]
    fn vlm_json_parser_handles_fenced_and_plain_json() {
        let fenced = "```json\n{\"tags\":[\"二次元\",\"插画\"],\"suggestedCategory\":\"二次元\",\"isAnimeStyle\":true,\"hasSensitiveHint\":false,\"hasFace\":false,\"hasHeavyText\":false,\"hasScenery\":true,\"summary\":\"动漫风景插画\"}\n```";
        let parsed = ai_engine::parse_vlm_json(fenced).expect("should parse fenced JSON");
        assert!(parsed.is_anime_style);
        assert!(parsed.has_scenery);
        assert_eq!(parsed.suggested_category.as_deref(), Some("二次元"));
        assert_eq!(parsed.tags.len(), 2);
    }

    #[test]
    fn existing_folder_category_builder_assigns_metadata_and_hotkeys() {
        let mut used = HashSet::from(["1".to_string(), "2".to_string()]);
        let wall = build_category_from_existing_folder("D:/图库/高清壁纸", 0, &mut used);
        assert_eq!(wall.name, "高清壁纸");
        assert_eq!(wall.icon_key, "image");
        assert_eq!(wall.hotkey.as_deref(), Some("3"));

        let priv_cat = build_category_from_existing_folder("D:/图库/私密收藏", 1, &mut used);
        assert!(priv_cat.is_private);
        assert!(priv_cat.create_no_media);
        assert_eq!(priv_cat.disguised_name, "系统归档");
        assert_eq!(priv_cat.hotkey.as_deref(), Some("4"));

        assert!(is_default_preset_path("C:\\Users\\A\\Pictures\\Rayline\\照片"));
        assert!(!is_default_preset_path("D:\\MyAlbums\\壁纸"));
    }

    #[test]
    fn builtin_onnx_models_execute_when_present() {
        let tmp = TempDir::new().unwrap();
        let mut rt = AiRuntime::new(tmp.path());
        if rt.resolve_model_file(ai_engine::YUNET_FILENAME).is_some()
            && rt.resolve_model_file(ai_engine::MOBILENET_FILENAME).is_some()
        {
            let img = image::DynamicImage::ImageRgb8(image::RgbImage::from_fn(256, 256, |x, y| {
                image::Rgb([(x % 255) as u8, (y % 255) as u8, 128])
            }));
            let faces = rt.run_yunet_face_count(&img).expect("YuNet should run");
            assert_eq!(faces, 0);
            let (labels, _, _, _) = rt
                .run_mobilenet_v2(&img)
                .expect("MobileNetV2 should run");
            assert!(!labels.is_empty());
        }
    }
}
