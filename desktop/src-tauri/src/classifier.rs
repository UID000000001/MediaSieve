use crate::models::{MediaItem, MediaType, Orientation, ResolutionTier, SmartBucket, VisualSignals};
use std::fs::File;
use std::io::{BufReader, Read, Seek, SeekFrom};
use std::path::Path;
use std::time::UNIX_EPOCH;

const IMAGE_EXTS: &[&str] = &["jpg", "jpeg", "png", "webp", "bmp", "avif", "heic", "heif"];
const VIDEO_EXTS: &[&str] = &["mp4", "mkv", "webm", "mov", "avi", "m4v", "wmv", "flv", "ts"];

pub fn detect_media_type(path: &Path) -> Option<(MediaType, String)> {
    let ext = path
        .extension()
        .and_then(|s| s.to_str())
        .map(|s| s.to_ascii_lowercase())?;
    if ext == "gif" {
        return Some((MediaType::Gif, ext));
    }
    if IMAGE_EXTS.contains(&ext.as_str()) {
        return Some((MediaType::Image, ext));
    }
    if VIDEO_EXTS.contains(&ext.as_str()) {
        return Some((MediaType::Video, ext));
    }
    None
}

pub fn extract_media_item(path: &Path) -> Option<MediaItem> {
    let (mut media_type, ext) = detect_media_type(path)?;
    let meta = std::fs::metadata(path).ok()?;
    if !meta.is_file() {
        return None;
    }
    let size_bytes = meta.len();
    let modified_ms = meta
        .modified()
        .ok()
        .and_then(|t| t.duration_since(UNIX_EPOCH).ok())
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0);
    let name = path
        .file_name()
        .and_then(|s| s.to_str())
        .unwrap_or("unknown")
        .to_string();

    let mut width = 0u32;
    let mut height = 0u32;
    let mut duration_ms = 0u64;
    let mut is_animated = media_type == MediaType::Gif;
    let mut has_exif_camera = false;
    let mut camera_model: Option<String> = None;

    match media_type {
        MediaType::Image | MediaType::Gif => {
            if let Ok(dim) = imagesize::size(path) {
                width = dim.width as u32;
                height = dim.height as u32;
            }
            if ext == "webp" && is_animated_webp(path) {
                is_animated = true;
                media_type = MediaType::Gif;
            }
            if ext == "jpg" || ext == "jpeg" || ext == "webp" {
                if let Some(model) = read_exif_camera(path) {
                    has_exif_camera = true;
                    camera_model = Some(model);
                }
            }
        }
        MediaType::Video => {
            if ext == "mp4" || ext == "mov" || ext == "m4v" {
                if let Some((dur, vw, vh)) = parse_mp4_metadata(path) {
                    duration_ms = dur;
                    width = vw;
                    height = vh;
                }
            }
        }
    }

    let orientation = compute_orientation(width, height);
    let resolution_tier = compute_resolution_tier(width, height);
    let bucket = classify_bucket(
        &name,
        &ext,
        media_type,
        size_bytes,
        width,
        height,
        duration_ms,
        is_animated,
        has_exif_camera,
        &VisualSignals::default(),
    );

    Some(MediaItem {
        path: path.to_string_lossy().to_string(),
        name,
        ext,
        media_type,
        size_bytes,
        modified_ms,
        width,
        height,
        duration_ms,
        is_animated,
        has_exif_camera,
        camera_model,
        bucket,
        orientation,
        resolution_tier,
        visual: VisualSignals::default(),
    })
}

pub fn compute_orientation(width: u32, height: u32) -> Orientation {
    if width == 0 || height == 0 {
        return Orientation::Unknown;
    }
    let ratio = width as f64 / height as f64;
    if (0.88..=1.14).contains(&ratio) {
        Orientation::Square
    } else if ratio > 1.14 {
        Orientation::Landscape
    } else {
        Orientation::Portrait
    }
}

