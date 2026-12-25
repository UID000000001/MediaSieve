use crate::models::{
    AppSettings, CategoryTarget, FolderSummary, OperationRecord, PinnedFolder, RecentFolder,
    TrashEntry,
};
use serde::{Deserialize, Serialize};
use std::fs;
use std::path::{Path, PathBuf};

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct PersistedState {
    pub settings: AppSettings,
    pub categories: Vec<CategoryTarget>,
    pub pinned_folders: Vec<PinnedFolder>,
    pub recent_folders: Vec<RecentFolder>,
    pub trash_entries: Vec<TrashEntry>,
    pub operations: Vec<OperationRecord>,
}

pub struct AppStore {
    pub data_dir: PathBuf,
    pub is_portable: bool,
    pub state: PersistedState,
}

impl AppStore {
    pub fn load() -> Self {
        let (data_dir, is_portable) = resolve_data_dir();
        let _ = fs::create_dir_all(&data_dir);
        let state_path = data_dir.join("state.json");

        let mut state: PersistedState = fs::read_to_string(&state_path)
            .ok()
            .and_then(|s| serde_json::from_str(&s).ok())
            .unwrap_or_default();

        if state.categories.is_empty() {
            state.categories = default_categories();
        }
        // Validate background image file still exists
        if let Some(ref bg) = state.settings.bg_image_path {
            if !Path::new(bg).exists() {
                state.settings.bg_image_path = None;
            }
        }
        // Prune trash entries whose files were externally deleted
        state
            .trash_entries
            .retain(|e| Path::new(&e.trash_path).exists());

        let store = Self {
            data_dir,
            is_portable,
            state,
        };
        let _ = store.save();
        store
    }

    pub fn save(&self) -> Result<(), String> {
        fs::create_dir_all(&self.data_dir).map_err(|e| e.to_string())?;
        let target = self.data_dir.join("state.json");
        let tmp = self.data_dir.join("state.json.tmp");
        let json = serde_json::to_string_pretty(&self.state).map_err(|e| e.to_string())?;
        fs::write(&tmp, json).map_err(|e| e.to_string())?;
        if fs::rename(&tmp, &target).is_err() {
            let _ = fs::remove_file(&target);
            fs::rename(&tmp, &target).map_err(|e| e.to_string())?;
        }
        Ok(())
    }

    pub fn effective_default_category_root(&self) -> String {
        if let Some(ref custom) = self.state.settings.default_category_root {
            if !custom.trim().is_empty() {
                return custom.trim().to_string();
            }
        }
        default_pic_root().to_string_lossy().to_string()
    }

    pub fn public_settings(&self) -> crate::models::PublicSettings {
        self.state.settings.to_public(
            self.is_portable,
            self.data_dir.to_string_lossy().to_string(),
            self.effective_default_category_root(),
        )
    }

    pub fn trash_dir(&self) -> PathBuf {
        self.data_dir.join(".Rayline_Trash")
    }

    pub fn thumb_cache_dir(&self) -> PathBuf {
        self.data_dir.join("thumbs")
    }

    pub fn custom_bg_file(&self) -> PathBuf {
        self.data_dir.join("custom_bg.img")
    }
}

pub fn default_pic_root() -> PathBuf {
    dirs::picture_dir()
        .or_else(|| dirs::home_dir().map(|h| h.join("Pictures")))
        .unwrap_or_else(|| PathBuf::from("Pictures"))
        .join("Rayline")
}

fn resolve_data_dir() -> (PathBuf, bool) {
    if let Ok(exe) = std::env::current_exe() {
        if let Some(dir) = exe.parent() {
            if dir.join("portable.flag").exists() || dir.join(".portable").exists() {
                return (dir.join("rayline-data"), true);
            }
        }
    }
    let base = dirs::data_dir()
        .or_else(dirs::home_dir)
        .unwrap_or_else(|| PathBuf::from("."));
    (base.join("Rayline"), false)
}

