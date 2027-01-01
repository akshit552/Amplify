//! Offline Latin transliteration for Indic (Brahmic) scripts:
//! Devanagari (Hindi, Marathi, Sanskrit, Nepali), Bengali/Assamese, Gurmukhi (Punjabi),
//! Gujarati, Odia, Tamil, Telugu, Kannada, and Malayalam.

/// Returns `true` if `c` belongs to any supported Indic Unicode block.
pub fn is_indic(c: char) -> bool {
    matches!(c as u32, 0x0900..=0x0D7F)
}

#[derive(Clone, Copy, PartialEq, Eq)]
struct Script {
    base: u32,
    /// North Indian scripts drop the inherent trailing/medial schwa ('a').
    schwa_deletion: bool,
    /// Gurmukhi uses addak (0x0A71) to double the following consonant and tippi (0x0A70) as nasal.
    gurmukhi: bool,
    /// Bengali pronounces 'व'/va as 'b' or 'w'; standard offset 0x35 is unused except Assamese 'ৱ'.
    bengali: bool,
}

fn script_of(c: char) -> Option<Script> {
    let cp = c as u32;
    let base = match cp {
        0x0900..=0x097F => 0x0900, // Devanagari
        0x0980..=0x09FF => 0x0980, // Bengali / Assamese
        0x0A00..=0x0A7F => 0x0A00, // Gurmukhi (Punjabi)
        0x0A80..=0x0AFF => 0x0A80, // Gujarati
        0x0B00..=0x0B7F => 0x0B00, // Odia
        0x0B80..=0x0BFF => 0x0B80, // Tamil
        0x0C00..=0x0C7F => 0x0C00, // Telugu
        0x0C80..=0x0CFF => 0x0C80, // Kannada
        0x0D00..=0x0D7F => 0x0D00, // Malayalam
        _ => return None,
    };
    Some(Script {
        base,
        schwa_deletion: base <= 0x0B00,
        gurmukhi: base == 0x0A00,
        bengali: base == 0x0980,
    })
}

fn is_consonant_offset(off: u32) -> bool {
    matches!(off, 0x15..=0x39 | 0x58..=0x5F)
}

fn is_matra_offset(off: u32) -> bool {
    matches!(off, 0x3E..=0x4C | 0x55..=0x57 | 0x62..=0x63)
}

fn is_virama(off: u32) -> bool {
    off == 0x4D
}

fn is_nukta(off: u32) -> bool {
    off == 0x3C
}

fn independent_vowel(off: u32) -> Option<&'static str> {
    Some(match off {
        0x05 => "a",
        0x06 => "aa",
        0x07 => "i",
        0x08 => "i",
        0x09 => "u",
        0x0A => "u",
        0x0B => "ri",
        0x0C => "lri",
        0x0D | 0x0E | 0x0F => "e",
        0x10 => "ai",
        0x11 | 0x12 | 0x13 => "o",
        0x14 => "au",
        0x60 => "ri",
        0x61 => "lri",
        _ => return None,
    })
}

fn matra_vowel(off: u32) -> Option<&'static str> {
    Some(match off {
        0x3E => "a",
        0x3F => "i",
        0x40 => "i",
        0x41 => "u",
        0x42 => "u",
        0x43 | 0x44 => "ri",
        0x45 | 0x46 | 0x47 => "e",
        0x48 => "ai",
        0x49 | 0x4A | 0x4B => "o",
        0x4C => "au",
        0x55 | 0x56 => "ai",
        0x57 => "au",
        0x62 | 0x63 => "lri",
        _ => return None,
    })
}

