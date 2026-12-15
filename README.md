# Cudo

A focused whiteboard, wireframe and photo collage app for Android, built for the Galaxy Z Fold.

- Native Kotlin and Jetpack Compose.
- Boards are kept on the phone only. No accounts, no sharing.
- Every push to `main` builds a signed APK and publishes it on the Releases page.
  Install it on the phone; each update installs over the last one.
- Test builds come from a branch: run the **Build APK** workflow on that branch and it
  publishes a pre-release.
- The signing key lives in this repo's private Actions cache (key `cudo-signing-v1`). The **Signing key**
  workflow made it once and reads it every few days so GitHub keeps it. Without the same key,
  an update can't install over the app already on the phone.

## Code map

- `model/` board data and the camera (pan and zoom) math
- `data/BoardStore.kt` saves boards as small JSON files in the app's own storage
- `ui/` the boards list, the board screen, and both Fold layouts (cover and inner)

Fredoka font: SIL Open Font License, see `licenses/`.