pub fn compute_resolution_tier(width: u32, height: u32) -> ResolutionTier {
    let max_side = width.max(height);
    if max_side == 0 {
        ResolutionTier::Unknown
    } else if max_side >= 3600 {
        ResolutionTier::FourK
    } else if max_side >= 2200 {
        ResolutionTier::TwoK
    } else if max_side >= 1200 {
        ResolutionTier::Hd
    } else {
        ResolutionTier::Low
    }
}

#[allow(clippy::too_many_arguments)]
pub fn classify_bucket(
    name: &str,
    ext: &str,
    media_type: MediaType,
    size_bytes: u64,
    width: u32,
    height: u32,
    duration_ms: u64,
    is_animated: bool,
    has_exif_camera: bool,
    visual: &VisualSignals,
) -> SmartBucket {
    let lower = name.to_ascii_lowercase();

    if media_type == MediaType::Video {
        let dur_sec = duration_ms / 1000;
        let is_anime_name = contains_any(
            &lower,
            &[
                "ep", "ova", "oad", "sp0", "bdrip", "webrip", "1080p", "hevc", "sub", "第", "集",
                "话", "动漫", "番", "anime",
            ],
        );
        if (dur_sec >= 900 && dur_sec <= 2400) || (is_anime_name && (dur_sec == 0 || dur_sec >= 600))
        {
            return SmartBucket::AnimeEpisode;
        }
        let is_recorded_name = contains_any(
            &lower,
            &["vid_", "pxl_", "mvimg_", "dsc", "img_", "camera", "record"],
        );
        if is_recorded_name && !contains_any(&lower, &["wx_", "qq_", "douyin", "tiktok", "bili"]) {
            return SmartBucket::RecordedVideo;
        }
        return SmartBucket::DownloadedVideo;
    }

    // Meme / Sticker detection
    if is_animated || media_type == MediaType::Gif {
        if size_bytes <= 10 * 1024 * 1024 {
            return SmartBucket::MemeSticker;
        }
    }
    let max_side = width.max(height);
    let min_side = width.min(height);
    if contains_any(
        &lower,
        &["meme", "sticker", "emoji", "biaoqing", "表情", "斗图"],
    ) || (max_side > 0 && max_side <= 640 && size_bytes <= 450 * 1024)
    {
        return SmartBucket::MemeSticker;
    }

    // Heavy text / OCR or visual screenshot detection
    let is_screenshot_name = contains_any(
        &lower,
        &[
            "screenshot",
            "screen_",
            "snip",
            "capture",
            "截屏",
            "截图",
            "屏幕快照",
            "qq截图",
            "微信截图",
        ],
    );
    if is_screenshot_name
        || (!has_exif_camera
            && max_side >= 720
            && (visual.has_heavy_text || (visual.analyzed && visual.screenshot_score >= 0.65)))
    {
        return SmartBucket::Screenshot;
    }
    if ext == "png" && !has_exif_camera && is_common_screen_resolution(width, height) {
        return SmartBucket::Screenshot;
    }

    // Real photo detection (EXIF camera or camera naming)
    if has_exif_camera
        || contains_any(
            &lower,
            &["img_20", "pxl_20", "dsc_", "dcim", "mvimg_", "p_20", "photo_20"],
        )
    {
        return SmartBucket::RealPhoto;
    }

    // Anime / Illustration detection (filename OR AI model OR visual feature engine)
    let is_anime_name = contains_any(
        &lower,
        &[
            "pixiv", "yande", "konachan", "danbooru", "gelbooru", "zerochan", "illust", "anime",
            "p站", "二次元", "插画", "_p0", "_p1", "_p2",
        ],
    );
    if is_anime_name || visual.is_anime_style || (visual.analyzed && visual.anime_score >= 0.62) {
        return SmartBucket::AnimeArt;
    }

    // Short OCR text meme detection
    if visual.ocr_char_count >= 2
        && visual.ocr_char_count <= 32
        && max_side > 0
        && max_side <= 1080
        && size_bytes <= 380 * 1024
    {
        return SmartBucket::MemeSticker;
    }

    // High-res Wallpaper detection (clean 16:9 / 16:10 / 21:9 / 9:19.5 >= 1920px or AI scenery)
    if !visual.has_heavy_text {
        if max_side >= 1920 && min_side >= 1080 {
            let ratio = max_side as f64 / min_side.max(1) as f64;
            let is_wallpaper_name = contains_any(&lower, &["wallpaper", "wall_", "壁纸", "4k", "uhd"]);
            if is_wallpaper_name || (1.55..=2.45).contains(&ratio) {
                return SmartBucket::Wallpaper;
            }
        }
        if visual.has_scenery && (width as u64).saturating_mul(height as u64) >= 2_000_000 {
            return SmartBucket::Wallpaper;
        }
    }

    // AI face detection fallback for real photos without EXIF
    if visual.face_count > 0 && max_side >= 1000 && !visual.is_anime_style && !visual.has_heavy_text {
        return SmartBucket::RealPhoto;
    }

    SmartBucket::OtherDownload
}

