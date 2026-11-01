# XposedSmsCode

An on-device SMS verification-code module with optional auto-input, clipboard copying, notifications, history and interception. Current version: **3.2**.

[中文](README.md) · [Download](https://gitlab.com/linflame/xposedsmscode/-/releases/v3.2)

## Interface

- Fully rewritten after KernelSU's Compose implementation, with five tabs: Recognition, Automation, Notifications, Data and Settings
- Material 3 and MIUIX styles, with MIUIX as the default; switching styles keeps the current page
- KernelSU-style floating liquid-glass bottom bar, segmented settings lists and collapsing large top app bars
- Settings → Theme: system / light / dark / AMOLED, Monet, accent color, color style and spec, blur, floating bottom bar, liquid glass and interface scale

## Features

- Code recognition, auto-input, clipboard copying, Toast and notifications
- SMS interception, duplicate filtering, custom rules and built-in rule examples
- Code history with source-app icons; JSON import and export for records, rules and settings
- System-app persistence (root required): removes Xiaomi's restriction on third-party apps reading system broadcasts and fixes verification-code delays in some apps; a boot service syncs newer APKs
- Background and privacy options: hide the launcher icon and hide from recent tasks
- Startup or manual update checks, with direct APK download or browser release page
- Privacy notice, module connection status and optional donation entry

## Requirements

- Android 13 or newer
- LSPosed / Xposed
- Root is used only for system-app persistence

## Download

- [Latest release](https://gitlab.com/linflame/xposedsmscode/-/releases/v3.2)
- The APK and system-app module are available on the release page

## Credits

Based on [tianma8023/XposedSmsCode](https://github.com/tianma8023/XposedSmsCode). Uses Xposed / LibXposed, Jetpack Compose, Material 3 and Miuix. The UI structure and theme system follow [KernelSU](https://github.com/tiann/KernelSU)'s Compose implementation. SMS interception references [NekoSMS](https://github.com/apsun/NekoSMS). Licensed under [GPLv3](LICENSE); third-party components retain their respective licenses.
