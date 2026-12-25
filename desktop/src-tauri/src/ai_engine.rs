use crate::classifier::analyze_image_visuals;
use crate::models::{
    AiCapabilitiesStatus, AiModelInfo, AppSettings, VisualSignals, VlmTestResult,
};
use base64::Engine as _;
use image::imageops::FilterType;
use image::DynamicImage;
use serde::{Deserialize, Serialize};
use sha2::{Digest, Sha256};
use std::collections::HashMap;
use std::fs::{self, File};
use std::io::{Cursor, Read, Write};
use std::path::{Path, PathBuf};
use std::time::Duration;
use tract_onnx::prelude::*;
use tract_onnx::tract_hir::infer::Factoid;
use tract_onnx::tract_hir::internal::DimLike;

type RunnableModel = SimplePlan<TypedFact, Box<dyn TypedOp>, Graph<TypedFact, Box<dyn TypedOp>>>;

pub const YUNET_FILENAME: &str = "face_detection_yunet_2023mar.onnx";
pub const MOBILENET_FILENAME: &str = "mobilenetv2-12.onnx";
pub const IMAGENET_LABELS_FILENAME: &str = "imagenet_classes.txt";
pub const ANIME_REAL_FILENAME: &str = "anime_real_mv3.onnx";
pub const ANIME_RATING_FILENAME: &str = "anime_rating_mv3.onnx";

const YUNET_SHA256: &str = "8f2383e4dd3cfbb4553ea8718107fc0423210dc964f9f4280604804ed2552fa4";
const MOBILENET_SHA256: &str = "c0c3f76d93fa3fd6580652a45618618a220fced18babf65774ed169de0432ad5";
const ANIME_REAL_SHA256: &str = "c02d68cc7f56dbcbcd4f41a10df190385c1f963f22c4eefb8d162869800ed3b0";
const ANIME_RATING_SHA256: &str = "76e5c44704421e2b6431a2dbb395f8943e205e59f415a5614b16f0601b55544d";

#[derive(Debug, Clone, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct CachedAiEntry {
    pub size_bytes: u64,
    pub modified_ms: i64,
    pub signals: VisualSignals,
}

#[derive(Default)]
pub struct AiCache {
    pub entries: HashMap<String, CachedAiEntry>,
}

impl AiCache {
    pub fn load(data_dir: &Path) -> Self {
        let p = data_dir.join("ai_cache.json");
        let entries = fs::read_to_string(&p)
            .ok()
            .and_then(|s| serde_json::from_str::<HashMap<String, CachedAiEntry>>(&s).ok())
            .unwrap_or_default();
        Self { entries }
    }

    pub fn save(&self, data_dir: &Path) {
        let _ = fs::create_dir_all(data_dir);
        let target = data_dir.join("ai_cache.json");
        let tmp = data_dir.join("ai_cache.json.tmp");
        if let Ok(json) = serde_json::to_string(&self.entries) {
            if fs::write(&tmp, json).is_ok() {
                if fs::rename(&tmp, &target).is_err() {
                    let _ = fs::remove_file(&target);
                    let _ = fs::rename(&tmp, &target);
                }
            }
        }
    }

    pub fn get_fresh(&self, path: &str, size_bytes: u64, modified_ms: i64) -> Option<VisualSignals> {
        self.entries.get(path).and_then(|e| {
            if e.size_bytes == size_bytes && e.modified_ms == modified_ms {
                Some(e.signals.clone())
            } else {
                None
            }
        })
    }

    pub fn put(&mut self, path: String, size_bytes: u64, modified_ms: i64, signals: VisualSignals) {
        self.entries.insert(
            path,
            CachedAiEntry {
                size_bytes,
                modified_ms,
                signals,
            },
        );
        // Cap cache size reasonably so JSON stays fast
        if self.entries.len() > 25_000 {
            let keys: Vec<String> = self.entries.keys().take(5_000).cloned().collect();
            for k in keys {
                self.entries.remove(&k);
            }
        }
    }
}

struct CustomOnnxEntry {
    name: String,
    model: RunnableModel,
    labels: Vec<String>,
    input_h: usize,
    input_w: usize,
}

pub struct AiRuntime {
    pub models_dir: PathBuf,
    pub bundled_dirs: Vec<PathBuf>,
    yunet: Option<RunnableModel>,
    mobilenet: Option<(RunnableModel, Vec<String>)>,
    anime_real: Option<RunnableModel>,
    anime_rating: Option<RunnableModel>,
    custom_models: Option<Vec<CustomOnnxEntry>>,
}

impl AiRuntime {
    pub fn new(data_dir: &Path) -> Self {
        let models_dir = data_dir.join("models");
        let _ = fs::create_dir_all(&models_dir);
        let _ = fs::create_dir_all(models_dir.join("custom"));

        let mut bundled_dirs = Vec::new();
        if let Ok(exe) = std::env::current_exe() {
            if let Some(dir) = exe.parent() {
                bundled_dirs.push(dir.join("models"));
                bundled_dirs.push(dir.join("resources").join("models"));
                // Also support Tauri MSI/NSIS resource layout where resources are unpacked beside exe
                bundled_dirs.push(dir.to_path_buf());
            }
        }
        let manifest_models = PathBuf::from(env!("CARGO_MANIFEST_DIR"))
            .join("resources")
            .join("models");
        bundled_dirs.push(manifest_models);

        Self {
            models_dir,
            bundled_dirs,
            yunet: None,
            mobilenet: None,
            anime_real: None,
            anime_rating: None,
            custom_models: None,
        }
    }

    pub fn invalidate_loaded(&mut self) {
        self.yunet = None;
        self.mobilenet = None;
        self.anime_real = None;
        self.anime_rating = None;
        self.custom_models = None;
    }

    pub fn resolve_model_file(&self, filename: &str) -> Option<PathBuf> {
        let user_path = self.models_dir.join(filename);
        if user_path.exists() && user_path.is_file() {
            return Some(user_path);
        }
        for dir in &self.bundled_dirs {
            let candidate = dir.join(filename);
            if candidate.exists() && candidate.is_file() {
                return Some(candidate);
            }
        }
        None
    }

    pub fn custom_models_dir(&self) -> PathBuf {
        self.models_dir.join("custom")
    }