fn contains_any(haystack: &str, needles: &[&str]) -> bool {
    needles.iter().any(|n| haystack.contains(n))
}

fn is_common_screen_resolution(w: u32, h: u32) -> bool {
    let pairs = [
        (1920, 1080),
        (2560, 1440),
        (3840, 2160),
        (2560, 1600),
        (1080, 2400),
        (1080, 2340),
        (1440, 3200),
        (1170, 2532),
        (1284, 2778),
        (1200, 2670),
    ];
    pairs.iter().any(|&(pw, ph)| (w == pw && h == ph) || (w == ph && h == pw))
}

fn is_animated_webp(path: &Path) -> bool {
    let Ok(mut f) = File::open(path) else {
        return false;
    };
    let mut header = [0u8; 64];
    let Ok(n) = f.read(&mut header) else {
        return false;
    };
    let slice = &header[..n];
    // RIFF....WEBPVP8X with animation flag bit 1 (0x02) set at offset 20, or "ANIM" chunk
    if slice.len() >= 21 && &slice[0..4] == b"RIFF" && &slice[8..16] == b"WEBPVP8X" {
        return (slice[20] & 0x02) != 0;
    }
    slice.windows(4).any(|w| w == b"ANIM")
}

fn read_exif_camera(path: &Path) -> Option<String> {
    let file = File::open(path).ok()?;
    let mut reader = BufReader::new(file);
    let exif = exif::Reader::new().read_from_container(&mut reader).ok()?;
    let make = exif
        .get_field(exif::Tag::Make, exif::In::PRIMARY)
        .map(|f| f.display_value().to_string().trim_matches('"').trim().to_string());
    let model = exif
        .get_field(exif::Tag::Model, exif::In::PRIMARY)
        .map(|f| f.display_value().to_string().trim_matches('"').trim().to_string());
    match (make, model) {
        (Some(mk), Some(md)) if !md.is_empty() => {
            if md.to_ascii_lowercase().starts_with(&mk.to_ascii_lowercase()) {
                Some(md)
            } else {
                Some(format!("{} {}", mk, md))
            }
        }
        (None, Some(md)) if !md.is_empty() => Some(md),
        (Some(mk), None) if !mk.is_empty() => Some(mk),
        _ => None,
    }
}

/// Pure-Rust MP4/MOV ISO BMFF box parser extracting duration (from `moov -> mvhd`)
/// and display dimensions (from `moov -> trak -> tkhd`) without requiring external ffprobe.
pub fn parse_mp4_metadata(path: &Path) -> Option<(u64, u32, u32)> {
    let mut file = File::open(path).ok()?;
    let file_len = file.metadata().ok()?.len();
    parse_boxes(&mut file, 0, file_len)
}

