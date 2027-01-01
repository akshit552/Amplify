# Amplify 0.10.6

## What's new

- Expanded "Features & Debloat" across both Liquid Glass and Amplify layouts: every toggle now immediately hides matching elements from the main UI as well as pausing or unloading background services.
  - Main UI & Navigation: compact header icons (now moves sidebar header buttons into the profile menu in Liquid Glass too), What's New feed (hides the icon and skips background release fetches), History & stats tab, Local files tab, Quick discover, Podcasts & Audiobooks (hides chips, shelves, and items across Home, Library, and Search), and Playlist recommendations (removes the Recommended section and banner from playlists).
  - Player Bar & Playback: Pitch & Key shifter button, BPM / key / audio quality metadata, Playlist Mix & BPM/Key analysis, and Canvas video in Now Playing.
  - Social, Extensions & Remote: Extensions (JavaScript runtime), Friend Activity, DJ X, Spotify Connect, and Discord Rich Presence, hidden across the Liquid Glass sidebar, folded rail menu, player bar, `…` menu, and profile menu when turned off.
  - Updated 1-click Minimal Mode to apply all UI and subsystem debloat toggles at once, with Restore defaults to bring everything back.
- Hindi & Indian lyrics romanization and soundtrack matching (#240): added offline Latin romanization for Devanagari (Hindi, Marathi, Sanskrit, Nepali), Gurmukhi (Punjabi), Bengali/Assamese, Gujarati, Odia, Tamil, Telugu, Kannada, and Malayalam lyrics, and improved LRCLIB lookup for soundtrack tracks with `(From "Movie")` titles or multi-artist credits so fewer songs fall back to unavailable lyrics.
- User & friend profile improvements: added a direct "Profile" entry to the profile menu to open your own profile in one click, made Followers, Following, and Public Playlists counts clickable in Liquid Glass (and Public Playlists in the Amplify layout) to open their full list pages, and added the profile options button on your own profile in Liquid Glass.
- Discord Rich Presence tip: added a note under Settings -> General -> Discord Rich Presence explaining how to turn off "Display Spotify as your status" in Discord if both cards appear side by side.
- Translations: synced all 14 non-English language catalogs to 1,648 keys.

## Downloads

| File | Use it to |
| --- | --- |
| `Amplify-0.10.6-Setup.exe` | Install Amplify on Windows 10 or 11 |
| `Amplify-0.10.6-Portable.exe` | Run Amplify without installing |
| `SHA256SUMS.txt` | Check the SHA-256 hash of each download |

The Windows builds are unsigned. Compare the SHA-256 hash of your download with its entry in `SHA256SUMS.txt` before running it.
