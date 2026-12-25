use crate::models::UpdateCheckResult;
use serde_json::Value;
use std::time::Duration;

const LATEST_RELEASE_API: &str = "https://api.github.com/repos/UID000000001/Rayline/releases/latest";

pub fn parse_version_parts(version: &str) -> Vec<u32> {
    let cleaned = version
        .trim()
        .trim_start_matches(['v', 'V'])
        .split(['-', '+'])
        .next()
        .unwrap_or("");
    if cleaned.is_empty() {
        return vec![0];
    }
    cleaned
        .split('.')
        .map(|part| {
            let digits: String = part.chars().filter(|c| c.is_ascii_digit()).collect();
            digits.parse::<u32>().unwrap_or(0)
        })
        .collect()
}

pub fn is_newer_version(remote: &str, current: &str) -> bool {
    let r = parse_version_parts(remote);
    let c = parse_version_parts(current);
    let max_len = r.len().max(c.len());
    for i in 0..max_len {
        let rv = *r.get(i).unwrap_or(&0);
        let cv = *c.get(i).unwrap_or(&0);
        if rv != cv {
            return rv > cv;
        }
    }
    let r_pre = remote.contains('-');
    let c_pre = current.contains('-');
    !r_pre && c_pre
}

pub fn check_github_release(current_version: &str) -> UpdateCheckResult {
    let agent = ureq::AgentBuilder::new()
        .timeout_connect(Duration::from_secs(10))
        .timeout_read(Duration::from_secs(12))
        .build();

    let resp = match agent
        .get(LATEST_RELEASE_API)
        .set("Accept", "application/vnd.github+json")
        .set("User-Agent", &format!("Rayline-Desktop/{}", current_version))
        .call()
    {
        Ok(r) => r,
        Err(ureq::Error::Status(404, _)) => {
            return UpdateCheckResult {
                status: "UP_TO_DATE".into(),
                current_version: current_version.into(),
                latest_tag: Some(format!("v{}", current_version)),
                title: None,
                release_notes: None,
                release_page_url: None,
                windows_installer_url: None,
                windows_installer_name: None,
                windows_portable_url: None,
                windows_portable_name: None,
                error_message: None,
            };
        }
        Err(e) => {
            return UpdateCheckResult {
                status: "ERROR".into(),
                current_version: current_version.into(),
                latest_tag: None,
                title: None,
                release_notes: None,
                release_page_url: None,
                windows_installer_url: None,
                windows_installer_name: None,
                windows_portable_url: None,
                windows_portable_name: None,
                error_message: Some(format!("无法连接 GitHub（{}），请检查网络或手动前往发布页查看", e)),
            };
        }
    };

    let json: Value = match resp.into_json() {
        Ok(v) => v,
        Err(e) => {
            return UpdateCheckResult {
                status: "ERROR".into(),
                current_version: current_version.into(),
                latest_tag: None,
                title: None,
                release_notes: None,
                release_page_url: None,
                windows_installer_url: None,
                windows_installer_name: None,
                windows_portable_url: None,
                windows_portable_name: None,
                error_message: Some(format!("解析版本信息失败: {}", e)),
            };
        }
    };

    let tag = json["tag_name"].as_str().unwrap_or("").trim().to_string();
    let title = json["name"]
        .as_str()
        .filter(|s| !s.trim().is_empty())
        .map(|s| s.to_string())
        .unwrap_or_else(|| format!("折光归序 Rayline {}", tag));
    let notes = json["body"]
        .as_str()
        .filter(|s| !s.trim().is_empty())
        .map(|s| s.to_string())
        .unwrap_or_else(|| "前往 GitHub Release 页面查看更新详情。".into());
    let html_url = json["html_url"]
        .as_str()
        .filter(|s| !s.trim().is_empty())
        .map(|s| s.to_string())
        .unwrap_or_else(|| format!("https://github.com/UID000000001/Rayline/releases/tag/{}", tag));

    let mut installer_url: Option<String> = None;
    let mut installer_name: Option<String> = None;
    let mut portable_url: Option<String> = None;
    let mut portable_name: Option<String> = None;

    if let Some(assets) = json["assets"].as_array() {
        for a in assets {
            let name = a["name"].as_str().unwrap_or("");
            let lower = name.to_ascii_lowercase();
            let dl = a["browser_download_url"].as_str().map(|s| s.to_string());
            if lower.ends_with(".exe") && installer_url.is_none() {
                installer_name = Some(name.to_string());
                installer_url = dl;
            } else if lower.contains("windows") && lower.ends_with(".zip") && portable_url.is_none() {
                portable_name = Some(name.to_string());
                portable_url = dl;
            }
        }
    }

    if is_newer_version(&tag, current_version) {
        UpdateCheckResult {
            status: "UPDATE_AVAILABLE".into(),
            current_version: current_version.into(),
            latest_tag: Some(tag),
            title: Some(title),
            release_notes: Some(notes),
            release_page_url: Some(html_url),
            windows_installer_url: installer_url,
            windows_installer_name: installer_name,
            windows_portable_url: portable_url,
            windows_portable_name: portable_name,
            error_message: None,
        }
    } else {
        UpdateCheckResult {
            status: "UP_TO_DATE".into(),
            current_version: current_version.into(),
            latest_tag: Some(tag),
            title: Some(title),
            release_notes: None,
            release_page_url: Some(html_url),
            windows_installer_url: installer_url,
            windows_installer_name: installer_name,
            windows_portable_url: portable_url,
            windows_portable_name: portable_name,
            error_message: None,
        }
    }
}
