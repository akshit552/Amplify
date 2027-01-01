//! Customizable Sonara-inspired keyboard shortcuts for Amplify.
//!
//! Only includes shortcuts for features that exist in Amplify (skips video
//! toggle, playback speed, and duplicate immersive lyrics). Every binding can
//! be rebound live in **Settings -> Controls -> Keyboard shortcuts** and is
//! persisted in `interface.json` via `#[serde(default)]`.

use rust_glass::input::{Key, Modifiers};
use serde::{Deserialize, Serialize};
use std::collections::HashMap;

/// Logical action triggered by a customizable keyboard shortcut.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum ShortcutAction {
    // Anywhere
    PlayPause,
    NextTrack,
    PrevTrack,
    SeekForward,
    SeekBack,
    RestartTrack,
    VolumeUp,
    VolumeDown,
    Mute,
    Shuffle,
    Repeat,
    LikeTrack,
    ExpandPlayer,
    ToggleLyrics,
    ToggleQueue,
    // Navigation
    QuickSearch,
    Home,
    Library,
    Settings,
    MiniPlayer,
    ToggleSidebar,
    FullScreenWindow,
    ShortcutList,
    // In the player
    AboutArtist,
    FullScreenLyrics,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum ShortcutGroup {
    Anywhere,
    Navigation,
    Player,
}

impl ShortcutGroup {
    pub const ALL: [Self; 3] = [Self::Anywhere, Self::Navigation, Self::Player];

    pub fn label(self) -> &'static str {
        match self {
            Self::Anywhere => "Anywhere",
            Self::Navigation => "Navigation",
            Self::Player => "In the player",
        }
    }
}

impl ShortcutAction {
    pub const ALL: [Self; 25] = [
        Self::PlayPause,
        Self::NextTrack,
        Self::PrevTrack,
        Self::SeekForward,
        Self::SeekBack,
        Self::RestartTrack,
        Self::VolumeUp,
        Self::VolumeDown,
        Self::Mute,
        Self::Shuffle,
        Self::Repeat,
        Self::LikeTrack,
        Self::ExpandPlayer,
        Self::ToggleLyrics,
        Self::ToggleQueue,
        Self::QuickSearch,
        Self::Home,
        Self::Library,
        Self::Settings,
        Self::MiniPlayer,
        Self::ToggleSidebar,
        Self::FullScreenWindow,
        Self::ShortcutList,
        Self::AboutArtist,
        Self::FullScreenLyrics,
    ];

    pub fn group(self) -> ShortcutGroup {
        match self {
            Self::QuickSearch
            | Self::Home
            | Self::Library
            | Self::Settings
            | Self::MiniPlayer
            | Self::ToggleSidebar
            | Self::FullScreenWindow
            | Self::ShortcutList => ShortcutGroup::Navigation,
            Self::AboutArtist | Self::FullScreenLyrics => ShortcutGroup::Player,
            _ => ShortcutGroup::Anywhere,
        }
    }

