## LiteTube for Android 1.2.4

Download **StreamTube-Android-1.2.4.apk** below and open it to install (Android 8.0 or newer). If an earlier version is installed, the app offers this update itself.

This is the first LiteTube Android release. LiteTube is a fork of Stream Tube (https://github.com/Avaneesh-Inamdar/Stream-Tube-Desktop).

### New
- **Bot-wall playback is fixed.** When YouTube flags a network address and asks to "confirm you're not a bot", playback now retries as your signed-in account — TV sign-in token on the TV client first, then the browser session — instead of failing. Sign in once (TV code or browser) and playback no longer depends on your IP's reputation.
- **Captions are back on every video.** The extractor hands out TTML by default and the app filtered for VTT, dropping every track. Tracks are now rewritten to WebVTT, and the signed path fills them from the visionOS track list.
- **Watch Later, properly.** Open YouTube's Watch later from the library, save to it and remove from it, resume from YouTube's progress, with the cover and count kept per sign-in and actions localized. (#685)
- **Voice-over.** The device text-to-speech engine can read the current caption track aloud while a video plays. (#559)

### Fixed
- **Signed player ranges.** `initRange`/`indexRange` were swapped when mapping signed player responses, which could hand the player wrong segment ranges.
- **Live chat, search, updates section, downloads and debug-update prompts** carry over the fixes from 1.2.3.

### Better
- **Fullscreen opens and closes smoothly.** The video no longer stretches over the upright screen before it turns, and swiping down in fullscreen moves the video with your finger and springs back if you let go early.
- **The floating mini player closes like YouTube's:** swipe it down off the screen, or fling it down. A short drag snaps it back.
