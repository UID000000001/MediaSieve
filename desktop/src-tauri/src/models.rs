use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum MediaType {
    Image,
    Gif,
    Video,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum SmartBucket {
    RealPhoto,
    Screenshot,
    Wallpaper,
    MemeSticker,
    AnimeArt,
    RecordedVideo,
    AnimeEpisode,
    DownloadedVideo,
    OtherDownload,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum Orientation {
    Portrait,
    Landscape,
    Square,
    Unknown,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ResolutionTier {
    Low,
    Hd,
    TwoK,
    FourK,
    Unknown,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum ConflictPolicy {
    AutoRename,
    Skip,
    Overwrite,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "SCREAMING_SNAKE_CASE")]
pub enum OperationAction {
    Move,
    Copy,
    Trash,
}

#[derive(Debug, Clone, Serialize, Deserialize, Default)]
#[serde(rename_all = "camelCase")]
pub struct VisualSignals {
    pub analyzed: bool,
    pub anime_score: f32,
    pub screenshot_score: f32,
    pub photo_score: f32,
    pub tags: Vec<String>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct MediaItem {
    pub path: String,
    pub name: String,
    pub ext: String,
    pub media_type: MediaType,
    pub size_bytes: u64,
    pub modified_ms: i64,
    pub width: u32,
    pub height: u32,
    pub duration_ms: u64,
    pub is_animated: bool,
    pub has_exif_camera: bool,
    pub camera_model: Option<String>,
    pub bucket: SmartBucket,
    pub orientation: Orientation,
    pub resolution_tier: ResolutionTier,
    pub visual: VisualSignals,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct CategoryTarget {
    pub id: String,
    pub name: String,
    pub disguised_name: String,
    pub target_path: String,
    pub color_hex: String,
    pub icon_key: String,
    pub create_no_media: bool,
    pub is_private: bool,
    pub sort_order: i32,
    pub hotkey: Option<String>,
    pub gesture_direction: Option<String>, // UP | DOWN | LEFT | RIGHT
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PinnedFolder {
    pub path: String,
    pub display_name: String,
    pub include_subfolders: bool,
    pub pinned_at_ms: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct RecentFolder {
    pub path: String,
    pub display_name: String,
    pub item_count: usize,
    pub last_opened_ms: i64,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TrashEntry {
    pub id: String,
    pub original_path: String,
    pub trash_path: String,
    pub file_name: String,
    pub size_bytes: u64,
    pub trashed_at_ms: i64,
    pub media_type: MediaType,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OperationRecord {
    pub id: String,
    pub batch_id: String,
    pub action: OperationAction,
    pub source_path: String,
    pub dest_path: String,
    pub label: String,
    pub timestamp_ms: i64,
    pub undone: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct FolderSummary {
    pub path: String,
    pub display_name: String,
    pub media_count: usize,
    pub exists: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AppSettings {
    pub theme_mode: String, // "DARK" | "LIGHT" | "SYSTEM" | "AUTO_BG"
    pub accent_hex: String,
    pub bg_image_path: Option<String>,
    pub bg_extracted_palette: Vec<String>,
    pub bg_is_dark_recommended: bool,
    pub bg_scrim_alpha: f32,
    pub bg_blur_px: f32,
    pub card_opacity: f32,
    pub conflict_policy: ConflictPolicy,
    pub discreet_mode: bool,
    pub disguise_private_names: bool,
    pub four_way_mode: bool,
    pub pin_salt: Option<String>,
    pub pin_hash: Option<String>,
    pub app_lock_on_launch: bool,
    pub protect_private_categories: bool,
    pub security_question: String,
    pub security_salt: Option<String>,
    pub security_answer_hash: Option<String>,
    pub recovery_salt: Option<String>,
    pub recovery_code_hash: Option<String>,
    pub legal_consent_version: u32,
}

impl Default for AppSettings {
    fn default() -> Self {
        Self {
            theme_mode: "DARK".to_string(),
            accent_hex: "#0EA5E9".to_string(),
            bg_image_path: None,
            bg_extracted_palette: vec![],
            bg_is_dark_recommended: true,
            bg_scrim_alpha: 0.52,
            bg_blur_px: 12.0,
            card_opacity: 0.88,
            conflict_policy: ConflictPolicy::AutoRename,
            discreet_mode: false,
            disguise_private_names: false,
            four_way_mode: false,
            pin_salt: None,
            pin_hash: None,
            app_lock_on_launch: false,
            protect_private_categories: true,
            security_question: String::new(),
            security_salt: None,
            security_answer_hash: None,
            recovery_salt: None,
            recovery_code_hash: None,
            legal_consent_version: 0,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct PublicSettings {
    pub theme_mode: String,
    pub accent_hex: String,
    pub has_bg_image: bool,
    pub bg_extracted_palette: Vec<String>,
    pub bg_is_dark_recommended: bool,
    pub bg_scrim_alpha: f32,
    pub bg_blur_px: f32,
    pub card_opacity: f32,
    pub conflict_policy: ConflictPolicy,
    pub discreet_mode: bool,
    pub disguise_private_names: bool,
    pub four_way_mode: bool,
    pub has_pin: bool,
    pub app_lock_on_launch: bool,
    pub protect_private_categories: bool,
    pub has_security_question: bool,
    pub security_question: String,
    pub has_recovery_code: bool,
    pub legal_consent_version: u32,
    pub is_portable_mode: bool,
    pub data_dir: String,
}

impl AppSettings {
    pub fn to_public(&self, is_portable: bool, data_dir: String) -> PublicSettings {
        PublicSettings {
            theme_mode: self.theme_mode.clone(),
            accent_hex: self.accent_hex.clone(),
            has_bg_image: self.bg_image_path.is_some(),
            bg_extracted_palette: self.bg_extracted_palette.clone(),
            bg_is_dark_recommended: self.bg_is_dark_recommended,
            bg_scrim_alpha: self.bg_scrim_alpha,
            bg_blur_px: self.bg_blur_px,
            card_opacity: self.card_opacity,
            conflict_policy: self.conflict_policy,
            discreet_mode: self.discreet_mode,
            disguise_private_names: self.disguise_private_names,
            four_way_mode: self.four_way_mode,
            has_pin: self.pin_hash.is_some(),
            app_lock_on_launch: self.app_lock_on_launch,
            protect_private_categories: self.protect_private_categories,
            has_security_question: self.security_answer_hash.is_some()
                && !self.security_question.trim().is_empty(),
            security_question: self.security_question.clone(),
            has_recovery_code: self.recovery_code_hash.is_some(),
            legal_consent_version: self.legal_consent_version,
            is_portable_mode: is_portable,
            data_dir,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AppBootstrap {
    pub version: String,
    pub media_base_url: String,
    pub media_token: String,
    pub settings: PublicSettings,
    pub categories: Vec<CategoryTarget>,
    pub pinned_folders: Vec<PinnedFolder>,
    pub recent_folders: Vec<RecentFolder>,
    pub system_folders: Vec<FolderSummary>,
    pub trash_count: usize,
    pub history_count: usize,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct BatchActionResult {
    pub batch_id: String,
    pub succeeded: usize,
    pub skipped: usize,
    pub failed: usize,
    pub moved_paths: Vec<String>,
    pub message: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UpdateCheckResult {
    pub status: String, // "UPDATE_AVAILABLE" | "UP_TO_DATE" | "ERROR"
    pub current_version: String,
    pub latest_tag: Option<String>,
    pub title: Option<String>,
    pub release_notes: Option<String>,
    pub release_page_url: Option<String>,
    pub windows_installer_url: Option<String>,
    pub windows_installer_name: Option<String>,
    pub windows_portable_url: Option<String>,
    pub windows_portable_name: Option<String>,
    pub error_message: Option<String>,
}
