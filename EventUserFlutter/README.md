# Event Explorer Flutter User App

Nguyễn Phú Lộc — 001548580. Coursework g–h, Flutter + Dart.

Open this folder in an IDE with Flutter support, or run Chay-Flutter.bat.
Flutter SDK used: 3.47.8 / Dart 3.13.7. Run flutter pub get, flutter analyze, flutter test,
then flutter run. The Android app requires API 24 or later.

The app reads the same private HTTPS cloud service as Java Admin, supports event-name and date
filters, shows event/session details, and stores favourites across app restarts. Successful downloads
are cached, with a visible message when a failed refresh leaves the app showing cached events.

Pair using User device setup from the cloud page. The read-only app never uses the Admin upload key.
See ../README.md for pairing and the separate projects.

Android debug/release APK and web build were compiled. Live cloud interaction is verified on Android;
a compiled web build alone does not verify cross-origin cloud access in a browser. iOS builds require
macOS/Xcode and are not claimed as tested on this Windows machine.

Main files: lib/main.dart (UI), lib/models.dart (models/filtering), lib/repository.dart
(HTTPS, cache and preferences). No production credentials are included in source or APK.