    pub fn list_models(&self) -> Vec<AiModelInfo> {
        let mut list = vec![
            self.make_catalog_info(
                "yunet_face",
                "YuNet 离线人脸检测模型",
                "MIT 开源超轻量人脸检测网络（228 KB），辅助精准区分实拍人像与非人像图。",
                "BUILTIN",
                YUNET_FILENAME,
                0.23,
                true,
                Some("https://huggingface.co/opencv/face_detection_yunet/resolve/main/face_detection_yunet_2023mar.onnx"),
                Some("https://hf-mirror.com/opencv/face_detection_yunet/resolve/main/face_detection_yunet_2023mar.onnx"),
                Some(YUNET_SHA256),
            ),
            self.make_catalog_info(
                "mobilenet_v2",
                "MobileNetV2 1000 类图像语义标签",
                "Apache-2.0 通用图像识别网络（13.5 MB），离线识别风景壁纸、动植物、服饰、动漫书籍等语义标签。",
                "BUILTIN",
                MOBILENET_FILENAME,
                13.5,
                true,
                Some("https://huggingface.co/onnxmodelzoo/mobilenetv2-12/resolve/main/mobilenetv2-12.onnx"),
                Some("https://hf-mirror.com/onnxmodelzoo/mobilenetv2-12/resolve/main/mobilenetv2-12.onnx"),
                Some(MOBILENET_SHA256),
            ),
            self.make_catalog_info(
                "anime_real_cls",
                "二次元插画 / 实拍高精度辨别模型（扩展包）",
                "专精二次元动漫插画与真人实拍区分的 MobileNetV3 神经网络（16 MB），大幅提升二次元与实拍分拣准确度。",
                "EXTENSION",
                ANIME_REAL_FILENAME,
                16.0,
                false,
                Some("https://huggingface.co/deepghs/anime_real_cls/resolve/main/mobilenetv3_v1.4_dist/model.onnx"),
                Some("https://hf-mirror.com/deepghs/anime_real_cls/resolve/main/mobilenetv3_v1.4_dist/model.onnx"),
                Some(ANIME_REAL_SHA256),
            ),
            self.make_catalog_info(
                "anime_rating_cls",
                "疑似敏感度分级辅助模型（扩展包）",
                "本地离线识别常规 / 擦边 / 疑似敏感内容（safe / r15 / r18，16 MB），辅助快速筛出需移入私密分类的图片。",
                "EXTENSION",
                ANIME_RATING_FILENAME,
                16.0,
                false,
                Some("https://huggingface.co/deepghs/anime_rating/resolve/main/mobilenetv3_v1_pruned_ls0.1/model.onnx"),
                Some("https://hf-mirror.com/deepghs/anime_rating/resolve/main/mobilenetv3_v1_pruned_ls0.1/model.onnx"),
                Some(ANIME_RATING_SHA256),
            ),
        ];

        // Append user-imported custom ONNX models
        if let Ok(rd) = fs::read_dir(self.custom_models_dir()) {
            for entry in rd.flatten() {
                let path = entry.path();
                if path
                    .extension()
                    .and_then(|s| s.to_str())
                    .map(|e| e.eq_ignore_ascii_case("onnx"))
                    .unwrap_or(false)
                {
                    let fname = entry.file_name().to_string_lossy().to_string();
                    let stem = path
                        .file_stem()
                        .and_then(|s| s.to_str())
                        .unwrap_or(&fname)
                        .to_string();
                    let size_mb = entry
                        .metadata()
                        .map(|m| m.len() as f32 / (1024.0 * 1024.0))
                        .unwrap_or(0.0);
                    list.push(AiModelInfo {
                        id: format!("custom:{}", fname),
                        name: format!("自定义 ONNX：{}", stem),
                        description: "用户本地导入的自定义 ONNX 图像分类模型（随 rayline-data 便携保存）"
                            .to_string(),
                        category: "CUSTOM".to_string(),
                        filename: fname,
                        size_mb: (size_mb * 10.0).round() / 10.0,
                        builtin: false,
                        installed: true,
                        active_path: Some(path.to_string_lossy().to_string()),
                        download_url_hf: None,
                        download_url_mirror: None,
                        sha256: None,
                    });
                }
            }
        }
        list
    }

    #[allow(clippy::too_many_arguments)]
    fn make_catalog_info(
        &self,
        id: &str,
        name: &str,
        description: &str,
        category: &str,
        filename: &str,
        size_mb: f32,
        builtin: bool,
        url_hf: Option<&str>,
        url_mirror: Option<&str>,
        sha256: Option<&str>,
    ) -> AiModelInfo {
        let active = self.resolve_model_file(filename);
        AiModelInfo {
            id: id.to_string(),
            name: name.to_string(),
            description: description.to_string(),
            category: category.to_string(),
            filename: filename.to_string(),
            size_mb,
            builtin,
            installed: active.is_some(),
            active_path: active.map(|p| p.to_string_lossy().to_string()),
            download_url_hf: url_hf.map(|s| s.to_string()),
            download_url_mirror: url_mirror.map(|s| s.to_string()),
            sha256: sha256.map(|s| s.to_string()),
        }
    }

    pub fn capabilities_status(&self, settings: &AppSettings) -> AiCapabilitiesStatus {
        let custom_onnx_count = fs::read_dir(self.custom_models_dir())
            .ok()
            .map(|rd| {
                rd.flatten()
                    .filter(|e| {
                        e.path()
                            .extension()
                            .and_then(|s| s.to_str())
                            .map(|ext| ext.eq_ignore_ascii_case("onnx"))
                            .unwrap_or(false)
                    })
                    .count()
            })
            .unwrap_or(0);

        AiCapabilitiesStatus {
            visual_engine_ready: true,
            windows_ocr_available: is_windows_ocr_available(),
            builtin_face_ready: self.resolve_model_file(YUNET_FILENAME).is_some(),
            builtin_classifier_ready: self.resolve_model_file(MOBILENET_FILENAME).is_some(),
            anime_ext_ready: self.resolve_model_file(ANIME_REAL_FILENAME).is_some(),
            rating_ext_ready: self.resolve_model_file(ANIME_RATING_FILENAME).is_some(),
            custom_onnx_count,
            vlm_enabled: settings.vlm_enabled && !settings.vlm_model.trim().is_empty(),
            vlm_model: settings.vlm_model.clone(),
            models_dir: self.models_dir.to_string_lossy().to_string(),
        }
    }