    pub fn label(self) -> &'static str {
        match self {
            Self::PlayPause => "Play or pause",
            Self::NextTrack => "Next song",
            Self::PrevTrack => "Previous song",
            Self::SeekForward => "Seek forward",
            Self::SeekBack => "Seek back",
            Self::RestartTrack => "Start the song over",
            Self::VolumeUp => "Volume up",
            Self::VolumeDown => "Volume down",
            Self::Mute => "Mute",
            Self::Shuffle => "Shuffle",
            Self::Repeat => "Repeat",
            Self::LikeTrack => "Like this song",
            Self::ExpandPlayer => "Open or close the player",
            Self::ToggleLyrics => "Lyrics",
            Self::ToggleQueue => "Up next",
            Self::QuickSearch => "Quick search",
            Self::Home => "Home",
            Self::Library => "Library",
            Self::Settings => "Settings",
            Self::MiniPlayer => "Mini player",
            Self::ToggleSidebar => "Show or hide the sidebar",
            Self::FullScreenWindow => "Full screen window",
            Self::ShortcutList => "List of shortcuts",
            Self::AboutArtist => "About the artist",
            Self::FullScreenLyrics => "Full-screen lyrics",
        }
    }

    pub fn default_bind(self) -> KeyBind {
        match self {
            Self::PlayPause => KeyBind::plain(KeyName::Space),
            Self::NextTrack => KeyBind::plain(KeyName::Char('n')),
            Self::PrevTrack => KeyBind::plain(KeyName::Char('p')),
            Self::SeekForward => KeyBind::plain(KeyName::Right),
            Self::SeekBack => KeyBind::plain(KeyName::Left),
            Self::RestartTrack => KeyBind::plain(KeyName::Home),
            Self::VolumeUp => KeyBind::cmd(KeyName::Up),
            Self::VolumeDown => KeyBind::cmd(KeyName::Down),
            Self::Mute => KeyBind::plain(KeyName::Char('m')),
            Self::Shuffle => KeyBind::plain(KeyName::Char('s')),
            Self::Repeat => KeyBind::plain(KeyName::Char('r')),
            Self::LikeTrack => KeyBind::plain(KeyName::Char('h')),
            Self::ExpandPlayer => KeyBind::plain(KeyName::Char('o')),
            Self::ToggleLyrics => KeyBind::plain(KeyName::Char('l')),
            Self::ToggleQueue => KeyBind::plain(KeyName::Char('q')),
            Self::QuickSearch => KeyBind::cmd(KeyName::Char('k')),
            Self::Home => KeyBind::cmd(KeyName::Char('1')),
            Self::Library => KeyBind::cmd(KeyName::Char('2')),
            Self::Settings => KeyBind::cmd(KeyName::Char(',')),
            Self::MiniPlayer => KeyBind {
                key: KeyName::Char('m'),
                command: true,
                shift: true,
                alt: false,
            },
            Self::ToggleSidebar => KeyBind {
                key: KeyName::Char('s'),
                command: true,
                shift: false,
                alt: true,
            },
            Self::FullScreenWindow => KeyBind::plain(KeyName::F11),
            Self::ShortcutList => KeyBind::cmd(KeyName::Char('/')),
            Self::AboutArtist => KeyBind::plain(KeyName::Char('a')),
            Self::FullScreenLyrics => KeyBind::plain(KeyName::Char('f')),
        }
    }
}

/// Serializable key identifier mirroring `rust_glass::input::Key`.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub enum KeyName {
    Space,
    Enter,
    Tab,
    Backspace,
    Delete,
    Left,
    Right,
    Up,
    Down,
    Home,
    End,
    PageUp,
    PageDown,
    F11,
    Char(char),
}

impl KeyName {
    pub fn from_input(key: Key) -> Option<Self> {
        match key {
            Key::Space => Some(Self::Space),
            Key::Enter => Some(Self::Enter),
            Key::Tab => Some(Self::Tab),
            Key::Backspace => Some(Self::Backspace),
            Key::Delete => Some(Self::Delete),
            Key::Left => Some(Self::Left),
            Key::Right => Some(Self::Right),
            Key::Up => Some(Self::Up),
            Key::Down => Some(Self::Down),
            Key::Home => Some(Self::Home),
            Key::End => Some(Self::End),
            Key::PageUp => Some(Self::PageUp),
            Key::PageDown => Some(Self::PageDown),
            Key::F11 => Some(Self::F11),
            Key::Char(c) => Some(Self::Char(c.to_ascii_lowercase())),
            Key::Escape => None,
        }
    }

    pub fn to_input(self) -> Key {
        match self {
            Self::Space => Key::Space,
            Self::Enter => Key::Enter,
            Self::Tab => Key::Tab,
            Self::Backspace => Key::Backspace,
            Self::Delete => Key::Delete,
            Self::Left => Key::Left,
            Self::Right => Key::Right,
            Self::Up => Key::Up,
            Self::Down => Key::Down,
            Self::Home => Key::Home,
            Self::End => Key::End,
            Self::PageUp => Key::PageUp,
            Self::PageDown => Key::PageDown,
            Self::F11 => Key::F11,
            Self::Char(c) => Key::Char(c),
        }
    }

    pub fn display(self) -> String {
        match self {
            Self::Space => "Space".into(),
            Self::Enter => "Enter".into(),
            Self::Tab => "Tab".into(),
            Self::Backspace => "Backspace".into(),
            Self::Delete => "Delete".into(),
            Self::Left => "←".into(),
            Self::Right => "→".into(),
            Self::Up => "↑".into(),
            Self::Down => "↓".into(),
            Self::Home => "Home".into(),
            Self::End => "End".into(),
            Self::PageUp => "PgUp".into(),
            Self::PageDown => "PgDn".into(),
            Self::F11 => "F11".into(),
            Self::Char(c) => c.to_ascii_uppercase().to_string(),
        }
    }
}

/// A single customizable keyboard binding.
#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash, Serialize, Deserialize)]
pub struct KeyBind {
    pub key: KeyName,
    #[serde(default)]
    pub command: bool,
    #[serde(default)]
    pub shift: bool,
    #[serde(default)]
    pub alt: bool,
}

