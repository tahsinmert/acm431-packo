# Packo Android preview

Open the repository root in Android Studio and run the `app` configuration on an Android device or emulator. The project uses JDK 17 and Android SDK 35. To build from the command line, run `./gradlew :app:assembleDebug`.

The preview implements the welcome, login, registration, home, requester and helper carrier selection, match, and pickup details screens as native Jetpack Compose UI. Use fictional values in the forms. Navigation and validation run locally, and match and package details use sample data.

The UI follows the Figma frames at their reference size of 412 × 917. Authentication, live matching, photo upload, meeting coordination, and QR handover are integration work.

[Design frames](https://www.figma.com/design/ZTXl5QEBWvjxZxYoy90YyP/package_app?node-id=0-1) · [API contract](../docs/openapi.yaml)