    pub fn download_catalog_model(&mut self, model_id: &str, use_mirror: bool) -> Result<AiModelInfo, String> {
        let info = self
            .list_models()
            .into_iter()
            .find(|m| m.id == model_id)
            .ok_or_else(|| format!("未找到模型 ID：{}", model_id))?;

        let url = if use_mirror {
            info.download_url_mirror
                .as_deref()
                .or(info.download_url_hf.as_deref())
        } else {
            info.download_url_hf
                .as_deref()
                .or(info.download_url_mirror.as_deref())
        }
        .ok_or_else(|| "该模型没有在线下载地址".to_string())?;

        let _ = fs::create_dir_all(&self.models_dir);
        let dest = self.models_dir.join(&info.filename);
        let tmp = self.models_dir.join(format!("{}.downloading", info.filename));

        let agent = ureq::AgentBuilder::new()
            .timeout_connect(Duration::from_secs(20))
            .timeout_read(Duration::from_secs(180))
            .build();
        let resp = agent
            .get(url)
            .set("User-Agent", "Rayline-Desktop/1.5.0")
            .call()
            .map_err(|e| format!("模型下载连接失败（可切换国内镜像源重试）：{}", e))?;

        let mut reader = resp.into_reader();
        let mut out = File::create(&tmp).map_err(|e| format!("无法创建临时文件：{}", e))?;
        let mut hasher = Sha256::new();
        let mut buf = [0u8; 64 * 1024];
        loop {
            let n = reader
                .read(&mut buf)
                .map_err(|e| format!("下载中断：{}", e))?;
            if n == 0 {
                break;
            }
            out.write_all(&buf[..n])
                .map_err(|e| format!("写入失败：{}", e))?;
            hasher.update(&buf[..n]);
        }
        drop(out);

        let actual_sha = format!("{:x}", hasher.finalize());
        if let Some(expected) = info.sha256.as_deref() {
            if actual_sha != expected {
                let _ = fs::remove_file(&tmp);
                return Err(format!(
                    "模型文件 SHA-256 校验未通过（文件可能下载不完整），已自动清理，请重试。"
                ));
            }
        }

        if fs::rename(&tmp, &dest).is_err() {
            let _ = fs::remove_file(&dest);
            fs::rename(&tmp, &dest).map_err(|e| format!("保存模型失败：{}", e))?;
        }
        self.invalidate_loaded();

        self.list_models()
            .into_iter()
            .find(|m| m.id == model_id)
            .ok_or_else(|| "模型已保存但刷新列表失败".to_string())
    }

    pub fn import_custom_onnx(
        &mut self,
        onnx_source: &Path,
        labels_source: Option<&Path>,
    ) -> Result<AiModelInfo, String> {
        if !onnx_source.exists() || !onnx_source.is_file() {
            return Err("所选 ONNX 模型文件不存在".to_string());
        }
        // Validate tract-onnx can load it before importing
        let _ = load_dynamic_onnx_model(onnx_source, None)?;

        let custom_dir = self.custom_models_dir();
        fs::create_dir_all(&custom_dir).map_err(|e| e.to_string())?;
        let fname = onnx_source
            .file_name()
            .and_then(|s| s.to_str())
            .ok_or_else(|| "文件名无效".to_string())?;
        let dest = custom_dir.join(fname);
        fs::copy(onnx_source, &dest).map_err(|e| format!("复制模型失败：{}", e))?;

        if let Some(lbl) = labels_source {
            if lbl.exists() && lbl.is_file() {
                let stem = dest.file_stem().and_then(|s| s.to_str()).unwrap_or("custom");
                let ext = lbl.extension().and_then(|s| s.to_str()).unwrap_or("txt");
                let lbl_dest = custom_dir.join(format!("{}.{}", stem, ext));
                let _ = fs::copy(lbl, &lbl_dest);
            }
        }
        self.invalidate_loaded();
        let target_id = format!("custom:{}", fname);
        self.list_models()
            .into_iter()
            .find(|m| m.id == target_id)
            .ok_or_else(|| "导入完成但读取模型信息失败".to_string())
    }

    pub fn delete_model(&mut self, model_id: &str) -> Result<(), String> {
        if let Some(fname) = model_id.strip_prefix("custom:") {
            let p = self.custom_models_dir().join(fname);
            if p.exists() {
                fs::remove_file(&p).map_err(|e| e.to_string())?;
            }
            if let Some(stem) = p.file_stem().and_then(|s| s.to_str()) {
                for ext in ["txt", "csv", "json"] {
                    let side = self.custom_models_dir().join(format!("{}.{}", stem, ext));
                    let _ = fs::remove_file(side);
                }
            }
            self.invalidate_loaded();
            return Ok(());
        }

        let info = self
            .list_models()
            .into_iter()
            .find(|m| m.id == model_id)
            .ok_or_else(|| "未找到指定模型".to_string())?;
        let user_path = self.models_dir.join(&info.filename);
        if user_path.exists() {
            fs::remove_file(&user_path).map_err(|e| e.to_string())?;
            self.invalidate_loaded();
            Ok(())
        } else if info.builtin {
            Err("该模型为程序内置基础模型，无需删除".to_string())
        } else {
            Ok(())
        }
    }