impl KeyBind {
    pub const fn plain(key: KeyName) -> Self {
        Self { key, command: false, shift: false, alt: false }
    }

    pub const fn cmd(key: KeyName) -> Self {
        Self { key, command: true, shift: false, alt: false }
    }

    pub fn from_event(key: Key, mods: Modifiers) -> Option<Self> {
        let name = KeyName::from_input(key)?;
        Some(Self {
            key: name,
            command: mods.command || mods.ctrl,
            shift: mods.shift,
            alt: mods.alt,
        })
    }

    pub fn matches(self, key: Key, mods: Modifiers) -> bool {
        let target = self.key.to_input();
        let key_ok = match (key, target) {
            (Key::Char(a), Key::Char(b)) => a.to_ascii_lowercase() == b.to_ascii_lowercase(),
            (a, b) => a == b,
        };
        let cmd = mods.command || mods.ctrl;
        key_ok && cmd == self.command && mods.shift == self.shift && mods.alt == self.alt
    }

    pub fn parts(self) -> Vec<String> {
        let mut out = Vec::with_capacity(4);
        if self.command {
            out.push(if cfg!(target_os = "macos") { "Cmd".into() } else { "Ctrl".into() });
        }
        if self.alt {
            out.push(if cfg!(target_os = "macos") { "Opt".into() } else { "Alt".into() });
        }
        if self.shift {
            out.push("Shift".into());
        }
        out.push(self.key.display());
        out
    }

    pub fn display(self) -> String {
        self.parts().join("+")
    }
}

/// Persisted shortcut overrides. Missing entries fall back to defaults;
/// `None` explicitly clears a shortcut so it can be disabled.
#[derive(Clone, Debug, Default, PartialEq, Eq, Serialize, Deserialize)]
#[serde(default)]
pub struct Keybinds {
    pub custom: HashMap<ShortcutAction, Option<KeyBind>>,
}

impl Keybinds {
    pub fn get(&self, action: ShortcutAction) -> Option<KeyBind> {
        match self.custom.get(&action) {
            Some(bound) => *bound,
            None => Some(action.default_bind()),
        }
    }

    pub fn set(&mut self, action: ShortcutAction, bind: Option<KeyBind>) {
        if bind == Some(action.default_bind()) {
            self.custom.remove(&action);
        } else {
            self.custom.insert(action, bind);
        }
    }

    pub fn reset_one(&mut self, action: ShortcutAction) {
        self.custom.remove(&action);
    }

    pub fn reset_all(&mut self) {
        self.custom.clear();
    }

    pub fn is_custom(&self, action: ShortcutAction) -> bool {
        self.custom.contains_key(&action)
    }

    /// Returns another action already bound to `bind`, if any (ignoring
    /// `FullScreenLyrics` vs `Anywhere` only when truly different actions).
    pub fn conflict(&self, action: ShortcutAction, bind: KeyBind) -> Option<ShortcutAction> {
        ShortcutAction::ALL
            .into_iter()
            .find(|&other| other != action && self.get(other) == Some(bind))
    }

    /// Consumes a matching key press from `keys` and returns `true` if fired.
    pub fn take(&self, keys: &mut Vec<(Key, Modifiers)>, action: ShortcutAction) -> bool {
        let Some(bind) = self.get(action) else { return false };
        let before = keys.len();
        keys.retain(|&(k, m)| !bind.matches(k, m));
        keys.len() != before
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn defaults_have_no_internal_conflicts() {
        let kb = Keybinds::default();
        for action in ShortcutAction::ALL {
            let bind = kb.get(action).expect("default bind");
            assert_eq!(
                kb.conflict(action, bind),
                None,
                "conflict on {action:?} ({})",
                bind.display()
            );
        }
    }

    #[test]
    fn custom_rebind_and_clear_round_trip() {
        let mut kb = Keybinds::default();
        let new_bind = KeyBind::cmd(KeyName::Char('g'));
        kb.set(ShortcutAction::Mute, Some(new_bind));
        kb.set(ShortcutAction::Shuffle, None);

        let json = serde_json::to_string(&kb).unwrap();
        let loaded: Keybinds = serde_json::from_str(&json).unwrap();
        assert_eq!(loaded.get(ShortcutAction::Mute), Some(new_bind));
        assert_eq!(loaded.get(ShortcutAction::Shuffle), None);
        assert_eq!(loaded.get(ShortcutAction::PlayPause), Some(ShortcutAction::PlayPause.default_bind()));
    }
}
