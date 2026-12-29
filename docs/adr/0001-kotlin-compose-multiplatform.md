# Build with Kotlin and Compose Multiplatform, Android first

Flashmember should end up on Android, iPhone and desktop, but the Android home screen widget is the heart of the product. We chose Kotlin with Compose Multiplatform because the Android widget is written in the same language as the app and can use its data directly, while the app itself can still be shared with the other two platforms. Android is released first.

## Considered options

- **Flutter**: has a longer track record on iPhone and many more packages, but its Android widgets need separate native code with data passed across. It would have won if iPhone mattered as much as Android.
- **Android only**: simplest to start with, but means a rebuild for iPhone and desktop.

## Consequences

- The iPhone widget has to be written separately in Swift. That would also be true with Flutter.
- Building the iPhone version needs macOS, either on a Mac or on a hosted build machine.
