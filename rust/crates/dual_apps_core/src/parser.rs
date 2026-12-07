#[derive(Debug, Clone, PartialEq, Eq)]
pub struct ParsedUser {
    pub id: i32,
    pub name: String,
    pub flags: String,
    pub is_running: bool,
}

/// Zero-regex single-pass parser for `pm list users` output.
/// Expected lines: `UserInfo{95:DUAL_APP:20001030} running`
pub fn parse_users(raw: &str) -> Vec<ParsedUser> {
    let mut users = Vec::new();
    for line in raw.lines() {
        let trimmed = line.trim();
        let Some(start) = trimmed.find("UserInfo{") else {
            continue;
        };
        let rest = &trimmed[start + "UserInfo{".len()..];
        let Some(end) = rest.find('}') else {
            continue;
        };
        let inner = &rest[..end];
        let tail = &rest[end + 1..];

        let mut parts = inner.splitn(3, ':');
        let Some(id_str) = parts.next() else {
            continue;
        };
        let Ok(id) = id_str.trim().parse::<i32>() else {
            continue;
        };
        let name_raw = parts.next().unwrap_or("").trim();
        let flags = parts.next().unwrap_or("").trim().to_string();
        let name = if name_raw.is_empty() {
            format!("User {id}")
        } else {
            name_raw.to_string()
        };
        let is_running = tail
            .as_bytes()
            .windows(7)
            .any(|w| w.eq_ignore_ascii_case(b"running"));

        users.push(ParsedUser {
            id,
            name,
            flags,
            is_running,
        });
    }
    users
}

/// Single-pass parser for `pm list packages` or `pm path` output.
/// Strips `package:` prefix and returns trimmed non-empty lines.
pub fn parse_package_lines(raw: &str) -> Vec<String> {
    let mut out = Vec::new();
    for line in raw.lines() {
        let trimmed = line.trim();
        if let Some(pkg) = trimmed.strip_prefix("package:") {
            let clean = pkg.trim();
            if !clean.is_empty() {
                out.push(clean.to_string());
            }
        }
    }
    out
}

/// Extracts the numeric session ID from `pm install-create` output, e.g.
/// `Success: created install session [123456789]`.
pub fn parse_session_id(raw: &str) -> Option<String> {
    let start = raw.find('[')?;
    let rest = &raw[start + 1..];
    let end = rest.find(']')?;
    let candidate = rest[..end].trim();
    if !candidate.is_empty() && candidate.bytes().all(|b| b.is_ascii_digit()) {
        Some(candidate.to_string())
    } else {
        None
    }
}

/// Formats byte counts into human-readable units (B, KB, MB, GB).
pub fn format_bytes(bytes: u64) -> String {
    if bytes < 1024 {
        return format!("{bytes} B");
    }
    let kb = bytes as f64 / 1024.0;
    if kb < 1024.0 {
        return format!("{kb:.1} KB");
    }
    let mb = kb / 1024.0;
    if mb < 1024.0 {
        return format!("{mb:.1} MB");
    }
    let gb = mb / 1024.0;
    format!("{gb:.2} GB")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_samsung_dual_users() {
        let input = "Users:\n\tUserInfo{0:Owner:4c13} running\n\tUserInfo{95:DUAL_APP:20001030} running\n";
        let users = parse_users(input);
        assert_eq!(users.len(), 2);
        assert_eq!(users[0].id, 0);
        assert_eq!(users[0].name, "Owner");
        assert!(users[0].is_running);
        assert_eq!(users[1].id, 95);
        assert_eq!(users[1].name, "DUAL_APP");
        assert!(users[1].is_running);
    }

    #[test]
    fn parses_packages_and_paths() {
        let input = "package:com.whatsapp\npackage:/data/app/base.apk\nignored\npackage:  \n";
        let items = parse_package_lines(input);
        assert_eq!(items, vec!["com.whatsapp", "/data/app/base.apk"]);
    }

    #[test]
    fn extracts_session_id() {
        assert_eq!(
            parse_session_id("Success: created install session [987654321]\n"),
            Some("987654321".to_string())
        );
        assert_eq!(parse_session_id("Failure [INSTALL_FAILED]"), None);
    }

    #[test]
    fn formats_byte_sizes() {
        assert_eq!(format_bytes(512), "512 B");
        assert_eq!(format_bytes(2048), "2.0 KB");
        assert_eq!(format_bytes(1024 * 1024 * 5), "5.0 MB");
    }
}
