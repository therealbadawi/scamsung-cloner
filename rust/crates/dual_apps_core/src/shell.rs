/// Safely single-quotes an argument for POSIX `sh -c`.
pub fn shell_quote(input: &str) -> String {
    let mut out = String::with_capacity(input.len() + 2);
    out.push('\'');
    for ch in input.chars() {
        if ch == '\'' {
            out.push_str("'\\''");
        } else {
            out.push(ch);
        }
    }
    out.push('\'');
    out
}

/// ASCII case-insensitive substring check without allocating lowercased Strings.
pub fn contains_ascii_ignore_case(haystack: &str, needle: &str) -> bool {
    if needle.is_empty() {
        return true;
    }
    let h = haystack.as_bytes();
    let n = needle.as_bytes();
    if n.len() > h.len() {
        return false;
    }
    h.windows(n.len()).any(|w| w.eq_ignore_ascii_case(n))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn quotes_special_chars() {
        assert_eq!(shell_quote("com.example"), "'com.example'");
        assert_eq!(shell_quote("a'b"), "'a'\\''b'");
    }

    #[test]
    fn case_insensitive_match() {
        assert!(contains_ascii_ignore_case("WhatsApp Messenger", "app"));
        assert!(!contains_ascii_ignore_case("Telegram", "signal"));
    }
}
