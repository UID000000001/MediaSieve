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
    let pic_root = dirs::picture_dir()
        .or_else(|| dirs::home_dir().map(|h| h.join("Pictures")))
        .unwrap_or_else(|| PathBuf::from("Pictures"))
        .join("Rayline");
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

fn count_top_level_media(dir: &Path) -> usize {
    let Ok(entries) = fs::read_dir(dir) else {
        return 0;
    };
    entries
        .flatten()
        .filter(|e| crate::classifier::detect_media_type(&e.path()).is_some())
        .count()
}