pub fn default_categories() -> Vec<CategoryTarget> {
    let pic_root = default_pic_root();
    let vid_root = dirs::video_dir()
        .or_else(|| dirs::home_dir().map(|h| h.join("Videos")))
        .unwrap_or_else(|| PathBuf::from("Videos"))
        .join("Rayline");

    let p = |sub: &str| pic_root.join(sub).to_string_lossy().to_string();
    let v = |sub: &str| vid_root.join(sub).to_string_lossy().to_string();

    vec![
        CategoryTarget {
            id: "cat_photo".into(),
            name: "照片".into(),
            disguised_name: "照片".into(),
            target_path: p("照片"),
            color_hex: "#10B981".into(),
            icon_key: "camera".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 0,
            hotkey: Some("1".into()),
            gesture_direction: None,
        },
        CategoryTarget {
            id: "cat_wallpaper".into(),
            name: "壁纸".into(),
            disguised_name: "壁纸".into(),
            target_path: p("壁纸"),
            color_hex: "#0EA5E9".into(),
            icon_key: "image".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 1,
            hotkey: Some("2".into()),
            gesture_direction: Some("UP".into()),
        },
        CategoryTarget {
            id: "cat_screenshot".into(),
            name: "截图".into(),
            disguised_name: "截图".into(),
            target_path: p("截图"),
            color_hex: "#3B82F6".into(),
            icon_key: "monitor".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 2,
            hotkey: Some("3".into()),
            gesture_direction: None,
        },
        CategoryTarget {
            id: "cat_meme".into(),
            name: "表情包".into(),
            disguised_name: "表情包".into(),
            target_path: p("表情包"),
            color_hex: "#F59E0B".into(),
            icon_key: "smile".into(),
            create_no_media: true,
            is_private: false,
            sort_order: 3,
            hotkey: Some("4".into()),
            gesture_direction: None,
        },
        CategoryTarget {
            id: "cat_anime".into(),
            name: "二次元".into(),
            disguised_name: "二次元".into(),
            target_path: p("二次元"),
            color_hex: "#EC4899".into(),
            icon_key: "sparkles".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 4,
            hotkey: Some("5".into()),
            gesture_direction: Some("RIGHT".into()),
        },
        CategoryTarget {
            id: "cat_private".into(),
            name: "私密收藏".into(),
            disguised_name: "系统归档".into(),
            target_path: p(".PrivateVault"),
            color_hex: "#F43F5E".into(),
            icon_key: "lock".into(),
            create_no_media: true,
            is_private: true,
            sort_order: 5,
            hotkey: Some("6".into()),
            gesture_direction: Some("LEFT".into()),
        },
        CategoryTarget {
            id: "cat_rec_video".into(),
            name: "拍摄视频".into(),
            disguised_name: "拍摄视频".into(),
            target_path: v("拍摄视频"),
            color_hex: "#14B8A6".into(),
            icon_key: "video".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 6,
            hotkey: Some("7".into()),
            gesture_direction: None,
        },
        CategoryTarget {
            id: "cat_anime_ep".into(),
            name: "动漫".into(),
            disguised_name: "动漫".into(),
            target_path: v("动漫"),
            color_hex: "#6366F1".into(),
            icon_key: "tv".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 7,
            hotkey: Some("8".into()),
            gesture_direction: None,
        },
        CategoryTarget {
            id: "cat_dl_video".into(),
            name: "下载视频".into(),
            disguised_name: "下载视频".into(),
            target_path: v("下载视频"),
            color_hex: "#0284C7".into(),
            icon_key: "film".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 8,
            hotkey: Some("9".into()),
            gesture_direction: None,
        },
        CategoryTarget {
            id: "cat_other".into(),
            name: "其他".into(),
            disguised_name: "其他".into(),
            target_path: p("其他"),
            color_hex: "#64748B".into(),
            icon_key: "folder".into(),
            create_no_media: false,
            is_private: false,
            sort_order: 9,
            hotkey: Some("0".into()),
            gesture_direction: None,
        },
    ]
}

pub fn normalize_path_key(path: &str) -> String {
    let trimmed = path.trim().trim_end_matches(['/', '\\']);
    let resolved = fs::canonicalize(trimmed)
        .map(|p| p.to_string_lossy().to_string())
        .unwrap_or_else(|_| trimmed.to_string());
    let unified = resolved.replace('\\', "/");
    #[cfg(target_os = "windows")]
    {
        unified.to_ascii_lowercase()
    }
    #[cfg(not(target_os = "windows"))]
    {
        unified
    }
}

