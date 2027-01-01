//! Spicetify theme discovery and conversion (`color.ini` + optional `user.css`) into native
//! Mystify `.css` themes with multi-scheme `/* @scheme Name */` support.
use std::collections::HashMap;
use std::path::{Path, PathBuf};

const MAX_INI_BYTES: u64 = 256 << 10;
const MAX_CSS_BYTES: u64 = 512 << 10;

/// A discovered Spicetify theme folder ready to import into Mystify.
#[derive(Clone, Debug)]
pub struct SpicetifyTheme {
    pub name: String,
    pub color_ini: Option<PathBuf>,
    pub user_css: Option<PathBuf>,
    pub schemes: Vec<String>,
    pub has_user_css_vars: bool,
}

/// Standard Spicetify Themes directory on Windows, macOS, and Linux.
pub fn spicetify_themes_dir() -> Option<PathBuf> {
    #[cfg(windows)]
    {
        if let Some(appdata) = std::env::var_os("APPDATA") {
            let p = PathBuf::from(appdata).join("spicetify").join("Themes");
            if p.is_dir() {
                return Some(p);
            }
        }
        if let Some(local) = std::env::var_os("LOCALAPPDATA") {
            let p = PathBuf::from(local).join("spicetify").join("Themes");
            if p.is_dir() {
                return Some(p);
            }
        }
        std::env::var_os("APPDATA").map(|a| PathBuf::from(a).join("spicetify").join("Themes"))
    }
    #[cfg(not(windows))]
    {
        if let Some(xdg) = std::env::var_os("XDG_CONFIG_HOME") {
            let p = PathBuf::from(xdg).join("spicetify").join("Themes");
            if p.is_dir() {
                return Some(p);
            }
        }
        std::env::var_os("HOME").map(|h| PathBuf::from(h).join(".config").join("spicetify").join("Themes"))
    }
}

/// Normalizes a Spicetify hex value (e.g. `1e1e2e`, `#1e1e2e`, `1e1e2eff`, `fff`) into `#rrggbb`.
fn normalize_hex(raw: &str) -> Option<String> {
    let token = raw
        .split([';', '#'])
        .find(|part| !part.trim().is_empty())
        .unwrap_or(raw)
        .trim()
        .trim_start_matches('#');
    let hex: String = token
        .chars()
        .take_while(|c| c.is_ascii_hexdigit())
        .collect();
    match hex.len() {
        3 => {
            let b = hex.as_bytes();
            Some(format!(
                "#{}{}{}{}{}{}",
                b[0] as char, b[0] as char, b[1] as char, b[1] as char, b[2] as char, b[2] as char
            ))
        }
        6 => Some(format!("#{}", hex.to_ascii_lowercase())),
        8 => Some(format!("#{}", hex[..6].to_ascii_lowercase())),
        _ => None,
    }
}

/// Parses a Spicetify `color.ini` file into ordered `(scheme_name, key -> #rrggbb)` sections.
pub fn parse_color_ini(raw: &str) -> Vec<(String, HashMap<String, String>)> {
    let mut sections: Vec<(String, HashMap<String, String>)> = Vec::new();
    let mut current: Option<usize> = None;

    for line in raw.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() || trimmed.starts_with(';') || trimmed.starts_with('#') {
            continue;
        }
        if let Some(header) = trimmed.strip_prefix('[').and_then(|s| s.strip_suffix(']')) {
            let name = header.trim();
            if !name.is_empty() {
                if let Some(idx) = sections.iter().position(|(n, _)| n.eq_ignore_ascii_case(name)) {
                    current = Some(idx);
                } else {
                    sections.push((name.to_owned(), HashMap::new()));
                    current = Some(sections.len() - 1);
                }
            }
            continue;
        }
        let Some((key, val)) = trimmed.split_once('=') else { continue };
        let key = key.trim().to_ascii_lowercase().replace('_', "-");
        // Strip inline comments after whitespace + ';' or '#' (when not leading hex '#').
        let val = val.trim();
        let val = if let Some(rest) = val.strip_prefix('#') {
            format!("#{}", rest.split([';', ' ', '\t']).next().unwrap_or(""))
        } else {
            val.split([';', '#']).next().unwrap_or("").trim().to_owned()
        };
        let Some(hex) = normalize_hex(&val) else { continue };
        let idx = match current {
            Some(i) => i,
            None => {
                sections.push(("Default".into(), HashMap::new()));
                current = Some(0);
                0
            }
        };
        sections[idx].1.insert(key, hex);
    }

    sections.retain(|(_, map)| !map.is_empty());
    sections
}