    /// Full multi-layer offline analysis fusing:
    /// 0. Visual Feature Analysis (pixel stats — always preserved!)
    /// 1. Windows Native OCR (`Windows.Media.Ocr`)
    /// 2. Built-in ONNX Models (YuNet face detection + MobileNetV2 1000-class tags)
    /// 3. Optional Installed ONNX Extension Packs (Anime/Real + Rating + Custom ONNX)
    /// 4. Optional Local Vision LLM (Ollama / LM Studio)
    pub fn analyze_image_full(
        &mut self,
        path: &Path,
        settings: &AppSettings,
        category_names: &[String],
        include_vlm: bool,
    ) -> Result<VisualSignals, String> {
        // Layer 0: Always compute / preserve Visual Feature Analysis
        let mut sig = analyze_image_visuals(path).unwrap_or_default();
        if sig.analyzed {
            push_unique(&mut sig.engines_used, "视觉特征");
            if sig.anime_score >= 0.62 {
                sig.is_anime_style = true;
            }
            if sig.screenshot_score >= 0.68 {
                sig.has_heavy_text = true;
            }
        }

        let img = image::open(path).map_err(|e| format!("无法解码图片：{}", e))?;

        // Layer 1: Windows Native Offline OCR
        if settings.ai_use_windows_ocr {
            if let Some((snippet, clean_chars, lines)) = run_windows_ocr(&img) {
                push_unique(&mut sig.engines_used, "Windows OCR");
                sig.ocr_char_count = clean_chars;
                sig.ocr_snippet = snippet;
                if clean_chars >= 35 || (lines >= 5 && clean_chars >= 20) {
                    sig.has_heavy_text = true;
                    push_unique(&mut sig.tags, &format!("OCR多文字({}字)", clean_chars));
                } else if clean_chars >= 2 {
                    push_unique(&mut sig.tags, &format!("含文字({}字)", clean_chars));
                }
            }
        }

        // Layer 2: Built-in Pure-Rust ONNX models (YuNet Face + MobileNetV2 Tags)
        if settings.ai_use_onnx_builtin {
            if let Some(faces) = self.run_yunet_face_count(&img) {
                push_unique(&mut sig.engines_used, "YuNet人脸");
                sig.face_count = faces;
                if faces > 0 {
                    push_unique(&mut sig.tags, &format!("人脸×{}", faces));
                }
            }
            if let Some((labels, scenery, anime, sensitive)) = self.run_mobilenet_v2(&img) {
                push_unique(&mut sig.engines_used, "MobileNetV2");
                for l in labels {
                    push_unique(&mut sig.ai_labels, &l);
                }
                if scenery {
                    sig.has_scenery = true;
                    push_unique(&mut sig.tags, "风景/壁纸感");
                }
                if anime {
                    sig.is_anime_style = true;
                    push_unique(&mut sig.tags, "绘画/二次元");
                }
                if sensitive {
                    sig.has_sensitive_hint = true;
                    push_unique(&mut sig.tags, "疑似敏感");
                }
            }
        }

        // Layer 3: Optional Extension ONNX models + Custom User ONNX models
        if settings.ai_use_extension_models {
            if let Some((anime_prob, real_prob)) = self.run_anime_real_ext(&img) {
                push_unique(&mut sig.engines_used, "二次元/实拍模型");
                if anime_prob >= 0.65 {
                    sig.is_anime_style = true;
                    push_unique(&mut sig.tags, "AI·二次元插画");
                    push_unique(&mut sig.ai_labels, "anime");
                } else if real_prob >= 0.72 {
                    sig.is_anime_style = false;
                    push_unique(&mut sig.tags, "AI·实拍照片");
                    push_unique(&mut sig.ai_labels, "real_photo");
                }
            }

            if let Some((_safe_p, r15_p, r18_p)) = self.run_anime_rating_ext(&img) {
                push_unique(&mut sig.engines_used, "敏感度分级模型");
                if r18_p >= 0.50 || (r15_p + r18_p) >= 0.68 {
                    sig.has_sensitive_hint = true;
                    push_unique(
                        &mut sig.tags,
                        if r18_p >= 0.50 { "AI·高度敏感" } else { "AI·疑似敏感" },
                    );
                }
            }

            let custom_tags = self.run_custom_onnx_models(&img);
            if !custom_tags.is_empty() {
                push_unique(&mut sig.engines_used, "自定义ONNX");
                for t in custom_tags {
                    push_unique(&mut sig.ai_labels, &t);
                    push_unique(&mut sig.tags, &t);
                }
            }
        }

        // Layer 4: Local Vision LLM (Ollama / LM Studio)
        if include_vlm && settings.vlm_enabled && !settings.vlm_model.trim().is_empty() {
            if let Ok(vlm) = analyze_with_local_vlm(&img, settings, category_names) {
                push_unique(&mut sig.engines_used, &format!("本地大模型({})", settings.vlm_model));
                if vlm.is_anime_style {
                    sig.is_anime_style = true;
                    push_unique(&mut sig.tags, "VLM·二次元");
                }
                if vlm.has_sensitive_hint {
                    sig.has_sensitive_hint = true;
                    push_unique(&mut sig.tags, "VLM·疑似敏感");
                }
                if vlm.has_face && sig.face_count == 0 {
                    sig.face_count = 1;
                    push_unique(&mut sig.tags, "人脸×1");
                }
                if vlm.has_heavy_text {
                    sig.has_heavy_text = true;
                    push_unique(&mut sig.tags, "VLM·多文字截图");
                }
                if vlm.has_scenery {
                    sig.has_scenery = true;
                    push_unique(&mut sig.tags, "风景/壁纸感");
                }
                for tag in vlm.tags.into_iter().take(5) {
                    push_unique(&mut sig.ai_labels, &tag);
                    push_unique(&mut sig.tags, &tag);
                }
                if let Some(cat) = vlm.suggested_category.filter(|s| !s.trim().is_empty()) {
                    push_unique(&mut sig.tags, &format!("推荐:{}", cat));
                    sig.vlm_suggested_category = Some(cat);
                }
                sig.vlm_summary = vlm.summary.filter(|s| !s.trim().is_empty());
            }
        }

        sig.ai_analyzed = true;
        Ok(sig)
    }

    fn ensure_yunet(&mut self) -> Option<&RunnableModel> {
        if self.yunet.is_none() {
            let path = self.resolve_model_file(YUNET_FILENAME)?;
            let model = load_dynamic_onnx_model(&path, Some(&[1, 3, 640, 640])).ok()?;
            self.yunet = Some(model);
        }
        self.yunet.as_ref()
    }

    fn ensure_mobilenet(&mut self) -> Option<&(RunnableModel, Vec<String>)> {
        if self.mobilenet.is_none() {
            let path = self.resolve_model_file(MOBILENET_FILENAME)?;
            let model = load_dynamic_onnx_model(&path, Some(&[1, 3, 224, 224])).ok()?;
            let labels = self
                .resolve_model_file(IMAGENET_LABELS_FILENAME)
                .and_then(|p| fs::read_to_string(p).ok())
                .map(|s| s.lines().map(|l| l.trim().to_string()).collect::<Vec<_>>())
                .unwrap_or_default();
            self.mobilenet = Some((model, labels));
        }
        self.mobilenet.as_ref()
    }

    fn ensure_anime_real(&mut self) -> Option<&RunnableModel> {
        if self.anime_real.is_none() {
            let path = self.resolve_model_file(ANIME_REAL_FILENAME)?;
            let model = load_dynamic_onnx_model(&path, None).ok()?;
            self.anime_real = Some(model);
        }
        self.anime_real.as_ref()
    }

    fn ensure_anime_rating(&mut self) -> Option<&RunnableModel> {
        if self.anime_rating.is_none() {
            let path = self.resolve_model_file(ANIME_RATING_FILENAME)?;
            let model = load_dynamic_onnx_model(&path, None).ok()?;
            self.anime_rating = Some(model);
        }
        self.anime_rating.as_ref()
    }

