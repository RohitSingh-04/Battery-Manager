<p align="center">
  <img src="app/src/main/ic_launcher-playstore.png" width="128" height="128" alt="Battery Manager Logo" />
</p>

<h1 align="center">Battery Manager</h1>

<p align="center">
  <b>An advanced Android battery monitoring & automated charging control utility powered by root access.</b>
</p>

---

## Overview

Battery Manager is an Android application designed to protect battery longevity by automating charging limits using root (`su`) commands. It monitors live battery metrics (voltage, current, power, temperature, health) and controls charging sysfs nodes based on custom percentage thresholds.

> [!CAUTION]
> **DEVICE COMPATIBILITY WARNING**: This application and build (`app-release.apk`) are specifically designed for **rooted `onclite` devices (Redmi 7 / Redmi Y3)** using the `/sys/class/power_supply/battery/input_suspend` sysfs charging control node. Running this application on unsupported devices or without root access will not control hardware charging.

---

## App Screenshots

<p align="center">
  <img src="docs/screenshots/main_dashboard.png" width="280" alt="Battery Manager Main Dashboard" />
  &nbsp;&nbsp;&nbsp;&nbsp;
  <img src="docs/screenshots/service_active.png" width="280" alt="Battery Manager Active Service & Reboot Protection" />
</p>

---

## Features

- **Live Battery Telemetry**: Real-time display of battery %, status, voltage (V), current (mA), power (W), temperature (°C), and health.
- **Automated Threshold Control**: Independent **Start Charging Below** and **Stop Charging At** thresholds with manual fine-tuning buttons and seekbars.
- **Quick Presets**: 20% - 80%, 15% - 85%, 10% - 90%.
- **Reboot Protection**: Optional toggle to auto-start the service on boot (`RECEIVE_BOOT_COMPLETED`) and preserve protection settings across device reboots.
- **Background & Task Resilience**: Service continues running uninterrupted when swiped away from Recent Apps (`stopWithTask="false"`), when Home is pressed, when switching apps, or when the screen is turned off.
- **Settings Force Stop Recovery**: Background root watcher process detects process termination (`SIGKILL`) from Settings and automatically restores hardware charging to default enabled (`input_suspend = 0`).
- **Foreground Monitoring Service**: Low-overhead persistent service with ongoing notification support.
- **Root Status Chip**: Real-time indication of root access.
- **Automatic Fallback & Restoration**: Restores standard hardware charging when monitoring is stopped or force-stopped.

---

## How Charging Control Works

The app controls charging by interacting with Linux sysfs power supply nodes using root:

- **Starts Charging**: When battery level falls to or below the **Start Threshold** (writes `0` to `input_suspend`).
- **Stops Charging**: When battery level reaches or exceeds the **Stop Threshold** (writes `1` to `input_suspend`).
- **Inside Range**: Maintains current charging state unless it drops to or below the start threshold.

Primary control node targeted:
- `/sys/class/power_supply/battery/input_suspend` *(Redmi Y3 & compatible Qualcomm devices)*

---

## Service Lifecycle Matrix

| User Action | Expected Behavior | Implementation |
|---|---|---|
| **Press Home** | Service continues | Foreground Service (`startForeground`) |
| **Open another app** | Service continues | High-priority Foreground Service process |
| **Remove app from Recents** | Service continues | `android:stopWithTask="false"` & `onTaskRemoved()` |
| **Turn screen off** | Service continues | Sticky battery broadcast receiver & Foreground service |
| **Activity destroyed** | Service continues | Independent Service lifecycle |
| **Force stop from Settings** | Service stops & restores defaults | Root PID watcher restores `input_suspend = 0` |
| **Reboot Phone** | Controlled by **Reboot Protection** toggle | `BootReceiver` handles `BOOT_COMPLETED` when enabled |

---

## Requirements

- **Rooted `onclite` device** (Redmi 7 / Redmi Y3) with kernel sysfs node `/sys/class/power_supply/battery/input_suspend`
- Root access granted via Magisk / SuperSU / KernelSU / APatch (`su`)
- Android 10+ (API 29 to API 37)
- Notification permission (Android 13+)

---

## Permissions

- `android.permission.FOREGROUND_SERVICE`
- `android.permission.FOREGROUND_SERVICE_SPECIAL_USE`
- `android.permission.POST_NOTIFICATIONS`
- `android.permission.RECEIVE_BOOT_COMPLETED`
- Root Access (`su` shell commands)

---

## Installation & Build

### Pre-built APK

The release build is located at:
```
app/release/app-release.apk
```

### Build from Command Line

On Windows:
```powershell
.\gradlew.bat assembleDebug
```

On macOS / Linux:
```bash
./gradlew assembleDebug
```

---

## Technical Architecture

| Component | Class | Responsibility |
|---|---|---|
| UI Layer | `MainActivity` | Main UI, threshold seekbars, reboot protection toggle, live telemetry |
| Service Layer | `BatteryMonitorService` | Foreground service, battery receiver, threshold logic |
| Boot Handler | `BootReceiver` | Restores service state on `BOOT_COMPLETED` if Reboot Protection is ON |
| Hardware Layer | `RootUtils` | Executes root commands, handles sysfs writing, force-stop root watcher |
| Data Layer | `BatteryInfo` | Data model for battery stats & calculated power in Watts |
| Storage Layer | `PreferencesManager` | `SharedPreferences` manager for thresholds & toggle states |

---

## Project Specifications

- **Application ID**: `com.rsos.batterymanager`
- **Min SDK**: 29 (Android 10)
- **Target SDK**: 37
- **Gradle Version**: 9.6.0
- **AGP Version**: 9.5.3