/// Extracts `--spice-*` hex colors and optional primary font family from a Spicetify `user.css`.
pub fn extract_user_css_hints(css: &str) -> (HashMap<String, String>, Option<String>) {
    let mut vars = HashMap::new();
    let mut font = None;

    for line in css.lines() {
        let trimmed = line.trim();
        if let Some(rest) = trimmed.strip_prefix("--spice-") {
            if let Some((k, v)) = rest.split_once(':') {
                let key = k.trim().to_ascii_lowercase();
                let val = v.trim().trim_end_matches(';').trim();
                if let Some(hex) = normalize_hex(val) {
                    vars.entry(key).or_insert(hex);
                }
            }
        }
        if font.is_none() {
            let lower = trimmed.to_ascii_lowercase();
            if let Some(pos) = lower.find("font-family:") {
                let raw_val = trimmed[pos + "font-family:".len()..]
                    .trim()
                    .trim_end_matches(';');
                if let Some(first) = raw_val.split(',').next() {
                    let clean = first.trim().trim_matches(['"', '\'']).trim();
                    let skip = clean.is_empty()
                        || clean.starts_with("var(")
                        || matches!(
                            clean.to_ascii_lowercase().as_str(),
                            "inherit"
                                | "initial"
                                | "unset"
                                | "sans-serif"
                                | "serif"
                                | "monospace"
                                | "system-ui"
                                | "spotify-circular"
                                | "circularsp"
                        );
                    if !skip && clean.len() <= 48 && !clean.contains(['{', '}', ';']) {
                        font = Some(clean.to_owned());
                    }
                }
            }
        }
    }

    (vars, font)
}

fn write_scheme_vars(out: &mut String, map: &HashMap<String, String>, font: Option<&str>) {
    let get = |keys: &[&str]| -> Option<&str> {
        keys.iter().find_map(|k| map.get(*k).map(String::as_str))
    };

    out.push_str(":root {\n");
    if let Some(c) = get(&["main", "main-elevated", "player", "sidebar"]) {
        out.push_str(&format!("  --bg-top: {c};\n"));
    }
    if let Some(c) = get(&["sidebar", "player", "main"]) {
        out.push_str(&format!("  --bg-bottom: {c};\n"));
    }
    if let Some(c) = get(&["sidebar", "card", "player", "main"]) {
        out.push_str(&format!("  --panel: {c};\n"));
    }
    if let Some(c) = get(&["card", "main-elevated", "sidebar", "player"]) {
        out.push_str(&format!("  --surface-bg: {c};\n"));
    }
    if let Some(c) = get(&["misc", "selected-row", "shadow"]) {
        out.push_str(&format!("  --surface-border: {c};\n"));
    }
    if let Some(c) = get(&["text"]) {
        out.push_str(&format!("  --text: {c};\n"));
    }
    if let Some(c) = get(&["subtext", "button-disabled"]) {
        out.push_str(&format!("  --muted: {c};\n"));
    }
    if let Some(c) = get(&["button-disabled", "misc", "subtext"]) {
        out.push_str(&format!("  --faint: {c};\n"));
    }
    if let Some(c) = get(&["button", "button-active", "tab-active", "notification"]) {
        out.push_str(&format!("  --accent: {c};\n"));
        out.push_str(&format!("  --play-bg: {c};\n"));
        out.push_str(&format!("  --button-active-bg: {c};\n"));
    }
    if let Some(c) = get(&["selected-row", "tab-active", "card"]) {
        out.push_str(&format!("  --button-bg: {c};\n"));
    }
    if let Some(c) = get(&["button-active", "highlight-elevated", "highlight", "selected-row"]) {
        out.push_str(&format!("  --button-hover: {c};\n"));
    }
    if let Some(c) = get(&["text"]) {
        out.push_str(&format!("  --button-color: {c};\n"));
    }
    if let Some(f) = font {
        out.push_str(&format!("  --font: \"{f}\";\n"));
    }
    out.push_str("}\n");
}