fn parse_boxes(file: &mut File, start: u64, end: u64) -> Option<(u64, u32, u32)> {
    let mut pos = start;
    let mut duration_ms = 0u64;
    let mut width = 0u32;
    let mut height = 0u32;

    while pos + 8 <= end {
        file.seek(SeekFrom::Start(pos)).ok()?;
        let mut hdr = [0u8; 8];
        if file.read_exact(&mut hdr).is_err() {
            break;
        }
        let mut box_size = u32::from_be_bytes([hdr[0], hdr[1], hdr[2], hdr[3]]) as u64;
        let box_type = &hdr[4..8];
        let mut header_len = 8u64;

        if box_size == 1 {
            let mut ext = [0u8; 8];
            if file.read_exact(&mut ext).is_err() {
                break;
            }
            box_size = u64::from_be_bytes(ext);
            header_len = 16;
        } else if box_size == 0 {
            box_size = end - pos;
        }
        if box_size < header_len || pos + box_size > end {
            break;
        }

        let payload_start = pos + header_len;
        let payload_end = pos + box_size;

        if box_type == b"moov" {
            if let Some((d, w, h)) = parse_moov(file, payload_start, payload_end) {
                duration_ms = d;
                width = w;
                height = h;
                break;
            }
        }
        pos = payload_end;
    }

    if duration_ms > 0 || width > 0 {
        Some((duration_ms, width, height))
    } else {
        None
    }
}

fn parse_moov(file: &mut File, start: u64, end: u64) -> Option<(u64, u32, u32)> {
    let mut pos = start;
    let mut duration_ms = 0u64;
    let mut max_w = 0u32;
    let mut max_h = 0u32;

    while pos + 8 <= end {
        file.seek(SeekFrom::Start(pos)).ok()?;
        let mut hdr = [0u8; 8];
        if file.read_exact(&mut hdr).is_err() {
            break;
        }
        let mut box_size = u32::from_be_bytes([hdr[0], hdr[1], hdr[2], hdr[3]]) as u64;
        let box_type = &hdr[4..8];
        let mut header_len = 8u64;
        if box_size == 1 {
            let mut ext = [0u8; 8];
            if file.read_exact(&mut ext).is_err() {
                break;
            }
            box_size = u64::from_be_bytes(ext);
            header_len = 16;
        } else if box_size == 0 {
            box_size = end - pos;
        }
        if box_size < header_len || pos + box_size > end {
            break;
        }
        let payload_start = pos + header_len;
        let payload_end = pos + box_size;

        if box_type == b"mvhd" && payload_end - payload_start >= 24 {
            file.seek(SeekFrom::Start(payload_start)).ok()?;
            let mut buf = [0u8; 32];
            let to_read = ((payload_end - payload_start) as usize).min(32);
            if file.read_exact(&mut buf[..to_read]).is_ok() {
                let version = buf[0];
                if version == 0 && to_read >= 20 {
                    let timescale = u32::from_be_bytes([buf[12], buf[13], buf[14], buf[15]]) as u64;
                    let dur = u32::from_be_bytes([buf[16], buf[17], buf[18], buf[19]]) as u64;
                    if timescale > 0 {
                        duration_ms = dur.saturating_mul(1000) / timescale;
                    }
                } else if version == 1 && to_read >= 32 {
                    let timescale = u32::from_be_bytes([buf[20], buf[21], buf[22], buf[23]]) as u64;
                    let dur = u64::from_be_bytes([
                        buf[24], buf[25], buf[26], buf[27], buf[28], buf[29], buf[30], buf[31],
                    ]);
                    if timescale > 0 {
                        duration_ms = dur.saturating_mul(1000) / timescale;
                    }
                }
            }
        } else if box_type == b"trak" {
            if let Some((tw, th)) = parse_trak_tkhd(file, payload_start, payload_end) {
                if tw > max_w {
                    max_w = tw;
                    max_h = th;
                }
            }
        }

        pos = payload_end;
    }

    Some((duration_ms, max_w, max_h))
}

