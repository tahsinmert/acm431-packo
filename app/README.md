# Packo Android preview

Open the repository root in Android Studio and run the `app` configuration on an Android device or emulator. The project uses JDK 17 and Android SDK 35. To build from the command line, run `./gradlew :app:assembleDebug`.

The app has welcome, login, registration, home, carrier selection, match, and pickup details screens in Jetpack Compose. Login, carrier selection, matching, and package details use the backend (start it first, see [backend/README.md](../backend/README.md)). Registration, password recovery (screens only), and the request list on the home screen are still placeholders. Use fictional values in the forms.

The UI follows the Figma frames at their reference size of 412 × 917; meeting, photo, QR and trust screens from Figma are not added yet, and the profile and settings screens have no backend. Photo upload, meeting coordination, and QR handover are not built yet.

[Design frames](https://www.figma.com/design/ZTXl5QEBWvjxZxYoy90YyP/package_app?node-id=0-1) · [API contract](../docs/openapi.yaml)

## Server address

The app talks to `http://10.0.2.2:8080` by default, which is your computer as seen from the Android emulator. For a physical phone on the same network, add this line to `local.properties` in the repository root and rebuild:

```properties
packo.apiUrl=http://192.168.1.20:8080
```

Replace the IP address with your computer's. Plain HTTP works only in debug builds.
