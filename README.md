# Video Call

A phone app that looks like a video call with the tutor: it plays her pre-recorded clips in random order while showing the phone's live front camera in the corner.

- `index.html` is the whole app. It also works as a web page on GitHub Pages.
- Every push to `main` builds a new APK (`.github/workflows/build-apk.yml`). The newest one is always at
  https://github.com/sabahatfaizan/tutor-call/releases/download/latest-apk/video-call.apk
- `android-native/tutorcall.keystore` is the fixed signing key, so each new APK installs over the old one. Don't delete or replace it.

In the app: add the clips on the setup screen, tap **Get call ready**. During a call, double-tap the video to skip to another clip. Hold the top-left corner for 2 seconds to get back to setup.
