use rand::Rng;
use sha2::{Digest, Sha256};

const RECOVERY_ALPHABET: &[u8] = b"ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

fn sha256_hex(input: &str) -> String {
    let mut hasher = Sha256::new();
    hasher.update(input.as_bytes());
    let result = hasher.finalize();
    result.iter().map(|b| format!("{:02x}", b)).collect()
}

pub fn generate_salt_hex() -> String {
    let mut bytes = [0u8; 16];
    rand::thread_rng().fill(&mut bytes);
    bytes.iter().map(|b| format!("{:02x}", b)).collect()
}

pub fn hash_pin(pin: &str, salt_hex: &str) -> String {
    sha256_hex(&format!("{}:{}:RaylineDesktopVaultV1", salt_hex, pin.trim()))
}

pub fn verify_pin(pin: &str, salt_hex: &str, expected_hash: &str) -> bool {
    constant_time_eq(&hash_pin(pin, salt_hex), expected_hash)
}

pub fn normalize_answer(answer: &str) -> String {
    answer
        .trim()
        .to_lowercase()
        .split_whitespace()
        .collect::<Vec<_>>()
        .join(" ")
}

pub fn hash_security_answer(answer: &str, salt_hex: &str) -> String {
    let norm = normalize_answer(answer);
    sha256_hex(&format!("{}:{}:RaylineDesktopSecQA1", salt_hex, norm))
}

pub fn verify_security_answer(answer: &str, salt_hex: &str, expected_hash: &str) -> bool {
    constant_time_eq(&hash_security_answer(answer, salt_hex), expected_hash)
}

pub fn generate_recovery_code() -> String {
    let mut rng = rand::thread_rng();
    let chars: Vec<char> = (0..12)
        .map(|_| {
            let idx = rng.gen_range(0..RECOVERY_ALPHABET.len());
            RECOVERY_ALPHABET[idx] as char
        })
        .collect();
    format!(
        "{}-{}-{}",
        chars[0..4].iter().collect::<String>(),
        chars[4..8].iter().collect::<String>(),
        chars[8..12].iter().collect::<String>()
    )
}

pub fn normalize_recovery_code(code: &str) -> String {
    code.chars()
        .filter(|c| c.is_ascii_alphanumeric())
        .map(|c| c.to_ascii_uppercase())
        .collect()
}

pub fn hash_recovery_code(code: &str, salt_hex: &str) -> String {
    let norm = normalize_recovery_code(code);
    sha256_hex(&format!("{}:{}:RaylineDesktopRecovery1", salt_hex, norm))
}

pub fn verify_recovery_code(code: &str, salt_hex: &str, expected_hash: &str) -> bool {
    constant_time_eq(&hash_recovery_code(code, salt_hex), expected_hash)
}

fn constant_time_eq(a: &str, b: &str) -> bool {
    if a.len() != b.len() {
        return false;
    }
    let mut diff = 0u8;
    for (x, y) in a.bytes().zip(b.bytes()) {
        diff |= x ^ y;
    }
    diff == 0
}