/// Converts a Spicetify theme (`color.ini` and optional `user.css`) into a native Mystify `.css` file.
pub fn convert_spicetify_theme(
    name: &str,
    color_ini: Option<&str>,
    user_css: Option<&str>,
) -> Option<String> {
    let clean_name: String = name
        .chars()
        .filter(|c| !c.is_control())
        .take(48)
        .collect::<String>()
        .replace("*/", "");
    let clean_name = if clean_name.trim().is_empty() {
        "Spicetify Theme".to_owned()
    } else {
        clean_name.trim().to_owned()
    };

    let (css_vars, font) = user_css.map(extract_user_css_hints).unwrap_or_default();
    let mut schemes = color_ini.map(parse_color_ini).unwrap_or_default();
    if schemes.is_empty() && !css_vars.is_empty() {
        schemes.push(("Default".into(), css_vars.clone()));
    }
    if schemes.is_empty() {
        return None;
    }

    let mut out = String::new();
    out.push_str(&format!(
        "/*\n * @name {clean_name}\n * @about Imported from Spicetify\n */\n\n"
    ));

    // Base `:root` uses the first scheme merged with any `--spice-*` overrides from user.css.
    let mut base = schemes[0].1.clone();
    for (k, v) in &css_vars {
        base.entry(k.clone()).or_insert_with(|| v.clone());
    }
    write_scheme_vars(&mut out, &base, font.as_deref());

    // Emit native `/* @scheme Name */` sections when color.ini defines multiple schemes.
    if schemes.len() >= 2 {
        for (scheme_name, map) in &schemes {
            let safe_scheme = scheme_name.replace("*/", "").trim().to_owned();
            if safe_scheme.is_empty() {
                continue;
            }
            out.push_str(&format!("\n/* @scheme {safe_scheme} */\n"));
            write_scheme_vars(&mut out, map, None);
        }
    }

    Some(out)
}

/// Converts a standalone `color.ini` file (and sibling `user.css` if present) into `(name, css)`.
pub fn convert_theme_from_ini_path(path: &Path) -> Option<(String, String)> {
    let meta = std::fs::metadata(path).ok()?;
    if meta.len() > MAX_INI_BYTES {
        return None;
    }
    let ini = std::fs::read_to_string(path).ok()?;
    let parent = path.parent();
    let name = parent
        .and_then(|p| p.file_name())
        .and_then(|n| n.to_str())
        .filter(|n| !n.eq_ignore_ascii_case("Themes") && !n.eq_ignore_ascii_case("Downloads"))
        .or_else(|| path.file_stem().and_then(|s| s.to_str()))
        .unwrap_or("Spicetify Theme")
        .to_owned();
    let user_css = parent
        .map(|p| p.join("user.css"))
        .filter(|p| std::fs::metadata(p).is_ok_and(|m| m.is_file() && m.len() <= MAX_CSS_BYTES))
        .and_then(|p| std::fs::read_to_string(p).ok());
    let css = convert_spicetify_theme(&name, Some(&ini), user_css.as_deref())?;
    Some((name, css))
}

