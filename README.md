# COMP1786 Coursework — Event Manager

**Student:** Nguyen Phu Loc<br>
**Student ID:** 001548580

This repository contains the source code and evidence for the COMP1786 Event Manager coursework. Runtime credentials, pairing values, generated build folders, APK files, and machine-specific configuration are intentionally excluded.

## Projects

### EventManagerAdmin

Native Android administration app built with Android Studio and Java. It stores events and sessions in SQLite, validates user input, supports event and session management, exports schedules, and can upload event data to the cloud service.

To run:

1. Open `EventManagerAdmin` in Android Studio.
2. Select the JDK bundled with Android Studio and allow Gradle Sync to finish.
3. Choose an Android API 24 or later emulator/device and run the `app` configuration.
4. Unit tests can be run with `gradlew.bat test`; a debug build can be created with `gradlew.bat assembleDebug`.

Android Studio creates `local.properties` for the local Android SDK path. This file is not included in the repository.

### EventUserFlutter

Cross-platform Flutter user app for browsing cloud events, searching, filtering by date, and saving favourites locally.

To run:

1. Install Flutter and Android Studio, then open `EventUserFlutter` in Android Studio or VS Code.
2. Run `flutter pub get`.
3. Run `flutter analyze` and `flutter test`.
4. Start an emulator/device and run `flutter run`.

The Android version was developed on Windows. An iOS build requires macOS and Xcode and is not claimed as tested here.

### EventManagerCloud

TypeScript cloud service and dashboard used to synchronize event snapshots between the Admin and Flutter apps. It includes input validation, revision checks, API routes, and a private pairing workflow.

To run the source locally:

1. Install Node.js 22 or later.
2. Open `EventManagerCloud` and run `npm install`.
3. Supply the required runtime configuration privately in the deployment environment.
4. Run `npm run dev` for development, `npm run lint` for linting, and `npm run build` for a production build.

No live token, secret, cloud pairing value, or deployment environment file is stored in this repository.

For publication, the deployment URL in the Admin string resource, Flutter repository, and cloud pairing route is replaced with `https://example.invalid`. The hosting project ID is also a placeholder. Configure these privately for your own deployment before using cloud synchronization. Local Admin features can be used without pairing.

## Evidence

`Evidence/` contains screenshots and verification records for the Admin app, Flutter app, and coursework testing. It does not contain cloud credentials or pairing values.

The cloud-upload and no-internet screenshots are omitted from this public copy because they show deployment configuration. Verification records describe the original coursework build, before the publication placeholders were applied.

## Repository contents

- `EventManagerAdmin/` — Android Studio Java source.
- `EventUserFlutter/` — Flutter/Dart source.
- `EventManagerCloud/` — TypeScript cloud service source.
- `Evidence/` — coursework screenshots and verification records.

The demonstration video is submitted separately through Panopto and is not included here.