pub fn is_default_preset_path(path: &str) -> bool {
    let norm = path.replace('\\', "/").to_ascii_lowercase();
    norm.contains("/pictures/rayline/")
        || norm.contains("/videos/rayline/")
        || norm.contains("/pictures/mediasieve/")
        || norm.contains("/movies/mediasieve/")
}

pub fn build_category_from_existing_folder(
    path: &str,
    sort_order: i32,
    used_hotkeys: &mut std::collections::HashSet<String>,
) -> CategoryTarget {
    let p = Path::new(path);
    let name = p
        .file_name()
        .and_then(|s| s.to_str())
        .filter(|s| !s.trim().is_empty())
        .unwrap_or(path)
        .to_string();
    let lower = name.to_ascii_lowercase();
    let has_nomedia = p.join(".nomedia").exists();
    let is_private = contains_kw(
        &lower,
        &["私密", "秘密", "隐私", "private", "vault", "secret", "nsfw", "r18", "色图"],
    );

    let auto_colors = [
        "#0EA5E9", "#6366F1", "#10B981", "#F43F5E", "#F59E0B", "#EC4899", "#14B8A6", "#8B5CF6",
    ];
    let (icon_key, color_hex) = if is_private {
        ("lock", "#F43F5E")
    } else if contains_kw(&lower, &["壁纸", "wallpaper", "背景"]) {
        ("image", "#0EA5E9")
    } else if contains_kw(&lower, &["表情", "斗图", "meme", "sticker", "emoji"]) {
        ("smile", "#F59E0B")
    } else if contains_kw(&lower, &["截屏", "截图", "screenshot", "screen"]) {
        ("monitor", "#3B82F6")
    } else if contains_kw(&lower, &["二次元", "插画", "立绘", "pixiv", "anime", "illust"]) {
        ("sparkles", "#EC4899")
    } else if contains_kw(&lower, &["动漫", "番剧", "剧集"]) {
        ("tv", "#6366F1")
    } else if contains_kw(&lower, &["视频", "录像", "电影", "video", "movie"]) {
        ("video", "#14B8A6")
    } else if contains_kw(&lower, &["照片", "相机", "camera", "dcim", "photo"]) {
        ("camera", "#10B981")
    } else {
        ("folder", auto_colors[(sort_order.max(0) as usize) % auto_colors.len()])
    };

    let suggest_nomedia = has_nomedia
        || is_private
        || contains_kw(&lower, &["表情", "斗图", "meme", "sticker", "emoji"]);

    let hotkey = ["1", "2", "3", "4", "5", "6", "7", "8", "9", "0"]
        .iter()
        .find(|k| !used_hotkeys.contains(**k))
        .map(|k| {
            used_hotkeys.insert(k.to_string());
            k.to_string()
        });

    CategoryTarget {
        id: crate::file_ops::new_id("cat"),
        name: name.clone(),
        disguised_name: if is_private {
            "系统归档".to_string()
        } else {
            name
        },
        target_path: path.to_string(),
        color_hex: color_hex.to_string(),
        icon_key: icon_key.to_string(),
        create_no_media: suggest_nomedia,
        is_private,
        sort_order,
        hotkey,
        gesture_direction: None,
    }
}

fn contains_kw(haystack: &str, needles: &[&str]) -> bool {
    needles.iter().any(|n| haystack.contains(n))
}

pub fn discover_system_folders() -> Vec<FolderSummary> {
    let candidates: Vec<(Option<PathBuf>, &str)> = vec![
        (dirs::download_dir(), "下载 (Downloads)"),
        (dirs::picture_dir(), "图片 (Pictures)"),
        (dirs::video_dir(), "视频 (Videos)"),
        (dirs::desktop_dir(), "桌面 (Desktop)"),
        (
            dirs::picture_dir().map(|p| p.join("Screenshots")),
            "系统截图 (Screenshots)",
        ),
        (
            dirs::document_dir().map(|p| p.join("WeChat Files")),
            "微信文件 (WeChat Files)",
        ),
        (
            dirs::document_dir().map(|p| p.join("Tencent Files")),
            "QQ 文件 (Tencent Files)",
        ),
    ];

    candidates
        .into_iter()
        .filter_map(|(opt, label)| {
            let path = opt?;
            if !path.exists() || !path.is_dir() {
                return None;
            }
            let count = count_top_level_media(&path);
            Some(FolderSummary {
                path: path.to_string_lossy().to_string(),
                display_name: label.to_string(),
                media_count: count,
                exists: true,
            })
        })
        .collect()
}