    pub fn run_yunet_face_count(&mut self, img: &DynamicImage) -> Option<u32> {
        let model = self.ensure_yunet()?;
        let (orig_w, orig_h) = (img.width().max(1), img.height().max(1));
        let scale = 640.0 / (orig_w.max(orig_h) as f32);
        let new_w = ((orig_w as f32 * scale).round() as u32).clamp(1, 640);
        let new_h = ((orig_h as f32 * scale).round() as u32).clamp(1, 640);
        let resized = img.resize_exact(new_w, new_h, FilterType::Triangle).to_rgb8();

        // YuNet expects BGR float32 in [0..255], shape [1, 3, 640, 640]
        let mut data = vec![0.0f32; 3 * 640 * 640];
        let plane = 640 * 640;
        for y in 0..new_h as usize {
            for x in 0..new_w as usize {
                let p = resized.get_pixel(x as u32, y as u32).0;
                let idx = y * 640 + x;
                data[idx] = p[2] as f32; // B
                data[plane + idx] = p[1] as f32; // G
                data[2 * plane + idx] = p[0] as f32; // R
            }
        }
        let tensor = Tensor::from_shape(&[1, 3, 640, 640], &data).ok()?;
        let outputs = model.run(tvec!(tensor.into())).ok()?;
        if outputs.len() < 9 {
            return Some(0);
        }

        let strides = [8usize, 16, 32];
        let score_thresh = 0.68f32;
        let mut boxes: Vec<(f32, f32, f32, f32, f32)> = Vec::new();

        for (s_idx, &stride) in strides.iter().enumerate() {
            let cls = outputs[s_idx].to_array_view::<f32>().ok()?;
            let obj = outputs[s_idx + 3].to_array_view::<f32>().ok()?;
            let bbox = outputs[s_idx + 6].to_array_view::<f32>().ok()?;
            let cls_slice = cls.as_slice()?;
            let obj_slice = obj.as_slice()?;
            let bbox_slice = bbox.as_slice()?;

            let cols = 640 / stride;
            let count = cls_slice.len().min(obj_slice.len()).min(bbox_slice.len() / 4);
            for i in 0..count {
                let c = cls_slice[i].clamp(0.0, 1.0);
                let o = obj_slice[i].clamp(0.0, 1.0);
                let score = (c * o).sqrt();
                if score < score_thresh {
                    continue;
                }
                let r = i / cols;
                let col = i % cols;
                let cx = (col as f32 + bbox_slice[i * 4]) * stride as f32;
                let cy = (r as f32 + bbox_slice[i * 4 + 1]) * stride as f32;
                let w = bbox_slice[i * 4 + 2].exp() * stride as f32;
                let h = bbox_slice[i * 4 + 3].exp() * stride as f32;
                boxes.push((cx - w * 0.5, cy - h * 0.5, cx + w * 0.5, cy + h * 0.5, score));
            }
        }

        boxes.sort_by(|a, b| b.4.partial_cmp(&a.4).unwrap_or(std::cmp::Ordering::Equal));
        let mut kept: Vec<(f32, f32, f32, f32, f32)> = Vec::new();
        for b in boxes {
            if kept.iter().all(|k| box_iou(b, *k) < 0.35) {
                kept.push(b);
            }
        }
        Some(kept.len() as u32)
    }

    pub fn run_mobilenet_v2(&mut self, img: &DynamicImage) -> Option<(Vec<String>, bool, bool, bool)> {
        let (model, labels) = self.ensure_mobilenet()?;
        let tensor = build_imagenet_tensor(img, 224, 224)?;
        let outputs = model.run(tvec!(tensor.into())).ok()?;
        let logits_view = outputs[0].to_array_view::<f32>().ok()?;
        let logits = logits_view.as_slice()?;
        if logits.is_empty() {
            return None;
        }
        let probs = softmax(logits);
        let mut indexed: Vec<(usize, f32)> = probs.into_iter().enumerate().collect();
        indexed.sort_by(|a, b| b.1.partial_cmp(&a.1).unwrap_or(std::cmp::Ordering::Equal));

        let mut top_labels = Vec::new();
        for (idx, prob) in indexed.into_iter().take(4) {
            if prob < 0.12 && !top_labels.is_empty() {
                break;
            }
            if prob >= 0.08 {
                if let Some(name) = labels.get(idx) {
                    if !name.is_empty() {
                        top_labels.push(name.clone());
                    }
                }
            }
        }

        let lower_joined = top_labels.join(" ").to_ascii_lowercase();
        let scenery = contains_any(
            &lower_joined,
            &[
                "alp", "lakeside", "seashore", "valley", "cliff", "volcano", "promontory",
                "sandbar", "coral reef", "geyser", "castle", "palace", "monastery", "lighthouse",
                "fountain", "suspension bridge", "viaduct", "mountain", "sky", "pier", "park",
            ],
        );
        let anime = contains_any(&lower_joined, &["comic book", "jigsaw puzzle"]);
        let sensitive = contains_any(
            &lower_joined,
            &["bikini", "maillot", "brassiere", "swimming trunks", "miniskirt"],
        );
        Some((top_labels, scenery, anime, sensitive))
    }

    pub fn run_anime_real_ext(&mut self, img: &DynamicImage) -> Option<(f32, f32)> {
        let model = self.ensure_anime_real()?;
        let tensor = build_imagenet_tensor(img, 384, 384)?;
        let outputs = model.run(tvec!(tensor.into())).ok()?;
        let view = outputs[0].to_array_view::<f32>().ok()?;
        let vals = view.as_slice()?;
        if vals.len() < 2 {
            return None;
        }
        let probs = maybe_softmax(vals);
        Some((probs[0], probs[1]))
    }

    pub fn run_anime_rating_ext(&mut self, img: &DynamicImage) -> Option<(f32, f32, f32)> {
        let model = self.ensure_anime_rating()?;
        let tensor = build_imagenet_tensor(img, 384, 384)?;
        let outputs = model.run(tvec!(tensor.into())).ok()?;
        let view = outputs[0].to_array_view::<f32>().ok()?;
        let vals = view.as_slice()?;
        if vals.len() < 3 {
            return None;
        }
        let probs = maybe_softmax(vals);
        Some((probs[0], probs[1], probs[2]))
    }