fn parse_trak_tkhd(file: &mut File, start: u64, end: u64) -> Option<(u32, u32)> {
    let mut pos = start;
    while pos + 8 <= end {
        file.seek(SeekFrom::Start(pos)).ok()?;
        let mut hdr = [0u8; 8];
        if file.read_exact(&mut hdr).is_err() {
            break;
        }
        let box_size = u32::from_be_bytes([hdr[0], hdr[1], hdr[2], hdr[3]]) as u64;
        if box_size < 8 || pos + box_size > end {
            break;
        }
        if &hdr[4..8] == b"tkhd" {
            let payload_len = (box_size - 8) as usize;
            if payload_len >= 84 {
                let mut buf = vec![0u8; payload_len.min(104)];
                file.seek(SeekFrom::Start(pos + 8)).ok()?;
                if file.read_exact(&mut buf).is_ok() {
                    let version = buf[0];
                    let off = if version == 1 { 88 } else { 76 };
                    if buf.len() >= off + 8 {
                        // Fixed-point 16.16 width & height
                        let w = u16::from_be_bytes([buf[off], buf[off + 1]]) as u32;
                        let h = u16::from_be_bytes([buf[off + 4], buf[off + 5]]) as u32;
                        if w > 0 && h > 0 {
                            return Some((w, h));
                        }
                    }
                }
            }
        }
        pos += box_size;
    }
    None
}

/// Pure-Rust local offline visual heuristic analyzer (runs on downsampled 96x96 thumbnail).
/// Detects cel-shaded/anime illustrations (high saturation + flat color regions),
/// UI/chat screenshots (strong uniform background bands + crisp horizontal contrast edges),
/// and natural camera photography (rich continuous tonal gradients).
pub fn analyze_image_visuals(path: &Path) -> Option<VisualSignals> {
    let img = image::open(path).ok()?;
    let small = img.thumbnail(96, 96).to_rgb8();
    let (w, h) = small.dimensions();
    if w < 16 || h < 16 {
        return None;
    }

    let total = (w * h) as f32;
    let mut vivid_count = 0f32;
    let mut flat_neighbor_count = 0f32;
    let mut sharp_edge_count = 0f32;
    let mut white_or_dark_ui_bg = 0f32;
    let mut neighbor_pairs = 0f32;

    for y in 0..h {
        for x in 0..w {
            let p = small.get_pixel(x, y).0;
            let r = p[0] as f32 / 255.0;
            let g = p[1] as f32 / 255.0;
            let b = p[2] as f32 / 255.0;
            let max_c = r.max(g).max(b);
            let min_c = r.min(g).min(b);
            let sat = if max_c > 0.001 {
                (max_c - min_c) / max_c
            } else {
                0.0
            };
            if sat > 0.42 && max_c > 0.25 {
                vivid_count += 1.0;
            }
            if (max_c > 0.92 && sat < 0.08) || (max_c < 0.14 && sat < 0.18) {
                white_or_dark_ui_bg += 1.0;
            }

            if x + 1 < w {
                let q = small.get_pixel(x + 1, y).0;
                let diff = (p[0] as i32 - q[0] as i32).abs()
                    + (p[1] as i32 - q[1] as i32).abs()
                    + (p[2] as i32 - q[2] as i32).abs();
                neighbor_pairs += 1.0;
                if diff <= 10 {
                    flat_neighbor_count += 1.0;
                } else if diff >= 120 {
                    sharp_edge_count += 1.0;
                }
            }
        }
    }

    let vivid_ratio = vivid_count / total;
    let flat_ratio = flat_neighbor_count / neighbor_pairs.max(1.0);
    let sharp_ratio = sharp_edge_count / neighbor_pairs.max(1.0);
    let ui_bg_ratio = white_or_dark_ui_bg / total;

    // Heuristic scores in [0, 1]
    let screenshot_score = ((ui_bg_ratio * 1.1) + (sharp_ratio * 1.8) + (flat_ratio * 0.35) - 0.55)
        .clamp(0.0, 1.0);
    let anime_score = ((vivid_ratio * 1.15) + (flat_ratio * 0.55) + (sharp_ratio * 0.85)
        - (ui_bg_ratio * 0.45)
        - 0.30)
        .clamp(0.0, 1.0);
    let photo_score = (1.0 - (screenshot_score * 0.7 + anime_score * 0.5)).clamp(0.0, 1.0);

    let mut tags = Vec::new();
    if screenshot_score >= 0.62 {
        tags.push("疑似截图/多文字".to_string());
    }
    if anime_score >= 0.60 {
        tags.push("疑似二次元/插画".to_string());
    }
    if photo_score >= 0.62 && tags.is_empty() {
        tags.push("实拍画风".to_string());
    }
    if vivid_ratio >= 0.48 {
        tags.push("高饱和色彩".to_string());
    }

    Some(VisualSignals {
        analyzed: true,
        anime_score,
        screenshot_score,
        photo_score,
        tags,
        ..Default::default()
    })
}