fn consonant_str(off: u32, nukta: bool, sc: Script) -> Option<&'static str> {
    if nukta {
        let mapped = match off {
            0x15 => Some("q"),  // क़
            0x16 => Some("kh"), // ख़ / ਖ਼
            0x17 => Some("gh"), // ग़ / ਗ਼
            0x1C => Some("z"),  // ज़ / ਜ਼
            0x21 => Some("d"),  // ड़
            0x22 => Some("dh"), // ढ़
            0x2B => Some("f"),  // फ़ / ਫ਼
            0x2F => Some("y"),  // य़
            0x38 if sc.gurmukhi => Some("sh"), // ਸ਼
            0x32 if sc.gurmukhi => Some("l"),  // ਲ਼
            _ => None,
        };
        if mapped.is_some() {
            return mapped;
        }
    }
    Some(match off {
        0x15 => "k",
        0x16 => "kh",
        0x17 => "g",
        0x18 => "gh",
        0x19 => "ng",
        0x1A => "ch",
        0x1B => "chh",
        0x1C => "j",
        0x1D => "jh",
        0x1E => "ny",
        0x1F => "t",
        0x20 => "th",
        0x21 => "d",
        0x22 => "dh",
        0x23 => "n",
        0x24 => "t",
        0x25 => "th",
        0x26 => "d",
        0x27 => "dh",
        0x28 | 0x29 => "n",
        0x2A => "p",
        0x2B => "ph",
        0x2C => "b",
        0x2D => "bh",
        0x2E => "m",
        0x2F => "y",
        0x30 | 0x31 => "r",
        0x32 | 0x33 => "l",
        0x34 => "zh",
        0x35 => if sc.bengali { "b" } else { "v" },
        0x36 => "sh",
        0x37 => "sh",
        0x38 => "s",
        0x39 => "h",
        // Precomposed nukta consonants (Devanagari / Bengali / Gurmukhi).
        0x58 => "q",
        0x59 => "kh",
        0x5A => "gh",
        0x5B => "z",
        0x5C => if sc.gurmukhi { "d" } else { "d" },
        0x5D => "dh",
        0x5E => "f",
        0x5F => "y",
        _ => return None,
    })
}

fn is_labial(off: u32) -> bool {
    matches!(off, 0x2A..=0x2E)
}

#[derive(Clone, Copy)]
enum UnitKind {
    Consonant {
        text: &'static str,
        has_vowel: bool,
        has_virama: bool,
        after_virama: bool,
    },
    Other,
}

/// Transliterates Indic script characters in `text` into readable Latin letters while leaving
/// non-Indic characters (spaces, Latin text, punctuation) intact.
pub fn romanize(text: &str) -> String {
    let chars: Vec<char> = text.chars().collect();
    let mut out = String::with_capacity(text.len());
    let mut i = 0;

    while i < chars.len() {
        let Some(sc) = script_of(chars[i]) else {
            out.push(chars[i]);
            i += 1;
            continue;
        };

        // Collect a contiguous run belonging to the same Indic script (one word).
        let run_start = i;
        while i < chars.len() && script_of(chars[i]).is_some_and(|s| s.base == sc.base) {
            i += 1;
        }
        romanize_word(&chars[run_start..i], sc, &mut out);
    }

    out
}

