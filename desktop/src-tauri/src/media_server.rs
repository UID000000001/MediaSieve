use rand::Rng;
use sha2::{Digest, Sha256};
use std::fs::{self, File};
use std::io::{BufRead, BufReader, Read, Seek, SeekFrom, Write};
use std::net::{TcpListener, TcpStream};
use std::path::{Path, PathBuf};
use std::sync::Arc;
use std::thread;

pub struct MediaServerHandle {
    pub base_url: String,
    pub token: String,
}

#[derive(Clone)]
struct ServerConfig {
    token: String,
    thumb_dir: PathBuf,
    custom_bg_file: PathBuf,
}

pub fn start_media_server(thumb_dir: PathBuf, custom_bg_file: PathBuf) -> MediaServerHandle {
    let _ = fs::create_dir_all(&thumb_dir);
    let mut raw = [0u8; 16];
    rand::thread_rng().fill(&mut raw);
    let token: String = raw.iter().map(|b| format!("{:02x}", b)).collect();

    let listener = TcpListener::bind("127.0.0.1:0").expect("Failed to bind local media server");
    let addr = listener.local_addr().expect("Failed to read media server addr");
    let base_url = format!("http://127.0.0.1:{}", addr.port());

    let cfg = Arc::new(ServerConfig {
        token: token.clone(),
        thumb_dir,
        custom_bg_file,
    });

    thread::spawn(move || {
        for stream in listener.incoming().flatten() {
            let cfg_clone = Arc::clone(&cfg);
            thread::spawn(move || {
                let _ = handle_connection(stream, &cfg_clone);
            });
        }
    });

    MediaServerHandle { base_url, token }
}

fn handle_connection(mut stream: TcpStream, cfg: &ServerConfig) -> std::io::Result<()> {
    let mut reader = BufReader::new(stream.try_clone()?);
    let mut request_line = String::new();
    if reader.read_line(&mut request_line)? == 0 {
        return Ok(());
    }

    let mut parts = request_line.split_whitespace();
    let method = parts.next().unwrap_or("");
    let target = parts.next().unwrap_or("/");
    if method != "GET" && method != "HEAD" {
        write_simple(&mut stream, "405 Method Not Allowed", "text/plain", b"Method Not Allowed")?;
        return Ok(());
    }

    let mut range_header: Option<String> = None;
    loop {
        let mut line = String::new();
        if reader.read_line(&mut line)? == 0 {
            break;
        }
        let trimmed = line.trim();
        if trimmed.is_empty() {
            break;
        }
        if let Some((k, v)) = trimmed.split_once(':') {
            if k.eq_ignore_ascii_case("range") {
                range_header = Some(v.trim().to_string());
            }
        }
    }

    let (route, query) = target.split_once('?').unwrap_or((target, ""));
    let token = query_param(query, "token").unwrap_or_default();
    if token != cfg.token {
        write_simple(&mut stream, "403 Forbidden", "text/plain", b"Forbidden")?;
        return Ok(());
    }

    match route {
        "/bg" => {
            if cfg.custom_bg_file.exists() {
                serve_file(&mut stream, &cfg.custom_bg_file, range_header.as_deref(), method == "HEAD")?;
            } else {
                write_simple(&mut stream, "404 Not Found", "text/plain", b"No background")?;
            }
        }
        "/media" => {
            let Some(hex_path) = query_param(query, "p") else {
                write_simple(&mut stream, "400 Bad Request", "text/plain", b"Missing path")?;
                return Ok(());
            };
            let Some(path_str) = decode_hex_utf8(&hex_path) else {
                write_simple(&mut stream, "400 Bad Request", "text/plain", b"Bad path")?;
                return Ok(());
            };
            let path = PathBuf::from(&path_str);
            if !path.is_file() {
                write_simple(&mut stream, "404 Not Found", "text/plain", b"Not Found")?;
                return Ok(());
            }
            serve_file(&mut stream, &path, range_header.as_deref(), method == "HEAD")?;
        }
        "/thumb" => {
            let Some(hex_path) = query_param(query, "p") else {
                write_simple(&mut stream, "400 Bad Request", "text/plain", b"Missing path")?;
                return Ok(());
            };
            let Some(path_str) = decode_hex_utf8(&hex_path) else {
                write_simple(&mut stream, "400 Bad Request", "text/plain", b"Bad path")?;
                return Ok(());
            };
            let path = PathBuf::from(&path_str);
            if !path.is_file() {
                write_simple(&mut stream, "404 Not Found", "text/plain", b"Not Found")?;
                return Ok(());
            }
            if let Some(thumb) = get_or_build_thumbnail(&path, &cfg.thumb_dir) {
                serve_file(&mut stream, &thumb, None, method == "HEAD")?;
            } else {
                serve_file(&mut stream, &path, None, method == "HEAD")?;
            }
        }
        _ => {
            write_simple(&mut stream, "404 Not Found", "text/plain", b"Not Found")?;
        }
    }
    Ok(())
}

