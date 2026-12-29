# Flashmember

Quick, throwaway checklists for people with attention deficit. You set up a **list** such as "Leaving home" once. When it's time to go, one tap on a home screen widget opens a **flashy**: a full-screen checklist whose items you swipe away. When the last one is gone, so is the flashy. There is never anything to clean up.

[CONTEXT.md](CONTEXT.md) explains the words this project uses, and [docs/adr](docs/adr) the decisions behind it.

## Install it on an Android phone

Open the [latest build](https://github.com/oliverJuhasz/flashmember/releases/tag/latest-build) on the phone and tap `flashmember.apk`. It needs Android 8.0 or newer. The first time, Android asks whether your browser may install apps. A newer build installs over an older one and keeps your lists.

These are test builds. They are signed with a key that is public in this repository, so only install them from here. They have an app id of their own, which means that a later version from the Play Store will be a separate app and won't take over their lists.

## Work on it

| Folder | What is in it |
| --- | --- |
| `core` | All rules about lists, kits, items and flashies, behind one interface. No Android. |
| `ui` | The screens, in Compose Multiplatform. They show the core's state and contain no rules. |
| `androidApp` | The Android app: the activity, the widget, the shake sensor and the expiry in the background. |
| `androidApp/smokeTest` | Tries the finished app on a phone or emulator. |

You need JDK 21 and the Android SDK.

```sh
./gradlew :core:jvmTest :ui:jvmTest                          # Tests, without a phone
./gradlew :androidApp:assembleRelease                        # The app, in androidApp/build/outputs/apk/release
./gradlew :androidApp:smokeTest:connectedReleaseAndroidTest  # On a phone or emulator. This erases the test build's lists!
```

The screen tests save pictures of the screens in `ui/build/screenshots`.