/// Extract up to 6 harmonious dominant hex colors from an image plus dark-mode recommendation.
pub fn extract_image_palette(path: &Path) -> Result<(Vec<String>, bool), String> {
    let img = image::open(path).map_err(|e| format!("无法读取背景图片: {}", e))?;
    let small = img.thumbnail(80, 80).to_rgb8();
    let mut luma_sum = 0f64;
    let mut count = 0f64;

    // Quantize pixels into 12 hue buckets + keep highest chroma representative
    let mut hue_buckets: Vec<(f32, [u8; 3], u32)> = vec![(0.0, [14, 165, 233], 0); 12];
    for p in small.pixels() {
        let [r, g, b] = p.0;
        let rf = r as f32 / 255.0;
        let gf = g as f32 / 255.0;
        let bf = b as f32 / 255.0;
        luma_sum += (0.299 * rf + 0.587 * gf + 0.114 * bf) as f64;
        count += 1.0;

        let max_c = rf.max(gf).max(bf);
        let min_c = rf.min(gf).min(bf);
        let delta = max_c - min_c;
        if delta < 0.12 || max_c < 0.18 || (max_c > 0.95 && delta < 0.20) {
            continue;
        }
        let hue = if (max_c - rf).abs() < 1e-6 {
            60.0 * (((gf - bf) / delta).rem_euclid(6.0))
        } else if (max_c - gf).abs() < 1e-6 {
            60.0 * (((bf - rf) / delta) + 2.0)
        } else {
            60.0 * (((rf - gf) / delta) + 4.0)
        };
        let b_idx = ((hue / 30.0).floor() as usize) % 12;
        let score = delta * (1.0 - (max_c - 0.65).abs());
        let entry = &mut hue_buckets[b_idx];
        entry.2 += 1;
        if score > entry.0 {
            entry.0 = score;
            entry.1 = [r, g, b];
        }
    }

    let avg_luma = if count > 0.0 { luma_sum / count } else { 0.3 };
    let recommend_dark = avg_luma < 0.56;

    hue_buckets.sort_by(|a, b| b.2.cmp(&a.2));
    let mut swatches: Vec<String> = hue_buckets
        .into_iter()
        .filter(|e| e.2 > 4)
        .take(6)
        .map(|e| format!("#{:02X}{:02X}{:02X}", e.1[0], e.1[1], e.1[2]))
        .collect();

    if swatches.is_empty() {
        swatches = vec![
            "#0EA5E9".to_string(),
            "#6366F1".to_string(),
            "#10B981".to_string(),
            "#F43F5E".to_string(),
        ];
    }
    Ok((swatches, recommend_dark))
}