/// Converts a discovered [`SpicetifyTheme`] entry into native Mystify CSS.
pub fn convert_discovered_theme(item: &SpicetifyTheme) -> Option<String> {
    let ini = item
        .color_ini
        .as_ref()
        .filter(|p| std::fs::metadata(p).is_ok_and(|m| m.len() <= MAX_INI_BYTES))
        .and_then(|p| std::fs::read_to_string(p).ok());
    let css = item
        .user_css
        .as_ref()
        .filter(|p| std::fs::metadata(p).is_ok_and(|m| m.len() <= MAX_CSS_BYTES))
        .and_then(|p| std::fs::read_to_string(p).ok());
    convert_spicetify_theme(&item.name, ini.as_deref(), css.as_deref())
}

/// Scans a Spicetify `Themes` directory for theme subfolders containing `color.ini` and/or `user.css`.
pub fn scan_spicetify_themes_folder(dir: &Path) -> Vec<SpicetifyTheme> {
    let Ok(entries) = std::fs::read_dir(dir) else {
        return Vec::new();
    };
    let mut out = Vec::new();
    for entry in entries.flatten() {
        let path = entry.path();
        if !path.is_dir() {
            continue;
        }
        let Some(name) = path.file_name().and_then(|n| n.to_str()).map(String::from) else {
            continue;
        };
        if name.starts_with('.') {
            continue;
        }
        let ini_path = path.join("color.ini");
        let css_path = path.join("user.css");
        let color_ini = ini_path
            .is_file()
            .then_some(ini_path)
            .filter(|p| std::fs::metadata(p).is_ok_and(|m| m.len() <= MAX_INI_BYTES));
        let user_css = css_path
            .is_file()
            .then_some(css_path)
            .filter(|p| std::fs::metadata(p).is_ok_and(|m| m.len() <= MAX_CSS_BYTES));
        if color_ini.is_none() && user_css.is_none() {
            continue;
        }
        let schemes: Vec<String> = color_ini
            .as_ref()
            .and_then(|p| std::fs::read_to_string(p).ok())
            .map(|raw| parse_color_ini(&raw).into_iter().map(|(s, _)| s).collect())
            .unwrap_or_default();
        let has_user_css_vars = user_css
            .as_ref()
            .and_then(|p| std::fs::read_to_string(p).ok())
            .is_some_and(|raw| {
                let (v, f) = extract_user_css_hints(&raw);
                !v.is_empty() || f.is_some()
            });
        if schemes.is_empty() && !has_user_css_vars {
            continue;
        }
        out.push(SpicetifyTheme {
            name,
            color_ini,
            user_css,
            schemes,
            has_user_css_vars,
        });
    }
    out.sort_by(|a, b| a.name.to_lowercase().cmp(&b.name.to_lowercase()));
    out
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::themes::files::Theme;

    #[test]
    fn converts_multi_scheme_color_ini_and_user_css_into_valid_mystify_theme() {
        let ini = r#"
; Catppuccin sample
[Mocha]
text               = cdd6f4
subtext            = a6adc8
main               = 1e1e2e
sidebar            = 181825
player             = 181825
card               = 313244
selected-row       = 45475a
button             = cba6f7
button-active      = b4befe
button-disabled    = 585b70
misc               = 6c7086

[Latte]
text               = #4c4f69
subtext            = #6c6f85
main               = #eff1f5
sidebar            = #e6e9ef
card               = #ccd0da
button             = #8839ef
"#;
        let user_css = r#"
:root {
  --spice-text: #cdd6f4;
  font-family: "Inter", sans-serif;
}
"#;
        let css = convert_spicetify_theme("Catppuccin", Some(ini), Some(user_css)).expect("converted");
        let parsed = Theme::parse("catppuccin.css", css);
        assert_eq!(parsed.name, "Catppuccin");
        assert_eq!(parsed.font.as_deref(), Some("Inter"));
        assert_eq!(parsed.schemes.len(), 2);
        assert_eq!(parsed.schemes[0].0, "Mocha");
        assert_eq!(parsed.schemes[1].0, "Latte");
        assert!(parsed.colors.bg_top.is_some());
        assert!(parsed.colors.accent.is_some());
        let latte = parsed.resolved_colors(Some("Latte"), None);
        assert!(latte.bg_top.unwrap().luma() > 0.8);
    }
}
