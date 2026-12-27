# Privacy Policy for Retro-Amp

**Developer:** Dream-Fab Studio  
**App Name:** Retro-Amp (`com.retroamp.player`)  
**Effective Date:** December 27, 2026  
**Contact:** distantvision85@gmail.com

## 1. Overview
Retro-Amp is an offline-first Android music and video player developed by Dream-Fab Studio. We respect your privacy: Retro-Amp does not require account registration, does not display third-party advertisements, does not sell user data, and does not include third-party analytics or tracking SDKs.

## 2. Information Collected and How It Is Used

### Local Media & App Preferences (Stored Only on Your Device)
- **Audio and video files (`READ_MEDIA_AUDIO`, `READ_MEDIA_VIDEO`, `READ_EXTERNAL_STORAGE`):** Used solely on your device to discover, import, and play your local music, video, and `.lrc` lyric files. Your media library is never uploaded to our servers.
- **Settings, playlists, EQ profiles, and theme selections:** Stored locally on your device using Android SharedPreferences and a local SQLite database.

### Real-Time Audio Visualizer (`RECORD_AUDIO`)
- Retro-Amp requests the Android `RECORD_AUDIO` permission strictly to attach Android's local `Visualizer` API to active playback so the 3D OpenGL visualizers react to your music in real time.
- **No microphone audio or voice recordings are ever captured, saved, or transmitted.**

### Optional Online Radio, Podcasts & Stream URLs (`INTERNET`)
- If you browse online radio stations, podcasts, or play a direct stream URL, Retro-Amp connects over HTTPS to public radio directory mirrors (such as Radio Browser) or the media server you select. Those third-party servers receive standard network request metadata (such as your IP address and User-Agent).

### Optional Community Chat & Direct Messages
- Retro-Amp includes an optional, opt-in listener chat panel and built-in room chess feature. If you do not open or use Chat, no chat data is transmitted.
- If you choose to use Chat, the app generates a random anonymous client ID and transmits your chosen display handle, optional "Now Playing" track title, public room messages, and end-to-end encrypted direct messages over HTTPS to our chat backend strictly to deliver messages and show active room participants.
- No email address, phone number, legal name, or password is required to use Chat.

## 3. Data Sharing and Third Parties
- We do **not** sell, rent, or share personal data with advertisers, data brokers, or third-party analytics providers.
- Data sent through optional Chat is transmitted solely to operate the chat service.

## 4. Data Security
- All network traffic for optional Chat, online catalogs, and app updates is encrypted in transit using HTTPS/TLS.
- Direct messages in the optional Chat feature use end-to-end encryption between participants.

## 5. Data Retention and Deletion
- Local playlists, equalizer settings, and preferences remain on your device until you clear app storage or uninstall Retro-Amp.
- Because Retro-Amp does not require user accounts, if you used the optional Chat feature and would like any associated chat messages or handle records deleted, email **distantvision85@gmail.com** with your chosen chat handle and approximate timeframe, and we will promptly process your request.

## 6. Children's Privacy
Retro-Amp is intended for users aged 13 and older and is not directed to children under 13. We do not knowingly collect personal information from children under 13.

## 7. Changes to This Privacy Policy
We may update this Privacy Policy from time to time to reflect app updates or legal requirements. Any changes will be posted on this page with an updated effective date.

## 8. Contact Us
If you have questions or privacy requests regarding Retro-Amp (`com.retroamp.player`), contact:  
**Dream-Fab Studio** — distantvision85@gmail.com
