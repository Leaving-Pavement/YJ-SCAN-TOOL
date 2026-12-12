# YJ-SCAN Android v0.1
Native Kotlin/Compose demonstration milestone. No Bluetooth connection or logging is implemented yet. All demo measurements are clearly marked simulated. No vehicle permissions are requested.

Open this folder in Android Studio, use JDK 17, install Android SDK 35, and select Gradle 8.9 (no wrapper is bundled). GitHub Actions builds the debug APK. On the Actions run page, download the YJ-SCAN-Android-v0.1 artifact and extract app-debug.apk.

Implemented: adaptive 2/4-column dashboard, gauge selection, day/night and metric settings, simulated RPM graph and DTC view, raw data viewer, offline state. Settings survive activity recreation, not app reinstall/restart. Logs screen is a placeholder. Protocol.kt implements live and status parsing and SCI DTC checksum validation. DTC fragment assembly, real BLE, persistent configuration and CSV logging are future work. Sensor conversions follow the posted v1.4.0 sketch and are not independent calibration verification. Speed remains raw. No remote erase is supported.