fn get_or_build_thumbnail(src: &Path, thumb_dir: &Path) -> Option<PathBuf> {
    let ext = src
        .extension()
        .and_then(|s| s.to_str())
        .map(|s| s.to_ascii_lowercase())
        .unwrap_or_default();

    // Serve animated GIF directly so grid animates smoothly; skip video decoding
    if matches!(ext.as_str(), "gif" | "mp4" | "mkv" | "webm" | "mov" | "avi" | "m4v" | "wmv" | "flv" | "ts") {
        return None;
    }

    let meta = fs::metadata(src).ok()?;
    // Small images (< 220KB) are already fast to serve directly
    if meta.len() < 220 * 1024 {
        return None;
    }
    let mtime_key = meta
        .modified()
        .ok()
        .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
        .map(|d| d.as_secs())
        .unwrap_or(0);

    let mut hasher = Sha256::new();
    hasher.update(src.to_string_lossy().as_bytes());
    hasher.update(mtime_key.to_le_bytes());
    let key: String = hasher.finalize()[..12]
        .iter()
        .map(|b| format!("{:02x}", b))
        .collect();

    let cache_path = thumb_dir.join(format!("{}.jpg", key));
    if cache_path.is_file() {
        return Some(cache_path);
    }

    let img = image::open(src).ok()?;
    let thumb = img.thumbnail(380, 380).to_rgb8();
    let _ = fs::create_dir_all(thumb_dir);
    let tmp = thumb_dir.join(format!("{}.tmp.jpg", key));
    let mut out = File::create(&tmp).ok()?;
    let mut enc = image::codecs::jpeg::JpegEncoder::new_with_quality(&mut out, 82);
    enc.encode_image(&thumb).ok()?;
    drop(out);
    let _ = fs::rename(&tmp, &cache_path);
    Some(cache_path)
}

fn serve_file(
    stream: &mut TcpStream,
    path: &Path,
    range_header: Option<&str>,
    head_only: bool,
) -> std::io::Result<()> {
    let mut file = File::open(path)?;
    let total_len = file.metadata()?.len();
    let mime = guess_mime(path);

    if let Some(range) = range_header.and_then(|r| parse_byte_range(r, total_len)) {
        let (start, end) = range;
        let chunk_len = end - start + 1;
        let headers = format!(
            "HTTP/1.1 206 Partial Content\r\nContent-Type: {}\r\nContent-Length: {}\r\nContent-Range: bytes {}-{}/{}\r\nAccept-Ranges: bytes\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: private, max-age=300\r\nConnection: close\r\n\r\n",
            mime, chunk_len, start, end, total_len
        );
        stream.write_all(headers.as_bytes())?;
        if !head_only {
            file.seek(SeekFrom::Start(start))?;
            stream_bytes(&mut file, stream, chunk_len)?;
        }
    } else {
        let headers = format!(
            "HTTP/1.1 200 OK\r\nContent-Type: {}\r\nContent-Length: {}\r\nAccept-Ranges: bytes\r\nAccess-Control-Allow-Origin: *\r\nCache-Control: private, max-age=300\r\nConnection: close\r\n\r\n",
            mime, total_len
        );
        stream.write_all(headers.as_bytes())?;
        if !head_only {
            stream_bytes(&mut file, stream, total_len)?;
        }
    }
    Ok(())
}

fn stream_bytes(file: &mut File, stream: &mut TcpStream, mut remaining: u64) -> std::io::Result<()> {
    let mut buf = [0u8; 65536];
    while remaining > 0 {
        let to_read = (remaining as usize).min(buf.len());
        let n = file.read(&mut buf[..to_read])?;
        if n == 0 {
            break;
        }
        stream.write_all(&buf[..n])?;
        remaining -= n as u64;
    }
    Ok(())
}

fn write_simple(stream: &mut TcpStream, status: &str, mime: &str, body: &[u8]) -> std::io::Result<()> {
    let headers = format!(
        "HTTP/1.1 {}\r\nContent-Type: {}\r\nContent-Length: {}\r\nAccess-Control-Allow-Origin: *\r\nConnection: close\r\n\r\n",
        status,
        mime,
        body.len()
    );
    stream.write_all(headers.as_bytes())?;
    stream.write_all(body)?;
    Ok(())
}

fn parse_byte_range(header: &str, total: u64) -> Option<(u64, u64)> {
    if total == 0 {
        return None;
    }
    let spec = header.strip_prefix("bytes=")?;
    let first = spec.split(',').next()?.trim();
    let (s_str, e_str) = first.split_once('-')?;
    if s_str.is_empty() {
        let suffix: u64 = e_str.parse().ok()?;
        let start = total.saturating_sub(suffix);
        return Some((start, total - 1));
    }
    let start: u64 = s_str.parse().ok()?;
    if start >= total {
        return None;
    }
    let end = if e_str.is_empty() {
        total - 1
    } else {
        e_str.parse::<u64>().ok()?.min(total - 1)
    };
    if end < start {
        return None;
    }
    Some((start, end))
}

fn query_param(query: &str, key: &str) -> Option<String> {
    for pair in query.split('&') {
        if let Some((k, v)) = pair.split_once('=') {
            if k == key {
                return Some(v.to_string());
            }
        }
    }
    None
}

fn decode_hex_utf8(hex: &str) -> Option<String> {
    if hex.len() % 2 != 0 {
        return None;
    }
    let mut bytes = Vec::with_capacity(hex.len() / 2);
    for i in (0..hex.len()).step_by(2) {
        let b = u8::from_str_radix(&hex[i..i + 2], 16).ok()?;
        bytes.push(b);
    }
    String::from_utf8(bytes).ok()
}

fn guess_mime(path: &Path) -> &'static str {
    let ext = path
        .extension()
        .and_then(|s| s.to_str())
        .map(|s| s.to_ascii_lowercase())
        .unwrap_or_default();
    match ext.as_str() {
        "jpg" | "jpeg" => "image/jpeg",
        "png" => "image/png",
        "gif" => "image/gif",
        "webp" => "image/webp",
        "bmp" => "image/bmp",
        "avif" => "image/avif",
        "heic" | "heif" => "image/heic",
        "mp4" | "m4v" => "video/mp4",
        "webm" => "video/webm",
        "mov" => "video/quicktime",
        "mkv" => "video/x-matroska",
        "avi" => "video/x-msvideo",
        "wmv" => "video/x-ms-wmv",
        _ => "application/octet-stream",
    }
}
