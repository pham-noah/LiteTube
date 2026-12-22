**LiteTube for Android 1.2.8 centres captions, moves the player settings below the video, and makes settings take effect the moment you change them.**

Download **LiteTube-Android-1.2.8.apk** below and open it to install (Android 8.0 or newer). If an earlier version is installed, the app offers this update itself.

### Fixes
- **Captions are centred.** YouTube's auto-generated subtitles pinned every line to the left edge because each cue says to start at the left; the app now ignores that for the subtitles it fetches itself. Subtitle files you add yourself are untouched.
- **Player settings no longer cover the video.** They open in the panel slot below the video in portrait — beside it in fullscreen — same as comments, chapters and the queue.
- **Settings take effect the moment you change them.** Many of the settings were stored where the UI's comparison never looked, so the screen could keep showing the old state; every switch, caption choice and per-channel setting now updates at once.
- **Starting a video no longer reads per-channel caption and speed choices on the main thread.**

### Clean-up
- **Removed 55 settings that did nothing** — rows that stored a value but never changed anything (caption timing and styling, stable volume, trim silence, translation server, animated artwork, notification toggles, …). What remains is what the app actually uses.

Everything from 1.2.7 is included: swipe-right to open comments, pause and resume downloads, incognito, queue tools, captions remembered per channel, sleep fade-out and the storage dashboard.
