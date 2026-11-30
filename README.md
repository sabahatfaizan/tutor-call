# WhatsUp

A phone app that looks like a video call with the tutor: it plays her pre-recorded clips in random order while showing the phone's live front camera in the corner.

- `index.html` is the whole app. It also works as a web page on GitHub Pages.
- Every push to `main` builds a new APK (`.github/workflows/build-apk.yml`). The newest one is always at
  https://github.com/sabahatfaizan/tutor-call/releases/download/latest-apk/video-call.apk
- `android-native/tutorcall.keystore` is the fixed signing key, so each new APK installs over the old one. Don't delete or replace it.

In the app: the home screen lists your contacts like a call log, with photo, name and last call. Tap a contact to **Video call** them, **Edit** them, or schedule **a call from them** (now, in 10 s, 30 s, 1 min or 5 min). The pencil button or the menu opens **Edit contacts**, where you add, rename or delete contacts, set their photo and manage their video clips. **Settings** has the ringtone switch, what happens when a clip ends, and an optional PIN lock for editing. During a call, double-tap the video to skip to another clip. To cancel a waiting or running call, hold the top-left corner for 2 seconds.

Anything saved with the earlier single-contact version is kept: it becomes the first contact.

Home screen: four tabs (Chats, Updates, Communities, Calls) that you can swipe between. Only Calls does anything. The Chats list is yours to edit: menu → **Edit chats**, or the green button on the Chats tab. Android's own status and navigation bars stay visible everywhere except during a call. The phone's Back button steps back through screens and, on the first screen, sends the app to the background.