/// Scans Pictures / Videos / Downloads / Desktop / WeChat / Tencent up to 2 levels deep
/// to surface existing real folders containing media for one-click batch category import.
pub fn discover_existing_media_folders() -> Vec<crate::models::DiscoveredFolder> {
    let roots: Vec<PathBuf> = [
        dirs::picture_dir(),
        dirs::video_dir(),
        dirs::download_dir(),
        dirs::desktop_dir(),
        dirs::document_dir().map(|d| d.join("WeChat Files")),
        dirs::document_dir().map(|d| d.join("Tencent Files")),
    ]
    .into_iter()
    .flatten()
    .collect();

    let mut seen = std::collections::HashSet::new();
    let mut results = Vec::new();

    fn walk_dir(
        dir: &Path,
        depth: usize,
        seen: &mut std::collections::HashSet<String>,
        out: &mut Vec<crate::models::DiscoveredFolder>,
    ) {
        if !dir.exists() || !dir.is_dir() {
            return;
        }
        let name = dir
            .file_name()
            .and_then(|s| s.to_str())
            .unwrap_or("")
            .to_string();
        if name.starts_with('.') || name == ".Rayline_Trash" || name == ".MediaSieve_Trash" {
            return;
        }
        let key = normalize_path_key(&dir.to_string_lossy());
        if !seen.insert(key) {
            return;
        }
        let Ok(rd) = fs::read_dir(dir) else {
            return;
        };
        let mut media_count = 0usize;
        let mut child_dirs = Vec::new();
        for entry in rd.flatten() {
            let p = entry.path();
            if p.is_dir() {
                let cn = entry.file_name().to_string_lossy().to_string();
                if !cn.starts_with('.') && cn != ".Rayline_Trash" && cn != ".MediaSieve_Trash" {
                    child_dirs.push(p);
                }
            } else if crate::classifier::detect_media_type(&p).is_some() {
                media_count += 1;
            }
        }
        if media_count > 0 {
            out.push(crate::models::DiscoveredFolder {
                path: dir.to_string_lossy().to_string(),
                name: if name.is_empty() {
                    dir.to_string_lossy().to_string()
                } else {
                    name
                },
                media_count,
                child_dir_count: child_dirs.len(),
                has_no_media: dir.join(".nomedia").exists(),
            });
        }
        if depth < 2 {
            for sub in child_dirs {
                walk_dir(&sub, depth + 1, seen, out);
            }
        }
    }

    for r in roots {
        walk_dir(&r, 0, &mut seen, &mut results);
    }
    results.sort_by(|a, b| b.media_count.cmp(&a.media_count));
    results
}

pub fn list_child_subfolders(parent: &Path) -> Vec<crate::models::DiscoveredFolder> {
    let Ok(rd) = fs::read_dir(parent) else {
        return vec![];
    };
    let mut list = Vec::new();
    for entry in rd.flatten() {
        let p = entry.path();
        if !p.is_dir() {
            continue;
        }
        let name = entry.file_name().to_string_lossy().to_string();
        if name.starts_with('.') || name == ".Rayline_Trash" || name == ".MediaSieve_Trash" {
            continue;
        }
        let media_count = count_top_level_media(&p);
        let child_dir_count = fs::read_dir(&p)
            .ok()
            .map(|r| r.flatten().filter(|e| e.path().is_dir()).count())
            .unwrap_or(0);
        list.push(crate::models::DiscoveredFolder {
            path: p.to_string_lossy().to_string(),
            name,
            media_count,
            child_dir_count,
            has_no_media: p.join(".nomedia").exists(),
        });
    }
    list.sort_by(|a, b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));
    list
}

pub fn count_top_level_media(dir: &Path) -> usize {
    let Ok(entries) = fs::read_dir(dir) else {
        return 0;
    };
    entries
        .flatten()
        .filter(|e| crate::classifier::detect_media_type(&e.path()).is_some())
        .count()
}