fn romanize_word(word: &[char], sc: Script, out: &mut String) {
    // Pass 1: parse into phonetic units so North Indian schwa deletion can inspect neighbors.
    struct Unit {
        kind: UnitKind,
        emitted: String,
    }

    let mut units: Vec<Unit> = Vec::with_capacity(word.len());
    let mut idx = 0;
    let mut double_next = false;
    let mut prev_virama = false;

    while idx < word.len() {
        let c = word[idx];
        let off = c as u32 - sc.base;

        // Gurmukhi addak doubles the next consonant.
        if sc.gurmukhi && off == 0x71 {
            double_next = true;
            idx += 1;
            continue;
        }
        // Gurmukhi tippi (0x70) behaves like anusvara.
        if sc.gurmukhi && off == 0x70 {
            let next_off = word.get(idx + 1).map(|&ch| ch as u32 - sc.base);
            let nasal = if next_off.is_some_and(is_labial) { "m" } else { "n" };
            units.push(Unit { kind: UnitKind::Other, emitted: nasal.into() });
            prev_virama = false;
            idx += 1;
            continue;
        }

        // Special Devanagari conjuncts: ज्ञ -> gy, क्ष -> ksh.
        if idx + 2 < word.len()
            && is_virama(word[idx + 1] as u32 - sc.base)
            && ((off == 0x1C && (word[idx + 2] as u32 - sc.base) == 0x1E)
                || (off == 0x15 && (word[idx + 2] as u32 - sc.base) == 0x37))
        {
            let text = if off == 0x1C { "gy" } else { "ksh" };
            idx += 3;
            let mut has_vowel = false;
            let mut has_virama = false;
            let mut s = String::from(text);
            if let Some(&next) = word.get(idx) {
                let noff = next as u32 - sc.base;
                if is_virama(noff) {
                    has_virama = true;
                    idx += 1;
                } else if let Some(v) = matra_vowel(noff) {
                    s.push_str(v);
                    has_vowel = true;
                    idx += 1;
                }
            }
            units.push(Unit {
                kind: UnitKind::Consonant {
                    text,
                    has_vowel,
                    has_virama,
                    after_virama: true,
                },
                emitted: s,
            });
            prev_virama = has_virama;
            double_next = false;
            continue;
        }

        if is_consonant_offset(off) {
            let mut nukta = false;
            idx += 1;
            if word.get(idx).is_some_and(|&ch| is_nukta(ch as u32 - sc.base)) {
                nukta = true;
                idx += 1;
            }
            let base = consonant_str(off, nukta, sc).unwrap_or("");
            let mut s = String::new();
            if std::mem::take(&mut double_next) && !base.is_empty() {
                s.push_str(&base[..1]);
            }
            s.push_str(base);

            let mut has_vowel = false;
            let mut has_virama = false;
            if let Some(&next) = word.get(idx) {
                let noff = next as u32 - sc.base;
                if is_virama(noff) {
                    has_virama = true;
                    idx += 1;
                    // Skip optional ZWNJ/ZWJ after virama.
                } else if is_matra_offset(noff) {
                    if let Some(v) = matra_vowel(noff) {
                        s.push_str(v);
                        has_vowel = true;
                    }
                    idx += 1;
                    // Handle two-part South/East Indian matras if another matra follows.
                    if word.get(idx).is_some_and(|&ch| is_matra_offset(ch as u32 - sc.base)) {
                        idx += 1;
                    }
                }
            }
            units.push(Unit {
                kind: UnitKind::Consonant {
                    text: base,
                    has_vowel,
                    has_virama,
                    after_virama: prev_virama,
                },
                emitted: s,
            });
            prev_virama = has_virama;
            continue;
        }

        prev_virama = false;
        double_next = false;
        idx += 1;

        if let Some(v) = independent_vowel(off) {
            units.push(Unit { kind: UnitKind::Other, emitted: v.into() });
        } else if matches!(off, 0x01 | 0x02) {
            let next_off = word.get(idx).map(|&ch| ch as u32 - sc.base);
            let nasal = if off == 0x02 && next_off.is_some_and(is_labial) { "m" } else { "n" };
            units.push(Unit { kind: UnitKind::Other, emitted: nasal.into() });
        } else if off == 0x03 {
            units.push(Unit { kind: UnitKind::Other, emitted: "h".into() });
        } else if matches!(off, 0x64 | 0x65) {
            units.push(Unit { kind: UnitKind::Other, emitted: ".".into() });
        } else if matches!(off, 0x66..=0x6F) {
            let d = char::from_u32('0' as u32 + (off - 0x66)).unwrap_or('0');
            units.push(Unit { kind: UnitKind::Other, emitted: d.to_string() });
        } else if off == 0x3D {
            // Avagraha (silent / apostrophe).
            units.push(Unit { kind: UnitKind::Other, emitted: "'".into() });
        } else if sc.gurmukhi && off == 0x72 {
            // Gurmukhi iri (carrier for i/ee/e when combined with following matra).
            if let Some(&next) = word.get(idx) {
                let noff = next as u32 - sc.base;
                if let Some(v) = matra_vowel(noff) {
                    units.push(Unit { kind: UnitKind::Other, emitted: v.into() });
                    idx += 1;
                }
            }
        } else if sc.gurmukhi && off == 0x73 {
            // Gurmukhi ura (carrier for u/oo/o when combined with following matra).
            if let Some(&next) = word.get(idx) {
                let noff = next as u32 - sc.base;
                if let Some(v) = matra_vowel(noff) {
                    units.push(Unit { kind: UnitKind::Other, emitted: v.into() });
                    idx += 1;
                }
            }
        } else if !is_nukta(off) && !is_virama(off) && !is_matra_offset(off) {
            // Preserve unknown punctuation or symbols in the block gracefully.
            if c == 'ॐ' {
                units.push(Unit { kind: UnitKind::Other, emitted: "om".into() });
            }
        }
    }

    // Pass 2: emit units, inserting inherent 'a' where appropriate.
    let len = units.len();
    for u_idx in 0..len {
        let u = &units[u_idx];
        out.push_str(&u.emitted);
        if let UnitKind::Consonant { text, has_vowel: false, has_virama: false, after_virama } = u.kind {
            if text.is_empty() {
                continue;
            }
            if !sc.schwa_deletion {
                out.push('a');
                continue;
            }
            let is_last = u_idx + 1 == len;
            // Word-final schwa deletion (keep 'a' on single-consonant words like "न" -> "na"
            // or after a consonant cluster like "कृष्ण" -> "krishna").
            if is_last {
                if len == 1 || after_virama {
                    out.push('a');
                }
                continue;
            }
            // Medial schwa deletion: drop inherent 'a' when non-initial, preceded by a simple
            // consonant (not a virama conjunct or anusvara nasal, so ज़िंदगी -> zindagi), and
            // followed by a consonant with an explicit vowel matra (e.g. करना -> karna, लड़की -> ladki).
            let prev_is_simple_consonant = u_idx > 0
                && matches!(
                    units.get(u_idx - 1).map(|p| p.kind),
                    Some(UnitKind::Consonant { has_virama: false, .. })
                );
            let drop_medial = prev_is_simple_consonant
                && !after_virama
                && matches!(
                    units.get(u_idx + 1).map(|n| n.kind),
                    Some(UnitKind::Consonant { has_vowel: true, has_virama: false, .. })
                );
            if !drop_medial {
                out.push('a');
            }
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn romanizes_hindi_bollywood_lyrics_naturally() {
        assert_eq!(romanize("तुम ही हो"), "tum hi ho");
        assert_eq!(romanize("मेरा दिल"), "mera dil");
        assert_eq!(romanize("ज़िंदगी"), "zindagi");
        assert_eq!(romanize("लड़की"), "ladki");
        assert_eq!(romanize("करना"), "karna");
        assert_eq!(romanize("प्यार"), "pyar");
        assert_eq!(romanize("कहानी"), "kahani");
        assert_eq!(romanize("आज"), "aaj");
        assert_eq!(romanize("मैं हूँ"), "main hun");
        assert_eq!(romanize("सफ़र"), "safar");
    }

    #[test]
    fn romanizes_other_indian_scripts() {
        // Punjabi (Gurmukhi)
        assert_eq!(romanize("ਦਿਲ"), "dil");
        // Tamil (no schwa deletion — explicit virama)
        assert_eq!(romanize("காதல்"), "katal");
        // Telugu
        assert_eq!(romanize("ప్రేమ"), "prema");
        // Bengali
        assert_eq!(romanize("ভালোবাসা"), "bhalobasa");
    }
}