    fn run_custom_onnx_models(&mut self, img: &DynamicImage) -> Vec<String> {
        if self.custom_models.is_none() {
            let mut loaded = Vec::new();
            if let Ok(rd) = fs::read_dir(self.custom_models_dir()) {
                for entry in rd.flatten() {
                    let path = entry.path();
                    if !path
                        .extension()
                        .and_then(|s| s.to_str())
                        .map(|e| e.eq_ignore_ascii_case("onnx"))
                        .unwrap_or(false)
                    {
                        continue;
                    }
                    if let Ok((model, h, w)) = load_custom_onnx_with_shape(&path) {
                        let stem = path
                            .file_stem()
                            .and_then(|s| s.to_str())
                            .unwrap_or("custom")
                            .to_string();
                        let labels = load_sidecar_labels(&path);
                        loaded.push(CustomOnnxEntry {
                            name: stem,
                            model,
                            labels,
                            input_h: h,
                            input_w: w,
                        });
                    }
                }
            }
            self.custom_models = Some(loaded);
        }

        let mut tags = Vec::new();
        if let Some(ref models) = self.custom_models {
            for entry in models {
                if let Some(tensor) = build_imagenet_tensor(img, entry.input_w as u32, entry.input_h as u32) {
                    if let Ok(outputs) = entry.model.run(tvec!(tensor.into())) {
                        if let Some(first) = outputs.first() {
                            if let Ok(view) = first.to_array_view::<f32>() {
                                if let Some(slice) = view.as_slice() {
                                    let probs = maybe_softmax(slice);
                                    let mut indexed: Vec<(usize, f32)> = probs.into_iter().enumerate().collect();
                                    indexed.sort_by(|a, b| {
                                        b.1.partial_cmp(&a.1).unwrap_or(std::cmp::Ordering::Equal)
                                    });
                                    for (idx, p) in indexed.into_iter().take(2) {
                                        if p >= 0.30 {
                                            let lbl = entry
                                                .labels
                                                .get(idx)
                                                .cloned()
                                                .unwrap_or_else(|| format!("{}:class_{}", entry.name, idx));
                                            tags.push(lbl);
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        tags
    }
}

fn load_dynamic_onnx_model(path: &Path, explicit_shape: Option<&[usize]>) -> Result<RunnableModel, String> {
    let model = tract_onnx::onnx()
        .model_for_path(path)
        .map_err(|e| format!("无法解析 ONNX 模型：{}", e))?;

    if let Some(shape) = explicit_shape {
        if let Ok(runnable) = model
            .clone()
            .with_input_fact(0, InferenceFact::dt_shape(f32::datum_type(), shape))
            .and_then(|m| m.into_optimized())
            .and_then(|m| m.into_runnable())
        {
            return Ok(runnable);
        }
    }

    // Fallback for models carrying symbolic batch dims (e.g. `batch`, `batch_size`, `N`)
    let mut vals = SymbolValues::default();
    for sym_name in ["batch", "batch_size", "N", "n", "unk__0"] {
        let sym = model.symbols.sym(sym_name);
        vals = vals.with(&sym, 1);
    }
    let typed = model
        .into_typed()
        .map_err(|e| format!("模型形状推断失败：{}", e))?
        .concretize_dims(&vals)
        .map_err(|e| format!("模型动态维度具体化失败：{}", e))?;

    typed
        .into_optimized()
        .and_then(|m| m.into_runnable())
        .map_err(|e| format!("模型优化编译失败：{}", e))
}

fn load_custom_onnx_with_shape(path: &Path) -> Result<(RunnableModel, usize, usize), String> {
    let raw = tract_onnx::onnx()
        .model_for_path(path)
        .map_err(|e| e.to_string())?;
    let mut h = 224usize;
    let mut w = 224usize;
    if let Some(&inp) = raw.inputs.first() {
        if let Ok(fact) = raw.outlet_fact(inp) {
            let dims: Vec<Option<usize>> = fact
                .shape
                .dims()
                .map(|d| {
                    d.concretize()
                        .and_then(|v| v.to_isize().ok())
                        .and_then(|n| usize::try_from(n).ok())
                })
                .collect();
            if dims.len() == 4 {
                if let Some(dh) = dims[2] {
                    if (32..=1024).contains(&dh) {
                        h = dh;
                    }
                }
                if let Some(dw) = dims[3] {
                    if (32..=1024).contains(&dw) {
                        w = dw;
                    }
                }
            }
        }
    }
    let model = load_dynamic_onnx_model(path, Some(&[1, 3, h, w]))?;
    Ok((model, h, w))
}

fn load_sidecar_labels(onnx_path: &Path) -> Vec<String> {
    let Some(stem) = onnx_path.file_stem().and_then(|s| s.to_str()) else {
        return vec![];
    };
    let Some(parent) = onnx_path.parent() else {
        return vec![];
    };
    let txt = parent.join(format!("{}.txt", stem));
    if let Ok(content) = fs::read_to_string(&txt) {
        return content
            .lines()
            .map(|l| l.trim().to_string())
            .filter(|l| !l.is_empty())
            .collect();
    }
    let json_p = parent.join(format!("{}.json", stem));
    if let Ok(content) = fs::read_to_string(&json_p) {
        if let Ok(v) = serde_json::from_str::<serde_json::Value>(&content) {
            if let Some(arr) = v.get("labels").and_then(|l| l.as_array()).or_else(|| v.as_array()) {
                return arr
                    .iter()
                    .filter_map(|x| x.as_str().map(|s| s.to_string()))
                    .collect();
            }
        }
    }
    let csv_p = parent.join(format!("{}.csv", stem));
    if let Ok(content) = fs::read_to_string(&csv_p) {
        return content
            .lines()
            .skip(1)
            .filter_map(|l| l.split(',').nth(1).or_else(|| l.split(',').next()))
            .map(|s| s.trim().to_string())
            .filter(|s| !s.is_empty())
            .collect();
    }
    vec![]
}

fn build_imagenet_tensor(img: &DynamicImage, w: u32, h: u32) -> Option<Tensor> {
    let resized = img.resize_exact(w, h, FilterType::Triangle).to_rgb8();
    let mean = [0.485f32, 0.456, 0.406];
    let std = [0.229f32, 0.224, 0.225];
    let plane = (w * h) as usize;
    let mut data = vec![0.0f32; 3 * plane];
    for y in 0..h as usize {
        for x in 0..w as usize {
            let p = resized.get_pixel(x as u32, y as u32).0;
            let idx = y * w as usize + x;
            data[idx] = (p[0] as f32 / 255.0 - mean[0]) / std[0];
            data[plane + idx] = (p[1] as f32 / 255.0 - mean[1]) / std[1];
            data[2 * plane + idx] = (p[2] as f32 / 255.0 - mean[2]) / std[2];
        }
    }
    Tensor::from_shape(&[1, 3, h as usize, w as usize], &data).ok()
}

fn softmax(logits: &[f32]) -> Vec<f32> {
    let max_v = logits.iter().cloned().fold(f32::NEG_INFINITY, f32::max);
    let exps: Vec<f32> = logits.iter().map(|&v| (v - max_v).exp()).collect();
    let sum: f32 = exps.iter().sum::<f32>().max(1e-12);
    exps.into_iter().map(|e| e / sum).collect()
}

fn maybe_softmax(vals: &[f32]) -> Vec<f32> {
    let sum: f32 = vals.iter().sum();
    let in_unit = vals.iter().all(|&v| (0.0..=1.001).contains(&v));
    if in_unit && (sum - 1.0).abs() <= 0.05 {
        vals.to_vec()
    } else {
        softmax(vals)
    }
}

fn box_iou(a: (f32, f32, f32, f32, f32), b: (f32, f32, f32, f32, f32)) -> f32 {
    let x1 = a.0.max(b.0);
    let y1 = a.1.max(b.1);
    let x2 = a.2.min(b.2);
    let y2 = a.3.min(b.3);
    let inter = (x2 - x1).max(0.0) * (y2 - y1).max(0.0);
    let area_a = (a.2 - a.0).max(0.0) * (a.3 - a.1).max(0.0);
    let area_b = (b.2 - b.0).max(0.0) * (b.3 - b.1).max(0.0);
    inter / (area_a + area_b - inter).max(1e-6)
}

fn contains_any(haystack: &str, needles: &[&str]) -> bool {
    needles.iter().any(|n| haystack.contains(n))
}

fn push_unique(vec: &mut Vec<String>, val: &str) {
    let trimmed = val.trim();
    if !trimmed.is_empty() && !vec.iter().any(|v| v == trimmed) {
        vec.push(trimmed.to_string());
    }
}

// ==================== Windows Native Offline OCR (WinRT Windows.Media.Ocr) ====================

pub fn is_windows_ocr_available() -> bool {
    #[cfg(target_os = "windows")]
    {
        use windows::Media::Ocr::OcrEngine;
        if OcrEngine::TryCreateFromUserProfileLanguages().is_ok() {
            return true;
        }
        if let Ok(langs) = OcrEngine::AvailableRecognizerLanguages() {
            if let Ok(sz) = langs.Size() {
                return sz > 0;
            }
        }
        false
    }
    #[cfg(not(target_os = "windows"))]
    {
        false
    }
}

#[cfg(target_os = "windows")]
pub fn run_windows_ocr(img: &DynamicImage) -> Option<(String, usize, usize)> {
    use windows::Graphics::Imaging::{BitmapAlphaMode, BitmapPixelFormat, SoftwareBitmap};
    use windows::Media::Ocr::OcrEngine;
    use windows::Security::Cryptography::CryptographicBuffer;

    let max_dim = 1600u32;
    let scaled = if img.width() > max_dim || img.height() > max_dim {
        img.thumbnail(max_dim, max_dim)
    } else {
        img.clone()
    };
    let rgba = scaled.to_rgba8();
    let (w, h) = rgba.dimensions();
    if w < 16 || h < 16 {
        return None;
    }

    // Convert RGBA8 -> BGRA8 premultiplied
    let mut bgra = Vec::with_capacity((w * h * 4) as usize);
    for p in rgba.pixels() {
        let [r, g, b, a] = p.0;
        let af = a as u16;
        bgra.push(((b as u16 * af) / 255) as u8);
        bgra.push(((g as u16 * af) / 255) as u8);
        bgra.push(((r as u16 * af) / 255) as u8);
        bgra.push(a);
    }

    let buf = CryptographicBuffer::CreateFromByteArray(&bgra).ok()?;
    let bitmap = SoftwareBitmap::CreateCopyWithAlphaFromBuffer(
        &buf,
        BitmapPixelFormat::Bgra8,
        w as i32,
        h as i32,
        BitmapAlphaMode::Premultiplied,
    )
    .ok()?;

    let engine = OcrEngine::TryCreateFromUserProfileLanguages().ok().or_else(|| {
        let langs = OcrEngine::AvailableRecognizerLanguages().ok()?;
        let count = langs.Size().ok()?;
        // Prefer zh-Hans / zh, else first available
        let mut fallback_lang = None;
        for i in 0..count {
            if let Ok(lang) = langs.GetAt(i) {
                let tag = lang.LanguageTag().map(|s| s.to_string()).unwrap_or_default();
                if tag.to_ascii_lowercase().starts_with("zh") {
                    return OcrEngine::TryCreateFromLanguage(&lang).ok();
                }
                if fallback_lang.is_none() {
                    fallback_lang = Some(lang);
                }
            }
        }
        fallback_lang.and_then(|l| OcrEngine::TryCreateFromLanguage(&l).ok())
    })?;

    let result = engine.RecognizeAsync(&bitmap).ok()?.get().ok()?;
    let full_text = result.Text().ok()?.to_string();
    let line_count = result.Lines().ok().and_then(|l| l.Size().ok()).unwrap_or(0) as usize;
    let clean_chars = full_text.chars().filter(|c| !c.is_whitespace()).count();
    let snippet: String = full_text.trim().chars().take(120).collect();
    Some((snippet, clean_chars, line_count))
}

#[cfg(not(target_os = "windows"))]
pub fn run_windows_ocr(_img: &DynamicImage) -> Option<(String, usize, usize)> {
    None
}

// ==================== Local Vision LLM (Ollama / LM Studio / OpenAI-Compatible) ====================

#[derive(Debug, Default, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct VlmImageAnalysis {
    #[serde(default)]
    pub tags: Vec<String>,
    #[serde(default)]
    pub suggested_category: Option<String>,
    #[serde(default)]
    pub is_anime_style: bool,
    #[serde(default)]
    pub has_sensitive_hint: bool,
    #[serde(default)]
    pub has_face: bool,
    #[serde(default)]
    pub has_heavy_text: bool,
    #[serde(default)]
    pub has_scenery: bool,
    #[serde(default)]
    pub summary: Option<String>,
}

pub fn fetch_vlm_models(provider: &str, base_url: &str, api_key: &str) -> Result<VlmTestResult, String> {
    let base = base_url.trim().trim_end_matches('/');
    if base.is_empty() {
        return Err("请先填写本地大模型服务地址（例如 http://127.0.0.1:11434）".to_string());
    }
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(5))
        .timeout_read(Duration::from_secs(12))
        .build();

    if provider.eq_ignore_ascii_case("OLLAMA") {
        let url = format!("{}/api/tags", base);
        let resp = agent
            .get(&url)
            .call()
            .map_err(|e| format!("无法连接 Ollama 服务 ({})：{}", url, e))?;
        let val: serde_json::Value = resp.into_json().map_err(|e| e.to_string())?;
        let models: Vec<String> = val
            .get("models")
            .and_then(|m| m.as_array())
            .map(|arr| {
                arr.iter()
                    .filter_map(|item| item.get("name").and_then(|n| n.as_str()).map(|s| s.to_string()))
                    .collect()
            })
            .unwrap_or_default();
        Ok(VlmTestResult {
            ok: true,
            message: if models.is_empty() {
                "已连接 Ollama，但本机尚未拉取任何视觉模型（可执行 ollama pull qwen2.5vl:7b）".to_string()
            } else {
                format!("已连接 Ollama，发现 {} 个本地模型", models.len())
            },
            models,
        })
    } else {
        let url = if base.ends_with("/v1") {
            format!("{}/models", base)
        } else {
            format!("{}/v1/models", base)
        };
        let mut req = agent.get(&url);
        if !api_key.trim().is_empty() {
            req = req.set("Authorization", &format!("Bearer {}", api_key.trim()));
        }
        let resp = req
            .call()
            .map_err(|e| format!("无法连接本地视觉接口 ({})：{}", url, e))?;
        let val: serde_json::Value = resp.into_json().map_err(|e| e.to_string())?;
        let models: Vec<String> = val
            .get("data")
            .and_then(|m| m.as_array())
            .map(|arr| {
                arr.iter()
                    .filter_map(|item| item.get("id").and_then(|n| n.as_str()).map(|s| s.to_string()))
                    .collect()
            })
            .unwrap_or_default();
        Ok(VlmTestResult {
            ok: true,
            message: format!("接口连通成功，检测到 {} 个可用模型", models.len()),
            models,
        })
    }
}

pub fn analyze_with_local_vlm(
    img: &DynamicImage,
    settings: &AppSettings,
    category_names: &[String],
) -> Result<VlmImageAnalysis, String> {
    let base = settings.vlm_base_url.trim().trim_end_matches('/');
    let model = settings.vlm_model.trim();
    if base.is_empty() || model.is_empty() {
        return Err("未配置本地视觉大模型地址或模型名".to_string());
    }

    let thumb = img.thumbnail(768, 768).to_rgb8();
    let mut jpeg_buf = Cursor::new(Vec::new());
    image::DynamicImage::ImageRgb8(thumb)
        .write_to(&mut jpeg_buf, image::ImageFormat::Jpeg)
        .map_err(|e| e.to_string())?;
    let b64 = base64::engine::general_purpose::STANDARD.encode(jpeg_buf.into_inner());

    let cat_list = if category_names.is_empty() {
        "照片、壁纸、截图、表情包、二次元、私密收藏、其他".to_string()
    } else {
        category_names.join("、")
    };
    let prompt = format!(
        "请分析这张图片并严格输出单个 JSON 对象（不要输出多余文字），字段如下：\
        {{\"tags\":[\"2到5个中文简短标签\"],\"suggestedCategory\":\"从以下分类中选最贴切的一个：{}\",\
        \"isAnimeStyle\":bool,\"hasSensitiveHint\":bool,\"hasFace\":bool,\"hasHeavyText\":bool,\
        \"hasScenery\":bool,\"summary\":\"15字以内中文简述\"}}",
        cat_list
    );

    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(6))
        .timeout_read(Duration::from_secs(60))
        .build();

    let raw_content = if settings.vlm_provider.eq_ignore_ascii_case("OLLAMA") {
        let url = format!("{}/api/chat", base);
        let payload = serde_json::json!({
            "model": model,
            "stream": false,
            "format": "json",
            "messages": [{
                "role": "user",
                "content": prompt,
                "images": [b64]
            }]
        });
        let resp = agent
            .post(&url)
            .send_json(payload)
            .map_err(|e| format!("Ollama 推理失败：{}", e))?;
        let val: serde_json::Value = resp.into_json().map_err(|e| e.to_string())?;
        val.get("message")
            .and_then(|m| m.get("content"))
            .and_then(|c| c.as_str())
            .unwrap_or("")
            .to_string()
    } else {
        let url = if base.ends_with("/v1") {
            format!("{}/chat/completions", base)
        } else {
            format!("{}/v1/chat/completions", base)
        };
        let payload = serde_json::json!({
            "model": model,
            "temperature": 0.1,
            "messages": [{
                "role": "user",
                "content": [
                    { "type": "text", "text": prompt },
                    { "type": "image_url", "image_url": { "url": format!("data:image/jpeg;base64,{}", b64) } }
                ]
            }]
        });
        let mut req = agent.post(&url);
        if !settings.vlm_api_key.trim().is_empty() {
            req = req.set("Authorization", &format!("Bearer {}", settings.vlm_api_key.trim()));
        }
        let resp = req
            .send_json(payload)
            .map_err(|e| format!("本地视觉大模型推理失败：{}", e))?;
        let val: serde_json::Value = resp.into_json().map_err(|e| e.to_string())?;
        val.get("choices")
            .and_then(|c| c.get(0))
            .and_then(|c| c.get("message"))
            .and_then(|m| m.get("content"))
            .and_then(|s| s.as_str())
            .unwrap_or("")
            .to_string()
    };

    parse_vlm_json(&raw_content)
}

pub fn parse_vlm_json(raw: &str) -> Result<VlmImageAnalysis, String> {
    let trimmed = raw.trim();
    if let Ok(parsed) = serde_json::from_str::<VlmImageAnalysis>(trimmed) {
        return Ok(parsed);
    }
    if let (Some(start), Some(end)) = (trimmed.find('{'), trimmed.rfind('}')) {
        if end > start {
            if let Ok(parsed) = serde_json::from_str::<VlmImageAnalysis>(&trimmed[start..=end]) {
                return Ok(parsed);
            }
        }
    }
    Err(format!("视觉大模型返回非 JSON 内容：{}", trimmed.chars().take(100).collect::<String>()))
}
